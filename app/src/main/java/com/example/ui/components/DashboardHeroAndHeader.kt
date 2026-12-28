package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.BrushedGold
import com.example.ui.theme.BrushedGoldDeep
import com.example.ui.theme.BrushedGoldLight
import com.example.ui.theme.CrispDisplayFontFamily
import com.example.ui.theme.SilverDeep
import com.example.ui.theme.SilverHighlight
import com.example.ui.theme.SilverMid
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Full-HD Faceted Dark Metallic Curved Top Header matching the reference design:
 * - Intersecting dark slate-navy angular steel facets with fine brushed texture
 *   and luminous thin diagonal gold ray accents radiating from upper-right.
 * - Thick layered tapering metallic wave ribbon (silver/chrome upper band + rich gold lower band)
 *   flowing cleanly into the pure white dashboard background below.
 * - Large gleaming 3D brushed-silver circular medallion framing the original "ARAVALI STEEL"
 *   logo (FilterQuality.High) — strictly non-interactive.
 * - High-contrast bold two-line title: "Aravalli" (pure HD white) / "Steel & PVC" (luminous gold)
 *   — strictly non-interactive.
 * - Right side: ONLY the frosted circular glass Notification Bell icon with HD red badge.
 */
@Composable
fun DarkMetallicCurvedHeader(
    unreadCount: Int,
    onBellClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val logoBitmap = remember(context) {
        val opts = BitmapFactory.Options().apply {
            inScaled = false
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        BitmapFactory.decodeResource(context.resources, R.drawable.ic_aravalli_brand_logo, opts)
            ?.asImageBitmap()
    }

    val waveDepthDp = 42.dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clipToBounds()
            .testTag("dashboard_fixed_header")
    ) {
        // Faceted brushed dark-steel background + double tapering silver & gold metallic ribbons
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            val waveDepth = waveDepthDp.toPx()

            // Base vertical wave coordinates along the bottom of the dark metallic body
            val leftY = h - waveDepth * 0.42f
            val rightY = h - waveDepth * 0.72f
            val c1x = w * 0.28f
            val c1y = h - waveDepth * 0.02f
            val c2x = w * 0.64f
            val c2y = h - waveDepth * 1.38f

            // Main dark body path clipped to the sweeping wave
            val bodyPath = Path().apply {
                moveTo(0f, 0f)
                lineTo(w, 0f)
                lineTo(w, rightY)
                cubicTo(c2x, c2y, c1x, c1y, 0f, leftY)
                close()
            }

            // Fill entire canvas edge with pure light background color first below the ribbon
            // (matches dashboard canvas smoothly so zero jagged edge shows)
            drawPath(
                path = bodyPath,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF0A1626),
                        Color(0xFF162B45),
                        Color(0xFF223952),
                        Color(0xFF102033)
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(w, h)
                )
            )

            // Clip all angular geometric steel facets & gold rays strictly inside the curved body
            clipPath(bodyPath) {
                // Facet 1: Deep left-to-center diagonal steel triangle
                val facet1 = Path().apply {
                    moveTo(0f, 0f)
                    lineTo(w * 0.34f, 0f)
                    lineTo(w * 0.08f, h * 0.62f)
                    lineTo(0f, h * 0.48f)
                    close()
                }
                drawPath(
                    path = facet1,
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFF13263F), Color(0xFF243B56), Color(0xFF0E1D31)),
                        start = Offset(0f, 0f),
                        end = Offset(w * 0.34f, h * 0.62f)
                    )
                )

                // Facet 2: Crisp cool-navy central angular plane sweeping down-right
                val facet2 = Path().apply {
                    moveTo(w * 0.25f, 0f)
                    lineTo(w * 0.68f, 0f)
                    lineTo(w * 0.80f, h * 0.34f)
                    lineTo(w * 0.32f, h * 0.96f)
                    lineTo(w * 0.04f, h * 0.42f)
                    close()
                }
                drawPath(
                    path = facet2,
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFF1E3652), Color(0xFF0D1D33), Color(0xFF162C46)),
                        start = Offset(w * 0.25f, 0f),
                        end = Offset(w * 0.72f, h * 0.80f)
                    )
                )

                // Facet 3: Bright upper-right brushed steel light plane (exact screenshot highlight!)
                val facet3 = Path().apply {
                    moveTo(w * 0.68f, 0f)
                    lineTo(w, 0f)
                    lineTo(w, h * 0.86f)
                    lineTo(w * 0.56f, h * 0.76f)
                    lineTo(w * 0.80f, h * 0.32f)
                    close()
                }
                drawPath(
                    path = facet3,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color(0xFF28425E),
                            Color(0xFF3E556B),
                            Color(0xFF24394E),
                            Color(0xFF14273D)
                        ),
                        start = Offset(w * 0.65f, 0f),
                        end = Offset(w, h * 0.86f)
                    )
                )

                // Facet 4: Dark deep navy sweeping triangle cutting across right side
                val facet4 = Path().apply {
                    moveTo(w * 0.82f, h * 0.26f)
                    lineTo(w * 0.98f, h * 0.02f)
                    lineTo(w * 0.58f, h * 0.96f)
                    lineTo(w * 0.26f, h * 0.96f)
                    close()
                }
                drawPath(
                    path = facet4,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color(0xFF0C1E35).copy(alpha = 0.88f),
                            Color(0xFF1A3452).copy(alpha = 0.78f),
                            Color(0xFF0A192D).copy(alpha = 0.92f)
                        ),
                        start = Offset(w * 0.82f, h * 0.22f),
                        end = Offset(w * 0.32f, h * 0.92f)
                    )
                )

                // Facet 5: Lower-left muted slate metallic bevel
                val facet5 = Path().apply {
                    moveTo(0f, h * 0.45f)
                    lineTo(w * 0.38f, h * 0.95f)
                    lineTo(0f, h)
                    close()
                }
                drawPath(
                    path = facet5,
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFF172D45), Color(0xFF28415C)),
                        start = Offset(0f, h * 0.45f),
                        end = Offset(w * 0.38f, h * 0.95f)
                    )
                )

                // Ultra-fine brushed horizontal metal hairlines on right sheen zone
                val step = 2.6.dp.toPx()
                var yy = 4.dp.toPx()
                while (yy < h) {
                    drawLine(
                        color = Color.White.copy(alpha = 0.030f),
                        start = Offset(w * 0.42f, yy),
                        end = Offset(w, yy),
                        strokeWidth = 1f
                    )
                    yy += step
                }

                // Crisp luminous gold geometric facet rays meeting at upper-right focal point
                val starX = w * 0.83f
                val starY = h * 0.27f

                drawLine(
                    brush = Brush.linearGradient(
                        colors = listOf(Color.Transparent, BrushedGoldLight.copy(alpha = 0.50f), Color.Transparent),
                        start = Offset(w * 0.06f, 0f),
                        end = Offset(w * 0.54f, h * 0.94f)
                    ),
                    start = Offset(w * 0.06f, 0f),
                    end = Offset(w * 0.54f, h * 0.94f),
                    strokeWidth = 1.2.dp.toPx()
                )
                drawLine(
                    brush = Brush.linearGradient(
                        colors = listOf(BrushedGoldLight.copy(alpha = 0.20f), BrushedGoldLight.copy(alpha = 0.62f), BrushedGold.copy(alpha = 0.10f)),
                        start = Offset(w * 0.77f, 0f),
                        end = Offset(w * 0.94f, h * 0.84f)
                    ),
                    start = Offset(w * 0.77f, 0f),
                    end = Offset(w * 0.94f, h * 0.84f),
                    strokeWidth = 1.2.dp.toPx()
                )
                drawLine(
                    brush = Brush.linearGradient(
                        colors = listOf(Color.White.copy(alpha = 0.28f), BrushedGoldLight.copy(alpha = 0.68f), Color.Transparent),
                        start = Offset(w * 0.40f, h * 0.86f),
                        end = Offset(w, h * 0.06f)
                    ),
                    start = Offset(w * 0.40f, h * 0.86f),
                    end = Offset(w, h * 0.06f),
                    strokeWidth = 1.2.dp.toPx()
                )
                drawLine(
                    brush = Brush.linearGradient(
                        colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.34f), Color.Transparent),
                        start = Offset(w * 0.35f, 0f),
                        end = Offset(w, h * 0.48f)
                    ),
                    start = Offset(w * 0.35f, 0f),
                    end = Offset(w, h * 0.48f),
                    strokeWidth = 1.dp.toPx()
                )
                drawLine(
                    brush = Brush.linearGradient(
                        colors = listOf(BrushedGoldLight.copy(alpha = 0.28f), Color.Transparent),
                        start = Offset(0f, h * 0.32f),
                        end = Offset(w * 0.45f, h * 0.80f)
                    ),
                    start = Offset(0f, h * 0.32f),
                    end = Offset(w * 0.45f, h * 0.80f),
                    strokeWidth = 1.dp.toPx()
                )

                // Soft glowing gold starburst glint at upper-right ray intersection
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFFFF4C2).copy(alpha = 0.55f),
                            BrushedGoldLight.copy(alpha = 0.20f),
                            Color.Transparent
                        ),
                        center = Offset(starX, starY),
                        radius = 38.dp.toPx()
                    ),
                    radius = 38.dp.toPx(),
                    center = Offset(starX, starY)
                )
            }

            // Layered Thick Tapering Metallic GOLD Lower Ribbon (sweeps thicker on right side)
            val goldRibbon = Path().apply {
                moveTo(0f, leftY + 1.dp.toPx())
                cubicTo(
                    w * 0.29f, c1y + 3.dp.toPx(),
                    w * 0.65f, c2y + 4.dp.toPx(),
                    w, rightY + 10.dp.toPx()
                )
                lineTo(w, rightY + 28.dp.toPx())
                cubicTo(
                    w * 0.66f, c2y + 20.dp.toPx(),
                    w * 0.29f, c1y + 9.dp.toPx(),
                    0f, leftY + 5.dp.toPx()
                )
                close()
            }
            drawPath(
                path = goldRibbon,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        BrushedGoldDeep,
                        BrushedGold,
                        BrushedGoldLight,
                        Color(0xFFE7B83E),
                        BrushedGoldDeep,
                        BrushedGold
                    )
                )
            )
            // Soft bright gold specular edge along top of gold ribbon
            val goldHighlightLine = Path().apply {
                moveTo(0f, leftY + 1.5.dp.toPx())
                cubicTo(
                    w * 0.29f, c1y + 3.5.dp.toPx(),
                    w * 0.65f, c2y + 4.5.dp.toPx(),
                    w, rightY + 10.5.dp.toPx()
                )
            }
            drawPath(
                path = goldHighlightLine,
                color = Color(0xFFFFF3B0).copy(alpha = 0.85f),
                style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round)
            )

            // Layered Thick Tapering Metallic SILVER/CHROME Upper Ribbon (exact screenshot look!)
            val silverRibbon = Path().apply {
                moveTo(0f, leftY - 1.dp.toPx())
                cubicTo(
                    w * 0.28f, c1y - 1.dp.toPx(),
                    w * 0.64f, c2y - 6.dp.toPx(),
                    w, rightY - 2.dp.toPx()
                )
                lineTo(w, rightY + 11.dp.toPx())
                cubicTo(
                    w * 0.65f, c2y + 5.dp.toPx(),
                    w * 0.28f, c1y + 3.dp.toPx(),
                    0f, leftY + 1.5.dp.toPx()
                )
                close()
            }
            drawPath(
                path = silverRibbon,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        SilverDeep,
                        SilverMid,
                        SilverHighlight,
                        Color.White,
                        Color(0xFF94A3B8),
                        Color(0xFFE2E8F0)
                    )
                )
            )
        }

        // Foreground Content — taller luxurious spacing, strictly non-interactive branding + bell ONLY
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(start = 18.dp, end = 12.dp, top = 16.dp, bottom = 56.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Large Gleaming 3D Brushed-Silver Circular Medallion Logo (STRICTLY NON-INTERACTIVE)
            Box(
                modifier = Modifier
                    .size(86.dp)
                    .testTag("dashboard_header_logo"),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val r = minOf(size.width, size.height) / 2f

                    // Soft dark drop glow beneath medallion
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.Black.copy(alpha = 0.45f), Color.Transparent),
                            center = Offset(cx, cy + 3.dp.toPx()),
                            radius = r * 1.05f
                        ),
                        radius = r * 1.05f,
                        center = Offset(cx, cy + 3.dp.toPx())
                    )

                    // Outer gleaming gold hairline accent
                    drawCircle(
                        brush = Brush.sweepGradient(
                            colors = listOf(BrushedGoldLight, BrushedGoldDeep, BrushedGoldLight, BrushedGold, BrushedGoldLight),
                            center = Offset(cx, cy)
                        ),
                        radius = r - 0.5.dp.toPx(),
                        center = Offset(cx, cy)
                    )

                    // Thick 3D brushed silver metallic ring bezel
                    drawCircle(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color(0xFFFFFFFF),
                                Color(0xFFCBD5E1),
                                Color(0xFF64748B),
                                Color(0xFFF1F5F9),
                                Color(0xFF94A3B8),
                                Color(0xFFFFFFFF)
                            ),
                            start = Offset(0f, 0f),
                            end = Offset(size.width, size.height)
                        ),
                        radius = r - 1.8.dp.toPx(),
                        center = Offset(cx, cy)
                    )

                    // Inner gold accent ring framing the crisp white logo disk
                    val innerR = r - 7.8.dp.toPx()
                    drawCircle(
                        brush = Brush.linearGradient(
                            colors = listOf(BrushedGoldLight, BrushedGoldDeep, BrushedGoldLight),
                            start = Offset(cx - innerR, cy - innerR),
                            end = Offset(cx + innerR, cy + innerR)
                        ),
                        radius = innerR + 1.3.dp.toPx(),
                        center = Offset(cx, cy)
                    )

                    // Pure crisp white background + High-FilterQuality original "ARAVALI STEEL" logo
                    val logoPath = Path().apply {
                        addOval(Rect(cx - innerR, cy - innerR, cx + innerR, cy + innerR))
                    }
                    clipPath(logoPath) {
                        drawCircle(color = Color.White, radius = innerR, center = Offset(cx, cy))
                        logoBitmap?.let { bmp ->
                            val d = (innerR * 2.02f).roundToInt().coerceAtLeast(1)
                            val ox = (cx - d / 2f).roundToInt()
                            val oy = (cy - d / 2f).roundToInt()
                            drawImage(
                                image = bmp,
                                srcOffset = IntOffset.Zero,
                                srcSize = IntSize(bmp.width, bmp.height),
                                dstOffset = IntOffset(ox, oy),
                                dstSize = IntSize(d, d),
                                filterQuality = FilterQuality.High
                            )
                        }
                    }
                }
            }

            // Razor-Sharp High-Contrast Two-Line Title (STRICTLY NON-INTERACTIVE)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .testTag("dashboard_header_title"),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = "Aravalli",
                    style = TextStyle(
                        fontFamily = CrispDisplayFontFamily,
                        fontSize = 27.sp,
                        lineHeight = 30.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.4).sp,
                        shadow = Shadow(
                            color = Color.Black.copy(alpha = 0.40f),
                            offset = Offset(0f, 1.5f),
                            blurRadius = 4f
                        )
                    ),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Steel & PVC",
                    style = TextStyle(
                        fontFamily = CrispDisplayFontFamily,
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color(0xFFFDE68A), Color(0xFFE5B53E), Color(0xFFD9A026))
                        ),
                        fontSize = 23.sp,
                        lineHeight = 26.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.2).sp,
                        shadow = Shadow(
                            color = Color.Black.copy(alpha = 0.35f),
                            offset = Offset(0f, 1.5f),
                            blurRadius = 4f
                        )
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Right: ONLY the frosted circular Notification Bell icon with HD red numeric badge
            ReminderBellBadgeButton(
                dueCount = unreadCount,
                onClick = onBellClick,
                iconTint = Color.White,
                showContainer = true
            )
        }
    }
}

private data class HeroShard(
    val p0: Offset, // normalized 0..1 triangle vertices
    val p1: Offset,
    val p2: Offset,
    val offsetX: Float,
    val offsetY: Float,
    val startRot: Float,
    val delayFraction: Float
)

private fun buildPolygonalHeroShards(cols: Int = 5, rows: Int = 3): List<HeroShard> {
    // Build a jittered triangulated grid across 0..1 x 0..1 — ZERO square tiles!
    val pts = Array(rows + 1) { r ->
        Array(cols + 1) { c ->
            val baseX = c.toFloat() / cols
            val baseY = r.toFloat() / rows
            val jx = if (c == 0 || c == cols) 0f else (((r * 37 + c * 53) % 13) - 6) * 0.011f
            val jy = if (r == 0 || r == rows) 0f else (((r * 41 + c * 29) % 13) - 6) * 0.018f
            Offset((baseX + jx).coerceIn(0f, 1f), (baseY + jy).coerceIn(0f, 1f))
        }
    }

    return buildList {
        var idx = 0
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val tl = pts[r][c]
                val tr = pts[r][c + 1]
                val br = pts[r + 1][c + 1]
                val bl = pts[r + 1][c]
                val flip = (r + c) % 2 == 0
                val tris = if (flip) {
                    listOf(Triple(tl, tr, br), Triple(tl, br, bl))
                } else {
                    listOf(Triple(tl, tr, bl), Triple(tr, br, bl))
                }
                for ((a, b, d) in tris) {
                    val angle = ((idx * 67 + 23) % 360) * PI / 180.0
                    val push = 0.09f + (idx % 4) * 0.045f
                    val delayF = (((a.x + b.x + d.x) / 3f) * 0.28f + (idx % 5) * 0.02f).coerceIn(0f, 0.36f)
                    val rot = (((idx * 31) % 17) - 8) * 3.0f
                    add(
                        HeroShard(
                            p0 = a,
                            p1 = b,
                            p2 = d,
                            offsetX = (cos(angle) * push).toFloat(),
                            offsetY = (sin(angle) * push).toFloat(),
                            startRot = rot,
                            delayFraction = delayF
                        )
                    )
                    idx++
                }
            }
        }
    }
}

/**
 * Full-HD Clean Architectural Hero Slider matching the reference design:
 * - Zero blue tint overlays, zero text headings, zero CTA buttons.
 * - Slide 0 showcases the signature split scene (SS Railing left + Modular PVC Kitchen right)
 *   joined by a delicate gold-rimmed shattered crystal-shard seam & corner crystal accents!
 * - Slides seamlessly transition with irregular polygonal/triangular gold-glinted shards (NO squares!).
 * - Clean sleek centered bottom pagination dots.
 */
@Composable
fun CleanMosaicHeroSlider(
    imageResList: List<Int>,
    modifier: Modifier = Modifier
) {
    if (imageResList.isEmpty()) return

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Decode FULL-HD crisp bitmaps (zero downsampling blur!) for razor-sharp Canvas rendering
    val bitmaps = remember(context, imageResList) {
        imageResList.map { resId ->
            val opts = BitmapFactory.Options().apply {
                inScaled = false
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeResource(context.resources, resId, opts)?.asImageBitmap()
        }
    }

    // Also resolve explicit railing + kitchen bitmaps for the signature split hero slide
    val railingBmp = remember(context) {
        val opts = BitmapFactory.Options().apply {
            inScaled = false
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        BitmapFactory.decodeResource(context.resources, R.drawable.img_steel_railing_1797359451513, opts)?.asImageBitmap()
    }
    val kitchenBmp = remember(context) {
        val opts = BitmapFactory.Options().apply {
            inScaled = false
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        BitmapFactory.decodeResource(context.resources, R.drawable.img_pvc_kitchen_1797359449450, opts)?.asImageBitmap()
    }

    // Slide 0 = signature split collage (railing + kitchen + gold crystal shards),
    // followed by each full-bleed HD product slide
    val totalSlides = 1 + bitmaps.size

    var currentIndex by remember { mutableIntStateOf(0) }
    var previousIndex by remember { mutableIntStateOf(0) }
    val shardProgress = remember { Animatable(1f) }
    var dragAccum by remember { mutableFloatStateOf(0f) }

    val shards = remember { buildPolygonalHeroShards(cols = 5, rows = 3) }
    val shardEasing = remember { CubicBezierEasing(0.16f, 0.88f, 0.24f, 1f) }

    fun transitionTo(target: Int) {
        val next = ((target % totalSlides) + totalSlides) % totalSlides
        if (next == currentIndex) return
        previousIndex = currentIndex
        currentIndex = next
        scope.launch {
            shardProgress.snapTo(0f)
            shardProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 860, easing = FastOutSlowInEasing)
            )
        }
    }

    LaunchedEffect(totalSlides) {
        if (totalSlides <= 1) return@LaunchedEffect
        while (true) {
            delay(4600)
            transitionTo(currentIndex + 1)
        }
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("dashboard_hero_card"),
        shape = RoundedCornerShape(24.dp),
        border = null,
        elevation = CardDefaults.cardElevation(defaultElevation = 5.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(198.dp)
                .pointerInput(totalSlides) {
                    detectHorizontalDragGestures(
                        onDragStart = { dragAccum = 0f },
                        onHorizontalDrag = { _, dragAmount -> dragAccum += dragAmount },
                        onDragEnd = {
                            if (dragAccum < -55f) {
                                transitionTo(currentIndex + 1)
                            } else if (dragAccum > 55f) {
                                transitionTo(currentIndex - 1)
                            }
                            dragAccum = 0f
                        }
                    )
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cw = size.width
                val ch = size.height
                val progress = shardProgress.value

                fun drawSlideContent(index: Int) {
                    if (index == 0 && railingBmp != null && kitchenBmp != null) {
                        // Left half: SS Steel Railing clipped with subtle slanted seam
                        val splitTopX = cw * 0.48f
                        val splitBotX = cw * 0.43f
                        val leftClip = Path().apply {
                            moveTo(0f, 0f)
                            lineTo(splitTopX, 0f)
                            lineTo(splitBotX, ch)
                            lineTo(0f, ch)
                            close()
                        }
                        val rightClip = Path().apply {
                            moveTo(splitTopX - 2f, 0f)
                            lineTo(cw, 0f)
                            lineTo(cw, ch)
                            lineTo(splitBotX - 2f, ch)
                            close()
                        }
                        clipPath(leftClip) {
                            drawCroppedBitmap(railingBmp, dstLeft = 0f, dstTop = 0f, dstW = cw * 0.56f, dstH = ch)
                        }
                        clipPath(rightClip) {
                            drawCroppedBitmap(kitchenBmp, dstLeft = cw * 0.39f, dstTop = 0f, dstW = cw * 0.62f, dstH = ch)
                        }
                        // Signature delicate gold-rimmed shattered crystal seam + corner shards
                        drawDecorativeGoldCrystalShards(cw, ch)
                    } else {
                        val bmp = bitmaps.getOrNull(if (index == 0) 0 else index - 1)
                        if (bmp != null) {
                            drawCroppedBitmap(bmp, dstLeft = 0f, dstTop = 0f, dstW = cw, dstH = ch)
                        }
                    }
                }

                // Draw outgoing slide underneath during polygonal shard transition
                if (progress < 0.995f) {
                    drawSlideContent(previousIndex)
                }

                if (progress >= 0.995f) {
                    // Ultra-sharp settled full-HD slide
                    drawSlideContent(currentIndex)
                } else {
                    // Draw incoming slide broken into irregular triangular crystal shards locking into place
                    for (shard in shards) {
                        val raw = ((progress - shard.delayFraction) / (1f - shard.delayFraction)).coerceIn(0f, 1f)
                        val eased = shardEasing.transform(raw)
                        val remaining = 1f - eased

                        val x0 = shard.p0.x * cw
                        val y0 = shard.p0.y * ch
                        val x1 = shard.p1.x * cw
                        val y1 = shard.p1.y * ch
                        val x2 = shard.p2.x * cw
                        val y2 = shard.p2.y * ch

                        val tcx = (x0 + x1 + x2) / 3f
                        val tcy = (y0 + y1 + y2) / 3f
                        val dx = shard.offsetX * cw * remaining
                        val dy = shard.offsetY * ch * remaining
                        val rot = shard.startRot * remaining
                        val scale = 0.78f + 0.22f * eased

                        val triPath = Path().apply {
                            moveTo(x0, y0)
                            lineTo(x1, y1)
                            lineTo(x2, y2)
                            close()
                        }

                        withTransform({
                            translate(left = dx, top = dy)
                            rotate(degrees = rot, pivot = Offset(tcx, tcy))
                            scale(scaleX = scale, scaleY = scale, pivot = Offset(tcx, tcy))
                        }) {
                            clipPath(triPath) {
                                drawSlideContent(currentIndex)
                            }
                            if (remaining > 0.04f) {
                                drawPath(
                                    path = triPath,
                                    color = BrushedGoldLight.copy(alpha = (0.78f * remaining).coerceIn(0f, 0.78f)),
                                    style = Stroke(width = 1.3.dp.toPx(), join = StrokeJoin.Round)
                                )
                            }
                        }
                    }
                }
            }

            // Sleek centered bottom pagination dots (exact reference style)
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 6.dp)
                    .testTag("hero_slide_dots"),
                horizontalArrangement = Arrangement.spacedBy(0.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(totalSlides) { index ->
                    val selected = currentIndex == index
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { transitionTo(index) },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(if (selected) 8.5.dp else 7.dp)
                                .clip(CircleShape)
                                .background(
                                    if (selected) Color.White else Color.White.copy(alpha = 0.50f)
                                )
                                .border(
                                    width = 0.6.dp,
                                    color = Color.Black.copy(alpha = 0.28f),
                                    shape = CircleShape
                                )
                        )
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawCroppedBitmap(
    bmp: ImageBitmap,
    dstLeft: Float,
    dstTop: Float,
    dstW: Float,
    dstH: Float
) {
    val bmpAspect = bmp.width.toFloat() / bmp.height.toFloat()
    val dstAspect = dstW / dstH
    val srcW: Float
    val srcH: Float
    val srcX: Float
    val srcY: Float
    if (bmpAspect > dstAspect) {
        srcH = bmp.height.toFloat()
        srcW = srcH * dstAspect
        srcX = (bmp.width - srcW) / 2f
        srcY = 0f
    } else {
        srcW = bmp.width.toFloat()
        srcH = srcW / dstAspect
        srcX = 0f
        srcY = (bmp.height - srcH) / 2f
    }
    drawImage(
        image = bmp,
        srcOffset = IntOffset(srcX.roundToInt(), srcY.roundToInt()),
        srcSize = IntSize(srcW.roundToInt().coerceAtLeast(1), srcH.roundToInt().coerceAtLeast(1)),
        dstOffset = IntOffset(dstLeft.roundToInt(), dstTop.roundToInt()),
        dstSize = IntSize(dstW.roundToInt().coerceAtLeast(1), dstH.roundToInt().coerceAtLeast(1)),
        filterQuality = FilterQuality.High
    )
}

/**
 * Draws delicate luxury gold-trimmed shattered crystal glass shards along the diagonal seam
 * plus subtle decorative shards in the top-left and bottom-right corners (mirroring the screenshot).
 */
private fun DrawScope.drawDecorativeGoldCrystalShards(w: Float, h: Float) {
    fun crystalPoly(vararg pts: Pair<Float, Float>, fillAlpha: Float = 0.26f) {
        if (pts.size < 3) return
        val path = Path().apply {
            moveTo(pts[0].first * w, pts[0].second * h)
            for (i in 1 until pts.size) {
                lineTo(pts[i].first * w, pts[i].second * h)
            }
            close()
        }
        drawPath(
            path = path,
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = fillAlpha + 0.14f),
                    Color(0xFFCBD5E1).copy(alpha = fillAlpha),
                    Color(0xFFFDE68A).copy(alpha = fillAlpha * 0.7f)
                )
            )
        )
        drawPath(
            path = path,
            brush = Brush.linearGradient(
                colors = listOf(BrushedGoldLight, BrushedGold, Color(0xFFE7B83E))
            ),
            style = Stroke(width = 1.4.dp.toPx(), join = StrokeJoin.Round)
        )
    }

    // Center fractured vertical glass-and-gold seam bridging Railing + PVC Kitchen
    crystalPoly(0.47f to 0.00f, 0.51f to 0.00f, 0.49f to 0.14f, 0.45f to 0.08f, fillAlpha = 0.30f)
    crystalPoly(0.48f to 0.16f, 0.53f to 0.26f, 0.47f to 0.32f, 0.44f to 0.22f, fillAlpha = 0.24f)
    crystalPoly(0.45f to 0.34f, 0.50f to 0.46f, 0.44f to 0.54f, 0.41f to 0.44f, fillAlpha = 0.28f)
    crystalPoly(0.48f to 0.52f, 0.52f to 0.61f, 0.47f to 0.68f, 0.44f to 0.58f, fillAlpha = 0.22f)
    crystalPoly(0.43f to 0.66f, 0.48f to 0.76f, 0.43f to 0.86f, 0.39f to 0.77f, fillAlpha = 0.30f)
    crystalPoly(0.45f to 0.84f, 0.50f to 0.94f, 0.44f to 1.00f, 0.40f to 1.00f, fillAlpha = 0.26f)

    // Delicate gold hairline fracture veins off the center seam
    val veinColor = Brush.linearGradient(listOf(BrushedGoldLight.copy(alpha = 0.85f), BrushedGold.copy(alpha = 0.55f)))
    drawLine(veinColor, Offset(w * 0.46f, h * 0.24f), Offset(w * 0.40f, h * 0.15f), strokeWidth = 1.dp.toPx())
    drawLine(veinColor, Offset(w * 0.49f, h * 0.44f), Offset(w * 0.55f, h * 0.37f), strokeWidth = 1.dp.toPx())
    drawLine(veinColor, Offset(w * 0.44f, h * 0.72f), Offset(w * 0.38f, h * 0.64f), strokeWidth = 1.dp.toPx())
    drawLine(veinColor, Offset(w * 0.46f, h * 0.86f), Offset(w * 0.52f, h * 0.79f), strokeWidth = 1.dp.toPx())

    // Subtle top-left corner crystal shards (exact screenshot accent)
    crystalPoly(0.00f to 0.00f, 0.11f to 0.00f, 0.06f to 0.16f, 0.00f to 0.14f, fillAlpha = 0.24f)
    crystalPoly(0.09f to 0.03f, 0.16f to 0.00f, 0.14f to 0.11f, fillAlpha = 0.20f)
    crystalPoly(0.00f to 0.17f, 0.05f to 0.21f, 0.02f to 0.32f, 0.00f to 0.28f, fillAlpha = 0.18f)

    // Subtle bottom-right corner crystal shards (exact screenshot accent)
    crystalPoly(0.84f to 1.00f, 0.92f to 0.83f, 1.00f to 0.86f, 1.00f to 1.00f, fillAlpha = 0.24f)
    crystalPoly(0.76f to 1.00f, 0.86f to 0.91f, 0.83f to 1.00f, fillAlpha = 0.22f)
    crystalPoly(0.92f to 0.78f, 1.00f to 0.68f, 1.00f to 0.84f, fillAlpha = 0.18f)
}
