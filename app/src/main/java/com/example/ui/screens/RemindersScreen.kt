package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.localization.AppLanguage
import com.example.localization.menuStringsFor
import com.example.reminders.ReminderCategory
import com.example.reminders.SilentReminderItem
import com.example.ui.components.RedNumericBadge
import com.example.ui.theme.*
import com.example.viewmodel.ShopViewModel

private enum class ReminderFilter { ALL, UDHAR, SITES, OTHER }

@Composable
fun RemindersScreen(
    viewModel: ShopViewModel,
    onNavigateToRoute: (String) -> Unit
) {
    val language by viewModel.language.collectAsStateWithLifecycle()
    val ms = remember(language) { menuStringsFor(language) }
    val dueReminders by viewModel.dueReminders.collectAsStateWithLifecycle()
    val unreadReminderCount by viewModel.unreadReminderCount.collectAsStateWithLifecycle()
    val doneIds by viewModel.reminderDoneIds.collectAsStateWithLifecycle()
    var activeFilter by remember { mutableStateOf(ReminderFilter.ALL) }

    val filtered = remember(dueReminders, activeFilter) {
        when (activeFilter) {
            ReminderFilter.ALL -> dueReminders
            ReminderFilter.UDHAR -> dueReminders.filter { it.category == ReminderCategory.UDHAR_DUE }
            ReminderFilter.SITES -> dueReminders.filter { it.category == ReminderCategory.PENDING_MEASUREMENTS }
            ReminderFilter.OTHER -> dueReminders.filter {
                it.category == ReminderCategory.UNSHARED_PDF_BILLS ||
                    it.category == ReminderCategory.SYNC_STATUS
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("reminders_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Summary Banner Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.NotificationsActive,
                            contentDescription = null,
                            tint = BrushedGold,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = ms.reminderQueueTitle,
                                style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp),
                                fontWeight = FontWeight.Bold
                            )
                            if (unreadReminderCount > 0) {
                                RedNumericBadge(count = unreadReminderCount)
                            }
                        }
                        Text(
                            text = ms.businessBadgeHint,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Quick Filter Chips
        item {
            val labels = when (language) {
                AppLanguage.HI -> listOf("सभी", "उधार", "साइट माप", "अन्य")
                AppLanguage.GU -> listOf("બધા", "ઉધાર", "સાઇટ માપ", "અન્ય")
                AppLanguage.EN -> listOf("All", "Udhar", "Sites", "Other")
            }
            val filterOptions = listOf(
                ReminderFilter.ALL to labels[0],
                ReminderFilter.UDHAR to labels[1],
                ReminderFilter.SITES to labels[2],
                ReminderFilter.OTHER to labels[3]
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filterOptions) { (filter, label) ->
                    val selected = activeFilter == filter
                    FilterChip(
                        selected = selected,
                        onClick = { activeFilter = filter },
                        label = {
                            Text(
                                text = label,
                                fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1
                            )
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MorningGloryBlueDark,
                            selectedLabelColor = BrushedGoldLight
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = MaterialTheme.colorScheme.outline,
                            selectedBorderColor = BrushedGold
                        )
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(CreditGreenBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = CreditGreen,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        Text(
                            text = ms.noDueReminders,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(filtered, key = { it.id }) { item ->
                ReminderActionCard(
                    item = item,
                    snoozeLabel = ms.snooze1h,
                    doneLabel = ms.markDone,
                    onOpen = { onNavigateToRoute(item.targetRoute) },
                    onSnooze = { viewModel.snoozeRemindersOneHour() },
                    onMarkDone = { viewModel.markReminderDone(item.id) }
                )
            }
        }

        if (doneIds.isNotEmpty()) {
            item {
                OutlinedButton(
                    onClick = { viewModel.clearDoneReminders() },
                    border = BorderStroke(1.dp, BrushedGold),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("reminders_restore_done_button")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(ms.clearDone, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
fun ReminderActionCard(
    item: SilentReminderItem,
    snoozeLabel: String,
    doneLabel: String,
    onOpen: () -> Unit,
    onSnooze: () -> Unit,
    onMarkDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (accent, accentBg, icon) = reminderVisuals(item.category)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .testTag("reminder_card_${item.id}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accentBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(21.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.5.sp),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = item.subtitle,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onSnooze,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("reminder_snooze_${item.id}")
                ) {
                    Icon(
                        Icons.Filled.Snooze,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = snoozeLabel,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                }
                Button(
                    onClick = onMarkDone,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BrushedGold,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("reminder_done_${item.id}")
                ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = doneLabel,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

private data class ReminderVisual(
    val accent: Color,
    val bg: Color,
    val icon: ImageVector
)

private fun reminderVisuals(category: ReminderCategory): ReminderVisual = when (category) {
    ReminderCategory.UDHAR_DUE -> ReminderVisual(CrispAlertRed, CrispAlertRedBg, Icons.Filled.AccountBalanceWallet)
    ReminderCategory.PENDING_MEASUREMENTS -> ReminderVisual(BrushedGold, GoldContainerLight, Icons.Filled.Straighten)
    ReminderCategory.UNSHARED_PDF_BILLS -> ReminderVisual(MorningGloryBlueDark, SoftSkySurface, Icons.Filled.PictureAsPdf)
    ReminderCategory.SYNC_STATUS -> ReminderVisual(SyncOnlineTeal, SyncOnlineBg, Icons.Filled.CloudSync)
}
