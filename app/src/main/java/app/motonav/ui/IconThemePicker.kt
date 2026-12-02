package app.motonav.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.motonav.i18n.tr
import app.motonav.i18n.trf
import app.motonav.ui.theme.IconTheme
import app.motonav.ui.theme.LocalAppColors
import app.motonav.ui.theme.MotoType
import app.motonav.ui.theme.Radius
import app.motonav.ui.theme.Space

/** Ρυθμίσεις → Εμφάνιση: γραμματοσειρά, με δείγμα γραμμένο σε αυτήν. Αλλάζει αμέσως. Τα εικονίδια μένουν τα εργοστασιακά. */
@Composable
fun IconThemePicker() {
    val c = LocalAppColors.current
    val context = LocalContext.current
    // Οι 3 πρώτες (και η επιλεγμένη) φαίνονται· οι υπόλοιπες με «Περισσότερες ▾».
    var more by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    val shown = IconTheme.packs.indices.filter { more || it < 3 || it == IconTheme.current }
    Surface(shape = RoundedCornerShape(Radius.lg), color = c.base.surface, border = BorderStroke(1.dp, c.outline), modifier = Modifier.fillMaxWidth()) {
        Column {
            shown.forEach { i ->
                val p = IconTheme.packs[i]
                val sel = IconTheme.current == i
                val fam = p.font?.let { androidx.compose.ui.text.font.FontFamily(androidx.compose.ui.text.font.Font(it)) }
                Surface(
                    color = if (sel) c.accent.copy(alpha = 0.14f) else c.base.surface,
                    onClick = { IconTheme.set(context, i) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(Modifier.heightIn(min = 52.dp).padding(horizontal = Space.md, vertical = Space.xs), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                p.fontName ?: tr("Του κινητού"),
                                style = TextStyle(fontFamily = fam, fontSize = 17.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium),
                                color = if (sel) c.accent else c.base.text,
                                maxLines = 1,
                            )
                            if (!p.greek) Text(tr("μόνο στα αγγλικά"), style = TextStyle(fontSize = 11.sp), color = c.base.textMuted, maxLines = 1)
                        }
                        Text("Abc 123", style = TextStyle(fontFamily = fam, fontSize = 15.sp), color = if (sel) c.accent else c.base.textMuted, maxLines = 1)
                    }
                }
            }
            Surface(color = c.base.surface, onClick = { more = !more }, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.heightIn(min = 44.dp).padding(horizontal = Space.md), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center) {
                    Text(if (more) tr("Λιγότερες") else trf("Περισσότερες ({0})", IconTheme.packs.size - shown.size), style = MotoType.label, color = c.accent)
                    androidx.compose.material3.Icon(
                        if (more) androidx.compose.material.icons.Icons.Filled.KeyboardArrowUp else androidx.compose.material.icons.Icons.Filled.KeyboardArrowDown,
                        null, tint = c.accent,
                    )
                }
            }
        }
    }
}
