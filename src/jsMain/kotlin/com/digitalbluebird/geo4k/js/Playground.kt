@file:OptIn(kotlin.js.ExperimentalJsExport::class)

package com.digitalbluebird.geo4k.js

import com.digitalbluebird.geo4k.Geofence
import com.digitalbluebird.geo4k.Point
import com.digitalbluebird.geo4k.Polygon
import com.digitalbluebird.geo4k.Zone

/**
 * Browser entry points for the geo4k playground: JSON in, JSON out, so the boundary with JavaScript
 * stays small and stable. The demo calls these against the real library compiled to JS — the page is
 * the library running, not a re-implementation.
 *
 * The boundary is **total**: a polygon with fewer than three vertices (a zone mid-draw) yields an empty
 * answer rather than throwing, so an interactive caller never has to guard the library's `Polygon`
 * invariant itself.
 */

/**
 * Which zones contain the point (`x`, `y`)? [zonesJson] is a JSON array of zones, each shaped
 * `{"id": "...", "vertices": [[x, y], [x, y], ...]}`, optionally with `"holes": [[[x, y], ...], ...]`.
 * Zones with fewer than three vertices are ignored, as are holes with fewer than three.
 * Returns a JSON array of the ids whose polygon contains the point, e.g. `["congestion","ulez"]`.
 */
@JsExport
public fun containing(zonesJson: String, x: Double, y: Double): String {
    val hits = Geofence.of(parseZones(zonesJson)).containing(Point(x, y))
    return hits.joinToString(separator = ",", prefix = "[", postfix = "]") { jsonString(it.id) }
}

/** True if the polygon given by [verticesJson] (`[[x, y], ...]`) contains (`x`, `y`); false if it is not a polygon yet. */
@JsExport
public fun contains(verticesJson: String, x: Double, y: Double): Boolean {
    val polygon = polygonOrNull(parseVertices(verticesJson)) ?: return false
    return Point(x, y) in polygon
}

/**
 * Area and centroid of the polygon given by [verticesJson] (`[[x, y], ...]`). Returns
 * `{"area":<n>,"centroid":[cx,cy]}`; a ring of fewer than three vertices reports zero area.
 */
@JsExport
public fun polygonInfo(verticesJson: String): String {
    val polygon = polygonOrNull(parseVertices(verticesJson)) ?: return "{\"area\":0,\"centroid\":[0,0]}"
    val c = polygon.centroid()
    return "{\"area\":${polygon.area()},\"centroid\":[${c.x},${c.y}]}"
}

// --- tiny JSON glue; the library itself takes plain Kotlin values ---

private fun polygonOrNull(vertices: List<Point>): Polygon? =
    if (vertices.size >= 3) Polygon(vertices) else null

private fun parseZones(json: String): List<Zone> =
    JSON.parse<Array<dynamic>>(json).mapNotNull { z ->
        val vertices = pointsFrom(z.vertices)
        if (vertices.size < 3) return@mapNotNull null
        val rawHoles: dynamic = z.holes
        // `== null` on a dynamic is JavaScript's loose equality, so it also catches a missing field.
        val holes: List<List<Point>> = if (rawHoles == null) {
            emptyList()
        } else {
            rawHoles.unsafeCast<Array<dynamic>>().map { pointsFrom(it) }.filter { it.size >= 3 }
        }
        Zone(z.id.unsafeCast<String>(), Polygon(vertices, holes))
    }

private fun parseVertices(json: String): List<Point> = pointsFrom(JSON.parse(json))

private fun pointsFrom(raw: dynamic): List<Point> =
    raw.unsafeCast<Array<dynamic>>().map { Point(it[0].unsafeCast<Double>(), it[1].unsafeCast<Double>()) }

private fun jsonString(value: String): String =
    "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""
