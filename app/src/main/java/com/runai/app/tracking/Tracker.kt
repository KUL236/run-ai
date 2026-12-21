package com.runai.app.tracking

import android.location.Location
import com.runai.app.data.Split
import com.runai.app.data.TrackPoint
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

object Geo {
    /** Great-circle distance in metres. */
    fun haversine(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6_371_000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
        return 2 * r * asin(min(1.0, sqrt(a)))
    }
}

/** Light-weight Kalman smoothing of GPS positions. q = expected speed in m/s. */
class KalmanLatLon(private val q: Float) {
    var lat = 0.0
        private set
    var lon = 0.0
        private set
    private var variance = -1f
    private var ts = 0L

    fun reset() {
        variance = -1f
    }

    fun process(latM: Double, lonM: Double, accuracy: Float, timeMs: Long) {
        val acc = max(accuracy, 1f)
        if (variance < 0f) {
            lat = latM
            lon = lonM
            variance = acc * acc
            ts = timeMs
            return
        }
        val dt = timeMs - ts
        if (dt > 0) {
            variance += dt * q * q / 1000f
            ts = timeMs
        }
        val k = variance / (variance + acc * acc)
        lat += k * (latM - lat)
        lon += k * (lonM - lon)
        variance = (1 - k) * variance
    }
}

/**
 * Pure run logic: filters bad GPS fixes, smooths the path, accumulates distance and per-km splits.
 * All timing is "moving clock" time (pauses are not counted).
 */
class RunTracker {
    companion object {
        const val MAX_ACCURACY_M = 25f      // drop fixes worse than this
        const val FIRST_FIX_ACCURACY_M = 20f // wait for a decent lock before starting
        const val MAX_SPEED_MS = 9.0        // ~32 km/h, faster than any runner: it's a GPS jump
        const val MIN_STEP_M = 2.5          // ignore standing-still jitter
        const val MAX_SPEED_SKIPS = 5       // after this many jumps in a row, re-anchor
    }

    private class Sample(val durMs: Long, val dist: Double)

    val points = ArrayList<TrackPoint>()
    val splits = ArrayList<Split>()
    var distanceM = 0.0
        private set
    var lastAccuracy = 0f
        private set

    private var running = false
    private var accumMs = 0L
    private var resumedAt = 0L

    private val kalman = KalmanLatLon(3f)
    private var hasLast = false
    private var lastLat = 0.0
    private var lastLon = 0.0
    private var lastTime = 0L
    private var lastDurMs = 0L
    private var speedSkips = 0
    private var nextKm = 1
    private var prevCrossMs = 0L
    private val window = ArrayDeque<Sample>()
    private var snapshot: List<TrackPoint> = emptyList()

    fun start(now: Long) {
        points.clear(); splits.clear(); window.clear()
        distanceM = 0.0; lastAccuracy = 0f
        accumMs = 0L; resumedAt = now; running = true
        kalman.reset(); hasLast = false; speedSkips = 0
        nextKm = 1; prevCrossMs = 0L; lastDurMs = 0L
        snapshot = emptyList()
    }

    fun pause(now: Long) {
        if (running) {
            accumMs += now - resumedAt
            running = false
        }
    }

    fun resume(now: Long) {
        if (!running) {
            resumedAt = now
            running = true
            // do not count the gap while paused
            hasLast = false
            kalman.reset()
            speedSkips = 0
            window.clear()
        }
    }

    fun durationMs(now: Long): Long = accumMs + if (running) now - resumedAt else 0L
    fun durationSec(now: Long): Int = (durationMs(now) / 1000L).toInt()

    fun pointsSnapshot(): List<TrackPoint> {
        if (snapshot.size != points.size) snapshot = points.toList()
        return snapshot
    }

    /** Pace over roughly the last 30 seconds (sec/km), or null when standing still. */
    fun currentPace(now: Long): Double? {
        if (window.size < 2) return null
        val a = window.first()
        val b = window.last()
        if (durationMs(now) - b.durMs > 10_000L) return null
        val dd = b.dist - a.dist
        val dt = (b.durMs - a.durMs) / 1000.0
        return if (dd >= 15.0 && dt > 0) dt / dd * 1000.0 else null
    }

    /** Feed one GPS fix. Returns the kilometre splits completed by this fix (usually empty). */
    fun onLocation(loc: Location, now: Long): List<Split> {
        if (!running) return emptyList()
        lastAccuracy = loc.accuracy
        if (!loc.hasAccuracy() || loc.accuracy > MAX_ACCURACY_M) return emptyList()

        val dur = durationMs(now)
        kalman.process(loc.latitude, loc.longitude, loc.accuracy, loc.time)
        val lat = kalman.lat
        val lon = kalman.lon

        if (!hasLast) {
            if (loc.accuracy > FIRST_FIX_ACCURACY_M) return emptyList()
            anchor(lat, lon, loc, dur)
            return emptyList()
        }

        val dt = (loc.time - lastTime) / 1000.0
        if (dt <= 0.0) return emptyList()
        val d = Geo.haversine(lastLat, lastLon, lat, lon)
        if (d < MIN_STEP_M) return emptyList()

        val speed = d / dt
        if (speed > MAX_SPEED_MS) {
            speedSkips++
            if (speedSkips >= MAX_SPEED_SKIPS) {
                anchor(lat, lon, loc, dur) // we really did move; re-anchor without adding the jump
                speedSkips = 0
            }
            return emptyList()
        }
        speedSkips = 0

        val prevDist = distanceM
        distanceM += d
        val done = ArrayList<Split>()
        while (distanceM >= nextKm * 1000.0) {
            val frac = (nextKm * 1000.0 - prevDist) / d
            val crossMs = lastDurMs + ((dur - lastDurMs) * frac).toLong()
            val s = Split(nextKm, ((crossMs - prevCrossMs) / 1000L).toInt())
            done += s
            splits += s
            prevCrossMs = crossMs
            nextKm++
        }

        lastLat = lat; lastLon = lon; lastTime = loc.time; lastDurMs = dur
        points += TrackPoint(lat, lon, loc.time, loc.accuracy)
        window.addLast(Sample(dur, distanceM))
        while (window.size > 1 && window.first().durMs < dur - 30_000L) window.removeFirst()
        return done
    }

    private fun anchor(lat: Double, lon: Double, loc: Location, dur: Long) {
        hasLast = true
        lastLat = lat; lastLon = lon; lastTime = loc.time; lastDurMs = dur
        points += TrackPoint(lat, lon, loc.time, loc.accuracy)
        window.addLast(Sample(dur, distanceM))
    }
}
