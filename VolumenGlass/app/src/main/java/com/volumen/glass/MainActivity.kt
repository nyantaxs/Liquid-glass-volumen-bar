package com.volumen.glass

import android.content.Intent
import android.media.AudioManager
import android.media.MediaRouter2
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.KeyEvent
import android.webkit.*
import androidx.activity.ComponentActivity
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    private lateinit var web: WebView
    private lateinit var audio: AudioManager
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        audio = getSystemService(AudioManager::class.java)
        web = WebView(this)
        web.settings.javaScriptEnabled = true
        web.addJavascriptInterface(Bridge(), "Android")
        web.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, url: String) {
                // Conecta la página con el volumen real y activa la refracción
                view.evaluateJavascript("""
                    window.chrome = window.chrome || {};
                    const pintar = set;
                    window.sync = () => pintar(Android.getVolume());
                    set = n => { pintar(n); Android.setVolume(v); };
                    document.getElementById('out').onclick = () => Android.output();
                    lens(); sync();
                """, null)
            }
        }
        setContentView(web)
        web.loadUrl("file:///android_asset/index.html")
    }

    private fun sync() = web.evaluateJavascript("window.sync && sync()", null)

    override fun onResume() {
        super.onResume()
        sync()
    }

    // Actualiza la barra al usar los botones físicos
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val handled = super.dispatchKeyEvent(event)
        web.postDelayed({ sync() }, 100)
        return handled
    }

    inner class Bridge {
        private val max get() = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)

        @JavascriptInterface
        fun getVolume(): Int =
            (audio.getStreamVolume(AudioManager.STREAM_MUSIC) * 100f / max).roundToInt()

        @JavascriptInterface
        fun setVolume(percent: Int) =
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, (percent * max / 100f).roundToInt(), 0)

        @JavascriptInterface
        fun output() = runOnUiThread {
            val shown = Build.VERSION.SDK_INT >= 34 &&
                MediaRouter2.getInstance(this@MainActivity).showSystemOutputSwitcher()
            if (!shown) startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
        }
    }
}
