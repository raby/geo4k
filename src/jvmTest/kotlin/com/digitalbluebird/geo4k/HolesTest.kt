package com.digitalbluebird.geo4k

import assertk.assertThat
import assertk.assertions.isCloseTo
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import kotlin.test.Test
import kotlin.test.assertFailsWith

// 0.2.0 (Q1): polygons with holes.
class HolesTest {

    private fun rect(x0: Double, y0: Double, x1: Double, y1: Double) =
        listOf(Point(x0, y0), Point(x1, y0), Point(x1, y1), Point(x0, y1))

    // A 6x6 square with a 2x2 hole in the middle, and a zone that exactly fills the hole.
    private val frame = Polygon(rect(0.0, 0.0, 6.0, 6.0), listOf(rect(2.0, 2.0, 4.0, 4.0)))
    private val filler = Polygon(rect(2.0, 2.0, 4.0, 4.0))

    @Test
    fun `a point in the hole is outside, a point in the ring is inside`() {
        assertThat(Point(3.0, 3.0) in frame).isFalse()
        assertThat(Point(1.0, 1.0) in frame).isTrue()
        assertThat(Point(5.0, 3.0) in frame).isTrue()
        assertThat(Point(7.0, 3.0) in frame).isFalse()
    }

    @Test
    fun `several holes each cut out their own area`() {
        val twoHoles = Polygon(rect(0.0, 0.0, 10.0, 4.0), listOf(rect(1.0, 1.0, 3.0, 3.0), rect(6.0, 1.0, 8.0, 3.0)))
        assertThat(Point(2.0, 2.0) in twoHoles).isFalse()
        assertThat(Point(7.0, 2.0) in twoHoles).isFalse()
        assertThat(Point(4.5, 2.0) in twoHoles).isTrue() // between the holes
        assertThat(twoHoles.area()).isEqualTo(40.0 - 4.0 - 4.0)
    }

    @Test
    fun `a hole wound either way gives the same answers`() {
        val reversed = Polygon(rect(0.0, 0.0, 6.0, 6.0), listOf(rect(2.0, 2.0, 4.0, 4.0).reversed()))
        for (p in listOf(Point(3.0, 3.0), Point(1.0, 1.0), Point(2.0, 3.0), Point(4.0, 3.0))) {
            assertThat(p in reversed, p.toString()).isEqualTo(p in frame)
        }
        assertThat(reversed.area()).isEqualTo(frame.area())
    }

    @Test
    fun `area subtracts the holes`() {
        assertThat(frame.area()).isEqualTo(36.0 - 4.0)
    }

    @Test
    fun `centroid is area-weighted, with the holes taken away`() {
        // A centred hole leaves the centroid where it was.
        assertThat(frame.centroid().x).isCloseTo(3.0, 1e-9)
        assertThat(frame.centroid().y).isCloseTo(3.0, 1e-9)
        // An off-centre unit hole at (2..3, 2..3) in a 4x4 square: (16 * 2 - 1 * 2.5) / 15.
        val offCentre = Polygon(rect(0.0, 0.0, 4.0, 4.0), listOf(rect(2.0, 2.0, 3.0, 3.0)))
        val expected = (16.0 * 2.0 - 1.0 * 2.5) / 15.0
        assertThat(offCentre.centroid().x).isCloseTo(expected, 1e-9)
        assertThat(offCentre.centroid().y).isCloseTo(expected, 1e-9)
    }

    @Test
    fun `a zone filling a hole tiles with the polygon around it, every point inside belonging to exactly one`() {
        // Every point strictly inside the outer square, including every point on the hole's edges and
        // corners, is in the frame or the filler, never both. Points on the outer edge may be in
        // neither, but never in both.
        var step = 0
        var x = -1.0
        while (x <= 7.0) {
            var y = -1.0
            while (y <= 7.0) {
                val p = Point(x, y)
                val inFrame = p in frame
                val inFiller = p in filler
                assertThat(inFrame && inFiller, "both at $p").isFalse()
                if (x > 0.0 && x < 6.0 && y > 0.0 && y < 6.0) {
                    assertThat(inFrame || inFiller, "neither at $p").isTrue()
                }
                y += 0.25
                step++
            }
            x += 0.25
        }
        assertThat(step).isEqualTo(33 * 33)
    }

    @Test
    fun `a geofence reports the hole's filler, not the polygon around it`() {
        val fence = Geofence.of(Zone("frame", frame), Zone("filler", filler))
        assertThat(fence.containing(Point(3.0, 3.0)).map { it.id }).isEqualTo(listOf("filler"))
        assertThat(fence.containing(Point(1.0, 3.0)).map { it.id }).isEqualTo(listOf("frame"))
    }

    @Test
    fun `a plain polygon is the same as one with no holes`() {
        val ring = rect(0.0, 0.0, 4.0, 4.0)
        assertThat(Polygon(ring)).isEqualTo(Polygon(ring, emptyList()))
        assertThat(Polygon(ring).holes).isEqualTo(emptyList())
    }

    @Test
    fun `a hole of fewer than three vertices is rejected`() {
        assertFailsWith<IllegalArgumentException> {
            Polygon(rect(0.0, 0.0, 4.0, 4.0), listOf(listOf(Point(1.0, 1.0), Point(2.0, 2.0))))
        }
    }
}
