package com.artvideo.tv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.artvideo.tv.R

object Palette {
    val Background = Color(0xFF14181A)
    val Surface = Color(0xFF20272A)
    val Text = Color(0xFFEEF1EE)
    val Muted = Color(0xFFA5B1AD)
    val MutedOnLight = Color(0xFF46514D)
    val Accent = Color(0xFF8FD0B8)
    val OnAccent = Color(0xFF10211B)
    val Selected = Color(0xFF2F7D63)
    val Focus = Color.White
}

@OptIn(ExperimentalTextApi::class)
private fun hanken(weight: FontWeight) = Font(
    R.font.hanken_grotesk,
    weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)

private val HankenGrotesk =
    FontFamily(hanken(FontWeight.Normal), hanken(FontWeight.Medium), hanken(FontWeight.SemiBold))

fun textStyle(
    size: Int = 28,
    weight: FontWeight = FontWeight.Normal,
    color: Color = Palette.Text,
    lineHeight: Float = 1.3f,
) = TextStyle(
    fontFamily = HankenGrotesk,
    fontSize = size.sp,
    fontWeight = weight,
    color = color,
    lineHeight = lineHeight.em,
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
)

@Composable
fun Label(
    text: String,
    modifier: Modifier = Modifier,
    size: Int = 28,
    weight: FontWeight = FontWeight.Normal,
    color: Color = Palette.Text,
    lineHeight: Float = 1.3f,
    maxLines: Int = 1,
) {
    BasicText(
        text,
        modifier,
        textStyle(size, weight, color, lineHeight),
        overflow = TextOverflow.Ellipsis,
        maxLines = maxLines,
    )
}

/**
 * A 1920 × 1080 stage that fills the TV at any resolution. Inside it, 1.dp and 1.sp are one pixel
 * of the design, so sizes in the UI code can be compared with the design directly.
 */
@Composable
fun TvStage(content: @Composable BoxScope.() -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize().background(Palette.Background), Alignment.Center) {
        val scale = minOf(constraints.maxWidth / 1920f, constraints.maxHeight / 1080f)
        // Follows the TV's text size setting as far as the layouts can stretch.
        val fontScale = LocalDensity.current.fontScale.coerceIn(1f, 1.15f)
        CompositionLocalProvider(LocalDensity provides Density(scale, fontScale)) {
            Box(Modifier.requiredSize(1920.dp, 1080.dp), content = content)
        }
    }
}
