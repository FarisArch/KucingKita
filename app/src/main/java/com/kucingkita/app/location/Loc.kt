package com.kucingkita.app.location

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

/** Satu bacaan lokasi. approx = true bila hanya lokasi kasar yang ada. */
data class Fix(val lat: Double, val lon: Double, val accuracy: Float, val approx: Boolean) {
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
        val lm = ctx.getSystemService(LocationManager::class.java) ?: return false
        return try {
            lm.isProviderEnabled(LocationManager.GPS_PROVIDER) || lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        } catch (e: Exception) {
            false
        }
    }

    private fun bean(ctx: Context) = ctx.getSystemService(LocationManager::class.java)

    private fun providers(ctx: Context): List<String> {
        val lm = ctx.getSystemService(LocationManager::class.java) ?: return emptyList()
        if (!hasPermission(ctx)) return emptyList()
        return listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
            .filter {
                try { lm.isProviderEnabled(it) && lm.allProviders.contains(it) } catch (e: Exception) { false }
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
        if (System.currentTimeMillis() - b.time > 10 * 60_000) return null
        return fixOf(ctx, b)
    }

    private fun fixOf(ctx: Context, l: Location): Fix {
        val approx = !hasFine(ctx) || (l.provider == LocationManager.NETWORK_PROVIDER)
        return Fix(l.latitude, l.longitude, if (l.hasAccuracy()) l.accuracy else 0f, approx)
    }

    /**
     * Cuba dapatkan lokasi semasa. Timeout -> pulangkan lokasi terakhir (jika ada) atau null.
     * Guna sekali sahaja (bukan background tracking).
     */
    suspend fun current(ctx: Context, timeoutMs: Long = 15_000): Fix? = withContext(Dispatchers.IO) {
        if (!hasPermission(ctx)) return@withContext null
        lastKnown(ctx)?.let { if (it.accuracy in 1f..40f || !enabled(ctx)) return@withContext it }
        val lm = bean(ctx) ?: return@withContext null
        val provs = providers(ctx)
        if (provs.isEmpty()) return@withContext lastKnown(ctx)

        val result = suspendCancellableCoroutine<Fix?> { cont ->
            val handler = Handler(Looper.getMainLooper())
            var done = false
            val listener = object : android.location.LocationListener {
                override fun onLocationChanged(location: Location) {
                    if (done) return
                    done = true
                    handler.removeCallbacksAndMessages(null)
                    try { lm.removeUpdates(this) } catch (e: Exception) {}
                    if (cont.isActive) cont.resume(fixOf(ctx, location))
                }

                @Deprecated("Deprecated in Java")
                override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) {}
                override fun onProviderEnabled(provider: String) {}
                override fun onProviderDisabled(provider: String) {}
            }
            try {
                provs.forEach { p ->
                    lm.requestLocationUpdates(p, 0L, 0f, listener, Looper.getMainLooper())
                }
            } catch (e: SecurityException) {
                if (cont.isActive) cont.resume(null)
            }
            handler.postDelayed({
                if (!done) {
                    done = true
                    try { lm.removeUpdates(listener) } catch (e: Exception) {}
                    if (cont.isActive) cont.resume(lastKnown(ctx))
                }
            }, timeoutMs)
            cont.invokeOnCancellation {
                done = true
                try { lm.removeUpdates(listener) } catch (e: Exception) {}
            }
        }
        result
    }
}
