package com.example.audioplayer.data

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URL

class DownloadManager(private val context: Context) {
    suspend fun downloadAudio(audioUrl: String, title: String? = null): Uri? {
        return withContext(Dispatchers.IO) {
            try {
                val safeTitle = title?.replace("[^a-zA-Z0-9.\\-]".toRegex(), "_")
                val fileName = if (safeTitle != null) "$safeTitle.mp3" else audioUrl.substring(audioUrl.lastIndexOf('/') + 1)
                val contentResolver = context.contentResolver

                val audioCollection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                } else {
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
                }

                val contentValues = ContentValues().apply {
                    put(MediaStore.Audio.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Audio.Media.MIME_TYPE, "audio/mpeg")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.Audio.Media.RELATIVE_PATH, Environment.DIRECTORY_MUSIC)
                        put(MediaStore.Audio.Media.IS_PENDING, 1)
                    }
                }

                val audioUri = contentResolver.insert(audioCollection, contentValues)

                audioUri?.let { uri ->
                    contentResolver.openOutputStream(uri)?.use { outputStream ->
                        URL(audioUrl).openStream().use { inputStream ->
                            inputStream.copyTo(outputStream)
                        }
                    }

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        contentValues.clear()
                        contentValues.put(MediaStore.Audio.Media.IS_PENDING, 0)
                        contentResolver.update(uri, contentValues, null, null)
                    }
                }
                audioUri
            } catch (e: Exception) {
                e.printStackTrace()
                null
            }
        }
    }
}
