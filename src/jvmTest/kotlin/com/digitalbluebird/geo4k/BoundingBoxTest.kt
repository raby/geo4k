package com.digitalbluebird.geo4k

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import kotlin.test.Test
import kotlin.test.assertFailsWith

class BoundingBoxTest {

    @Test
    fun `of computes the extent of the points`() {
        val box = BoundingBox.of(listOf(Point(1.0, 5.0), Point(-2.0, 3.0), Point(4.0, -1.0)))
        assertThat(box).isEqualTo(BoundingBox(-2.0, -1.0, 4.0, 5.0))
    }

    @Test
    fun `contains is inclusive of the edges`() {
        val box = BoundingBox(0.0, 0.0, 10.0, 10.0)
        assertThat(Point(5.0, 5.0) in box).isTrue()
        assertThat(Point(0.0, 10.0) in box).isTrue() // a corner counts
        assertThat(Point(11.0, 5.0) in box).isFalse()
    }

    @Test
    fun `intersects covers overlap, touching, and disjoint`() {
        val a = BoundingBox(0.0, 0.0, 4.0, 4.0)
        assertThat(a.intersects(BoundingBox(2.0, 2.0, 6.0, 6.0))).isTrue() // overlap
        assertThat(a.intersects(BoundingBox(4.0, 0.0, 8.0, 4.0))).isTrue() // touching edge
        assertThat(a.intersects(BoundingBox(5.0, 5.0, 9.0, 9.0))).isFalse() // disjoint
    }

    @Test
    fun `of requires at least one point`() {
        assertFailsWith<IllegalArgumentException> { BoundingBox.of(emptyList()) }
    }
}
