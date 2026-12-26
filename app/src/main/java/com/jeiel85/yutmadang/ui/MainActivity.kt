package com.jeiel85.yutmadang.ui

import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import com.jeiel85.yutmadang.core.Breaks
import com.jeiel85.yutmadang.core.Score
import com.jeiel85.yutmadang.shop.NoAds
import com.jeiel85.yutmadang.shop.PlayAds
import com.jeiel85.yutmadang.shop.PlayShop

class MainActivity : ComponentActivity() {
    private lateinit var sound: Sound
    private lateinit var shop: PlayShop
    private val kept by lazy { getSharedPreferences("play", Context.MODE_PRIVATE) }
    private var resumed = false
    private var focused = false
    private var asked = false
    /** Whether the game is in front: resumed, and its window the one that is touched (not under the notification shade, a system dialog or an ad). */
    private var awake by mutableStateOf(false)
    /** In a build that can be debugged, which screen is up and what the shop and the ads do is also written to the log (tag "yutmadang"), for tools/play.py. */
    private val tell: ((String) -> Unit)? by lazy { if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) { words: String -> Log.d("yutmadang", words); Unit } else null }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sound = Sound(this)
        shop = PlayShop(this, kept, tell)
        bars(true)
        // (A debug build can be started at the table, for tools/play.py: --ez play true; with every new game beginning in a position of its own: --es from "1;0;0;D;…"; without ads, so that none comes between its touches:
        // --ez ads false; or with a full-screen ad due after the very first game, to see one: --ez eager true.)
        val play = tell != null && intent.getBooleanExtra("play", false)
        val match = Match(kept.getString("log", "").orEmpty(), Score(kept.getInt("won", 0), kept.getInt("lost", 0)), if (tell != null) intent.getStringExtra("from").orEmpty() else "") { log, score ->
            kept.edit { putString("log", log); putInt("won", score.won); putInt("lost", score.lost) }
        }
        val ads = if (tell != null && !intent.getBooleanExtra("ads", true)) NoAds else PlayAds(this, { shop.free }, if (tell != null && intent.getBooleanExtra("eager", false)) Breaks(1, 0) else Breaks(), tell)
        val taste = Taste(kept.getBoolean("sound", true), kept.getBoolean("feel", true)) { name, on -> kept.edit { putBoolean(name, on) } }
        val version = packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
        setContent {
            sound.on = taste.sound
            MaterialTheme(lightColorScheme(primary = INK, onPrimary = PAPER, surface = PAPER, onSurface = INK)) {
                App(match, sound, taste, shop, ads, buy = { shop.buy(this) }, version = version, awake = awake, first = if (play) Screen.Play else Screen.Logo, bars = ::bars, tell = tell)
            }
        }
    }
    /** The marks of the system's bars: light ones over the dusk of the title, dark ones over the paper the board lies on. */
    private fun bars(dark: Boolean) = (if (dark) SystemBarStyle.dark(0) else SystemBarStyle.light(0, 0)).let { enableEdgeToEdge(it, it) }
    // (Coming back, Play is asked again what is owned: a purchase may have been made, or given back, meanwhile.)
    override fun onResume() { super.onResume(); resumed = true; awake = focused; if (asked) shop.ask(); asked = true }
    override fun onPause() { resumed = false; awake = false; super.onPause() }
    override fun onWindowFocusChanged(hasFocus: Boolean) { super.onWindowFocusChanged(hasFocus); focused = hasFocus; awake = resumed && focused }
    override fun onDestroy() { shop.close(); sound.release(); super.onDestroy() }
}
