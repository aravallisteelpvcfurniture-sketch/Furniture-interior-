package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.reminders.SilentReminderManager
import com.example.ui.theme.*

data class PillNavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val badgeCount: Int = 0
)

val MorningGloryGradient = Brush.verticalGradient(
    colors = listOf(MorningGloryBlueDark, MorningGloryBlue)
)

val MorningGloryHorizontalGradient = Brush.horizontalGradient(
    colors = listOf(MorningGloryBlueDark, MorningGloryBlue, MorningGlorySky)
)

// Backwards-compatible aliases
val EspressoBronzeGradient = MorningGloryGradient
val EspressoBronzeHorizontalGradient = MorningGloryHorizontalGradient

/**
 * Edge-to-edge Blue + Morning Glory gradient top bar for non-dashboard screens.
 * Draws directly behind the system status bar so there is zero white gap.
 */
@Composable
fun EspressoTopBar(
    title: String,
    showBackButton: Boolean,
    onBackClick: () -> Unit,
    unreadReminderCount: Int,
    onBellClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                brush = MorningGloryGradient,
                shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp)
            )
            .windowInsetsPadding(WindowInsets.statusBars)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showBackButton) {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier.testTag("top_bar_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White
                    )
                }
            } else {
                Spacer(Modifier.width(12.dp))
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                ),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            ReminderBellBadgeButton(
                dueCount = unreadReminderCount,
                onClick = onBellClick,
                iconTint = Color.White,
                showContainer = true
            )
        }
    }
}

val DarkSlateMetallicHorizontalGradient = Brush.horizontalGradient(
    colors = listOf(Color(0xFF0B1526), Color(0xFF13233A), Color(0xFF1D3557))
)

/**
 * Floating rounded dark slate-blue pill bottom navigation bar with thin brushed gold border
 * and a Crisp Red (#EF4444) numeric badge on the Reminders tab (hidden at 0, capped at 99+).
 */
@Composable
fun EspressoFloatingPillBottomNav(
    tabs: List<PillNavTab>,
    currentRoute: String,
    onTabSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .shadow(
                    elevation = 14.dp,
                    shape = RoundedCornerShape(32.dp),
                    ambientColor = Color(0xFF0B1526).copy(alpha = 0.50f),
                    spotColor = Color(0xFF0B1526).copy(alpha = 0.58f)
                )
                .border(
                    width = 1.dp,
                    color = BrushedGold.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(32.dp)
                ),
            shape = RoundedCornerShape(32.dp),
            color = Color.Transparent
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(DarkSlateMetallicHorizontalGradient)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEach { tab ->
                    val isSelected = currentRoute == tab.route ||
                        (tab.route == "dashboard" && currentRoute == "home")
                    val contentColor by animateColorAsState(
                        targetValue = if (isSelected) BrushedGoldLight else Color.White.copy(alpha = 0.80f),
                        label = "nav_content_color"
                    )
                    val indicatorColor by animateColorAsState(
                        targetValue = if (isSelected) Color.White.copy(alpha = 0.16f) else Color.Transparent,
                        label = "nav_indicator_color"
                    )
                    val badgeLabel = SilentReminderManager.badgeCountLabel(tab.badgeCount)
                    val interactionSource = remember { MutableInteractionSource() }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(indicatorColor)
                            .border(
                                width = if (isSelected) 1.dp else 0.dp,
                                color = if (isSelected) BrushedGold.copy(alpha = 0.72f) else Color.Transparent,
                                shape = RoundedCornerShape(24.dp)
                            )
                            .clickable(
                                interactionSource = interactionSource,
                                indication = ripple(color = BrushedGoldLight),
                                onClick = { onTabSelected(tab.route) }
                            )
                            .testTag("nav_bar_${tab.route}")
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Box(contentAlignment = Alignment.TopEnd) {
                                Icon(
                                    imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label,
                                    tint = contentColor,
                                    modifier = Modifier.size(22.dp)
                                )
                                if (badgeLabel != null) {
                                    Box(
                                        modifier = Modifier
                                            .offset(x = 10.dp, y = (-5).dp)
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(CrispAlertRed)
                                            .padding(horizontal = 4.5.dp, vertical = 1.dp)
                                            .testTag("nav_badge_${tab.route}")
                                    ) {
                                        Text(
                                            text = badgeLabel,
                                            color = Color.White,
                                            fontSize = 9.sp,
                                            lineHeight = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                            Text(
                                text = tab.label,
                                color = contentColor,
                                fontSize = 11.sp,
                                lineHeight = 13.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
