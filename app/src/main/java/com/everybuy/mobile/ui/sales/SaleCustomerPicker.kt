package com.everybuy.mobile.ui.sales

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.everybuy.mobile.core.util.formatNaira
import com.everybuy.mobile.data.CustomerListItemDto
import com.everybuy.mobile.ui.components.EverybuyDropdownField
import com.everybuy.mobile.ui.components.SheetSelectOption
import com.everybuy.mobile.ui.theme.LocalWarningColor

@Composable
fun SaleCustomerPicker(
    customers: List<CustomerListItemDto>,
    selectedCustomerId: String?,
    onSelect: (String?) -> Unit,
    onNewCustomer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val selectedCustomer = customers.firstOrNull { it.id == selectedCustomerId }
    val selectedBalance = selectedCustomer?.let { customerBalanceLine(it) }
    val options = mutableListOf<SheetSelectOption<String>>()
    options += SheetSelectOption(
        key = "walk-in",
        value = null,
        label = "Walk-in customer",
        sublabel = "Paid in full, no customer attached.",
    )
    customers.forEach { customer ->
        val balance = customerBalanceLine(customer)
        options += SheetSelectOption(
            key = customer.id,
            value = customer.id,
            label = customer.name,
            sublabel = balance?.text,
            leadingContent = { CustomerAvatar(customer.name) },
            sublabelColor = balance?.color,
        )
    }
    val supportingText = when {
        selectedCustomer == null && selectedCustomerId == null -> "Full payment"
        else -> selectedBalance?.text
    }
    val supportingTextColor = when {
        selectedCustomer == null && selectedCustomerId == null -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> selectedBalance?.color
    }
    EverybuyDropdownField(
        label = "Customer",
        placeholder = if (selectedCustomerId == null) "Walk-in customer" else "Customer added",
        options = options,
        selected = selectedCustomerId,
        onSelect = onSelect,
        modifier = modifier,
        searchable = true,
        searchPlaceholder = "Search customers",
        emptyMessage = "No match. Add them as a new customer.",
        supportingText = supportingText,
        supportingTextColor = supportingTextColor,
        footerActionLabel = "New customer",
        onFooterAction = onNewCustomer,
    )
}

@Composable
private fun CustomerAvatar(name: String) {
    Surface(
        modifier = Modifier.size(38.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                customerInitials(name),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

private data class CustomerBalanceLine(val text: String, val color: Color)

@Composable
private fun customerBalanceLine(customer: CustomerListItemDto): CustomerBalanceLine? {
    val balance = customer.balance.toBigDecimalOrNull() ?: return null
    return if (balance > java.math.BigDecimal.ZERO) {
        CustomerBalanceLine("Owes ${formatNaira(customer.balance)}", LocalWarningColor.current)
    } else {
        CustomerBalanceLine("No balance", MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun customerInitials(name: String): String = name
    .trim()
    .split(Regex("\\s+"))
    .filter(String::isNotBlank)
    .take(2)
    .mapNotNull { it.firstOrNull()?.uppercaseChar() }
    .joinToString("")
