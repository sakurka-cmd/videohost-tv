package com.videohost.tv.ui.screens.login

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.videohost.tv.R
import com.videohost.tv.data.api.LoginRequest
import com.videohost.tv.data.api.VideoHostRepository
import com.videohost.tv.ui.theme.UTubeColors
import kotlinx.coroutines.launch

@Composable
fun LoginScreen(
    repo: VideoHostRepository,
    onLoggedIn: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val serverUrl by repo.serverUrlFlow.collectAsState(initial = "")
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }
    val usernameFocus = remember { FocusRequester() }
    val passwordFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        try { usernameFocus.requestFocus() } catch (_: Exception) {}
    }

    fun submit() {
        if (loading) return
        if (username.isBlank() || password.isBlank()) {
            error = context.getString(R.string.login_fill_fields)
            return
        }
        error = null
        status = null
        loading = true
        keyboard?.hide()
        scope.launch {
            try {
                val api = repo.getApi()
                api.login(LoginRequest(username.trim(), password))
                loading = false
                onLoggedIn()
            } catch (e: Exception) {
                loading = false
                error = when (e) {
                    is retrofit2.HttpException -> when (e.code()) {
                        401 -> context.getString(R.string.login_invalid_credentials)
                        403 -> context.getString(R.string.login_pending)
                        429 -> context.getString(R.string.login_pending)
                        500 -> context.getString(R.string.login_server_error)
                        else -> context.getString(R.string.login_http_error, e.code())
                    }
                    is java.net.ConnectException -> context.getString(R.string.login_connect_failed)
                    is java.net.SocketTimeoutException -> context.getString(R.string.login_timeout)
                    is java.net.UnknownHostException -> context.getString(R.string.login_unknown_host)
                    else -> context.getString(R.string.login_error_generic, e.message ?: "—")
                }
            }
        }
    }

    fun checkConnection() {
        if (checking) return
        checking = true
        status = context.getString(R.string.login_checking)
        scope.launch {
            try {
                val health = repo.getApi().health()
                status = if (health.status == "healthy") {
                    context.getString(R.string.login_server_ok)
                } else {
                    context.getString(R.string.login_server_status, health.status)
                }
            } catch (e: Exception) {
                status = context.getString(R.string.login_server_unreachable, e.message ?: "—")
            } finally {
                checking = false
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(UTubeColors.Background)
            .padding(horizontal = 48.dp, vertical = 32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                AsyncImage(
                    model = R.mipmap.ic_launcher,
                    contentDescription = stringResource(R.string.app_name),
                    modifier = Modifier.size(64.dp),
                )
                Text(
                    stringResource(R.string.app_name),
                    color = UTubeColors.TextPrimary,
                    fontSize = 40.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                stringResource(R.string.login_title),
                color = UTubeColors.TextSecondary,
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                text = if (serverUrl.isBlank()) {
                    stringResource(R.string.login_server_not_set)
                } else {
                    stringResource(R.string.login_server_label, serverUrl)
                },
                color = UTubeColors.TextMuted,
                style = MaterialTheme.typography.labelSmall,
            )

            Spacer(Modifier.height(8.dp))

            OutlinedTextField(
                value = username,
                onValueChange = { username = it },
                label = { Text(stringResource(R.string.login_username)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Next,
                ),
                keyboardActions = KeyboardActions(
                    onNext = { try { passwordFocus.requestFocus() } catch (_: Exception) {} },
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(usernameFocus),
                colors = loginTextFieldColors(),
            )

            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text(stringResource(R.string.login_password)) },
                singleLine = true,
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        try { passwordFocus.requestFocus() } catch (_: Exception) {}
                        submit()
                    },
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(passwordFocus),
                colors = loginTextFieldColors(),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                Button(
                    onClick = { showPassword = !showPassword },
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (showPassword) UTubeColors.BrandRed else UTubeColors.SurfaceVariant,
                        contentColor = UTubeColors.TextPrimary,
                    ),
                    modifier = Modifier.height(40.dp),
                ) {
                    Text(
                        stringResource(R.string.login_show_password) + if (showPassword) " ✓" else "",
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }

            error?.let {
                Text(
                    it,
                    color = UTubeColors.ErrorRed,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            status?.let {
                Text(
                    it,
                    color = UTubeColors.TextSecondary,
                    style = MaterialTheme.typography.labelMedium,
                )
            }

            Button(
                onClick = { submit() },
                enabled = !loading,
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = UTubeColors.BrandRed,
                    contentColor = Color.White,
                    disabledContainerColor = UTubeColors.BrandRed.copy(alpha = 0.5f),
                    disabledContentColor = Color.White.copy(alpha = 0.7f),
                ),
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                if (loading) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.size(10.dp))
                    Text(stringResource(R.string.login_submitting), style = MaterialTheme.typography.labelLarge)
                } else {
                    Text(stringResource(R.string.login_submit), style = MaterialTheme.typography.labelLarge)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Button(
                    onClick = onOpenSettings,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = UTubeColors.SurfaceVariant,
                        contentColor = UTubeColors.TextPrimary,
                    ),
                    modifier = Modifier.weight(1f).height(46.dp),
                ) {
                    Text(stringResource(R.string.login_settings_server), style = MaterialTheme.typography.labelMedium)
                }
                Button(
                    onClick = { checkConnection() },
                    enabled = !checking,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = UTubeColors.SurfaceVariant,
                        contentColor = UTubeColors.TextPrimary,
                    ),
                    modifier = Modifier.weight(1f).height(46.dp),
                ) {
                    Text(
                        if (checking) stringResource(R.string.login_checking) else stringResource(R.string.login_check_connection),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }
    }
}

@Composable
private fun loginTextFieldColors() = TextFieldDefaults.colors(
    focusedContainerColor = UTubeColors.SurfaceVariant,
    unfocusedContainerColor = UTubeColors.SurfaceVariant,
    focusedTextColor = UTubeColors.TextPrimary,
    unfocusedTextColor = UTubeColors.TextPrimary,
    focusedLabelColor = UTubeColors.TextPrimary,
    unfocusedLabelColor = UTubeColors.TextSecondary,
    cursorColor = UTubeColors.TextPrimary,
)
