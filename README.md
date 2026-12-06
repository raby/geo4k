# geo4k

[![CI](https://github.com/raby/geo4k/actions/workflows/ci.yml/badge.svg)](https://github.com/raby/geo4k/actions/workflows/ci.yml) [![Maven Central](https://img.shields.io/maven-central/v/com.digitalbluebird/geo4k)](https://central.sonatype.com/artifact/com.digitalbluebird/geo4k)

**Lightweight geofencing and point-in-polygon** for the JVM and the browser, written in Kotlin.

Answer "**which of these zones contains this point?**" fast, over many polygons — without pulling in a
whole GIS stack. The "I just need geofencing, not GeoTools" case.

> **Status: 0.3.0 on Maven Central.** Geometry types, ray-casting point-in-polygon (polygons with
> holes since 0.2.0), a `Geofence` spatial index (`containing(point)`), GeoJSON import and distance to a
> zone's edge (0.3.0), supporting geometry (area, centroid, haversine) and a JMH benchmark, with tests. A live demo runs the library compiled to JS at
> [digitalbluebird.com/work/geo4k](https://digitalbluebird.com/work/geo4k). See [CHANGELOG.md](CHANGELOG.md).

## Why

Lots of services need one geospatial answer — is this GPS point inside a charging zone, a delivery area,
a catchment? — and reach for a full GIS library (JTS, GeoTools) to get it. geo4k is the small
alternative: a hand-written point-in-polygon test plus a spatial index so "which of many zones" stays
fast, Kotlin-idiomatic, dependency-free, and compiled to both the JVM and the browser.

## Example

```kotlin
val zone = Polygon(listOf(Point(0.0, 0.0), Point(4.0, 0.0), Point(4.0, 4.0), Point(0.0, 4.0)))

val inside: Boolean = Point(2.0, 2.0) in zone   // true
```

A polygon can have holes, each its own ring inside the outer one: a park with a lake, a zone with an
exempt area. A point in a hole is outside the polygon, and area and centroid account for the holes:

```kotlin
val park = Polygon(
    vertices = listOf(Point(0.0, 0.0), Point(6.0, 0.0), Point(6.0, 6.0), Point(0.0, 6.0)),
    holes = listOf(listOf(Point(2.0, 2.0), Point(4.0, 2.0), Point(4.0, 4.0), Point(2.0, 4.0))),
)
Point(3.0, 3.0) in park   // false: in the lake
park.area()               // 32.0
```

The tiling guarantee covers holes too: a point on an edge shared by a polygon and a zone that fills one
of its holes belongs to exactly one of them.

Index many zones and ask which contain a point — the spatial grid prunes to a handful of candidates
before the exact test, so it stays fast as the zone count grows:

```kotlin
val fence = Geofence.of(
    Zone("congestion", Polygon(/* … */)),
    Zone("ulez", Polygon(/* … */)),
)
val here: List<Zone> = fence.containing(Point(-0.12, 51.51))   // [congestion, ulez]
```

### From GeoJSON

Zones usually start life as GeoJSON (drawn on geojson.io, exported from QGIS, published by a council).
`GeoJson.zones` reads a `FeatureCollection`, a `Feature`, or a bare `Polygon` / `MultiPolygon`, with no
JSON library: a small parser is built in, so geo4k stays dependency-free.

```kotlin
val zones = GeoJson.zones(File("reserves.geojson").readText(), idProperty = "name")
val fence = Geofence.of(zones)
```

A zone's id is the `idProperty` when given, else the feature's `id`, else `feature-N`. GeoJSON's repeated
closing position is dropped, a polygon's later rings become holes, and a `MultiPolygon` becomes one zone
per part (`id#1`, `id#2`). Points and lines are an error, since zones are areas, unless
`ignoreOtherGeometries = true` skips them. Errors say where: the character offset of bad JSON, or the
feature and ring that is wrong.

### How far outside?

```kotlin
reserve.polygon.metresOutside(here)    // 0.0 inside, else metres to the nearest edge
reserve.polygon.metresToBoundary(here) // from inside too: how close to leaving
reserve.polygon.distanceToBoundary(p)  // the same in the plane, in the polygon's own units
reserve.polygon.nearestBoundaryPoint(p)
```

Holes count as boundary, so a point in a hole is outside and measures to the hole's edge. For metres, the
nearest edge is found in a plane scaled by the cosine of the point's latitude (so a degree east is
shorter than a degree north, as on the ground), then measured with the haversine formula; it matches a
dense brute-force search to within half a percent.

## Planar by design

geo4k works in the **plane** (Cartesian): map longitude to `x`, latitude to `y`. Edges are straight
lines, not geodesics, and there is no projection / CRS handling. That is accurate enough for city-scale
geofencing — the target case — and is exactly what keeps the library small and dependency-free. If you
need geodesic edges, datums or reprojection you need a real GIS stack, and that is the line geo4k does
not cross.

## Benchmark

`./gradlew :benchmark:jmh` runs the [JMH](https://github.com/openjdk/jmh) benchmark: the `Geofence`
index versus a naive scan of every zone, for the same "which zones contain this point?" query, as the
zone count grows.

| zones | indexed | naive scan | speed-up |
| ---: | ---: | ---: | ---: |
| 100 | ~8 ns | ~250 ns | ~30× |
| 1,000 | ~97 ns | ~4,550 ns | ~47× |
| 10,000 | ~530 ns | ~118,000 ns | **~220×** |

The naive scan grows linearly with the zone count; the indexed query stays far flatter (grid pruning),
so the gap widens as zones grow. (JMH average time, 2 forks × 5 iterations; machine-dependent — run it
yourself.)

## Building

```bash
./gradlew build
```

Requires a JDK; the Gradle wrapper fetches the rest.

## Licence

[MIT](LICENSE).
