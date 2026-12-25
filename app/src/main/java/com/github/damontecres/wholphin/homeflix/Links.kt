package com.github.damontecres.wholphin.homeflix

import com.github.damontecres.wholphin.R
import com.github.damontecres.wholphin.data.model.BaseItem
import com.github.damontecres.wholphin.ui.util.ResStringProvider
import com.github.damontecres.wholphin.util.HomeRowLoadingState
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * An AllDebrid link, with only the fields needed on the TV. The server leaves out null fields.
 */
@Serializable
data class HomeFlixLink(
    @SerialName("ItemId") val itemId: String? = null,
    @SerialName("Status") val status: String? = null,
    @SerialName("SavedItemId") val savedItemId: String? = null,
) {
    val isPlayable: Boolean get() = status == "ready"
}

/**
 * Puts the links in a last row, after the [configuredRows] of the home page. There is no row without links.
 */
fun List<HomeRowLoadingState>.withLinksRow(
    configuredRows: Int,
    links: List<BaseItem>,
): List<HomeRowLoadingState> {
    val rows = take(configuredRows)
    return if (links.isEmpty()) {
        rows
    } else {
        rows +
            HomeRowLoadingState.Success(
                title = ResStringProvider(R.string.homeflix_links),
                items = links,
                showViewMore = false,
            )
    }
}
