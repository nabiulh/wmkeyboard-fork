package com.wasimaster.wmkeyboard.app.cloud

import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Done
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.wasimaster.wmkeyboard.core.settings.SettingsRepository
import kotlinx.coroutines.launch
import java.util.Date
import java.util.Locale

private fun formatCloudSize(bytes: Long): String = when {
    bytes <= 0L -> "0 B"
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
    else -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
}

@Composable
internal fun AfraCloudBackupCard(
    repository: SettingsRepository,
    onMessage: (String) -> Unit,
) {
    if (!AfraCloudBackupManager.isAvailable) return

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf(AfraCloudBackupManager.currentEmail()) }
    var meta by remember { mutableStateOf<CloudBackupMeta?>(null) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(email) {
        if (email != null) {
            meta = AfraCloudBackupManager.fetchBackupInfo()
        } else {
            meta = null
        }
    }

    val signInLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        scope.launch {
            busy = true
            val res = AfraCloudBackupManager.handleSignInResult(result.data)
            busy = false
            res.onSuccess { signedEmail ->
                email = signedEmail
                onMessage("Signed in as $signedEmail")
            }.onFailure { err ->
                onMessage("Sign-in failed: ${err.localizedMessage ?: err.message ?: "Unknown error"}")
            }
        }
    }

    val colors = MaterialTheme.colorScheme
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = colors.secondaryContainer.copy(alpha = 0.55f)),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Done,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Online Cloud Backup (Lifetime)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Clipboard, Folders, Settings, API keys & Themes",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
                if (email != null) {
                    IconButton(
                        enabled = !busy,
                        onClick = {
                            scope.launch {
                                busy = true
                                AfraCloudBackupManager.signOut(context)
                                email = null
                                meta = null
                                busy = false
                                onMessage("Signed out from cloud backup")
                            }
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Sign out",
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            if (email == null) {
                Button(
                    enabled = !busy,
                    onClick = {
                        signInLauncher.launch(AfraCloudBackupManager.signInIntent(context))
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (busy) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                    }
                    Text("Sign in with Google")
                }
            } else {
                Text(
                    text = "Account: $email",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )
                val info = meta
                Text(
                    text = if (info != null && info.timestamp > 0L) {
                        val formatted = DateFormat.format("dd MMM yyyy, hh:mm a", Date(info.timestamp))
                        "Last cloud backup: $formatted (${info.deviceModel})"
                    } else {
                        "No cloud backup saved yet"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
                if (info != null && info.timestamp > 0L) {
                    Text(
                        text = "Cloud storage used: ${formatCloudSize(info.sizeBytes)}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = colors.primary,
                    )
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Button(
                        enabled = !busy,
                        onClick = {
                            scope.launch {
                                busy = true
                                val res = AfraCloudBackupManager.backupNow(repository)
                                busy = false
                                res.onSuccess { saved ->
                                    meta = saved
                                    onMessage("Cloud backup saved successfully")
                                }.onFailure { err ->
                                    onMessage("Backup failed: ${err.localizedMessage ?: err.message ?: "Error"}")
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        if (busy) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Outlined.Done, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text("Backup Now")
                    }

                    OutlinedButton(
                        enabled = !busy,
                        onClick = {
                            scope.launch {
                                busy = true
                                val res = AfraCloudBackupManager.restoreNow(repository)
                                busy = false
                                res.onSuccess { count ->
                                    onMessage("Restored $count sections from cloud")
                                }.onFailure { err ->
                                    onMessage("Restore failed: ${err.localizedMessage ?: err.message ?: "Error"}")
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Restore")
                    }
                }
            }
        }
    }
}
