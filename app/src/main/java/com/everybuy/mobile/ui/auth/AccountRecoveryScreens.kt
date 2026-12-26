package com.everybuy.mobile.ui.auth

import com.everybuy.mobile.ui.components.keyboardScrollIntoView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import com.everybuy.mobile.ui.components.ExpressiveLoadingIndicator
import com.everybuy.mobile.ui.components.SkeletonBox
import com.everybuy.mobile.ui.components.SkeletonGroup
import com.everybuy.mobile.ui.components.SkeletonLine
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.everybuy.mobile.ui.components.VerticalSpacer

@Composable
fun ForgotPasswordScreen(onBack: () -> Unit, viewModel: ForgotPasswordViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsState()
    val colors = MaterialTheme.colorScheme
    val focusManager = LocalFocusManager.current
    AuthScreenLayout {
        AuthBrandHeader()
        VerticalSpacer(24.dp)
        AuthFormCard {
            Text("Reset your password", style = MaterialTheme.typography.titleLargeEmphasized)
            Text(
                "Enter the email address on your Everybuy account and we will send a reset link. The link expires after one hour.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
            val sentTo = state.sentTo
            if (sentTo != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = colors.surfaceContainerHigh,
                    border = BorderStroke(1.dp, colors.outlineVariant),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = colors.primary,
                        )
                        Text(
                            "If an account exists for $sentTo, a reset link is on its way. Check the inbox and spam folder.",
                            modifier = Modifier
                                .weight(1f)
                                .semantics { liveRegion = LiveRegionMode.Polite },
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurface,
                        )
                    }
                }
                Button(
                    onClick = { viewModel.reset() },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        disabledContainerColor = colors.surfaceContainerHigh,
                        disabledContentColor = colors.onSurfaceVariant,
                    ),
                ) { Text("Use a different email") }
            } else {
                OutlinedTextField(
                    value = state.email,
                    onValueChange = viewModel::setEmail,
                    modifier = Modifier.fillMaxWidth().keyboardScrollIntoView(),
                    label = { Text("Email address") },
                    singleLine = true,
                    enabled = !state.sending,
                    isError = state.error != null,
                    shape = MaterialTheme.shapes.large,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            focusManager.clearFocus()
                            viewModel.submit()
                        },
                    ),
                )
                state.error?.let {
                    Text(
                        it,
                        color = colors.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                Button(
                    onClick = { viewModel.submit() },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !state.sending && state.email.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        disabledContainerColor = colors.surfaceContainerHigh,
                        disabledContentColor = colors.onSurfaceVariant,
                    ),
                ) {
                    if (state.sending) ExpressiveLoadingIndicator(Modifier.height(20.dp)) else Text("Send reset link")
                }
            }
            TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Back to sign in") }
        }
    }
}

@Composable
fun ResetPasswordScreen(
    token: String?,
    linkError: String?,
    onBackToSignIn: () -> Unit,
    viewModel: ResetPasswordViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val invalidLink = token.isNullOrBlank() || linkError != null
    val colors = MaterialTheme.colorScheme
    val confirmationFocusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    AuthScreenLayout {
        AuthBrandHeader()
        VerticalSpacer(24.dp)
        AuthFormCard {
            when {
                state.done -> {
                    Text("Password updated", style = MaterialTheme.typography.titleLargeEmphasized)
                    Text(
                        "Sign in with your new password. Other sessions were signed out.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                    Button(onClick = onBackToSignIn, modifier = Modifier.fillMaxWidth()) {
                        Text("Back to sign in")
                    }
                }
                invalidLink -> {
                    Text("Reset link not valid", style = MaterialTheme.typography.titleLargeEmphasized)
                    Text(
                        if (linkError == "INVALID_TOKEN") "This reset link is invalid or has expired."
                        else "This page needs a reset token from the email link.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                    )
                    Text(
                        "Reset links expire after one hour and can be used once.",
                        color = colors.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Button(onClick = onBackToSignIn, modifier = Modifier.fillMaxWidth()) {
                        Text("Request a new link")
                    }
                    TextButton(onClick = onBackToSignIn, modifier = Modifier.fillMaxWidth()) {
                        Text("Back to sign in")
                    }
                }
                else -> {
                    Text("Choose a new password", style = MaterialTheme.typography.titleLargeEmphasized)
                    Text(
                        "Use between $PASSWORD_MIN and $PASSWORD_MAX characters.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = state.password,
                        onValueChange = viewModel::setPassword,
                        modifier = Modifier
                            .fillMaxWidth()
                            .keyboardScrollIntoView(),
                        label = { Text("New password") },
                        singleLine = true,
                        enabled = !state.saving,
                        isError = state.error != null,
                        shape = MaterialTheme.shapes.large,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next),
                        keyboardActions = KeyboardActions(onNext = { confirmationFocusRequester.requestFocus() }),
                    )
                    OutlinedTextField(
                        value = state.confirmation,
                        onValueChange = viewModel::setConfirmation,
                        modifier = Modifier
                            .fillMaxWidth()
                            .keyboardScrollIntoView()
                            .focusRequester(confirmationFocusRequester),
                        label = { Text("Confirm new password") },
                        singleLine = true,
                        enabled = !state.saving,
                        isError = state.error != null,
                        shape = MaterialTheme.shapes.large,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                focusManager.clearFocus()
                                token?.let(viewModel::submit)
                            },
                        ),
                    )
                    state.error?.let {
                        Text(
                            it,
                            color = colors.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                    Button(
                        onClick = {
                            focusManager.clearFocus()
                            token?.let(viewModel::submit)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !state.saving && state.password.isNotBlank() && state.confirmation.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(
                            disabledContainerColor = colors.surfaceContainerHigh,
                            disabledContentColor = colors.onSurfaceVariant,
                        ),
                    ) {
                        if (state.saving) ExpressiveLoadingIndicator(Modifier.height(20.dp)) else Text("Update password")
                    }
                    TextButton(onClick = onBackToSignIn, modifier = Modifier.fillMaxWidth()) {
                        Text("Back to sign in")
                    }
                }
            }
        }
    }
}

@Composable fun InviteAcceptScreen(token: String?, onDone: () -> Unit, viewModel: InviteAcceptViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsState()
    LaunchedEffect(token) { token?.takeIf { it.isNotBlank() }?.let(viewModel::load) }
    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.Center) {
        if (token.isNullOrBlank()) {
            Text("Invitation not available", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            Text(
                "This invitation link is missing its token. Open the full link from your invitation email, or ask an owner for a new invitation.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
            Button(onClick = onDone, modifier = Modifier.fillMaxWidth().padding(top = 20.dp)) { Text("Back to sign in") }
            return@Column
        }
        when (val current = state) {
            InviteAcceptState.Loading -> SkeletonGroup(Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SkeletonLine(width = 232.dp, height = 24.dp)
                    SkeletonLine(height = 14.dp)
                    SkeletonLine(width = 268.dp, height = 14.dp)
                    SkeletonBox(
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp).height(48.dp),
                        shape = MaterialTheme.shapes.extraLarge,
                    )
                }
            }
            is InviteAcceptState.Invalid -> {
                Text("Invitation not available", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                Text(current.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
                Button(onClick = onDone, modifier = Modifier.fillMaxWidth().padding(top = 20.dp)) { Text("Back to sign in") }
            }
            is InviteAcceptState.Failed -> {
                Text("Could not load invitation", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                Text(current.message, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp))
                Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { viewModel.retry() }) { Text("Retry") }
                    TextButton(onClick = onDone) { Text("Back to sign in") }
                }
            }
            is InviteAcceptState.Done -> {
                Text("Welcome to Everybuy", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                Text("Your staff account for ${current.email} is ready. Sign in with the password you just chose.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
                Button(onClick = onDone, modifier = Modifier.fillMaxWidth().padding(top = 20.dp)) { Text("Back to sign in") }
            }
            is InviteAcceptState.Ready -> {
                Text("Join Everybuy", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    "${current.preview.name.ifBlank { "You" }} (${current.preview.email}) were invited to join the shop as staff.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(
                    current.password,
                    viewModel::setPassword,
                    Modifier.fillMaxWidth().keyboardScrollIntoView(),
                    label = { Text("Choose a password") },
                    supportingText = { Text("$PASSWORD_MIN–$PASSWORD_MAX characters") },
                    singleLine = true,
                    enabled = !current.accepting,
                    visualTransformation = PasswordVisualTransformation(),
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    current.confirmation,
                    viewModel::setConfirmation,
                    Modifier.fillMaxWidth().keyboardScrollIntoView(),
                    label = { Text("Confirm password") },
                    singleLine = true,
                    enabled = !current.accepting,
                    visualTransformation = PasswordVisualTransformation(),
                )
                current.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp)) }
                Button(
                    onClick = { token?.let(viewModel::accept) },
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                    enabled = !current.accepting && current.password.isNotBlank() && current.confirmation.isNotBlank(),
                ) {
                    if (current.accepting) ExpressiveLoadingIndicator(Modifier.height(20.dp)) else Text("Create account")
                }
                TextButton(onClick = onDone, modifier = Modifier.padding(top = 4.dp)) { Text("Back to sign in") }
            }
        }
    }
}
