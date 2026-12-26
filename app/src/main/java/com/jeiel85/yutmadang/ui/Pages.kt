package com.jeiel85.yutmadang.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.jeiel85.yutmadang.R
import com.jeiel85.yutmadang.core.OUT
import com.jeiel85.yutmadang.core.Score
import com.jeiel85.yutmadang.core.Throw
import com.jeiel85.yutmadang.core.WAIT
import com.jeiel85.yutmadang.shop.Offer
import com.jeiel85.yutmadang.shop.Shop
import com.jeiel85.yutmadang.shop.Why
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val POLICY = "https://jeiel85.github.io/yutmadang/privacy.html"
private val FAINT = Color(0xFF7D6650)
private val LINE = Color(0xFFE6D5B8)
private val SHEET = Color(0xFFFFFAEE)
private val HOT = Color(0xFFBF3D22)

/** A page over the title: a scroll of paper unrolled from the top, with the page's name on the wood it hangs from and a rod at its foot. What it holds scrolls. */
@Composable
private fun Page(name: String, close: () -> Unit, content: @Composable ColumnScope.() -> Unit) = Column(
    // (A touch on the page goes no further: the title is under it.)
    Modifier.fillMaxSize().background(PAPER).pointerInput(Unit) { detectTapGestures { } }.semantics { paneTitle = name }, horizontalAlignment = Alignment.CenterHorizontally,
) {
    Box(
        Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color(0xFF5E361D), Color(0xFF7C4A2A), Color(0xFF4E2B16)))).drawBehind { drawRect(Color(0xFFD9A551), Offset(0f, size.height - 3.dp.toPx()), Size(size.width, 3.dp.toPx())) }
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)).height(56.dp).padding(horizontal = 4.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        IconButton(close, Modifier.size(48.dp)) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "돌아가기", tint = Color(0xFFFFE9B8)) }
        Text(name, Modifier.padding(start = 52.dp).semantics { heading() }, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFFE9B8))
    }
    Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)).padding(horizontal = 18.dp, vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.widthIn(max = 500.dp).fillMaxWidth(), content = content)
    }
    Box(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color(0xFF8A5532), Color(0xFF5E361D)))).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)).height(14.dp))
}
@Composable
private fun Plate(content: @Composable ColumnScope.() -> Unit) = Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(SHEET).border(1.dp, WOOD.copy(alpha = .35f), RoundedCornerShape(6.dp)).padding(horizontal = 16.dp, vertical = 6.dp), content = content)
@Composable
private fun Head(text: String) = Text(text, Modifier.padding(start = 4.dp, top = 18.dp, bottom = 6.dp).semantics { heading() }, fontSize = 16.sp, fontWeight = FontWeight.Black, color = INK)

// ---------------------------------------------------------------- how to play

/** The ways round the board that are shown one after the other: the places each passes, and what is said of it. A piece takes a short way only from a corner it came to stand on. */
private val WAYS = listOf(
    ((1..20) + OUT) to "오른쪽 아래에서 나와 한 바퀴를 돌아요",
    (listOf(1, 2, 3, 4, 5, 21, 22, 23, 28, 29, 20) + OUT) to "모서리에 멈추면 지름길로 가요. 한가운데에도 멈추면 가장 짧아요",
    ((1..10) + listOf(26, 27, 23, 28, 29, 20) + OUT) to "두 번째 모서리에서도 지름길로 가요",
)

/** How to play: what the sticks say, the ways round the board with a piece walking them, and what happens where two pieces meet. */
@Composable
fun How(frozen: Boolean = false, close: () -> Unit) = Page("놀이 방법", close) {
    val flat = ImageBitmap.imageResource(R.drawable.stick_flat); val back = ImageBitmap.imageResource(R.drawable.stick_round); val mat = ImageBitmap.imageResource(R.drawable.mat)
    val gam = ImageBitmap.imageResource(R.drawable.token_gam); val jjok = ImageBitmap.imageResource(R.drawable.token_jjok)
    Text("평평한 쪽이 위로 온 개수만큼 가요", Modifier.padding(start = 4.dp, bottom = 8.dp), fontSize = 16.sp, fontWeight = FontWeight.Black, color = INK)
    Plate {
        for ((i, t) in Throw.entries.withIndex()) {
            if (i > 0) HorizontalDivider(color = LINE)
            Row(Modifier.fillMaxWidth().padding(vertical = 7.dp).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
                Canvas(Modifier.size(104.dp, 58.dp)) { for (k in 0..3) picture(if (k < t.steps % 5) flat else back, Offset(size.width * (.13f + k * .245f), size.height / 2), size.height * .2f, listOf(-5f, 4f, -3f, 6f)[k]) }
                Text(t.word, Modifier.padding(start = 16.dp).width(34.dp), fontSize = 22.sp, fontWeight = FontWeight.Black, color = INK)
                Text("${t.steps}칸", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = INK)
                if (t.again) Text("한 번 더", Modifier.padding(start = 10.dp).clip(RoundedCornerShape(12.dp)).background(SIDES[0]).padding(horizontal = 9.dp, vertical = 2.dp), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
        }
    }
    Head("말이 가는 길")
    // A piece walks each way in turn.
    var way by remember { mutableIntStateOf(if (frozen) 1 else 0) }; var at by remember { mutableIntStateOf(if (frozen) 6 else 0) }; val along = remember { Animatable(if (frozen) .5f else 0f) }
    if (!frozen) LaunchedEffect(Unit) {
        while (true) {
            for (i in WAYS[way].first.indices) { at = i; along.snapTo(0f); along.animateTo(1f, tween(230, easing = FastOutSlowInEasing)); if (WAYS[way].first[i] in listOf(5, 10, 23) && way > 0) delay(420) else delay(40) }
            delay(900); way = (way + 1) % WAYS.size
        }
    }
    Plate {
        Canvas(Modifier.align(Alignment.CenterHorizontally).padding(top = 8.dp).widthIn(max = 280.dp).fillMaxWidth().aspectRatio(1f).semantics { contentDescription = "말이 윷판을 도는 모습" }) {
            board(mat, Offset.Zero, size.width); val places = WAYS[way].first; fun p(place: Int) = if (place == OUT || place == WAIT) Offset(size.width * .97f, size.width * .97f) else Offset(spot(place).x * size.width, spot(place).y * size.width)
            for (i in 0 until places.size - 1) if (places[i + 1] != OUT) drawLine(SIDES[0].copy(alpha = .8f), p(places[i]), p(places[i + 1]), size.width * .016f, StrokeCap.Round)
            drawLine(SIDES[0].copy(alpha = .8f), p(20), p(1), size.width * .016f, StrokeCap.Round)
            val from = p(if (at == 0) 20 else places[at - 1]); val to = p(places[at]); val t = along.value; val gone = places[at] == OUT
            picture(gam, Offset(from.x + (to.x - from.x) * t, from.y + (to.y - from.y) * t - sin(t * 3.1416f) * size.width * .03f), size.width * .12f, alpha = if (gone) 1f - t else 1f)
        }
        Text(WAYS[way].second, Modifier.padding(vertical = 10.dp).fillMaxWidth().heightIn(min = 44.dp), fontSize = 15.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, color = INK, textAlign = TextAlign.Center)
    }
    Head("잡기와 업기")
    Plate {
        Meet("상대 말이 있는 자리에 서면 잡아요. 잡힌 말은 처음으로 돌아가고, 잡은 쪽은 한 번 더 던져요.") { val r = size.width * .5f; picture(jjok, Offset(size.width * .72f, size.height * .36f), r, 18f, .45f); shade(Offset(size.width * .36f, size.height * .6f), r); picture(gam, Offset(size.width * .36f, size.height * .6f), r) }
        HorizontalDivider(color = LINE)
        Meet("내 말이 있는 자리에 서면 업혀서 함께 가요.") { val r = size.width * .56f; shade(Offset(size.width * .54f, size.height * .6f), r); picture(gam, Offset(size.width * .54f, size.height * .6f), r); picture(gam, Offset(size.width * .44f, size.height * .42f), r) }
    }
    Head("이기려면")
    Plate { Text("말 넷이 먼저 다 나가면 이겨요. 처음 자리에 꼭 맞게 선 말은 아직 판 위에 있고, 그 자리를 지나쳐야 나가요.", Modifier.padding(vertical = 10.dp), fontSize = 15.sp, lineHeight = 22.sp, color = INK) }
    Spacer(Modifier.height(10.dp))
}
/** What happens where two pieces meet: a little picture, and the words beside it. */
@Composable
private fun Meet(what: String, draw: DrawScope.() -> Unit) = Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
    Canvas(Modifier.size(72.dp, 64.dp)) { draw() }; Text(what, Modifier.padding(start = 12.dp), fontSize = 15.sp, lineHeight = 22.sp, color = INK)
}

// ---------------------------------------------------------------- settings

/**
 * The settings: sound and the shakes in the hand, taking the ads away for good (`buy` opens Play's sheet), and the games won and lost, which can be wiped (`wipe`).
 * What is shown about the ads is what the shop knows: a price to buy at only when Play named one.
 */
@Composable
fun Settings(taste: Taste, shop: Shop, score: Score, version: String, buy: () -> Unit, wipe: () -> Unit, close: () -> Unit) = Page("설정", close) {
    var asking by remember { mutableStateOf(false) }
    Plate { Toggle("소리", taste.sound) { taste.sound(it) }; HorizontalDivider(color = LINE); Toggle("진동", taste.feel) { taste.feel(it) } }

    Head("기록")
    Plate {
        if (score.any) Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 2.dp)) { Count("이긴 판", "${score.won}번"); Count("진 판", "${score.lost}번") }
        else Text("아직 기록이 없어요", Modifier.padding(top = 14.dp), fontSize = 15.sp, color = INK)
        TextButton({ asking = true }, Modifier.heightIn(min = 48.dp), enabled = score.any) { Text("기록 지우기", fontSize = 15.sp, color = if (score.any) HOT else FAINT.copy(alpha = .5f)) }
    }

    Head("광고")
    Plate {
        val offer = shop.offer
        Text("광고 영구 제거", Modifier.padding(top = 10.dp), fontSize = 17.sp, fontWeight = FontWeight.Bold, color = INK)
        Text("한 번 사면 이 게임의 광고가 모두 사라져요.", Modifier.padding(top = 3.dp), fontSize = 14.sp, lineHeight = 20.sp, color = FAINT)
        when (offer) {
            Offer.Owned -> Row(Modifier.padding(top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.CheckCircle, null, Modifier.size(22.dp), tint = WOOD); Text("광고를 지웠어요", Modifier.padding(start = 6.dp), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = INK)
            }
            is Offer.Open -> Button(buy, Modifier.padding(top = 12.dp).fillMaxWidth().heightIn(min = 52.dp), shape = RoundedCornerShape(12.dp)) { Text("${offer.price}에 사기", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
            else -> Text(
                when (offer) {
                    Offer.Waiting -> "결제가 끝나기를 기다리고 있어요."
                    is Offer.Closed -> when (offer.why) { Why.NoPlay -> "이 기기에서는 Play 결제를 쓸 수 없어요."; Why.NotOnSale -> "아직 판매를 시작하지 않았어요."; Why.NoAnswer -> "Play 스토어에 닿지 못했어요." }
                    else -> "Play 스토어에 물어보는 중이에요."
                },
                Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(LINE).padding(horizontal = 12.dp, vertical = 10.dp), fontSize = 14.sp, color = INK,
            )
        }
        // (Asked again, Play also finds a purchase that was made on another device.)
        if (offer != Offer.Owned) TextButton({ shop.ask() }, Modifier.heightIn(min = 48.dp)) { Text("구매 복원", fontSize = 15.sp, color = INK) } else Spacer(Modifier.height(2.dp))
    }
    Policy()
    Text("버전 $version", Modifier.fillMaxWidth(), fontSize = 13.sp, color = FAINT, textAlign = TextAlign.Center)

    if (asking) AlertDialog(
        onDismissRequest = { asking = false }, title = { Text("기록을 지울까요?") }, text = { Text("이긴 판과 진 판의 수가 지워져요.") },
        confirmButton = { TextButton({ asking = false; wipe() }) { Text("지우기", color = HOT) } }, dismissButton = { TextButton({ asking = false }) { Text("닫기", color = INK) } }, containerColor = PAPER,
    )
}

/** A number of the record over what it counts. */
@Composable
private fun RowScope.Count(what: String, number: String) = Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally) {
    // (Set by the line the letters stand on: with and without Hangul in it a line is not as high.)
    Text(number, Modifier.paddingFromBaseline(top = 22.sp), fontSize = 19.sp, fontWeight = FontWeight.Black, color = INK, maxLines = 1); Text(what, Modifier.padding(top = 2.dp), fontSize = 12.sp, color = FAINT, textAlign = TextAlign.Center)
}

/** The way to the privacy policy, which is a page on the web. Where nothing can open it, its address is written out to be read. */
@Composable
private fun Policy() {
    val context = LocalContext.current; var bare by remember { mutableStateOf(false) }
    TextButton({ try { context.startActivity(Intent(Intent.ACTION_VIEW, POLICY.toUri())) } catch (_: ActivityNotFoundException) { bare = true } }, Modifier.padding(top = 12.dp).fillMaxWidth().heightIn(min = 48.dp)) { Text("개인정보처리방침", fontSize = 15.sp, color = INK) }
    if (bare) Text(POLICY, Modifier.padding(bottom = 10.dp).fillMaxWidth(), fontSize = 14.sp, color = INK, textAlign = TextAlign.Center)
}
@Composable
private fun Toggle(name: String, on: Boolean, set: (Boolean) -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 56.dp).toggleable(on, role = Role.Switch, onValueChange = set), verticalAlignment = Alignment.CenterVertically,
) { Text(name, Modifier.weight(1f), fontSize = 16.sp, color = INK); Switch(on, null) }

// ---------------------------------------------------------------- credits

/** Who made the game, and what it is made with. */
@Composable
fun Credits(version: String, close: () -> Unit) = Page("만든 이들", close) {
    Column(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Name(210.dp)
        Text("버전 $version", Modifier.padding(top = 12.dp), fontSize = 13.sp, color = FAINT)
    }
    Head("만든 곳")
    Plate { Line("기획 · 개발", "EL Studio"); HorizontalDivider(color = LINE); Line("그림", "이미지 생성 AI로 그렸어요"); HorizontalDivider(color = LINE); Line("소리", "게임 안에서 만들어 내는 소리예요") }
    Head("쓰인 것들")
    Plate {
        Line("Jetpack Compose · AndroidX", "Apache License 2.0"); HorizontalDivider(color = LINE); Line("Kotlin · kotlinx.coroutines", "Apache License 2.0"); HorizontalDivider(color = LINE)
        Line("Google Mobile Ads SDK", "Google"); HorizontalDivider(color = LINE); Line("Google Play Billing Library", "Google")
    }
    Text("© 2026 EL Studio", Modifier.padding(top = 20.dp).fillMaxWidth(), fontSize = 13.sp, color = FAINT, textAlign = TextAlign.Center)
}

@Composable
private fun Line(what: String, who: String) = Column(Modifier.fillMaxWidth().padding(vertical = 10.dp).semantics(mergeDescendants = true) {}) {
    Text(what, fontSize = 13.sp, color = FAINT); Text(who, Modifier.padding(top = 2.dp), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = INK)
}
