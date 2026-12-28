package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.BrushedGold
import com.example.ui.theme.BrushedGoldLight
import com.example.ui.theme.MorningGloryBlue
import com.example.ui.theme.MorningGloryBlueDark
import com.example.ui.theme.MorningGlorySky
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Full-screen edge-to-edge Blue + Morning Glory animated logo splash screen.
 * Displays ONLY the circular "ARAVALI STEEL" mountain-and-ring logo centered
 * with a subtle zoom/glow entrance and diagonal metallic sheen sweep (~1.85s),
 * then triggers [onFinished] for a smooth cross-fade into the app.
 *
 * Uses the bundled PNG logo directly so it works 100% offline with zero video lag.
 */
@Composable
fun AnimatedLogoSplashScreen(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val logoScale = remember { Animatable(0.80f) }
    val logoAlpha = remember { Animatable(0f) }
    val glowPulse = remember { Animatable(0.25f) }
    val sheenProgress = remember { Animatable(-0.6f) }

    LaunchedEffect(Unit) {
        launch {
            logoAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 520, easing = LinearOutSlowInEasing)
            )
        }
        launch {
            logoScale.animateTo(
                targetValue = 1.0f,
                animationSpec = tween(durationMillis = 780, easing = FastOutSlowInEasing)
            )
            // Subtle breathing zoom settle before cross-fade
            logoScale.animateTo(
                targetValue = 1.045f,
                animationSpec = tween(durationMillis = 920, easing = FastOutSlowInEasing)
            )
        }
        launch {
            glowPulse.animateTo(
                targetValue = 0.85f,
                animationSpec = tween(durationMillis = 860, easing = FastOutSlowInEasing)
            )
            glowPulse.animateTo(
                targetValue = 0.55f,
                animationSpec = tween(durationMillis = 860, easing = FastOutSlowInEasing)
            )
        }
        launch {
            delay(380)
            sheenProgress.animateTo(
                targetValue = 1.6f,
                animationSpec = tween(durationMillis = 1050, easing = LinearEasing)
            )
        }
        delay(1850)
        onFinished()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MorningGloryBlueDark,
                        MorningGloryBlue,
                        MorningGlorySky
                    )
                )
            )
            .testTag("animated_logo_splash_screen"),
        contentAlignment = Alignment.Center
    ) {
        // Subtle radial ambient glow behind the logo medallion
        Canvas(modifier = Modifier.size(340.dp)) {
            val glowAlpha = glowPulse.value
            val radius = size.minDimension * (0.42f + 0.08f * glowAlpha)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        BrushedGoldLight.copy(alpha = 0.30f * glowAlpha),
                        Color.White.copy(alpha = 0.24f * glowAlpha),
                        Color.Transparent
                    ),
                    center = center,
                    radius = radius
                ),
                radius = radius,
                center = center
            )
        }

        // Centered circular "ARAVALI STEEL" mountain-and-ring medallion ONLY (no extra text/loaders)
        Box(
            modifier = Modifier
                .size(196.dp)
                .graphicsLayer {
                    scaleX = logoScale.value
                    scaleY = logoScale.value
                    alpha = logoAlpha.value
                }
                .shadow(
                    elevation = 24.dp,
                    shape = CircleShape,
                    ambientColor = Color.Black.copy(alpha = 0.38f),
                    spotColor = MorningGloryBlueDark.copy(alpha = 0.55f)
                )
                .clip(CircleShape)
                .background(Color.White)
                .border(
                    width = 3.5.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            BrushedGoldLight,
                            BrushedGold,
                            Color.White.copy(alpha = 0.90f),
                            BrushedGold
                        )
                    ),
                    shape = CircleShape
                )
                .testTag("splash_brand_logo"),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_aravalli_brand_logo),
                contentDescription = "Aravalli Steel Logo",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
            )

            // Diagonal metallic sheen sweep across the circular logo
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
            ) {
                val p = sheenProgress.value
                if (p > -0.55f && p < 1.55f) {
                    val w = size.width
                    val h = size.height
                    val bandStart = (p - 0.22f) * (w + h)
                    val bandEnd = (p + 0.22f) * (w + h)
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = 0.52f),
                                BrushedGoldLight.copy(alpha = 0.26f),
                                Color.Transparent
                            ),
                            start = Offset(bandStart - h * 0.3f, 0f),
                            end = Offset(bandEnd - h * 0.3f, h)
                        )
                    )
                }
            }
        }
    }
}
