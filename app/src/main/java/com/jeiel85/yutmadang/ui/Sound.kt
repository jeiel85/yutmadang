package com.jeiel85.yutmadang.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.util.Log
import java.io.DataOutputStream
import java.io.File
import java.io.IOException
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/** What the game asks to hear. The screen knows only this, so that it can be drawn where nothing can sound (the previews). */
interface Sounds {
    fun clack()
    fun tok()
    fun caught()
    fun out()
    fun won()
    fun lost()
}

/** Sticks falling on a mat, a piece set down, and a few short tunes, made here instead of shipped as files. */
class Sound(context: Context) : Sounds {
    var on = true
    private val pool = SoundPool.Builder().setMaxStreams(6).setAudioAttributes(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
    ).build()
    private val dir = context.cacheDir
    @Volatile private var clacks = emptyList<Int?>()
    @Volatile private var tok: Int? = null
    @Volatile private var caught: Int? = null
    @Volatile private var out: Int? = null
    @Volatile private var won: Int? = null
    @Volatile private var lost: Int? = null

    init {
        // Making the waves takes seconds on a slow phone, so the game starts without waiting for them.
        thread(name = "sound", priority = Thread.MIN_PRIORITY) {
            /** A knock on wood beginning at `at`: two short tones and a little noise, gone in a twentieth of a second. */
            fun knock(t: Double, at: Double, pitch: Double, noise: Double) = if (t < at) 0.0 else (t - at).let { d -> (sin(2 * PI * pitch * d) + .5 * sin(2 * PI * pitch * 2.4 * d) + noise) * exp(-70 * d) * (d / .001).coerceAtMost(1.0) }
            // Four sticks do not land at once. Three ways of falling, so that a throw does not always sound the same.
            clacks = (0..2).map { k ->
                val random = Random(k + 5); val hits = List(4 + k) { random.nextDouble(0.0, .28) to random.nextDouble(700.0, 1300.0) }
                load("clack-v1-$k", .5) { t -> hits.sumOf { (at, pitch) -> knock(t, at, pitch, random.nextDouble(-.4, .4)) } * .3 }
            }
            tok = load("tok-v1", .2) { t -> knock(t, 0.0, 520.0, 0.0) * .55 }
            // Caught: a knock, and a tone sliding down as the piece goes back.
            caught = load("caught-v1", .5) { t -> knock(t, 0.0, 380.0, 0.0) * .5 + sin(2 * PI * (520 * t - 420 * t * t)) * sin(PI * t / .5).pow(2) * .25 }
            /** A soft struck note. */
            fun note(t: Double, at: Double, pitch: Double) = if (t < at) 0.0 else (t - at).let { d -> (sin(2 * PI * pitch * d) + .3 * sin(4 * PI * pitch * d)) * exp(-5 * d) * (d / .004).coerceAtMost(1.0) }
            out = load("out-v1", .9) { t -> (note(t, 0.0, 659.3) + note(t, .12, 987.8)) * .3 }
            won = load("won-v1", 2.0) { t -> (note(t, 0.0, 523.3) + note(t, .16, 659.3) + note(t, .32, 784.0) + note(t, .56, 1046.5)) * .26 }
            lost = load("lost-v1", 1.4) { t -> (note(t, 0.0, 392.0) + note(t, .3, 329.6)) * .26 }
        }
    }

    /** The sticks land. */
    override fun clack() = play(clacks.randomOrNull(), .5f)
    /** A piece is set down on a place. */
    override fun tok() = play(tok, .35f)
    override fun caught() = play(caught, .5f)
    /** A piece has left the board. */
    override fun out() = play(out, .5f)
    override fun won() = play(won, .6f)
    override fun lost() = play(lost, .5f)
    fun release() = pool.release()

    private fun play(id: Int?, volume: Float) { if (on && id != null) pool.play(id, volume, volume, 1, 0, 1f) }

    private fun load(name: String, seconds: Double, wave: (Double) -> Double): Int? = try {
        val file = File(dir, "$name.wav"); val n = (RATE * seconds).toInt()
        // Written once and kept; a half-written file from a killed app never gets the final name.
        if (!file.exists()) {
            val part = File.createTempFile(name, ".part", dir)
            DataOutputStream(part.outputStream().buffered()).use { o ->
                fun le(v: Int, bytes: Int) = repeat(bytes) { o.write(v shr (8 * it)) }
                o.writeBytes("RIFF"); le(36 + n * 2, 4); o.writeBytes("WAVEfmt "); le(16, 4); le(1, 2); le(1, 2); le(RATE, 4); le(RATE * 2, 4); le(2, 2); le(16, 2); o.writeBytes("data"); le(n * 2, 4)
                for (i in 0 until n) le((wave(i / RATE.toDouble()).coerceIn(-1.0, 1.0) * ((n - i) / 2000.0).coerceAtMost(1.0) * 32000).toInt(), 2)
            }
            if (!part.renameTo(file)) throw IOException("cannot rename $part")
        }
        pool.load(file.path, 1)
    } catch (e: IOException) { Log.w("Yutmadang", "no sound: $name could not be written", e); null }

    private companion object { const val RATE = 22050 }
}
