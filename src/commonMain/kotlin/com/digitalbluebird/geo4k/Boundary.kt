package com.digitalbluebird.geo4k

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sqrt

// 0.3.0 (Q3): how far a point is from a zone's edge ("you are 140 m outside the reserve").

/**
 * The point on this polygon's boundary closest to [point], in the plane: on the outer ring or on a hole's
 * ring, whichever is nearer. For a point on the boundary it is the point itself.
 */
public fun Polygon.nearestBoundaryPoint(point: Point): Point = nearestOnRings(this, point, xScale = 1.0)

/**
 * The planar distance from [point] to this polygon's boundary (outer ring or holes), in the polygon's own
 * units; 0 on the boundary. It is the same from inside or outside: combine it with `point in polygon`
 * for a signed distance.
 */
public fun Polygon.distanceToBoundary(point: Point): Double {
    val nearest = nearestBoundaryPoint(point)
    val dx = point.x - nearest.x
    val dy = point.y - nearest.y
    return sqrt(dx * dx + dy * dy)
}

/**
 * The distance in **metres** from [point] to this polygon's boundary, for longitude/latitude coordinates
 * ([Point.x] = longitude, [Point.y] = latitude, in degrees), inside or outside.
 *
 * A degree of longitude is shorter than a degree of latitude by `cos(latitude)`, so the nearest boundary
 * point in raw degrees can be the wrong one. This finds it in a plane scaled by `cos` of the query
 * point's latitude (an equirectangular projection centred on the point), then measures to it with
 * [haversineMetres]. That matches a dense brute-force search to well under a percent at city and
 * regional scale; edges crossing the antimeridian are not handled, as elsewhere in geo4k.
 */
public fun Polygon.metresToBoundary(point: Point): Double {
    val scale = max(cos(point.y * PI / 180.0), MIN_SCALE) // guard the poles, where cos -> 0
    return haversineMetres(point, nearestOnRings(this, point, scale))
}

/**
 * How far [point] is **outside** this polygon, in metres (for longitude/latitude coordinates): 0 when it
 * is inside (or on the boundary), otherwise [metresToBoundary]. A point in a hole is outside, and
 * measures to the hole's edge.
 */
public fun Polygon.metresOutside(point: Point): Double = if (point in this) 0.0 else metresToBoundary(point)

private const val MIN_SCALE = 1e-9

/**
 * The closest point to [point] over every edge of every ring, computed with x stretched by [xScale]
 * (1 for plain planar distance). The result is in the polygon's own, unscaled coordinates.
 */
private fun nearestOnRings(polygon: Polygon, point: Point, xScale: Double): Point {
    var best = polygon.vertices.first()
    var bestSquared = Double.POSITIVE_INFINITY
    for (ring in listOf(polygon.vertices) + polygon.holes) {
        var j = ring.size - 1
        for (i in ring.indices) {
            val a = ring[j]
            val b = ring[i]
            // Project onto the segment a-b in the scaled plane: t is the clamped fraction along it.
            val ex = (b.x - a.x) * xScale
            val ey = b.y - a.y
            val px = (point.x - a.x) * xScale
            val py = point.y - a.y
            val lengthSquared = ex * ex + ey * ey
            val t = if (lengthSquared == 0.0) 0.0 else ((px * ex + py * ey) / lengthSquared).coerceIn(0.0, 1.0)
            val dx = px - t * ex
            val dy = py - t * ey
            val squared = dx * dx + dy * dy
            if (squared < bestSquared) {
                bestSquared = squared
                best = Point(a.x + t * (b.x - a.x), a.y + t * (b.y - a.y))
            }
            j = i
        }
    }
    return best
}
