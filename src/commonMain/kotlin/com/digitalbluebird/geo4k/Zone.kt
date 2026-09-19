package com.digitalbluebird.geo4k

/**
 * A named geofence zone: an [id] and its boundary [polygon]. [Geofence.containing] reports which zones
 * a point falls inside.
 */
public data class Zone(val id: String, val polygon: Polygon)
