package app.motonav.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.motonav.map.MapBus
import app.motonav.map.OfflineMaps
import app.motonav.ui.theme.LocalAppColors
import app.motonav.ui.theme.MotoType
import app.motonav.ui.theme.Radius
import app.motonav.ui.theme.Space
import app.motonav.ui.theme.Touch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import app.motonav.i18n.tr
import app.motonav.i18n.trf

/** Ρυθμίσεις → Χάρτες χωρίς internet. */
@Composable
fun OfflineMapsScreen(onBack: () -> Unit, onContinue: (() -> Unit)? = null) {
    val c = LocalAppColors.current
    val context = LocalContext.current
    LaunchedEffect(Unit) { OfflineMaps.refresh(context, resume = true) }

    val view = remember { MapBus.visible }
    val areaTiles = view?.let { OfflineMaps.tileCount(it[0], it[1], it[2], it[3], OfflineMaps.AREA_MAX_ZOOM) }
    val greeceTiles = remember {
        val g = OfflineMaps.GREECE
        OfflineMaps.tileCount(g[0], g[1], g[2], g[3], OfflineMaps.GREECE_MAX_ZOOM)
    }
    var confirmDelete by remember { mutableStateOf<String?>(null) }
    fun n(v: Long) = String.format(Locale("el", "GR"), "%,d", v)

    Box(Modifier.fillMaxSize().background(c.base.bg)) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            // Τίτλος και «Πίσω» μένουν πάντα πάνω· κυλάει μόνο το περιεχόμενο.
            Box(Modifier.padding(start = Space.lg, end = Space.lg, top = Space.lg, bottom = Space.sm)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RideIconButton(Icons.AutoMirrored.Filled.ArrowBack, tr("Πίσω"), onBack, size = Touch.min)
                Spacer(Modifier.width(Space.md))
                Text(tr("Χάρτες χωρίς internet"), style = MotoType.title, color = c.base.text)
            }
            }
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(start = Space.lg, end = Space.lg, bottom = Space.lg),
                verticalArrangement = Arrangement.spacedBy(Space.md),
            ) {
            Text(
                tr("Κατέβασέ τα με Wi‑Fi: τα δεδομένα διαδρομών και τους χάρτες. Μετά βγαίνουν διαδρομές και φαίνεται ο χάρτης και χωρίς σήμα. ") +
                    tr("Η αναζήτηση, η κίνηση, ο καιρός, η σκίαση βουνών και οι ισοϋψείς θέλουν internet."),
                style = MotoType.label,
                color = c.base.textMuted,
            )

            RoutingDataSection()

            Text(tr("Χάρτες"), style = MotoType.title, color = c.base.text)

            TextChoice(
                trf("Όλη η Ελλάδα · κύριοι δρόμοι και πόλεις ({0} κομμάτια)", n(greeceTiles)),
                selected = false,
                onClick = { if (!OfflineMaps.busy) OfflineMaps.download(context, tr("Ελλάδα (κύριοι δρόμοι)"), OfflineMaps.GREECE, OfflineMaps.GREECE_MAX_ZOOM) },
                modifier = Modifier.fillMaxWidth(),
            )
            val tooBig = areaTiles == null || areaTiles > OfflineMaps.AREA_MAX_TILES
            TextChoice(
                when {
                    areaTiles == null -> tr("Η περιοχή που βλέπεις · άνοιξε πρώτα τον χάρτη")
                    tooBig -> trf("Η περιοχή που βλέπεις είναι πολύ μεγάλη ({0} κομμάτια). Ζούμαρε πιο κοντά.", n(areaTiles))
                    else -> trf("Η περιοχή που βλέπεις στον χάρτη · όλα τα στενά ({0} κομμάτια)", n(areaTiles))
                },
                selected = !tooBig,
                onClick = {
                    if (!tooBig && !OfflineMaps.busy && view != null) {
                        val stamp = SimpleDateFormat("d/M HH:mm", Locale.US).format(Date())
                        OfflineMaps.download(context, trf("Περιοχή {0}", stamp), view, OfflineMaps.AREA_MAX_ZOOM)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                tr("Για στενά: πήγαινε στον χάρτη, φέρε στην οθόνη την περιοχή που θες (π.χ. όλη την Αττική) και γύρνα εδώ."),
                style = MotoType.label,
                color = c.base.textMuted,
            )

            // Ταξίδι έξω: κύριοι δρόμοι και πόλεις για γειτονικές χώρες.
            var showCountries by remember { mutableStateOf(false) }
            TextChoice(
                if (showCountries) tr("Άλλες χώρες ▴") else tr("Άλλες χώρες (για ταξίδι) ▾"),
                selected = false,
                onClick = { showCountries = !showCountries },
                modifier = Modifier.fillMaxWidth(),
            )
            if (showCountries) {
                app.motonav.search.CountrySearch.progress?.let { Text(it, style = MotoType.label, color = c.base.text) }
                app.motonav.search.CountrySearch.error?.let { Text(it, style = MotoType.label, color = c.accent) }
                Text(
                    tr("Κύριοι δρόμοι και πόλεις, όπως η Ελλάδα, μαζί με τα δεδομένα διαδρομών και την αναζήτηση της χώρας (πόλεις, δρόμοι, ταχυδρομικοί κώδικες): όλα και χωρίς internet."),
                    style = MotoType.label,
                    color = c.base.textMuted,
                )
                OfflineMaps.COUNTRIES.forEach { country ->
                    val b = country.bounds
                    val tiles = remember(country.name) { OfflineMaps.tileCount(b[0], b[1], b[2], b[3], OfflineMaps.GREECE_MAX_ZOOM) }
                    val have = OfflineMaps.saved.any { it.name == country.name }
                    val hasSearch = remember(country.code, app.motonav.search.CountrySearch.version) { app.motonav.search.CountrySearch.has(context, country.code) }
                    TextChoice(
                        when {
                            have && hasSearch -> "${country.name} ✓"
                            have -> trf("{0} ✓ · πάτα για την αναζήτηση", country.name)
                            else -> trf("{0} ({1} κομμάτια)", country.name, n(tiles))
                        },
                        selected = false,
                        onClick = {
                            if (!OfflineMaps.busy && !have) OfflineMaps.download(context, country.name, b, OfflineMaps.GREECE_MAX_ZOOM)
                            // και τα δεδομένα διαδρομών της (μέσα στο Streetwolf, χωρίς την εφαρμογή BRouter)
                            val missing = app.motonav.routing.RoutingData.tilesForBounds(b).filterNot { app.motonav.routing.RoutingData.has(context, it) }
                            if (missing.isNotEmpty()) app.motonav.routing.RoutingData.download(context, missing)
                            // και η αναζήτηση χωρίς internet (πόλεις, δρόμοι, ΤΚ)
                            if (!hasSearch) app.motonav.search.CountrySearch.download(context, country.code, country.name)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // Ενημέρωση: αυτόματα μία φορά τον μήνα με Wi‑Fi, ή τώρα.
            if (OfflineMaps.saved.isNotEmpty()) {
                val last = OfflineMaps.lastUpdate(context)
                Text(
                    if (last == 0L) tr("Ενημερώνονται μόνοι τους μία φορά τον μήνα, με Wi‑Fi.")
                    else tr("Τελευταία ενημέρωση: ") + SimpleDateFormat("d/M/yyyy", Locale.US).format(Date(last)) + tr(" · αυτόματα κάθε μήνα με Wi‑Fi."),
                    style = MotoType.label,
                    color = c.base.textMuted,
                )
                TextChoice(tr("Ενημέρωση τώρα"), selected = false, onClick = { OfflineMaps.updateAll(context) }, modifier = Modifier.fillMaxWidth())
            }

            OfflineMaps.progress?.let {
                Surface(shape = RoundedCornerShape(Radius.md), color = c.base.surface, border = BorderStroke(1.dp, c.accent), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(Space.md)) {
                        Text(tr("Κατεβαίνει. Κράτα την εφαρμογή ανοιχτή."), style = MotoType.label, color = c.base.textMuted)
                        Text(it, style = MotoType.body, color = c.base.text)
                    }
                }
            }
            OfflineMaps.error?.let { Text(it, style = MotoType.label, color = c.base.warning) }

            if (OfflineMaps.saved.isNotEmpty()) Text(tr("Στο κινητό"), style = MotoType.title, color = c.base.text)
            OfflineMaps.saved.forEach { item ->
                Surface(shape = RoundedCornerShape(Radius.md), color = c.base.surface, border = BorderStroke(1.dp, c.outline), modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(Space.md), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                        Column(Modifier.weight(1f)) {
                            Text(item.name, style = MotoType.body, color = c.base.text)
                            Text(
                                trf("{0} κομμάτια · {1} MB", n(item.tiles), item.bytes / 1_000_000) + if (item.complete) "" else tr(" · μισό"),
                                style = MotoType.label,
                                color = if (item.complete) c.base.textMuted else c.base.warning,
                            )
                        }
                        TextChoice(
                            if (confirmDelete == item.name) tr("Οριστικά; Πάτα ξανά") else tr("Σβήσε"),
                            selected = false,
                            onClick = {
                                if (confirmDelete == item.name) {
                                    OfflineMaps.delete(context, item)
                                    // μαζί και η αναζήτηση της χώρας (αν είναι χώρα)
                                    OfflineMaps.COUNTRIES.firstOrNull { it.name == item.name }?.let { app.motonav.search.CountrySearch.delete(context, it.code) }
                                    confirmDelete = null
                                } else confirmDelete = item.name
                            },
                        )
                    }
                }
            }
            // Από τον οδηγό πρώτης χρήσης: «Επόμενο» για να συνεχίσεις τον οδηγό (η λήψη συνεχίζει από πίσω).
            if (onContinue != null) {
                TextChoice(
                    tr("Επόμενο"), selected = true, onClick = onContinue,
                    modifier = Modifier.fillMaxWidth().padding(start = Space.lg, end = Space.lg, bottom = Space.lg),
                )
            }
        }
        }
    }
}

/**
 * Δεδομένα διαδρομών χωρίς internet: τα κατεβάζει το ίδιο το Streetwolf (δεν χρειάζεται η εφαρμογή BRouter).
 * Χωρίς αυτά οι διαδρομές βγαίνουν από τον server του BRouter, με internet.
 */
@Composable
private fun RoutingDataSection() {
    val c = LocalAppColors.current
    val context = LocalContext.current
    val rd = app.motonav.routing.RoutingData
    @Suppress("UNUSED_VARIABLE") val v = rd.version
    val tiles = rd.GREECE
    val have = tiles.count { rd.has(context, it) }
    val remoteMb by androidx.compose.runtime.produceState(0L) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { tiles.sumOf { rd.remoteSize(it) } } / 1_048_576
    }
    var confirmDelete by remember { mutableStateOf(false) }
    Text(tr("Διαδρομές χωρίς internet"), style = MotoType.title, color = c.base.text)
    Text(
        when {
            have == tiles.size -> trf("Ελλάδα: έτοιμα · {0} MB · {1}", rd.sizeBytes(context) / 1_048_576,
                rd.updatedAt(context)?.let { java.text.SimpleDateFormat("d/M/yyyy", Locale.US).format(java.util.Date(it)) } ?: "")
            have > 0 -> trf("Ελλάδα: {0} από {1} κομμάτια", have, tiles.size)
            else -> tr("Δεν έχουν κατέβει ακόμα. Μέχρι τότε οι διαδρομές βγαίνουν με internet (ή από την εφαρμογή BRouter, αν την έχεις).")
        },
        style = MotoType.label, color = c.base.textMuted,
    )
    val busyText = rd.progress
    TextChoice(
        when {
            busyText != null -> busyText
            have < tiles.size -> if (remoteMb > 0) trf("Κατέβασε δεδομένα διαδρομών Ελλάδας (~{0} MB)", remoteMb) else tr("Κατέβασε δεδομένα διαδρομών Ελλάδας")
            else -> tr("Ενημέρωση δεδομένων διαδρομών")
        },
        selected = have < tiles.size && busyText == null,
        onClick = { if (!rd.busy) rd.download(context, tiles) },
        modifier = Modifier.fillMaxWidth(),
    )
    if (have > 0 && busyText == null) TextChoice(
        if (confirmDelete) tr("Σίγουρα; Πάτα ξανά") else tr("Σβήσε δεδομένα διαδρομών"),
        selected = false,
        onClick = { if (confirmDelete) { rd.delete(context, tiles); confirmDelete = false } else confirmDelete = true },
        modifier = Modifier.fillMaxWidth(),
    )
    rd.error?.let { Text(it, style = MotoType.label, color = c.base.danger) }
}
