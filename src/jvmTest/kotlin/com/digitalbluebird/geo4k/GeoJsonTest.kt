package com.digitalbluebird.geo4k

import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.containsExactly
import assertk.assertions.hasSize
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import assertk.assertions.messageContains
import assertk.assertFailure
import kotlin.test.Test

// 0.3.0 (Q2): GeoJSON import.
class GeoJsonTest {

    private val collection = """
        {
          "type": "FeatureCollection",
          "features": [
            {
              "type": "Feature",
              "id": "minsmere",
              "properties": { "name": "Minsmere", "code": 42 },
              "geometry": {
                "type": "Polygon",
                "coordinates": [
                  [[1.0, 52.0], [1.1, 52.0], [1.1, 52.1], [1.0, 52.1], [1.0, 52.0]],
                  [[1.04, 52.04], [1.06, 52.04], [1.06, 52.06], [1.04, 52.06], [1.04, 52.04]]
                ]
              }
            },
            {
              "type": "Feature",
              "properties": { "name": "Isles", "code": 7 },
              "geometry": {
                "type": "MultiPolygon",
                "coordinates": [
                  [[[2.0, 50.0], [2.1, 50.0], [2.1, 50.1], [2.0, 50.0]]],
                  [[[3.0, 50.0], [3.1, 50.0], [3.1, 50.1], [3.0, 50.0]]]
                ]
              }
            },
            { "type": "Feature", "properties": {}, "geometry": { "type": "Point", "coordinates": [0.0, 51.0] } }
          ]
        }
    """.trimIndent()

    @Test
    fun `a feature collection becomes zones, with holes and closing positions dropped`() {
        val zones = GeoJson.zones(collection, ignoreOtherGeometries = true)
        assertThat(zones.map { it.id }).containsExactly("minsmere", "feature-1#1", "feature-1#2")
        val minsmere = zones.first().polygon
        assertThat(minsmere.vertices).hasSize(4) // the repeated closing position is gone
        assertThat(minsmere.holes).hasSize(1)
        assertThat(Point(1.02, 52.02) in minsmere).isTrue()
        assertThat(Point(1.05, 52.05) in minsmere).isFalse() // in the hole
    }

    @Test
    fun `ids can come from a property, and numbers lose their dot zero`() {
        val zones = GeoJson.zones(collection, idProperty = "code", ignoreOtherGeometries = true)
        assertThat(zones.map { it.id }).containsExactly("42", "7#1", "7#2")
        val named = GeoJson.zones(collection, idProperty = "name", ignoreOtherGeometries = true)
        assertThat(named.map { it.id }).containsExactly("Minsmere", "Isles#1", "Isles#2")
    }

    @Test
    fun `the zones work in a geofence straight away`() {
        val fence = Geofence.of(GeoJson.zones(collection, ignoreOtherGeometries = true))
        assertThat(fence.containing(Point(1.02, 52.02)).map { it.id }).containsExactly("minsmere")
        assertThat(fence.containing(Point(3.07, 50.03)).map { it.id }).containsExactly("feature-1#2")
    }

    @Test
    fun `a non-area geometry is an error unless told to skip it`() {
        assertFailure { GeoJson.zones(collection) }
            .messageContains("feature 2 (\"feature-2\") is a \"Point\"; zones are areas")
    }

    @Test
    fun `a single feature, a bare polygon, unclosed rings and altitudes`() {
        val feature = """{"type":"Feature","id":9,"geometry":{"type":"Polygon","coordinates":[[[0,0,12.5],[4,0,12.5],[4,4,13],[0,4,13]]]}}"""
        val zones = GeoJson.zones(feature)
        assertThat(zones.single().id).isEqualTo("9")
        assertThat(zones.single().polygon.vertices).hasSize(4)
        val bare = GeoJson.zones("""{"type":"Polygon","coordinates":[[[0,0],[1,0],[1,1],[0,0]]]}""")
        assertThat(bare.single().id).isEqualTo("geometry")
    }

    @Test
    fun `an empty feature collection has no zones`() {
        assertThat(GeoJson.zones("""{"type":"FeatureCollection","features":[]}""")).isEmpty()
    }

    @Test
    fun `strings with escapes and unicode`() {
        val zones = GeoJson.zones(
            """{"type":"Feature","id":"Café \"Marsh\" \\ hide","geometry":{"type":"Polygon","coordinates":[[[0,0],[1,0],[1,1]]]}}""",
        )
        assertThat(zones.single().id).isEqualTo("Café \"Marsh\" \\ hide")
    }

    @Test
    fun `bad input says what and where`() {
        assertFailure { GeoJson.zones("""{"type":"Feature" "id":1}""") }.messageContains("invalid JSON at offset 18")
        assertFailure { GeoJson.zones("""[1, 2]""") }.messageContains("must be a JSON object")
        assertFailure { GeoJson.zones("""{"type":"Topology"}""") }.messageContains("unsupported GeoJSON type \"Topology\"")
        assertFailure { GeoJson.zones("""{"type":"Polygon","coordinates":[[[0,0],[1,0],[0,0]]]}""") }
            .messageContains("the geometry, outer ring has 2 distinct positions")
        assertFailure { GeoJson.zones("""{"type":"Polygon","coordinates":[[[0,0],["x",0],[1,1]]]}""") }
            .messageContains("position 1 is not [longitude, latitude]")
        assertFailure { GeoJson.zones("""{"type":"Polygon","coordinates":[[[0,0],[1,0],[1,1]]]} x""") }
            .messageContains("unexpected content after the document")
        assertFailure { GeoJson.zones("{") }.messageContains("invalid JSON at offset 1")
    }

    @Test
    fun `the parser reads numbers in every JSON form`() {
        val parsed = JsonParser("""[0, -1, 2.5, 1e3, -2.5E-2, 10]""").parseDocument()
        assertThat(parsed).isEqualTo(listOf(0.0, -1.0, 2.5, 1000.0, -0.025, 10.0))
        assertFailure { JsonParser("""[01.]""").parseDocument() }.messageContains("expected a digit")
        assertThat(JsonParser("""{"a":[true,false,null]}""").parseDocument())
            .isEqualTo(mapOf("a" to listOf(true, false, null)))
        assertThat(GeoJson.zones(collection, ignoreOtherGeometries = true).map { it.id }).contains("minsmere")
    }
}
