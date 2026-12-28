package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.localization.LocalAppStrings
import com.example.ui.components.RedNumericBadge
import com.example.ui.theme.*
import com.example.viewmodel.ShopViewModel

private data class WorkshopModuleTile(
    val route: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color,
    val badge: String
)

@Composable
fun MoreToolsScreen(
    viewModel: ShopViewModel,
    onNavigateToRoute: (String) -> Unit
) {
    val s = LocalAppStrings.current
    val sales by viewModel.sales.collectAsStateWithLifecycle()
    val customers by viewModel.customers.collectAsStateWithLifecycle()
    val catalog by viewModel.catalogItems.collectAsStateWithLifecycle()
    val expenses by viewModel.expenses.collectAsStateWithLifecycle()
    val staff by viewModel.staffList.collectAsStateWithLifecycle()
    val carpenterWorks by viewModel.carpenterWorks.collectAsStateWithLifecycle()
    val measurements by viewModel.measurements.collectAsStateWithLifecycle()
    val estimates by viewModel.interiorEstimates.collectAsStateWithLifecycle()
    val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()
    val unreadReminderCount by viewModel.unreadReminderCount.collectAsStateWithLifecycle()

    val totalMeasurementsCount = measurements.size

    val modules = listOf(
        WorkshopModuleTile(
            route = "sales",
            title = s.customerSales,
            subtitle = "PDF Bills • WhatsApp Share",
            icon = Icons.Filled.ReceiptLong,
            accent = MorningGloryBlueDark,
            badge = "${sales.size}"
        ),
        WorkshopModuleTile(
            route = "khata",
            title = s.udharKhata,
            subtitle = "Customers • Len-Den Hisab",
            icon = Icons.Filled.AccountBalanceWallet,
            accent = CrispAlertRed,
            badge = "${customers.size}"
        ),
        WorkshopModuleTile(
            route = "catalog",
            title = s.pvcCatalog,
            subtitle = "Sheets • Furniture Designs",
            icon = Icons.Filled.Chair,
            accent = BrushedGold,
            badge = "${catalog.size}"
        ),
        WorkshopModuleTile(
            route = "ai_assistant",
            title = s.aiAssistantTitle,
            subtitle = "Gemini AI • Quotes & Insights",
            icon = Icons.Filled.AutoAwesome,
            accent = CopperBrass,
            badge = "AI"
        ),
        WorkshopModuleTile(
            route = "reports",
            title = s.reportsTitle,
            subtitle = "${s.dailyReport} • ${s.monthlyReport}",
            icon = Icons.Filled.Assessment,
            accent = SyncOnlineTeal,
            badge = "PDF"
        ),
        WorkshopModuleTile(
            route = "expenses",
            title = s.purchaseExpenses,
            subtitle = "${s.purchase} & ${s.expense}",
            icon = Icons.Filled.ShoppingCartCheckout,
            accent = ExpenseAmber,
            badge = "${expenses.size}"
        ),
        WorkshopModuleTile(
            route = "staff",
            title = s.staffAttendance,
            subtitle = "${s.staffList} • ${s.attendance}",
            icon = Icons.Filled.Groups,
            accent = AravalliNavy,
            badge = "${staff.size}"
        ),
        WorkshopModuleTile(
            route = "carpenter",
            title = s.carpenterWork,
            subtitle = "Sq.Ft / Daily / Fixed Hisab",
            icon = Icons.Filled.Carpenter,
            accent = CopperBrass,
            badge = "${carpenterWorks.size}"
        ),
        WorkshopModuleTile(
            route = "measurements",
            title = s.steelRailing,
            subtitle = "Railing, Grill, Door, Furniture Quote",
            icon = Icons.Filled.Straighten,
            accent = BrushedSteel,
            badge = "$totalMeasurementsCount"
        ),
        WorkshopModuleTile(
            route = "aluminium_domal",
            title = "Aluminium & Domal",
            subtitle = "Mal Ki Parchi • 12/16 Ft Pipe",
            icon = Icons.Filled.Window,
            accent = ExpenseAmber,
            badge = "LIST"
        ),
        WorkshopModuleTile(
            route = "estimates",
            title = s.interiorEstimate,
            subtitle = "${s.modularKitchen} • ${s.fullInterior}",
            icon = Icons.Filled.Kitchen,
            accent = Color(0xFF7C3AED),
            badge = "${estimates.size}"
        ),
        WorkshopModuleTile(
            route = "backup",
            title = s.backupRestore,
            subtitle = "Profile • Theme • ${s.language.label} • JSON",
            icon = Icons.Filled.Settings,
            accent = GoldAccent,
            badge = if (syncStatus.pendingCount > 0) "${syncStatus.pendingCount} ↑" else "OK"
        )
    )

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 156.dp),
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("more_tools_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(modules, key = { it.route }) { tile ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onNavigateToRoute(tile.route) }
                    .testTag("more_tile_${tile.route}"),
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
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(tile.accent.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(tile.icon, contentDescription = tile.title, tint = tile.accent, modifier = Modifier.size(22.dp))
                        }
                        if (tile.route == "backup" && unreadReminderCount > 0) {
                            RedNumericBadge(
                                count = unreadReminderCount,
                                modifier = Modifier.testTag("settings_tile_red_badge")
                            )
                        } else {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = tile.accent.copy(alpha = 0.12f)
                            ) {
                                Text(
                                    text = tile.badge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tile.accent,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = tile.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = tile.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
