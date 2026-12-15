package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.CatalogItemEntity
import com.example.data.repository.UserRole
import com.example.localization.LocalAppStrings
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.*
import com.example.util.formatRupees
import com.example.util.shareTextMessage
import com.example.viewmodel.ShopViewModel

private val catalogCategories = listOf(
    "All", "PVC Kitchen", "PVC Wardrobe", "TV Unit", "PVC Door", "Steel Railing", "Glass Balcony", "Office Furniture"
)

private fun drawableForCatalogKey(key: String): Int = when (key) {
    "kitchen" -> R.drawable.img_pvc_kitchen_1797359449450
    "wardrobe" -> R.drawable.img_pvc_wardrobe_1797359449718
    "railing" -> R.drawable.img_steel_railing_1797359451513
    else -> R.drawable.img_hero_workshop_1797359448599
}

@Composable
fun CatalogScreen(
    viewModel: ShopViewModel
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val items by viewModel.catalogItems.collectAsStateWithLifecycle()
    val role by viewModel.activeRole.collectAsStateWithLifecycle()

    var selectedCategory by remember { mutableStateOf("All") }
    var searchQuery by remember { mutableStateOf("") }
    var editingItem by remember { mutableStateOf<CatalogItemEntity?>(null) }
    var showDialog by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<CatalogItemEntity?>(null) }

    val filtered = remember(items, selectedCategory, searchQuery) {
        val q = searchQuery.trim().lowercase()
        items.filter { item ->
            val catOk = selectedCategory == "All" || item.category.equals(selectedCategory, ignoreCase = true)
            val qOk = q.isEmpty() || item.name.lowercase().contains(q) || item.finish.lowercase().contains(q)
            catOk && qOk
        }
    }

    Box(modifier = Modifier.fillMaxSize().testTag("catalog_screen")) {
        Column(modifier = Modifier.fillMaxSize()) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(s.search) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)
            )

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(catalogCategories) { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat) }
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (filtered.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.Inventory2,
                            message = s.noRecordsYet,
                            actionLabel = s.addCatalogItem,
                            onAction = { editingItem = null; showDialog = true }
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { item ->
                        Card(
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column {
                                Image(
                                    painter = painterResource(id = drawableForCatalogKey(item.imageKey)),
                                    contentDescription = item.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(160.dp)
                                        .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                                )
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(shape = RoundedCornerShape(6.dp), color = CopperContainer) {
                                            Text(
                                                item.category,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = OnCopperContainer,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = if (item.inStock) CreditGreenBg else ExpenseAmberBg
                                        ) {
                                            Text(
                                                if (item.inStock) s.inStock else s.outOfStock,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (item.inStock) CreditGreen else ExpenseAmber,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Text(item.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    if (item.finish.isNotBlank() || item.dimensions.isNotBlank()) {
                                        Text(
                                            "${item.finish}${if (item.dimensions.isNotBlank()) " • ${item.dimensions}" else ""}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (item.description.isNotBlank()) {
                                        Spacer(Modifier.height(4.dp))
                                        Text(item.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "${formatRupees(item.pricePerUnit)} / ${item.unit}",
                                            style = MonoMetricLarge,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Row {
                                            IconButton(onClick = {
                                                shareTextMessage(
                                                    context,
                                                    item.name,
                                                    "Aravalli Steel PVC Furniture, Modasa\n${item.name}\nCategory: ${item.category}\nFinish: ${item.finish}\nPrice: ${formatRupees(item.pricePerUnit)} / ${item.unit}\n${item.description}"
                                                )
                                            }) {
                                                Icon(Icons.Filled.Share, contentDescription = "Share Product")
                                            }
                                            IconButton(onClick = { editingItem = item; showDialog = true }) {
                                                Icon(Icons.Filled.Edit, contentDescription = s.edit)
                                            }
                                            if (role == UserRole.OWNER) {
                                                IconButton(onClick = { deleteTarget = item }) {
                                                    Icon(Icons.Filled.DeleteOutline, contentDescription = s.delete, tint = MaterialTheme.colorScheme.error)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = { editingItem = null; showDialog = true },
            icon = { Icon(Icons.Filled.Add, contentDescription = null) },
            text = { Text(s.addCatalogItem) },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp).testTag("add_catalog_fab")
        )
    }

    if (showDialog) {
        CatalogEditorDialog(
            initial = editingItem,
            onSave = { viewModel.saveCatalogItem(it); showDialog = false },
            onDismiss = { showDialog = false }
        )
    }

    deleteTarget?.let { target ->
        ConfirmDeleteDialog(
            title = s.confirmDelete,
            message = "${target.name} — ${s.confirmDeleteMessage}",
            onConfirm = { viewModel.deleteCatalogItem(target); deleteTarget = null },
            onDismiss = { deleteTarget = null }
        )
    }
}

@Composable
private fun CatalogEditorDialog(
    initial: CatalogItemEntity?,
    onSave: (CatalogItemEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalAppStrings.current
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var category by remember { mutableStateOf(initial?.category ?: "PVC Kitchen") }
    var finish by remember { mutableStateOf(initial?.finish ?: "") }
    var dimensions by remember { mutableStateOf(initial?.dimensions ?: "") }
    var priceText by remember { mutableStateOf(if ((initial?.pricePerUnit ?: 0.0) == 0.0) "" else initial!!.pricePerUnit.toString()) }
    var unit by remember { mutableStateOf(initial?.unit ?: "Sq.Ft") }
    var imageKey by remember { mutableStateOf(initial?.imageKey ?: "kitchen") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var inStock by remember { mutableStateOf(initial?.inStock ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.addCatalogItem) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("${s.name} *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("PVC Kitchen", "PVC Wardrobe", "Steel Railing", "PVC Door").forEach { c ->
                        FilterChip(selected = category == c, onClick = {
                            category = c
                            imageKey = when (c) {
                                "PVC Kitchen" -> "kitchen"
                                "PVC Wardrobe" -> "wardrobe"
                                "Steel Railing" -> "railing"
                                else -> "workshop"
                            }
                        }, label = { Text(c.removePrefix("PVC "), style = MaterialTheme.typography.labelSmall) })
                    }
                }
                OutlinedTextField(value = finish, onValueChange = { finish = it }, label = { Text(s.finish) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = dimensions, onValueChange = { dimensions = it }, label = { Text(s.dimensions) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = priceText, onValueChange = { priceText = it }, label = { Text("${s.rate} *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = unit, onValueChange = { unit = it }, label = { Text(s.unit) }, singleLine = true, modifier = Modifier.weight(0.8f))
                }
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text(s.notes) }, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text(if (inStock) s.inStock else s.outOfStock)
                    Switch(checked = inStock, onCheckedChange = { inStock = it })
                }
            }
        },
        confirmButton = {
            val price = priceText.toDoubleOrNull() ?: 0.0
            Button(
                onClick = {
                    if (name.trim().isNotEmpty() && price > 0.0) {
                        onSave(
                            (initial ?: CatalogItemEntity()).copy(
                                name = name.trim(),
                                category = category,
                                finish = finish.trim(),
                                dimensions = dimensions.trim(),
                                pricePerUnit = price,
                                unit = unit.trim().ifBlank { "Sq.Ft" },
                                imageKey = imageKey,
                                description = description.trim(),
                                inStock = inStock
                            )
                        )
                    }
                },
                enabled = name.trim().isNotEmpty() && price > 0.0
            ) { Text(s.save) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(s.cancel) } }
    )
}
