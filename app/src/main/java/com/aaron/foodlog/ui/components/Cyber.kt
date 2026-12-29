@file:OptIn(ExperimentalMaterial3Api::class)

package com.aaron.foodlog.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aaron.foodlog.ui.theme.Neon

/** Black backdrop with a faint neon grid and a magenta/cyan haze. */
@Composable
fun CyberBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier
            .fillMaxSize()
            .background(Neon.Bg)
            .drawBehind {
                val step = 28.dp.toPx()
                val grid = Neon.Cyan.copy(alpha = 0.045f)
                var x = 0f
                while (x < size.width) {
                    drawLine(grid, Offset(x, 0f), Offset(x, size.height), 1f); x += step
                }
                var y = 0f
                while (y < size.height) {
                    drawLine(grid, Offset(0f, y), Offset(size.width, y), 1f); y += step
                }
                drawRect(
                    Brush.radialGradient(
                        listOf(Neon.Magenta.copy(alpha = 0.10f), Color.Transparent),
                        center = Offset(size.width * 0.9f, 0f),
                        radius = size.width * 0.9f,
                    )
                )
                drawRect(
                    Brush.radialGradient(
                        listOf(Neon.Cyan.copy(alpha = 0.07f), Color.Transparent),
                        center = Offset(0f, size.height),
                        radius = size.width,
                    )
                )
            },
    ) {
        // Default text/icon colour for everything inside. Without this, Text with no explicit
        // colour falls back to black, which is invisible on the dark background.
        CompositionLocalProvider(LocalContentColor provides Neon.Text) { content() }
    }
}

/**
 * HUD panel: chamfered corners, gradient fill, neon gradient border and bright corner brackets.
 */
@Composable
fun NeonPanel(
    modifier: Modifier = Modifier,
    accent: Color = Neon.Cyan,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val cut = 14.dp
    val shape = CutCornerShape(topEnd = cut, bottomStart = cut)
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .background(Brush.verticalGradient(listOf(Neon.PanelHi.copy(alpha = 0.92f), Neon.Panel.copy(alpha = 0.92f))))
            .border(
                BorderStroke(
                    1.dp,
                    Brush.linearGradient(listOf(accent.copy(alpha = 0.85f), accent.copy(alpha = 0.12f), Neon.Magenta.copy(alpha = 0.45f))),
                ),
                shape,
            )
            .drawWithContent {
                drawContent()
                val len = 18.dp.toPx()
                val w = 2.5.dp.toPx()
                // top-left bracket
                drawLine(accent, Offset(0f, w / 2), Offset(len, w / 2), w)
                drawLine(accent, Offset(w / 2, 0f), Offset(w / 2, len), w)
                // bottom-right bracket
                drawLine(accent, Offset(size.width - len, size.height - w / 2), Offset(size.width, size.height - w / 2), w)
                drawLine(accent, Offset(size.width - w / 2, size.height - len), Offset(size.width - w / 2, size.height), w)
            },
        content = content,
    )
}

/** Text with a neon glow. */
@Composable
fun GlowText(
    text: String,
    color: Color,
    style: TextStyle,
    modifier: Modifier = Modifier,
    glow: Float = 22f,
    maxLines: Int = Int.MAX_VALUE,
) {
    Text(
        text = text,
        modifier = modifier,
        color = color,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        style = style.copy(shadow = Shadow(color = color.copy(alpha = 0.75f), offset = Offset.Zero, blurRadius = glow)),
    )
}

/** Small dim uppercase label, e.g. "EATEN". */
@Composable
fun HudLabel(text: String, modifier: Modifier = Modifier, color: Color = Neon.TextDim) {
    Text(
        text.uppercase(),
        modifier = modifier,
        color = color,
        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 2.sp),
    )
}

/** Section heading styled like "// BREAKFAST". */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, color: Color = Neon.Cyan) {
    GlowText("// " + text.uppercase(), color, MaterialTheme.typography.titleMedium, modifier, glow = 14f, maxLines = 1)
}

private val buttonShape = CutCornerShape(topStart = 10.dp, bottomEnd = 10.dp)

@Composable
fun NeonButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = Neon.Cyan,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    Button(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = buttonShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = accent,
            contentColor = Neon.Bg,
            disabledContainerColor = accent.copy(alpha = 0.2f),
            disabledContentColor = Neon.TextDim,
        ),
        content = content,
    )
}

@Composable
fun NeonOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = Neon.Cyan,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = buttonShape,
        border = BorderStroke(1.dp, if (enabled) accent else accent.copy(alpha = 0.3f)),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = accent, containerColor = accent.copy(alpha = 0.06f)),
        content = content,
    )
}

@Composable
fun cyberTopBarColors(): TopAppBarColors = TopAppBarDefaults.topAppBarColors(
    containerColor = Neon.Bg.copy(alpha = 0.85f),
    scrolledContainerColor = Neon.Bg,
    titleContentColor = Neon.Cyan,
    navigationIconContentColor = Neon.Cyan,
    actionIconContentColor = Neon.Cyan,
)

/** Thin neon rule. */
@Composable
fun NeonDivider(modifier: Modifier = Modifier, color: Color = Neon.Cyan.copy(alpha = 0.18f), thickness: Dp = 1.dp) {
    Box(
        modifier
            .fillMaxWidth()
            .drawBehind { drawLine(color, Offset(0f, 0f), Offset(size.width, 0f), thickness.toPx()) }
    )
}

/** Horizontal stacked bar for the protein/carb/fat calorie split. */
@Composable
fun MacroSplitBar(protein: Double, carbs: Double, fat: Double, modifier: Modifier = Modifier) {
    val p = protein * 4
    val c = carbs * 4
    val f = fat * 9
    val total = p + c + f
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(CutCornerShape(3.dp))
                .background(Neon.Line)
                .drawBehind {
                    if (total <= 0) return@drawBehind
                    var x = 0f
                    listOf(p to Neon.Cyan, c to Neon.Magenta, f to Neon.Yellow).forEach { (v, col) ->
                        val w = (v / total * size.width).toFloat()
                        drawRect(col, topLeft = Offset(x, 0f), size = Size(w, size.height))
                        x += w
                    }
                }
        )
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            MacroKey("P", protein, p, total, Neon.Cyan, Modifier.weight(1f))
            MacroKey("C", carbs, c, total, Neon.Magenta, Modifier.weight(1f))
            MacroKey("F", fat, f, total, Neon.Yellow, Modifier.weight(1f))
        }
    }
}

@Composable
private fun MacroKey(letter: String, grams: Double, kcal: Double, total: Double, color: Color, modifier: Modifier) {
    val pct = if (total > 0) (kcal / total * 100).toInt() else 0
    Text(
        "$letter ${String.format(java.util.Locale.US, "%.0f", grams)}g · $pct%",
        modifier = modifier,
        color = color,
        style = MaterialTheme.typography.labelMedium,
    )
}
