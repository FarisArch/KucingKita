package com.kucingkita.app.map

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.ITileSource
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import java.io.File

/**
 * Penyedia jubin peta diasingkan dari data lokasi.
 * Lalai: OpenStreetMap (MAPNIK). Untuk keluaran awam, tukar ke pelayan jubin sendiri / penyedia berlesen
 * dan pastikan polisi penggunaan serta atribusi dipatuhi.
 */
interface MapTileProvider {
    val name: String
    val attribution: String
    fun tileSource(): ITileSource
}

object OsmTiles : MapTileProvider {
    override val name = "OpenStreetMap"
    override val attribution = "© OpenStreetMap contributors"
    override fun tileSource(): ITileSource = TileSourceFactory.MAPNIK
}

object MapConfig {
    /** Tukar di sini sahaja bila nak guna pelayan jubin sendiri. */
    var provider: MapTileProvider = OsmTiles

    fun init(ctx: Context) {
        val c = Configuration.getInstance()
        c.load(ctx, ctx.getSharedPreferences("osmdroid", Context.MODE_PRIVATE))
        c.userAgentValue = "${ctx.packageName}/kk"
        val base = File(ctx.filesDir, "osmdroid")
        val tiles = File(ctx.cacheDir, "osmdroid-tiles")
        base.mkdirs(); tiles.mkdirs()
        c.osmdroidBasePath = base
        c.tileFileSystemCacheMaxBytes = 60L * 1024 * 1024
        c.tileFileSystemCacheTrimBytes = 50L * 1024 * 1024
        Configuration.getInstance().osmdroidTileCache = tiles
    }

    fun hasInternet(ctx: Context): Boolean = try {
        val cm = ctx.getSystemService(ConnectivityManager::class.java) ?: return false
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    } catch (e: Exception) {
        false
    }
}
