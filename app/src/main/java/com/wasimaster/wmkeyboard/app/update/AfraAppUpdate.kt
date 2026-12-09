package com.wasimaster.wmkeyboard.app.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Done
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

internal data class AfraUpdateInfo(
    val hasUpdate: Boolean,
    val latestVersion: String,
    val currentVersion: String,
    val releaseTitle: String,
    val releaseNotes: String,
    val downloadUrl: String,
    val fileSize: Long,
)

internal class AfraUpdateManager(private val context: Context) {

    fun getCurrentVersionName(): String = try {
        val pInfo = context.packageManager.getPackageInfo(context.packageName, 0)
        pInfo.versionName ?: "1.5.3"
    } catch (_: Exception) {
        "1.5.3"
    }

    suspend fun checkForUpdates(): Result<AfraUpdateInfo> = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            val currentVer = getCurrentVersionName()
            val url = URL(LATEST_RELEASE_API_URL)
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 10_000
                useCaches = false
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
                setRequestProperty("User-Agent", "AfraKeyboard-Android-App")
            }

            val code = conn.responseCode
            if (code == HttpURLConnection.HTTP_OK) {
                val jsonText = BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
                val root = JSONObject(jsonText)
                val latestTag = root.optString("tag_name").trim()
                val releaseName = root.optString("name").ifBlank { latestTag }
                val releaseBody = root.optString("body")

                val assets = root.optJSONArray("assets")
                var downloadUrl = ""
                var fileSize = 0L
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.optJSONObject(i) ?: continue
                        val name = asset.optString("name")
                        if (name.endsWith(".apk", ignoreCase = true) || downloadUrl.isEmpty()) {
                            downloadUrl = asset.optString("browser_download_url")
                            fileSize = asset.optLong("size", 0L)
                            if (name.endsWith(".apk", ignoreCase = true)) break
                        }
                    }
                }

                val isNewer = isNewerVersion(currentVer, latestTag)
                Result.success(
                    AfraUpdateInfo(
                        hasUpdate = isNewer && downloadUrl.isNotBlank(),
                        latestVersion = latestTag,
                        currentVersion = "v$currentVer",
                        releaseTitle = releaseName,
                        releaseNotes = releaseBody,
                        downloadUrl = downloadUrl,
                        fileSize = fileSize,
                    ),
                )
            } else if (code == HttpURLConnection.HTTP_NOT_FOUND) {
                Result.failure(Exception("No published release found yet (HTTP 404)"))
            } else {
                Result.failure(Exception("GitHub API returned code $code"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun downloadApk(
        downloadUrl: String,
        onProgress: (Float) -> Unit,
    ): Result<File> = withContext(Dispatchers.IO) {
        var currentConn: HttpURLConnection? = null
        try {
            val destDir = File(context.cacheDir, "updates")
            if (!destDir.exists()) destDir.mkdirs()
            val destFile = File(destDir, "Afra-Keyboard-Update.apk")
            if (destFile.exists()) destFile.delete()

            var currentUrl = downloadUrl
            var responseCode = 0
            var redirects = 0

            while (redirects < 5) {
                currentConn?.disconnect()
                val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    useCaches = false
                    setRequestProperty("User-Agent", "AfraKeyboard-Android-App")
                }
                currentConn = conn
                responseCode = conn.responseCode

                if (responseCode == HttpURLConnection.HTTP_MOVED_PERM ||
                    responseCode == HttpURLConnection.HTTP_MOVED_TEMP ||
                    responseCode == HttpURLConnection.HTTP_SEE_OTHER ||
                    responseCode == 307 ||
                    responseCode == 308
                ) {
                    val location = conn.getHeaderField("Location")
                    if (location.isNullOrBlank()) break
                    currentUrl = URL(URL(currentUrl), location).toString()
                    redirects++
                } else {
                    break
                }
            }

            val finalConn = currentConn ?: return@withContext Result.failure(Exception("Connection failed"))
            if (responseCode !in 200..299) {
                return@withContext Result.failure(Exception("Download failed with HTTP $responseCode"))
            }

            val totalBytes = finalConn.contentLengthLong
            var downloadedBytes = 0L
            var lastReportedProgress = -1f

            finalConn.inputStream.use { input ->
                FileOutputStream(destFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    var bytesRead: Int
                    while (input.read(buffer).also { bytesRead = it } != -1) {
                        output.write(buffer, 0, bytesRead)
                        downloadedBytes += bytesRead
                        if (totalBytes > 0) {
                            val progress = (downloadedBytes.toFloat() / totalBytes).coerceIn(0f, 1f)
                            if (progress - lastReportedProgress >= 0.02f || progress >= 1f) {
                                lastReportedProgress = progress
                                withContext(Dispatchers.Main) { onProgress(progress) }
                            }
                        }
                    }
                    output.flush()
                }
            }

            if (downloadedBytes <= 0L || !destFile.exists()) {
                return@withContext Result.failure(Exception("Downloaded APK file is empty"))
            }

            withContext(Dispatchers.Main) { onProgress(1f) }
            Result.success(destFile)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            currentConn?.disconnect()
        }
    }

    fun installApk(file: File) {
        if (!file.exists()) {
            Toast.makeText(context, "Downloaded APK file not found", Toast.LENGTH_SHORT).show()
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            Toast.makeText(context, "Please allow Afra Keyboard to install app updates", Toast.LENGTH_LONG).show()
            val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            return
        }

        try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.clipboard",
                file,
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(context, "Failed to launch installer: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    companion object {
        private const val LATEST_RELEASE_API_URL =
            "https://api.github.com/repos/nabiulh/wmkeyboard-fork/releases/latest"

        fun formatFileSize(bytes: Long): String {
            if (bytes <= 0) return "Unknown size"
            val mb = bytes.toDouble() / (1024.0 * 1024.0)
            return String.format(Locale.US, "%.2f MB", mb)
        }

        fun parseVersion(versionStr: String): List<Int> {
            val clean = versionStr.trim().removePrefix("v").removePrefix("V")
            return clean.split(".").mapNotNull { segment ->
                segment.takeWhile { it.isDigit() }.toIntOrNull()
            }
        }

        fun isNewerVersion(currentStr: String, latestStr: String): Boolean {
            val currentParts = parseVersion(currentStr)
            val latestParts = parseVersion(latestStr)
            val maxLen = maxOf(currentParts.size, latestParts.size)
            for (i in 0 until maxLen) {
                val c = currentParts.getOrElse(i) { 0 }
                val l = latestParts.getOrElse(i) { 0 }
                if (l > c) return true
                if (l < c) return false
            }
            return false
        }
    }
}

@Composable
internal fun AfraUpdateDialog(
    updateInfo: AfraUpdateInfo,
    updateManager: AfraUpdateManager,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var isDownloading by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableStateOf(0f) }
    var downloadedFile by remember { mutableStateOf<File?>(null) }
    var downloadError by remember { mutableStateOf<String?>(null) }

    fun startDownloadAndInstall() {
        val existing = downloadedFile
        if (existing != null && existing.exists()) {
            updateManager.installApk(existing)
            return
        }

        isDownloading = true
        downloadProgress = 0f
        downloadError = null

        scope.launch {
            val result = updateManager.downloadApk(updateInfo.downloadUrl) { progress ->
                downloadProgress = progress
            }
            isDownloading = false
            result.onSuccess { file ->
                downloadedFile = file
                Toast.makeText(context, "Download complete! Starting installer...", Toast.LENGTH_SHORT).show()
                updateManager.installApk(file)
            }.onFailure { err ->
                downloadError = err.localizedMessage ?: "Download failed"
                Toast.makeText(context, "Error: ${err.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    Dialog(onDismissRequest = { if (!isDownloading) onDismiss() }) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary),
                                ),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Outlined.Refresh,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp),
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column {
                        Text(
                            "New Update Available!",
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "${updateInfo.currentVersion} -> ",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                updateInfo.latestVersion,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.sp,
                                color = Color(0xFF2E7D32),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SuggestionChip(
                        onClick = {},
                        label = { Text("Size: ${AfraUpdateManager.formatFileSize(updateInfo.fileSize)}", fontSize = 11.sp) },
                        shape = RoundedCornerShape(8.dp),
                    )
                    SuggestionChip(
                        onClick = {},
                        label = { Text("Afra-Keyboard.apk", fontSize = 11.sp) },
                        shape = RoundedCornerShape(8.dp),
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    "WHAT'S NEW IN ${updateInfo.latestVersion}",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(6.dp))

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 80.dp, max = 220.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    ),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val rawNotes = updateInfo.releaseNotes.ifBlank {
                            "• Performance improvements and bug fixes."
                        }
                        Text(
                            text = rawNotes.replace("**", "").replace("__", "").replace("`", ""),
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (isDownloading) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        val pct = (downloadProgress * 100).toInt()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Downloading update...", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                            Text("$pct%", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { downloadProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(CircleShape),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                }

                if (downloadError != null) {
                    Text(
                        "Download error: $downloadError",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (!isDownloading) {
                        TextButton(onClick = onDismiss) { Text("Later") }
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Button(
                        onClick = { startDownloadAndInstall() },
                        enabled = !isDownloading,
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(
                            if (downloadedFile != null) Icons.Outlined.Done else Icons.Outlined.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            when {
                                isDownloading -> "Downloading..."
                                downloadedFile != null -> "Install Now"
                                else -> "Update Now"
                            },
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun AfraAutoUpdateHost(
    checkSignal: Int,
    onCheckingChange: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val updateManager = remember { AfraUpdateManager(context) }
    var availableUpdate by remember { mutableStateOf<AfraUpdateInfo?>(null) }
    var showDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val result = updateManager.checkForUpdates()
        val info = result.getOrNull()
        if (info != null && info.hasUpdate) {
            availableUpdate = info
            showDialog = true
        }
    }

    LaunchedEffect(checkSignal) {
        if (checkSignal <= 0) return@LaunchedEffect
        onCheckingChange(true)
        val result = updateManager.checkForUpdates()
        onCheckingChange(false)
        result.onSuccess { info ->
            if (info.hasUpdate) {
                availableUpdate = info
                showDialog = true
            } else {
                Toast.makeText(
                    context,
                    "Afra Keyboard is up to date (${info.currentVersion})",
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }.onFailure { err ->
            Toast.makeText(
                context,
                "Update check failed: ${err.localizedMessage ?: err.message}",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    if (showDialog && availableUpdate != null) {
        AfraUpdateDialog(
            updateInfo = availableUpdate!!,
            updateManager = updateManager,
            onDismiss = { showDialog = false },
        )
    }
}

@Composable
internal fun AfraCheckUpdateRow(
    checking: Boolean,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    val versionName = remember { AfraUpdateManager(context).getCurrentVersionName() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !checking, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (checking) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
        } else {
            Icon(
                Icons.Outlined.Refresh,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Check for Updates",
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = if (checking) "Checking GitHub Releases..." else "Current: v$versionName · Tap to check",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
