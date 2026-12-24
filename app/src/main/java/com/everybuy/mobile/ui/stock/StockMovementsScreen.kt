package com.everybuy.mobile.ui.stock

import com.everybuy.mobile.ui.components.keyboardScrollIntoView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.everybuy.mobile.R
import com.everybuy.mobile.core.util.formatLagosDateTime
import com.everybuy.mobile.data.ProductDto
import com.everybuy.mobile.data.StockMovementDto
import com.everybuy.mobile.ui.components.EmptyPane
import com.everybuy.mobile.ui.components.ErrorPane
import com.everybuy.mobile.ui.components.EverybuyScreen
import com.everybuy.mobile.ui.components.ExpressiveLoadingIndicator
import com.everybuy.mobile.ui.components.ExpressiveSearchField
import com.everybuy.mobile.ui.components.GlassModalBottomSheet
import com.everybuy.mobile.ui.components.SkeletonListPane
import com.everybuy.mobile.ui.components.RefreshOnResume
import com.everybuy.mobile.ui.components.SectionHeader
import com.everybuy.mobile.ui.components.SheetSelect
import com.everybuy.mobile.ui.components.SheetSelectOption
import com.everybuy.mobile.ui.components.TonalBadge
import com.everybuy.mobile.ui.components.TonalCard
import com.everybuy.mobile.ui.components.listBottomPadding
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

private data class MovementFilter(val labelRes: Int, val value: String)

private val movementTypes = listOf(
    MovementFilter(R.string.history_filter_all, "ALL"),
    MovementFilter(R.string.history_filter_opening, "Opening"),
    MovementFilter(R.string.history_filter_receipts, "Receipt"),
    MovementFilter(R.string.history_filter_sales, "Sale"),
    MovementFilter(R.string.history_filter_adjustments, "Adjustment"),
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun StockMovementsScreen(
    isOwner: Boolean,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onSessionExpired: () -> Unit,
    onMovementSelected: (String) -> Unit,
    initialProductId: String? = null,
    viewModel: StockMovementsViewModel = hiltViewModel(),
    adjustmentViewModel: StockAdjustmentViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val refreshing by viewModel.refreshing.collectAsState()
    var adjustmentOpen by remember { mutableStateOf(false) }
    var adjustmentProductId by rememberSaveable { mutableStateOf(initialProductId.orEmpty()) }
    val adjustmentState by adjustmentViewModel.state.collectAsState()
    val listState = rememberLazyListState()

    RefreshOnResume(initialProductId) {
        viewModel.bootstrap(initialProductId)
    }
    LaunchedEffect(state) { if (state is StockMovementsState.SessionExpired) onSessionExpired() }
    LaunchedEffect(adjustmentState) {
        when (adjustmentState) {
            StockAdjustmentState.SessionExpired -> onSessionExpired()
            StockAdjustmentState.Saved -> {
                adjustmentOpen = false
                adjustmentViewModel.reset()
                viewModel.refresh()
            }
            else -> Unit
        }
    }

    EverybuyScreen(
        title = stringResource(R.string.history_title),
        subtitle = stringResource(R.string.history_subtitle),
        onBack = onBack,
        onRefresh = viewModel::refresh,
        isRefreshing = refreshing,
        floatingActionButton = if (isOwner) {
            {
                ExtendedFloatingActionButton(
                    onClick = {
                        val ready = state as? StockMovementsState.Ready
                        if (adjustmentProductId.isBlank()) {
                            adjustmentProductId = ready?.productId?.takeUnless { it == "ALL" }.orEmpty()
                        }
                        adjustmentViewModel.reset()
                        adjustmentOpen = true
                    },
                    icon = { Icon(Icons.Rounded.Tune, contentDescription = null) },
                    text = { Text(stringResource(R.string.history_adjust_stock)) },
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        } else {
            null
        },
    ) { padding ->
        when (val current = state) {
            StockMovementsState.Loading -> SkeletonListPane(
                modifier = Modifier.padding(top = padding.calculateTopPadding()),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = listBottomPadding()),
                showSearch = true,
                showChips = true,
                showSectionHeader = true,
                rows = 6,
            )
            StockMovementsState.SessionExpired -> Text(
                text = stringResource(R.string.session_expired),
                modifier = Modifier.padding(padding).padding(24.dp),
            )
            is StockMovementsState.Failed -> ErrorPane(
                message = current.message,
                onRetry = { viewModel.refresh() },
                modifier = Modifier.padding(top = padding.calculateTopPadding()),
            )
            is StockMovementsState.Ready -> {
                val products = remember(current.products) { current.products.associateBy { it.id } }
                val allProductsLabel = stringResource(R.string.history_all_products)
                val productOptions = remember(current.products, allProductsLabel) {
                    listOf(
                        SheetSelectOption("all", "ALL", allProductsLabel),
                    ) + current.products.map { product ->
                        SheetSelectOption(product.id, product.id, product.name)
                    }
                }
                val visible = current.searchResults
                val selectedProductLabel = products[current.productId]?.name
                    ?: stringResource(R.string.history_all_products)
                val canLoadMore = !current.productScoped &&
                    current.movements.size < current.total &&
                    !current.loadingMore &&
                    current.query.isBlank()

                LoadMoreEffect(
                    listState = listState,
                    itemCount = visible.size,
                    canLoadMore = canLoadMore,
                    onLoadMore = viewModel::loadMore,
                )

                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = padding.calculateTopPadding() + 4.dp,
                        bottom = padding.calculateBottomPadding() + listBottomPadding(extra = if (isOwner) 96.dp else 24.dp),
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item(key = "search") {
                        ExpressiveSearchField(
                            value = current.query,
                            onValueChange = viewModel::setQuery,
                            placeholder = stringResource(R.string.history_search),
                        )
                    }
                    item(key = "types") {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(movementTypes, key = { it.value }) { option ->
                                FilterChip(
                                    selected = current.type == option.value,
                                    onClick = { viewModel.setType(option.value) },
                                    label = { Text(stringResource(option.labelRes)) },
                                    leadingIcon = if (current.type == option.value) {
                                        { Icon(Icons.Rounded.Check, contentDescription = null) }
                                    } else {
                                        null
                                    },
                                )
                            }
                        }
                    }
                    item(key = "product-filter") {
                        SheetSelect(
                            label = stringResource(R.string.history_filter_product),
                            placeholder = stringResource(R.string.history_all_products),
                            options = productOptions,
                            selected = current.productId,
                            onSelect = { viewModel.setProductId(it ?: "ALL") },
                            searchable = productOptions.size >= 8,
                        )
                    }
                    item(key = "header") {
                        val showOfTotal = current.query.isBlank() &&
                            current.type == "ALL" &&
                            !current.productScoped
                        SectionHeader(
                            title = if (showOfTotal) {
                                pluralStringResource(
                                    R.plurals.history_count_of_total,
                                    current.total,
                                    visible.size,
                                    current.total,
                                )
                            } else {
                                pluralStringResource(R.plurals.history_count, visible.size, visible.size)
                            },
                            supporting = if (current.productId != "ALL") selectedProductLabel else null,
                        )
                    }
                    if (visible.isEmpty()) {
                        item(key = "empty") {
                            EmptyPane(
                                title = if (current.query.isBlank() && current.type == "ALL" && current.productId == "ALL") {
                                    stringResource(R.string.history_empty)
                                } else {
                                    stringResource(R.string.history_no_matches)
                                },
                                body = stringResource(R.string.history_search),
                            )
                        }
                    } else {
                        items(visible, key = { it.id }) { movement ->
                            MovementCard(
                                item = movement,
                                productName = products[movement.productId]?.name
                                    ?: stringResource(R.string.history_unknown_product),
                                onOpen = { onMovementSelected(movement.id) },
                            )
                        }
                        if (!current.productScoped && current.movements.size < current.total && current.query.isBlank()) {
                            item(key = "load-more") {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                ) {
                                    current.moreError?.let {
                                        Text(it, color = MaterialTheme.colorScheme.error)
                                        TextButton(onClick = viewModel::loadMore) {
                                            Text(stringResource(R.string.history_load_more))
                                        }
                                    }
                                    if (current.loadingMore) {
                                        ExpressiveLoadingIndicator(Modifier.height(20.dp).padding(8.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                if (adjustmentOpen && isOwner) {
                    StockAdjustmentSheet(
                        products = current.products,
                        productId = adjustmentProductId,
                        onProductIdChange = { adjustmentProductId = it },
                        state = adjustmentState,
                        viewModel = adjustmentViewModel,
                        onDismiss = { adjustmentOpen = false },
                    )
                }
            }
        }
    }
}

@Composable
private fun LoadMoreEffect(
    listState: LazyListState,
    itemCount: Int,
    canLoadMore: Boolean,
    onLoadMore: () -> Unit,
) {
    LaunchedEffect(listState, itemCount, canLoadMore) {
        if (!canLoadMore) return@LaunchedEffect
        snapshotFlow {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: return@snapshotFlow false
            last >= info.totalItemsCount - 4
        }
            .distinctUntilChanged()
            .collect { nearEnd -> if (nearEnd) onLoadMore() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StockAdjustmentSheet(
    products: List<ProductDto>,
    productId: String,
    onProductIdChange: (String) -> Unit,
    state: StockAdjustmentState,
    viewModel: StockAdjustmentViewModel,
    onDismiss: () -> Unit,
) {
    var direction by rememberSaveable(productId) { mutableStateOf("Add") }
    var quantity by rememberSaveable(productId) { mutableStateOf("") }
    var note by rememberSaveable(productId) { mutableStateOf("") }
    val product = products.firstOrNull { it.id == productId }
    val productOptions = remember(products) {
        products.map { SheetSelectOption(it.id, it.id, it.name) }
    }
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        confirmValueChange = { state !is StockAdjustmentState.Saving || it != SheetValue.Hidden },
    )
    val scope = rememberCoroutineScope()
    val closeSheet: () -> Unit = {
        scope.launch {
            sheetState.hide()
            if (!sheetState.isVisible) onDismiss()
        }
    }
    GlassModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.history_adjust_stock),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
            )
            SheetSelect(
                label = stringResource(R.string.history_choose_product),
                placeholder = stringResource(R.string.history_choose_product),
                options = productOptions,
                selected = productId.takeIf(String::isNotBlank),
                onSelect = { id -> onProductIdChange(id.orEmpty()) },
                searchable = productOptions.size >= 8,
            )
            if (product != null) {
                Text(
                    text = pluralStringResource(
                        R.plurals.history_product_available,
                        product.stockPacks,
                        product.name,
                        product.stockPacks,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = direction == "Add",
                        onClick = { direction = "Add" },
                        label = { Text(stringResource(R.string.history_adjust_add)) },
                    )
                    FilterChip(
                        selected = direction == "Sub",
                        onClick = { direction = "Sub" },
                        label = { Text(stringResource(R.string.history_adjust_remove)) },
                    )
                }
                OutlinedTextField(
                    value = quantity,
                    onValueChange = { quantity = it },
                    modifier = Modifier.fillMaxWidth().keyboardScrollIntoView(),
                    label = { Text(stringResource(R.string.history_adjust_quantity)) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.large,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(500) },
                    modifier = Modifier.fillMaxWidth().keyboardScrollIntoView(),
                    label = { Text(stringResource(R.string.history_adjust_reason)) },
                    supportingText = {
                        Text(stringResource(R.string.history_adjust_note_support, note.length, 500))
                    },
                    minLines = 3,
                    maxLines = 5,
                    shape = MaterialTheme.shapes.large,
                )
                val count = quantity.toIntOrNull()
                if (count != null && count > 0) {
                    val projected = product.stockPacks.toLong() +
                        if (direction == "Add") count.toLong() else -count.toLong()
                    val projectedQuantity = projected
                        .coerceAtLeast(0L)
                        .coerceAtMost(Int.MAX_VALUE.toLong())
                        .toInt()
                    Text(
                        text = pluralStringResource(
                            R.plurals.history_adjust_projected,
                            projectedQuantity,
                            projected,
                        ),
                        color = if (projected < 0) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
            if (state is StockAdjustmentState.Failed) {
                Text(state.message, color = MaterialTheme.colorScheme.error)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(
                    onClick = closeSheet,
                    enabled = state !is StockAdjustmentState.Saving,
                    modifier = Modifier.weight(1f),
                ) { Text(stringResource(R.string.action_cancel)) }
                Button(
                    onClick = {
                        if (product != null) viewModel.submit(product, quantity, direction, note)
                    },
                    enabled = state !is StockAdjustmentState.Saving && product != null,
                    modifier = Modifier.weight(1f),
                ) {
                    if (state is StockAdjustmentState.Saving) {
                        ExpressiveLoadingIndicator(Modifier.height(18.dp))
                    } else {
                        Text(stringResource(R.string.history_adjust_save))
                    }
                }
            }
        }
    }
}

@Composable
private fun MovementCard(
    item: StockMovementDto,
    productName: String,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val positive = item.changePacks > 0
    val title = when (item.type) {
        "Sale" -> stringResource(R.string.history_type_sale)
        "Receipt" -> stringResource(R.string.history_type_receipt)
        "Opening" -> stringResource(R.string.history_type_opening)
        "Adjustment" -> if (item.note?.contains("stocktake", ignoreCase = true) == true) {
            stringResource(R.string.history_type_stocktake)
        } else {
            stringResource(R.string.history_type_adjustment)
        }
        else -> item.type
    }
    val ref = item.note
        ?.takeIf { it.startsWith("Ref:") || it.startsWith("ST-") || it.startsWith("RC-") || it.startsWith("SL-") }
        ?.removePrefix("Ref: ")
        ?: if (item.type == "Sale" && item.saleItemId != null) {
            "SL-${item.saleItemId.take(6).uppercase()}"
        } else {
            item.requestId?.let { "RC-${it.take(6).uppercase()}" }
        }

    TonalCard(modifier = modifier.fillMaxWidth(), onClick = onOpen) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = productName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                TonalBadge(
                    text = "${if (positive) "+" else ""}${item.changePacks}",
                    containerColor = if (positive) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    },
                    contentColor = if (positive) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            Text(
                text = buildString {
                    append(title)
                    append(" · ")
                    append(formatLagosDateTime(item.createdAt))
                    if (!ref.isNullOrBlank()) {
                        append(" · ")
                        append(ref)
                    }
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
