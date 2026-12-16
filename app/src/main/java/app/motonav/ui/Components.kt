package app.motonav.ui

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.motonav.ui.theme.LocalAppColors
import app.motonav.ui.theme.MotoType
import app.motonav.ui.theme.Radius
import app.motonav.ui.theme.Tokens
import app.motonav.ui.theme.Touch

enum class ButtonKind { PRIMARY, SECONDARY, DANGER, STOP }

/** Τετράγωνο κουμπί εικονιδίου για γάντια (72dp). */
@Composable
fun RideIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: ButtonKind = ButtonKind.SECONDARY,
    size: Dp = Touch.ride,
    /** Σημασιολογικό όνομα για το θέμα εικονιδίων (π.χ. "settings"). null = πάντα το κλασικό. */
    themeName: String? = null,
) {
    val c = LocalAppColors.current
    val haptic = LocalHapticFeedback.current
    val shown = if (themeName != null) app.motonav.ui.theme.themedIcon(themeName, icon) else icon
    val (bg, fg, border) = when (kind) {
        ButtonKind.PRIMARY -> Triple(c.accentFill, c.onAccent, c.accent)
        ButtonKind.SECONDARY -> Triple(c.base.surface2, c.base.text, c.outline)
        ButtonKind.DANGER -> Triple(c.base.danger, c.base.onDanger, c.base.danger)
        ButtonKind.STOP -> Triple(Tokens.stop, Tokens.onStop, Tokens.stopBorder)
    }.let { (b, f, e) ->
        // Γυαλί: και τα χρωματιστά κουμπιά θολά/ημιδιάφανα, με την ίδια ακμή με τα υπόλοιπα.
        // Τα κόκκινα (✕, «Τέλος») παίρνουν το ίδιο κόκκινο με τα υπόλοιπα κουμπιά της εφαρμογής.
        if (c.glass && kind != ButtonKind.SECONDARY) Triple(c.accentFill, c.onAccent, c.outline) else Triple(b, f, e)
    }
    Surface(
        modifier = modifier.size(size).then(with(app.motonav.ui.theme.Glass) { Modifier.liquid(Radius.md) }),
        shape = RoundedCornerShape(Radius.md),
        color = bg,
        contentColor = fg,
        border = BorderStroke(if (kind == ButtonKind.SECONDARY || c.glass) 1.dp else 2.dp, border),
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            onClick()
        },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(shown, contentDescription = description, modifier = Modifier.size(32.dp))
        }
    }
}

/**
 * Κουμπί με κείμενο, ύψος ≥ 42dp (25% κάτω από τα παλιά 56). Box με clickable, όχι Surface(onClick):
 * το Surface κρατάει 48dp ελάχιστο χώρο και το κουμπί έβγαινε με άνισο κενό γύρω του.
 */
@Composable
fun TextChoice(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalAppColors.current
    val shape = RoundedCornerShape(Radius.md)
    Box(
        modifier = modifier
            .heightIn(min = 42.dp)
            .clip(shape)
            .background(if (selected) c.accentFill else c.base.surface2, shape)
            .border(if (selected && !c.glass) 2.dp else 1.dp, if (selected && !c.glass) c.accent else c.outline, shape)
            .then(with(app.motonav.ui.theme.Glass) { Modifier.liquid(Radius.md) })
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MotoType.label, color = if (selected) c.onAccent else c.base.text)
    }
}

/** Κύκλος χρώματος για επιλογή accent. */
@Composable
fun ColorSwatch(
    color: Color,
    selected: Boolean,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val c = LocalAppColors.current
    Box(
        modifier = modifier
            // Χρώματα στις ρυθμίσεις (όχι στην οδήγηση): 40 dp αρκούν, χωράνε σε 1–2 γραμμές.
            .size(40.dp)
            .clip(CircleShape)
            .border(if (selected) 3.dp else 1.dp, if (selected) c.base.text else c.outline, CircleShape)
            .background(color, CircleShape)
            .clickable(role = Role.RadioButton, onClickLabel = description, onClick = onClick),
        contentAlignment = Alignment.Center,
        content = content,
    )
}

/**
 * Οθόνη που έχει από πάνω της άλλη οθόνη: μένει ανοιχτή (κρατά κύλιση/σελίδα), αλλά δεν
 * ζωγραφίζεται και δεν παίρνει αγγίγματα. Χωρίς αυτό, με το γυαλί (ημιδιάφανο φόντο)
 * φαινόταν από κάτω, π.χ. οι Ρυθμίσεις πίσω από τους Σελιδοδείκτες.
 */
@androidx.compose.runtime.Composable
fun Covered(covered: Boolean, content: @androidx.compose.runtime.Composable () -> Unit) {
    androidx.compose.foundation.layout.Box(
        androidx.compose.ui.Modifier
            .graphicsLayer { alpha = if (covered) 0f else 1f }
            .then(
                if (covered) androidx.compose.ui.Modifier.pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial).changes.forEach { it.consume() }
                    }
                } else androidx.compose.ui.Modifier
            ),
    ) {
        androidx.compose.runtime.CompositionLocalProvider(app.motonav.ui.theme.Glass.LocalHidden provides covered) { content() }
    }
}
