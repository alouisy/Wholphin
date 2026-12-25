package com.github.damontecres.wholphin.homeflix

import io.mockk.every
import io.mockk.mockk
import org.jellyfin.sdk.model.api.MediaSourceInfo
import org.junit.Assert.assertEquals
import org.junit.Test

class MediaSourcesTest {
    private fun source(sourcePath: String?) = mockk<MediaSourceInfo> { every { path } returns sourcePath }

    @Test
    fun `Loopback paths are only reachable by the server`() {
        listOf(
            "http://127.0.0.1:8096/HomeFlix/Links/1/Stream" to true,
            "http://localhost:8096/a" to true,
            "http://[::1]:8096/a" to true,
            "https://example.com/127.0.0.1.mkv" to false,
            "/media/movie.mkv" to false,
            null to false,
        ).forEach { (path, expected) ->
            assertEquals(path, expected, source(path).isOnlyReachableByServer)
        }
    }
}
