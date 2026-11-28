package com.vetoer.recordall.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.vetoer.recordall.core.ui.component.RecordDialog
import com.vetoer.recordall.core.ui.component.RecordDialogTextField
import com.vetoer.recordall.core.ui.theme.LocalRecordColors
import com.vetoer.recordall.sync.SyncConnection
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

sealed interface ConnectionTestState {
    data object Idle : ConnectionTestState

    data object Testing : ConnectionTestState

    data class Done(val succeeded: Boolean, val message: String) : ConnectionTestState
}

/** 编辑 WebDAV 连接信息,可先测试连接再保存。保存后会立即同步一次。 */
@Composable
fun SyncConnectionDialog(
    initial: SyncConnection,
    testState: ConnectionTestState,
    onTest: (SyncConnection) -> Unit,
    onDismiss: () -> Unit,
    onSave: (SyncConnection) -> Unit
) {
    val colors = LocalRecordColors.current
    var serverUrl by remember { mutableStateOf(initial.serverUrl) }
    var backupUrl by remember { mutableStateOf(initial.backupUrl) }
    var username by remember { mutableStateOf(initial.username) }
    var password by remember { mutableStateOf(initial.password) }
    var directory by remember { mutableStateOf(initial.directory) }
    var passwordVisible by remember { mutableStateOf(false) }

    val serverValid = serverUrl.isHttpUrl()
    val backupValid = backupUrl.isBlank() || backupUrl.isHttpUrl()
    val inputValid = serverValid && backupValid
    val connection = SyncConnection(
        serverUrl = serverUrl.trim(),
        backupUrl = backupUrl.trim(),
        username = username.trim(),
        password = password,
        directory = directory.trim().trim('/')
    )

    RecordDialog(
        title = "WebDAV 连接",
        subtitle = "数据保存在「服务器/同步目录/record-all-sync.json」",
        confirmLabel = "保存并同步",
        confirmEnabled = inputValid,
        onDismiss = onDismiss,
        onConfirm = { onSave(connection) }
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            RecordDialogTextField(
                value = serverUrl,
                onValueChange = { serverUrl = it.trim() },
                label = "服务器地址",
                placeholder = "http://192.168.1.2:5005",
                singleLine = true,
                isError = serverUrl.isNotBlank() && !serverValid,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                supportingText = if (serverUrl.isNotBlank() && !serverValid) {
                    { Text(text = "请输入以 http:// 或 https:// 开头的地址") }
                } else {
                    null
                }
            )
            RecordDialogTextField(
                value = backupUrl,
                onValueChange = { backupUrl = it.trim() },
                label = "备用地址（可选）",
                placeholder = "http://100.64.0.1:5005",
                singleLine = true,
                isError = !backupValid,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                supportingText = {
                    Text(
                        text = if (backupValid) {
                            "服务器地址连不上时自动改用，例如局域网地址和 Tailscale 地址各填一个"
                        } else {
                            "请输入以 http:// 或 https:// 开头的地址"
                        }
                    )
                }
            )
            RecordDialogTextField(
                value = username,
                onValueChange = { username = it },
                label = "用户名",
                singleLine = true
            )
            RecordDialogTextField(
                value = password,
                onValueChange = { password = it },
                label = "密码",
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                visualTransformation = if (passwordVisible) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                trailingIcon = {
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(
                            imageVector = if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = if (passwordVisible) "隐藏密码" else "显示密码",
                            tint = colors.InkSecondary
                        )
                    }
                }
            )
            RecordDialogTextField(
                value = directory,
                onValueChange = { directory = it.trim() },
                label = "同步目录",
                placeholder = SyncConnection.DEFAULT_DIRECTORY,
                singleLine = true,
                supportingText = { Text(text = "相对服务器根目录，不存在时会自动创建") }
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(
                    onClick = { onTest(connection) },
                    enabled = inputValid && testState != ConnectionTestState.Testing
                ) {
                    Text(text = "测试连接")
                }
                Spacer(modifier = Modifier.width(12.dp))
                val (text, color) = when (testState) {
                    ConnectionTestState.Idle -> null to colors.InkSecondary
                    ConnectionTestState.Testing -> "正在连接…" to colors.InkSecondary
                    is ConnectionTestState.Done -> testState.message to
                        if (testState.succeeded) colors.AccentPrimary else colors.AccentCoral
                }
                text?.let {
                    Text(
                        text = it,
                        color = color,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

private fun String.isHttpUrl(): Boolean = trim().toHttpUrlOrNull() != null
