package com.digitalbluebird.geo4k

import kotlin.jvm.JvmOverloads
import kotlin.jvm.JvmStatic

// 0.3.0 (Q2): GeoJSON import, without a JSON dependency: a small RFC 8259 parser below feeds the
// RFC 7946 geometry rules, so geo4k stays pure Kotlin stdlib on every target.

/** A GeoJSON document that is not valid JSON, or not GeoJSON geo4k can turn into zones. */
public class GeoJsonException(message: String) : IllegalArgumentException(message)

/** Reads GeoJSON polygons into geo4k [Zone]s. */
public object GeoJson {

    /**
     * The zones in a GeoJSON document: a `FeatureCollection`, a single `Feature`, or a bare `Polygon` or
     * `MultiPolygon` geometry.
     *
     * - Coordinates are `[longitude, latitude]` (any altitude is ignored), so they map straight onto
     *   [Point.x] and [Point.y]. GeoJSON repeats a ring's first position at its end; geo4k rings are
     *   implicitly closed, so the repeat is dropped (an unclosed ring is accepted too). A polygon's first
     *   ring is its outer boundary and the rest are holes.
     * - A zone's id is the feature's [idProperty] (from `properties`) when given and present, else the
     *   feature's own `id`, else `feature-N` for the Nth feature (from 0); a bare geometry is `geometry`.
     *   Numeric ids are written without a trailing `.0`.
     * - A `MultiPolygon` becomes one zone per part, `id#1`, `id#2` and so on (just `id` if it has one).
     * - Any other geometry (a `Point`, a `LineString`, a `GeometryCollection`, or none) is an error, as
     *   zones are areas; pass [ignoreOtherGeometries] to skip such features instead.
     *
     * @throws GeoJsonException naming the offset of a JSON syntax error, or the feature and what is wrong.
     */
    @JvmStatic
    @JvmOverloads
    public fun zones(json: String, idProperty: String? = null, ignoreOtherGeometries: Boolean = false): List<Zone> {
        val root = JsonParser(json).parseDocument() as? Map<*, *>
            ?: throw GeoJsonException("a GeoJSON document must be a JSON object")
        return when (val type = root["type"]) {
            "FeatureCollection" -> {
                val features = root["features"] as? List<*>
                    ?: throw GeoJsonException("a FeatureCollection needs a \"features\" array")
                features.flatMapIndexed { index, feature ->
                    val f = feature as? Map<*, *> ?: throw GeoJsonException("feature $index is not an object")
                    featureZones(f, index, idProperty, ignoreOtherGeometries)
                }
            }
            "Feature" -> featureZones(root, 0, idProperty, ignoreOtherGeometries)
            "Polygon", "MultiPolygon" -> geometryZones(root, "geometry", "the geometry")
            else -> throw GeoJsonException("unsupported GeoJSON type ${describe(type)}")
        }
    }

    private fun featureZones(feature: Map<*, *>, index: Int, idProperty: String?, ignoreOthers: Boolean): List<Zone> {
        val properties = feature["properties"] as? Map<*, *>
        val id = idProperty?.let { properties?.get(it) }?.let(::idText)
            ?: feature["id"]?.let(::idText)
            ?: "feature-$index"
        val where = "feature $index (\"$id\")"
        val geometry = feature["geometry"] as? Map<*, *>
        val type = geometry?.get("type")
        if (geometry == null || (type != "Polygon" && type != "MultiPolygon")) {
            if (ignoreOthers) return emptyList()
            val what = if (geometry == null) "has no geometry" else "is a ${describe(type)}"
            throw GeoJsonException("$where $what; zones are areas (Polygon or MultiPolygon). Pass ignoreOtherGeometries = true to skip it")
        }
        return geometryZones(geometry, id, where)
    }

    private fun geometryZones(geometry: Map<*, *>, id: String, where: String): List<Zone> {
        val coordinates = geometry["coordinates"] as? List<*>
            ?: throw GeoJsonException("$where has no \"coordinates\" array")
        return if (geometry["type"] == "Polygon") {
            listOf(Zone(id, polygon(coordinates, where)))
        } else {
            if (coordinates.isEmpty()) throw GeoJsonException("$where is an empty MultiPolygon")
            coordinates.mapIndexed { part, rings ->
                val partId = if (coordinates.size == 1) id else "$id#${part + 1}"
                Zone(partId, polygon(rings as? List<*> ?: emptyList<Any?>(), "$where, part ${part + 1}"))
            }
        }
    }

    private fun polygon(rings: List<*>, where: String): Polygon {
        if (rings.isEmpty()) throw GeoJsonException("$where has no rings")
        val points = rings.mapIndexed { r, positions -> readRing(positions, if (r == 0) "$where, outer ring" else "$where, hole $r") }
        return Polygon(points.first(), points.drop(1))
    }

    private fun readRing(ring: Any?, where: String): List<Point> {
        val positions = ring as? List<*> ?: throw GeoJsonException("$where is not an array of positions")
        val points = positions.mapIndexed { i, position ->
            val p = position as? List<*>
            val x = p?.getOrNull(0) as? Double
            val y = p?.getOrNull(1) as? Double
            if (x == null || y == null) throw GeoJsonException("$where, position $i is not [longitude, latitude]")
            Point(x, y)
        }
        val open = if (points.size > 1 && points.first() == points.last()) points.dropLast(1) else points
        if (open.size < 3) throw GeoJsonException("$where has ${open.size} distinct positions; a ring needs at least 3")
        return open
    }

    private fun idText(value: Any?): String? = when (value) {
        is String -> value
        is Double -> if (value % 1.0 == 0.0 && value in -1e15..1e15) value.toLong().toString() else value.toString()
        is Boolean -> value.toString()
        else -> null
    }

    private fun describe(type: Any?): String = if (type is String) "\"$type\"" else "missing or non-string type"
}

/**
 * A minimal RFC 8259 JSON parser: objects become `Map<String, Any?>` (insertion-ordered), arrays
 * `List<Any?>`, numbers `Double`, plus `String`, `Boolean` and `null`. Errors name the character offset.
 */
internal class JsonParser(private val text: String) {
    private var i = 0

    fun parseDocument(): Any? {
        val value = value()
        whitespace()
        if (i != text.length) fail("unexpected content after the document")
        return value
    }

    private fun value(): Any? {
        whitespace()
        if (i >= text.length) fail("unexpected end of input")
        return when (val c = text[i]) {
            '{' -> obj()
            '[' -> array()
            '"' -> string()
            't' -> literal("true", true)
            'f' -> literal("false", false)
            'n' -> literal("null", null)
            else -> if (c == '-' || c in '0'..'9') number() else fail("unexpected character '$c'")
        }
    }

    private fun obj(): Map<String, Any?> {
        i++ // {
        val map = LinkedHashMap<String, Any?>()
        whitespace()
        if (peek() == '}') { i++; return map }
        while (true) {
            whitespace()
            if (peek() != '"') fail("expected a string key")
            val key = string()
            whitespace()
            expect(':')
            map[key] = value()
            whitespace()
            when (peek()) {
                ',' -> i++
                '}' -> { i++; return map }
                else -> fail("expected ',' or '}' in an object")
            }
        }
    }

    private fun array(): List<Any?> {
        i++ // [
        val list = ArrayList<Any?>()
        whitespace()
        if (peek() == ']') { i++; return list }
        while (true) {
            list += value()
            whitespace()
            when (peek()) {
                ',' -> i++
                ']' -> { i++; return list }
                else -> fail("expected ',' or ']' in an array")
            }
        }
    }

    private fun string(): String {
        i++ // opening quote
        val sb = StringBuilder()
        while (true) {
            if (i >= text.length) fail("unterminated string")
            when (val c = text[i++]) {
                '"' -> return sb.toString()
                '\\' -> {
                    if (i >= text.length) fail("unterminated escape")
                    when (val e = text[i++]) {
                        '"', '\\', '/' -> sb.append(e)
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            if (i + 4 > text.length) fail("truncated \\u escape")
                            val hex = text.substring(i, i + 4)
                            if (!hex.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) fail("bad \\u escape")
                            sb.append(hex.toInt(16).toChar())
                            i += 4
                        }
                        else -> fail("bad escape '\\$e'")
                    }
                }
                else -> if (c < ' ') fail("unescaped control character in a string") else sb.append(c)
            }
        }
    }

    private fun number(): Double {
        val start = i
        if (peek() == '-') i++
        digits(required = true)
        if (peek() == '.') { i++; digits(required = true) }
        if (peek() == 'e' || peek() == 'E') {
            i++
            if (peek() == '+' || peek() == '-') i++
            digits(required = true)
        }
        return text.substring(start, i).toDoubleOrNull() ?: fail("bad number")
    }

    private fun digits(required: Boolean) {
        val start = i
        while (i < text.length && text[i] in '0'..'9') i++
        if (required && i == start) fail("expected a digit")
    }

    private fun literal(word: String, value: Any?): Any? {
        if (!text.startsWith(word, i)) fail("unexpected character '${text[i]}'")
        i += word.length
        return value
    }

    private fun whitespace() {
        while (i < text.length && (text[i] == ' ' || text[i] == '\n' || text[i] == '\r' || text[i] == '\t')) i++
    }

    private fun peek(): Char? = if (i < text.length) text[i] else null

    private fun expect(c: Char) {
        if (peek() != c) fail("expected '$c'")
        i++
    }

    private fun fail(message: String): Nothing = throw GeoJsonException("invalid JSON at offset $i: $message")
}
