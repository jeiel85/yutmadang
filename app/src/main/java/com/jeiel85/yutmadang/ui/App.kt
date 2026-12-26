package com.jeiel85.yutmadang.ui

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.jeiel85.yutmadang.shop.Ads
import com.jeiel85.yutmadang.shop.Shop
import kotlin.random.Random
import kotlinx.coroutines.launch

/** The screens of the game: the studio's mark, the title with its menu, and the table. */
enum class Screen { Logo, Title, Play }

/** A little shake in the hand: a tick (the sticks fall), a good one (a piece caught, a game won), a bad one (a piece of one's own caught, a game lost). */
enum class Shake { Tick, Good, Bad }
private fun View.shake(s: Shake) = performHapticFeedback(when (s) {
    Shake.Tick -> HapticFeedbackConstants.CLOCK_TICK
    Shake.Good -> if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY
    Shake.Bad -> if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS
})

/** What the player set: sound, and the shakes in the hand. `keep` writes a setting down under its name. */
class Taste(sound: Boolean, feel: Boolean, private val keep: (String, Boolean) -> Unit) {
    var sound by mutableStateOf(sound); private set
    var feel by mutableStateOf(feel); private set
    fun sound(on: Boolean) { sound = on; keep("sound", on) }
    fun feel(on: Boolean) { feel = on; keep("feel", on) }
}

/**
 * The whole game: the studio's mark when it is opened, then the title in the yard, and from there indoors to the table: paper doors slide shut before the one and open on the other.
 * From the title a game is started or gone on with, or how to play, the settings and the credits are unrolled; from the table back to the title (a game that is not over is kept).
 * `first` is the screen to begin on (the table, when tools/play.py asks for it). `page` is for drawing the title with a page open ("how", "settings", "credits"), `doors` for drawing it with the doors so far shut.
 * `bars` is told whether the marks of the system's bars lie on something dark. `tell`, if given, is told which screen is up: "screen title -", "screen title settings", "screen play -".
 */
@Composable
fun App(match: Match, sound: Sounds, taste: Taste, shop: Shop, ads: Ads, buy: () -> Unit, version: String, awake: Boolean = true, first: Screen = Screen.Logo,
        page: String = "", doors: Float = 0f, frozen: Boolean = false, bars: (Boolean) -> Unit = {}, tell: ((String) -> Unit)? = null) {
    var screen by rememberSaveable { mutableStateOf(first) }
    var open by rememberSaveable { mutableStateOf(page) }
    val view = LocalView.current; val scope = rememberCoroutineScope(); val random = remember { Random(System.nanoTime()) }
    val feel = remember(view) { { s: Shake -> if (taste.feel) view.shake(s) } }
    // How far the doors are shut, from 0 to 1.
    val shut = remember { Animatable(doors) }
    fun go(to: Screen, meanwhile: () -> Unit = {}) {
        if (shut.isRunning) return
        scope.launch { shut.animateTo(1f, tween(260, easing = FastOutSlowInEasing)); meanwhile(); screen = to; shut.animateTo(0f, tween(360, 60, FastOutSlowInEasing)) }
    }

    LaunchedEffect(screen) { bars(screen != Screen.Play) }
    if (tell != null) LaunchedEffect(screen, open) { tell("screen ${screen.name.lowercase()} ${if (screen == Screen.Title && open != "") open else "-"}") }

    Box(Modifier.fillMaxSize()) {
        when (screen) {
            Screen.Play -> Box(Modifier.fillMaxSize().background(PAPER)) {
                Table(match, sound, random, taste.sound, setSound = { taste.sound(!taste.sound) }, awake = awake, ads = ads, feel = feel, leave = { go(Screen.Title) }, tell = tell)
            }
            else -> if (screen == Screen.Title) {
                // (Under an open page the title is not there for a screen reader: only the page is read and touched.)
                Box(if (open != "") Modifier.fillMaxSize().clearAndSetSemantics { } else Modifier.fillMaxSize()) {
                    Title(match.score, remember(match.game) { match.under }, sound, ads, frozen, start = { go(Screen.Play) { if (match.under || match.game.winner != null) match.fresh() } }, resume = { go(Screen.Play) }, show = { open = it })
                }
                // (The page that is going away is still drawn while it goes.)
                var last by remember { mutableStateOf(open) }
                if (open != "") last = open
                BackHandler(open != "") { open = "" }
                AnimatedVisibility(open != "", enter = expandVertically(tween(360, easing = FastOutSlowInEasing), Alignment.Bottom), exit = shrinkVertically(tween(260), Alignment.Bottom)) {
                    when (last) {
                        "how" -> How(frozen) { open = "" }
                        "settings" -> Settings(taste, shop, match.score, version, buy, wipe = { match.wipe() }) { open = "" }
                        else -> Credits(version) { open = "" }
                    }
                }
            }
        }
        // (While the doors move nothing behind them can be touched.)
        if (shut.value > 0f) Canvas(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } }) { doors(shut.value) }
        AnimatedVisibility(screen == Screen.Logo, enter = fadeIn(), exit = fadeOut(tween(360))) { Logo({ if (screen == Screen.Logo) screen = Screen.Title }, frozen) }
    }
}

/** Two paper doors, `shut` as far as that (0: out of sight, 1: they meet in the middle): a wooden frame, thin slats, and paper with light behind it. */
private fun DrawScope.doors(shut: Float) {
    val w = size.width / 2; val h = size.height; val frame = 14.dp.toPx(); val slat = 3.dp.toPx(); val wood = Color(0xFF7B4A28); val dark = Color(0xFF54301A)
    for (side in 0..1) translate(if (side == 0) -w * (1 - shut) else size.width - w * shut) {
        drawRect(Brush.verticalGradient(listOf(Color(0xFFFFE9B8), Color(0xFFFFF6DD), Color(0xFFFFE3A6))), size = Size(w, h))
        val across = ((w - 2 * frame) / 26.dp.toPx()).toInt().coerceAtLeast(3); val step = (w - 2 * frame) / across
        for (k in 1 until across) drawRect(wood, Offset(frame + k * step - slat / 2, 0f), Size(slat, h))
        // The slats that lie across come in three groups, as on such doors.
        for (group in listOf(.12f, .5f, .84f)) for (k in -1..1) drawRect(wood, Offset(0f, h * group + k * 22.dp.toPx()), Size(w, slat))
        drawRect(wood, Offset(frame / 2, frame / 2), Size(w - frame, h - frame), style = Stroke(frame)); drawRect(dark, size = Size(w, h), style = Stroke(2.dp.toPx()))
        // The ring to pull it by, by the edge where the two meet.
        val ring = Offset(if (side == 0) w - frame / 2 else frame / 2, h * .55f); drawCircle(Color(0xFFE2B354), 9.dp.toPx(), ring); drawCircle(dark, 5.dp.toPx(), ring, style = Stroke(2.dp.toPx()))
    }
}
