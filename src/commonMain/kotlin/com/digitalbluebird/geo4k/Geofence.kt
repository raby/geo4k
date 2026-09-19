package com.digitalbluebird.geo4k

import kotlin.math.ceil
import kotlin.math.sqrt

/**
 * A spatial index over many [Zone]s that answers "which zones contain this point?" quickly. Build it
 * once with [of]; each [containing] query bins the point to a grid cell and runs the exact
 * point-in-polygon test only on that cell's candidate zones, instead of every zone.
 *
 * The index is a uniform grid over the zones' combined bounding box (about one cell per zone). It is a
 * pruning aid, never a correctness shortcut: a zone is registered in every cell its bounding box
 * touches, so a query returns exactly the zones whose polygon contains the point — the same answer a
 * full scan gives, only faster (see the benchmark). A compiled [Geofence] is immutable and safe to
 * share across threads.
 */
public class Geofence private constructor(
    private val zones: List<Zone>,
    private val grid: Grid,
) {
    /** The zones whose polygon contains [point], in the order they were supplied to [of]. */
    public fun containing(point: Point): List<Zone> {
        // Allocate the result only once a zone actually matches — the common "point in no zone" query
        // (most of the map is outside every zone) returns the shared empty list with no allocation.
        var hits: MutableList<Zone>? = null
        for (zone in grid.candidates(point)) {
            if (point in zone.polygon) {
                (hits ?: ArrayList<Zone>(2).also { hits = it }).add(zone)
            }
        }
        return hits ?: emptyList()
    }

    /** How many zones the index holds. */
    public val size: Int get() = zones.size

    public companion object {
        /** Build an index over [zones]. */
        public fun of(zones: List<Zone>): Geofence = Geofence(zones, Grid.build(zones))

        /** Build an index over [zones]. */
        public fun of(vararg zones: Zone): Geofence = of(zones.asList())
    }
}

/**
 * A uniform grid binning zones by the cells their bounding box overlaps. Because [Polygon.contains]
 * implies the point is in the polygon's bounding box, which shares the query point's cell, the point's
 * cell always holds every zone that could contain it — so pruning to one cell never drops a match.
 */
private class Grid(
    private val box: BoundingBox,
    private val cols: Int,
    private val rows: Int,
    private val cellWidth: Double,
    private val cellHeight: Double,
    private val cells: Array<List<Zone>>,
) {
    fun candidates(point: Point): List<Zone> {
        if (point !in box) return emptyList()
        return cells[rowOf(point.y) * cols + colOf(point.x)]
    }

    private fun colOf(x: Double): Int = cellIndex(x, box.minX, cellWidth, cols)
    private fun rowOf(y: Double): Int = cellIndex(y, box.minY, cellHeight, rows)

    companion object {
        // Cap the axis resolution so a huge zone set can't allocate a runaway grid.
        private const val MAX_AXIS = 256

        fun build(zones: List<Zone>): Grid {
            if (zones.isEmpty()) {
                return Grid(BoundingBox(0.0, 0.0, 0.0, 0.0), 1, 1, 0.0, 0.0, arrayOf(emptyList()))
            }
            val box = zones.map { it.polygon.boundingBox }.reduce(BoundingBox::union)
            val axis = ceil(sqrt(zones.size.toDouble())).toInt().coerceIn(1, MAX_AXIS)
            val cols = if (box.maxX > box.minX) axis else 1
            val rows = if (box.maxY > box.minY) axis else 1
            val cellWidth = if (cols > 1) (box.maxX - box.minX) / cols else 0.0
            val cellHeight = if (rows > 1) (box.maxY - box.minY) / rows else 0.0

            val buckets = Array(cols * rows) { mutableListOf<Zone>() }
            for (zone in zones) {
                val zb = zone.polygon.boundingBox
                for (r in cellIndex(zb.minY, box.minY, cellHeight, rows)..cellIndex(zb.maxY, box.minY, cellHeight, rows)) {
                    for (c in cellIndex(zb.minX, box.minX, cellWidth, cols)..cellIndex(zb.maxX, box.minX, cellWidth, cols)) {
                        buckets[r * cols + c].add(zone)
                    }
                }
            }
            // Empty cells share the singleton empty list rather than each retaining an empty ArrayList.
            return Grid(box, cols, rows, cellWidth, cellHeight, Array(buckets.size) { buckets[it].ifEmpty { emptyList() } })
        }

        private fun cellIndex(coord: Double, min: Double, cell: Double, count: Int): Int =
            if (cell <= 0.0) 0 else ((coord - min) / cell).toInt().coerceIn(0, count - 1)
    }
}
