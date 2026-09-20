package com.digitalbluebird.geo4k.benchmark

import com.digitalbluebird.geo4k.Geofence
import com.digitalbluebird.geo4k.Point
import com.digitalbluebird.geo4k.Polygon
import com.digitalbluebird.geo4k.Zone
import org.openjdk.jmh.annotations.Benchmark
import org.openjdk.jmh.annotations.BenchmarkMode
import org.openjdk.jmh.annotations.Mode
import org.openjdk.jmh.annotations.OutputTimeUnit
import org.openjdk.jmh.annotations.Param
import org.openjdk.jmh.annotations.Scope
import org.openjdk.jmh.annotations.Setup
import org.openjdk.jmh.annotations.State
import java.util.concurrent.TimeUnit
import kotlin.random.Random

/**
 * "Which of many zones contains this point?" — the [Geofence] spatial index versus a naive scan of
 * every zone, as the zone count grows. The index prunes to one grid cell's candidates, so it stays
 * roughly flat while the naive scan grows linearly. JMH returns each result to its Blackhole, so the
 * work is not optimised away. Run with `./gradlew :benchmark:jmh`.
 */
@State(Scope.Benchmark)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
open class GeofenceBenchmark {

    @Param("100", "1000", "10000")
    @JvmField
    var zoneCount: Int = 0

    private lateinit var zones: List<Zone>
    private lateinit var fence: Geofence
    private val query = Point(50.0, 50.0)

    @Setup
    fun setUp() {
        val rng = Random(1)
        zones = List(zoneCount) {
            val x = rng.nextDouble(0.0, 100.0)
            val y = rng.nextDouble(0.0, 100.0)
            val s = rng.nextDouble(1.0, 8.0)
            Zone("z$it", Polygon(listOf(Point(x, y), Point(x + s, y), Point(x + s, y + s), Point(x, y + s))))
        }
        fence = Geofence.of(zones)
    }

    /** Indexed query: prune to a grid cell, then exact point-in-polygon on its few candidates. */
    @Benchmark
    fun indexed(): List<Zone> = fence.containing(query)

    /** Naive scan: point-in-polygon (with a bounding-box reject) against every zone. */
    @Benchmark
    fun naiveScan(): List<Zone> = zones.filter { query in it.polygon }
}
