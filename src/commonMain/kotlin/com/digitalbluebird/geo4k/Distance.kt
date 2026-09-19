package com.digitalbluebird.geo4k

import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Mean Earth radius in metres, for [haversineMetres]. */
private const val EARTH_RADIUS_METRES = 6_371_000.0

/**
 * Great-circle distance in **metres** between two longitude/latitude points ([Point.x] = longitude,
 * [Point.y] = latitude, in degrees), by the haversine formula on a spherical Earth.
 *
 * This is the one place geo4k reasons on a sphere — for *distance* — while polygons stay planar. It is
 * accurate to a fraction of a percent for terrestrial distances, which the "how far is this?" case
 * wants without a projection stack.
 */
public fun haversineMetres(a: Point, b: Point): Double {
    val lat1 = a.y.toRadians()
    val lat2 = b.y.toRadians()
    val dLat = (b.y - a.y).toRadians()
    val dLon = (b.x - a.x).toRadians()
    val h = sin(dLat / 2).squared() + cos(lat1) * cos(lat2) * sin(dLon / 2).squared()
    return 2 * EARTH_RADIUS_METRES * asin(min(1.0, sqrt(h)))
}

private fun Double.toRadians(): Double = this * PI / 180.0

private fun Double.squared(): Double = this * this
