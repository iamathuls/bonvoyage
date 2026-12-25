package com.iamathuls.bonvoyage

import android.text.Html
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

internal data class VesselImageResult(
    val imageUrl: String,
    val credit: String,
    val pageUrl: String
)

private const val COMMONS_API = "https://commons.wikimedia.org/w/api.php"

internal fun findVesselImage(imo: String, vesselName: String): VesselImageResult? {
    val byImo = searchCommonsForVessel("filetype:bitmap \"IMO $imo\"", imo, vesselName, true)
    if (byImo != null) return byImo
    return searchCommonsForVessel("filetype:bitmap \"$vesselName\"", imo, vesselName, false)
}

private fun searchCommonsForVessel(
    searchQuery: String,
    imo: String,
    vesselName: String,
    requireImo: Boolean
): VesselImageResult? {
    val encodedQuery = URLEncoder.encode(searchQuery, "UTF-8")
    val requestUrl = URL(
        "$COMMONS_API?action=query&generator=search&gsrsearch=$encodedQuery&gsrnamespace=6&gsrlimit=15" +
            "&prop=imageinfo&iiprop=url%7Cextmetadata&iiurlwidth=1400&format=json&formatversion=2"
    )
    val connection = (requestUrl.openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 12000
        readTimeout = 15000
        setRequestProperty("Accept", "application/json")
        setRequestProperty("User-Agent", "BonVoyage Android vessel tracker")
    }
    try {
        val code = connection.responseCode
        if (code !in 200..299) return null
        val body = connection.inputStream.bufferedReader().use { it.readText() }
        val pages = JSONObject(body).optJSONObject("query")?.optJSONArray("pages") ?: return null
        val normalizedName = normalizeVesselMatch(vesselName)
        if (!requireImo && normalizedName.length < 4) return null

        for (index in 0 until pages.length()) {
            val page = pages.optJSONObject(index) ?: continue
            val imageInfo = page.optJSONArray("imageinfo")?.optJSONObject(0) ?: continue
            val mime = imageInfo.optString("mime")
            if (!mime.startsWith("image/") || mime == "image/svg+xml") continue

            val metadata = imageInfo.optJSONObject("extmetadata") ?: JSONObject()
            val description = metadataText(metadata, "ImageDescription")
            val artist = metadataText(metadata, "Artist")
                .ifBlank { metadataText(metadata, "Credit") }
                .ifBlank { "Wikimedia Commons contributor" }
            val license = metadataText(metadata, "LicenseShortName")
            val title = page.optString("title").replace('_', ' ')
            val searchableText = normalizeVesselMatch("$title $description $artist")
            val isVerified = if (requireImo) {
                Regex("(?<!\\d)$imo(?!\\d)").containsMatchIn(searchableText)
            } else {
                searchableText.contains(normalizedName)
            }
            if (!isVerified) continue

            val imageUrl = imageInfo.optString("thumburl").ifBlank { imageInfo.optString("url") }
            val pageUrl = imageInfo.optString("descriptionurl")
            if (imageUrl.isBlank() || pageUrl.isBlank()) continue
            val credit = listOf(artist, license).filter { it.isNotBlank() }.joinToString(" · ")
            return VesselImageResult(imageUrl, credit, pageUrl)
        }
        return null
    } finally {
        connection.disconnect()
    }
}

private fun metadataText(metadata: JSONObject, key: String): String {
    val raw = metadata.optJSONObject(key)?.optString("value").orEmpty()
    return Html.fromHtml(raw, Html.FROM_HTML_MODE_LEGACY).toString()
        .replace(Regex("\\s+"), " ")
        .trim()
}

private fun normalizeVesselMatch(value: String): String =
    value.lowercase(Locale.ROOT)
        .replace('_', ' ')
        .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
        .trim()
        .replace(Regex("\\s+"), " ")
