package com.example.audioplayer.data

import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class AudiusSearchResponse(
    val data: List<AudiusTrack>
)

data class AudiusTrack(
    val id: String,
    val title: String,
    val user: AudiusUser,
    val artwork: AudiusArtwork?,
    val duration: Int
)

data class AudiusUser(
    val name: String
)

data class AudiusArtwork(
    @SerializedName("150x150") val small: String?,
    @SerializedName("480x480") val medium: String?,
    @SerializedName("1000x1000") val large: String?
)

class AudiusRepository {
    private val baseUrl = "https://discoveryprovider.audius.co/v1"
    private val appName = "audioplayer"
    private val gson = Gson()

    suspend fun searchTracks(query: String): List<AudiusTrack> {
        return withContext(Dispatchers.IO) {
            try {
                val encodedQuery = URLEncoder.encode(query, "UTF-8")
                val url = URL("$baseUrl/tracks/search?query=$encodedQuery&app_name=$appName")
                val connection = url.openConnection() as HttpURLConnection
                connection.requestMethod = "GET"
                
                if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                    val reader = InputStreamReader(connection.inputStream)
                    val response = gson.fromJson(reader, AudiusSearchResponse::class.java)
                    reader.close()
                    response.data
                } else {
                    emptyList()
                }
            } catch (e: Exception) {
                e.printStackTrace()
                emptyList()
            }
        }
    }

    fun getStreamUrl(trackId: String): String {
        return "$baseUrl/tracks/$trackId/stream?app_name=$appName"
    }
}
