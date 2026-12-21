package com.redpantyhose.messages_minus.data

import java.util.Locale

/**
 * Which map a shared location opens in.
 *
 * Every provider sends an https link: the `geo:` URI the app used to send is
 * not made tappable by most messaging apps, while a web link is, and it still
 * opens in a browser when the recipient lacks the app. [storage] is what the setting keeps,
 * so renaming an entry never changes a saved choice.
 */
enum class MapProvider(val storage: String, val brand: String?) {
    OPEN_STREET_MAP("osm", "OpenStreetMap"),
    GOOGLE_MAPS("google", "Google Maps"),
    APPLE_MAPS("apple", "Apple Maps"),
    BING_MAPS("bing", "Bing Maps"),
    /** The user's own link, from [MapLinks.LAT] and [MapLinks.LON] in a template. */
    CUSTOM("custom", null);

    companion object {
        val DEFAULT = OPEN_STREET_MAP

        fun fromStorage(value: String?): MapProvider =
            entries.firstOrNull { it.storage == value } ?: DEFAULT
    }
}

object MapLinks {

    /** Zoom for providers that take one: a street with its neighbours. */
    internal const val ZOOM = 17

    /**
     * Five decimals is about 1.1 m: street level, without advertising more
     * precision than a phone fix has.
     */
    internal const val DECIMALS = 5

    internal fun coordinate(value: Double): String =
        String.format(Locale.ROOT, "%.${DECIMALS}f", value)

    const val LAT = "{lat}"
    const val LON = "{lon}"

    /** A template is usable once it carries both variables. */
    fun isValidTemplate(template: String): Boolean {
        val clean = template.trim()
        return clean.contains(LAT) && clean.contains(LON) && clean.none(Char::isWhitespace)
    }

    /**
     * The link for [provider]. An unusable [template] for [MapProvider.CUSTOM]
     * falls back to the default provider rather than sending a broken link.
     */
    fun link(
        provider: MapProvider,
        latitude: Double,
        longitude: Double,
        template: String = ""
    ): String {
        val lat = coordinate(latitude)
        val lon = coordinate(longitude)
        return when (provider) {
            MapProvider.CUSTOM ->
                if (isValidTemplate(template)) {
                    template.trim().replace(LAT, lat).replace(LON, lon)
                } else {
                    link(MapProvider.DEFAULT, latitude, longitude)
                }
            MapProvider.OPEN_STREET_MAP ->
                "https://www.openstreetmap.org/?mlat=$lat&mlon=$lon#map=$ZOOM/$lat/$lon"
            MapProvider.GOOGLE_MAPS -> "https://maps.google.com/?q=$lat,$lon"
            MapProvider.APPLE_MAPS -> "https://maps.apple.com/?ll=$lat,$lon&q=$lat,$lon"
            MapProvider.BING_MAPS ->
                "https://www.bing.com/maps?cp=$lat~$lon&lvl=$ZOOM&sp=point.${lat}_${lon}_"
        }
    }
}
