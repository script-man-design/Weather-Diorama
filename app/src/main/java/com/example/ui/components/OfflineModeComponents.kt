package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.MidnightSlate
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SunAmber
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

/**
 * Header pill button to unlock or toggle Offline Mode.
 * Shows lock status when gated, or active CloudOff badge when offline mode is enabled.
 */
@Composable
fun OfflineModeHeaderChip(
    isOfflineEnabled: Boolean,
    isUnlocked: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accentColor = when {
        isOfflineEnabled -> SunAmber
        isUnlocked -> SuccessGreen
        else -> TextSecondary
    }
    val containerColor = when {
        isOfflineEnabled -> SunAmber.copy(alpha = 0.18f)
        isUnlocked -> SuccessGreen.copy(alpha = 0.14f)
        else -> Color(0x331E293B)
    }
    val borderColor = when {
        isOfflineEnabled -> SunAmber.copy(alpha = 0.6f)
        isUnlocked -> SuccessGreen.copy(alpha = 0.45f)
        else -> Color(0x33CBD5E1)
    }
    val icon = when {
        isOfflineEnabled -> Icons.Rounded.CloudOff
        isUnlocked -> Icons.Rounded.LockOpen
        else -> Icons.Rounded.Lock
    }
    val label = when {
        isOfflineEnabled -> "Offline On"
        isUnlocked -> "Offline Ready"
        else -> "Offline"
    }
    val description = when {
        isOfflineEnabled -> "Offline mode is active. Tap to switch back to online mode."
        isUnlocked -> "Offline mode unlocked. Tap to enable offline mode."
        else -> "Offline mode locked. Tap to enter access code."
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag("offline_mode_button")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = description,
                tint = accentColor,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                color = accentColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

/**
 * Prominent status banner displayed while Offline Mode is active, giving quick controls
 * to return online or re-lock offline mode access.
 */
@Composable
fun OfflineModeStatusBanner(
    visible: Boolean,
    onGoOnline: () -> Unit,
    onLockAccess: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
        modifier = modifier
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color(0xCC2A1E0A),
            border = BorderStroke(1.dp, SunAmber.copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("offline_mode_banner")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(SunAmber.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudOff,
                            contentDescription = "Offline mode active",
                            tint = SunAmber,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "OFFLINE MODE ACTIVE",
                            color = SunAmber,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                        Text(
                            text = "Using cached & local telemetry. Live network calls paused.",
                            color = TextSecondary,
                            fontSize = 11.sp,
                            lineHeight = 14.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = SkyCyan.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, SkyCyan.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onGoOnline)
                            .testTag("offline_mode_disable_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CloudDone,
                                contentDescription = "Switch to online mode",
                                tint = SkyCyan,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Online",
                                color = SkyCyan,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    IconButton(
                        onClick = onLockAccess,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("offline_mode_lock_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "Lock offline mode access",
                            tint = TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Material 3 dialog prompting for the offline access code before unlocking Offline Mode.
 */
@Composable
fun OfflineAccessCodeDialog(
    isOpen: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onSubmitCode: (String) -> Unit
) {
    if (!isOpen) return

    var codeInput by rememberSaveable(isOpen) { mutableStateOf("") }
    var isCodeVisible by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MidnightSlate,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        modifier = Modifier
            .border(1.dp, SkyCyan.copy(alpha = 0.35f), RoundedCornerShape(24.dp))
            .testTag("offline_access_dialog"),
        icon = {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(SunAmber.copy(alpha = 0.16f))
                    .border(1.dp, SunAmber.copy(alpha = 0.45f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Key,
                    contentDescription = "Offline access code required",
                    tint = SunAmber,
                    modifier = Modifier.size(22.dp)
                )
            }
        },
        title = {
            Text(
                text = "Unlock Offline Mode",
                color = TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Enter the access code to enable local cached weather telemetry without network connectivity.",
                    color = TextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )

                OutlinedTextField(
                    value = codeInput,
                    onValueChange = { codeInput = it },
                    label = { Text("Access Code", fontSize = 12.sp) },
                    placeholder = { Text("Enter access code", color = TextTertiary, fontSize = 13.sp) },
                    singleLine = true,
                    isError = !errorMessage.isNullOrBlank(),
                    visualTransformation = if (isCodeVisible) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { onSubmitCode(codeInput) }
                    ),
                    trailingIcon = {
                        IconButton(
                            onClick = { isCodeVisible = !isCodeVisible },
                            modifier = Modifier.testTag("offline_access_visibility_toggle")
                        ) {
                            Icon(
                                imageVector = if (isCodeVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (isCodeVisible) "Hide access code" else "Show access code",
                                tint = TextSecondary
                            )
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SkyCyan,
                        unfocusedBorderColor = Color(0x44CBD5E1),
                        errorBorderColor = ErrorRed,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        focusedLabelColor = SkyCyan,
                        unfocusedLabelColor = TextSecondary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("offline_access_code_input")
                )

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        color = ErrorRed,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.testTag("offline_access_error")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmitCode(codeInput) },
                enabled = codeInput.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SunAmber,
                    contentColor = Color.Black,
                    disabledContainerColor = SunAmber.copy(alpha = 0.3f),
                    disabledContentColor = Color.Black.copy(alpha = 0.5f)
                ),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("offline_access_submit_button")
            ) {
                Text(
                    text = "Enable Offline",
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("offline_access_cancel_button")
            ) {
                Text(
                    text = "Cancel",
                    color = TextSecondary
                )
            }
        }
    )
}
