package com.vetoer.recordall.core.ui.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.vetoer.recordall.core.ui.theme.LocalRecordColors

@Composable
fun RecordDialog(
    title: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    confirmEnabled: Boolean = true,
    subtitle: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LocalRecordColors.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 24.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            Surface(
                modifier = modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp)
                    .heightIn(max = 720.dp),
                color = colors.SurfaceBase,
                shape = RoundedCornerShape(30.dp),
                tonalElevation = 0.dp,
                shadowElevation = 18.dp
            ) {
                Column(
                    modifier = Modifier.padding(22.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 16.dp)
                        ) {
                            Text(
                                text = title,
                                color = colors.InkPrimary,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold
                            )
                            subtitle?.let {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = it,
                                    color = colors.InkSecondary,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                        DialogCloseButton(onClick = onDismiss)
                    }

                    Spacer(modifier = Modifier.height(20.dp))
                    Column(
                        modifier = Modifier.weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        content = content
                    )
                    Spacer(modifier = Modifier.height(22.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = onDismiss,
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.SurfaceSubtle,
                                contentColor = colors.InkSecondary
                            ),
                            elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp)
                        ) {
                            Text(text = "取消", fontWeight = FontWeight.SemiBold)
                        }
                        Button(
                            onClick = onConfirm,
                            enabled = confirmEnabled,
                            modifier = Modifier
                                .weight(1.32f)
                                .height(50.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.AccentPrimary,
                                contentColor = colors.SurfaceBase,
                                disabledContainerColor = colors.SurfaceSubtle,
                                disabledContentColor = colors.InkTertiary
                            )
                        ) {
                            Text(text = confirmLabel, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RecordDialogTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    singleLine: Boolean = false,
    minLines: Int = 1,
    isError: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
    supportingText: @Composable (() -> Unit)? = null,
    suffix: String? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingIcon: (@Composable () -> Unit)? = null
) {
    val colors = LocalRecordColors.current

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        visualTransformation = visualTransformation,
        trailingIcon = trailingIcon,
        label = {
            Text(
                text = label,
                fontWeight = FontWeight.SemiBold
            )
        },
        placeholder = placeholder?.let {
            { Text(text = it) }
        },
        singleLine = singleLine,
        minLines = minLines,
        isError = isError,
        keyboardOptions = keyboardOptions,
        supportingText = supportingText,
        suffix = suffix?.let {
            { Text(text = it, color = colors.InkSecondary) }
        },
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = colors.InkPrimary,
            unfocusedTextColor = colors.InkPrimary,
            focusedBorderColor = colors.AccentPrimary,
            unfocusedBorderColor = colors.LineSubtle,
            focusedLabelColor = colors.AccentPrimary,
            unfocusedLabelColor = colors.InkSecondary,
            cursorColor = colors.AccentPrimary,
            errorBorderColor = colors.AccentCoral,
            errorCursorColor = colors.AccentCoral,
            errorLabelColor = colors.AccentCoral,
            focusedContainerColor = colors.SurfaceBase,
            unfocusedContainerColor = colors.SurfaceBase,
            focusedPlaceholderColor = colors.InkTertiary,
            unfocusedPlaceholderColor = colors.InkTertiary
        ),
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
fun RecordDialogSectionLabel(
    text: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        color = LocalRecordColors.current.InkSecondary,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier
    )
}

@Composable
fun RecordDialogSelectButton(
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    leadingContent: (@Composable () -> Unit)? = null
) {
    val colors = LocalRecordColors.current

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        color = colors.SurfaceSubtle,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, colors.LineSubtle)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            leadingContent?.let {
                it()
                Spacer(modifier = Modifier.width(12.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                label?.let {
                    Text(
                        text = it,
                        color = colors.InkSecondary,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                }
                Text(
                    text = value,
                    color = colors.InkPrimary,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Text(
                text = ">",
                color = colors.InkTertiary,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun RecordDialogSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    leadingContent: (@Composable () -> Unit)? = null,
    description: String? = null
) {
    val colors = LocalRecordColors.current

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = colors.SurfaceSubtle.copy(alpha = 0.78f),
        shape = RoundedCornerShape(18.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            leadingContent?.let {
                it()
                Spacer(modifier = Modifier.width(10.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    color = colors.InkPrimary,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold
                )
                description?.let {
                    Text(
                        text = it,
                        color = colors.InkSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = colors.AccentPrimary,
                    checkedTrackColor = colors.AccentPrimary.copy(alpha = 0.26f),
                    uncheckedThumbColor = colors.SurfaceBase,
                    uncheckedTrackColor = colors.LineSubtle,
                    uncheckedBorderColor = colors.LineSubtle
                )
            )
        }
    }
}

@Composable
fun RecordDialogIconTile(
    text: String,
    modifier: Modifier = Modifier
) {
    val colors = LocalRecordColors.current

    Box(
        modifier = modifier
            .size(36.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(colors.AccentPrimary.copy(alpha = 0.12f)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = colors.AccentPrimary,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun DialogCloseButton(onClick: () -> Unit) {
    val colors = LocalRecordColors.current

    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(colors.SurfaceSubtle)
            .border(1.dp, colors.LineSubtle, CircleShape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = "关闭" },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "x",
            color = colors.InkSecondary,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
    }
}
