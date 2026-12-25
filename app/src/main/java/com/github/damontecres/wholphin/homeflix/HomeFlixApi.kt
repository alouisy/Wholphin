package com.github.damontecres.wholphin.homeflix

import com.github.damontecres.wholphin.services.hilt.AuthOkHttpClient
import com.github.damontecres.wholphin.util.WholphinDispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.model.api.LyricDto
import timber.log.Timber
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Calls the HomeFlix plugin of the Jellyfin server
 *
 * Everything still works without the plugin, only with less content.
 */
@Singleton
class HomeFlixApi
    @Inject
    constructor(
        @param:AuthOkHttpClient private val okHttpClient: OkHttpClient,
        private val api: ApiClient,
    ) {
        private val json = Json { ignoreUnknownKeys = true }

        /**
         * Searches the lyrics of a song for which Jellyfin has none
         *
         * @return null if none were found, or if the plugin is not available
         */
        suspend fun findLyrics(itemId: UUID): LyricDto? =
            withContext(WholphinDispatchers.IO) {
                val baseUrl = api.baseUrl?.trimEnd('/') ?: return@withContext null
                try {
                    val request = Request.Builder().url("$baseUrl/HomeFlix/Lyrics/$itemId").build()
                    okHttpClient.newCall(request).execute().use { response ->
                        if (response.isSuccessful) {
                            json.decodeFromString<LyricDto>(response.body.string())
                        } else {
                            Timber.d("No lyrics for %s: HTTP %s", itemId, response.code)
                            null
                        }
                    }
                } catch (ex: CancellationException) {
                    throw ex
                } catch (ex: Exception) {
                    Timber.w(ex, "Error searching lyrics for %s", itemId)
                    null
                }
            }
    }
