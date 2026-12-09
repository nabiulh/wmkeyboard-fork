package com.wasimaster.wmkeyboard.app.cloud

import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Base64
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.tasks.Task
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.wasimaster.wmkeyboard.BuildConfig
import com.wasimaster.wmkeyboard.core.settings.ConfigBackup
import com.wasimaster.wmkeyboard.core.settings.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal data class CloudBackupMeta(
    val timestamp: Long,
    val deviceModel: String,
    val appVersionName: String,
    val chunkCount: Int,
    val sizeBytes: Long = 0L,
)

internal object AfraCloudBackupManager {

    const val isAvailable: Boolean = true

    private const val WEB_CLIENT_ID =
        "953758943179-9f6fqe2s6akng2pf2arnlmhienvd4csk.apps.googleusercontent.com"
    private const val CHUNK_SIZE = 700_000
    private const val COLLECTION_USERS = "users"
    private const val COLLECTION_BACKUP = "afra_backup"
    private const val DOC_LATEST = "latest"
    private const val COLLECTION_CHUNKS = "chunks"

    private val BACKUP_SECTIONS = setOf(
        ConfigBackup.Section.SETTINGS,
        ConfigBackup.Section.CLIPBOARD,
        ConfigBackup.Section.THEMES,
        ConfigBackup.Section.SNIPPETS,
        ConfigBackup.Section.EMOJI,
        ConfigBackup.Section.NOTES,
        ConfigBackup.Section.TODO,
    )

    private fun googleSignInClient(context: Context): GoogleSignInClient {
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(WEB_CLIENT_ID)
            .requestEmail()
            .build()
        return GoogleSignIn.getClient(context, gso)
    }

    fun currentEmail(): String? = FirebaseAuth.getInstance().currentUser?.email

    fun isSignedIn(): Boolean = FirebaseAuth.getInstance().currentUser != null

    fun signInIntent(context: Context): Intent = googleSignInClient(context).signInIntent

    suspend fun handleSignInResult(data: Intent?): Result<String> = runCatching {
        val task = GoogleSignIn.getSignedInAccountFromIntent(data)
        val account = task.getResult(ApiException::class.java)
        val idToken = account.idToken
            ?: error("Google ID token missing. Please try signing in again.")
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        val authResult = FirebaseAuth.getInstance().signInWithCredential(credential).awaitResult()
        authResult.user?.email ?: account.email ?: "Signed in"
    }

    suspend fun signOut(context: Context) {
        FirebaseAuth.getInstance().signOut()
        runCatching { googleSignInClient(context).signOut().awaitResult() }
    }

    suspend fun fetchBackupInfo(): CloudBackupMeta? {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return null
        return runCatching {
            val snap = FirebaseFirestore.getInstance()
                .collection(COLLECTION_USERS)
                .document(uid)
                .collection(COLLECTION_BACKUP)
                .document(DOC_LATEST)
                .get()
                .awaitResult()
            if (!snap.exists()) return@runCatching null
            val chunkCount = (snap.getLong("chunkCount") ?: 1L).toInt()
            val storedSize = snap.getLong("sizeBytes")
                ?: snap.getString("payload")?.length?.toLong()
                ?: 0L
            CloudBackupMeta(
                timestamp = snap.getLong("timestamp") ?: 0L,
                deviceModel = snap.getString("deviceModel").orEmpty(),
                appVersionName = snap.getString("appVersionName").orEmpty(),
                chunkCount = chunkCount,
                sizeBytes = storedSize,
            )
        }.getOrNull()
    }

    suspend fun backupNow(repository: SettingsRepository): Result<CloudBackupMeta> = runCatching {
        val user = FirebaseAuth.getInstance().currentUser
            ?: error("Please sign in with Google first.")
        val json = repository.exportConfig(
            sections = BACKUP_SECTIONS,
            includeSecrets = true,
            appVersion = BuildConfig.VERSION_CODE,
            appVersionName = BuildConfig.VERSION_NAME,
        )
        val compressed = withContext(Dispatchers.Default) { gzipBase64(json) }
        val sizeBytes = compressed.toByteArray(Charsets.UTF_8).size.toLong()
        val chunks = compressed.chunked(CHUNK_SIZE).ifEmpty { listOf("") }
        val now = System.currentTimeMillis()
        val device = "${Build.MANUFACTURER} ${Build.MODEL}".trim()
        val versionName = BuildConfig.VERSION_NAME

        val db = FirebaseFirestore.getInstance()
        val docRef = db.collection(COLLECTION_USERS)
            .document(user.uid)
            .collection(COLLECTION_BACKUP)
            .document(DOC_LATEST)

        val metaMap = hashMapOf<String, Any>(
            "timestamp" to now,
            "deviceModel" to device,
            "appVersionName" to versionName,
            "email" to (user.email ?: ""),
            "chunkCount" to chunks.size,
            "sizeBytes" to sizeBytes,
        )
        if (chunks.size == 1) {
            metaMap["payload"] = chunks[0]
        } else {
            metaMap["payload"] = ""
            chunks.forEachIndexed { index, part ->
                docRef.collection(COLLECTION_CHUNKS)
                    .document("chunk_$index")
                    .set(mapOf("index" to index, "data" to part))
                    .awaitResult()
            }
        }
        docRef.set(metaMap).awaitResult()
        CloudBackupMeta(
            timestamp = now,
            deviceModel = device,
            appVersionName = versionName,
            chunkCount = chunks.size,
            sizeBytes = sizeBytes,
        )
    }

    suspend fun restoreNow(repository: SettingsRepository): Result<Int> = runCatching {
        val user = FirebaseAuth.getInstance().currentUser
            ?: error("Please sign in with Google first.")
        val docRef = FirebaseFirestore.getInstance()
            .collection(COLLECTION_USERS)
            .document(user.uid)
            .collection(COLLECTION_BACKUP)
            .document(DOC_LATEST)
        val snap = docRef.get().awaitResult()
        if (!snap.exists()) error("No cloud backup found for this account.")

        val chunkCount = (snap.getLong("chunkCount") ?: 1L).toInt()
        val encoded = if (chunkCount <= 1) {
            snap.getString("payload").orEmpty()
        } else {
            val sb = StringBuilder()
            for (i in 0 until chunkCount) {
                val chunkSnap = docRef.collection(COLLECTION_CHUNKS)
                    .document("chunk_$i")
                    .get()
                    .awaitResult()
                sb.append(chunkSnap.getString("data").orEmpty())
            }
            sb.toString()
        }
        if (encoded.isEmpty()) error("Cloud backup is empty.")

        val json = withContext(Dispatchers.Default) { gunzipBase64(encoded) }
        when (val res = repository.importConfig(json)) {
            is SettingsRepository.ConfigImportResult.Applied -> res.restored.size
            SettingsRepository.ConfigImportResult.NotABackup -> error("Invalid backup format.")
        }
    }

    private fun gzipBase64(text: String): String {
        val bos = ByteArrayOutputStream()
        GZIPOutputStream(bos).use { it.write(text.toByteArray(Charsets.UTF_8)) }
        return Base64.encodeToString(bos.toByteArray(), Base64.NO_WRAP)
    }

    private fun gunzipBase64(encoded: String): String {
        val raw = Base64.decode(encoded, Base64.NO_WRAP)
        return GZIPInputStream(ByteArrayInputStream(raw)).use {
            it.readBytes().toString(Charsets.UTF_8)
        }
    }

    private suspend fun <T> Task<T>.awaitResult(): T =
        suspendCancellableCoroutine { cont ->
            addOnSuccessListener { result -> cont.resume(result) }
            addOnFailureListener { e -> cont.resumeWithException(e) }
        }
}
