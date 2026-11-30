package com.sakib.mymoviehouse.data.remote

import com.google.gson.JsonElement
import com.sakib.mymoviehouse.data.local.PrefsStore
import com.sakib.mymoviehouse.data.model.AddAddonRequest
import com.sakib.mymoviehouse.data.model.AddCloudStreamRepoRequest
import com.sakib.mymoviehouse.data.model.AddIptvPlaylistRequest
import com.sakib.mymoviehouse.data.model.AddonInfo
import com.sakib.mymoviehouse.data.model.AddonsHealthResponse
import com.sakib.mymoviehouse.data.model.AppConfig
import com.sakib.mymoviehouse.data.model.BasicSuccessResponse
import com.sakib.mymoviehouse.data.model.Catalog
import com.sakib.mymoviehouse.data.model.CloudStreamActionResponse
import com.sakib.mymoviehouse.data.model.CloudStreamReposResponse
import com.sakib.mymoviehouse.data.model.HealthResponse
import com.sakib.mymoviehouse.data.model.HomeResponse
import com.sakib.mymoviehouse.data.model.IptvCategoriesResponse
import com.sakib.mymoviehouse.data.model.IptvChannelsResponse
import com.sakib.mymoviehouse.data.model.IptvPlaylistsResponse
import com.sakib.mymoviehouse.data.model.IptvRefreshResponse
import com.sakib.mymoviehouse.data.model.Meta
import com.sakib.mymoviehouse.data.model.PersonCreditsResponse
import com.sakib.mymoviehouse.data.model.SaveConfigRequest
import com.sakib.mymoviehouse.data.model.SaveConfigResponse
import com.sakib.mymoviehouse.data.model.SeasonEpisodesResponse
import com.sakib.mymoviehouse.data.model.SimilarResponse
import com.sakib.mymoviehouse.data.model.Stream
import com.sakib.mymoviehouse.data.model.TmdbValidationResponse
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.QueryMap
import retrofit2.http.Url
import java.util.concurrent.TimeUnit

/** Retrofit client covering ALL Node.js backend routes. */
interface StremioApi {

    @GET("api/health")
    suspend fun getHealth(): HealthResponse

    // ─── Config & TMDB ───
    @GET("api/config")
    suspend fun getConfig(): AppConfig

    @POST("api/config")
    suspend fun saveConfig(@Body body: SaveConfigRequest): SaveConfigResponse

    @GET("api/validate-tmdb")
    suspend fun validateTmdbKey(@Query("key") key: String): TmdbValidationResponse

    // ─── Home & Catalogs & Platforms ───
    @GET("api/home")
    suspend fun getHome(): HomeResponse

    @GET("api/catalogs")
    suspend fun getCatalogs(): List<Catalog>

    @GET("api/catalog/{addonId}/{type}/{catalogId}")
    suspend fun getCatalog(
        @Path("addonId") addonId: String,
        @Path("type") type: String,
        @Path("catalogId") catalogId: String,
        @QueryMap extra: Map<String, String> = emptyMap(),
    ): List<Meta>

    @GET("api/platforms/content")
    suspend fun getPlatformContent(
        @Query("platform") platform: String,
        @Query("category") category: String? = null,
        @Query("id") id: String? = null,
    ): List<Meta>

    // ─── Meta, Episodes, Credits, Similar, Streams, Search ───
    @GET("api/meta/{type}/{id}")
    suspend fun getMeta(
        @Path("type") type: String,
        @Path("id") id: String,
    ): Meta

    @GET("api/meta/{type}/{id}/similar")
    suspend fun getSimilar(
        @Path("type") type: String,
        @Path("id") id: String,
    ): SimilarResponse

    @GET("api/person/{nameOrId}/credits")
    suspend fun getPersonCredits(@Path("nameOrId") nameOrId: String): PersonCreditsResponse

    @GET("api/meta/series/{id}/season/{seasonNumber}")
    suspend fun getSeasonEpisodes(
        @Path("id") id: String,
        @Path("seasonNumber") seasonNumber: Int,
    ): SeasonEpisodesResponse

    /**
     * /api/streams/{type}/{id} returns a JSON Array `[...]` in server.js,
     * though some external proxies wrap `{ "streams": [...] }`.
     * Using JsonElement handles both cleanly without Gson BEGIN_OBJECT/BEGIN_ARRAY mismatches.
     */
    @GET("api/streams/{type}/{id}")
    suspend fun getStreamsRaw(
        @Path("type") type: String,
        @Path("id") id: String,
    ): JsonElement

    @GET("api/search")
    suspend fun search(@Query("q") query: String): List<Meta>

    // ─── Addons Management ───
    @GET("api/addons")
    suspend fun getAddons(): List<AddonInfo>

    @POST("api/addons")
    suspend fun addAddon(@Body body: AddAddonRequest): AddonInfo

    @DELETE("api/addons/{id}")
    suspend fun removeAddon(@Path("id") id: String): BasicSuccessResponse

    @PATCH("api/addons/{id}/toggle")
    suspend fun toggleAddon(@Path("id") id: String): AddonInfo

    @GET("api/addons/health")
    suspend fun getAddonsHealth(): AddonsHealthResponse

    @POST("api/addons/refresh")
    suspend fun refreshAddons(): List<AddonInfo>

    // ─── CloudStream & BDIX ───
    @GET("api/cloudstream/repos")
    suspend fun getCloudStreamRepos(): CloudStreamReposResponse

    @PATCH("api/cloudstream/toggle")
    suspend fun toggleCloudStreamMaster(): CloudStreamActionResponse

    @POST("api/cloudstream/repos")
    suspend fun addCloudStreamRepo(@Body body: AddCloudStreamRepoRequest): CloudStreamActionResponse

    @DELETE("api/cloudstream/repos/{id}")
    suspend fun removeCloudStreamRepo(@Path("id") id: String): CloudStreamActionResponse

    @PATCH("api/cloudstream/repos/{id}/toggle")
    suspend fun toggleCloudStreamRepo(@Path("id") id: String): CloudStreamActionResponse

    @PATCH("api/cloudstream/repos/{repoId}/plugins/{pluginId}/toggle")
    suspend fun toggleCloudStreamPlugin(
        @Path("repoId") repoId: String,
        @Path("pluginId") pluginId: String,
    ): CloudStreamActionResponse

    @PATCH("api/cloudstream/repos/{repoId}/enable-all")
    suspend fun enableAllCloudStreamPlugins(@Path("repoId") repoId: String): CloudStreamActionResponse

    @PATCH("api/cloudstream/repos/{repoId}/disable-all")
    suspend fun disableAllCloudStreamPlugins(@Path("repoId") repoId: String): CloudStreamActionResponse

    // ─── IPTV & Live TV ───
    @GET("api/iptv/playlists")
    suspend fun getIptvPlaylists(): IptvPlaylistsResponse

    @POST("api/iptv/playlists")
    suspend fun addIptvPlaylist(@Body body: AddIptvPlaylistRequest): IptvPlaylistsResponse

    @DELETE("api/iptv/playlists/{id}")
    suspend fun removeIptvPlaylist(@Path("id") id: String): IptvPlaylistsResponse

    @PATCH("api/iptv/playlists/{id}/toggle")
    suspend fun toggleIptvPlaylist(@Path("id") id: String): IptvPlaylistsResponse

    @POST("api/iptv/refresh")
    suspend fun refreshIptvChannels(): IptvRefreshResponse

    @GET("api/iptv/channels")
    suspend fun getIptvChannels(
        @Query("category") category: String = "",
        @Query("search") search: String = "",
        @Query("limit") limit: Int = 1000,
        @Query("offset") offset: Int = 0,
    ): IptvChannelsResponse

    @GET("api/iptv/categories")
    suspend fun getIptvCategories(): IptvCategoriesResponse

    @GET("api/iptv/stream/{id}")
    suspend fun getIptvStream(@Path("id") id: String): Stream

    @GET
    suspend fun getAbsolute(@Url url: String): JsonElement

    companion object {
        const val BASE_URL = PrefsStore.DEFAULT_BACKEND_URL

        fun normalizedBaseUrl(baseUrl: String = PrefsStore.getBaseUrl()): String =
            PrefsStore.normalizeUrl(baseUrl)

        fun create(baseUrl: String = PrefsStore.getBaseUrl()): StremioApi {
            val logging = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            }
            val client = OkHttpClient.Builder()
                .connectTimeout(25, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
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

/**
 * Dynamic Retrofit provider backed by PrefsStore.baseUrl.
 * Whenever the user updates the Backend Base URL in Settings, every repository automatically picks up
 * the rebuilt StremioApi client on the next call — no APK rebuild or app restart required.
 */
object StremioApiProvider {
    @Volatile
    private var cachedUrl: String? = null

    @Volatile
    private var cachedApi: StremioApi? = null

    init {
        PrefsStore.setOnBaseUrlChangedListener { reset() }
    }

    @Synchronized
    fun get(): StremioApi {
        val currentUrl = PrefsStore.getBaseUrl()
        val existing = cachedApi
        if (existing != null && cachedUrl == currentUrl) {
            return existing
        }
        val created = StremioApi.create(currentUrl)
        cachedUrl = currentUrl
        cachedApi = created
        return created
    }

    @Synchronized
    fun reset() {
        cachedUrl = null
        cachedApi = null
    }
}
