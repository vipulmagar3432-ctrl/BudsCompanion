package com.budscompanion.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.budscompanion.app.data.BudColorTheme
import com.budscompanion.app.ui.theme.BatteryGreen

/**
 * Crisp vector Canvas artwork depicting Galaxy Buds2 Pro earbuds & open charging case.
 * Supports Graphite, Bora Purple, and White colorways with zero external PNG dependencies.
 */
@Composable
fun BudsHeroIllustration(
    colorTheme: BudColorTheme,
    isConnected: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 156.dp
) {
    val (shellTop, shellBottom, accentRing, caseOuter, caseInner) = when (colorTheme) {
        BudColorTheme.GRAPHITE -> BudsPalette(
            shellTop = Color(0xFF565B68),
            shellBottom = Color(0xFF23262E),
            accentRing = Color(0xFF8A92A6),
            caseOuter = Color(0xFF2A2D35),
            caseInner = Color(0xFF14161B)
        )
        BudColorTheme.BORA_PURPLE -> BudsPalette(
            shellTop = Color(0xFFABA0FF),
            shellBottom = Color(0xFF5A4BA8),
            accentRing = Color(0xFFD5CEFF),
            caseOuter = Color(0xFF3E356B),
            caseInner = Color(0xFF221D3D)
        )
        BudColorTheme.WHITE -> BudsPalette(
            shellTop = Color(0xFFFFFFFF),
            shellBottom = Color(0xFFC5C9D4),
            accentRing = Color(0xFF8F96A8),
            caseOuter = Color(0xFFDDE0E6),
            caseInner = Color(0xFF7D8291)
        )
    }

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        // Ambient glow behind connected buds
        if (isConnected) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x443E91FF), Color.Transparent),
                    center = Offset(w * 0.5f, h * 0.42f),
                    radius = w * 0.48f
                ),
                radius = w * 0.48f,
                center = Offset(w * 0.5f, h * 0.42f)
            )
        }

        // Open charging case (background lower half)
        val caseWidth = w * 0.58f
        val caseHeight = h * 0.30f
        val caseLeft = (w - caseWidth) / 2f
        val caseTop = h * 0.62f

        // Open lid
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(caseOuter.copy(alpha = 0.9f), caseInner)),
            topLeft = Offset(caseLeft + w * 0.02f, caseTop - h * 0.14f),
            size = Size(caseWidth - w * 0.04f, h * 0.22f),
            cornerRadius = CornerRadius(w * 0.11f, w * 0.11f)
        )

        // Base body
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(caseOuter, caseOuter.copy(alpha = 0.72f))),
            topLeft = Offset(caseLeft, caseTop),
            size = Size(caseWidth, caseHeight),
            cornerRadius = CornerRadius(w * 0.12f, w * 0.12f)
        )
        drawRoundRect(
            color = Color.White.copy(alpha = 0.12f),
            topLeft = Offset(caseLeft, caseTop),
            size = Size(caseWidth, caseHeight),
            cornerRadius = CornerRadius(w * 0.12f, w * 0.12f),
            style = Stroke(width = 1.6f)
        )

        // Inner cradle recess
        drawRoundRect(
            color = caseInner,
            topLeft = Offset(caseLeft + w * 0.06f, caseTop + h * 0.03f),
            size = Size(caseWidth - w * 0.12f, h * 0.08f),
            cornerRadius = CornerRadius(w * 0.05f, w * 0.05f)
        )

        // Case LED indicator
        drawCircle(
            color = if (isConnected) BatteryGreen else Color(0xFF565963),
            radius = w * 0.018f,
            center = Offset(w * 0.5f, caseTop + caseHeight * 0.62f)
        )

        // Left Earbud
        rotate(degrees = -14f, pivot = Offset(w * 0.30f, h * 0.36f)) {
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(shellTop, shellBottom),
                    center = Offset(w * 0.26f, h * 0.29f),
                    radius = w * 0.24f
                ),
                topLeft = Offset(w * 0.15f, h * 0.18f),
                size = Size(w * 0.27f, h * 0.34f)
            )
            // Acoustic vent grille
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.45f),
                topLeft = Offset(w * 0.22f, h * 0.25f),
                size = Size(w * 0.11f, h * 0.045f),
                cornerRadius = CornerRadius(12f, 12f)
            )
            // Touch panel highlight ring
            drawOval(
                color = accentRing.copy(alpha = 0.45f),
                topLeft = Offset(w * 0.20f, h * 0.33f),
                size = Size(w * 0.15f, h * 0.12f),
                style = Stroke(width = 2.2f)
            )
            // Ear tip silhouette
            drawOval(
                color = Color(0xFF1A1C22),
                topLeft = Offset(w * 0.32f, h * 0.40f),
                size = Size(w * 0.11f, h * 0.09f)
            )
        }

        // Right Earbud
        rotate(degrees = 14f, pivot = Offset(w * 0.70f, h * 0.36f)) {
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(shellTop, shellBottom),
                    center = Offset(w * 0.66f, h * 0.29f),
                    radius = w * 0.24f
                ),
                topLeft = Offset(w * 0.58f, h * 0.18f),
                size = Size(w * 0.27f, h * 0.34f)
            )
            // Acoustic vent grille
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.45f),
                topLeft = Offset(w * 0.67f, h * 0.25f),
                size = Size(w * 0.11f, h * 0.045f),
                cornerRadius = CornerRadius(12f, 12f)
            )
            // Touch panel highlight ring
            drawOval(
                color = accentRing.copy(alpha = 0.45f),
                topLeft = Offset(w * 0.65f, h * 0.33f),
                size = Size(w * 0.15f, h * 0.12f),
                style = Stroke(width = 2.2f)
            )
            // Ear tip silhouette
            drawOval(
                color = Color(0xFF1A1C22),
                topLeft = Offset(w * 0.57f, h * 0.40f),
                size = Size(w * 0.11f, h * 0.09f)
            )
        }
    }
}

private data class BudsPalette(
    val shellTop: Color,
    val shellBottom: Color,
    val accentRing: Color,
    val caseOuter: Color,
    val caseInner: Color
)
