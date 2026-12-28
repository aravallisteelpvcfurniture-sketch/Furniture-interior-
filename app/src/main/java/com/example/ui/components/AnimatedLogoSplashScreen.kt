package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.BrushedGold
import com.example.ui.theme.BrushedGoldDeep
import com.example.ui.theme.BrushedGoldLight
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Irregular triangular/polygonal shard slice in normalized logo coordinates (-1..1).
 * ZERO square grid blocks — every shard is a sharp crystal fragment flying in from
 * all across the screen (top, bottom, left, right, corners) to lock into the circular logo.
 */
private data class CrystalLogoShard(
    val p0: Offset, // normalized -1..1 relative to logo center
    val p1: Offset,
    val p2: Offset,
    val startX: Float, // normalized fraction of canvas width away from destination
    val startY: Float, // normalized fraction of canvas height away from destination
    val startRotation: Float,
    val startScale: Float,
    val delayFraction: Float // 0..0.34 staggered fly-in
)

private fun buildCircularCrystalShards(): List<CrystalLogoShard> {
    val shards = mutableListOf<CrystalLogoShard>()

    // 3 concentric irregular rings of crystal triangles covering the circular medallion cleanly
    // Inner core (8 radial pie shards), middle ring (12 alternating shards), outer ring (16 shards)
    fun ringPoints(count: Int, baseR: Float, radialJitterAmp: Float, angleJitterAmp: Float, seedOff: Int): List<Offset> {
        return List(count) { i ->
            val jR = (((i * 37 + seedOff * 19) % 11) - 5) / 5f * radialJitterAmp
            val jA = (((i * 23 + seedOff * 41) % 11) - 5) / 5f * angleJitterAmp
            val r = (baseR + jR).coerceAtMost(1.02f)
            val a = (2.0 * PI * i / count) + jA
            Offset((cos(a) * r).toFloat(), (sin(a) * r).toFloat())
        }
    }

    val center = Offset(0f, 0f)
    val ring1 = ringPoints(count = 8, baseR = 0.42f, radialJitterAmp = 0.06f, angleJitterAmp = 0.14f, seedOff = 3)
    val ring2 = ringPoints(count = 12, baseR = 0.78f, radialJitterAmp = 0.07f, angleJitterAmp = 0.10f, seedOff = 7)
    val ring3 = ringPoints(count = 16, baseR = 1.03f, radialJitterAmp = 0.0f, angleJitterAmp = 0.06f, seedOff = 13)

    var shardIdx = 0
    fun addShard(a: Offset, b: Offset, c: Offset, ringBias: Float) {
        val cx = (a.x + b.x + c.x) / 3f
        val cy = (a.y + b.y + c.y) / 3f
        val baseAngle = kotlin.math.atan2(cy.toDouble(), cx.toDouble())
        val angleJitter = (((shardIdx * 29) % 13) - 6) * 0.14
        val angle = baseAngle + angleJitter
        // Scatter across ENTIRE screen (including top-down drop bias so shards pour in from everywhere!)
        val dist = 0.46f + ringBias * 0.34f + ((shardIdx * 17) % 7) * 0.055f
        val sx = (cos(angle) * dist).toFloat()
        val sy = (sin(angle) * dist * 1.15f).toFloat() - 0.10f * ((shardIdx % 3) - 0.5f)
        val rot = (((shardIdx * 53) % 19) - 9) * 24f
        val stScale = 0.42f + (shardIdx % 5) * 0.07f
        val delayF = (ringBias * 0.18f + ((shardIdx * 11) % 7) * 0.025f).coerceIn(0f, 0.34f)
        shards.add(
            CrystalLogoShard(
                p0 = a, p1 = b, p2 = c,
                startX = sx, startY = sy,
                startRotation = rot,
                startScale = stScale,
                delayFraction = delayF
            )
        )
        shardIdx++
    }

    // Inner core crystal triangles
    for (i in ring1.indices) {
        addShard(center, ring1[i], ring1[(i + 1) % ring1.size], ringBias = 0.1f)
    }

    // Middle ring between ring1 (8) and ring2 (12)
    for (i in ring2.indices) {
        val b = ring2[i]
        val c = ring2[(i + 1) % ring2.size]
        val a1 = ring1[(i * ring1.size) / ring2.size]
        val a2 = ring1[((i + 1) * ring1.size) / ring2.size % ring1.size]
        addShard(a1, b, c, ringBias = 0.5f)
        if (a1 != a2) {
            addShard(a1, c, a2, ringBias = 0.45f)
        }
    }

    // Outer ring between ring2 (12) and ring3 (16)
    for (i in ring3.indices) {
        val b = ring3[i]
        val c = ring3[(i + 1) % ring3.size]
        val a1 = ring2[(i * ring2.size) / ring3.size]
        val a2 = ring2[((i + 1) * ring2.size) / ring3.size % ring2.size]
        addShard(a1, b, c, ringBias = 0.95f)
        if (a1 != a2) {
            addShard(a1, c, a2, ringBias = 0.85f)
        }
    }

    return shards
}

private val SplashSlateDeep = Color(0xFF0A1626)
private val SplashSlateMid = Color(0xFF14273F)
private val SplashSlateEdge = Color(0xFF1F3856)

/**
 * 60fps Crystal-Shard Logo Assembly Splash Screen (~2.0s total):
 * 1. Small irregular polygonal/triangular metallic shards fly in from across the ENTIRE screen
 *    (top, bottom, sides, corners — ZERO square grid blocks!).
 * 2. Every shard carries its exact piece of the original circular "ARAVALI STEEL" logo with thin
 *    gold/silver crystal glint edges and locks tightly together into the gleaming circular medallion.
 * 3. A bright metallic diagonal sheen sweeps across the assembled medallion.
 * 4. The exact circular logo smoothly expands/zooms to fill the entire screen and opens the Home Dashboard.
 */
@Composable
fun AnimatedLogoSplashScreen(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val imageBitmap = remember(context) {
        val opts = BitmapFactory.Options().apply {
            inScaled = false
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        BitmapFactory.decodeResource(context.resources, R.drawable.ic_aravalli_brand_logo, opts)
            ?.asImageBitmap()
    }

    val shards = remember { buildCircularCrystalShards() }
    val snapEasing = remember { CubicBezierEasing(0.16f, 0.90f, 0.22f, 1f) }

    val assemblyProgress = remember { Animatable(0f) }
    val sheenProgress = remember { Animatable(-0.5f) }
    val exitZoom = remember { Animatable(1f) }
    val exitFade = remember { Animatable(1f) }

    LaunchedEffect(Unit) {
        // Phase 1: Scattered polygonal crystal shards fly inward from all over the screen & lock tight
        assemblyProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 1220, easing = FastOutSlowInEasing)
        )
        // Phase 2: Proud subtle pulse + luminous diagonal sheen sweep across assembled medallion
        val pulseJob = launch {
            exitZoom.animateTo(
                targetValue = 1.07f,
                animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing)
            )
        }
        sheenProgress.animateTo(
            targetValue = 1.5f,
            animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
        )
        pulseJob.join()
        delay(60)
        // Phase 3: The assembled circular logo smoothly zooms up to fill the entire screen & cross-fades cleanly
        val zoomJob = launch {
            exitZoom.animateTo(
                targetValue = 4.6f,
                animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing)
            )
        }
        delay(170)
        exitFade.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 310, easing = FastOutSlowInEasing)
        )
        zoomJob.join()
        onFinished()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(SplashSlateDeep, SplashSlateMid, SplashSlateEdge)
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

            // Subtle faceted dark-steel diagonal sheen behind logo matching dashboard header
            val bgFacet = Path().apply {
                moveTo(w * 0.25f, 0f)
                lineTo(w, 0f)
                lineTo(w, h * 0.55f)
                lineTo(0f, h * 0.85f)
                close()
            }
            drawPath(
                path = bgFacet,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.045f),
                        Color.Transparent,
                        BrushedGoldLight.copy(alpha = 0.03f)
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(w, h)
                )
            )

            val progress = assemblyProgress.value
            val zoom = exitZoom.value
            val masterAlpha = exitFade.value

            val logoSize = (minOf(w, h) * 0.52f).coerceIn(190.dp.toPx(), 248.dp.toPx())
            val logoRadius = logoSize / 2f
            val logoLeft = cx - logoRadius
            val logoTop = cy - logoRadius

            // Subtle radiant gold-and-silver halo behind the assembling medallion
            if (progress > 0.35f) {
                val glowAlpha = ((progress - 0.35f) / 0.65f).coerceIn(0f, 1f) * masterAlpha
                val haloR = logoRadius * 1.95f * zoom.coerceAtMost(2.0f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            BrushedGoldLight.copy(alpha = 0.30f * glowAlpha),
                            Color(0xFFE2E8F0).copy(alpha = 0.14f * glowAlpha),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy),
                        radius = haloR
                    ),
                    radius = haloR,
                    center = Offset(cx, cy)
                )
            }

            withTransform({
                scale(scaleX = zoom, scaleY = zoom, pivot = Offset(cx, cy))
            }) {
                val bmp = imageBitmap ?: return@withTransform

                val outerCirclePath = Path().apply {
                    addOval(Rect(logoLeft, logoTop, logoLeft + logoSize, logoTop + logoSize))
                }

                if (progress < 0.992f) {
                    // Render scattered irregular triangular crystal shards locking into the circular medallion
                    for (shard in shards) {
                        val raw = ((progress - shard.delayFraction) / (1f - shard.delayFraction)).coerceIn(0f, 1f)
                        val eased = snapEasing.transform(raw)
                        val remaining = 1f - eased

                        val x0 = cx + shard.p0.x * logoRadius
                        val y0 = cy + shard.p0.y * logoRadius
                        val x1 = cx + shard.p1.x * logoRadius
                        val y1 = cy + shard.p1.y * logoRadius
                        val x2 = cx + shard.p2.x * logoRadius
                        val y2 = cy + shard.p2.y * logoRadius

                        val tcx = (x0 + x1 + x2) / 3f
                        val tcy = (y0 + y1 + y2) / 3f
                        val dx = shard.startX * w * remaining
                        val dy = shard.startY * h * remaining
                        val rot = shard.startRotation * remaining
                        val sScale = shard.startScale + (1f - shard.startScale) * eased
                        val alpha = (0.35f + 0.65f * eased).coerceIn(0f, 1f) * masterAlpha

                        // Expand shard slightly (~1px) to avoid hairline seams right before snapping
                        val shardPath = Path().apply {
                            moveTo(x0, y0)
                            lineTo(x1, y1)
                            lineTo(x2, y2)
                            close()
                        }

                        withTransform({
                            translate(left = dx, top = dy)
                            rotate(degrees = rot, pivot = Offset(tcx, tcy))
                            scale(scaleX = sScale, scaleY = sScale, pivot = Offset(tcx, tcy))
                        }) {
                            clipPath(shardPath) {
                                clipPath(outerCirclePath) {
                                    drawCircle(
                                        color = Color.White.copy(alpha = alpha),
                                        radius = logoRadius,
                                        center = Offset(cx, cy)
                                    )
                                    drawImage(
                                        image = bmp,
                                        srcOffset = IntOffset.Zero,
                                        srcSize = IntSize(bmp.width, bmp.height),
                                        dstOffset = IntOffset(logoLeft.roundToInt(), logoTop.roundToInt()),
                                        dstSize = IntSize(logoSize.roundToInt(), logoSize.roundToInt()),
                                        alpha = alpha,
                                        filterQuality = FilterQuality.High
                                    )
                                }
                            }
                            // Gleaming thin gold/silver crystal edge while in flight
                            if (remaining > 0.03f) {
                                drawPath(
                                    path = shardPath,
                                    color = BrushedGoldLight.copy(alpha = (0.85f * remaining * masterAlpha).coerceIn(0f, 0.9f)),
                                    style = Stroke(width = 1.4.dp.toPx(), join = StrokeJoin.Round)
                                )
                            }
                        }
                    }
                } else {
                    // Seamless complete circular "ARAVALI STEEL" medallion once all shards lock tightly
                    clipPath(outerCirclePath) {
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
                            alpha = masterAlpha,
                            filterQuality = FilterQuality.High
                        )

                        // Traveling diagonal white-and-gold metallic sheen sweep
                        val sp = sheenProgress.value
                        if (sp in -0.45f..1.45f) {
                            val startX = logoLeft + logoSize * sp - logoSize * 0.35f
                            val endX = startX + logoSize * 0.55f
                            drawRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color.White.copy(alpha = 0.52f * masterAlpha),
                                        BrushedGoldLight.copy(alpha = 0.30f * masterAlpha),
                                        Color.Transparent
                                    ),
                                    start = Offset(startX, logoTop),
                                    end = Offset(endX, logoTop + logoSize)
                                ),
                                topLeft = Offset(logoLeft, logoTop),
                                size = androidx.compose.ui.geometry.Size(logoSize, logoSize)
                            )
                        }
                    }
                }

                // Gleaming 3D brushed-silver + thin gold bezel ring fades in cleanly as shards lock
                val ringAlpha = ((progress - 0.65f) / 0.35f).coerceIn(0f, 1f) * masterAlpha
                if (ringAlpha > 0.01f) {
                    drawCircle(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.White,
                                Color(0xFFCBD5E1),
                                Color(0xFF64748B),
                                Color(0xFFF1F5F9),
                                Color(0xFF94A3B8)
                            ),
                            start = Offset(logoLeft, logoTop),
                            end = Offset(logoLeft + logoSize, logoTop + logoSize)
                        ),
                        radius = logoRadius + 4.dp.toPx(),
                        center = Offset(cx, cy),
                        alpha = ringAlpha,
                        style = Stroke(width = 7.dp.toPx())
                    )
                    drawCircle(
                        brush = Brush.sweepGradient(
                            colors = listOf(BrushedGoldLight, BrushedGoldDeep, BrushedGoldLight, BrushedGold, BrushedGoldLight),
                            center = Offset(cx, cy)
                        ),
                        radius = logoRadius + 0.5.dp.toPx(),
                        center = Offset(cx, cy),
                        alpha = ringAlpha,
                        style = Stroke(width = 1.6.dp.toPx())
                    )
                    drawCircle(
                        brush = Brush.sweepGradient(
                            colors = listOf(BrushedGoldLight, BrushedGoldDeep, BrushedGoldLight),
                            center = Offset(cx, cy)
                        ),
                        radius = logoRadius + 7.5.dp.toPx(),
                        center = Offset(cx, cy),
                        alpha = ringAlpha,
                        style = Stroke(width = 1.1.dp.toPx())
                    )
                }
            }
        }
    }
}
