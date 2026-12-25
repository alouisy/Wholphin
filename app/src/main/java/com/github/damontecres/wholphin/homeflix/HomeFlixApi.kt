package com.github.damontecres.wholphin.homeflix

import com.github.damontecres.wholphin.data.model.BaseItem
import com.github.damontecres.wholphin.services.hilt.AuthOkHttpClient
import com.github.damontecres.wholphin.util.WholphinDispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.extensions.libraryApi
import org.jellyfin.sdk.model.api.LyricDto
import org.jellyfin.sdk.model.serializer.toUUIDOrNull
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
        suspend fun findLyrics(itemId: UUID): LyricDto? = get("Lyrics/$itemId")

        /**
         * The AllDebrid links that can be played, most recent first
         *
         * A link that was saved on the server is left out, since it is in the library.
         */
        suspend fun getLinkItems(): List<BaseItem> =
            coroutineScope {
                get<List<HomeFlixLink>>("Links")
                    .orEmpty()
                    .filter { it.isPlayable && it.savedItemId == null }
                    .mapNotNull { it.itemId?.toUUIDOrNull() }
                    .take(MAX_LINKS)
                    .map { async { getItem(it) } }
                    .awaitAll()
                    .filterNotNull()
            }

        private suspend fun getItem(itemId: UUID): BaseItem? =
            try {
                withContext(WholphinDispatchers.IO) {
                    BaseItem(api.libraryApi.getItem(itemId).content)
                }
            } catch (ex: CancellationException) {
                throw ex
            } catch (ex: Exception) {
                Timber.w(ex, "Error fetching the item of a link: %s", itemId)
                null
            }

        private suspend inline fun <reified T> get(path: String): T? =
            withContext(WholphinDispatchers.IO) {
                val baseUrl = api.baseUrl?.trimEnd('/') ?: return@withContext null
                try {
                    val request = Request.Builder().url("$baseUrl/HomeFlix/$path").build()
                    okHttpClient.newCall(request).execute().use { response ->
                        if (response.isSuccessful) {
                            json.decodeFromString<T>(response.body.string())
                        } else {
                            Timber.d("HomeFlix/%s: HTTP %s", path, response.code)
                            null
                        }
                    }
                } catch (ex: CancellationException) {
                    throw ex
                } catch (ex: Exception) {
                    Timber.w(ex, "Error fetching HomeFlix/%s", path)
                    null
                }
            }

        companion object {
            private const val MAX_LINKS = 25
        }
    }
