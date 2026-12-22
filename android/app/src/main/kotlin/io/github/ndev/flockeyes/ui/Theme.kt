package io.github.ndev.flockeyes.ui

import android.app.Activity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import io.github.ndev.flockeyes.R
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/**
 * The app's look is an ear tag: near-black on white, readable in full sun, with the tag's yellow for what
 * counts. Yellow is only ever a ground under dark text or a line over the camera picture: on white it can't
 * be read.
 */
object C {
    val bg = Color(0xFFF6F7F4)
    val surface = Color(0xFFFFFFFF)
    val surface2 = Color(0xFFE4E6DE)
    val line = Color(0xFFD9DBD3)
    val line2 = Color(0xFF85887C)
    val text = Color(0xFF14140F)
    val muted = Color(0xFF4A4B44)

    /** Buttons and what can be tapped. */
    val accent = Color(0xFF14140F)
    val onAccent = Color(0xFFFFFFFF)
    val tag = Color(0xFFFFD21F)
    val sky = Color(0xFF1B5E94)
    val amber = Color(0xFF7D4B00)
    val red = Color(0xFFA3260F)

    /** Over the camera picture and other dark grounds, where the ones above would be lost. */
    val camSky = Color(0xFF6CB8F0)
    val camAmber = Color(0xFFFFB84D)
    val camRed = Color(0xFFFF7A6B)
}

/** The app's typeface, in the app itself: a phone in a field needn't have it. SIL Open Font License, assets/licences. */
val Barlow = FontFamily(
    Font(R.font.barlow_medium, FontWeight.Normal), Font(R.font.barlow_medium, FontWeight.Medium),
    Font(R.font.barlow_semibold, FontWeight.SemiBold), Font(R.font.barlow_bold, FontWeight.Bold),
)

/** Narrow and heavy, as on a tag: titles and figures. */
val Narrow = FontFamily(Font(R.font.barlow_condensed_bold, FontWeight.Bold))

/** Figures that change while you look: each digit as wide as the next, so they don't jump about. */
val TNUM = TextStyle(fontFamily = Barlow, fontFeatureSettings = "tnum")

/** Titles and figures on their own. */
val HEAD = TextStyle(fontFamily = Narrow, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum")

private val TYPE = Typography().run {
    fun TextStyle.ours() = copy(fontFamily = Barlow)
    fun TextStyle.head() = copy(fontFamily = Narrow, fontWeight = FontWeight.Bold)
    copy(
        displayLarge = displayLarge.head(), displayMedium = displayMedium.head(), displaySmall = displaySmall.head(),
        headlineLarge = headlineLarge.head(), headlineMedium = headlineMedium.head(), headlineSmall = headlineSmall.head().copy(fontSize = 27.sp, lineHeight = 30.sp),
        titleLarge = titleLarge.head(), titleMedium = titleMedium.ours(), titleSmall = titleSmall.ours(),
        // What a Text is written in unless it says otherwise. All three in em: a field's label goes from one to another.
        bodyLarge = bodyLarge.ours().copy(letterSpacing = 0.sp, lineHeight = 1.35.em),
        bodyMedium = bodyMedium.ours().copy(fontSize = 15.sp, letterSpacing = 0.sp, lineHeight = 1.35.em), bodySmall = bodySmall.ours().copy(fontSize = 13.sp, letterSpacing = 0.sp, lineHeight = 1.35.em),
        labelLarge = labelLarge.ours().copy(fontSize = 16.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.sp), labelMedium = labelMedium.ours(), labelSmall = labelSmall.ours(),
    )
}

@Composable
fun FlockEyesTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = C.accent,
            onPrimary = C.onAccent,
            secondary = C.sky,
            tertiary = C.amber,
            background = C.bg,
            onBackground = C.text,
            surface = C.surface,
            onSurface = C.text,
            surfaceVariant = C.surface2,
            onSurfaceVariant = C.muted,
            surfaceContainer = C.surface,
            surfaceContainerHigh = C.surface,
            surfaceContainerHighest = C.surface2,
            surfaceContainerLow = C.surface,
            outline = C.line2,
            outlineVariant = C.line,
            error = C.red,
            secondaryContainer = C.tag,
            onSecondaryContainer = C.text,
        ),
        typography = TYPE,
        content = content,
    )
}

/** The dark gate screen is up: what's round it (behind the phone's own buttons) goes dark too. */
val lightsOut = mutableStateOf(false)

/**
 * For a screen with the camera picture at the top: the phone's clock and battery, dark on the other
 * screens, are white here, on a shade so that they can be read whatever is in the picture.
 */
@Composable
fun StatusBarShade(modifier: Modifier = Modifier) {
    val view = LocalView.current
    DisposableEffect(view) {
        val bars = (view.context as? Activity)?.window?.let { WindowCompat.getInsetsController(it, view) }
        bars?.isAppearanceLightStatusBars = false
        onDispose { bars?.isAppearanceLightStatusBars = true }
    }
    Box(modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(Color(0x8014140F)))
}

/** A few icons drawn here rather than pulling in the whole extended icon set. */
object Ic {
    private fun icon(name: String, stroke: Boolean = false, build: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            if (stroke) {
                path(stroke = SolidColor(Color.Black), strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round, pathBuilder = build)
            } else {
                path(fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd, pathBuilder = build)
            }
        }.build()

    /** A cow side-on. */
    val cow: ImageVector = icon("cow") {
        moveTo(3f, 8f); lineTo(15f, 8f); lineTo(17f, 6f); lineTo(20.5f, 6f); lineTo(21.5f, 8f); lineTo(21f, 11f); lineTo(18f, 11.5f)
        lineTo(17f, 13.5f); lineTo(17f, 15.5f); lineTo(16f, 15.5f); lineTo(16f, 20f); lineTo(14f, 20f); lineTo(14f, 16f); lineTo(6f, 16f)
        lineTo(6f, 20f); lineTo(4f, 20f); lineTo(4f, 15.5f); lineTo(2.5f, 14f); lineTo(2f, 17f); lineTo(1f, 17f); lineTo(1.5f, 10f); close()
    }

    /** A field: the corners of a viewfinder round a dot. */
    val field: ImageVector = icon("field") {
        moveTo(3f, 4f); lineTo(9f, 4f); lineTo(9f, 6f); lineTo(5f, 6f); lineTo(5f, 10f); lineTo(3f, 10f); close()
        moveTo(15f, 4f); lineTo(21f, 4f); lineTo(21f, 10f); lineTo(19f, 10f); lineTo(19f, 6f); lineTo(15f, 6f); close()
        moveTo(3f, 14f); lineTo(5f, 14f); lineTo(5f, 18f); lineTo(9f, 18f); lineTo(9f, 20f); lineTo(3f, 20f); close()
        moveTo(19f, 14f); lineTo(21f, 14f); lineTo(21f, 20f); lineTo(15f, 20f); lineTo(15f, 18f); lineTo(19f, 18f); close()
        moveTo(8f, 10f); lineTo(14f, 10f); lineTo(15f, 9f); lineTo(16.5f, 9f); lineTo(16.5f, 11.5f); lineTo(15f, 12f); lineTo(15f, 15f)
        lineTo(13.5f, 15f); lineTo(13.5f, 13.5f); lineTo(9.5f, 13.5f); lineTo(9.5f, 15f); lineTo(8f, 15f); close()
    }

    /** A gate: two posts and an arrow going through. */
    val gate: ImageVector = icon("gate") {
        moveTo(3f, 4f); lineTo(5.5f, 4f); lineTo(5.5f, 20f); lineTo(3f, 20f); close()
        moveTo(18.5f, 4f); lineTo(21f, 4f); lineTo(21f, 20f); lineTo(18.5f, 20f); close()
        moveTo(7.5f, 11f); lineTo(13f, 11f); lineTo(13f, 8f); lineTo(17f, 12f); lineTo(13f, 16f); lineTo(13f, 13f); lineTo(7.5f, 13f); close()
    }

    val history: ImageVector = icon("history", stroke = true) {
        moveTo(12f, 3.5f); arcTo(8.5f, 8.5f, 0f, true, true, 3.5f, 12f)
        moveTo(3.5f, 12f); lineTo(3.5f, 7.5f)
        moveTo(3.5f, 12f); lineTo(7f, 10.5f)
        moveTo(12f, 7.5f); lineTo(12f, 12f); lineTo(15f, 14f)
    }
}

private val DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d MMM")
private val DAY_YEAR: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy")
private val TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

fun local(t: Long): ZonedDateTime = Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault())

/** "Today", "Yesterday", "Tue 3 Mar" or "3 Mar 2025". */
fun dayLabel(t: Long): String {
    val d = local(t).toLocalDate()
    val today = LocalDate.now()
    return when {
        d == today -> "Today"
        d == today.minusDays(1) -> "Yesterday"
        d.year == today.year -> DAY.format(d)
        else -> DAY_YEAR.format(d)
    }
}

fun timeLabel(t: Long): String = TIME.format(local(t))

/** "Today, 14:05", "Yesterday", "5 days ago" or a date: how long since a cow was seen. */
fun agoLabel(t: Long): String {
    if (t <= 0) return "Never"
    val days = ChronoUnit.DAYS.between(local(t).toLocalDate(), LocalDate.now())
    return when (days) {
        0L -> "Today, ${timeLabel(t)}"
        1L -> "Yesterday"
        in 2L..13L -> "$days days ago"
        else -> dayLabel(t)
    }
}

/** "Today 14:05" */
fun whenLabel(t: Long): String = if (t <= 0) "never" else "${dayLabel(t)} ${timeLabel(t)}"

/** "1 cow", "3 cows" */
fun cows(n: Int): String = "$n cow${if (n == 1) "" else "s"}"

/** What goes on a cow's tag: its tag number (the last four of a long one, as on a herd's own tags), else the app's number for it. */
fun tagText(id: Int, tag: String): String {
    val t = tag.trim()
    return if (t.isEmpty()) "$id" else if (t.length <= 5) t else t.filter { it.isLetterOrDigit() }.takeLast(4).ifEmpty { "$id" }
}

/**
 * An ear tag with a number on it, as big as fits; `plain`: white, for the second of two. `label` goes under
 * the number. The number keeps its size whatever text size the phone is set to: it's big already.
 */
@Composable
fun EarTag(text: String, width: Dp, height: Dp, modifier: Modifier = Modifier, plain: Boolean = false, label: (@Composable () -> Unit)? = null) {
    val round = minOf(width, height) * 0.2f
    val shape = RoundedCornerShape(topStart = round, topEnd = round, bottomStart = round / 2, bottomEnd = round / 2)
    val hole = (height * 0.1f).coerceIn(5.dp, 18.dp)
    val space = height - hole * 2.2f - (if (label != null) 34.dp else 0.dp)
    // A figure is 0.7 of the type size high and up to 0.48 wide.
    val size = minOf(space / 0.86f, width * 0.86f / (0.47f * text.length.coerceAtLeast(1)))
    Column(
        modifier.size(width, height).clip(shape).background(if (plain) C.surface else C.tag)
            .then(if (plain) Modifier.border(if (height > 90.dp) 3.dp else 2.dp, C.text, shape) else Modifier),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.padding(top = hole * 0.8f).size(hole).clip(CircleShape).background(C.text))
        Box(Modifier.weight(1f).wrapContentSize(unbounded = true), contentAlignment = Alignment.Center) {
            val sp = with(LocalDensity.current) { size.toSp() }
            Text(text, color = C.text, style = HEAD, fontSize = sp, letterSpacing = (-0.01).em, maxLines = 1, softWrap = false, modifier = Modifier.offset(y = -size * 0.05f))
        }
        if (label != null) Box(Modifier.height(34.dp).padding(horizontal = 8.dp), contentAlignment = Alignment.TopCenter) { label() }
    }
}

private val BUTTON = RoundedCornerShape(14.dp)

/** The app's buttons: black, or (the lesser choice) an outline. */
@Composable
fun Button(
    onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.buttonColors(containerColor = C.accent, contentColor = C.onAccent), content: @Composable RowScope.() -> Unit,
) = androidx.compose.material3.Button(onClick, modifier.heightIn(min = 48.dp), enabled, BUTTON, colors, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp), content = content)

@Composable
fun OutlinedButton(
    onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.outlinedButtonColors(contentColor = C.text), content: @Composable RowScope.() -> Unit,
) = androidx.compose.material3.OutlinedButton(
    onClick, modifier.heightIn(min = 48.dp), enabled, BUTTON, colors,
    border = BorderStroke(2.dp, if (enabled) colors.contentColor else C.line), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp), content = content,
)

/** A message that comes up over the camera picture. */
@Composable
fun Message(data: SnackbarData) =
    Snackbar(data, shape = RoundedCornerShape(12.dp), containerColor = C.text, contentColor = C.onAccent, actionColor = C.tag)

@Composable
fun Card(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(C.surface)
            .border(1.dp, C.line, RoundedCornerShape(14.dp))
            .padding(14.dp),
    ) { content() }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier = modifier.padding(start = 4.dp, top = 18.dp, bottom = 8.dp), color = C.text, style = HEAD, fontSize = 18.sp)
}

/** A row of choices, one selected. */
@Composable
fun Segmented(options: List<Pair<String, String>>, selected: String, modifier: Modifier = Modifier, onSelect: (String) -> Unit) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(C.surface2)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        for ((value, label) in options) {
            val on = value == selected
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (on) C.text else Color.Transparent)
                    .clickable { onSelect(value) }
                    .heightIn(min = 44.dp).padding(vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, color = if (on) C.onAccent else C.text, fontSize = 15.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.SemiBold, maxLines = 1)
            }
        }
    }
}

/** A setting: title, explanation, and a control underneath. */
@Composable
fun SettingRow(title: String, sub: String? = null, control: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        Text(title, color = C.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        if (sub != null) Text(sub, color = C.muted, fontSize = 14.5.sp, modifier = Modifier.padding(top = 2.dp))
        Spacer(Modifier.height(8.dp))
        control()
    }
}

@Composable
fun SwitchRow(title: String, sub: String? = null, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = C.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            if (sub != null) Text(sub, color = C.muted, fontSize = 14.5.sp, modifier = Modifier.padding(top = 2.dp))
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onChange, colors = SwitchDefaults.colors(checkedTrackColor = C.accent, checkedThumbColor = C.tag))
    }
}

/** Round what is white over the camera picture, where the sky may be white too. */
private val EDGE = Color(0x4014140F)

/** A label over the camera picture: white, like a card laid on it. */
@Composable
fun Pill(text: String, modifier: Modifier = Modifier, dot: Color? = null, background: Color = C.surface) {
    Row(
        modifier.clip(RoundedCornerShape(8.dp)).background(background).border(1.dp, EDGE, RoundedCornerShape(8.dp)).padding(horizontal = 11.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (dot != null) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(dot))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, color = C.text, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

/** A square button over the camera picture. */
@Composable
fun RoundButton(icon: ImageVector, description: String, on: Boolean = false, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.padding(start = 6.dp).size(46.dp).clip(RoundedCornerShape(10.dp)).background(if (on) C.tag else C.surface).border(1.dp, EDGE, RoundedCornerShape(10.dp)),
        colors = IconButtonDefaults.iconButtonColors(contentColor = C.text),
    ) { Icon(icon, contentDescription = description, modifier = Modifier.size(24.dp)) }
}

/** A yes/no question before something that can't be undone. */
@Composable
fun Confirm(title: String, text: String, action: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = C.surface,
        title = { Text(title, color = C.text) },
        text = { Text(text, color = C.muted) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(action, color = C.red) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = C.text) } },
    )
}

/** Faint corner marks round the part of the picture being analysed. */
fun DrawScope.corners(l: Float, t: Float, r: Float, b: Float) {
    val k = 16.dp.toPx()
    val c = Color.White.copy(alpha = 0.35f)
    val w = 1.5.dp.toPx()
    for ((x, y, dx, dy) in listOf(listOf(l, t, 1f, 1f), listOf(r, t, -1f, 1f), listOf(l, b, 1f, -1f), listOf(r, b, -1f, -1f))) {
        drawLine(c, Offset(x, y), Offset(x + dx * k, y), w)
        drawLine(c, Offset(x, y), Offset(x, y + dy * k), w)
    }
}
