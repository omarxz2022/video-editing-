package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

val DisplayFontFamily = FontFamily(Font(R.font.space_grotesk, FontWeight.Normal))
val BodyFontFamily = FontFamily(Font(R.font.plus_jakarta_sans, FontWeight.Normal))
val MonoFontFamily = FontFamily(Font(R.font.jetbrains_mono, FontWeight.Normal))

// Bundled Offline Font Families for Video Text Layer
val ArabicAmiriFamily = FontFamily(Font(R.font.amiri, FontWeight.Normal))
val ArabicScheherazadeFamily = FontFamily(Font(R.font.scheherazade_new, FontWeight.Normal))
val ArabicArefRuqaaFamily = FontFamily(Font(R.font.aref_ruqaa, FontWeight.Normal))
val ArabicReemKufiFamily = FontFamily(Font(R.font.reem_kufi, FontWeight.Normal))
val ArabicCairoFamily = FontFamily(Font(R.font.cairo, FontWeight.Normal))
val ArabicNotoNaskhFamily = FontFamily(Font(R.font.noto_naskh_arabic, FontWeight.Normal))
val ArabicRakkasFamily = FontFamily(Font(R.font.rakkas, FontWeight.Normal))

val EnglishCinzelFamily = FontFamily(Font(R.font.cinzel, FontWeight.Normal))
val EnglishBebasFamily = FontFamily(Font(R.font.bebas_neue, FontWeight.Normal))
val EnglishPlayfairFamily = FontFamily(Font(R.font.playfair_display, FontWeight.Normal))
val EnglishOrbitronFamily = FontFamily(Font(R.font.orbitron, FontWeight.Normal))

val Typography =
  Typography(
    headlineLarge =
      TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.5).sp,
      ),
    headlineSmall =
      TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
      ),
    titleMedium =
      TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
      ),
    bodyLarge =
      TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
      ),
    bodyMedium =
      TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
      ),
    labelMedium =
      TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
      ),
    labelSmall =
      TextStyle(
        fontFamily = MonoFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
      ),
  )
