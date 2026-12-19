package com.terralive.wallpapers

import android.content.Context

data class WallpaperInfo(val id: String, val titleRes: Int, val subtitleRes: Int)

/**
 * The wallpaper catalog. To add a new live wallpaper later:
 *   1. drop its scene at  assets/wallpapers/<id>/index.html
 *   2. add one WallpaperInfo line below
 * The selector UI and the wallpaper service pick it up automatically.
 */
object Wallpapers {
    private const val PREFS = "terra_prefs"
    const val KEY_SELECTED = "selected_wallpaper"
    const val KEY_MODE = "view_mode"         // "full" | "locked" | "closeup"
    const val KEY_LOCK = "lock_location"     // legacy Boolean (kept for compatibility)
    const val KEY_LAT = "user_lat"           // Float
    const val KEY_LON = "user_lon"           // Float
    const val KEY_LOOK = "look_variant"      // Int 0..5 (testing)
    const val KEY_MOTION = "motion_parallax"  // Boolean, default true
    const val KEY_WAKE = "wake_spin"          // Boolean (retired)
    const val KEY_ROT = "slow_rotation"       // Boolean, default false
    const val KEY_SKY_SATS = "sky_satellites"   // Boolean, default true
    const val KEY_SKY_PLANES = "sky_aircraft"    // Boolean, default true
    const val KEY_PIN = "my_location_pin"       // Boolean, default false
    private const val DEFAULT = "earth"

    val ALL = listOf(
        WallpaperInfo("earth", R.string.wp_earth_title, R.string.wp_earth_sub),
        WallpaperInfo("sky", R.string.wp_sky_title, R.string.wp_sky_sub)
        // coming soon: more places on Earth - oceans, mountains, rain...
    )

    fun assetUrl(id: String) = "file:///android_asset/wallpapers/$id/index.html"

    /* Asset URL with view-mode + location query params (earth only). */
    fun urlFor(ctx: Context, id: String): String {
        if (id == "sky") {
            val pS = prefs(ctx)
            val motS = if (pS.getBoolean(KEY_MOTION, true)) 1 else 0
            val latS = pS.getFloat(KEY_LAT, Float.NaN)
            val lonS = pS.getFloat(KEY_LON, Float.NaN)
            /* rebuilt Dec 19: the live "clouds above me" sky scene */
            val qsS = StringBuilder("?motion=").append(motS)
            if (!latS.isNaN() && !lonS.isNaN()) qsS.append("&lat=").append(latS).append("&lon=").append(lonS)
            return assetUrl("skylive") + qsS.toString()
        }
        val base = assetUrl(id)
        if (id != "earth") return base
        val p = prefs(ctx)
        val mode0 = p.getString(KEY_MODE, "full") ?: "full"
        val mode1 = if (mode0 == "locked") "closeup" else mode0
        val mode = if (mode1 == "sky") "full" else mode1   /* sky lives as its own wallpaper now */
        val look = p.getInt(KEY_LOOK, 3)
        val mot = if (p.getBoolean(KEY_MOTION, true)) 1 else 0
        val rt = if (p.getBoolean(KEY_ROT, false)) 1 else 0
        val lat = p.getFloat(KEY_LAT, Float.NaN)
        val lon = p.getFloat(KEY_LON, Float.NaN)
        val qs = StringBuilder("?look=").append(look).append("&motion=").append(mot).append("&rot=").append(rt)
        val pin = p.getBoolean(KEY_PIN, false)
        if (mode != "full" && !lat.isNaN() && !lon.isNaN())
            qs.append("&mode=").append(mode).append("&lat=").append(lat).append("&lon=").append(lon)
        else if (pin && !lat.isNaN() && !lon.isNaN())
            qs.append("&lat=").append(lat).append("&lon=").append(lon)
        if (pin) qs.append("&pin=1")
        return base + qs.toString()
    }

    fun motion(ctx: Context) = prefs(ctx).getBoolean(KEY_MOTION, true)

    fun wake(ctx: Context) = prefs(ctx).getBoolean(KEY_WAKE, true)

    fun viewMode(ctx: Context) = prefs(ctx).getString(KEY_MODE, "full") ?: "full"

    fun setMode(ctx: Context, mode: String, lat: Double? = null, lon: Double? = null) {
        val e = prefs(ctx).edit().putString(KEY_MODE, mode)
        if (lat != null && lon != null) { e.putFloat(KEY_LAT, lat.toFloat()); e.putFloat(KEY_LON, lon.toFloat()) }
        e.apply()
    }

    fun setLocation(ctx: Context, lat: Double, lon: Double) {
        prefs(ctx).edit().putFloat(KEY_LAT, lat.toFloat()).putFloat(KEY_LON, lon.toFloat()).apply()
    }

    fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun selected(ctx: Context): String {
        val id = prefs(ctx).getString(KEY_SELECTED, DEFAULT) ?: DEFAULT
        /* if a previously selected wallpaper is no longer in the catalog, fall back */
        return if (ALL.any { it.id == id }) id else DEFAULT
    }

    fun select(ctx: Context, id: String) {
        prefs(ctx).edit().putString(KEY_SELECTED, id).apply()
    }

    fun registerListener(ctx: Context, l: android.content.SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs(ctx).registerOnSharedPreferenceChangeListener(l)
    }

    fun unregisterListener(ctx: Context, l: android.content.SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs(ctx).unregisterOnSharedPreferenceChangeListener(l)
    }
}
