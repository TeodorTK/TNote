package ro.tnote.app.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ro.tnote.app.R
import ro.tnote.app.ui.theme.T
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Starea „chrome”: ascunde bara de navigare cand e deschis un editor/detaliu. */
object Chrome {
    var hideNav by mutableStateOf(false)
}

/** Antet mare de ecran: subtitlu mic + titlu cu fontul de afisaj + actiuni in dreapta. */
@Composable
fun ScreenHeader(title: String, subtitle: String? = null, actions: @Composable RowScope.() -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(start = 20.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = T.colors.muted)
            Text(title, style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.onBackground, maxLines = 1)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), content = actions)
    }
}

/** Buton patrat cu colturi rotunjite (44dp) pentru actiuni din antet. */
@Composable
fun SquareIconButton(icon: ImageVector, desc: String, tint: Color = Color.Unspecified, size: Dp = 44.dp, onClick: () -> Unit) {
    Box(
        Modifier.size(size).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, T.colors.border, RoundedCornerShape(14.dp)).clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, desc, Modifier.size(20.dp), tint = if (tint == Color.Unspecified) Color(0xFFC9CFD9) else tint) }
}

/** Card standard: suprafata + bordura fina, colturi 20dp. */
@Composable
fun TCard(modifier: Modifier = Modifier, selected: Boolean = false, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    Surface(
        modifier = modifier.then(if (onClick != null) Modifier.clip(RoundedCornerShape(20.dp)).clickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(20.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else T.colors.border),
        content = content,
    )
}

/** Eticheta de sectiune (majuscule, gri). */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, trailing: @Composable (() -> Unit)? = null) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text.uppercase(), Modifier.weight(1f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.8.sp, color = T.colors.muted,
        )
        trailing?.invoke()
    }
}

/** Pastila de filtru (chip) cu punct de culoare optional. */
@Composable
fun Pill(text: String, selected: Boolean, dot: Color? = null, onClick: () -> Unit) {
    val shape = RoundedCornerShape(999.dp)
    Row(
        Modifier.height(34.dp).clip(shape)
            .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
            .then(if (selected) Modifier else Modifier.border(1.dp, T.colors.border, shape))
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (dot != null) Box(Modifier.size(8.dp).clip(CircleShape).background(dot))
        Text(
            text, fontSize = 13.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) T.colors.onAccent else Color(0xFFC9CFD9), maxLines = 1,
        )
    }
}

/** Eticheta colorata mica (categorie, memento). */
@Composable
fun Tag(text: String, color: Color, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    Row(
        modifier.clip(RoundedCornerShape(999.dp)).background(color.copy(alpha = 0.14f)).padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(12.dp), tint = color)
        Text(text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = color, maxLines = 1)
    }
}

/** Bifa rotunda. */
@Composable
fun RoundCheck(checked: Boolean, size: Dp = 22.dp, onToggle: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(CircleShape).clickable(role = Role.Checkbox, onClick = onToggle),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) Box(Modifier.size(size).clip(CircleShape).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Check, null, Modifier.size(size * 0.65f), tint = T.colors.onAccent)
        } else Box(Modifier.size(size).clip(CircleShape).border(2.dp, Color(0xFF4A5160), CircleShape))
    }
}

/** Camp de cautare rotunjit. */
@Composable
fun SearchField(value: String, onChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier.height(48.dp).clip(shape).background(MaterialTheme.colorScheme.surfaceVariant).border(1.dp, T.colors.border, shape)
            .padding(start = 16.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Search, null, Modifier.size(20.dp), tint = T.colors.muted)
        Box(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            if (value.isEmpty()) Text(placeholder, color = T.colors.muted, fontSize = 15.sp, maxLines = 1)
            BasicTextField(
                value, onChange, singleLine = true,
                textStyle = TextStyle(color = MaterialTheme.colorScheme.onBackground, fontSize = 15.sp),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary), modifier = Modifier.fillMaxWidth(),
            )
        }
        if (value.isNotEmpty()) Box(Modifier.size(36.dp).clip(CircleShape).clickable { onChange("") }, contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Close, null, Modifier.size(18.dp), tint = T.colors.muted)
        }
    }
}

/** Inel de progres simplu. */
@Composable
fun ProgressRing(fraction: Float, size: Dp = 60.dp, stroke: Dp = 6.dp) {
    val accent = MaterialTheme.colorScheme.primary
    val track = Color(0xFF262B33)
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        androidx.compose.foundation.Canvas(Modifier.size(size)) {
            val sw = stroke.toPx()
            val arc = androidx.compose.ui.geometry.Size(this.size.width - sw, this.size.height - sw)
            val tl = androidx.compose.ui.geometry.Offset(sw / 2, sw / 2)
            drawArc(track, 0f, 360f, false, tl, arc, style = androidx.compose.ui.graphics.drawscope.Stroke(sw))
            drawArc(accent, -90f, 360f * fraction.coerceIn(0f, 1f), false, tl, arc,
                style = androidx.compose.ui.graphics.drawscope.Stroke(sw, cap = androidx.compose.ui.graphics.StrokeCap.Round))
        }
        Text("${(fraction * 100).toInt()}%", fontSize = (size.value * 0.22f).sp, fontWeight = FontWeight.Bold, color = accent)
    }
}

/** „Azi 09:00” / „Mâine 09:00” / data scurtă + ora. */
@Composable
fun reminderLabel(millis: Long): String {
    val dt = LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), ZoneId.systemDefault())
    val time = "%02d:%02d".format(dt.hour, dt.minute)
    val today = LocalDate.now()
    return when (dt.toLocalDate()) {
        today -> androidx.compose.ui.res.stringResource(R.string.today_at, time)
        today.plusDays(1) -> androidx.compose.ui.res.stringResource(R.string.tomorrow_at, time)
        else -> dt.format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT))
    }
}

/** Separator subtire cu indentare. */
@Composable
fun InsetDivider(start: Dp = 0.dp) {
    Box(Modifier.padding(start = start).fillMaxWidth().height(1.dp).background(T.colors.divider))
}

@Composable
fun Spacer(h: Dp) { Box(Modifier.height(h).width(1.dp)) }
