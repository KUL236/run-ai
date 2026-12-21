package com.runai.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.matchParentSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.runai.app.data.AiResult
import com.runai.app.data.RunRecord
import com.runai.app.data.TrackPoint
import com.runai.app.domain.Fmt
import com.runai.app.domain.LoadLevel
import com.runai.app.ui.theme.Asphalt
import com.runai.app.ui.theme.CardBg
import com.runai.app.ui.theme.DangerRed
import com.runai.app.ui.theme.GoodGreen
import com.runai.app.ui.theme.Orange
import com.runai.app.ui.theme.OrangeDark
import com.runai.app.ui.theme.OrangeLight
import com.runai.app.ui.theme.WarnAmber
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min

// ---------------------------------------------------------------- backgrounds

enum class BgStyle { TRACK, ROAD }

/** Full-screen running-track or road background, darkened so orange text stays readable. */
@Composable
fun AppBackground(style: BgStyle, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(modifier.fillMaxSize().background(Asphalt)) {
        Canvas(Modifier.fillMaxSize()) {
            if (style == BgStyle.TRACK) drawTrack() else drawRoad()
            drawRect(Brush.verticalGradient(listOf(Color(0xCC000000), Color(0xEE000000))))
        }
        content()
    }
}

private fun DrawScope.drawTrack() {
    val w = size.width
    val h = size.height
    drawRect(Color(0xFF4A1D12))
    val lanes = 7
    val laneW = w * 0.075f
    val outerW = w * 1.15f
    val outerH = h * 1.08f
    val cx = w / 2f
    val cy = h / 2f
    for (i in 0..lanes) {
        val ww = outerW - 2f * laneW * i
        val hh = outerH - 2f * laneW * i
        if (ww <= 0f || hh <= 0f) break
        val fill = when {
            i == lanes -> Color(0xFF1F2A16)
            i % 2 == 0 -> Color(0xFF7A2E1B)
            else -> Color(0xFF6A2616)
        }
        val tl = Offset(cx - ww / 2f, cy - hh / 2f)
        val corner = CornerRadius(ww / 2f, ww / 2f)
        drawRoundRect(color = fill, topLeft = tl, size = Size(ww, hh), cornerRadius = corner)
        drawRoundRect(
            color = Color.White.copy(alpha = 0.55f), topLeft = tl, size = Size(ww, hh),
            cornerRadius = corner, style = Stroke(width = 3f)
        )
    }
}

private fun DrawScope.drawRoad() {
    val w = size.width
    val h = size.height
    drawRect(Color(0xFF1C1C1C))
    drawLine(Color.White.copy(alpha = 0.7f), Offset(w * 0.06f, 0f), Offset(w * 0.06f, h), strokeWidth = 6f)
    drawLine(Color.White.copy(alpha = 0.7f), Offset(w * 0.94f, 0f), Offset(w * 0.94f, h), strokeWidth = 6f)
    val dash = PathEffect.dashPathEffect(floatArrayOf(70f, 55f), 0f)
    drawLine(Color(0xFFFFB347).copy(alpha = 0.85f), Offset(w * 0.5f, 0f), Offset(w * 0.5f, h), strokeWidth = 8f, pathEffect = dash)
    drawLine(Color.White.copy(alpha = 0.35f), Offset(w * 0.28f, 0f), Offset(w * 0.28f, h), strokeWidth = 4f, pathEffect = dash)
    drawLine(Color.White.copy(alpha = 0.35f), Offset(w * 0.72f, 0f), Offset(w * 0.72f, h), strokeWidth = 4f, pathEffect = dash)
}

@Composable
fun ScreenColumn(style: BgStyle, content: @Composable ColumnScope.() -> Unit) {
    AppBackground(style) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content
        )
    }
}

// ---------------------------------------------------------------- basic building blocks

@Composable
fun OrangeCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    var m = modifier.fillMaxWidth().clip(shape).background(CardBg).border(1.5.dp, Orange.copy(alpha = 0.85f), shape)
    if (onClick != null) m = m.clickable(onClick = onClick)
    Column(m.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp), content = content)
}

@Composable
fun ScreenHeader(title: String, subtitle: String? = null) {
    Column(Modifier.padding(top = 4.dp)) {
        Text(title, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, color = Orange)
        if (subtitle != null) Text(subtitle, fontSize = 14.sp, color = OrangeLight)
    }
}

@Composable
fun BackHeader(title: String, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.material3.TextButton(onClick = onBack) {
            Text("< Back", color = OrangeLight, fontWeight = FontWeight.SemiBold)
        }
        Text(title, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = Orange)
    }
}

@Composable
fun SmallLabel(text: String) {
    Text(text, fontSize = 13.sp, color = OrangeLight, fontWeight = FontWeight.SemiBold)
}

@Composable
fun StatTile(label: String, value: String, modifier: Modifier = Modifier, valueSize: TextUnit = 26.sp) {
    OrangeCard(modifier) {
        Text(label, fontSize = 12.sp, color = OrangeLight)
        Text(value, fontSize = valueSize, fontWeight = FontWeight.ExtraBold, color = Orange, maxLines = 1)
    }
}

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    outlined: Boolean = false,
    height: Dp = 54.dp
) {
    val shape = RoundedCornerShape(16.dp)
    if (outlined) {
        OutlinedButton(
            onClick = onClick, modifier = modifier.height(height), enabled = enabled, shape = shape,
            border = BorderStroke(2.dp, Orange),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Orange, containerColor = Color(0x99000000))
        ) { Text(text, fontWeight = FontWeight.Bold, fontSize = 16.sp) }
    } else {
        Button(
            onClick = onClick, modifier = modifier.height(height), enabled = enabled, shape = shape,
            colors = ButtonDefaults.buttonColors(
                containerColor = Orange, contentColor = Color.Black,
                disabledContainerColor = Color(0xFF5A3A1A), disabledContentColor = Color(0xFFAA8855)
            )
        ) { Text(text, fontWeight = FontWeight.Bold, fontSize = 16.sp) }
    }
}

@Composable
fun ChoiceChip(text: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Box(
        Modifier.clip(shape)
            .background(if (selected) Orange else Color(0x99000000))
            .border(1.dp, Orange, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = if (selected) Color.Black else Orange, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
    }
}

@Composable
fun ChipRow(options: List<String>, selected: String, onSelect: (String) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { ChoiceChip(it, it == selected) { onSelect(it) } }
    }
}

@Composable
fun CheckRow(text: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onChange(!checked) },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = checked, onCheckedChange = onChange,
            colors = CheckboxDefaults.colors(checkedColor = Orange, uncheckedColor = Orange, checkmarkColor = Color.Black)
        )
        Text(text, fontSize = 14.sp)
    }
}

@Composable
fun OrangeField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    password: Boolean = false,
    singleLine: Boolean = true
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = modifier.fillMaxWidth(),
        label = { Text(label) },
        singleLine = singleLine,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Orange, unfocusedTextColor = Orange,
            focusedBorderColor = Orange, unfocusedBorderColor = OrangeDark,
            focusedLabelColor = Orange, unfocusedLabelColor = OrangeLight,
            cursorColor = Orange,
            focusedContainerColor = Color(0x99000000), unfocusedContainerColor = Color(0x99000000)
        )
    )
}

fun levelColor(l: LoadLevel): Color = when (l) {
    LoadLevel.NO_DATA -> OrangeLight
    LoadLevel.LOW -> WarnAmber
    LoadLevel.OK -> GoodGreen
    LoadLevel.CAUTION -> WarnAmber
    LoadLevel.HIGH -> DangerRed
}

// ---------------------------------------------------------------- AI + markdown

@Composable
fun MarkdownText(text: String, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        text.lines().forEach { raw ->
            val line = raw.trim()
            when {
                line.isEmpty() -> Spacer(Modifier.height(4.dp))
                line.startsWith("#") -> Text(
                    inlineMd(line.trimStart('#').trim()),
                    fontSize = 17.sp, fontWeight = FontWeight.Bold, color = OrangeLight,
                    modifier = Modifier.padding(top = 6.dp)
                )
                line.startsWith("- ") || line.startsWith("* ") -> Row {
                    Text("•  ", fontWeight = FontWeight.Bold)
                    Text(inlineMd(line.drop(2)), modifier = Modifier.weight(1f))
                }
                else -> Text(inlineMd(line))
            }
        }
    }
}

private fun inlineMd(s: String): AnnotatedString = buildAnnotatedString {
    s.replace("`", "").split("**").forEachIndexed { i, part ->
        if (i % 2 == 1) withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(part) } else append(part)
    }
}

@Composable
fun AiResultCard(
    title: String,
    result: AiResult,
    hint: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: () -> Unit = {}
) {
    OrangeCard(modifier) {
        Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        when {
            result.loading -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CircularProgressIndicator(Modifier.size(22.dp), color = Orange, strokeWidth = 3.dp)
                Text("AI Coach is thinking...")
            }
            result.error.isNotBlank() -> Text(result.error, color = DangerRed, fontSize = 13.sp)
            result.text.isNotBlank() -> MarkdownText(result.text)
            else -> Text(hint, color = OrangeLight, fontSize = 14.sp)
        }
        if (actionLabel != null && !result.loading) {
            Spacer(Modifier.height(4.dp))
            PrimaryButton(
                if (result.text.isBlank()) actionLabel else "Refresh",
                onAction, Modifier.fillMaxWidth()
            )
        }
    }
}

// ---------------------------------------------------------------- run widgets

@Composable
fun RunRow(run: RunRecord, onClick: () -> Unit) {
    OrangeCard(onClick = onClick) {
        Text(Fmt.date(run.startTime), fontSize = 12.sp, color = OrangeLight)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("${Fmt.km(run.distanceM)} km", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
            Column(horizontalAlignment = Alignment.End) {
                Text(Fmt.duration(run.durationSec), fontWeight = FontWeight.Bold)
                Text("${Fmt.pace(run.avgPaceSecPerKm)} /km", color = OrangeLight, fontSize = 13.sp)
            }
        }
    }
}

/** Draws a run's path on a dark grid (no map tiles, no API key needed). */
@Composable
fun RouteCanvas(points: List<TrackPoint>, modifier: Modifier = Modifier) {
    Box(modifier) {
        Canvas(Modifier.matchParentSize()) {
            val grid = Orange.copy(alpha = 0.10f)
            var x = 0f
            while (x < size.width) { drawLine(grid, Offset(x, 0f), Offset(x, size.height), 1f); x += 48f }
            var y = 0f
            while (y < size.height) { drawLine(grid, Offset(0f, y), Offset(size.width, y), 1f); y += 48f }
            if (points.size < 2) return@Canvas

            val minLat = points.minOf { it.lat }
            val maxLat = points.maxOf { it.lat }
            val minLon = points.minOf { it.lon }
            val maxLon = points.maxOf { it.lon }
            val kx = cos(Math.toRadians((minLat + maxLat) / 2.0))
            val spanX = max((maxLon - minLon) * kx, 1e-5)
            val spanY = max(maxLat - minLat, 1e-5)
            val pad = 28f
            val scale = min((size.width - 2 * pad) / spanX, (size.height - 2 * pad) / spanY)
            val offX = (size.width - spanX * scale) / 2.0
            val offY = (size.height - spanY * scale) / 2.0

            fun pos(p: TrackPoint): Offset = Offset(
                (offX + (p.lon - minLon) * kx * scale).toFloat(),
                (size.height - offY - (p.lat - minLat) * scale).toFloat()
            )

            val step = max(1, points.size / 1500)
            val path = Path()
            var i = 0
            while (i < points.size) {
                val o = pos(points[i])
                if (i == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y)
                i += step
            }
            val last = pos(points.last())
            path.lineTo(last.x, last.y)

            drawPath(path, Orange.copy(alpha = 0.25f), style = Stroke(width = 18f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(path, Orange, style = Stroke(width = 7f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawCircle(Color.White, 11f, pos(points.first()))
            drawCircle(Color.White, 15f, last)
            drawCircle(Orange, 10f, last)
        }
        if (points.size < 2) {
            Text("Waiting for GPS...", Modifier.align(Alignment.Center), color = OrangeLight)
        }
    }
}
