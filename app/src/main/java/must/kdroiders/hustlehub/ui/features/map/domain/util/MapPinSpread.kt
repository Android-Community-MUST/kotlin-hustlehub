package must.kdroiders.hustlehub.ui.features.map.domain.util

import must.kdroiders.hustlehub.ui.features.map.domain.model.MapPin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

private const val EARTH_RADIUS_METERS = 6_371_000.0
private const val OVERLAP_THRESHOLD_METERS = 10.0
private const val GOLDEN_ANGLE_RADIANS = 2.399963229728653
private const val SPIRAL_STEP_METERS = 11.0
private const val MAX_SPIRAL_RADIUS_METERS = 45.0
private const val METERS_PER_DEGREE_LAT = 111_320.0

fun spreadOverlappingPins(pins: List<MapPin>): List<MapPin> {
    if (pins.size <= 1) return pins

    val visited = BooleanArray(pins.size)
    val result = MutableList(pins.size) { pins[it] }

    for (i in pins.indices) {
        if (visited[i]) continue
        visited[i] = true
        val groupIndices = mutableListOf(i)

        for (j in (i + 1) until pins.size) {
            if (visited[j]) continue
            if (distanceMeters(pins[i].lat, pins[i].lng, pins[j].lat, pins[j].lng) < OVERLAP_THRESHOLD_METERS) {
                visited[j] = true
                groupIndices.add(j)
            }
        }

        if (groupIndices.size <= 1) continue

        val sortedGroup = groupIndices.sortedWith(
            compareByDescending<Int> { pins[it].isPro }
                .thenBy { pins[it].serviceId },
        )

        val anchorLat = pins[sortedGroup.first()].lat
        val anchorLng = pins[sortedGroup.first()].lng
        val cosLat = cos(Math.toRadians(anchorLat)).coerceAtLeast(0.01)

        sortedGroup.forEachIndexed { ringIndex, originalIndex ->
            val pin = pins[originalIndex]
            if (ringIndex == 0) {
                result[originalIndex] = pin.copy(displayLat = pin.lat, displayLng = pin.lng)
            } else {
                val radius = min(MAX_SPIRAL_RADIUS_METERS, SPIRAL_STEP_METERS * sqrt(ringIndex.toDouble()))
                val angle = ringIndex * GOLDEN_ANGLE_RADIANS
                val dLat = (radius * sin(angle)) / METERS_PER_DEGREE_LAT
                val dLng = (radius * cos(angle)) / (METERS_PER_DEGREE_LAT * cosLat)
                result[originalIndex] = pin.copy(
                    displayLat = anchorLat + dLat,
                    displayLng = anchorLng + dLng,
                )
            }
        }
    }

    return result
}

internal fun distanceMeters(
    lat1: Double,
    lng1: Double,
    lat2: Double,
    lng2: Double,
): Double {
    val dLat = Math.toRadians(lat2 - lat1)
    val dLng = Math.toRadians(lng2 - lng1)
    val a = sin(dLat / 2).pow(2) +
        cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
        sin(dLng / 2).pow(2)
    return EARTH_RADIUS_METERS * 2 * atan2(sqrt(a), sqrt(1 - a))
}
