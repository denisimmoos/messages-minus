package com.redpantyhose.messages_minus.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Location tile sends a tappable map link from the provider picked in Settings. */
class MapLinksTest {

    @Test
    fun openStreetMapIsTheDefault() {
        assertEquals(MapProvider.OPEN_STREET_MAP, MapProvider.DEFAULT)
        assertEquals(MapProvider.OPEN_STREET_MAP, MapProvider.fromStorage(null))
        assertEquals(MapProvider.OPEN_STREET_MAP, MapProvider.fromStorage("unknown"))
    }

    @Test
    fun theFourProvidersThenYourOwnLink() {
        assertEquals(
            listOf("OpenStreetMap", "Google Maps", "Apple Maps", "Bing Maps", null),
            MapProvider.entries.map { it.brand }
        )
    }

    @Test
    fun aSavedChoiceRoundTrips() {
        MapProvider.entries.forEach {
            assertEquals(it, MapProvider.fromStorage(it.storage))
        }
    }

    @Test
    fun eachProviderBuildsItsLink() {
        assertEquals(
            "https://www.openstreetmap.org/?mlat=47.37690&mlon=8.54170#map=17/47.37690/8.54170",
            MapLinks.link(MapProvider.OPEN_STREET_MAP, 47.3769, 8.5417)
        )
        assertEquals(
            "https://maps.google.com/?q=47.37690,8.54170",
            MapLinks.link(MapProvider.GOOGLE_MAPS, 47.3769, 8.5417)
        )
        assertEquals(
            "https://maps.apple.com/?ll=47.37690,8.54170&q=47.37690,8.54170",
            MapLinks.link(MapProvider.APPLE_MAPS, 47.3769, 8.5417)
        )
        assertEquals(
            "https://www.bing.com/maps?cp=47.37690~8.54170&lvl=17&sp=point.47.37690_8.54170_",
            MapLinks.link(MapProvider.BING_MAPS, 47.3769, 8.5417)
        )
    }

    @Test
    fun aCustomTemplateFillsBothVariables() {
        assertEquals(
            "https://example.org/map?lat=47.37690&lon=8.54170&z=17",
            MapLinks.link(
                MapProvider.CUSTOM, 47.3769, 8.5417,
                " https://example.org/map?lat={lat}&lon={lon}&z=17 "
            )
        )
        assertEquals(
            "geo:47.37690,8.54170",
            MapLinks.link(MapProvider.CUSTOM, 47.3769, 8.5417, "geo:{lat},{lon}")
        )
    }

    @Test
    fun aTemplateNeedsBothVariablesAndNoSpaces() {
        assertTrue(MapLinks.isValidTemplate("https://x.org/{lat}/{lon}"))
        assertFalse(MapLinks.isValidTemplate("https://x.org/{lat}"))
        assertFalse(MapLinks.isValidTemplate("https://x.org/{lon}"))
        assertFalse(MapLinks.isValidTemplate(""))
        assertFalse(MapLinks.isValidTemplate("https://x.org/{lat} {lon}"))
    }

    @Test
    fun anUnusableTemplateFallsBackToOpenStreetMap() {
        assertEquals(
            MapLinks.link(MapProvider.OPEN_STREET_MAP, 1.0, 2.0),
            MapLinks.link(MapProvider.CUSTOM, 1.0, 2.0, "https://x.org/{lat}")
        )
    }

    @Test
    fun noBuiltInProviderSendsAGeoLinkAnymore() {
        MapProvider.entries.filter { it != MapProvider.CUSTOM }.forEach {
            assertTrue(MapLinks.link(it, 1.0, 2.0).startsWith("https://"))
        }
    }

    @Test
    fun coordinatesAreRoundedToFiveDecimals() {
        assertEquals(5, MapLinks.DECIMALS)
        val link = MapLinks.link(MapProvider.GOOGLE_MAPS, 1.23456789, 2.0)
        assertEquals("https://maps.google.com/?q=1.23457,2.00000", link)
        assertFalse(link.contains("1.234568"))
    }

    @Test
    fun signsAndZeroSurviveRounding() {
        assertEquals(
            "https://maps.google.com/?q=-33.86882,151.20929",
            MapLinks.link(MapProvider.GOOGLE_MAPS, -33.868820, 151.209290)
        )
        assertEquals(
            "https://maps.google.com/?q=0.00000,0.00000",
            MapLinks.link(MapProvider.GOOGLE_MAPS, 0.0, 0.0)
        )
    }
}
