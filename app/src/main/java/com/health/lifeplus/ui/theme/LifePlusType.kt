package com.health.lifeplus.ui.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.health.lifeplus.R

val PoppinsFamily = FontFamily(
    Font(R.font.poppins_regular, FontWeight.Normal),
    Font(R.font.poppins_medium, FontWeight.Medium),
    Font(R.font.poppins_semibold, FontWeight.SemiBold),
    Font(R.font.poppins_bold, FontWeight.Bold),
)

object LifePlusType {
    val display = TextStyle(
        fontFamily = PoppinsFamily,
        fontSize = 36.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.4).sp,
        lineHeight = 42.sp,
    )
    val title = TextStyle(
        fontFamily = PoppinsFamily,
        fontSize = 28.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = (-0.2).sp,
        lineHeight = 34.sp,
    )
    val body = TextStyle(
        fontFamily = PoppinsFamily,
        fontSize = 16.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 22.sp,
    )
    val section = TextStyle(
        fontFamily = PoppinsFamily,
        fontSize = 18.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 24.sp,
    )
    val value = TextStyle(
        fontFamily = PoppinsFamily,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 15.sp,
    )
    val label = TextStyle(
        fontFamily = PoppinsFamily,
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
        lineHeight = 19.sp,
    )
    val caption = TextStyle(
        fontFamily = PoppinsFamily,
        fontSize = 10.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 14.sp,
    )
    val big = TextStyle(
        fontFamily = PoppinsFamily,
        fontSize = 32.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.4).sp,
        lineHeight = 36.sp,
    )
}
