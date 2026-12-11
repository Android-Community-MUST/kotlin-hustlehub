package must.kdroiders.hustlehub.ui.features.map.domain.util

import must.kdroiders.hustlehub.ui.features.map.domain.model.MapPin
import must.kdroiders.hustlehub.ui.features.service.domain.model.ServiceAvailability
import must.kdroiders.hustlehub.ui.features.service.domain.model.ServiceCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MapPinSpreadTest {
    private fun pin(
        id: String,
        lat: Double,
        lng: Double,
        isPro: Boolean = false,
    ) = MapPin(
        serviceId = id,
        providerId = "provider-$id",
        providerName = "Provider $id",
        providerPhotoUrl = null,
        serviceTitle = "Service $id",
        category = ServiceCategory.TECH,
        availability = ServiceAvailability.AVAILABLE,
        averageRating = 4.5,
        lat = lat,
        lng = lng,
        isPro = isPro,
    )

    @Test
    fun `isolated pins keep exact original coordinates`() {
        val pins = listOf(
            pin("1", 0.1267, 37.7179),
            pin("2", 0.1300, 37.7210),
        )

        val spread = spreadOverlappingPins(pins)

        assertEquals(0.1267, spread[0].displayLat, 1e-9)
        assertEquals(37.7179, spread[0].displayLng, 1e-9)
        assertEquals(0.1300, spread[1].displayLat, 1e-9)
        assertEquals(37.7210, spread[1].displayLng, 1e-9)
    }

    @Test
    fun `thirteen colocated pins separate into distinct positions within max radius while preserving true lat lng`() {
        val baseLat = 0.12678
        val baseLng = 37.71798
        val pins = (1..13).map { i ->
            pin("svc-$i", baseLat, baseLng, isPro = i == 7)
        }

        val spread = spreadOverlappingPins(pins)

        val uniquePositions = spread.map { Pair(it.displayLat, it.displayLng) }.toSet()
        assertEquals(13, uniquePositions.size)

        spread.forEach { item ->
            assertEquals(baseLat, item.lat, 1e-9)
            assertEquals(baseLng, item.lng, 1e-9)
            val offsetMeters = distanceMeters(baseLat, baseLng, item.displayLat, item.displayLng)
            assertTrue("Offset $offsetMeters exceeded 46m cap", offsetMeters <= 46.0)
        }

        val proPin = spread.first { it.serviceId == "svc-7" }
        assertEquals(baseLat, proPin.displayLat, 1e-9)
        assertEquals(baseLng, proPin.displayLng, 1e-9)
    }

    @Test
    fun `spreadOverlappingPins is deterministic across repeated calls`() {
        val pins = (1..6).map { i -> pin("svc-$i", 0.12678, 37.71798) }

        val first = spreadOverlappingPins(pins)
        val second = spreadOverlappingPins(pins)

        assertEquals(first, second)
    }
}
