package com.github.damontecres.wholphin.homeflix

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.jellyfin.sdk.model.api.MediaSourceInfo

private val loopbackHosts = setOf("127.0.0.1", "localhost", "::1")

/**
 * Whether the path of this source points to the server itself, as for the AllDebrid links
 *
 * Such a source is flagged as remote, but its path means nothing on the TV, so it has to be streamed
 * through Jellyfin.
 */
val MediaSourceInfo.isOnlyReachableByServer: Boolean
    get() = path?.toHttpUrlOrNull()?.host in loopbackHosts
