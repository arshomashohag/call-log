package com.calllog.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object Palette {
    val Background = Color(0xFFFAFCFB)
    val Ink = Color(0xFF14201E)
    val Muted = Color(0xFF485553)
    val Line = Color(0xFFDCE3E1)
    val CardBorder = Color(0xFFE6ECEA)
    val Border = Color(0xFF6B7977)
    val Accent = Color(0xFF0B5D52)
    val AccentTint = Color(0xFFD9EDE8)
    val Outgoing = Color(0xFF234F8C)
    val OutgoingTint = Color(0xFFDFE8F6)
    val Missed = Color(0xFFB3261E)
    val MissedTint = Color(0xFFFBE3E0)
}

private val colors = lightColorScheme(
    primary = Palette.Accent,
    background = Palette.Background,
    surface = Palette.Background,
    onBackground = Palette.Ink,
    onSurface = Palette.Ink,
    onSurfaceVariant = Palette.Muted,
    outline = Palette.Border,
    error = Palette.Missed,
)

@Composable
fun CallLogTheme(content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = colors,
    typography = Typography(bodyLarge = TextStyle(letterSpacing = 0.sp)),
    content = content,
)

object Icons {
    val Lock = icon("M7 11H17A2 2 0 0 1 19 13V18A2 2 0 0 1 17 20H7A2 2 0 0 1 5 18V13A2 2 0 0 1 7 11zM8 11V8a4 4 0 0 1 8 0v3")
    val Phone = icon("M6 3h3l2 5-2.5 1.5a11 11 0 0 0 6 6L16 13l5 2v3a3 3 0 0 1-3 3A15 15 0 0 1 3 6a3 3 0 0 1 3-3z")
    val Person = icon("M16 8A4 4 0 1 1 8 8A4 4 0 1 1 16 8zM4 20c1-4 4-6 8-6s7 2 8 6")
    val Sim = icon("M7 3h7l4 4v14H7zM10 12h5v5h-5z")
    val Device = icon("M9 3H15A2 2 0 0 1 17 5V19A2 2 0 0 1 15 21H9A2 2 0 0 1 7 19V5A2 2 0 0 1 9 3zM11 18h2")
    val Info = icon("M21 12A9 9 0 1 1 3 12A9 9 0 1 1 21 12zM12 11v5M12 8v.01")
    val Settings = icon("M4 7h9M19 7h1M4 17h1M11 17h9M19 7A3 3 0 1 1 13 7A3 3 0 1 1 19 7zM11 17A3 3 0 1 1 5 17A3 3 0 1 1 11 17z")
    val Back = icon("M19 12H5M11 6l-6 6 6 6")
    val Forward = icon("M9 6l6 6-6 6")
    val Incoming = icon("M18 6L6 18M6 9v9h9")
    val Outgoing = icon("M6 18L18 6M9 6h9v9")
    val Missed = icon("M3 7l9 9 9-9M3 13V7h6")
    val Download = icon("M12 4v10M8 11l4 4 4-4M5 19h14")
    val Chart = icon("M4 20h16M7 20v-5M12 20V8M17 20v-9")
    val ChevronDown = icon("M6 9l6 6 6-6")
    val Check = icon("M5 13l4 4L19 7")
    val Calendar = icon("M5 6h14v14H5zM5 10h14M9 4v4M15 4v4")
    val Unknown = icon("M9.3 9.3a3 3 0 0 1 5 2c0 2-3 2.5-3 4.5M12 18h.01")

    private fun icon(path: String) = ImageVector.Builder(
        defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f,
    ).addPath(
        pathData = addPathNodes(path),
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
    ).build()
}

@Composable
fun Badge(icon: ImageVector, tint: Color, ink: Color, size: Dp, description: String? = null) {
    Box(Modifier.size(size).clip(CircleShape).background(tint), contentAlignment = Alignment.Center) {
        Icon(icon, description, Modifier.size(size / 2), tint = ink)
    }
}

@Composable
fun Title(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier.semantics { heading() }, fontSize = 28.sp, lineHeight = 36.sp, fontWeight = FontWeight.Medium)

@Composable
fun Body(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, color = Palette.Muted, fontSize = 16.sp, lineHeight = 24.sp)

@Composable
fun Small(text: String, modifier: Modifier = Modifier, align: TextAlign? = null) =
    Text(text, modifier, color = Palette.Muted, fontSize = 14.sp, lineHeight = 20.sp, textAlign = align)

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) = Text(
    text, modifier.semantics { heading() },
    color = Palette.Accent, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium,
)

@Composable
fun PrimaryButton(text: String, enabled: Boolean = true, onClick: () -> Unit) =
    Button(onClick, Modifier.fillMaxWidth().heightIn(min = 52.dp), enabled = enabled) {
        Text(text, fontSize = 16.sp, fontWeight = FontWeight.Medium)
    }

@Composable
fun BackButton(onClick: () -> Unit) = IconButton(onClick) { Icon(Icons.Back, "Back") }

@Composable
fun TopBar(title: String, onBack: () -> Unit) = Row(
    Modifier.padding(start = 4.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(4.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    BackButton(onBack)
    Text(title, Modifier.semantics { heading() }, fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Medium)
}

@Composable
fun PasswordField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    visible: Boolean,
    error: String?,
    onDone: (() -> Unit)? = null,
) = Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Text(label, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium)
    OutlinedTextField(
        value, onChange,
        Modifier.fillMaxWidth().semantics { contentDescription = label },
        singleLine = true,
        isError = error != null,
        shape = RoundedCornerShape(12.dp),
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Password,
            imeAction = if (onDone == null) ImeAction.Next else ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onDone = { onDone?.invoke() }),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = Color.White,
            unfocusedContainerColor = Color.White,
            errorContainerColor = Color.White,
        ),
    )
    if (error != null) {
        Text(
            error, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            color = Palette.Missed, fontSize = 14.sp, lineHeight = 20.sp,
        )
    }
}

@Composable
fun ShowPassword(checked: Boolean, onChange: (Boolean) -> Unit) = Row(
    Modifier.heightIn(min = 48.dp).toggleable(checked, role = Role.Checkbox, onValueChange = onChange),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Checkbox(checked, onCheckedChange = null)
    Text("Show password", fontSize = 15.sp)
}
