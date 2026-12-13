package app.motonav.ui

import androidx.compose.ui.graphics.toArgb
import app.motonav.geo.LatLon
import app.motonav.routing.Route
import app.motonav.ui.theme.AppColors
import org.maplibre.android.location.LocationComponentConstants
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.Layer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.android.style.sources.GeoJsonOptions
import org.maplibre.android.style.sources.VectorSource
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.sources.TileSet
import app.motonav.traffic.TomTomClient
import app.motonav.traffic.RouteJam
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point

/** Γραμμή διαδρομής και σημάδι προορισμού στον χάρτη, στα χρώματα του θέματος. */
object RouteLayers {
    private const val SRC_ROUTE = "moto-route"
    private const val SRC_DEST = "moto-dest"
    private const val L_CASING = "moto-route-casing"
    private const val L_LINE = "moto-route-line"
    private const val L_DEST = "moto-dest-point"

    /** Χρώματα/πάχος της γραμμής από τις ρυθμίσεις «Βελάκι και γραμμή». */
    var marker = MarkerPrefs()

    fun install(style: Style, c: AppColors) {
        if (style.getSource(SRC_ROUTE) == null) style.addSource(GeoJsonSource(SRC_ROUTE))
        if (style.getSource(SRC_DEST) == null) style.addSource(GeoJsonSource(SRC_DEST))
        if (style.getLayer(L_CASING) == null) {
            addBelowPuck(
                style,
                LineLayer(L_CASING, SRC_ROUTE).withProperties(
                    PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                    PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
                    PropertyFactory.lineWidth(zoomWidth(26f, dirtAware = true)),
                ),
            )
        }
        if (style.getLayer(L_LINE) == null) {
            addBelowPuck(
                style,
                LineLayer(L_LINE, SRC_ROUTE).withProperties(
                    PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                    PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
                    PropertyFactory.lineWidth(zoomWidth(18f, dirtAware = true)),
                ),
            )
        }
        if (style.getLayer(L_DEST) == null) {
            addBelowPuck(
                style,
                CircleLayer(L_DEST, SRC_DEST).withProperties(
                    PropertyFactory.circleRadius(11f),
                    PropertyFactory.circleStrokeWidth(4f),
                ),
            )
        }
        // Ένα στρώμα ανά επίπεδο κίνησης: το line-gradient δεν δέχεται χρώμα από τα δεδομένα.
        var below = L_LINE
        JAM_COLORS.forEachIndexed { i, color ->
            val src = SRC_JAM + (i + 1)
            val id = L_JAM + (i + 1)
            if (style.getSource(src) == null) style.addSource(GeoJsonSource(src, GeoJsonOptions().withLineMetrics(true)))
            if (style.getLayer(id) == null) {
                val layer = LineLayer(id, src).withProperties(
                    PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                    PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
                    PropertyFactory.lineWidth(zoomWidth(18f)),
                    PropertyFactory.lineGradient(fade(color)),
                ).withFilter(
                    // Από μακριά, τα μικρά κομμάτια βγαίνουν «μπαλώματα»: δείχνουμε μόνο όσα φαίνονται σαν γραμμή.
                    Expression.gte(
                        Expression.get("len"),
                        Expression.step(Expression.zoom(), Expression.literal(1500), Expression.stop(11, 900), Expression.stop(12.5, 450), Expression.stop(14, 150), Expression.stop(15.5, 0)),
                    ),
                )
                if (style.getLayer(below) != null) style.addLayerAbove(layer, below) else addBelowPuck(style, layer)
            }
            below = id
        }
        // Βελάκια κατεύθυνσης πάνω στη γραμμή (όπως στο Kurviger): φαίνονται από ζουμ 12 και μετά.
        style.addImage(ARROW, arrow())
        if (style.getLayer(L_ARROWS) == null) {
            val layer = SymbolLayer(L_ARROWS, SRC_ROUTE).withProperties(
                PropertyFactory.symbolPlacement(Property.SYMBOL_PLACEMENT_LINE),
                PropertyFactory.symbolSpacing(110f),
                PropertyFactory.iconImage(ARROW),
                PropertyFactory.iconSize(0.55f),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true),
                PropertyFactory.iconRotationAlignment(Property.ICON_ROTATION_ALIGNMENT_MAP),
                PropertyFactory.iconPitchAlignment(Property.ICON_PITCH_ALIGNMENT_MAP),
            )
            layer.minZoom = 12f
            if (style.getLayer(below) != null) style.addLayerAbove(layer, below) else addBelowPuck(style, layer)
        }
        // Αριθμοί πάνω στις στάσεις (1, 2, 3…).
        if (style.getLayer(L_STOP_NUM) == null) {
            val layer = SymbolLayer(L_STOP_NUM, SRC_DEST).withProperties(
                PropertyFactory.textField(Expression.get("n")),
                PropertyFactory.textFont(arrayOf("Noto Sans Bold")),
                PropertyFactory.textSize(12f),
                PropertyFactory.textAllowOverlap(true),
                PropertyFactory.textIgnorePlacement(true),
            ).withFilter(Expression.has("n"))
            if (style.getLayer(L_DEST) != null) style.addLayerAbove(layer, L_DEST) else addBelowPuck(style, layer)
        }
        installAlternatives(style, c)
        recolor(style, c)
    }

    /**
     * Πάχος γραμμής ανάλογα με το ζουμ: κοντά ([full] στο 16+), από μακριά λεπταίνει
     * για να μη «σκεπάζει» τους δρόμους γύρω.
     */
    fun zoomWidth(full: Float, dirtAware: Boolean = false): Expression {
        // Στους χωματόδρομους (κομμάτια με dirt=true) η γραμμή είναι 25% πιο λεπτή.
        fun w(v: Float): Expression = if (!dirtAware) Expression.literal(v) else Expression.product(
            Expression.literal(v),
            // Όχι match: δεν δέχεται true/false ως τιμή, και τότε όλη η γραμμή έπεφτε στο 1 px.
            Expression.switchCase(Expression.bool(Expression.get("dirt"), Expression.literal(false)), Expression.literal(0.75f), Expression.literal(1f)),
        )
        return Expression.interpolate(
            Expression.exponential(1.5f), Expression.zoom(),
            // Από μακριά ~30% πιο χοντρή από πριν (να φαίνεται στην προεπισκόπηση), κοντά ίδια.
            // Από πολύ μακριά (όλη η Ελλάδα, προεπισκόπηση) δεν λεπταίνει άλλο: ~7 px, να φαίνεται.
            Expression.stop(9, w(full * 0.4f)),
            Expression.stop(11, w(full * 0.48f)),
            Expression.stop(13, w(full * 0.62f)),
            Expression.stop(15, w(full * 0.8f)),
            Expression.stop(16.5, w(full)),
        )
    }

    /**
     * Η γραμμή της διαδρομής σε κομμάτια: χωματόδρομος (dirt=true) ή όχι, για να λεπταίνει μόνο εκεί.
     * [pts] με τα μέτρα τους από την αρχή ([alongOf]). Χωρίς χωματόδρομο: μία γραμμή, όπως πριν.
     */
    private fun routeGeo(route: Route, pts: List<LatLon>, alongOf: (Int) -> Double): FeatureCollection {
        fun line(p: List<LatLon>) = LineString.fromLngLats(p.map { Point.fromLngLat(it.lon, it.lat) })
        val kinds = route.roadKinds
        if (kinds.none { it.second == app.motonav.routing.RoadKind.DIRT }) return FeatureCollection.fromFeatures(listOf(Feature.fromGeometry(line(pts))))
        val out = ArrayList<Feature>()
        var k = 0
        fun dirtAt(m: Double): Boolean {
            while (k < kinds.size - 1 && kinds[k].first < m) k++
            return kinds[k].second == app.motonav.routing.RoadKind.DIRT
        }
        var run = arrayListOf(pts[0])
        var runDirt = dirtAt(alongOf(0) + 0.5)
        for (i in 1 until pts.size) {
            // Το κομμάτι i-1 → i ανήκει στο είδος του μέσου του.
            val d = dirtAt((alongOf(i - 1) + alongOf(i)) / 2)
            if (d != runDirt && run.size >= 2) {
                out += Feature.fromGeometry(line(run)).apply { addBooleanProperty("dirt", runDirt) }
                run = arrayListOf(pts[i - 1])
            }
            runDirt = d
            run.add(pts[i])
        }
        if (run.size >= 2) out += Feature.fromGeometry(line(run)).apply { addBooleanProperty("dirt", runDirt) }
        return FeatureCollection.fromFeatures(out)
    }

    private const val L_ARROWS = "moto-route-arrows"
    private const val L_STOP_NUM = "moto-stop-num"
    private const val ARROW = "moto-route-arrow"

    /** Σεβρόν «›» που δείχνει προς τα πάνω (το MapLibre το στρίβει με τη γραμμή). */
    private fun arrow(): android.graphics.Bitmap {
        val w = 40
        val h = 40
        val bmp = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
        val cv = android.graphics.Canvas(bmp)
        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xCC1B1B27.toInt()
            style = android.graphics.Paint.Style.STROKE
            strokeWidth = 7f
            strokeCap = android.graphics.Paint.Cap.ROUND
            strokeJoin = android.graphics.Paint.Join.ROUND
        }
        // Η γραμμή πάει «προς τα δεξιά» στη θέση του συμβόλου: το βελάκι κοιτάει δεξιά.
        val path = android.graphics.Path().apply {
            moveTo(12f, 8f)
            lineTo(28f, 20f)
            lineTo(12f, 32f)
        }
        cv.drawPath(path, p)
        return bmp
    }

    private const val SRC_JAM = "moto-jam-src-"
    private const val L_JAM = "moto-jam-line-"
    const val JAM_SLOW = 0xFFF29900.toInt()     // πορτοκαλί: αργά
    const val JAM_HEAVY = 0xFFE53935.toInt()    // κόκκινο: πολύ αργά
    const val JAM_STOPPED = 0xFF8E1B1B.toInt()  // σκούρο κόκκινο: σταματημένα / κλειστό
    private val JAM_COLORS = listOf(JAM_SLOW, JAM_HEAVY, JAM_STOPPED)

    /** Το χρώμα «σβήνει» στις άκρες και δένει με τη γραμμή της διαδρομής. */
    private fun fade(color: Int): Expression {
        val r = android.graphics.Color.red(color)
        val g = android.graphics.Color.green(color)
        val b = android.graphics.Color.blue(color)
        return Expression.interpolate(
            Expression.linear(), Expression.lineProgress(),
            Expression.stop(0.0, Expression.rgba(r, g, b, 0f)),
            Expression.stop(0.3, Expression.rgba(r, g, b, 0.9f)),
            Expression.stop(0.7, Expression.rgba(r, g, b, 0.9f)),
            Expression.stop(1.0, Expression.rgba(r, g, b, 0f)),
        )
    }

    /** Η γραμμή μας βάφεται εκεί που έχει κίνηση, όπως στο Google Maps. Μόνο μπροστά από το fromM. */
    fun setTraffic(style: Style, route: Route?, jams: List<RouteJam>, fromM: Double) {
        val merged = if (route == null) emptyList() else RouteJam.merge(jams)
        for (level in 1..3) {
            val src = style.getSource(SRC_JAM + level) as? GeoJsonSource ?: continue
            val features = merged.filter { it.level == level }.mapNotNull { j ->
                val a = maxOf(j.fromM, fromM)
                if (j.toM - a < 5.0) return@mapNotNull null
                val pts = route!!.slice(a, j.toM)
                if (pts.size < 2) return@mapNotNull null
                Feature.fromGeometry(LineString.fromLngLats(pts.map { Point.fromLngLat(it.lon, it.lat) })).apply {
                    addNumberProperty("len", j.toM - a)
                }
            }
            src.setGeoJson(FeatureCollection.fromFeatures(features))
        }
    }

    fun recolor(style: Style, c: AppColors) {

        (style.getLayer(L_ALT_LABEL) as? SymbolLayer)?.setProperties(PropertyFactory.textColor(c.map.text.toArgb()))
        style.addImage(BUBBLE, bubble(c))
        val line = marker.lineColor ?: c.accent.toArgb()
        val edge = marker.lineOutlineColor ?: c.map.bg.toArgb()
        (style.getLayer(L_CASING) as? LineLayer)?.setProperties(
            PropertyFactory.lineColor(edge),
            PropertyFactory.lineWidth(zoomWidth(18f + 2 * marker.lineOutlineDp, dirtAware = true)),
            PropertyFactory.lineOpacity(if (marker.lineOutlineDp <= 0f) 0f else 1f),
        )
        (style.getLayer(L_LINE) as? LineLayer)?.setProperties(PropertyFactory.lineColor(line))
        // Εναλλακτικές: συμπαγές «ξεθωριασμένο» χρώμα (38% γραμμή + 62% φόντο), όχι διαφάνεια.
        // Με διαφάνεια, όπου πέφτουν η μία πάνω στην άλλη (ή στις γωνίες) το χρώμα διπλασιάζεται και «ασπρίζει».
        (style.getLayer(L_ALT) as? LineLayer)?.setProperties(
            PropertyFactory.lineColor(blend(line, c.map.bg.toArgb(), 0.38f)),
            PropertyFactory.lineOpacity(1f),
        )
        (style.getLayer(L_DEST) as? CircleLayer)?.setProperties(
            PropertyFactory.circleColor(c.accent.toArgb()),
            PropertyFactory.circleStrokeColor(c.map.bg.toArgb()),
        )
        (style.getLayer(L_STOP_NUM) as? SymbolLayer)?.setProperties(PropertyFactory.textColor(android.graphics.Color.WHITE))
    }

    fun setRoute(style: Style, route: Route?) {
        trimRoute = null
        val src = style.getSource(SRC_ROUTE) as? GeoJsonSource ?: return
        if (route == null) {
            src.setGeoJson(FeatureCollection.fromFeatures(emptyList<Feature>()))
        } else {
            if (route.points.size >= 2) src.setGeoJson(routeGeo(route, route.points) { route.cumulative[it] })
        }
    }

    /** Μόνο ό,τι μένει: από το σημείο σου πάνω στη γραμμή ως τον προορισμό. */
    fun setRemaining(style: Style, route: Route, segIndex: Int, snapped: LatLon?) {
        val src = style.getSource(SRC_ROUTE) as? GeoJsonSource ?: return
        val from = (segIndex + 1).coerceIn(0, route.points.size)
        val pts = buildList {
            if (snapped != null) add(snapped)
            addAll(route.points.subList(from, route.points.size))
        }
        if (pts.size < 2) {
            src.setGeoJson(FeatureCollection.fromFeatures(emptyList<Feature>()))
            return
        }
        val off = pts.size - (route.points.size - from)
        val startM = route.cumulative[from.coerceAtMost(route.points.size - 1)]
        src.setGeoJson(routeGeo(route, pts) { i -> if (i < off) startM - 1.0 else route.cumulative[from + i - off] })
    }

    /**
     * Η γραμμή ξεκινάει ακριβώς εκεί που είναι το βελάκι ([alongM] μέτρα από την αρχή), για να μην
     * «ξεκολλάει» το βελάκι από τη γραμμή (μπροστά ή πίσω της) όσο προχωράει ανάμεσα στα στίγματα.
     */
    private var trimRoute: Route? = null
    private var trimAlong = 0.0
    private var trimAt = 0L

    fun setRemainingAlong(style: Style, route: Route, alongM: Double) {
        val src = style.getSource(SRC_ROUTE) as? GeoJsonSource ?: return
        val cum = route.cumulative
        if (route.points.size < 2) return
        val a = alongM.coerceIn(0.0, route.lengthM)
        // Όχι σε κάθε καρέ: κάθε φορά ξαναστέλνεται όλη η γραμμή, και η νέα μηχανή χάρτη την ξαναχτίζει
        // σε κομμάτια (φαινόταν να αναβοσβήνει): εκεί κάθε μισό δευτερόλεπτο και μόνο αν προχώρησες ≥ 8 m.
        // Η κανονική μηχανή: σε κάθε ενημέρωση.
        val now = android.os.SystemClock.elapsedRealtime()
        if (route === trimRoute && (now - trimAt < Engine.TRIM_MS || kotlin.math.abs(a - trimAlong) < Engine.TRIM_M)) return
        trimRoute = route
        trimAlong = a
        trimAt = now
        // Πρώτο σημείο ΜΕΤΑ από το βελάκι.
        var lo = 0
        var hi = cum.size - 1
        while (lo < hi) {
            val mid = (lo + hi) / 2
            if (cum[mid] <= a) lo = mid + 1 else hi = mid
        }
        val head = route.pointAt(a)
        val pts = buildList {
            add(head)
            if (cum[lo] > a) addAll(route.points.subList(lo, route.points.size))
        }
        if (pts.size < 2) {
            src.setGeoJson(FeatureCollection.fromFeatures(emptyList<Feature>()))
            return
        }
        src.setGeoJson(routeGeo(route, pts) { i -> if (i == 0) a else route.cumulative[lo + i - 1] })
    }

    private const val SRC_ALT = "moto-alt"
    private const val SRC_ALT_LABEL = "moto-alt-label"
    const val L_ALT = "moto-alt-line"
    const val L_ALT_LABEL = "moto-alt-bubble"
    private const val BUBBLE = "moto-bubble"

    /** Εναλλακτικές: ξεθωριασμένη γραμμή κάτω από την κύρια, και «συννεφάκι» με τη διαφορά χρόνου. */
    private fun installAlternatives(style: Style, c: AppColors) {
        if (style.getSource(SRC_ALT) == null) style.addSource(GeoJsonSource(SRC_ALT))
        if (style.getSource(SRC_ALT_LABEL) == null) style.addSource(GeoJsonSource(SRC_ALT_LABEL))
        style.addImage(BUBBLE, bubble(c))
        if (style.getLayer(L_ALT) == null) {
            val layer = LineLayer(L_ALT, SRC_ALT).withProperties(
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
                PropertyFactory.lineWidth(zoomWidth(12f)),
            )
            if (style.getLayer(L_CASING) != null) style.addLayerBelow(layer, L_CASING) else addBelowPuck(style, layer)
        }
        if (style.getLayer(L_ALT_LABEL) == null) {
            addBelowPuck(
                style,
                SymbolLayer(L_ALT_LABEL, SRC_ALT_LABEL).withProperties(
                    PropertyFactory.textField(Expression.get("label")),
                    PropertyFactory.textFont(arrayOf("Noto Sans Regular")),
                    PropertyFactory.textSize(15f),
                    PropertyFactory.iconImage(BUBBLE),
                    PropertyFactory.iconTextFit(Property.ICON_TEXT_FIT_BOTH),
                    PropertyFactory.iconTextFitPadding(arrayOf(5f, 10f, 5f, 10f)),
                    PropertyFactory.iconAllowOverlap(true),
                    PropertyFactory.textAllowOverlap(true),
                    PropertyFactory.iconIgnorePlacement(true),
                    PropertyFactory.textIgnorePlacement(true),
                ),
            )
        }
    }

    /** a·t + b·(1−t), αδιαφανές. */
    fun blend(a: Int, b: Int, t: Float): Int {
        fun ch(x: Int, y: Int) = (x * t + y * (1 - t)).toInt().coerceIn(0, 255)
        return android.graphics.Color.rgb(
            ch(android.graphics.Color.red(a), android.graphics.Color.red(b)),
            ch(android.graphics.Color.green(a), android.graphics.Color.green(b)),
            ch(android.graphics.Color.blue(a), android.graphics.Color.blue(b)),
        )
    }

    /** Στρογγυλεμένο κουτάκι στα χρώματα του θέματος (τεντώνεται γύρω από το κείμενο). */
    private fun bubble(c: AppColors): android.graphics.Bitmap {
        val w = 96
        val h = 56
        val bmp = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
        val cv = android.graphics.Canvas(bmp)
        val fill = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = c.map.surface.toArgb() }
        val stroke = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = c.outline.toArgb()
            style = android.graphics.Paint.Style.STROKE
            strokeWidth = 3f
        }
        val rect = android.graphics.RectF(2f, 2f, w - 2f, h - 2f)
        cv.drawRoundRect(rect, 18f, 18f, fill)
        cv.drawRoundRect(rect, 18f, 18f, stroke)
        return bmp
    }

    fun setAlternatives(style: Style, alts: List<app.motonav.routing.Alternative>, mainS: Double?) {
        val lines = style.getSource(SRC_ALT) as? GeoJsonSource ?: return
        val labels = style.getSource(SRC_ALT_LABEL) as? GeoJsonSource ?: return
        // Τα «+1′» πάνω από κάμερες και σημεία (που μπαίνουν στον χάρτη μετά): ξανά στην κορυφή, κάτω από το βελάκι.
        style.getLayer(L_ALT_LABEL)?.let { l -> if (alts.isNotEmpty()) { style.removeLayer(l); addBelowPuck(style, l) } }
        lines.setGeoJson(FeatureCollection.fromFeatures(alts.mapIndexed { i, a ->
            Feature.fromGeometry(LineString.fromLngLats(a.route.points.map { Point.fromLngLat(it.lon, it.lat) })).apply {
                addNumberProperty("idx", i)
            }
        }))
        labels.setGeoJson(FeatureCollection.fromFeatures(if (mainS == null) emptyList() else alts.mapIndexed { i, a ->
            Feature.fromGeometry(Point.fromLngLat(a.labelAt.lon, a.labelAt.lat)).apply {
                addNumberProperty("idx", i)
                addStringProperty("label", app.motonav.routing.Alternatives.deltaLabel(a.route.durationS, mainS))
            }
        }))
    }

    fun setDestination(style: Style, dest: LatLon?, stops: List<LatLon> = emptyList()) {
        val src = style.getSource(SRC_DEST) as? GeoJsonSource ?: return
        val numbered = stops.size >= 1
        val features = stops.mapIndexed { i, it ->
            Feature.fromGeometry(Point.fromLngLat(it.lon, it.lat)).apply { if (numbered) addStringProperty("n", "${i + 1}") }
        } + listOfNotNull(dest).map { Feature.fromGeometry(Point.fromLngLat(it.lon, it.lat)) }
        src.setGeoJson(FeatureCollection.fromFeatures(features))
    }

    private const val SRC_GAP = "moto-route-gap"
    private const val L_GAP = "moto-route-gap-line"

    /** Διακεκομμένη γραμμή εκεί που δεν υπάρχει δρόμος ως το σημείο (μόνο για κενά > 30 m). */
    fun setGap(style: Style, pairs: List<Pair<LatLon, LatLon>>) {
        if (style.getSource(SRC_GAP) == null) style.addSource(GeoJsonSource(SRC_GAP))
        if (style.getLayer(L_GAP) == null) {
            val layer = LineLayer(L_GAP, SRC_GAP).withProperties(
                PropertyFactory.lineColor(marker.lineColor ?: android.graphics.Color.parseColor("#4F8CFF")),
                PropertyFactory.lineWidth(zoomWidth(7f)),
                PropertyFactory.lineDasharray(arrayOf(1.2f, 1.2f)),
                PropertyFactory.lineCap(Property.LINE_CAP_BUTT),
            )
            if (style.getLayer(L_DEST) != null) style.addLayerBelow(layer, L_DEST) else addBelowPuck(style, layer)
        }
        val features = pairs.filter { (a, b) -> app.motonav.geo.Geo.distance(a, b) > 30.0 }.map { (a, b) ->
            Feature.fromGeometry(LineString.fromLngLats(listOf(Point.fromLngLat(a.lon, a.lat), Point.fromLngLat(b.lon, b.lat))))
        }
        (style.getSource(SRC_GAP) as? GeoJsonSource)?.setGeoJson(FeatureCollection.fromFeatures(features))
    }

    private fun addBelowPuck(style: Style, layer: Layer) {
        val below = LocationComponentConstants.SHADOW_LAYER
        if (style.getLayer(below) != null) style.addLayerBelow(layer, below) else style.addLayer(layer)
    }
}

/**
 * Κίνηση: διανυσματικά πλακίδια ροής TomTom (layer «Traffic flow», traffic_level 0 = σταματημένα, 1 = κανονικά).
 * Ζωγραφίζουμε μόνο ό,τι κινείται αργά, ως λεπτή γραμμή πάνω στην άκρη του δρόμου:
 * κάθε κατεύθυνση είναι ξεχωριστή γραμμή, και με θετικό offset πέφτει στη δική της πλευρά.
 * Κόκκινο < 40% της κανονικής ταχύτητας, πορτοκαλί < 75%.
 */
object TrafficLayer {
    private const val SRC = "moto-traffic"
    private const val LAYER = "moto-traffic-layer"

    fun set(style: Style, key: String?, dark: Boolean) {
        remove(style)
        if (key.isNullOrBlank()) return
        style.addSource(VectorSource(SRC, TileSet("2.2.0", TomTomClient.flowVectorTileUrl(key))))
        val zoom = Expression.zoom()
        val layer = LineLayer(LAYER, SRC)
            .withSourceLayer("Traffic flow")
            .withFilter(Expression.lt(Expression.get("traffic_level"), 0.75))
            .withProperties(
                PropertyFactory.lineColor(
                    Expression.step(
                        Expression.get("traffic_level"),
                        Expression.color(android.graphics.Color.parseColor(if (dark) "#FF4D4D" else "#D32F2F")),
                        Expression.stop(0.4, Expression.color(android.graphics.Color.parseColor(if (dark) "#FFA23A" else "#EF6C00"))),
                    )
                ),
                PropertyFactory.lineWidth(
                    Expression.interpolate(
                        Expression.linear(), zoom,
                        // Πάνω στον δρόμο και σχεδόν όσο φαρδύς είναι (όπως τα χρώματα κλίσης στη γραμμή).
                        Expression.stop(10, 2.0f), Expression.stop(13, 3.5f), Expression.stop(15, 6.0f), Expression.stop(18, 12.0f),
                    )
                ),
                // Λίγο δεξιά από τον άξονα, μέσα στον δρόμο (≈ 1/3 του πλάτους του): κάθε κατεύθυνση στη δική της
                // λωρίδα. Οι δρόμοι του TomTom και του OpenStreetMap διαφέρουν μερικά μέτρα, οπότε μεγαλύτερο
                // offset έβγαζε τη γραμμή έξω από τον δρόμο.
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
                PropertyFactory.lineOpacity(0.95f),
            )
        // Πάνω από όλους τους δρόμους (και τα χρώματά τους), κάτω από τη γραμμή της διαδρομής και τα ονόματα.
        val below = "moto-route-casing".takeIf { style.getLayer(it) != null } ?: MapContrast.firstLabelLayerId(style) ?: "moto-route-casing"
        if (style.getLayer(below) != null) style.addLayerBelow(layer, below) else style.addLayer(layer)
    }

    fun remove(style: Style) {
        style.getLayer(LAYER)?.let { style.removeLayer(it) }
        style.getSource(SRC)?.let { style.removeSource(it) }
    }
}

/** Παλιά διαδρομή από το ημερολόγιο: γαλάζια διακεκομμένη γραμμή. */
object TrackLayer {
    private const val SRC = "moto-track"
    private const val LAYER = "moto-track-layer"

    fun set(style: Style, pts: List<LatLon>?) {
        if (style.getSource(SRC) == null) style.addSource(GeoJsonSource(SRC))
        if (style.getLayer(LAYER) == null) {
            val layer = LineLayer(LAYER, SRC).withProperties(
                PropertyFactory.lineColor(android.graphics.Color.parseColor("#8AB4F8")),
                PropertyFactory.lineWidth(5f),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
                PropertyFactory.lineDasharray(arrayOf(1.5f, 1.2f)),
            )
            val below = LocationComponentConstants.SHADOW_LAYER
            if (style.getLayer(below) != null) style.addLayerBelow(layer, below) else style.addLayer(layer)
        }
        val src = style.getSource(SRC) as? GeoJsonSource ?: return
        if (pts == null || pts.size < 2) {
            src.setGeoJson(FeatureCollection.fromFeatures(emptyList<Feature>()))
        } else {
            src.setGeoJson(Feature.fromGeometry(LineString.fromLngLats(pts.map { Point.fromLngLat(it.lon, it.lat) })))
        }
    }
}

/** Κάμερες στον χάρτη: μικροί κίτρινοι κύκλοι με σκούρο περίγραμμα (από ζουμ 10). */
object CameraLayer {
    private const val SRC = "moto-cameras"
    const val LAYER = "moto-cameras-layer"

    fun set(style: Style, cams: List<app.motonav.cameras.SpeedCamera>) {
        if (style.getSource(SRC) == null) style.addSource(GeoJsonSource(SRC))
        if (style.getLayer(LAYER) == null) {
            val layer = CircleLayer(LAYER, SRC).withProperties(
                PropertyFactory.circleRadius(
                    Expression.interpolate(
                        Expression.linear(), Expression.zoom(),
                        // Πιο μικρές από πριν (ήταν 2.5 → 8): στο ξεζουμαρισμένο να μη γεμίζει ο χάρτης κουκκίδες.
                        Expression.stop(10, 1.6f), Expression.stop(13, 2.6f), Expression.stop(15, 4f), Expression.stop(18, 6.5f),
                    )
                ),
                PropertyFactory.circleColor(android.graphics.Color.parseColor("#FFD23F")),
                PropertyFactory.circleStrokeColor(android.graphics.Color.parseColor("#07080B")),
                PropertyFactory.circleStrokeWidth(
                    Expression.interpolate(Expression.linear(), Expression.zoom(), Expression.stop(10, 1f), Expression.stop(15, 1.5f), Expression.stop(18, 2f)),
                ),
            )
            layer.minZoom = 10f
            val below = LocationComponentConstants.SHADOW_LAYER
            if (style.getLayer(below) != null) style.addLayerBelow(layer, below) else style.addLayer(layer)
        }
        (style.getSource(SRC) as? GeoJsonSource)?.setGeoJson(
            FeatureCollection.fromFeatures(cams.map {
                Feature.fromGeometry(Point.fromLngLat(it.lon, it.lat)).apply {
                    addStringProperty("id", it.id)
                    addStringProperty("src", it.source)
                }
            })
        )
    }
}
