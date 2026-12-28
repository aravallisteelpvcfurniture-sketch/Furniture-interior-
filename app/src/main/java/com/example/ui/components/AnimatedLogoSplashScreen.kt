package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.BrushedGold
import com.example.ui.theme.BrushedGoldLight
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class LogoFragment(
    val row: Int,
    val col: Int,
    val startOffsetX: Float, // normalized fraction of canvas width
    val startOffsetY: Float, // normalized fraction of canvas height
    val startRotation: Float,
    val delayFraction: Float // 0..0.28 stagger
)

private val SlateMetallicDeep = Color(0xFF0B1526)
private val SlateMetallicMid = Color(0xFF13233A)
private val SlateMetallicEdge = Color(0xFF1D3557)

/**
 * 60fps Original Logo Assembly Splash Screen (~1.95s total):
 * 1. Scattered metallic fragments of the circular "ARAVALLI STEEL" mountain-and-ring logo
 *    fly inward with staggered ease-out curves and snap tightly together.
 * 2. The assembled circular logo pulses briefly with a brushed gold metallic ring sheen.
 * 3. Smoothly scales/zooms up and cross-fades cleanly into the Home Dashboard.
 */
@Composable
fun AnimatedLogoSplashScreen(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val logoBitmap = remember(context) {
        val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
        BitmapFactory.decodeResource(context.resources, R.drawable.ic_aravalli_brand_logo, opts)
    }
    val imageBitmap = remember(logoBitmap) { logoBitmap?.asImageBitmap() }

    val gridCols = 6
    val gridRows = 6

    // Deterministic radial scatter pattern so every launch looks crafted & symmetric
    val fragments = remember {
        buildList {
            val centerR = (gridRows - 1) / 2f
            val centerC = (gridCols - 1) / 2f
            for (r in 0 until gridRows) {
                for (c in 0 until gridCols) {
                    val dr = r - centerR
                    val dc = c - centerC
                    val dist = sqrt(dr * dr + dc * dc)
                    val angle = kotlin.math.atan2(dr.toDouble(), dc.toDouble())
                    // Deterministic pseudo-random jitter per cell
                    val seed = ((r * 31 + c * 17) % 13) - 6
                    val radialPush = 0.34f + (dist / 4.2f) * 0.42f + (seed * 0.025f)
                    val rot = (seed * 26f) + (if ((r + c) % 2 == 0) 45f else -55f)
                    val stagger = ((dist / 4.2f) * 0.20f + ((r * 7 + c * 11) % 5) * 0.02f).coerceIn(0f, 0.28f)
                    add(
                        LogoFragment(
                            row = r,
                            col = c,
                            startOffsetX = (cos(angle) * radialPush).toFloat(),
                            startOffsetY = (sin(angle) * radialPush).toFloat(),
                            startRotation = rot,
                            delayFraction = stagger
                        )
                    )
                }
            }
        }
    }

    // 0f = scattered, 1f = tightly assembled
    val assemblyProgress = remember { Animatable(0f) }
    // Subtle ring glow + sheen once snapped
    val sheenAlpha = remember { Animatable(0f) }
    // 1f = normal medallion, zooms up cleanly at end
    val exitZoom = remember { Animatable(1f) }
    val exitFade = remember { Animatable(1f) }

    LaunchedEffect(Unit) {
        // Phase 1 & 2: Fragments fly inward and snap tightly together (1150ms)
        assemblyProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 1150, easing = FastOutSlowInEasing)
        )
        // Brief proud sheen flash when fully assembled
        sheenAlpha.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
        )
        delay(120)
        // Phase 3: Smoothly zoom/scale up to fill screen and fade out cleanly
        val zoomJob = launch {
            exitZoom.animateTo(
                targetValue = 3.4f,
                animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing)
            )
        }
        delay(180)
        exitFade.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing)
        )
        zoomJob.join()
        onFinished()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(SlateMetallicDeep, SlateMetallicMid, SlateMetallicEdge)
                )
            )
            .testTag("animated_logo_splash_screen")
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .testTag("splash_brand_logo")
        ) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val cy = h / 2f

            // Subtle diagonal brushed metallic sheen lines in background
            val sheenBrush = Brush.linearGradient(
                colors = listOf(
                    Color.Transparent,
                    Color.White.copy(alpha = 0.045f),
                    Color.Transparent
                ),
                start = Offset(0f, h * 0.15f),
                end = Offset(w, h * 0.65f)
            )
            drawRect(brush = sheenBrush)

            val progress = assemblyProgress.value
            val zoom = exitZoom.value
            val masterAlpha = exitFade.value

            val logoSize = (minOf(w, h) * 0.50f).coerceIn(180.dp.toPx(), 240.dp.toPx())
            val logoRadius = logoSize / 2f
            val logoLeft = cx - logoRadius
            val logoTop = cy - logoRadius

            // Subtle ambient glow behind assembled logo
            if (progress > 0.45f) {
                val gAlpha = ((progress - 0.45f) / 0.55f).coerceIn(0f, 1f) * masterAlpha
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            BrushedGoldLight.copy(alpha = 0.28f * gAlpha),
                            Color(0xFF94A3B8).copy(alpha = 0.14f * gAlpha),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy),
                        radius = logoRadius * 1.9f * zoom.coerceAtMost(1.8f)
                    ),
                    radius = logoRadius * 1.9f * zoom.coerceAtMost(1.8f),
                    center = Offset(cx, cy)
                )
            }

            withTransform({
                scale(scaleX = zoom, scaleY = zoom, pivot = Offset(cx, cy))
            }) {
                val bmp = imageBitmap
                if (bmp != null) {
                    if (progress < 0.995f) {
                        val srcW = bmp.width.toFloat()
                        val srcH = bmp.height.toFloat()
                        val srcTileW = srcW / gridCols
                        val srcTileH = srcH / gridRows
                        val dstTileW = logoSize / gridCols
                        val dstTileH = logoSize / gridRows

                        val bmpCenterX = srcW / 2f
                        val bmpCenterY = srcH / 2f
                        val bmpRadius = minOf(srcW, srcH) / 2f

                        for (frag in fragments) {
                            // Local staggered progress with smooth ease-out snap
                            val raw = ((progress - frag.delayFraction) / (1f - frag.delayFraction)).coerceIn(0f, 1f)
                            val eased = 1f - (1f - raw) * (1f - raw) * (1f - raw)
                            val remaining = 1f - eased

                            val srcX = frag.col * srcTileW
                            val srcY = frag.row * srcTileH
                            val tileCenterSrcX = srcX + srcTileW / 2f
                            val tileCenterSrcY = srcY + srcTileH / 2f
                            val dx = tileCenterSrcX - bmpCenterX
                            val dy = tileCenterSrcY - bmpCenterY
                            // Skip far corners outside the circular logo silhouette
                            if (sqrt(dx * dx + dy * dy) > bmpRadius + srcTileW * 0.55f) continue

                            val dstX = logoLeft + frag.col * dstTileW + frag.startOffsetX * w * remaining
                            val dstY = logoTop + frag.row * dstTileH + frag.startOffsetY * h * remaining
                            val tileCx = dstX + dstTileW / 2f
                            val tileCy = dstY + dstTileH / 2f
                            val rot = frag.startRotation * remaining
                            val tileScale = 0.65f + 0.35f * eased
                            val alpha = (0.30f + 0.70f * eased) * masterAlpha

                            withTransform({
                                rotate(degrees = rot, pivot = Offset(tileCx, tileCy))
                                scale(scaleX = tileScale, scaleY = tileScale, pivot = Offset(tileCx, tileCy))
                            }) {
                                // Subtle white circular medallion backing per fragment
                                drawRect(
                                    color = Color.White.copy(alpha = alpha),
                                    topLeft = Offset(dstX, dstY),
                                    size = androidx.compose.ui.geometry.Size(dstTileW + 0.8f, dstTileH + 0.8f)
                                )
                                drawImage(
                                    image = bmp,
                                    srcOffset = IntOffset(srcX.roundToInt(), srcY.roundToInt()),
                                    srcSize = IntSize(srcTileW.roundToInt().coerceAtLeast(1), srcTileH.roundToInt().coerceAtLeast(1)),
                                    dstOffset = IntOffset(dstX.roundToInt(), dstY.roundToInt()),
                                    dstSize = IntSize((dstTileW + 1f).roundToInt().coerceAtLeast(1), (dstTileH + 1f).roundToInt().coerceAtLeast(1)),
                                    alpha = alpha
                                )
                            }
                        }
                    } else {
                        // Seamless complete circular "ARAVALLI STEEL" logo once fragments snap tight
                        val circlePath = Path().apply {
                            addOval(
                                androidx.compose.ui.geometry.Rect(
                                    left = logoLeft,
                                    top = logoTop,
                                    right = logoLeft + logoSize,
                                    bottom = logoTop + logoSize
                                )
                            )
                        }
                        clipPath(circlePath) {
                            drawCircle(
                                color = Color.White.copy(alpha = masterAlpha),
                                radius = logoRadius,
                                center = Offset(cx, cy)
                            )
                            drawImage(
                                image = bmp,
                                srcOffset = IntOffset.Zero,
                                srcSize = IntSize(bmp.width, bmp.height),
                                dstOffset = IntOffset(logoLeft.roundToInt(), logoTop.roundToInt()),
                                dstSize = IntSize(logoSize.roundToInt(), logoSize.roundToInt()),
                                alpha = masterAlpha
                            )
                            // Brief metallic diagonal sheen flash across the snapped logo
                            val sa = sheenAlpha.value * masterAlpha
                            if (sa > 0.01f) {
                                drawRect(
                                    brush = Brush.linearGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            Color.White.copy(alpha = 0.45f * sa),
                                            BrushedGoldLight.copy(alpha = 0.25f * sa),
                                            Color.Transparent
                                        ),
                                        start = Offset(logoLeft, logoTop),
                                        end = Offset(logoLeft + logoSize, logoTop + logoSize)
                                    ),
                                    topLeft = Offset(logoLeft, logoTop),
                                    size = androidx.compose.ui.geometry.Size(logoSize, logoSize)
                                )
                            }
                        }

                        // Clean metallic gold-and-silver outer ring frame
                        drawCircle(
                            brush = Brush.sweepGradient(
                                colors = listOf(
                                    BrushedGold,
                                    Color(0xFFE2E8F0),
                                    BrushedGoldLight,
                                    Color(0xFF94A3B8),
                                    BrushedGold
                                ),
                                center = Offset(cx, cy)
                            ),
                            radius = logoRadius + 2.dp.toPx(),
                            center = Offset(cx, cy),
                            alpha = masterAlpha,
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3.5.dp.toPx())
                        )
                    }
                }
            }
        }
    }
}
