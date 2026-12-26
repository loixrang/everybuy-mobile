package com.everybuy.mobile.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.everybuy.mobile.R
import com.everybuy.mobile.data.ShopSettingsDto
import com.everybuy.mobile.data.UpdateShopSettingsInput
import com.everybuy.mobile.ui.auth.AppFont
import com.everybuy.mobile.ui.auth.AppTheme
import com.everybuy.mobile.ui.components.ConnectedButtonGroup
import com.everybuy.mobile.ui.components.ErrorPane
import com.everybuy.mobile.ui.components.EverybuyScreen
import com.everybuy.mobile.ui.components.ExpressiveSearchField
import com.everybuy.mobile.ui.components.RefreshOnResume
import com.everybuy.mobile.ui.components.SkeletonCardBlock
import com.everybuy.mobile.ui.components.SkeletonGroup
import com.everybuy.mobile.ui.components.SkeletonSectionHeader
import com.everybuy.mobile.ui.components.TonalCard
import com.everybuy.mobile.ui.components.keyboardScrollIntoView
import com.everybuy.mobile.ui.components.listBottomPadding
import com.everybuy.mobile.updater.UpdateChannel
import com.everybuy.mobile.updater.UpdaterUiState

private data class SettingsDestination(
    val route: String,
    val title: String,
    val subtitle: String,
    val keywords: String,
    val icon: ImageVector,
    val accent: Long,
    val detail: String,
)

private val SettingsDestinations = listOf(
    SettingsDestination("profile", "Profile", "Account details, edit & sign out", "name email role edit sign out logout", Icons.Rounded.Person, 0xFF526F9B, "profile"),
    SettingsDestination("appearance", "Appearance", "Theme and font preferences", "theme system light dark amoled font poppins", Icons.Rounded.Palette, 0xFF7B5A9B, "appearance"),
    SettingsDestination("updates", "App updates", "Version, channel and release notes", "installed version update channel stable dev release notes check updates", Icons.Rounded.SystemUpdate, 0xFF4D7D75, "updates"),
    SettingsDestination("shop", "Shop details", "Business information and receipts", "business shop name address phone currency timezone receipt footer", Icons.Rounded.Storefront, 0xFF9A684F, "shop"),
    SettingsDestination("team", "Team", "Roles, access and pending invitations", "roles access invitations", Icons.Rounded.Group, 0xFF547A69, "team"),
    SettingsDestination("catalog", "Categories & brands", "Organise products used in inventory", "categories brands products inventory", Icons.Rounded.Category, 0xFF846A4B, "catalog"),
    SettingsDestination("suppliers", "Suppliers", "Contacts used when receiving stock", "supplier contacts receiving stock", Icons.Rounded.LocalShipping, 0xFF527B83, "suppliers"),
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsScreen(
    userName: String,
    userEmail: String,
    role: String,
    theme: AppTheme,
    onThemeChange: (AppTheme) -> Unit,
    amoledDarkMode: Boolean,
    onAmoledDarkModeChange: (Boolean) -> Unit,
    font: AppFont,
    onFontChange: (AppFont) -> Unit,
    isOwner: Boolean,
    onOpenProfile: () -> Unit,
    onOpenAppearance: () -> Unit,
    onOpenUpdates: () -> Unit,
    onOpenShop: () -> Unit,
    onOpenTeam: () -> Unit,
    onOpenCatalog: () -> Unit,
    onOpenSuppliers: () -> Unit,
    onSignOut: () -> Unit,
    onSessionExpired: () -> Unit,
    destination: String = "hub",
    updateState: UpdaterUiState? = null,
    onUpdateChannelChange: (UpdateChannel) -> Unit = {},
    onCheckForUpdates: () -> Unit = {},
    onViewUpdate: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val refreshing by viewModel.refreshing.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    var displayName by rememberSaveable(userName) { mutableStateOf(userName) }
    var pendingName by remember { mutableStateOf<String?>(null) }
    var showNameDialog by rememberSaveable { mutableStateOf(false) }
    var showShopDialog by rememberSaveable { mutableStateOf(false) }
    RefreshOnResume { viewModel.refresh() }
    LaunchedEffect(state) { if (state is SettingsState.SessionExpired) onSessionExpired() }
    val ready = state as? SettingsState.Ready
    LaunchedEffect(ready?.profileSaved) {
        if (ready?.profileSaved == true) { pendingName?.let { displayName = it }; pendingName = null; showNameDialog = false }
    }
    LaunchedEffect(ready?.shopSaved) { if (ready?.shopSaved == true) showShopDialog = false }
    val themeLabels = AppTheme.entries.map { option -> when (option) {
        AppTheme.SYSTEM -> stringResource(R.string.theme_system)
        AppTheme.LIGHT -> stringResource(R.string.theme_light)
        AppTheme.DARK -> stringResource(R.string.theme_dark)
    } }
    val fontLabels = AppFont.entries.map { option -> if (option == AppFont.SYSTEM) stringResource(R.string.font_system) else stringResource(R.string.font_poppins) }

    val allDestinations = remember(isOwner) { if (isOwner) SettingsDestinations else SettingsDestinations.take(4) }
    val filtered = remember(query, allDestinations) {
        if (query.isBlank()) allDestinations else allDestinations.filter { "${it.title} ${it.subtitle} ${it.keywords}".contains(query.trim(), ignoreCase = true) }
    }
    EverybuyScreen(isRefreshing = refreshing) { padding ->
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().fillMaxHeight().widthIn(max = 840.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + listBottomPadding()),
                verticalArrangement = Arrangement.spacedBy(if (destination == "hub") 6.dp else 12.dp),
            ) {
                if (destination == "hub") {
                    item {
                        ExpressiveSearchField(value = query, onValueChange = { query = it }, placeholder = "Search settings", modifier = Modifier.padding(top = 4.dp))
                    }
                    if (filtered.isEmpty()) item {
                        Text("No settings found", modifier = Modifier.fillMaxWidth().padding(vertical = 30.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                    } else items(filtered, key = { it.route }) { row ->
                        val index = filtered.indexOf(row)
                        SettingsHubRow(row, index == 0, index == filtered.lastIndex, onClick = {
                            when (row.detail) {
                                "profile" -> onOpenProfile(); "appearance" -> onOpenAppearance(); "updates" -> onOpenUpdates(); "shop" -> onOpenShop()
                                "team" -> onOpenTeam(); "catalog" -> onOpenCatalog(); "suppliers" -> onOpenSuppliers()
                            }
                        })
                    }
                } else when (destination) {
                    "profile" -> {
                        item { SectionSurface {
                            SettingsCardHeader(icon = Icons.Rounded.Person, title = "Account details")
                            HorizontalDivider()
                            LabeledValue(stringResource(R.string.settings_name), displayName.ifBlank { "—" })
                            LabeledValue(stringResource(R.string.settings_email), userEmail)
                            LabeledValue(stringResource(R.string.settings_role), role)
                            FilledTonalButton(onClick = { viewModel.clearProfileFeedback(); showNameDialog = true }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.settings_edit_name)) }
                            Button(onClick = onSignOut, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.errorContainer, contentColor = MaterialTheme.colorScheme.onErrorContainer)) {
                                Icon(Icons.AutoMirrored.Rounded.Logout, null); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.action_sign_out))
                            }
                            Text(stringResource(R.string.settings_sign_out_body), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } }
                        if (ready?.profileSaved == true) item { FeedbackCard("Your name was updated.", false, { viewModel.clearProfileFeedback() }) }
                        if (ready?.profileError != null) item { FeedbackCard(ready.profileError, true, { viewModel.clearProfileFeedback() }) }
                    }
                    "appearance" -> item { SectionSurface {
                        SettingsCardHeader(icon = Icons.Rounded.Palette, title = "Appearance", supporting = stringResource(R.string.settings_theme_body))
                        Text(stringResource(R.string.settings_theme_mode), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(stringResource(R.string.settings_theme_mode_body), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        ConnectedButtonGroup(options = AppTheme.entries.toList(), selected = theme, onSelect = onThemeChange, label = { themeLabels[it.ordinal] })
                        if (theme == AppTheme.DARK) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    stringResource(R.string.settings_amoled_dark_mode),
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Switch(checked = amoledDarkMode, onCheckedChange = onAmoledDarkModeChange)
                            }
                        }
                        HorizontalDivider()
                        SettingsCardHeader(icon = Icons.Rounded.TextFields, title = stringResource(R.string.settings_font), supporting = stringResource(R.string.settings_font_body))
                        ConnectedButtonGroup(options = AppFont.entries.toList(), selected = font, onSelect = onFontChange, label = { fontLabels[it.ordinal] })
                    } }
                    "updates" -> if (updateState != null) item { AppUpdatesCard(state = updateState, onChannelSelect = onUpdateChannelChange, onCheckNow = onCheckForUpdates, onViewUpdate = onViewUpdate) } else item { Text("Update information is unavailable.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    "shop" -> {
                        when (val current = state) {
                            SettingsState.Loading -> {
                                item { SkeletonGroup(Modifier.fillMaxWidth()) { Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { SkeletonSectionHeader(); SkeletonCardBlock(lines = 4) } } }
                                items(3, key = { "settings-detail-skeleton-$it" }) { SkeletonCardBlock(lines = 3) }
                            }
                            SettingsState.SessionExpired -> item { ErrorPane(stringResource(R.string.session_expired), null) }
                            is SettingsState.Failed -> item { ErrorPane(current.message, { viewModel.refresh() }) }
                            is SettingsState.Ready -> {
                                if (current.shopSaved) item { FeedbackCard("Shop details saved.", false, { viewModel.clearShopFeedback() }) }
                                current.shopError?.let { error -> item { FeedbackCard(error, true, { viewModel.clearShopFeedback() }) } }
                                item { SectionSurface {
                                    SettingsCardHeader(icon = Icons.Rounded.Storefront, title = "Shop information", supporting = if (current.shopMissing) stringResource(if (isOwner) R.string.settings_shop_body_owner else R.string.settings_shop_body_staff) else null)
                                    if (current.shopMissing) Text("Shop details are not available yet. Ask an administrator to set them up on the web app.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    current.shop?.let { shop ->
                                        listOf("Shop name" to shopValue(shop.name), "Address" to shopValue(shop.address), "Phone" to shopValue(shop.phone), "Currency" to shopValue(shop.currency), "Timezone" to shopValue(shop.timezone), "Receipt footer" to shopValue(shop.receiptFooter)).forEach { (label, value) -> LabeledValue(label, value) }
                                        if (isOwner) FilledTonalButton(onClick = { viewModel.clearShopFeedback(); showShopDialog = true }, enabled = !current.savingShop, modifier = Modifier.fillMaxWidth()) { Text("Edit shop details") }
                                    }
                                    if (!isOwner) Text(stringResource(R.string.settings_shop_body_staff), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                } }
                            }
                        }
                    }
                    else -> Unit
                }
            }
        }
    }
    if (showNameDialog && ready != null) NameDialog(currentName = displayName, saving = ready.savingProfile, error = ready.profileError,
        onDismiss = { if (!ready.savingProfile) { showNameDialog = false; viewModel.clearProfileFeedback() } },
        onConfirm = { name -> pendingName = name.trim(); viewModel.updateName(name) })
    val shop = ready?.shop
    if (showShopDialog && shop != null) ShopDialog(shop = shop, saving = ready.savingShop, error = ready.shopError,
        onDismiss = { if (!ready.savingShop) { showShopDialog = false; viewModel.clearShopFeedback() } },
        onConfirm = { input -> viewModel.saveShop(shop.id, input) })
}

@Composable
private fun SectionSurface(content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp), content = content)
    }
}

@Composable
private fun SettingsHubRow(item: SettingsDestination, first: Boolean, last: Boolean, onClick: () -> Unit) {
    val top = if (first) 25.dp else 12.dp
    val bottom = if (last) 25.dp else 12.dp
    val shape = RoundedCornerShape(topStart = top, topEnd = top, bottomEnd = bottom, bottomStart = bottom)
    val accent = Color(item.accent.toInt())
    val darkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.4f
    val iconTint = if (darkSurface) lerp(accent, Color.White, 0.58f) else accent
    val container = accent.copy(alpha = if (darkSurface) 0.22f else 0.14f)
    Surface(
        modifier = Modifier.fillMaxWidth().heightIn(min = 76.dp).clip(shape).clickable(onClick = onClick),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(Modifier.size(44.dp), shape = RoundedCornerShape(50), color = container, contentColor = iconTint) { Icon(item.icon, contentDescription = null, modifier = Modifier.padding(11.dp)) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(item.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun NameDialog(currentName: String, saving: Boolean, error: String?, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf(currentName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(stringResource(R.string.settings_name)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= PROFILE_NAME_MAX) name = it },
                    modifier = Modifier.fillMaxWidth().keyboardScrollIntoView(),
                    label = { Text(stringResource(R.string.settings_name)) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.large,
                )
                if (error != null) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(name) }, enabled = !saving && name.isNotBlank()) {
                if (saving) LoadingIndicator(modifier = Modifier.padding(2.dp)) else Text("Save name")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !saving) { Text("Cancel") } },
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ShopDialog(
    shop: ShopSettingsDto,
    saving: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onConfirm: (UpdateShopSettingsInput) -> Unit,
) {
    var name by remember(shop.id) { mutableStateOf(shop.name) }
    var address by remember(shop.id) { mutableStateOf(shop.address.orEmpty()) }
    var phone by remember(shop.id) { mutableStateOf(shop.phone.orEmpty()) }
    var currency by remember(shop.id) { mutableStateOf(shop.currency) }
    var timezone by remember(shop.id) { mutableStateOf(shop.timezone) }
    var receiptFooter by remember(shop.id) { mutableStateOf(shop.receiptFooter.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text("Edit shop details") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { if (it.length <= SHOP_NAME_MAX) name = it }, Modifier.fillMaxWidth().keyboardScrollIntoView(), label = { Text("Shop name") }, singleLine = true, shape = MaterialTheme.shapes.large)
                OutlinedTextField(address, { address = it }, Modifier.fillMaxWidth().keyboardScrollIntoView(), label = { Text("Address") }, minLines = 2, maxLines = 3, shape = MaterialTheme.shapes.large)
                OutlinedTextField(phone, { phone = it }, Modifier.fillMaxWidth().keyboardScrollIntoView(), label = { Text("Phone") }, singleLine = true, shape = MaterialTheme.shapes.large)
                OutlinedTextField(currency, { currency = it }, Modifier.fillMaxWidth().keyboardScrollIntoView(), label = { Text("Currency code") }, singleLine = true, shape = MaterialTheme.shapes.large)
                OutlinedTextField(timezone, { timezone = it }, Modifier.fillMaxWidth().keyboardScrollIntoView(), label = { Text("Timezone") }, singleLine = true, shape = MaterialTheme.shapes.large)
                OutlinedTextField(receiptFooter, { receiptFooter = it }, Modifier.fillMaxWidth().keyboardScrollIntoView(), label = { Text("Receipt footer") }, minLines = 2, maxLines = 4, shape = MaterialTheme.shapes.large)
                if (error != null) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        UpdateShopSettingsInput(
                            name = name,
                            address = address.trim().ifEmpty { null },
                            phone = phone.trim().ifEmpty { null },
                            currency = currency,
                            timezone = timezone,
                            receiptFooter = receiptFooter.trim().ifEmpty { null },
                        ),
                    )
                },
                enabled = !saving && name.isNotBlank() && currency.isNotBlank(),
            ) {
                if (saving) LoadingIndicator(modifier = Modifier.padding(2.dp)) else Text("Save shop")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !saving) { Text("Cancel") } },
    )
}
