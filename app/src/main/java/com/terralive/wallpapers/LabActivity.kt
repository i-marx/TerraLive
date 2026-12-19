package com.terralive.wallpapers

import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.webkit.WebView
import android.widget.FrameLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

/** Test lab (test builds only): the real wallpaper scenes with a control panel
 *  to switch view, place, time, clouds and layers, so we can judge each part. */
class LabActivity : AppCompatActivity() {
    private lateinit var web: WebView
    private var sky = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.BLACK
        val root = FrameLayout(this)
        web = WebView(this)
        web.setBackgroundColor(Color.BLACK)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.settings.allowFileAccess = true
        web.settings.allowUniversalAccessFromFileURLs = true
        root.addView(web, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)
        load()
    }

    private fun load() {
        val p = Wallpapers.prefs(this)
        val lat = p.getFloat(Wallpapers.KEY_LAT, 54.69f)
        val lon = p.getFloat(Wallpapers.KEY_LON, 25.28f)
        val la = if (lat.isNaN()) 54.69f else lat
        val lo = if (lon.isNaN()) 25.28f else lon
        web.loadUrl(
            if (sky) "file:///android_asset/wallpapers/skylive/index.html?lab=1&lat=$la&lon=$lo"
            else "file:///android_asset/wallpapers/earth/index.html?lab=1&mode=closeup&intro=0&motion=0&lat=$la&lon=$lo&mylat=$la&mylon=$lo"
        )
    }

    override fun onPause() { super.onPause(); web.onPause() }
    override fun onResume() { super.onResume(); web.onResume() }
    override fun onDestroy() { web.destroy(); super.onDestroy() }
}
