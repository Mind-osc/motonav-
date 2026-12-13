@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)

package app.motonav.ui

import androidx.compose.foundation.BorderStroke
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import app.motonav.R
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.motonav.geo.Geo
import app.motonav.geo.LatLon
import app.motonav.search.Category
import app.motonav.search.Place
import app.motonav.search.PlaceSearch
import kotlinx.coroutines.launch
import app.motonav.ui.theme.LocalAppColors
import app.motonav.ui.theme.MotoType
import app.motonav.ui.theme.Radius
import app.motonav.ui.theme.Space
import app.motonav.ui.theme.Touch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt
import app.motonav.i18n.tr
import app.motonav.i18n.trf

private const val TYPING_LOCK_KMH = 10f

/** S02 Αναζήτηση. Γράφεις ή διαλέγεις κατηγορία, πατάς αποτέλεσμα, γίνεται προορισμός. */
@Composable
fun SearchScreen(
    near: LatLon?,
    speedKmh: Float?,
    recents: List<Place>,
    onPick: (Place) -> Unit,
    onBack: () -> Unit,
    tomtomKey: String = "",
    /** true: το πληκτρολόγιο ανοίγει μόλις ανοίξει η αναζήτηση. false: μόνο όταν πατήσεις στο πεδίο. */
    autoKeyboard: Boolean = false,
    home: Place? = null,
    work: Place? = null,
    favorites: List<Place> = emptyList(),
    onSetHome: (Place) -> Unit = {},
    onSetWork: (Place) -> Unit = {},
    onClearHome: () -> Unit = {},
    onClearWork: () -> Unit = {},
    onToggleFavorite: (Place) -> Unit = {},
    /** true: διαλέγεις ενδιάμεση στάση, όχι προορισμό. */
    stopMode: Boolean = false,
    /** Κυκλική βόλτα τόσων ωρών από εδώ που είσαι. */
    onLoop: (Int) -> Unit = {},
    onOpenOffline: () -> Unit = {},
    /** Οι τελευταίες διαδρομές που ξεκίνησες: πάτημα = ίδια διαδρομή ξανά. */
    history: List<app.motonav.nav.NavSession.HistoryEntry> = emptyList(),
    onReplay: (app.motonav.nav.NavSession.HistoryEntry) -> Unit = {},
    /** Διαδρομές που κράτησες με όνομα: πάτημα = «Ακολούθησε» ακριβώς την ίδια. */
    savedRoutes: List<app.motonav.trips.SavedRoute> = emptyList(),
    onFollowSaved: (app.motonav.trips.SavedRoute) -> Unit = {},
    /** Αποτελέσματα κατηγορίας (π.χ. Καφές) και στον χάρτη, πάνω από το φύλλο. */
    onMapResults: (List<Place>) -> Unit = {},
    /** Πάτημα στον χάρτη με αποτελέσματα κατηγορίας: κλείνει το φύλλο και μένουν τα σημεία στον χάρτη (όνομα, λίστα). */
    onBrowseMap: (String, List<Place>) -> Unit = { _, _ -> },
    /** Η λίστα της κατηγορίας άνοιξε (true) ή έμεινε μόνο το βελάκι (false): ο χάρτης κρατάει χώρο ανάλογα. */
    onCategoryList: (Boolean) -> Unit = {},
    /** Δικές σου συντομεύσεις (όνομα + εικονίδιο) στην κάτω σειρά, μετά το Σπίτι / Δουλειά. */
    shortcuts: List<Place> = emptyList(),
    onAddShortcut: (Place) -> Unit = {},
    onRemoveShortcut: (Place) -> Unit = {},
    onClearHistory: () -> Unit = {},
    onClearRecents: () -> Unit = {},
) {
    val c = LocalAppColors.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val search = remember(tomtomKey) { PlaceSearch(tomtomKey) }
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = remember { FocusRequester() }

    var query by remember { mutableStateOf("") }
    // Το πεδίο κρατάει και τη θέση του κέρσορα: μετά τη συμπλήρωση λέξης πάει στο τέλος.
    var fieldTv by remember { mutableStateOf(androidx.compose.ui.text.input.TextFieldValue("")) }
    LaunchedEffect(query) {
        if (fieldTv.text != query) fieldTv = androidx.compose.ui.text.input.TextFieldValue(query, androidx.compose.ui.text.TextRange(query.length))
    }
    remember { SearchRadius.load(context) }
    // Πλήρης αναζήτηση (και με Nominatim) μόνο με «Αναζήτηση» στο πληκτρολόγιο ή με φωνή:
    // το Nominatim δεν επιτρέπει αναζήτηση σε κάθε γράμμα.
    var thoroughFor by remember { mutableStateOf<String?>(null) }
    // «Αναζήτηση» στο πληκτρολόγιο: μόλις έρθουν τα αποτελέσματα, κατευθείαν στον χάρτη (αν υπάρχουν κοντά σου).
    var goMap by remember { mutableStateOf(false) }
    var goMapReady by remember { mutableStateOf(false) }
    var category by remember { mutableStateOf<Category?>(null) }
    var results by remember { mutableStateOf<List<Place>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var searchedOnce by remember { mutableStateOf(false) }
    // Το μέρος που διάλεξες: μπαίνει στο πεδίο για να το δεις/διορθώσεις, και μετά «Πάμε».
    var selected by remember { mutableStateOf<Place?>(null) }
    var selectedText by remember { mutableStateOf("") }
    var voiceError by remember { mutableStateOf<String?>(null) }
    var editSaved by remember { mutableStateOf<String?>(null) }
    var editShortcut by remember { mutableStateOf<Place?>(null) }
    var addShortcutFor by remember { mutableStateOf<Place?>(null) }
    var loopOpen by remember { mutableStateOf(false) }
    // Κατηγορία (π.χ. Βενζίνη): πρώτα ο χάρτης με τον κύκλο και τις καρφίτσες· η λίστα ανοίγει με το βελάκι.
    var catListOpen by remember { mutableStateOf(false) }
    val fieldInteraction = remember { MutableInteractionSource() }

    val choose: (Place) -> Unit = { place ->
        val text = listOf(place.name, place.detail).filter { it.isNotBlank() }.joinToString(", ")
        selected = place
        selectedText = text
        query = text
        keyboard?.hide()
    }

    // Φωνητική αναζήτηση (αναγνώριση ομιλίας του κινητού, ελληνικά). Δουλεύει και εν κινήσει.
    val voice = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val text = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (res.resultCode == Activity.RESULT_OK && !text.isNullOrBlank()) {
            category = null
            selected = null
            query = text
            thoroughFor = text
        }
    }
    val startVoice = {
        voiceError = null
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "el-GR")
            .putExtra(RecognizerIntent.EXTRA_PROMPT, tr("Πες διεύθυνση ή μέρος"))
        try {
            voice.launch(intent)
        } catch (_: ActivityNotFoundException) {
            voiceError = tr("Δεν βρέθηκε αναγνώριση ομιλίας στο κινητό (Google).")
        }
    }

    // Από φωτογραφία (όπως στο iGO): διαλέγεις φωτογραφία, πάμε εκεί που τραβήχτηκε.
    val photoScope = androidx.compose.runtime.rememberCoroutineScope()
    var photoBusy by remember { mutableStateOf(false) }
    val photo = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        photoBusy = true
        voiceError = null
        photoScope.launch {
            val ll = app.motonav.search.PhotoLocation.read(context, uri)
            if (ll == null) {
                voiceError = tr("Η φωτογραφία δεν έχει τοποθεσία. Πρέπει να έχει τραβηχτεί με ανοιχτό GPS (όσες ήρθαν από WhatsApp, Viber ή Facebook δεν έχουν).")
            } else {
                val addr = runCatching { search.reverse(ll) }.getOrNull()
                category = null
                choose(Place(tr("Φωτογραφία"), addr ?: String.format(java.util.Locale.US, "%.5f, %.5f", ll.lat, ll.lon), ll.lat, ll.lon))
            }
            photoBusy = false
        }
    }
    val mediaLoc = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { photo.launch("image/*") }
    val pickPhoto: () -> Unit = {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q &&
            androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_MEDIA_LOCATION) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) mediaLoc.launch(android.Manifest.permission.ACCESS_MEDIA_LOCATION)
        else photo.launch("image/*")
    }

    val moving = (speedKmh ?: 0f) > TYPING_LOCK_KMH

    // Πληκτρολόγιο: εστίαση και ρητό άνοιγμα. Μόνο η εστίαση δεν το ανοίγει πάντα,
    // και μετά ένα πάτημα στο ήδη εστιασμένο πεδίο δεν έκανε τίποτα.
    LaunchedEffect(Unit) {
        if (!moving && autoKeyboard) {
            delay(250)
            runCatching { focus.requestFocus() }
            keyboard?.show()
        }
    }
    LaunchedEffect(fieldInteraction) {
        fieldInteraction.interactions.collect { i ->
            if (i is PressInteraction.Release && !moving) keyboard?.show()
        }
    }

    // Αναζήτηση κειμένου: περιμένει να σταματήσεις να γράφεις 0,4 s.
    LaunchedEffect(query, thoroughFor) {
        if (category != null) return@LaunchedEffect
        val thorough = thoroughFor != null && thoroughFor == query
        if (selected != null && query == selectedText) return@LaunchedEffect
        if (query.trim().length < 2) {
            results = emptyList(); error = null; loading = false; searchedOnce = false
            return@LaunchedEffect
        }
        if (!thorough) delay(400)
        loading = true; error = null
        try {
            results = search.text(query, near, thorough)
            searchedOnce = true
            if (thorough && goMap) goMapReady = true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = app.motonav.net.friendlyError(e)
        } finally {
            loading = false
        }
    }

    // Ο κύκλος ακτίνας στον χάρτη ακολουθεί την κατηγορία που ψάχνεις.
    LaunchedEffect(category) {
        SearchRadius.category = category
        if (category != null) SearchRadius.center = near
    }
    // Κατηγορία κοντά σου, μέσα στον κύκλο (ακτίνα από το slider).
    LaunchedEffect(category, SearchRadius.meters) {
        val cat = category
        if (cat == null) {
            if (query.isEmpty()) { results = emptyList(); searchedOnce = false; error = null }
            return@LaunchedEffect
        }
        val here = near
        if (here == null) {
            error = tr("Περιμένω σήμα GPS για να ψάξω κοντά σου.")
            return@LaunchedEffect
        }
        keyboard?.hide()
        loading = true; error = null; results = emptyList()
        try {
            val r = SearchRadius.meters
            SearchRadius.center = here
            results = search.category(cat, here, radiusM = r).filter { Geo.distance(here, it.latLon) <= r }
            searchedOnce = true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = app.motonav.net.friendlyError(e)
        } finally {
            loading = false
        }
    }

    val imeOpen = WindowInsets.isImeVisible
    val screenH = LocalConfiguration.current.screenHeightDp.dp
    val idle = selected == null && query.isEmpty() && category == null
    // Κατηγορία: όσα είναι ως 3 km γύρω σου και στον χάρτη (αν δεν υπάρχει κανένα τόσο κοντά, τα 10 πιο κοντινά).
    // Και με κείμενο (π.χ. «coffee island», «shell», «φαρμακείο»): όσα ταιριάζουν και είναι ως 5 km γύρω σου.
    val placeKinds = remember { setOf("city", "town", "village", "hamlet", "suburb", "municipality", "locality", "neighbourhood", "quarter", "island", "administrative", "county", "state", "region") }
    val mapped = when {
        selected != null -> listOfNotNull(selected) // το σημείο που διάλεξες, στον χάρτη (focus)
        category != null -> results // ήδη μόνο όσα είναι μέσα στον κύκλο
        query.isNotBlank() && near != null -> results.filter {
            it.kind !in placeKinds && Geo.distance(near, it.latLon) <= 5000 &&
                app.motonav.search.PlaceParsers.looseMatch(query, it.name)
        }.takeIf { it.size >= 2 }.orEmpty()
        else -> emptyList()
    }
    LaunchedEffect(mapped) { onMapResults(mapped) }
    LaunchedEffect(goMapReady, mapped) {
        if (!goMapReady) return@LaunchedEffect
        goMap = false; goMapReady = false
        if (mapped.isNotEmpty() && selected == null) onBrowseMap(query.trim(), mapped)
    }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { onMapResults(emptyList()) } }

    // Φύλλο που ανεβαίνει από κάτω· από πάνω φαίνεται ο χάρτης (σκοτεινιασμένος). Πάτημα εκεί = κλείσιμο.
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = if (app.motonav.ui.theme.Glass.active) 0f else if (mapped.isNotEmpty()) 0.06f else 0.35f))
            .clickable(remember { MutableInteractionSource() }, indication = null) {
                val cat = category
                val sel = selected
                // Διάλεξες ήδη αποτέλεσμα: πάτημα στον χάρτη = πάμε εκεί (κάρτα προορισμού), όχι μπάρα με ένα σημείο.
                if (sel != null) onPick(sel)
                else if (mapped.isNotEmpty()) onBrowseMap(cat?.label ?: query.trim(), mapped) else onBack()
            },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Surface(
            shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
            color = c.base.surface,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(remember { MutableInteractionSource() }, indication = null) { }
                .animateContentSize(
                    // Ελατήριο (όχι σταθερός χρόνος) και άγκυρα κάτω: το φύλλο «ανεβαίνει» ζωντανά,
                    // η μπάρα μένει στη θέση της και το περιεχόμενο δεν κόβεται από πάνω.
                    animationSpec = spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow),
                    alignment = Alignment.BottomCenter,
                ),
        ) {
            Column(
                Modifier
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(start = Space.md, end = Space.md, bottom = Space.md),
                verticalArrangement = Arrangement.spacedBy(Space.sm),
            ) {
                // λαβή
                Box(Modifier.fillMaxWidth().padding(top = Space.sm), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(width = 36.dp, height = 4.dp).background(c.base.textMuted.copy(alpha = 0.35f), RoundedCornerShape(2.dp)))
                }

                // ---- Πάνω μέρος: αποτελέσματα / επιλογή / πρόσφατα (με όριο ύψους, για να φαίνεται ο χάρτης)
                val maxList = if (imeOpen) screenH * 0.32f else screenH * 0.5f
                selected?.let { place -> SelectedCard(place, near, stopMode, home, work, favorites, onPick, onSetHome, onSetWork, onToggleFavorite, onShortcut = { addShortcutFor = place }) {
                    selected = null
                    if (!moving) { runCatching { focus.requestFocus() }; keyboard?.show() }
                } }
                voiceError?.let { Hint(it) }
                addShortcutFor?.let { p ->
                    AddShortcutDialog(p, onSave = { onAddShortcut(it); addShortcutFor = null; selected = null }, onDismiss = { addShortcutFor = null })
                }
                if (stopMode) Hint(tr("Διάλεξε ενδιάμεση στάση."))
                when {
                    loading -> Hint(tr("Ψάχνω…"))
                    error != null -> Hint(error!!)
                    moving && idle -> Hint(tr("Όσο κινείσαι: κατηγορία ή πρόσφατο. Για να γράψεις, σταμάτα."))
                    selected == null && searchedOnce && results.isEmpty() && category != null -> Hint(
                        trf("Κανένα μέσα σε {0}. Μεγάλωσε τον κύκλο.", SearchRadius.label(SearchRadius.meters)),
                    )
                    selected == null && searchedOnce && results.isEmpty() && !idle -> {
                        if (app.motonav.routing.RoutingData.online(context)) Hint(tr("Δεν βρέθηκε τίποτα."))
                        else {
                            // Χωρίς internet: πες σε ποιες χώρες ψάχνω, και κουμπί για να κατεβάσει κι άλλη.
                            val have = listOf(tr("Ελλάδα")) + app.motonav.map.OfflineMaps.COUNTRIES
                                .filter { it.code != "gr" && app.motonav.search.CountrySearch.has(context, it.code) }
                                .map { it.name }
                            Hint(trf("Δεν βρέθηκε χωρίς internet. Ψάχνω μόνο στις χώρες που έχεις κατεβάσει: {0}. Για άλλη χώρα (και τους ταχυδρομικούς της κώδικες), κατέβασέ τη. Αλλιώς πάτα κατευθείαν στον χάρτη.", have.distinct().joinToString(", ")))
                            TextChoice(tr("Κατέβασε χώρα για χωρίς internet"), selected = true, onClick = onOpenOffline, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
                // Όσα έχεις ψάξει ή πάει ξανά και ταιριάζουν με ό,τι γράφεις: πρώτα, έως 2, με ρολόι.
                val past = if (selected == null && category == null && query.trim().length >= 2) {
                    val nq = app.motonav.search.PlaceParsers.normalize(query)
                    (favorites + recents).distinctBy { "${it.lat}|${it.lon}" }.filter { p ->
                        app.motonav.search.PlaceParsers.textScore(query, p.name) <= 2 ||
                            app.motonav.search.PlaceParsers.normalize(p.name + " " + p.detail).contains(nq)
                    }.take(2)
                } else emptyList()
                LaunchedEffect(category) { catListOpen = false }
                LaunchedEffect(catListOpen, category) { onCategoryList(category != null && catListOpen) }
                if (selected == null && category != null && results.isNotEmpty()) {
                    // Βελάκι: ανοίγει / κλείνει τη λίστα (ο χάρτης με τον κύκλο μένει ορατός από πάνω).
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.md)).clickable { catListOpen = !catListOpen }.padding(vertical = Space.sm),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            if (catListOpen) Icons.Filled.KeyboardArrowDown else Icons.Filled.KeyboardArrowUp,
                            contentDescription = if (catListOpen) tr("Κρύψε τη λίστα") else tr("Δείξε τη λίστα"),
                            tint = c.accent,
                            modifier = Modifier.size(28.dp),
                        )
                        Text(trf("{0} αποτελέσματα", results.size), style = MotoType.label, color = c.base.textMuted)
                    }
                }
                if (selected == null && !idle && (results.isNotEmpty() || past.isNotEmpty()) && (category == null || catListOpen)) {
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = maxList)) {
                        items(past, key = { "past|${it.lat}|${it.lon}" }) { place ->
                            PlaceRow(place, near, modifier = Modifier.animateItem(), icon = ImageVector.vectorResource(R.drawable.ic_history)) { onPick(place) }
                        }
                        items(results.filter { r -> past.none { Geo.distance(it.latLon, r.latLon) < 60 } }, key = { "${it.name}|${it.lat}|${it.lon}" }) { place ->
                            // Πάτημα: ο χάρτης πάει στο σημείο (να δεις ότι είναι αυτό) με την κάρτα «Πάμε». Κράτημα: κατευθείαν διαδρομή.
                            PlaceRow(place, near, modifier = Modifier.animateItem(), onLongClick = { onPick(place) }) { choose(place) }
                        }
                    }
                }
                // Χωρίς πληκτρολόγιο: βόλτα, κατηγορίες, αγαπημένα, πρόσφατα.
                if (idle && !imeOpen) {
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = maxList)) {
                        // Βόλτα, φωτογραφία και κατηγορίες είναι πια μικρά κουμπιά στην κάτω σειρά (πιο καθαρό εδώ πάνω).
                        if (!stopMode && savedRoutes.isNotEmpty()) {
                            item { Section(tr("Αποθηκευμένες διαδρομές")) }
                            items(savedRoutes, key = { "saved|${it.id}" }) { r ->
                                PlaceRow(
                                    Place(r.name, String.format(java.util.Locale("el", "GR"), tr("%.1f km · ακολουθείς την ίδια"), r.lengthM / 1000), 0.0, 0.0),
                                    null,
                                    icon = ImageVector.vectorResource(R.drawable.ic_history),
                                ) { onFollowSaved(r) }
                            }
                        }
                        if (!stopMode && history.isNotEmpty()) {
                            item { Section(tr("Πρόσφατες διαδρομές"), onClear = onClearHistory) }
                            items(history.take(5)) { h ->
                                val label = h.name ?: String.format(java.util.Locale.US, "%.4f, %.4f", h.dest.lat, h.dest.lon)
                                val type = when (h.type) {
                                    app.motonav.routing.RouteType.TWISTY -> tr("Στροφές")
                                    app.motonav.routing.RouteType.DIRT -> tr("Χώμα")
                                    app.motonav.routing.RouteType.TRAFFIC -> tr("Κίνηση")
                                    else -> tr("Γρήγορη")
                                }
                                val via = if (h.stops.isNotEmpty()) trf(" · {0} στάσεις", h.stops.size) else ""
                                PlaceRow(
                                    Place(label, "$type$via", h.dest.lat, h.dest.lon),
                                    near,
                                    icon = ImageVector.vectorResource(R.drawable.ic_history),
                                ) { onReplay(h) }
                            }
                        }
                        if (favorites.isNotEmpty()) {
                            // Σελιδοδείκτες ανά λίστα, με το χρώμα της.
                            favorites.groupBy { it.listName }.forEach { (listName, ps) ->
                                val col = ps.firstOrNull { it.color != 0 }?.color ?: 0
                                item(key = "list|$listName") { ListSection(listName, col) }
                                items(ps, key = { "fav|$listName|${it.lat}|${it.lon}" }) { place ->
                                    PlaceRow(place, near, onRemove = { onToggleFavorite(place) }) { onPick(place) }
                                }
                            }
                        }
                        if (recents.isNotEmpty()) {
                            item { Section(tr("Πρόσφατα"), onClear = onClearRecents) }
                            // Πρόσφατο: ένα πάτημα και βγαίνει κατευθείαν η διαδρομή (χωρίς «Πάμε»).
                            items(recents) { place -> PlaceRow(place, near) { onPick(place) } }
                        }
                    }
                }
                // Κατηγορία ανοιχτή: οι κατηγορίες μένουν για να αλλάξεις.
                if (category != null) {
                    Hint(category!!.label)
                    RadiusSlider(Modifier.fillMaxWidth())
                }

                // Συμπλήρωση λέξης: γράφεις «μωραιτ», πατάς «Μωραϊτίνη» και γράφεις μόνο το νούμερο.
                val completions = if (selected == null && category == null) wordCompletions(query, results.map { it.name } + favorites.map { it.name } + recents.map { it.name }) else emptyList()
                if (completions.isNotEmpty() && !moving) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                        items(completions) { w ->
                            Chip("$w ➜", onClick = {
                                val token = query.takeLastWhile { !it.isWhitespace() }
                                query = query.dropLast(token.length) + w + " "
                            })
                        }
                    }
                }

                // ---- Μπάρα αναζήτησης (πάντα ακριβώς πάνω από το πληκτρολόγιο, μαζί με Σπίτι · Δουλειά)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .background(c.base.surface2, RoundedCornerShape(26.dp))
                        .border(1.dp, if (imeOpen) c.accent.copy(alpha = 0.7f) else c.outline.copy(alpha = 0.5f), RoundedCornerShape(26.dp))
                        .padding(start = 4.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr("Πίσω στον χάρτη"), tint = c.base.textMuted)
                    }
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) {
                            Text(
                                if (moving) tr("Σταμάτα για να γράψεις") else if (stopMode) tr("Στάση: διεύθυνση ή μέρος") else tr("Πού πάμε;"),
                                style = MotoType.body,
                                color = c.base.textMuted,
                            )
                        }
                        BasicTextField(
                            value = fieldTv,
                            onValueChange = { tv ->
                                if (!moving) {
                                    fieldTv = tv
                                    val it = tv.text
                                    if (it != query) {
                                        query = it
                                        category = null
                                        if (selected != null && it != selectedText) selected = null
                                    }
                                }
                            },
                            interactionSource = fieldInteraction,
                            readOnly = moving,
                            singleLine = true,
                            textStyle = MotoType.body.copy(color = c.base.text),
                            cursorBrush = SolidColor(c.accent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { keyboard?.hide(); goMap = true; goMapReady = thoroughFor == query && !loading; thoroughFor = query }),
                            modifier = Modifier.fillMaxWidth().focusRequester(focus),
                        )
                    }
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = ""; results = emptyList(); selected = null }) {
                            Icon(Icons.Filled.Clear, contentDescription = tr("Καθαρισμός"), tint = c.base.textMuted)
                        }
                    }
                    IconButton(onClick = startVoice) {
                        Icon(ImageVector.vectorResource(R.drawable.ic_mic), contentDescription = tr("Φωνητική αναζήτηση"), tint = c.accent)
                    }
                }
                if (selected == null) {
                    // Βόλτα: οι ώρες βγαίνουν μόνο όταν πατήσεις το κουμπί της.
                    if (loopOpen && !stopMode) {
                        Row(horizontalArrangement = Arrangement.spacedBy(Space.sm), modifier = Modifier.fillMaxWidth()) {
                            listOf(1, 2, 3, 4).forEach { h ->
                                Chip(if (h == 1) tr("1 ώρα") else trf("{0} ώρες", h), onClick = { loopOpen = false; onLoop(h) }, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                    // Κάτω σειρά: μόνο εικονίδια, από αριστερά· το «＋» πάντα δεξιά.
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(Space.sm), modifier = Modifier.weight(1f)) {
                            listOf(Triple(tr("Σπίτι"), home, Icons.Filled.Home), Triple(tr("Δουλειά"), work, Icons.Filled.Place)).forEach { (label, place, icon) ->
                                item(key = "fixed|$label") {
                                    IconSquare(
                                        label = label,
                                        icon = { Icon(icon, contentDescription = label, tint = if (place == null) c.base.textMuted else c.accent, modifier = Modifier.size(22.dp)) },
                                        onClick = {
                                            if (place != null) onPick(place.copy(name = label))
                                            else voiceError = trf("Για να ορίσεις «{0}»: ψάξε τη διεύθυνση, πάτα την και μετά «{1}».", label, label)
                                        },
                                        // Παρατεταμένο πάτημα: αλλαγή ή σβήσιμο.
                                        onLongClick = { if (place != null) editSaved = label else voiceError = label },
                                    )
                                }
                            }
                            if (!stopMode) items(shortcuts, key = { "sc|${it.name}|${it.lat}|${it.lon}" }) { sc ->
                                IconSquare(
                                    label = sc.name,
                                    icon = { ShortcutIcon(sc.kind) },
                                    onClick = { onPick(sc.copy(kind = "")) },
                                    onLongClick = { editShortcut = sc },
                                )
                            }
                            if (!stopMode) item(key = "loop") {
                                IconSquare(tr("Βόλτα"), { SquareIcon(R.drawable.ic_md_loop) }, selected = loopOpen, onClick = { loopOpen = !loopOpen }, onLongClick = { voiceError = tr("Βόλτα: κυκλική διαδρομή από εδώ") })
                            }
                            item(key = "photo") {
                                IconSquare(tr("Από φωτογραφία"), { if (photoBusy) Text("…", fontSize = 20.sp, color = c.accent) else SquareIcon(R.drawable.ic_md_photo_camera) }, onClick = pickPhoto, onLongClick = { voiceError = tr("Από φωτογραφία") })
                            }
                            items(Category.entries, key = { "cat|${it.name}" }) { cat ->
                                IconSquare(cat.label, { SquareIcon(categoryIcon(cat)) }, selected = category == cat,
                                    onClick = { query = ""; category = if (category == cat) null else cat },
                                    onLongClick = { voiceError = cat.label })
                            }
                        }
                        if (!stopMode) IconSquare(tr("Νέα συντόμευση"), { Icon(Icons.Filled.Add, contentDescription = null, tint = c.accent, modifier = Modifier.size(22.dp)) },
                            onClick = { voiceError = tr("Νέα συντόμευση: ψάξε τη διεύθυνση, πάτα την και μετά «＋».") })
                    }
                    editShortcut?.let { sc ->
                        Row(horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalAlignment = Alignment.CenterVertically) {
                            Text(sc.name, style = MotoType.label, color = c.base.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Chip(tr("Σβήσε"), onClick = { onRemoveShortcut(sc); editShortcut = null })
                            Chip(tr("Άκυρο"), onClick = { editShortcut = null })
                        }
                    }
                    editSaved?.let { label ->
                        val isHome = label == tr("Σπίτι")
                        Row(horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalAlignment = Alignment.CenterVertically) {
                            Text(trf("«{0}»:", label), style = MotoType.label, color = LocalAppColors.current.base.text)
                            Chip(tr("Άλλαξε"), onClick = {
                                voiceError = trf("Ψάξε τη νέα διεύθυνση, πάτα την και μετά «{0}».", label)
                                editSaved = null
                            })
                            Chip(tr("Σβήσε"), onClick = { if (isHome) onClearHome() else onClearWork(); editSaved = null })
                            Chip(tr("Άκυρο"), onClick = { editSaved = null })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectedCard(
    place: Place,
    near: LatLon?,
    stopMode: Boolean,
    home: Place?,
    work: Place?,
    favorites: List<Place>,
    onPick: (Place) -> Unit,
    onSetHome: (Place) -> Unit,
    onSetWork: (Place) -> Unit,
    onToggleFavorite: (Place) -> Unit,
    onShortcut: () -> Unit = {},
    onEdit: () -> Unit,
) {
    val c = LocalAppColors.current
    Column(Modifier.fillMaxWidth().padding(vertical = Space.xs), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(place.name, style = MotoType.title, color = c.base.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val sub = listOfNotNull(place.detail.takeIf { it.isNotBlank() }, near?.let { distanceLabel(Geo.distance(it, place.latLon)) }).joinToString(" · ")
                if (sub.isNotEmpty()) Text(sub, style = MotoType.label, color = c.base.textMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        val isFav = favorites.any { kotlin.math.abs(it.lat - place.lat) < 2e-4 && kotlin.math.abs(it.lon - place.lon) < 2e-4 }
        Row(horizontalArrangement = Arrangement.spacedBy(Space.xs), verticalAlignment = Alignment.CenterVertically) {
            Chip(tr("Σπίτι"), selected = home?.latLon == place.latLon, onClick = { onSetHome(place) })
            Chip(tr("Δουλειά"), selected = work?.latLon == place.latLon, onClick = { onSetWork(place) })
            Chip(if (isFav) "★" else "☆", selected = isFav, onClick = { onToggleFavorite(place) })
            if (!stopMode) Chip("＋", onClick = onShortcut)
            Spacer(Modifier.weight(1f))
            Chip(tr("Διόρθωση"), onClick = onEdit)
        }
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = c.accent,
            onClick = { onPick(place) },
            modifier = Modifier.fillMaxWidth().height(50.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(if (stopMode) tr("Βάλε στάση") else tr("Πάμε"), style = MotoType.title.copy(fontSize = 18.sp), color = c.onAccent)
            }
        }
    }
}

@Composable
private fun Chip(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    dim: Boolean = false,
    icon: ImageVector? = null,
    onLongClick: (() -> Unit)? = null,
) {
    val c = LocalAppColors.current
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (selected) c.accent.copy(alpha = 0.18f) else c.base.surface2,
        border = BorderStroke(1.dp, if (selected) c.accent else c.outline.copy(alpha = 0.5f)),
        modifier = modifier.height(48.dp).clip(RoundedCornerShape(20.dp)).combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = if (dim) c.base.textMuted else c.accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
            }
            Text(text, style = MotoType.label.copy(fontSize = 15.sp), color = if (dim) c.base.textMuted else c.base.text, maxLines = 1)
        }
    }
}

@Composable
private fun Section(text: String, onClear: (() -> Unit)? = null) {
    val c = LocalAppColors.current
    Row(Modifier.fillMaxWidth().padding(top = Space.sm, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MotoType.label, color = c.base.textMuted, modifier = Modifier.weight(1f))
        // Μικρό «Εκκαθάριση»: δεύτερο πάτημα για επιβεβαίωση (να μη σβηστούν κατά λάθος).
        if (onClear != null) {
            var armed by remember { mutableStateOf(false) }
            LaunchedEffect(armed) { if (armed) { kotlinx.coroutines.delay(3000); armed = false } }
            Text(
                if (armed) tr("Σίγουρα;") else tr("Εκκαθάριση"),
                style = MotoType.label.copy(fontSize = 12.sp),
                color = if (armed) c.base.danger else c.accent,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { if (armed) { armed = false; onClear() } else armed = true }.padding(horizontal = Space.sm, vertical = 2.dp),
            )
        }
    }
}

/** Τετράγωνο κουμπί μόνο με εικονίδιο (ίδιο μέγεθος όλα, ίδιο κενό). Κράτημα: το όνομα ή επεξεργασία. */
@Composable
private fun IconSquare(
    label: String,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    selected: Boolean = false,
    onLongClick: (() -> Unit)? = null,
) {
    val c = LocalAppColors.current
    val shape = RoundedCornerShape(Radius.md)
    Surface(
        shape = shape,
        color = if (selected) c.accent.copy(alpha = 0.18f) else c.base.surface2,
        border = BorderStroke(1.dp, if (selected) c.accent else c.outline.copy(alpha = 0.5f)),
        modifier = Modifier.size(48.dp).clip(shape)
            .semantics { contentDescription = label }
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        Box(contentAlignment = Alignment.Center) { icon() }
    }
}

/** Μονόχρωμα εικονίδια (Material, γεμάτα) για τις κατηγορίες: ίδια οικογένεια με Σπίτι / Δουλειά. */
internal fun categoryIcon(cat: Category): Int = when (cat) {
    Category.FUEL -> R.drawable.ic_md_local_gas_station
    Category.FOOD -> R.drawable.ic_md_restaurant
    Category.CAFE -> R.drawable.ic_md_local_cafe
    Category.GARAGE -> R.drawable.ic_md_build
    Category.LODGING -> R.drawable.ic_md_hotel
    Category.VIEW -> R.drawable.ic_md_landscape
    Category.WATER -> R.drawable.ic_md_water_drop
    Category.MOTO -> R.drawable.ic_md_two_wheeler
    Category.WASH -> R.drawable.ic_md_local_car_wash
}

/** Εικονίδιο της κάτω σειράς: 22dp, στο χρώμα της εφαρμογής (όπως Σπίτι / Δουλειά). */
@Composable
private fun SquareIcon(res: Int, tint: androidx.compose.ui.graphics.Color = LocalAppColors.current.accent) =
    Icon(ImageVector.vectorResource(res), contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))

/** Εικονίδιο συντόμευσης: όνομα από τη λίστα, ή (παλιές συντομεύσεις) emoji. */
@Composable
private fun ShortcutIcon(kind: String) {
    val res = SHORTCUT_ICONS.firstOrNull { it.first == kind }?.second
    if (res != null) SquareIcon(res) else Text(kind.ifBlank { "⭐" }, fontSize = 20.sp)
}

/** Νέα συντόμευση: όνομα και εικονίδιο για το σημείο που διάλεξες. */
@Composable
private fun AddShortcutDialog(place: Place, onSave: (Place) -> Unit, onDismiss: () -> Unit) {
    val c = LocalAppColors.current
    var title by remember { mutableStateOf(place.name.take(24)) }
    var emoji by remember { mutableStateOf(SHORTCUT_ICONS.first().first) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Νέα συντόμευση")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                androidx.compose.material3.OutlinedTextField(value = title, onValueChange = { title = it.take(24) }, singleLine = true, label = { Text(tr("Όνομα")) })
                SHORTCUT_ICONS.chunked(6).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                        row.forEach { e ->
                            IconSquare(e.first, { SquareIcon(e.second) }, selected = emoji == e.first, onClick = { emoji = e.first })
                        }
                    }
                }
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = { onSave(place.copy(name = title.ifBlank { place.name }, kind = emoji, detail = "")) }, enabled = title.isNotBlank()) {
                Text(tr("Αποθήκευση"), color = c.accent)
            }
        },
        dismissButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text(tr("Άκυρο"), color = c.base.textMuted) } },
    )
}

private val SHORTCUT_ICONS = listOf(
    "star" to R.drawable.ic_md_star, "moto" to R.drawable.ic_md_two_wheeler, "fuel" to R.drawable.ic_md_local_gas_station,
    "cafe" to R.drawable.ic_md_local_cafe, "food" to R.drawable.ic_md_restaurant, "mountain" to R.drawable.ic_md_landscape,
    "beach" to R.drawable.ic_md_beach_access, "garage" to R.drawable.ic_md_build, "friends" to R.drawable.ic_md_groups,
    "party" to R.drawable.ic_md_celebration, "shop" to R.drawable.ic_md_shopping_cart, "gym" to R.drawable.ic_md_fitness_center,
)

@Composable
private fun ListSection(name: String, color: Int) {
    val c = LocalAppColors.current
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = Space.sm, bottom = 2.dp)) {
        androidx.compose.foundation.layout.Box(
            Modifier
                .size(10.dp)
                .background(if (color != 0) androidx.compose.ui.graphics.Color(color) else c.accent, androidx.compose.foundation.shape.CircleShape),
        )
        androidx.compose.foundation.layout.Spacer(Modifier.width(6.dp))
        Text(name, style = MotoType.label, color = c.base.textMuted)
    }
}

@Composable
private fun Hint(text: String) {
    val c = LocalAppColors.current
    Text(text, style = MotoType.body, color = c.base.textMuted, modifier = Modifier.padding(vertical = Space.xs))
}

@Composable
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
private fun PlaceRow(place: Place, near: LatLon?, onRemove: (() -> Unit)? = null, modifier: Modifier = Modifier, icon: ImageVector? = null, number: Int? = null, onLongClick: (() -> Unit)? = null, onClick: () -> Unit) {
    val c = LocalAppColors.current
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.md))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .heightIn(min = 54.dp)
            .padding(horizontal = Space.xs, vertical = Space.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (number != null) {
            Box(Modifier.size(24.dp).background(c.accent, androidx.compose.foundation.shape.CircleShape), contentAlignment = Alignment.Center) {
                Text("$number", style = MotoType.label.copy(fontSize = 12.sp), color = c.onAccent)
            }
        } else {
            Icon(icon ?: Icons.Filled.LocationOn, contentDescription = null, tint = if (icon != null) c.accent else c.base.textMuted.copy(alpha = 0.7f), modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(Space.sm))
        Column(Modifier.weight(1f)) {
            Text(place.name, style = MotoType.body, color = c.base.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (place.detail.isNotEmpty()) {
                Text(place.detail, style = MotoType.label, color = c.base.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (near != null) {
            Spacer(Modifier.width(Space.sm))
            Text(distanceLabel(Geo.distance(near, place.latLon)), style = MotoType.label, color = c.base.textMuted)
        }
        if (onRemove != null) {
            IconButton(onClick = onRemove) {
                Icon(Icons.Filled.Clear, contentDescription = tr("Βγάλε από τα αγαπημένα"), tint = c.base.textMuted)
            }
        }
    }
}

private fun distanceLabel(m: Double): String = when {
    m < 1000 -> "${(m / 10).roundToInt() * 10} m"
    m < 100_000 -> String.format(Locale("el", "GR"), "%.1f km", m / 1000)
    else -> "${(m / 1000).roundToInt()} km"
}

/**
 * Προτάσεις για τη λέξη που γράφεις (η τελευταία, από 3 γράμματα και πάνω), από τα ονόματα των αποτελεσμάτων:
 * «μωραιτ» → «Μωραϊτίνη». Χωρίς τόνους/κεφαλαία στη σύγκριση, έως 3.
 */
internal fun wordCompletions(query: String, names: List<String>): List<String> {
    val token = query.takeLastWhile { !it.isWhitespace() }
    if (token.length < 3 || token.any { it.isDigit() } || query.endsWith(" ")) return emptyList()
    val nt = app.motonav.search.PlaceParsers.normalize(token)
    return names.asSequence()
        .flatMap { it.split(Regex("[^\\p{L}]+")).asSequence() }
        .filter { it.length > token.length && app.motonav.search.PlaceParsers.normalize(it).startsWith(nt) }
        .distinctBy { app.motonav.search.PlaceParsers.normalize(it) }
        .take(3)
        .toList()
}
