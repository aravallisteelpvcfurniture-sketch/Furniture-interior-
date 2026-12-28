package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.localization.MenuSettingsStrings
import com.example.reminders.ReminderCategory
import com.example.reminders.SilentReminderItem
import com.example.reminders.SilentReminderManager
import com.example.ui.theme.CrispAlertRed
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun BusinessLogoAvatar(
    customLogoPath: String?,
    contentDescription: String,
    size: Dp = 76.dp,
    showCameraButton: Boolean = true,
    onCameraClick: (() -> Unit)? = null
) {
    val customBitmap by produceState<Bitmap?>(initialValue = null, key1 = customLogoPath) {
        value = if (!customLogoPath.isNullOrBlank()) {
            withContext(Dispatchers.IO) { decodeSampledBitmap(customLogoPath, 256) }
        } else null
    }

    val ringColor = MaterialTheme.colorScheme.primary

    Box(
        modifier = Modifier.size(size + if (showCameraButton) 10.dp else 0.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .border(2.5.dp, ringColor, CircleShape)
                .background(Color(0xFF0F172A)),
            contentAlignment = Alignment.Center
        ) {
            val bmp = customBitmap
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().clip(CircleShape)
                )
            } else {
                Image(
                    painter = painterResource(id = R.drawable.ic_as_monogram_logo),
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().clip(CircleShape)
                )
            }
        }

        if (showCameraButton && onCameraClick != null) {
            // Preserve >= 48.dp touch target while keeping the visual badge sleek
            IconButton(
                onClick = onCameraClick,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 6.dp, y = 6.dp)
                    .testTag("profile_avatar_camera_button")
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    shadowElevation = 2.dp,
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.surface),
                    modifier = Modifier.size(28.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.CameraAlt,
                            contentDescription = "Upload logo",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun decodeSampledBitmap(path: String, reqSize: Int): Bitmap? {
    return runCatching {
        val file = File(path)
        if (!file.exists()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        var sample = 1
        while (bounds.outWidth / sample > reqSize * 2 || bounds.outHeight / sample > reqSize * 2) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        BitmapFactory.decodeFile(path, opts)
    }.getOrNull()
}

/**
 * Crisp red (#EF4444) numeric badge for business reminder counts (due udhar + pending site measurements).
 * Hidden when count == 0; exact number for 1..99; capped at "99+" above 99.
 */
@Composable
fun RedNumericBadge(
    count: Int,
    modifier: Modifier = Modifier
) {
    val label = SilentReminderManager.badgeCountLabel(count) ?: return
    Surface(
        modifier = modifier.testTag("red_numeric_badge"),
        shape = RoundedCornerShape(999.dp),
        color = CrispAlertRed
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            maxLines = 1
        )
    }
}

@Composable
fun ReminderBellBadgeButton(
    dueCount: Int,
    onClick: () -> Unit,
    iconTint: Color = LocalContentColor.current,
    showContainer: Boolean = false
) {
    val badgeLabel = SilentReminderManager.badgeCountLabel(dueCount)
    IconButton(
        onClick = onClick,
        modifier = Modifier.testTag("top_bar_reminder_bell")
    ) {
        BadgedBox(
            badge = {
                if (badgeLabel != null) {
                    Badge(
                        containerColor = CrispAlertRed,
                        contentColor = Color.White,
                        modifier = Modifier
                            .border(1.2.dp, Color.White.copy(alpha = 0.90f), CircleShape)
                            .testTag("top_bar_reminder_badge")
                    ) {
                        Text(
                            text = badgeLabel,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1
                        )
                    }
                }
            }
        ) {
            if (showContainer) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF94A3B8).copy(alpha = 0.34f))
                        .border(1.3.dp, Color.White.copy(alpha = 0.62f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.NotificationsNone,
                        contentDescription = "Business Reminders",
                        tint = iconTint,
                        modifier = Modifier.size(23.dp)
                    )
                }
            } else {
                Icon(
                    imageVector = if (dueCount > 0) Icons.Filled.NotificationsActive else Icons.Filled.NotificationsNone,
                    contentDescription = "Business Reminders",
                    tint = iconTint
                )
            }
        }
    }
}

@Composable
fun SilentReminderBanner(
    topItem: SilentReminderItem,
    totalCount: Int,
    strings: MenuSettingsStrings,
    onOpenQueue: () -> Unit,
    onSnooze1h: () -> Unit,
    onMarkDone: () -> Unit,
    onDismiss: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clickable { onOpenQueue() }
            .testTag("silent_reminder_banner"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = categoryIcon(topItem.category),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (totalCount > 1) "${strings.bannerPrefix} ($totalCount) • ${topItem.title}" else topItem.title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = topItem.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("banner_dismiss_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Dismiss",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onSnooze1h,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("banner_snooze_button"),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                ) {
                    Icon(Icons.Filled.Snooze, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.snooze1h, maxLines = 1, style = MaterialTheme.typography.labelMedium)
                }
                Button(
                    onClick = onMarkDone,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("banner_done_button"),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.markDone, maxLines = 1, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SilentRemindersQueueSheet(
    items: List<SilentReminderItem>,
    hasDismissedItems: Boolean,
    strings: MenuSettingsStrings,
    onItemClick: (SilentReminderItem) -> Unit,
    onSnooze1h: () -> Unit,
    onMarkDone: (String) -> Unit,
    onClearDone: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("silent_reminders_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.NotificationsPaused, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        text = strings.reminderQueueTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (items.isNotEmpty()) {
                    TextButton(
                        onClick = onSnooze1h,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("sheet_snooze_all_button")
                    ) {
                        Icon(Icons.Filled.Snooze, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.snooze1h)
                    }
                }
            }

            if (items.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.CheckCircleOutline, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
                        Text(strings.noDueReminders, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(items, key = { it.id }) { item ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onItemClick(item) },
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = categoryIcon(item.category),
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(item.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(item.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                                TextButton(
                                    onClick = { onMarkDone(item.id) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text(strings.markDone, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }

            if (hasDismissedItems) {
                OutlinedButton(
                    onClick = onClearDone,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("sheet_clear_done_button")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.clearDone)
                }
            }
        }
    }
}

private fun categoryIcon(category: ReminderCategory): ImageVector = when (category) {
    ReminderCategory.UDHAR_DUE -> Icons.Filled.AccountBalanceWallet
    ReminderCategory.PENDING_MEASUREMENTS -> Icons.Filled.Straighten
    ReminderCategory.UNSHARED_PDF_BILLS -> Icons.Filled.PictureAsPdf
    ReminderCategory.SYNC_STATUS -> Icons.Filled.CloudSync
}
