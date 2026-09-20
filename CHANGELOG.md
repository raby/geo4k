# Changelog

All notable changes to geo4k are recorded here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and the project aims to follow
[Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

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

[Unreleased]: https://github.com/raby/geo4k/compare/v0.1.0...HEAD
[0.1.0]: https://github.com/raby/geo4k/releases/tag/v0.1.0
