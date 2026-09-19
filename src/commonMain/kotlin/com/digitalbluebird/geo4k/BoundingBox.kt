package com.digitalbluebird.geo4k

/**
 * An axis-aligned bounding box, [minX]..[maxX] by [minY]..[maxY]. Used as a cheap first test before an
 * exact [Polygon.contains] (a point outside the box cannot be inside the polygon) and as the key the
 * spatial index bins polygons by.
 */
public data class BoundingBox(
    val minX: Double,
    val minY: Double,
    val maxX: Double,
    val maxY: Double,
) {
    /** Whether [point] lies within this box, edges inclusive. Explicit comparisons: no range allocation. */
    public operator fun contains(point: Point): Boolean =
        point.x >= minX && point.x <= maxX && point.y >= minY && point.y <= maxY

    /** Whether this box overlaps [other] at all (touching edges count as overlap). */
    public fun intersects(other: BoundingBox): Boolean =
        minX <= other.maxX && maxX >= other.minX && minY <= other.maxY && maxY >= other.minY

    /** The smallest box containing both this box and [other]. */
    public fun union(other: BoundingBox): BoundingBox = BoundingBox(
        minOf(minX, other.minX),
        minOf(minY, other.minY),
        maxOf(maxX, other.maxX),
        maxOf(maxY, other.maxY),
    )

    public companion object {
        /** The smallest box containing every point in [points]. Requires at least one point. */
        public fun of(points: Collection<Point>): BoundingBox {
            require(points.isNotEmpty()) { "a bounding box needs at least one point" }
            var minX = Double.POSITIVE_INFINITY
            var minY = Double.POSITIVE_INFINITY
            var maxX = Double.NEGATIVE_INFINITY
            var maxY = Double.NEGATIVE_INFINITY
            for (p in points) {
                if (p.x < minX) minX = p.x
                if (p.x > maxX) maxX = p.x
                if (p.y < minY) minY = p.y
                if (p.y > maxY) maxY = p.y
            }
            return BoundingBox(minX, minY, maxX, maxY)
        }
    }
}
