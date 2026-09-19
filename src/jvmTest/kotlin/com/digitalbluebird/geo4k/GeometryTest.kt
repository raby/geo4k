package com.digitalbluebird.geo4k

import assertk.assertThat
import assertk.assertions.isCloseTo
import assertk.assertions.isEqualTo
import kotlin.test.Test

class GeometryTest {

    private val square = Polygon(listOf(Point(0.0, 0.0), Point(4.0, 0.0), Point(4.0, 4.0), Point(0.0, 4.0)))

    @Test
    fun `area is the shoelace area`() {
        assertThat(square.area()).isEqualTo(16.0)
        val triangle = Polygon(listOf(Point(0.0, 0.0), Point(4.0, 0.0), Point(0.0, 3.0)))
        assertThat(triangle.area()).isEqualTo(6.0) // 1/2 * base 4 * height 3
    }

    @Test
    fun `centroid is the area-weighted centre`() {
        assertThat(square.centroid().x).isCloseTo(2.0, 1e-9)
        assertThat(square.centroid().y).isCloseTo(2.0, 1e-9)
    }

    @Test
    fun `haversine matches a known one-degree distance`() {
        // One degree of latitude is ~111.2 km anywhere on the sphere.
        assertThat(haversineMetres(Point(0.0, 0.0), Point(0.0, 1.0))).isCloseTo(111_195.0, 50.0)
    }

    @Test
    fun `haversine is zero for a point to itself and is symmetric`() {
        val london = Point(-0.1278, 51.5074) // (lon, lat)
        val paris = Point(2.3522, 48.8566)
        assertThat(haversineMetres(london, london)).isCloseTo(0.0, 1e-6)
        assertThat(haversineMetres(london, paris)).isCloseTo(haversineMetres(paris, london), 1e-6)
    }
}
