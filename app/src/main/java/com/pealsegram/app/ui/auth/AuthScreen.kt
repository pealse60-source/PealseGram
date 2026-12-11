package com.pealsegram.app.ui.auth

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pealsegram.app.data.telegram.AuthState
import com.pealsegram.app.ui.theme.PealTeal
import com.pealsegram.app.ui.theme.PealTealDeep

@Composable
fun AuthScreen(
    viewModel: AuthViewModel,
    onAuthorized: () -> Unit
) {
    val state by viewModel.authState.collectAsStateWithLifecycle()
    val ui by viewModel.ui.collectAsStateWithLifecycle()

    LaunchedEffect(state) {
        if (state is AuthState.Ready || state is AuthState.LoggedOut) {
            if (state is AuthState.Ready) onAuthorized()
        }
    }

    val step = when (state) {
        is AuthState.Ready -> AuthStep.READY
        is AuthState.WaitingCode -> AuthStep.CODE
        is AuthState.WaitingPassword -> AuthStep.PASSWORD
        is AuthState.WaitingPhone -> AuthStep.PHONE
        AuthState.Idle -> AuthStep.LOADING
        is AuthState.LoggedOut -> AuthStep.PHONE
    }

    val remoteError = when (val current = state) {
        is AuthState.WaitingPhone -> current.error
        is AuthState.WaitingCode -> current.error
        is AuthState.WaitingPassword -> current.error
        is AuthState.LoggedOut -> current.reason
        else -> null
    }
    val flood = when (val current = state) {
        is AuthState.WaitingPhone -> current.floodWaitSeconds
        is AuthState.WaitingCode -> current.floodWaitSeconds
        else -> 0
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        MaterialTheme.colorScheme.background
                    )
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(24.dp))
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .background(
                        brush = Brush.linearGradient(listOf(PealTeal, PealTealDeep)),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(42.dp)
                )
            }
            Spacer(Modifier.height(18.dp))
            Text(
                text = "PealseGram",
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "Приватный мессенджер, который принадлежит вам",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 6.dp, bottom = 28.dp)
            )

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
            ) {
                Column(Modifier.padding(22.dp)) {
                    AnimatedContent(
                        targetState = step,
                        transitionSpec = {
                            (fadeIn(tween(240)) +
                                slideInVertically(tween(240)) { height -> height / 10 })
                                .togetherWith(fadeOut(tween(140)))
                        },
                        label = "auth-step"
                    ) { currentStep ->
                        when (currentStep) {
                            AuthStep.LOADING -> LoadingBody("Подключаемся к Telegram…")
                            AuthStep.PHONE -> PhoneBody(
                                ui = ui,
                                error = remoteError ?: ui.error,
                                flood = flood,
                                onPhoneChange = viewModel::onPhoneChange,
                                onSubmit = viewModel::submitPhone,
                                onRetry = viewModel::retryConnection,
                                onDemo = viewModel::enterDemoMode
                            )
                            AuthStep.CODE -> CodeBody(
                                ui = ui,
                                phone = (state as? AuthState.WaitingCode)?.phone
                                    ?: ui.phone,
                                codeLength = (state as? AuthState.WaitingCode)?.codeLength ?: 5,
                                error = remoteError ?: ui.error,
                                flood = flood,
                                onCodeChange = viewModel::onCodeChange,
                                onSubmit = viewModel::submitCode,
                                onResend = viewModel::submitPhone,
                                onChangeNumber = viewModel::changeNumber
                            )
                            AuthStep.PASSWORD -> PasswordBody(
                                ui = ui,
                                hint = (state as? AuthState.WaitingPassword)?.hint,
                                error = remoteError ?: ui.error,
                                onPasswordChange = viewModel::onPasswordChange,
                                onSubmit = viewModel::submitPassword,
                                onChangeNumber = viewModel::changeNumber
                            )
                            AuthStep.READY -> LoadingBody("Готово")
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            var apiExpanded by remember { mutableStateOf(false) }
            TextButton(onClick = { apiExpanded = !apiExpanded }) {
                Text(
                    if (apiExpanded) "Скрыть API-доступ" else "API-доступ Telegram",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            AnimatedContent(
                targetState = apiExpanded,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                label = "auth-api"
            ) { expanded ->
                if (expanded) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                        )
                    ) {
                        Column(Modifier.padding(18.dp)) {
                            Text(
                                "TDLib требует api_id и api_hash с my.telegram.org. " +
                                    "Без них подключение к Telegram невозможно.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(
                                value = ui.apiId,
                                onValueChange = viewModel::onApiIdChange,
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("api_id") },
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Number
                                ),
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = ui.apiHash,
                                onValueChange = viewModel::onApiHashChange,
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("api_hash") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp)
                            )
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = viewModel::saveApiConfig,
                                enabled = ui.apiId.isNotBlank() && ui.apiHash.isNotBlank() &&
                                    !ui.isLoading,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp)
                            ) { Text("Сохранить и подключиться") }
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            Text(
                text = "Продолжая, вы принимаете условия использования и политику конфиденциальности.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

private enum class AuthStep { LOADING, PHONE, CODE, PASSWORD, READY }

@Composable
private fun PhoneBody(
    ui: AuthUiState,
    error: String?,
    flood: Int,
    onPhoneChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onRetry: () -> Unit,
    onDemo: () -> Unit
) {
    Text("Ваш номер", style = MaterialTheme.typography.titleLarge)
    Text(
        "Мы отправим код подтверждения в Telegram.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 4.dp, bottom = 18.dp)
    )
    OutlinedTextField(
        value = ui.phone,
        onValueChange = onPhoneChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text("Номер телефона") },
        placeholder = { Text("+7 999 123-45-67") },
        leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        isError = error != null
    )
    // The error is laid out in the normal flow right below the field. It used
    // to be overlaid with absolute positioning, which made it collide with the
    // subtitle when the keyboard resized the card.
    if (error != null) {
        AuthErrorCard(
            message = error,
            onRetry = onRetry,
            retryEnabled = !ui.isLoading
        )
    }
    FloodWaitHint(flood)
    Spacer(Modifier.height(16.dp))
    PrimaryButton(
        text = "Продолжить",
        loading = ui.isLoading,
        enabled = ui.phone.count(Char::isDigit) >= 8,
        onClick = onSubmit
    )
    TextButton(
        onClick = onDemo,
        enabled = !ui.isLoading,
        modifier = Modifier.padding(top = 6.dp)
    ) {
        Text("Посмотреть демо-режим с фейковыми чатами")
    }
}

@Composable
private fun AuthErrorCard(
    message: String,
    onRetry: () -> Unit,
    retryEnabled: Boolean
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.9f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier
                        .padding(top = 1.dp)
                        .size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.weight(1f)
                )
            }
            TextButton(
                onClick = onRetry,
                enabled = retryEnabled,
                modifier = Modifier.padding(top = 4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text("Повторить подключение")
            }
        }
    }
}

@Composable
private fun CodeBody(
    ui: AuthUiState,
    phone: String,
    codeLength: Int,
    error: String?,
    flood: Int,
    onCodeChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onResend: () -> Unit,
    onChangeNumber: () -> Unit
) {
    Text("Введите код", style = MaterialTheme.typography.titleLarge)
    Text(
        text = "Код отправлен на $phone",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 4.dp, bottom = 18.dp)
    )
    OutlinedTextField(
        value = ui.code,
        onValueChange = onCodeChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text("Код из Telegram") },
        placeholder = { Text("•".repeat(codeLength.coerceIn(4, 8))) },
        leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        isError = error != null,
        supportingText = if (error != null) {
            {
                Text(
                    text = error,
                    color = Color.Red,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        } else {
            null
        }
    )
    FloodWaitHint(flood)
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        TextButton(onClick = onChangeNumber) { Text("Изменить номер") }
        TextButton(onClick = onResend, enabled = !ui.isLoading) { Text("Отправить ещё раз") }
    }
    PrimaryButton(
        text = "Подтвердить",
        loading = ui.isLoading,
        enabled = ui.code.length >= codeLength.coerceIn(4, 8),
        onClick = onSubmit
    )
}

@Composable
private fun PasswordBody(
    ui: AuthUiState,
    hint: String?,
    error: String?,
    onPasswordChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onChangeNumber: () -> Unit
) {
    var visible by remember { mutableStateOf(false) }
    Text("Двухэтапная проверка", style = MaterialTheme.typography.titleLarge)
    Text(
        text = hint ?: "Введите пароль, который вы установили в Telegram.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 4.dp, bottom = 18.dp)
    )
    OutlinedTextField(
        value = ui.password,
        onValueChange = onPasswordChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text("Пароль") },
        leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
        trailingIcon = {
            IconButton(onClick = { visible = !visible }) {
                Icon(
                    if (visible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    contentDescription = null
                )
            }
        },
        visualTransformation = if (visible) VisualTransformation.None
        else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        isError = error != null,
        supportingText = if (error != null) {
            {
                Text(
                    text = error,
                    color = Color.Red,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        } else {
            null
        }
    )
    Spacer(Modifier.height(16.dp))
    PrimaryButton(
        text = "Войти",
        loading = ui.isLoading,
        enabled = ui.password.length >= 4,
        onClick = onSubmit
    )
    TextButton(onClick = onChangeNumber) {
        Text("Вернуться к номеру")
    }
}

@Composable
private fun FloodWaitHint(flood: Int) {
    if (flood <= 0) return
    Text(
        text = "Повторите попытку через $flood с.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.tertiary,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
    )
}

@Composable
private fun PrimaryButton(
    text: String,
    loading: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        modifier = Modifier.fillMaxWidth().height(54.dp),
        shape = RoundedCornerShape(16.dp)
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = MaterialTheme.colorScheme.onPrimary,
                strokeWidth = 2.dp
            )
            Spacer(Modifier.width(10.dp))
        }
        Text(text, style = MaterialTheme.typography.titleMedium)
        if (!loading) {
            Spacer(Modifier.width(8.dp))
            Icon(Icons.Rounded.ArrowForward, contentDescription = null)
        }
    }
}

@Composable
private fun LoadingBody(message: String) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(14.dp))
        Text(message, style = MaterialTheme.typography.bodyMedium)
    }
}
