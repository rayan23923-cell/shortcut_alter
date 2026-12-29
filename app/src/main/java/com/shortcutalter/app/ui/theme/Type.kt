package com.shortcutalter.app.ui.theme

import androidx.compose.ui.unit.sp
import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.shortcutalter.app.R

/**
 * Readex Pro (SIL Open Font License, docs/licenses/ReadexPro-OFL.txt): a modern geometric
 * typeface drawn for Arabic and Latin together, so mixed Arabic/English text keeps one
 * rhythm. Bundled as a single variable font; each weight is an instance of its wght axis
 * (160-700), which needs API 26 — the app's minSdk.
 */
@OptIn(ExperimentalTextApi::class)
private fun readex(weight: FontWeight) = Font(
    R.font.readex_pro,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight.coerceIn(160, 700))),
)

val ReadexPro = FontFamily(
    readex(FontWeight.Light),
    readex(FontWeight.Normal),
    readex(FontWeight.Medium),
    readex(FontWeight.SemiBold),
    readex(FontWeight.Bold),
    readex(FontWeight.ExtraBold),
)

/**
 * Material's type scale in [family]. Letters keep the spacing they were drawn with (Material
 * tracks its small styles for Roboto, which pulls Arabic's joined letters apart), headings are
 * one weight everywhere, and the small print is a step larger than Material's.
 */
fun typographyFor(family: FontFamily): Typography = Typography().let { t ->
    fun TextStyle.readex(weight: FontWeight? = fontWeight) = copy(fontFamily = family, letterSpacing = 0.sp, fontWeight = weight)
    Typography(
        displayLarge = t.displayLarge.readex(),
        displayMedium = t.displayMedium.readex(),
        displaySmall = t.displaySmall.readex(),
        headlineLarge = t.headlineLarge.readex(FontWeight.SemiBold),
        headlineMedium = t.headlineMedium.readex(FontWeight.SemiBold),
        headlineSmall = t.headlineSmall.readex(FontWeight.SemiBold),
        titleLarge = t.titleLarge.readex(FontWeight.SemiBold),
        titleMedium = t.titleMedium.readex(),
        titleSmall = t.titleSmall.readex(),
        bodyLarge = t.bodyLarge.readex(),
        bodyMedium = t.bodyMedium.readex(),
        bodySmall = t.bodySmall.readex().copy(fontSize = 13.sp, lineHeight = 18.sp),
        labelLarge = t.labelLarge.readex(),
        labelMedium = t.labelMedium.readex(),
        labelSmall = t.labelSmall.readex(),
    )
}

val WamidTypography: Typography = typographyFor(ReadexPro)
