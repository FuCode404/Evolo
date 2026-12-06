package com.evolo.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp

internal val EvoloTypography = Typography(
    displayLarge = TextStyle(
        fontSize = 40.sp,
        lineHeight = 58.sp,
        fontWeight = FontWeight.Medium,
        fontFeatureSettings = "tnum",
        lineHeightStyle = LineHeightStyle(
            alignment = LineHeightStyle.Alignment.Center,
            trim = LineHeightStyle.Trim.Both,
        ),
    ),
    titleLarge = TextStyle(fontSize = 22.sp, lineHeight = 32.sp, fontWeight = FontWeight.Medium),
    headlineSmall = TextStyle(fontSize = 17.sp, lineHeight = 25.sp, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 22.sp, fontWeight = FontWeight.Normal),
    labelSmall = TextStyle(fontSize = 12.sp, lineHeight = 18.sp, fontWeight = FontWeight.Normal),
    labelLarge = TextStyle(fontSize = 15.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 18.sp, fontWeight = FontWeight.Normal),
    titleMedium = TextStyle(fontSize = 17.sp, lineHeight = 25.sp, fontWeight = FontWeight.Medium),
    bodyMedium = TextStyle(fontSize = 15.sp, lineHeight = 22.sp, fontWeight = FontWeight.Normal),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 18.sp, fontWeight = FontWeight.Normal),
)

object EvoloTypographyTokens {
    val display get() = EvoloTypography.displayLarge
    val title get() = EvoloTypography.titleLarge
    val headline get() = EvoloTypography.headlineSmall
    val body get() = EvoloTypography.bodyLarge
    val caption get() = EvoloTypography.labelSmall
    val labelLarge get() = EvoloTypography.labelLarge
    val labelMedium get() = EvoloTypography.labelMedium
    val titleMedium get() = EvoloTypography.titleMedium
    val bodyMedium get() = EvoloTypography.bodyMedium
    val bodySmall get() = EvoloTypography.bodySmall
}
