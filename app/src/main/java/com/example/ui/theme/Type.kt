package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontLoadingStrategy
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

// Use FontLoadingStrategy.Async so large CJK .ttf files never block the UI thread during
// MainActivity's initial SurfaceSyncGroup (wmsSync-VRI[MainActivity]#0) frame window.
val RoyalSerifFamily = FontFamily(
    Font(R.font.noto_serif_kr, FontWeight.Normal, loadingStrategy = FontLoadingStrategy.Async),
    Font(R.font.noto_serif_kr, FontWeight.Medium, loadingStrategy = FontLoadingStrategy.Async),
    Font(R.font.noto_serif_kr, FontWeight.SemiBold, loadingStrategy = FontLoadingStrategy.Async),
    Font(R.font.noto_serif_kr, FontWeight.Bold, loadingStrategy = FontLoadingStrategy.Async)
)

val RoyalSansFamily = FontFamily(
    Font(R.font.noto_sans_kr, FontWeight.Normal, loadingStrategy = FontLoadingStrategy.Async),
    Font(R.font.noto_sans_kr, FontWeight.Medium, loadingStrategy = FontLoadingStrategy.Async),
    Font(R.font.noto_sans_kr, FontWeight.SemiBold, loadingStrategy = FontLoadingStrategy.Async),
    Font(R.font.noto_sans_kr, FontWeight.Bold, loadingStrategy = FontLoadingStrategy.Async)
)

val ImperialLatinFamily = FontFamily(
    Font(R.font.cinzel, FontWeight.Normal, loadingStrategy = FontLoadingStrategy.Async),
    Font(R.font.cinzel, FontWeight.SemiBold, loadingStrategy = FontLoadingStrategy.Async),
    Font(R.font.cinzel, FontWeight.Bold, loadingStrategy = FontLoadingStrategy.Async)
)

val Typography = Typography(
    displayLarge = TextStyle(
        fontFamily = RoyalSerifFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 36.sp,
        lineHeight = 44.sp,
        letterSpacing = (-0.5).sp
    ),
    displayMedium = TextStyle(
        fontFamily = RoyalSerifFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.25).sp
    ),
    headlineLarge = TextStyle(
        fontFamily = RoyalSerifFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 30.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = RoyalSerifFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 25.sp
    ),
    titleLarge = TextStyle(
        fontFamily = RoyalSerifFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    titleMedium = TextStyle(
        fontFamily = RoyalSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    titleSmall = TextStyle(
        fontFamily = RoyalSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = RoyalSansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = RoyalSansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 18.sp
    ),
    bodySmall = TextStyle(
        fontFamily = RoyalSansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 15.sp
    ),
    labelLarge = TextStyle(
        fontFamily = RoyalSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.3.sp
    ),
    labelMedium = TextStyle(
        fontFamily = RoyalSansFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.2.sp
    ),
    labelSmall = TextStyle(
        fontFamily = RoyalSansFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 13.sp,
        letterSpacing = 0.2.sp
    )
)
