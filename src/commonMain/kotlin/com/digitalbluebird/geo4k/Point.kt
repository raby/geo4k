package com.digitalbluebird.geo4k

/**
 * A point in the plane.
 *
 * geo4k is **planar** (Cartesian): for geographic use, map longitude to [x] and latitude to [y]. That
 * is accurate enough for city-scale geofencing and keeps the library free of a projection / CRS stack
 * — the deliberate trade-off (see the README). Edges are straight lines in the plane, not geodesics.
 */
public data class Point(val x: Double, val y: Double)
