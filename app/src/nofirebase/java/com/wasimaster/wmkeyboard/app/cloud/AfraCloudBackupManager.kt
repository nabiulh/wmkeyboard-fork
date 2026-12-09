package com.wasimaster.wmkeyboard.app.cloud

import android.content.Context
import android.content.Intent
import com.wasimaster.wmkeyboard.core.settings.SettingsRepository

internal data class CloudBackupMeta(
    val timestamp: Long,
    val deviceModel: String,
    val appVersionName: String,
    val chunkCount: Int,
    val sizeBytes: Long = 0L,
)

@Suppress("UNUSED_PARAMETER")
internal object AfraCloudBackupManager {

    const val isAvailable: Boolean = false

    fun currentEmail(): String? = null

    fun isSignedIn(): Boolean = false

    fun signInIntent(context: Context): Intent = Intent()

    suspend fun handleSignInResult(data: Intent?): Result<String> =
        Result.failure(UnsupportedOperationException("Cloud backup is unavailable in this build."))

    suspend fun signOut(context: Context) = Unit

    suspend fun fetchBackupInfo(): CloudBackupMeta? = null

    suspend fun backupNow(repository: SettingsRepository): Result<CloudBackupMeta> =
        Result.failure(UnsupportedOperationException("Cloud backup is unavailable in this build."))

    suspend fun restoreNow(repository: SettingsRepository): Result<Int> =
        Result.failure(UnsupportedOperationException("Cloud backup is unavailable in this build."))
}
