package com.everybuy.mobile.ui.customers

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import com.everybuy.mobile.ui.components.ExpressiveLoadingIndicator
import com.everybuy.mobile.ui.components.RefreshOnResume
import com.everybuy.mobile.ui.components.SwipeRefreshBox
import com.everybuy.mobile.ui.components.keyboardScrollIntoView
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.everybuy.mobile.core.util.formatLagosDate
import com.everybuy.mobile.core.util.formatLagosDateTime
import com.everybuy.mobile.core.util.formatNaira
import com.everybuy.mobile.core.util.matchesSearch
import com.everybuy.mobile.data.CustomerStatementDto
import com.everybuy.mobile.data.PaymentDto
import com.everybuy.mobile.data.StatementSaleDto
import com.everybuy.mobile.ui.sales.paymentMethodLabel
import com.everybuy.mobile.ui.components.ExpressiveSearchField
import com.everybuy.mobile.ui.components.GlassModalBottomSheet
import com.everybuy.mobile.ui.components.SheetHeader
import com.everybuy.mobile.ui.components.SheetSelectRow
import java.math.BigDecimal
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun CustomerDetailScreen(
    id: String,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onOpenSale: (String) -> Unit,
    onSessionExpired: () -> Unit,
    viewModel: CustomerDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val refreshing by viewModel.refreshing.collectAsState()
    RefreshOnResume(id) { viewModel.load(id) }
    LaunchedEffect(state) { if (state is CustomerDetailState.SessionExpired) onSessionExpired() }
    Scaffold(modifier = Modifier.imePadding(), topBar = {
        TopAppBar(
            title = { Text("Customer statement") },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") } },
            actions = { IconButton(onClick = onEdit) { Icon(Icons.Rounded.Edit, contentDescription = "Edit customer") } },
        )
    }) { insets ->
        SwipeRefreshBox(
            isRefreshing = refreshing,
            onRefresh = { viewModel.refresh() },
            modifier = Modifier.fillMaxSize().padding(insets),
        ) {
        when (val current = state) {
            CustomerDetailState.Loading -> Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                ExpressiveLoadingIndicator()
                Text("Loading statement…", Modifier.padding(top = 12.dp))
            }
            CustomerDetailState.SessionExpired -> Text("Your session has expired.", Modifier.padding(24.dp))
            CustomerDetailState.NotFound -> Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text("Customer not found", style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = onBack) { Text("Back to customers") }
            }
            is CustomerDetailState.Failed -> Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text(current.message, color = MaterialTheme.colorScheme.error)
                TextButton(onClick = { viewModel.load(id) }) { Text("Retry") }
            }
            is CustomerDetailState.Ready -> CustomerDetailContent(current, viewModel, onOpenSale, Modifier.fillMaxSize())
        }
        }
    }
}

@Composable private fun CustomerDetailContent(
    state: CustomerDetailState.Ready,
    viewModel: CustomerDetailViewModel,
    onOpenSale: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val statement = state.statement
    val outstanding = outstandingStatementSales(statement)
    val payments = customerPaymentHistory(statement)
    var showRepayment by rememberSaveable { mutableStateOf(false) }
    var initialSaleId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(state.success) { if (state.success != null) showRepayment = false }
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    Column(
        Modifier
            .fillMaxWidth()
            .widthIn(max = 840.dp)
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(statement.customer.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                Text(statement.customer.phone?.takeIf { it.isNotBlank() } ?: "No phone number on record", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            CustomerStatusBadge(statement.customer.active)
        }

        state.success?.let { success ->
            Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Repayment recorded", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        buildString {
                            append("${formatNaira(success.amount)} applied to sale ${saleShortReference(success.saleId)}.")
                            if (state.statementRefreshWarning == null) {
                                append(" The balances below are current.")
                            } else {
                                append(" ${state.statementRefreshWarning}")
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                    )
                    TextButton(onClick = { viewModel.dismissSuccess() }) { Text("Dismiss") }
                }
            }
        }

        Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Balance owed", style = MaterialTheme.typography.titleSmall)
                Text(formatNaira(statement.totals.outstandingDebt), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.SemiBold)
                Text(
                    if (outstanding.isEmpty()) "All sales are fully paid" else "${outstanding.size} outstanding sale${if (outstanding.size == 1) "" else "s"}",
                    style = MaterialTheme.typography.bodySmall,
                )
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text("Total sales", style = MaterialTheme.typography.labelSmall)
                        Text(formatNaira(statement.totals.salesTotal), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    }
                    Column(Modifier.weight(1f)) {
                        Text("Money received", style = MaterialTheme.typography.labelSmall)
                        Text(formatNaira(statement.totals.moneyReceived), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        Button(
            onClick = { viewModel.clearRepaymentError(); initialSaleId = null; showRepayment = true },
            modifier = Modifier.fillMaxWidth(),
            enabled = outstanding.isNotEmpty() && !state.submitting,
        ) { Text("Record repayment") }

        Text("Outstanding sales", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        if (outstanding.isEmpty()) {
            Text("Every sale recorded for this customer is fully paid.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        outstanding.forEach { sale ->
            OutstandingSaleCard(sale, onOpenSale = { onOpenSale(sale.id) }, onRepay = {
                viewModel.clearRepaymentError()
                initialSaleId = sale.id
                showRepayment = true
            })
        }

        Text("Payments", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        if (payments.isEmpty()) {
            Text("No payments recorded for this customer yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        payments.forEach { PaymentRow(it) }

        Text("Customer details", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        DetailCard(statement)
        Text("Last purchase ${statement.sales.firstOrNull()?.let { formatLagosDate(it.soldAt) } ?: "—"}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    }

    if (showRepayment) {
        RepaymentDialog(
            sales = outstanding,
            initialSaleId = initialSaleId,
            submitting = state.submitting,
            error = state.repaymentError,
            onDismiss = { if (!state.submitting) { showRepayment = false; viewModel.clearRepaymentError() } },
            onConfirm = { saleId, amount -> viewModel.repay(saleId, amount) },
        )
    }
}

@Composable private fun OutstandingSaleCard(sale: StatementSaleDto, onOpenSale: () -> Unit, onRepay: () -> Unit) {
    Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.fillMaxWidth().clickable(onClick = onOpenSale).padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text("Sale ${saleShortReference(sale.id)}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(formatLagosDateTime(sale.soldAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text("${formatNaira(sale.balanceDue)} owed", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.error)
            }
            Row(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Total ${formatNaira(sale.totalAmount)} · paid ${formatNaira(sale.paidAmount)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = onRepay) { Text("Record repayment") }
            }
        }
    }
}

@Composable private fun PaymentRow(payment: PaymentDto) {
    Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(formatNaira(payment.amount), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    "${paymentMethodLabel(payment.method)} · sale ${saleShortReference(payment.saleId)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                payment.reference?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
            Text(formatLagosDate(payment.paidAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable private fun DetailCard(statement: CustomerStatementDto) {
    val customer = statement.customer
    Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            DetailRow("Phone", customer.phone?.takeIf { it.isNotBlank() } ?: "—")
            DetailRow("Address", customer.address?.takeIf { it.isNotBlank() } ?: "—")
            DetailRow("Added", customer.createdAt.takeIf { it.isNotBlank() }?.let(::formatLagosDate) ?: "—")
            DetailRow("Status", if (customer.active) "Active" else "Inactive")
            customer.notes?.takeIf { it.isNotBlank() }?.let {
                Text("Notes", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                Text(it, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable private fun DetailRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 12.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun RepaymentDialog(
    sales: List<StatementSaleDto>,
    initialSaleId: String?,
    submitting: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onConfirm: (saleId: String, amount: String) -> Unit,
) {
    var selectedSaleId by remember(sales, initialSaleId) {
        mutableStateOf(initialSaleId ?: sales.firstOrNull()?.id.orEmpty())
    }
    var amount by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    val selected = sales.firstOrNull { it.id == selectedSaleId }
    val filtered by remember(sales, query) {
        derivedStateOf {
            sales.filter { sale ->
                matchesSearch(
                    "sale ${saleShortReference(sale.id)} ${sale.id} ${sale.balanceDue} ${sale.totalAmount}",
                    query,
                )
            }
        }
    }
    val sheetState = androidx.compose.material3.rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        confirmValueChange = { !submitting || it != SheetValue.Hidden },
    )
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    GlassModalBottomSheet(
        onDismissRequest = { if (!submitting) onDismiss() },
        sheetState = sheetState,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = LocalConfiguration.current.screenHeightDp.dp * 0.7f)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SheetHeader(
                title = "Record repayment",
                onClose = {
                    if (!submitting) scope.launch {
                        sheetState.hide()
                        onDismiss()
                    }
                },
            )
            Text(
                "Choose the sale receiving this repayment.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
            if (sales.size >= 8) {
                ExpressiveSearchField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "Search sales",
                    modifier = Modifier.padding(horizontal = 16.dp),
                    onSearch = { keyboard?.hide() },
                )
            }
            if (filtered.isEmpty()) {
                Text(
                    "No match.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                )
            } else {
                LazyColumn(Modifier.weight(1f, fill = false)) {
                    itemsIndexed(filtered, key = { _, sale -> sale.id }) { index, sale ->
                        SheetSelectRow(
                            label = "Sale ${saleShortReference(sale.id)}",
                            sublabel = "${formatNaira(sale.balanceDue)} owed · ${formatNaira(sale.totalAmount)} total",
                            selected = sale.id == selectedSaleId,
                            onClick = { selectedSaleId = sale.id },
                        )
                        if (index < filtered.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                            )
                        }
                    }
                }
            }
            OutlinedTextField(
                amount,
                { value -> amount = value.filter { it.isDigit() || it == '.' } },
                Modifier.fillMaxWidth().padding(horizontal = 16.dp).keyboardScrollIntoView(),
                label = { Text("Amount (₦)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                supportingText = {
                    Text(
                        selected?.let { "Up to ${formatNaira(it.balanceDue)} outstanding" } ?: "Select a sale",
                    )
                },
            )
            error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 20.dp))
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TextButton(
                    onClick = {
                        if (!submitting) scope.launch {
                            sheetState.hide()
                            onDismiss()
                        }
                    },
                    enabled = !submitting,
                    modifier = Modifier.weight(1f),
                ) { Text("Cancel") }
                Button(
                    onClick = {
                        selected?.let { onConfirm(it.id, amount) }
                        keyboard?.hide()
                    },
                    enabled = !submitting && selected != null && amount.isNotBlank() && (amount.toBigDecimalOrNull() ?: BigDecimal.ZERO) > BigDecimal.ZERO,
                    modifier = Modifier.weight(1f),
                ) {
                    if (submitting) ExpressiveLoadingIndicator(Modifier.height(18.dp)) else Text("Save repayment")
                }
            }
        }
    }
}
