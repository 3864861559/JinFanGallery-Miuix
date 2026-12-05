package com.jinfan.gallery.miuix

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import com.jinfan.gallery.miuix.R
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Miuix 官方浅色 token（摘自 ColorsKt / TextStylesKt） */
object Tokens {
    val Primary = Color(0xFF3482FF)
    val PrimaryLight = Color(0xFFEAF2FF)
    val Background = Color(0xFFF7F7F7)
    val Surface = Color(0xFFFFFFFF)
    val SurfaceAlt = Color(0xFFF2F2F2)
    val TextMain = Color(0xFF303030)
    val TextSecond = Color(0xFF959595)
    val TextWeak = Color(0xFFB2B2B2)
    val Divider = Color(0xFFE6E6E6)
    val Error = Color(0xFFE94634)
    val OnPrimary = Color(0xFFFFFFFF)
}

/** MiSans：Regular / Bold 两个字重 */
val MiSans = FontFamily(
    Font(R.font.misans_regular, FontWeight.Normal),
    Font(R.font.misans_bold, FontWeight.Bold),
)

@androidx.compose.runtime.Composable
fun miuixText(size: Int, weight: FontWeight = FontWeight.Normal, color: Color = top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.onBackground) =
    TextStyle(
        fontSize = size.sp,
        fontWeight = weight,
        color = color,
        lineHeight = (size * 1.2f).sp,
        fontFamily = MiSans,
    )
