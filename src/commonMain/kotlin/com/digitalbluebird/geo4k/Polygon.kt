package com.digitalbluebird.geo4k

import kotlin.math.abs

/**
 * A polygon: an outer ring of [vertices], optionally with [holes] cut out of it. Every ring is
 * **implicitly closed** (the last vertex connects back to the first), so do not repeat the first point
 * at the end; each ring needs at least three vertices. Edges are straight lines in the plane (geo4k is
 * planar, not geodesic).
 *
 * Each hole should lie inside the outer ring, and holes should not overlap one another; geo4k does not
 * check this (it would cost far more than the query). Rings may be convex or concave and wound either
 * way. Self-intersecting rings are accepted, but their "inside" follows the even-odd rule below rather
 * than any winding convention.
 */
public data class Polygon(
    public val vertices: List<Point>,
    public val holes: List<List<Point>>,
) {
    /** A polygon with no holes: just the outer ring. */
    public constructor(vertices: List<Point>) : this(vertices, emptyList())

    init {
        require(vertices.size >= 3) { "a polygon needs at least 3 vertices, got ${vertices.size}" }
        holes.forEachIndexed { i, hole ->
            require(hole.size >= 3) { "hole $i needs at least 3 vertices, got ${hole.size}" }
        }
    }

    /**
     * The polygon's axis-aligned bounding box: the outer ring's, since the holes lie inside it. Computed
     * once and reused (also the spatial-index key).
     */
    public val boundingBox: BoundingBox by lazy { BoundingBox.of(vertices) }

    /**
     * Whether [point] lies inside this polygon, by **ray casting** (the even-odd rule): count how many
     * times a ray from the point crosses the edges of every ring, outer and holes alike. Odd means
     * inside, which is "inside the outer ring and in no hole" when the holes lie inside the ring. A
     * cheap [boundingBox] reject runs first.
     *
     * Boundary handling is deterministic through a half-open comparison on the y-axis, so a point lying
     * on an edge shared by two edge-to-edge polygons falls inside exactly one of them (no double count).
     * Because holes are counted the same way, that also holds between a polygon and a zone that fills
     * one of its holes. This is what makes "which of these tiled zones contains the point" well-defined.
     */
    public operator fun contains(point: Point): Boolean {
        if (point !in boundingBox) return false
        var inside = crossesOddly(vertices, point)
        for (hole in holes) {
            if (crossesOddly(hole, point)) inside = !inside
        }
        return inside
    }

    /** The polygon's area by the shoelace formula: the outer ring's, minus its holes' (planar, units squared). */
    public fun area(): Double = abs(twiceSignedArea(vertices)) / 2.0 - holes.sumOf { abs(twiceSignedArea(it)) / 2.0 }

    /**
     * The polygon's area-weighted centroid (planar): the outer ring's centroid with each hole's area
     * taken away. A degenerate, zero-area polygon falls back to its first vertex.
     */
    public fun centroid(): Point {
        if (holes.isEmpty()) {
            // Exactly the 0.1.0 computation for a plain polygon.
            val twice = twiceSignedArea(vertices)
            return if (twice == 0.0) vertices.first() else ringCentroid(vertices, twice)
        }
        var area = 0.0
        var mx = 0.0 // area-weighted sums of the ring centroids
        var my = 0.0
        val rings = listOf(vertices) + holes
        for ((index, ring) in rings.withIndex()) {
            val twice = twiceSignedArea(ring)
            if (twice == 0.0) continue
            val sign = if (index == 0) 1.0 else -1.0 // holes subtract
            val ringArea = sign * abs(twice) / 2.0
            val c = ringCentroid(ring, twice)
            area += ringArea
            mx += ringArea * c.x
            my += ringArea * c.y
        }
        if (area == 0.0) return vertices.first()
        return Point(mx / area, my / area)
    }

    private companion object {
        /** Even-odd crossings of a horizontal ray from [point] with [ring]'s edges: true when odd. */
        fun crossesOddly(ring: List<Point>, point: Point): Boolean {
            var odd = false
            var j = ring.size - 1
            for (i in ring.indices) {
                val vi = ring[i]
                val vj = ring[j]
                // The edge (vj -> vi) straddles the point's horizontal ray iff exactly one endpoint is
                // above it. The `>` (not `>=`) is the half-open rule that makes shared edges belong to one
                // polygon.
                if ((vi.y > point.y) != (vj.y > point.y)) {
                    val xCrossing = (vj.x - vi.x) * (point.y - vi.y) / (vj.y - vi.y) + vi.x
                    if (point.x < xCrossing) odd = !odd
                }
                j = i
            }
            return odd
        }

        /** Twice the ring's signed area (positive when wound anticlockwise in a y-up plane). */
        fun twiceSignedArea(ring: List<Point>): Double {
            var sum = 0.0
            val n = ring.size
            for (i in 0 until n) {
                val a = ring[i]
                val b = ring[(i + 1) % n]
                sum += a.x * b.y - b.x * a.y
            }
            return sum
        }

        /** The centroid of a single ring whose doubled signed area is [twiceArea] (non-zero). */
        fun ringCentroid(ring: List<Point>, twiceArea: Double): Point {
            var cx = 0.0
            var cy = 0.0
            val n = ring.size
            for (i in 0 until n) {
                val a = ring[i]
                val b = ring[(i + 1) % n]
                val cross = a.x * b.y - b.x * a.y
                cx += (a.x + b.x) * cross
                cy += (a.y + b.y) * cross
            }
            val factor = 1.0 / (3.0 * twiceArea)
            return Point(cx * factor, cy * factor)
        }
    }
}
