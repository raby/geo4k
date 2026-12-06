package com.digitalbluebird.geo4k

import assertk.assertThat
import assertk.assertions.isCloseTo
import assertk.assertions.isEqualTo
import kotlin.random.Random
import kotlin.test.Test

// 0.3.0 (Q3): distance from a point to a zone's edge.
class BoundaryTest {

    private fun rect(x0: Double, y0: Double, x1: Double, y1: Double) =
        listOf(Point(x0, y0), Point(x1, y0), Point(x1, y1), Point(x0, y1))

    private val square = Polygon(rect(0.0, 0.0, 4.0, 4.0))
    private val frame = Polygon(rect(0.0, 0.0, 6.0, 6.0), listOf(rect(2.0, 2.0, 4.0, 4.0)))

    @Test
    fun `nearest boundary point, outside and inside`() {
        assertThat(square.nearestBoundaryPoint(Point(6.0, 1.0))).isEqualTo(Point(4.0, 1.0)) // beside an edge
        assertThat(square.nearestBoundaryPoint(Point(5.0, 5.0))).isEqualTo(Point(4.0, 4.0)) // past a corner
        assertThat(square.nearestBoundaryPoint(Point(1.0, 2.0))).isEqualTo(Point(0.0, 2.0)) // inside
        assertThat(square.nearestBoundaryPoint(Point(4.0, 3.0))).isEqualTo(Point(4.0, 3.0)) // on the edge
    }

    @Test
    fun `planar distance to the boundary`() {
        assertThat(square.distanceToBoundary(Point(7.0, 2.0))).isCloseTo(3.0, 1e-12)
        assertThat(square.distanceToBoundary(Point(7.0, 8.0))).isCloseTo(5.0, 1e-12) // 3-4-5 from the corner
        assertThat(square.distanceToBoundary(Point(1.0, 2.0))).isCloseTo(1.0, 1e-12)
        assertThat(square.distanceToBoundary(Point(0.0, 1.0))).isCloseTo(0.0, 1e-12)
    }

    @Test
    fun `a hole's edge counts as boundary`() {
        // In the ring, closer to the hole than to the outside.
        assertThat(frame.distanceToBoundary(Point(1.5, 3.0))).isCloseTo(0.5, 1e-12)
        assertThat(frame.nearestBoundaryPoint(Point(1.5, 3.0))).isEqualTo(Point(2.0, 3.0))
        // In the hole: outside the polygon, half a unit from the hole's edge.
        assertThat(frame.metresOutside(Point(3.0, 3.5))).isCloseTo(frame.metresToBoundary(Point(3.0, 3.5)), 1e-6)
    }

    @Test
    fun `metres outside is zero inside, haversine outside`() {
        val reserve = Polygon(rect(0.0, 0.0, 1.0, 1.0)) // a one-degree square at the equator
        assertThat(reserve.metresOutside(Point(0.5, 0.5))).isEqualTo(0.0)
        // One degree of latitude due north of the top edge: about 111.2 km.
        assertThat(reserve.metresOutside(Point(0.5, 2.0))).isCloseTo(111_195.0, 1.0)
        assertThat(reserve.metresOutside(Point(0.5, 2.0))).isCloseTo(haversineMetres(Point(0.5, 2.0), Point(0.5, 1.0)), 1e-6)
    }

    @Test
    fun `metres match a dense brute-force search at 60 degrees north`() {
        // At 60N a degree of longitude is half a degree of latitude, so the nearest point in raw degrees
        // is often the wrong one. A skewed quadrilateral, and random points around it.
        val ring = listOf(Point(10.0, 60.0), Point(10.6, 60.05), Point(10.5, 60.4), Point(9.9, 60.3))
        val zone = Polygon(ring)
        val boundary = (ring.indices).flatMap { i ->
            val a = ring[i]
            val b = ring[(i + 1) % ring.size]
            (0..4000).map { k -> val t = k / 4000.0; Point(a.x + t * (b.x - a.x), a.y + t * (b.y - a.y)) }
        }
        val random = Random(42)
        repeat(200) {
            val p = Point(9.5 + random.nextDouble() * 1.6, 59.8 + random.nextDouble() * 0.8)
            val bruteForce = boundary.minOf { haversineMetres(p, it) }
            // The brute force samples each edge every ~8 m, so it can overshoot by a few metres near an edge.
            assertThat(zone.metresToBoundary(p)).isCloseTo(bruteForce, maxOf(10.0, bruteForce * 0.005))
        }
    }
}
