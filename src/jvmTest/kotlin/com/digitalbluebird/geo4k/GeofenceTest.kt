package com.digitalbluebird.geo4k

import assertk.assertThat
import assertk.assertions.containsExactlyInAnyOrder
import assertk.assertions.hasSize
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import kotlin.random.Random
import kotlin.test.Test

class GeofenceTest {

    private fun square(id: String, x: Double, y: Double, size: Double) = Zone(
        id,
        Polygon(listOf(Point(x, y), Point(x + size, y), Point(x + size, y + size), Point(x, y + size))),
    )

    @Test
    fun `containing returns the zone a point falls in`() {
        val fence = Geofence.of(square("a", 0.0, 0.0, 4.0), square("b", 10.0, 10.0, 4.0))
        assertThat(fence.containing(Point(2.0, 2.0)).map { it.id }).isEqualTo(listOf("a"))
        assertThat(fence.containing(Point(12.0, 12.0)).map { it.id }).isEqualTo(listOf("b"))
    }

    @Test
    fun `a point outside every zone matches nothing`() {
        val fence = Geofence.of(square("a", 0.0, 0.0, 4.0), square("b", 10.0, 10.0, 4.0))
        assertThat(fence.containing(Point(100.0, 100.0))).isEmpty() // outside the overall grid
        assertThat(fence.containing(Point(7.0, 7.0))).isEmpty() // inside the grid, between the zones
    }

    @Test
    fun `overlapping zones both match`() {
        val fence = Geofence.of(square("a", 0.0, 0.0, 6.0), square("b", 4.0, 4.0, 6.0))
        // (5,5) is inside both squares (a spans 0..6, b spans 4..10)
        assertThat(fence.containing(Point(5.0, 5.0)).map { it.id }).containsExactlyInAnyOrder("a", "b")
    }

    @Test
    fun `a point on an edge shared by two tiled zones matches exactly one through the index`() {
        val fence = Geofence.of(
            Zone("left", Polygon(listOf(Point(0.0, 0.0), Point(2.0, 0.0), Point(2.0, 2.0), Point(0.0, 2.0)))),
            Zone("right", Polygon(listOf(Point(2.0, 0.0), Point(4.0, 0.0), Point(4.0, 2.0), Point(2.0, 2.0)))),
        )
        assertThat(fence.containing(Point(2.0, 1.0))).hasSize(1) // the no-double-count guarantee, end to end
    }

    @Test
    fun `the index agrees with a brute-force scan on random zones and points (property)`() {
        val rng = Random(42)
        val zones = List(200) {
            square("z$it", rng.nextDouble(0.0, 100.0), rng.nextDouble(0.0, 100.0), rng.nextDouble(1.0, 15.0))
        }
        val fence = Geofence.of(zones)
        repeat(2000) {
            val point = Point(rng.nextDouble(-10.0, 110.0), rng.nextDouble(-10.0, 110.0))
            val indexed = fence.containing(point).toSet()
            val bruteForce = zones.filter { point in it.polygon }.toSet()
            assertThat(indexed).isEqualTo(bruteForce) // the grid must never drop or invent a match
        }
    }
}
