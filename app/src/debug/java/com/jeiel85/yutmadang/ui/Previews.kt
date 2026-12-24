package com.jeiel85.yutmadang.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.jeiel85.yutmadang.core.Cast
import com.jeiel85.yutmadang.core.Game
import kotlin.random.Random

/** The screens as pictures, for looking at them without a device: `android preview render` draws each of these. */
@Composable
private fun Screen(log: String, finish: Boolean = false, inHand: Int? = null, fallen: Cast? = null) {
    val sound = remember { object : Sounds { override fun clack() {}; override fun tok() {}; override fun caught() {}; override fun out() {}; override fun won() {}; override fun lost() {} } }
    val game = remember { Game(log).also { if (finish) it.play(it.moves().first { move -> move.from != 0 }) } }
    MaterialTheme(lightColorScheme(primary = INK, onPrimary = PAPER, surface = PAPER, onSurface = INK)) {
        Box(Modifier.fillMaxSize().background(PAPER)) { Table(game, sound, remember { Random(1) }, true, 3, 2, {}, {}, {}, {}, inHand, fallen) }
    }
}

private const val MID = "1;0;0;GL;5.5.12.30;8.23.0.0"

@Preview(name = "start", widthDp = 360, heightDp = 760) @Composable private fun Start() = Screen("")
@Preview(name = "mid", widthDp = 360, heightDp = 760) @Composable private fun Mid() = Screen(MID)
@Preview(name = "picked", widthDp = 360, heightDp = 760) @Composable private fun Picked() = Screen(MID, inHand = 5)
@Preview(name = "thrown", widthDp = 360, heightDp = 760) @Composable private fun Thrown() = Screen("1;0;0;L;5.5.12.30;8.23.0.0", fallen = Cast(listOf(true, false, true, true)))
@Preview(name = "theirs", widthDp = 360, heightDp = 760) @Composable private fun Theirs() = Screen("1;1;1;Y;3.0.0.0;14.14.30.0")
@Preview(name = "won", widthDp = 360, heightDp = 760) @Composable private fun Won() = Screen("1;0;0;D;20.30.30.30;0.3.27.30", finish = true)
@Preview(name = "wide", widthDp = 800, heightDp = 380) @Composable private fun Wide() = Screen(MID)
@Preview(name = "small", widthDp = 320, heightDp = 480) @Composable private fun Small() = Screen("1;0;0;G;5.5.12.30;8.23.0.0", fallen = Cast(listOf(false, true, false, true)))
