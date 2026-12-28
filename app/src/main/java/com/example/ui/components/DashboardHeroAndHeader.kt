package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.BrushedGold
import com.example.ui.theme.BrushedGoldLight
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Extended Dark Metallic Curved Top Header.
 * - Deep dark slate-blue brushed metallic texture with subtle diagonal geometric sheen.
 * - Sweeping curved wave bottom edge framed with a smooth gold-and-silver metallic border.
 * - Displays original circular "ARAVALLI STEEL" mountain-and-ring logo + 2-line title:
 *   Line 1: "Aravalli" (bold white)
 *   Line 2: "Steel & PVC" (warm metallic gold)
 * - NO subtitle, NO location text, NO profile avatar, NO settings gear.
 * - Strictly non-interactive branding (zero click/ripple/navigation on logo or title).
 * - ONLY the Notification Bell icon with dynamic red badge is clickable.
 */
@Composable
fun DarkMetallicCurvedHeader(
    unreadCount: Int,
    onBellClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val waveDepthDp = 28.dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .testTag("dashboard_fixed_header")
    ) {
        // Brushed metallic curved wave background + gold-and-silver wave accent border
        Canvas(
            modifier = Modifier
                .matchParentSize()
        ) {
            val w = size.width
            val h = size.height
            val waveDepth = waveDepthDp.toPx()
            val edgeBaseY = h - waveDepth

            // Smooth sweeping S-curve bottom edge
            val bodyPath = Path().apply {
                moveTo(0f, 0f)
                lineTo(w, 0f)
                lineTo(w, edgeBaseY - waveDepth * 0.25f)
                cubicTo(
                    w * 0.72f, h + waveDepth * 0.16f,
                    w * 0.30f, edgeBaseY - waveDepth * 0.65f,
                    0f, edgeBaseY + waveDepth * 0.42f
                )
                close()
            }

            // Deep dark slate-blue brushed metallic base fill
            drawPath(
                path = bodyPath,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF0A1322),
                        Color(0xFF13233A),
                        Color(0xFF1D3557),
                        Color(0xFF102036)
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(w, h)
                )
            )

            // Clip subtle metallic texture & geometric sheen inside the sweeping wave path
            drawPath(
                path = bodyPath,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.White.copy(alpha = 0.06f),
                        BrushedGoldLight.copy(alpha = 0.05f),
                        Color.Transparent
                    ),
                    start = Offset(w * 0.05f, 0f),
                    end = Offset(w * 0.78f, h)
                )
            )

            // Fine horizontal brushed-metal hairlines (low alpha so super refined)
            val lineStep = 4.dp.toPx()
            var ly = 6.dp.toPx()
            while (ly < edgeBaseY - 4.dp.toPx()) {
                drawLine(
                    color = Color.White.copy(alpha = 0.024f),
                    start = Offset(0f, ly),
                    end = Offset(w, ly),
                    strokeWidth = 1f
                )
                ly += lineStep
            }

            // Secondary subtle silver metallic wave accent line (offset slightly upward)
            val silverWavePath = Path().apply {
                moveTo(0f, edgeBaseY + waveDepth * 0.42f - 4.5.dp.toPx())
                cubicTo(
                    w * 0.30f, edgeBaseY - waveDepth * 0.65f - 4.5.dp.toPx(),
                    w * 0.72f, h + waveDepth * 0.16f - 4.5.dp.toPx(),
                    w, edgeBaseY - waveDepth * 0.25f - 4.5.dp.toPx()
                )
            }
            drawPath(
                path = silverWavePath,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color(0xFF94A3B8).copy(alpha = 0.55f),
                        Color(0xFFE2E8F0).copy(alpha = 0.90f),
                        Color(0xFF94A3B8).copy(alpha = 0.45f),
                        Color(0xFFF1F5F9).copy(alpha = 0.85f)
                    )
                ),
                style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
            )

            // Primary warm brushed gold wave accent border along the curved bottom edge
            val goldWavePath = Path().apply {
                moveTo(0f, edgeBaseY + waveDepth * 0.42f)
                cubicTo(
                    w * 0.30f, edgeBaseY - waveDepth * 0.65f,
                    w * 0.72f, h + waveDepth * 0.16f,
                    w, edgeBaseY - waveDepth * 0.25f
                )
            }
            drawPath(
                path = goldWavePath,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        BrushedGold,
                        BrushedGoldLight,
                        Color(0xFFE5C158),
                        BrushedGold,
                        Color(0xFFCBD5E1)
                    )
                ),
                style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        // Foreground Content — taller extended layout, non-interactive branding + clickable Bell ONLY
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(start = 18.dp, end = 14.dp, top = 16.dp, bottom = 42.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Original circular "ARAVALLI STEEL" mountain-and-ring logo (STRICTLY NON-INTERACTIVE)
            Box(
                modifier = Modifier
                    .size(62.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(
                        width = 2.5.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                BrushedGoldLight,
                                BrushedGold,
                                Color(0xFFE2E8F0),
                                BrushedGold
                            )
                        ),
                        shape = CircleShape
                    )
                    .testTag("dashboard_header_logo"),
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
            }

            // Two-line Title ONLY (STRICTLY NON-INTERACTIVE — no subtitle, no location, no pill)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .testTag("dashboard_header_title"),
                verticalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                Text(
                    text = "Aravalli",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontSize = 24.sp,
                        lineHeight = 27.sp,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Steel & PVC",
                    style = TextStyle(
                        brush = Brush.horizontalGradient(
                            colors = listOf(BrushedGoldLight, BrushedGold, Color(0xFFF3DFAF))
                        ),
                        fontSize = 19.sp,
                        lineHeight = 22.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Right Content: ONLY the Notification Bell icon with dynamic red badge counter
            ReminderBellBadgeButton(
                dueCount = unreadCount,
                onClick = onBellClick,
                iconTint = BrushedGoldLight,
                showContainer = true
            )
        }
    }
}

private data class MosaicTile(
    val row: Int,
    val col: Int,
    val offsetX: Float,
    val offsetY: Float,
    val startRot: Float,
    val delayFraction: Float
)

/**
 * Clean Full-Bleed Mosaic Hero Slider:
 * - Zero color overlays/tints, zero text overlays, zero buttons.
 * - Sleek page indicator dots centered at the bottom.
 * - Smooth fractured-to-reassembling mosaic animation whenever sliding to the next photo
 *   (auto-advance, swipe drag, or tapping dots).
 */
@Composable
fun CleanMosaicHeroSlider(
    imageResList: List<Int>,
    modifier: Modifier = Modifier
) {
    if (imageResList.isEmpty()) return

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Decode compact crisp bitmaps once per res list for 60fps mosaic Canvas slicing
    val bitmaps = remember(context, imageResList) {
        imageResList.map { resId ->
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeResource(context.resources, resId, opts)
            var sample = 1
            while (opts.outWidth / sample > 1080) sample *= 2
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeResource(context.resources, resId, decodeOpts)?.asImageBitmap()
        }
    }

    var currentIndex by remember { mutableIntStateOf(0) }
    var previousIndex by remember { mutableIntStateOf(0) }
    val mosaicProgress = remember { Animatable(1f) }
    var dragAccum by remember { mutableFloatStateOf(0f) }

    val gridCols = 8
    val gridRows = 4
    val tiles = remember {
        buildList {
            for (r in 0 until gridRows) {
                for (c in 0 until gridCols) {
                    val seed = ((r * 29 + c * 19) % 11) - 5
                    val angle = ((r * 37 + c * 53) % 360) * Math.PI / 180.0
                    val push = 0.08f + ((r + c) % 4) * 0.045f
                    val delayF = ((c.toFloat() / gridCols) * 0.22f + (r.toFloat() / gridRows) * 0.12f).coerceIn(0f, 0.34f)
                    add(
                        MosaicTile(
                            row = r,
                            col = c,
                            offsetX = (cos(angle) * push).toFloat(),
                            offsetY = (sin(angle) * push).toFloat(),
                            startRot = seed * 3.8f,
                            delayFraction = delayF
                        )
                    )
                }
            }
        }
    }

    fun transitionTo(target: Int) {
        val next = ((target % imageResList.size) + imageResList.size) % imageResList.size
        if (next == currentIndex) return
        previousIndex = currentIndex
        currentIndex = next
        scope.launch {
            mosaicProgress.snapTo(0f)
            mosaicProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 820, easing = FastOutSlowInEasing)
            )
        }
    }

    LaunchedEffect(imageResList.size) {
        if (imageResList.size <= 1) return@LaunchedEffect
        while (true) {
            delay(4400)
            transitionTo(currentIndex + 1)
        }
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("dashboard_hero_card"),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, BrushedGold.copy(alpha = 0.55f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(184.dp)
                .pointerInput(imageResList.size) {
                    detectHorizontalDragGestures(
                        onDragStart = { dragAccum = 0f },
                        onHorizontalDrag = { _, dragAmount ->
                            dragAccum += dragAmount
                        },
                        onDragEnd = {
                            if (dragAccum < -60f) {
                                transitionTo(currentIndex + 1)
                            } else if (dragAccum > 60f) {
                                transitionTo(currentIndex - 1)
                            }
                            dragAccum = 0f
                        }
                    )
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val canvasW = size.width
                val canvasH = size.height
                val prevBmp = bitmaps.getOrNull(previousIndex)
                val currBmp = bitmaps.getOrNull(currentIndex)
                val progress = mosaicProgress.value

                fun drawFullBleedBitmap(bmp: androidx.compose.ui.graphics.ImageBitmap, alpha: Float = 1f) {
                    val bmpAspect = bmp.width.toFloat() / bmp.height.toFloat()
                    val canvasAspect = canvasW / canvasH
                    val srcRectW: Float
                    val srcRectH: Float
                    val srcOffsetX: Float
                    val srcOffsetY: Float
                    if (bmpAspect > canvasAspect) {
                        srcRectH = bmp.height.toFloat()
                        srcRectW = srcRectH * canvasAspect
                        srcOffsetX = (bmp.width - srcRectW) / 2f
                        srcOffsetY = 0f
                    } else {
                        srcRectW = bmp.width.toFloat()
                        srcRectH = srcRectW / canvasAspect
                        srcOffsetX = 0f
                        srcOffsetY = (bmp.height - srcRectH) / 2f
                    }
                    drawImage(
                        image = bmp,
                        srcOffset = IntOffset(srcOffsetX.roundToInt(), srcOffsetY.roundToInt()),
                        srcSize = IntSize(srcRectW.roundToInt().coerceAtLeast(1), srcRectH.roundToInt().coerceAtLeast(1)),
                        dstOffset = IntOffset.Zero,
                        dstSize = IntSize(canvasW.roundToInt().coerceAtLeast(1), canvasH.roundToInt().coerceAtLeast(1)),
                        alpha = alpha
                    )
                }

                // Draw outgoing image underneath while incoming mosaic tiles assemble on top
                if (progress < 0.995f && prevBmp != null) {
                    drawFullBleedBitmap(prevBmp, alpha = 1f)
                }

                if (currBmp != null) {
                    if (progress >= 0.995f) {
                        // Crisp seamless full-bleed image once reassembled (ZERO tints, ZERO text!)
                        drawFullBleedBitmap(currBmp, alpha = 1f)
                    } else {
                        val bmpAspect = currBmp.width.toFloat() / currBmp.height.toFloat()
                        val canvasAspect = canvasW / canvasH
                        val srcRectW: Float
                        val srcRectH: Float
                        val srcBaseX: Float
                        val srcBaseY: Float
                        if (bmpAspect > canvasAspect) {
                            srcRectH = currBmp.height.toFloat()
                            srcRectW = srcRectH * canvasAspect
                            srcBaseX = (currBmp.width - srcRectW) / 2f
                            srcBaseY = 0f
                        } else {
                            srcRectW = currBmp.width.toFloat()
                            srcRectH = srcRectW / canvasAspect
                            srcBaseX = 0f
                            srcBaseY = (currBmp.height - srcRectH) / 2f
                        }

                        val srcTileW = srcRectW / gridCols
                        val srcTileH = srcRectH / gridRows
                        val dstTileW = canvasW / gridCols
                        val dstTileH = canvasH / gridRows

                        for (tile in tiles) {
                            val raw = ((progress - tile.delayFraction) / (1f - tile.delayFraction)).coerceIn(0f, 1f)
                            val eased = 1f - (1f - raw) * (1f - raw) * (1f - raw)
                            val remaining = 1f - eased

                            val srcX = srcBaseX + tile.col * srcTileW
                            val srcY = srcBaseY + tile.row * srcTileH
                            val dstX = tile.col * dstTileW + tile.offsetX * canvasW * remaining
                            val dstY = tile.row * dstTileH + tile.offsetY * canvasH * remaining
                            val tileCx = dstX + dstTileW / 2f
                            val tileCy = dstY + dstTileH / 2f
                            val rot = tile.startRot * remaining
                            val tileScale = 0.72f + 0.28f * eased
                            val alpha = (0.15f + 0.85f * eased).coerceIn(0f, 1f)

                            withTransform({
                                rotate(degrees = rot, pivot = Offset(tileCx, tileCy))
                                scale(scaleX = tileScale, scaleY = tileScale, pivot = Offset(tileCx, tileCy))
                            }) {
                                drawImage(
                                    image = currBmp,
                                    srcOffset = IntOffset(srcX.roundToInt(), srcY.roundToInt()),
                                    srcSize = IntSize(srcTileW.roundToInt().coerceAtLeast(1), srcTileH.roundToInt().coerceAtLeast(1)),
                                    dstOffset = IntOffset(dstX.roundToInt(), dstY.roundToInt()),
                                    dstSize = IntSize((dstTileW + 1.5f).roundToInt().coerceAtLeast(1), (dstTileH + 1.5f).roundToInt().coerceAtLeast(1)),
                                    alpha = alpha
                                )
                            }
                        }
                    }
                }
            }

            // Sleek page indicator dots centered at the bottom (ONLY overlay element — NO text/tint/buttons)
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 10.dp)
                    .testTag("hero_slide_dots"),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(imageResList.size) { index ->
                    val selected = currentIndex == index
                    val dotWidth by animateDpAsState(
                        targetValue = if (selected) 22.dp else 7.dp,
                        label = "mosaic_dot_width"
                    )
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { transitionTo(index) },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .height(6.dp)
                                .width(dotWidth)
                                .clip(CircleShape)
                                .background(
                                    if (selected) BrushedGold else Color.White.copy(alpha = 0.80f)
                                )
                                .border(
                                    width = 0.6.dp,
                                    color = Color.Black.copy(alpha = 0.25f),
                                    shape = CircleShape
                                )
                        )
                    }
                }
            }
        }
    }
}
