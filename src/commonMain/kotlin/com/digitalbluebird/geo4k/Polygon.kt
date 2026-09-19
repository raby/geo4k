package com.digitalbluebird.geo4k

/**
 * A simple polygon: an ordered ring of [vertices]. The ring is **implicitly closed** — the last vertex
 * connects back to the first — so do not repeat the first point at the end. At least three vertices are
 * required. Edges are straight lines in the plane (geo4k is planar, not geodesic).
 *
 * The polygon may be convex or concave; self-intersecting rings are accepted but their "inside" follows
 * the even-odd rule below rather than any winding convention.
 */
public data class Polygon(public val vertices: List<Point>) {
    init {
        require(vertices.size >= 3) { "a polygon needs at least 3 vertices, got ${vertices.size}" }
    }

    /** The polygon's axis-aligned bounding box, computed once and reused (also the spatial-index key). */
    public val boundingBox: BoundingBox by lazy { BoundingBox.of(vertices) }

    /**
     * Whether [point] lies inside this polygon, by **ray casting** (the even-odd rule): count how many
     * times a ray from the point crosses the ring's edges — odd means inside. A cheap [boundingBox]
     * reject runs first.
     *
     * Boundary handling is deterministic through a half-open comparison on the y-axis, so a point lying
     * on an edge shared by two edge-to-edge polygons falls inside exactly one of them (no double count) —
     * which is what makes "which of these tiled zones contains the point" well-defined.
     */
    public operator fun contains(point: Point): Boolean {
        if (point !in boundingBox) return false
        var inside = false
        var j = vertices.size - 1
        for (i in vertices.indices) {
            val vi = vertices[i]
            val vj = vertices[j]
            // The edge (vj -> vi) straddles the point's horizontal ray iff exactly one endpoint is above
            // it. The `>` (not `>=`) is the half-open rule that makes shared edges belong to one polygon.
            if ((vi.y > point.y) != (vj.y > point.y)) {
                val xCrossing = (vj.x - vi.x) * (point.y - vi.y) / (vj.y - vi.y) + vi.x
                if (point.x < xCrossing) inside = !inside
            }
            j = i
        }
        return inside
    }
}
