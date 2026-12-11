package com.kucingkita.app.location

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.SystemClock
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

/** Satu bacaan lokasi. approx = true bila hanya lokasi kasar yang ada. */
data class Fix(val lat: Double, val lon: Double, val accuracy: Float, val cached: Boolean) {
    fun accuracyText(): String = if (accuracy <= 0f) "Ketepatan tak diketahui" else "Ketepatan GPS: ± ${accuracy.toInt()} m"
}

object Loc {
    fun hasFine(ctx: Context) = ContextCompat.checkSelfPermission(
        ctx, Manifest.permission.ACCESS_FINE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED

    fun hasCoarse(ctx: Context) = ContextCompat.checkSelfPermission(
        ctx, Manifest.permission.ACCESS_COARSE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED

    fun hasPermission(ctx: Context) = hasFine(ctx) || hasCoarse(ctx)

    fun enabled(ctx: Context): Boolean {
        return try {
            providers(ctx).isNotEmpty()
        } catch (e: Exception) {
            false
        }
    }

    private fun bean(ctx: Context) = ctx.getSystemService(LocationManager::class.java)

    private fun providers(ctx: Context): List<String> {
        val lm = ctx.getSystemService(LocationManager::class.java) ?: return emptyList()
        if (!hasPermission(ctx)) return emptyList()
        return listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .filter {
                try { (it != LocationManager.GPS_PROVIDER || hasFine(ctx)) && lm.isProviderEnabled(it) } catch (e: Exception) { false }
            }
    }

    /** Lokasi terakhir yang diketahui (tak dapat selepas 10 minit dianggap basi). */
    private fun lastKnown(ctx: Context): Fix? {
        if (!hasPermission(ctx)) return null
        val lm = bean(ctx) ?: return null
        var best: Location? = null
        providers(ctx).forEach { p ->
            try {
                val l = lm.getLastKnownLocation(p) ?: return@forEach
                if (best == null || l.time > best!!.time) best = l
            } catch (e: SecurityException) {
                // izin dicabut
            } catch (e: Exception) {
            }
        }
        val b = best ?: return null
        if (SystemClock.elapsedRealtimeNanos() - b.elapsedRealtimeNanos !in 0..600_000_000_000L) return null
        return fixOf(b, cached = true)
    }

    private fun fixOf(l: Location, cached: Boolean = false): Fix {
        return Fix(l.latitude, l.longitude, if (l.hasAccuracy()) l.accuracy else 0f, cached)
    }

    /**
     * Cuba dapatkan lokasi semasa. Timeout -> pulangkan lokasi terakhir (jika ada) atau null.
     * Guna sekali sahaja (bukan background tracking).
     */
    suspend fun current(ctx: Context, timeoutMs: Long = 15_000): Fix? = withContext(Dispatchers.Main.immediate) {
        if (!hasPermission(ctx)) return@withContext null
        val lm = bean(ctx) ?: return@withContext null
        val provs = providers(ctx)
        if (provs.isEmpty()) return@withContext lastKnown(ctx)

        val result = suspendCancellableCoroutine<Fix?> { cont ->
            val handler = Handler(Looper.getMainLooper())
            var done = false
            var best: Fix? = null
            val listener = object : android.location.LocationListener {
                override fun onLocationChanged(location: Location) {
                    if (done || !cont.isActive) return
                    val fix = fixOf(location)
                    val previous = best?.accuracy ?: 0f
                    if (best == null || (fix.accuracy > 0 && (previous <= 0 || fix.accuracy < previous))) best = fix
                    if (LocationManager.GPS_PROVIDER in provs && fix.accuracy !in 1f..40f) return
                    done = true
                    handler.removeCallbacksAndMessages(null)
                    try { lm.removeUpdates(this) } catch (e: Exception) {}
                    if (cont.isActive) cont.resume(best)
                }

                @Deprecated("Deprecated in Java")
                override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) {}
                override fun onProviderEnabled(provider: String) {}
                override fun onProviderDisabled(provider: String) {}
            }
            val timeout = Runnable {
                if (!done) {
                    done = true
                    runCatching { lm.removeUpdates(listener) }
                    if (cont.isActive) cont.resume(best ?: lastKnown(ctx))
                }
            }
            val registered = if (
                ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
            ) {
                provs.count { p ->
                    runCatching { lm.requestLocationUpdates(p, 0L, 0f, listener, Looper.getMainLooper()) }.isSuccess
                }
            } else 0
            if (registered == 0) timeout.run() else handler.postDelayed(timeout, timeoutMs)
            cont.invokeOnCancellation {
                handler.post {
                    done = true
                    handler.removeCallbacks(timeout)
                    runCatching { lm.removeUpdates(listener) }
                }
            }
        }
        result
    }
}
