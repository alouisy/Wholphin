package com.github.damontecres.wholphin.homeflix

import com.github.damontecres.wholphin.data.model.BaseItem
import com.github.damontecres.wholphin.ui.util.EmptyStringProvider
import com.github.damontecres.wholphin.util.HomeRowLoadingState
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.jellyfin.sdk.api.client.ApiClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LinksTest {
    private val configured = List(2) { HomeRowLoadingState.Success(EmptyStringProvider, emptyList()) }
    private val link = mockk<BaseItem>()

    private fun api(
        code: Int,
        body: String,
    ): HomeFlixApi {
        val answer =
            Interceptor {
                Response
                    .Builder()
                    .request(it.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(code)
                    .message("")
                    .body(body.toResponseBody())
                    .build()
            }
        return HomeFlixApi(
            OkHttpClient.Builder().addInterceptor(answer).build(),
            mockk<ApiClient> { every { baseUrl } returns "http://server:8096/" },
        )
    }

    @Test
    fun `Links are decoded without the omitted fields`() {
        val links =
            Json { ignoreUnknownKeys = true }.decodeFromString<List<HomeFlixLink>>(
                """[{"Id":"1","ItemId":"a1","Status":"ready","Size":12},{"Id":"2","Status":"preparing"}]""",
            )
        assertEquals(listOf(true, false), links.map { it.isPlayable })
        assertEquals(listOf("a1", null), links.map { it.itemId })
    }

    @Test
    fun `Row is last and replaced on refresh`() {
        val once = configured.withLinksRow(2, listOf(link))
        assertEquals(3, once.size)
        assertEquals(3, once.withLinksRow(2, listOf(link)).size)
        assertEquals(configured, once.withLinksRow(2, emptyList()))
    }

    @Test
    fun `Missing plugin and invalid answers give no links`() =
        runTest {
            assertTrue(api(404, "").getLinkItems().isEmpty())
            assertTrue(api(200, "<html>").getLinkItems().isEmpty())
            assertTrue(api(200, """[{"Id":"2","Status":"preparing"}]""").getLinkItems().isEmpty())
        }
}
