# Changelog

All notable changes to geo4k are recorded here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and the project aims to follow
[Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

## [0.3.0] - 2026-12-06

### Added

- **GeoJSON import**: `GeoJson.zones(json, idProperty, ignoreOtherGeometries)` reads a
  `FeatureCollection`, `Feature`, or bare `Polygon` / `MultiPolygon` into `Zone`s, through a small
  built-in RFC 8259 parser, so geo4k stays dependency-free on every target. Ids come from a chosen
  property, the feature's `id`, or `feature-N`; closing positions are dropped, later rings become holes,
  and a `MultiPolygon` becomes one zone per part. Non-area geometries are an error unless skipped, and
  every error names the JSON offset or the feature and ring at fault (`GeoJsonException`).
- **Distance to a zone's edge**: `Polygon.nearestBoundaryPoint`, `distanceToBoundary` (planar),
  `metresToBoundary` and `metresOutside` (longitude/latitude, in metres). Holes count as boundary. The
  metres versions find the nearest edge in a plane scaled by `cos(latitude)` and then use the haversine
  formula; a test checks them against a dense brute-force search at 60° north, where a degree of
  longitude is half a degree of latitude.

## [0.2.0] - 2026-12-04

### Added

- Polygons with holes: `Polygon(vertices, holes)`, each hole a ring of at least three vertices lying
  inside the outer ring. A point in a hole is outside the polygon. Containment counts the edges of
  every ring with the same half-open even-odd rule, so the tiling guarantee extends to holes: a point
  on an edge shared by a polygon and a zone filling one of its holes belongs to exactly one of them.
  `area()` subtracts the holes and `centroid()` is area-weighted with the holes taken away; the
  bounding box is the outer ring's. The one-argument `Polygon(vertices)` is unchanged.
- The JS playground's zone JSON accepts an optional `"holes": [[[x, y], ...], ...]`.
- Tests for holes: containment, several holes, either winding, area and centroid, a geofence with a
  zone filling a hole, and a 1,089-point grid check that every point inside a polygon-plus-filler
  tiling belongs to exactly one of them.

### Changed

- `Polygon` gains a `holes` property, so its data-class `copy`, `componentN` and `equals` include
  it. Code that constructs polygons with one argument is unaffected.

## [0.1.0] - 2026-09-20

### Added

- Geometry types: `Point` (planar), `BoundingBox` (extent, `contains`, `intersects`), and `Polygon`
  (an implicitly-closed ring).
- Point-in-polygon via ray casting (even-odd rule) with a bounding-box fast-reject and a deterministic
  half-open edge rule, so a point on an edge shared by two tiled zones belongs to exactly one.
- `Geofence` — a uniform-grid spatial index over many `Zone`s (`id` + polygon) that answers
  `containing(point)` (which zones contain a point) by pruning to a grid cell before the exact
  point-in-polygon test; a property test checks it always agrees with a full scan.
- Supporting geometry: `BoundingBox.union`, `Polygon.area()` / `centroid()` (shoelace), and
  `haversineMetres` (great-circle distance in metres).
- A JMH benchmark (in the `:benchmark` module) comparing the indexed `containing` query to a naive
  scan as the zone count grows — the index is ~30x faster at 100 zones and ~220x at 10,000.
- Kotlin Multiplatform scaffold (JVM + JS) and Maven Central publishing configuration.
- GitHub Actions CI (build + test on every push).
- `@JsExport` browser bundle (`jsBrowserProductionWebpack`, ~20KB) exposing `containing` / `contains` /
  `polygonInfo` for the live demo — the same library, compiled to JS.

[Unreleased]: https://github.com/raby/geo4k/compare/v0.3.0...HEAD
[0.3.0]: https://github.com/raby/geo4k/compare/v0.2.0...v0.3.0
[0.2.0]: https://github.com/raby/geo4k/compare/v0.1.0...v0.2.0
[0.1.0]: https://github.com/raby/geo4k/releases/tag/v0.1.0
