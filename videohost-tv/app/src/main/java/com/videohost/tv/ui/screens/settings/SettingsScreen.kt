package com.videohost.tv.ui.screens.settings

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.videohost.tv.BuildConfig
import com.videohost.tv.R
import com.videohost.tv.data.api.VideoHostRepository
import com.videohost.tv.logging.AppLogger
import com.videohost.tv.ui.components.ConfirmDialog
import com.videohost.tv.ui.theme.UTubeColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun SettingsScreen(
    repo: VideoHostRepository,
    onDone: () -> Unit,
    onBack: () -> Unit,
    onLogout: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sessionCookie by repo.sessionCookieFlow.collectAsState(initial = "")
    var url by remember { mutableStateOf("") }
    var initialUrl by remember { mutableStateOf("") }
    var username by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    var autoplayNext by remember { mutableStateOf(true) }
    var hideWatched by remember { mutableStateOf(false) }
    var showUrlConfirm by remember { mutableStateOf(false) }
    var showClearLogsConfirm by remember { mutableStateOf(false) }
    var showLogoutConfirm by remember { mutableStateOf(false) }
    val urlFocus = remember { FocusRequester() }

    BackHandler(onBack = onBack)

    LaunchedEffect(Unit) {
        url = repo.serverUrlFlow.first()
        initialUrl = url
        autoplayNext = repo.getAutoplayNext()
        hideWatched = repo.getHideWatched()
        if (sessionCookie.isNotEmpty()) {
            try {
                username = repo.getApi().me().username
            } catch (_: Exception) {
            }
        }
        try { urlFocus.requestFocus() } catch (_: Exception) {}
    }

    fun saveUrl(cleaned: String) {
        error = null
        scope.launch {
            repo.setServerUrl(cleaned)
            onDone()
        }
    }

    fun submit() {
        val cleaned = url.trim().trimEnd('/')
        if (cleaned.isEmpty()) {
            error = context.getString(R.string.settings_url_empty)
            return
        }
        if (!cleaned.startsWith("http://") && !cleaned.startsWith("https://")) {
            error = context.getString(R.string.settings_url_scheme)
            return
        }
        error = null
        val changed = cleaned != initialUrl.trimEnd('/')
        if (changed && sessionCookie.isNotEmpty()) {
            showUrlConfirm = true
        } else {
            saveUrl(cleaned)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(UTubeColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 48.dp, vertical = 32.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = onBack,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = UTubeColors.SurfaceVariant,
                        contentColor = UTubeColors.TextPrimary,
                    ),
                    modifier = Modifier.height(44.dp),
                ) {
                    Text(stringResource(R.string.settings_back), style = MaterialTheme.typography.labelMedium)
                }
            }

            if (username != null) {
                Text(
                    stringResource(R.string.settings_session, username ?: ""),
                    color = UTubeColors.TextSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            OutlinedTextField(
                value = url,
                onValueChange = { url = it },
                label = { Text(stringResource(R.string.settings_server_url)) },
                placeholder = { Text(stringResource(R.string.settings_server_placeholder)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(urlFocus),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = UTubeColors.SurfaceVariant,
                    unfocusedContainerColor = UTubeColors.SurfaceVariant,
                    focusedTextColor = UTubeColors.TextPrimary,
                    unfocusedTextColor = UTubeColors.TextPrimary,
                    focusedLabelColor = UTubeColors.TextPrimary,
                    unfocusedLabelColor = UTubeColors.TextSecondary,
                    cursorColor = UTubeColors.TextPrimary,
                ),
            )

            SettingsToggleRow(
                label = stringResource(R.string.settings_autoplay),
                checked = autoplayNext,
                onCheckedChange = {
                    autoplayNext = it
                    scope.launch { repo.setAutoplayNext(it) }
                },
            )
            SettingsToggleRow(
                label = stringResource(R.string.settings_hide_watched),
                checked = hideWatched,
                onCheckedChange = {
                    hideWatched = it
                    scope.launch { repo.setHideWatched(it) }
                },
            )

            error?.let {
                Text(
                    it,
                    color = UTubeColors.ErrorRed,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            status?.let {
                Text(
                    it,
                    color = UTubeColors.TextSecondary,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Button(
                onClick = { submit() },
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = UTubeColors.BrandRed,
                    contentColor = Color.White,
                ),
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                Text(stringResource(R.string.action_save), style = MaterialTheme.typography.labelLarge)
            }

            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.settings_diagnostics),
                color = UTubeColors.TextSecondary,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.fillMaxWidth(),
            )

            Button(
                onClick = {
                    status = context.getString(R.string.settings_checking)
                    scope.launch {
                        try {
                            val health = repo.getApi().health()
                            status = if (health.status == "healthy") {
                                context.getString(R.string.settings_server_ok)
                            } else {
                                context.getString(R.string.settings_server_status, health.status)
                            }
                        } catch (e: Exception) {
                            status = context.getString(R.string.settings_server_unreachable, e.message ?: "—")
                        }
                    }
                },
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = UTubeColors.SurfaceVariant,
                    contentColor = UTubeColors.TextPrimary,
                ),
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                Text(stringResource(R.string.action_check_connection), style = MaterialTheme.typography.labelMedium)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Button(
                    onClick = {
                        status = context.getString(R.string.settings_collect_logs)
                        scope.launch {
                            val logs = withContext(Dispatchers.IO) { AppLogger.collectForShare() }
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "UTube logs")
                                putExtra(Intent.EXTRA_TEXT, logs)
                            }
                            try {
                                context.startActivity(Intent.createChooser(intent, "Отправить логи"))
                                status = context.getString(R.string.settings_logs_collected, logs.length)
                            } catch (_: ActivityNotFoundException) {
                                status = saveLogsToFile(context, logs)
                            } catch (_: Exception) {
                                status = saveLogsToFile(context, logs)
                            }
                        }
                    },
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = UTubeColors.SurfaceVariant,
                        contentColor = UTubeColors.TextPrimary,
                    ),
                    modifier = Modifier.weight(1f).height(48.dp),
                ) {
                    Text(stringResource(R.string.action_send_logs), style = MaterialTheme.typography.labelMedium)
                }
                Button(
                    onClick = { showClearLogsConfirm = true },
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = UTubeColors.SurfaceVariant,
                        contentColor = UTubeColors.TextSecondary,
                    ),
                    modifier = Modifier.weight(1f).height(48.dp),
                ) {
                    Text(stringResource(R.string.action_clear), style = MaterialTheme.typography.labelMedium)
                }
            }

            Text(
                stringResource(
                    R.string.settings_version,
                    BuildConfig.VERSION_NAME,
                    BuildConfig.VERSION_CODE,
                ),
                color = UTubeColors.TextMuted,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )

            if (sessionCookie.isNotEmpty()) {
                Button(
                    onClick = { showLogoutConfirm = true },
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = UTubeColors.SurfaceVariant,
                        contentColor = UTubeColors.ErrorRed,
                    ),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Text(stringResource(R.string.action_logout), style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }

    if (showUrlConfirm) {
        ConfirmDialog(
            title = stringResource(R.string.confirm_url_change_title),
            message = stringResource(R.string.confirm_url_change_text),
            confirmLabel = stringResource(R.string.action_save),
            dismissLabel = stringResource(R.string.action_cancel),
            onConfirm = {
                showUrlConfirm = false
                val cleaned = url.trim().trimEnd('/')
                scope.launch {
                    repo.setServerUrl(cleaned)
                    repo.clearSession()
                    onDone()
                }
            },
            onDismiss = { showUrlConfirm = false },
        )
    }

    if (showClearLogsConfirm) {
        ConfirmDialog(
            title = stringResource(R.string.confirm_clear_logs_title),
            message = stringResource(R.string.confirm_clear_logs_text),
            confirmLabel = stringResource(R.string.action_clear),
            dismissLabel = stringResource(R.string.action_cancel),
            onConfirm = {
                showClearLogsConfirm = false
                AppLogger.clearLogs()
                status = context.getString(R.string.settings_logs_cleared)
            },
            onDismiss = { showClearLogsConfirm = false },
        )
    }

    if (showLogoutConfirm) {
        ConfirmDialog(
            title = stringResource(R.string.confirm_logout_title),
            message = stringResource(R.string.confirm_logout_text),
            confirmLabel = stringResource(R.string.action_logout),
            dismissLabel = stringResource(R.string.action_cancel),
            onConfirm = {
                showLogoutConfirm = false
                scope.launch {
                    repo.clearSession()
                    onLogout()
                }
            },
            onDismiss = { showLogoutConfirm = false },
        )
    }
}

@Composable
private fun SettingsToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(label, color = UTubeColors.TextPrimary, style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

private fun saveLogsToFile(context: android.content.Context, logs: String): String {
    return try {
        val dir = context.getExternalFilesDir(null) ?: context.filesDir
        val file = File(dir, "utube-logs.txt")
        file.writeText(logs)
        context.getString(R.string.settings_logs_saved_file, file.absolutePath)
    } catch (e: Exception) {
        context.getString(R.string.settings_logs_no_app, e.message ?: "—")
    }
}
