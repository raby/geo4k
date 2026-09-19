package com.digitalbluebird.geo4k

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import kotlin.test.Test
import kotlin.test.assertFailsWith

class PolygonTest {

    private val square = Polygon(listOf(Point(0.0, 0.0), Point(4.0, 0.0), Point(4.0, 4.0), Point(0.0, 4.0)))

    @Test
    fun `a point well inside is contained`() {
        assertThat(Point(2.0, 2.0) in square).isTrue()
    }

    @Test
    fun `a point outside the ring is not contained`() {
        assertThat(Point(5.0, 2.0) in square).isFalse()
        assertThat(Point(2.0, -1.0) in square).isFalse()
    }

    @Test
    fun `a point far outside is rejected by the bounding box`() {
        // Same answer as the full scan, reached cheaply — the box reject short-circuits before ray casting.
        assertThat(Point(1000.0, 1000.0) in square).isFalse()
        assertThat(Point(1000.0, 1000.0) in square.boundingBox).isFalse()
    }

    @Test
    fun `a concave polygon excludes points in its notch`() {
        // A square with a V-notch cut from the top edge down to the centre (3,3).
        val notched = Polygon(
            listOf(Point(0.0, 0.0), Point(6.0, 0.0), Point(6.0, 6.0), Point(3.0, 3.0), Point(0.0, 6.0)),
        )
        assertThat(Point(3.0, 1.0) in notched).isTrue() // solid part, below the notch tip
        assertThat(Point(1.0, 1.0) in notched).isTrue() // solid part, bottom-left
        assertThat(Point(3.0, 5.0) in notched).isFalse() // inside the notch → outside the polygon
    }

    @Test
    fun `a point on an edge shared by two tiled zones belongs to exactly one`() {
        // The guarantee that makes "which zone contains this point" well-defined: no double counting.
        val left = Polygon(listOf(Point(0.0, 0.0), Point(2.0, 0.0), Point(2.0, 2.0), Point(0.0, 2.0)))
        val right = Polygon(listOf(Point(2.0, 0.0), Point(4.0, 0.0), Point(4.0, 2.0), Point(2.0, 2.0)))
        val onSharedEdge = Point(2.0, 1.0)
        assertThat((onSharedEdge in left) && (onSharedEdge in right)).isFalse() // never both
        assertThat((onSharedEdge in left) || (onSharedEdge in right)).isTrue() // always exactly one
    }

    @Test
    fun `a triangle contains and excludes as expected`() {
        val triangle = Polygon(listOf(Point(0.0, 0.0), Point(4.0, 0.0), Point(2.0, 4.0)))
        assertThat(Point(2.0, 1.0) in triangle).isTrue()
        assertThat(Point(0.5, 3.0) in triangle).isFalse() // outside the sloping left edge
    }

    @Test
    fun `the bounding box is the extent of the vertices`() {
        assertThat(square.boundingBox).isEqualTo(BoundingBox(0.0, 0.0, 4.0, 4.0))
    }

    @Test
    fun `a ring of fewer than three vertices is rejected`() {
        assertFailsWith<IllegalArgumentException> { Polygon(listOf(Point(0.0, 0.0), Point(1.0, 1.0))) }
    }
}
