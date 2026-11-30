package com.sakib.mymoviehouse.data.remote

import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * Shared OkHttp clients for standalone on-device networking.
 * - standardClient: TMDB & Stremio addons over public HTTPS
 * - fastLanClient: Short timeouts for BDIX / local FTP directory servers
 */
object HttpClients {

    val gson = Gson()

    val standardClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    val fastLanClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    suspend fun getString(
        url: String,
        useFastLan: Boolean = false,
        headers: Map<String, String> = emptyMap(),
    ): String? = withContext(Dispatchers.IO) {
        val reqBuilder = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) MyMovieHouse/2.0")
            .header("Accept", "application/json,text/html,application/xhtml+xml,*/*")

        headers.forEach { (k, v) -> reqBuilder.header(k, v) }

        val client = if (useFastLan) fastLanClient else standardClient
        client.newCall(reqBuilder.build()).execute().use { response ->
            if (!response.isSuccessful) return@withContext null
            response.body?.string()
        }
    }

    suspend inline fun <reified T> getJson(
        url: String,
        useFastLan: Boolean = false,
        headers: Map<String, String> = emptyMap(),
    ): T? {
        val body = getString(url, useFastLan = useFastLan, headers = headers) ?: return null
        return withContext(Dispatchers.Default) {
            gson.fromJson(body, T::class.java)
        }
    }
}
