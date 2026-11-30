package com.sakib.mymoviehouse.data.remote

import com.sakib.mymoviehouse.data.model.HomeResponse
import com.sakib.mymoviehouse.data.model.Meta
import com.sakib.mymoviehouse.data.model.SeasonEpisodesResponse
import com.sakib.mymoviehouse.data.model.StreamsResponse
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Url
import java.util.concurrent.TimeUnit

/** Retrofit client for the Node.js Stremio-addon + Custom FTP + Transcoder backend. */
interface StremioApi {

    /** GET home catalogs + initial items in one response. */
    @GET("api/home")
    suspend fun getHome(): HomeResponse

    /** GET full movie/series metadata (cast, genres, runtime, seasons). */
    @GET("api/meta/{type}/{id}")
    suspend fun getMeta(
        @Path("type") type: String,
        @Path("id") id: String,
    ): Meta

    /** GET episodes for a specific TV series season. */
    @GET("api/meta/series/{id}/season/{seasonNumber}")
    suspend fun getSeasonEpisodes(
        @Path("id") id: String,
        @Path("seasonNumber") seasonNumber: Int,
    ): SeasonEpisodesResponse

    /**
     * GET merged streams for a title (Stremio Addons + Custom FTP + Emby + CloudStream).
     * type = movie | series; id = Stremio/TMDB id (e.g. tt123 or tt123:1:1 or tmdb:123).
     */
    @GET("api/streams/{type}/{id}")
    suspend fun getStreams(
        @Path("type") type: String,
        @Path("id") id: String,
    ): StreamsResponse

    /** GET live search results across addons + providers. */
    @GET("api/search")
    suspend fun search(@Query("q") query: String): List<Meta>

    /** Absolute-URL GET if needed for dynamic stream endpoints. */
    @GET
    suspend fun getAbsolute(@Url url: String): StreamsResponse

    companion object {
        /** Live Node.js Render backend URL (change to your real Render URL if needed). */
        const val BASE_URL = "https://my-movie-house-backend.onrender.com/"

        fun normalizedBaseUrl(baseUrl: String = BASE_URL): String =
            if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"

        fun create(baseUrl: String = BASE_URL): StremioApi {
            val logging = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            }
            val client = OkHttpClient.Builder()
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(45, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .addInterceptor(logging)
                .build()

            return Retrofit.Builder()
                .baseUrl(normalizedBaseUrl(baseUrl))
                .client(client)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(StremioApi::class.java)
        }
    }
}
