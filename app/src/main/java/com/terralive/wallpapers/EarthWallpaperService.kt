package com.terralive.wallpapers

import android.app.Presentation
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder
import android.webkit.WebView

class EarthWallpaperService : WallpaperService() {

    override fun onCreateEngine(): Engine = TerraEngine()

    inner class TerraEngine : Engine() {

        private var virtualDisplay: VirtualDisplay? = null
        private var presentation: Presentation? = null
        private var webView: WebView? = null

        /* ---- motion parallax: accelerometer -> JS at UI rate, only while visible ---- */
        private var sensorManager: SensorManager? = null
        private var sensorOn = false
        private val tiltListener = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                val wv = webView ?: return
                val x = (-e.values[0] / 4.5f).coerceIn(-1f, 1f)
                val y = ((e.values[1] - 7f) / 4.5f).coerceIn(-1f, 1f)
                wv.evaluateJavascript("window._terraTilt&&_terraTilt($x,$y)", null)
            }
            override fun onAccuracyChanged(s: Sensor?, a: Int) {}
        }
        private fun startTilt() {
            if (sensorOn) return
            if (!Wallpapers.motion(this@EarthWallpaperService)) return
            val sm = getSystemService(SENSOR_SERVICE) as SensorManager
            sensorManager = sm
            val acc = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return
            sm.registerListener(tiltListener, acc, SensorManager.SENSOR_DELAY_UI)
            sensorOn = true
        }
        private fun stopTilt() {
            if (!sensorOn) return
            sensorManager?.unregisterListener(tiltListener)
            sensorOn = false
        }

        /* hot-swap the scene when the user picks another wallpaper in the app */
        private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == Wallpapers.KEY_SELECTED || key == Wallpapers.KEY_MODE || key == Wallpapers.KEY_LOCK || key == Wallpapers.KEY_LAT || key == Wallpapers.KEY_LON || key == Wallpapers.KEY_LOOK || key == Wallpapers.KEY_MOTION || key == Wallpapers.KEY_ROT || key == Wallpapers.KEY_SKY_SATS || key == Wallpapers.KEY_SKY_PLANES || key == Wallpapers.KEY_PIN) {
                if (key == Wallpapers.KEY_MOTION) { stopTilt(); startTilt() }
                webView?.loadUrl(Wallpapers.urlFor(this@EarthWallpaperService, Wallpapers.selected(this@EarthWallpaperService)) + (if (isPreview) "&intro=0" else ""))
            }
        }

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            Wallpapers.registerListener(this@EarthWallpaperService, prefListener)
            try { val p = Wallpapers.prefs(this@EarthWallpaperService); if (p.getLong("first_set_ts", 0L) == 0L) p.edit().putLong("first_set_ts", System.currentTimeMillis()).apply() } catch (_: Exception) {}
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            /* Reuse the living scene whenever possible: rebuilding the WebView on
               every surface change forced a full page reload (and the 20s intro)
               each time the user returned to the home screen. */
            val vd = virtualDisplay
            if (vd != null && webView != null) {
                try {
                    vd.setSurface(holder.surface)
                    vd.resize(width, height, resources.displayMetrics.densityDpi)
                    return
                } catch (_: Exception) { /* fall through to a clean rebuild */ }
            }
            release()
            val dm = getSystemService(DISPLAY_SERVICE) as DisplayManager
            virtualDisplay = dm.createVirtualDisplay(
                "terra-live", width, height,
                resources.displayMetrics.densityDpi, holder.surface, 0
            )
            val pres = Presentation(this@EarthWallpaperService, virtualDisplay!!.display)
            pres.window?.setBackgroundDrawable(ColorDrawable(Color.BLACK))
            val wv = WebView(pres.context)
            wv.setBackgroundColor(Color.BLACK)
            wv.settings.apply {
                javaScriptEnabled = true
            allowUniversalAccessFromFileURLs = true   /* our own asset page talks to open data APIs without CORS headers (ADS-B) */
                domStorageEnabled = true
                allowFileAccess = true
                mediaPlaybackRequiresUserGesture = false
            }
            wv.loadUrl(Wallpapers.urlFor(this@EarthWallpaperService, Wallpapers.selected(this@EarthWallpaperService)) + (if (isPreview) "&intro=0" else ""))
            pres.setContentView(wv)
            pres.show()
            presentation = pres
            webView = wv
        }

        override fun onVisibilityChanged(visible: Boolean) {
            if (visible) { webView?.onResume(); webView?.resumeTimers(); startTilt() }
            else { stopTilt(); webView?.onPause(); webView?.pauseTimers() }
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            /* Detach from the dying surface but keep the scene alive; the next
               onSurfaceChanged re-attaches it with no reload. */
            try { virtualDisplay?.setSurface(null) } catch (_: Exception) { release() }
            super.onSurfaceDestroyed(holder)
        }

        override fun onDestroy() {
            Wallpapers.unregisterListener(this@EarthWallpaperService, prefListener)
            release()
            super.onDestroy()
        }

        private fun release() {
            stopTilt()
            presentation?.dismiss(); presentation = null
            virtualDisplay?.release(); virtualDisplay = null
            webView?.destroy(); webView = null
        }
    }
}
