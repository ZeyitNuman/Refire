package com.refire.app

import android.graphics.Color as AndroidColor
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val RefireRenkleri = darkColorScheme(
    primary = Color(0xFFFF7A2F),
    onPrimary = Color(0xFF2A1000),
    primaryContainer = Color(0xFF4A2210),
    onPrimaryContainer = Color(0xFFFFDCC8),
    secondary = Color(0xFFFFB545),
    secondaryContainer = Color(0xFF4A2210),
    onSecondaryContainer = Color(0xFFFFDCC8),
    tertiary = Color(0xFF7FB7A4), // Mola rengi: ateşin karşısında serin.
    background = Color(0xFF120D0B),
    onBackground = Color(0xFFF8F0EA),
    surface = Color(0xFF120D0B),
    onSurface = Color(0xFFF8F0EA),
    onSurfaceVariant = Color(0xFFC4B3A7),
    surfaceContainer = Color(0xFF1A1411),
    surfaceContainerHigh = Color(0xFF231B17),
    surfaceContainerHighest = Color(0xFF261D18),
    outline = Color(0xFF8A766A),
    outlineVariant = Color(0xFF43362E),
)

private val RefireYazilari = Typography().run {
    fun TextStyle.kalin() = copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp)
    copy(
        displayLarge = displayLarge.kalin(),
        displayMedium = displayMedium.kalin(),
        displaySmall = displaySmall.kalin(),
        headlineLarge = headlineLarge.kalin(),
        headlineMedium = headlineMedium.kalin(),
        headlineSmall = headlineSmall.kalin(),
        titleLarge = titleLarge.kalin(),
        titleMedium = titleMedium.copy(fontWeight = FontWeight.SemiBold),
        labelLarge = labelLarge.copy(fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
    )
}

private val RefireKoseleri = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
)

@Composable
fun RefireTema(icerik: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = RefireRenkleri,
        typography = RefireYazilari,
        shapes = RefireKoseleri,
        content = icerik,
    )
}

fun ComponentActivity.koyuTamEkran() {
    enableEdgeToEdge(
        statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
        navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
    )
}
