package com.jeiel85.yutmadang.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jeiel85.yutmadang.core.*
import com.jeiel85.yutmadang.shop.*

/** The screens as pictures, for looking at them without a device: `android preview render` draws each of these. Nothing sounds and nobody moves in any of them. */
import kotlin.random.Random

private object Mute : Sounds { override fun clack() {}; override fun tok() {}; override fun caught() {}; override fun out() {}; override fun won() {}; override fun lost() {} }

/** The screens as pictures, for looking at them without a device: `android preview render` draws each of these. */
@Composable
private fun Screen(log: String, finish: Boolean = false, inHand: Int? = null, fallen: Cast? = null, open: String = "") {
    val match = remember { Match(log, Score(3, 2)).also { m -> if (finish) m.game.let { it.play(it.moves().first { move -> move.from != 0 }) } } }
    MaterialTheme(lightColorScheme(primary = INK, onPrimary = PAPER, surface = PAPER, onSurface = INK)) {
        Box(Modifier.fillMaxSize().background(PAPER)) { Table(match, Mute, remember { Random(1) }, true, {}, open = open, inHand = inHand, fallen = fallen) }
    }
}

private const val MID = "1;0;0;GL;5.5.12.30;8.23.0.0"

@Preview(widthDp = 360, heightDp = 760) @Composable fun Start() = Screen("")
@Preview(widthDp = 360, heightDp = 760) @Composable fun Mid() = Screen(MID)
@Preview(widthDp = 360, heightDp = 760) @Composable fun Picked() = Screen(MID, inHand = 5)
@Preview(widthDp = 360, heightDp = 760) @Composable fun Thrown() = Screen("1;0;0;L;5.5.12.30;8.23.0.0", fallen = Cast(listOf(true, false, true, true)))
@Preview(widthDp = 360, heightDp = 760) @Composable fun Theirs() = Screen("1;1;1;Y;3.0.0.0;14.14.30.0")
@Preview(widthDp = 360, heightDp = 760) @Composable fun Won() = Screen("1;0;0;D;20.30.30.30;0.3.27.30", finish = true)
@Preview(widthDp = 800, heightDp = 380) @Composable fun Wide() = Screen(MID)
@Preview(widthDp = 320, heightDp = 480) @Composable fun Small() = Screen("1;0;0;G;5.5.12.30;8.23.0.0", fallen = Cast(listOf(false, true, false, true)))
@Preview(widthDp = 360, heightDp = 760) @Composable fun Paused() = Screen(MID, open = "pause")
@Preview(widthDp = 360, heightDp = 760) @Composable fun Rules() = Screen(MID, open = "rules")

/** The screens around the table. A shop that says what it is told to, and no ads: neither can be had where the pictures are drawn. */
@Composable
private fun Shell(first: Screen = Screen.Title, page: String = "", score: Score = Score(12, 9), offer: Offer = Offer.Closed(Why.NotOnSale), going: Boolean = false, ads: Ads = NoAds, doors: Float = 0f) {
    val shop = remember { object : Shop { override val offer = offer; override fun buy(activity: android.app.Activity) {}; override fun ask() {} } }
    MaterialTheme(lightColorScheme(primary = INK, onPrimary = PAPER, surface = PAPER, onSurface = INK)) {
        App(remember { Match(if (going) MID else "", score) }, Mute, remember { Taste(true, true) { _, _ -> } }, shop, ads, {}, "0.2.0", first = first, page = page, doors = doors, frozen = true)
    }
}
/** A band where the ad would be, drawn grey. */
private object Band : Ads {
    override val on = true
    @Composable override fun Banner(modifier: Modifier) = Box(modifier.fillMaxWidth().height(58.dp).background(Color(0x66000000)), contentAlignment = Alignment.Center) { Text("광고 자리", color = Color.White, fontSize = 13.sp) }
    override fun finished() {}
    override fun between(then: () -> Unit) = then()
}
@Preview(widthDp = 411, heightDp = 914) @Composable fun Mark() = Shell(Screen.Logo)
@Preview(widthDp = 411, heightDp = 914) @Composable fun Menu() = Shell(score = Score())
@Preview(widthDp = 411, heightDp = 914) @Composable fun MenuGoing() = Shell(going = true, ads = Band)
@Preview(widthDp = 411, heightDp = 914) @Composable fun Doors() = Shell(doors = .8f)
@Preview(widthDp = 411, heightDp = 1500) @Composable fun HowTo() = Shell(page = "how")
@Preview(widthDp = 411, heightDp = 914) @Composable fun Setting() = Shell(page = "settings")
@Preview(widthDp = 411, heightDp = 914) @Composable fun SettingSale() = Shell(page = "settings", score = Score(), offer = Offer.Open("₩2,500"))
@Preview(widthDp = 411, heightDp = 914) @Composable fun SettingOwned() = Shell(page = "settings", offer = Offer.Owned)
@Preview(widthDp = 411, heightDp = 914) @Composable fun Credit() = Shell(page = "credits")
@Preview(widthDp = 914, heightDp = 411) @Composable fun MenuWide() = Shell(going = true, ads = Band)
@Preview(widthDp = 320, heightDp = 480) @Composable fun MenuSmall() = Shell(going = true, ads = Band)
@Preview(widthDp = 411, heightDp = 914, fontScale = 1.6f) @Composable fun MenuLarge() = Shell(ads = Band)
@Preview(widthDp = 600, heightDp = 960) @Composable fun MenuTablet() = Shell(ads = Band)
