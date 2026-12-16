package com.dorfik.ansettings

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight

/** Google Sans Flex (OFL) for Latin plus Onest (OFL) for Cyrillic, merged into one family. See LICENSES/. */
val AnSans = FontFamily(
    Font(R.font.an_sans_400, FontWeight.Normal),
    Font(R.font.an_sans_500, FontWeight.Medium),
    Font(R.font.an_sans_700, FontWeight.Bold),
)

@Composable
fun anTypography(): Typography = remember {
    val d = Typography()
    Typography(
        displayLarge = d.displayLarge.copy(fontFamily = AnSans), displayMedium = d.displayMedium.copy(fontFamily = AnSans),
        displaySmall = d.displaySmall.copy(fontFamily = AnSans), headlineLarge = d.headlineLarge.copy(fontFamily = AnSans),
        headlineMedium = d.headlineMedium.copy(fontFamily = AnSans), headlineSmall = d.headlineSmall.copy(fontFamily = AnSans),
        titleLarge = d.titleLarge.copy(fontFamily = AnSans), titleMedium = d.titleMedium.copy(fontFamily = AnSans),
        titleSmall = d.titleSmall.copy(fontFamily = AnSans), bodyLarge = d.bodyLarge.copy(fontFamily = AnSans),
        bodyMedium = d.bodyMedium.copy(fontFamily = AnSans), bodySmall = d.bodySmall.copy(fontFamily = AnSans),
        labelLarge = d.labelLarge.copy(fontFamily = AnSans), labelMedium = d.labelMedium.copy(fontFamily = AnSans),
        labelSmall = d.labelSmall.copy(fontFamily = AnSans),
    )
}
