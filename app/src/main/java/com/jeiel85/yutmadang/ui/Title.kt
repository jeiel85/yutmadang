package com.jeiel85.yutmadang.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jeiel85.yutmadang.R
import com.jeiel85.yutmadang.core.Score
import com.jeiel85.yutmadang.shop.Ads
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// Where things are in the picture (res/drawable-nodpi/title.webp, 1024 wide, see tools/art.py), in its own rows: the foot of the eave with its lanterns, where the houses to the left and right begin under it
// (between the two is nothing but sky, which can be drawn as high as the screen needs), the hills, the mat, and its foot.
private const val WIDTH = 1024f
private const val EAVE = 276
private const val HOUSES = 318
private const val HILLS = 740
private const val MAT = 935
private const val MAT_FOOT = 1486
private const val TALL = 1536

/** Rows `from` to `to` of the picture, laid from `top` to `foot` (whole pixels, so that no seam shows between two of them). */
private fun DrawScope.rows(im: ImageBitmap, from: Int, to: Int, left: Float, wide: Float, top: Float, foot: Float) {
    val k = im.width / WIDTH; val a = top.roundToInt(); val b = foot.roundToInt(); if (b <= a) return
    val y0 = (from * k).roundToInt(); drawImage(im, IntOffset(0, y0), IntSize(im.width, ((to * k).roundToInt() - y0).coerceAtLeast(1)), IntOffset(left.roundToInt(), a), IntSize(wide.roundToInt(), b - a))
}

/**
 * The title: a yard at dusk, the game's name on a board that hangs from the eave, and on the mat the yut sticks, which are the menu: they fall from the air as the title comes up, and lie there to be touched.
 * The eave keeps to the top of the screen and the mat to its foot; the sky between them is as high as the screen leaves it. Where the screen is low the eave is out of sight.
 * `going` is whether a game was left unfinished: then it can be gone on with. `ads` has the foot of the screen.
 */
@Composable
fun Title(score: Score, going: Boolean, sound: Sounds, ads: Ads, frozen: Boolean = false, start: () -> Unit, resume: () -> Unit, show: (String) -> Unit) {
    val picture = ImageBitmap.imageResource(R.drawable.title); val density = LocalDensity.current
    // The sticks in the air: 0 up there, 1 lying on the mat.
    val falls = remember { List(6) { Animatable(if (frozen) 1f else 0f) } }; val down = remember { Animatable(if (frozen) 1f else 0f) }
    if (!frozen) LaunchedEffect(Unit) {
        launch { down.animateTo(1f, spring(dampingRatio = .5f, stiffness = 120f)) }
        delay(260); for ((i, f) in falls.withIndex()) launch { delay(i * 45L); f.animateTo(1f, tween(520, easing = FastOutLinearInEasing)) }
        delay(600); sound.clack()
    }
    Box(Modifier.fillMaxSize().background(Color(0xFF223F86))) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val band = if (ads.on) 58.dp else 0.dp; val lowest = with(density) { WindowInsets.safeDrawing.getBottom(this).toDp() }; val inset = with(density) { WindowInsets.safeDrawing.getTop(this).toDp() }
            val across = maxWidth; val floor = maxHeight - band - lowest; val wide = across > maxHeight; val low = !wide && maxHeight < 620.dp
            val s = if (wide) across / WIDTH else minOf(across * 1.14f, 700.dp).coerceAtLeast(across) / WIDTH
            // Where the picture's last row lies; on its side the screen shows the yard's wall and the near end of the mat only.
            val foot = if (wide) floor + s * (TALL - 1130) else floor; val spare = if (wide) (-1).dp else floor - s * TALL
            Canvas(Modifier.fillMaxSize()) {
                val u = s.toPx(); val w = WIDTH * u; val x = (size.width - w) / 2; val base = foot.toPx(); fun y(row: Int) = base - (TALL - row) * u
                if (spare > 0.dp) { rows(picture, 0, EAVE, x, w, 0f, EAVE * u); rows(picture, EAVE, HOUSES, x, w, EAVE * u, y(HOUSES)) } else rows(picture, 0, HOUSES, x, w, y(0), y(HOUSES))
                rows(picture, HOUSES, TALL, x, w, y(HOUSES), base); rows(picture, TALL - 3, TALL, x, w, base, maxOf(base, size.height))
            }
            // The board with the name hangs in the open sky.
            val open = if (spare > 0.dp) s * EAVE + 4.dp else inset + 8.dp; val hills = if (wide) floor else foot - s * (TALL - HILLS)
            val name: @Composable (Dp) -> Unit = { size ->
                Column(Modifier.graphicsLayer { translationY = (down.value - 1f) * 260.dp.toPx() }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Name(size, cords = !wide)
                    if (score.any) Text("${score.won}승 ${score.lost}패", Modifier.padding(top = 10.dp).clip(RoundedCornerShape(8.dp)).background(Color(0x99152450)).padding(horizontal = 14.dp, vertical = 5.dp), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFFE9B8))
                }
            }
            val menu: @Composable (Modifier) -> Unit = { m ->
                val gap = if (low) 7.dp else 9.dp
                Column(m, verticalArrangement = Arrangement.spacedBy(gap)) {
                    val high = if (low) 48.dp else 56.dp
                    if (going) Row(horizontalArrangement = Arrangement.spacedBy(gap)) { Stick("이어 하기", true, Modifier.weight(1.3f).height(high), 19, falls[0], resume); Stick("새로 하기", true, Modifier.weight(1f).height(high), 16, falls[1], start) }
                    else Stick("게임 시작", true, Modifier.fillMaxWidth().height(high), 21, falls[0], start)
                    if (low || wide) Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                        Stick("놀이 방법", false, Modifier.weight(1.15f).height(high - 4.dp), 15, falls[2]) { show("how") }; Stick("설정", false, Modifier.weight(.85f).height(high - 4.dp), 15, falls[3]) { show("settings") }; Stick("만든 이들", false, Modifier.weight(1.15f).height(high - 4.dp), 15, falls[4]) { show("credits") }
                    } else {
                        Stick("놀이 방법", false, Modifier.fillMaxWidth().height(48.dp), 17, falls[2]) { show("how") }; Stick("설정", false, Modifier.fillMaxWidth().height(48.dp), 17, falls[3]) { show("settings") }; Stick("만든 이들", false, Modifier.fillMaxWidth().height(48.dp), 17, falls[4]) { show("credits") }
                    }
                }
            }
            if (wide) Row(Modifier.fillMaxWidth().height(floor).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { name(minOf(floor * .8f, across * .34f)) }
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { menu(Modifier.padding(horizontal = 20.dp).widthIn(max = 380.dp)) }
            } else {
                Box(Modifier.offset(y = open).fillMaxWidth().height((hills - open).coerceAtLeast(60.dp)), contentAlignment = Alignment.Center) { name(minOf(across * .66f, (hills - open) * 1.5f, 320.dp)) }
                val mat = foot - s * (TALL - (MAT + MAT_FOOT) / 2)
                Box(Modifier.offset(y = mat - 150.dp).fillMaxWidth().height(300.dp), contentAlignment = Alignment.Center) { menu(Modifier.width(minOf(across * .74f, 330.dp))) }
            }
        }
        Box(Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))) { ads.Banner(Modifier) }
    }
}

/** The game's name on a wooden board, `wide` across, with a piece of each side at its lower corners; `cords` are what it hangs by. */
@Composable
internal fun Name(wide: Dp, cords: Boolean = false) {
    val gam = ImageBitmap.imageResource(R.drawable.token_gam); val jjok = ImageBitmap.imageResource(R.drawable.token_jjok); val high = wide * .44f; val letter = with(LocalDensity.current) { (wide * .245f).toSp() }
    Box(
        Modifier.size(wide, high).clearAndSetSemantics { contentDescription = "윷마당"; heading() }.drawBehind {
            val u = size.width / 100f
            if (cords) for (x in listOf(.14f, .86f)) drawLine(Color(0xFF3A2114), Offset(size.width * x, -400.dp.toPx()), Offset(size.width * x, 2 * u), 1.1f * u)
            drawRoundRect(Color(0x59000000), Offset(0f, 2.2f * u), size, CornerRadius(4 * u))
            drawRoundRect(Brush.verticalGradient(listOf(Color(0xFFA8693A), Color(0xFF7C4522))), cornerRadius = CornerRadius(4 * u))
            val inset = 4.6f * u; val inner = Size(size.width - 2 * inset, size.height - 2 * inset)
            drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF3B2317), Color(0xFF52301D))), Offset(inset, inset), inner, CornerRadius(2 * u)); drawRoundRect(Color(0xFFD9A551), Offset(inset, inset), inner, CornerRadius(2 * u), style = Stroke(.8f * u))
            for (k in 0 until 4) drawLine(Color(0x14FFFFFF), Offset(inset, inset + inner.height * (.18f + k * .22f)), Offset(inset + inner.width, inset + inner.height * (.2f + k * .22f)), .5f * u)
            for (x in listOf(2.3f * u, size.width - 2.3f * u)) for (y in listOf(2.3f * u, size.height - 2.3f * u)) drawCircle(Color(0xFFE8C06A), 1.1f * u, Offset(x, y))
        },
        contentAlignment = Alignment.Center,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(wide * .025f)) {
            for (c in "윷마당") Text(c.toString(), fontSize = letter, lineHeight = letter, fontWeight = FontWeight.Black, color = Color(0xFFFFE3A0), style = TextStyle(shadow = Shadow(Color(0xFF1E0F08), Offset(0f, 5f), 3f)))
        }
        Canvas(Modifier.matchParentSize()) { picture(gam, Offset(size.width * .035f, size.height * .93f), size.width * .15f, -12f); picture(jjok, Offset(size.width * .965f, size.height * .93f), size.width * .15f, 12f) }
    }
}

/**
 * One of the menu's sticks: the first ones lie flat side up, with the marks cut into them, the others with their round backs up. `fall` is how far it has come down: in the air it turns over and over, and the word on it is seen once it lies.
 */
@Composable
private fun Stick(text: String, flat: Boolean, modifier: Modifier, letters: Int, fall: Animatable<Float, *>, onClick: () -> Unit) {
    val touch = remember { MutableInteractionSource() }; val pressed by touch.collectIsPressedAsState(); val density = LocalDensity.current
    BoxWithConstraints(
        modifier.graphicsLayer {
            val left = 1f - fall.value; translationY = -left * 900.dp.toPx() * (1f + left * .3f) + (if (pressed) 2.dp.toPx() else 0f); rotationZ = left * (if (flat) 560f else -480f); transformOrigin = TransformOrigin.Center
        }.clickable(touch, null, role = Role.Button, onClick = onClick).drawBehind { stick(flat, pressed) },
        contentAlignment = Alignment.Center,
    ) {
        // (The stick keeps its size: letters set larger grow only as far as it has room for them.)
        val size = with(density) { minOf(letters.sp.toDp(), maxHeight * .46f, maxWidth / (text.length * .98f + if (flat && maxWidth > 226.dp) 4.4f else 1f)).toSp() }
        Text(text, Modifier.graphicsLayer { alpha = ((fall.value - .97f) / .03f).coerceIn(0f, 1f) }.padding(bottom = 4.dp), fontSize = size, lineHeight = size, fontWeight = FontWeight.Black, color = if (flat) Color(0xFF4A2A14) else Color(0xFFFFEFCF), maxLines = 1, softWrap = false)
    }
}

/** A yut stick as large as there is room, lying across: its flat side with three marks cut in at either end (if it is long enough for them), or its round back. */
private fun DrawScope.stick(flat: Boolean, pressed: Boolean) {
    val thick = 5.dp.toPx(); val high = size.height - thick; val round = CornerRadius(high * .36f); val edge = 1.6f.dp.toPx()
    drawRoundRect(Color(0x4D3A1E0C), Offset(2.dp.toPx(), thick + 2.dp.toPx()), Size(size.width, high), round)
    drawRoundRect(if (flat) Color(0xFFB87A40) else Color(0xFF4F2411), Offset(0f, thick), Size(size.width, high), round)
    drawRoundRect(Brush.verticalGradient(if (flat) listOf(Color(0xFFFFF3D3), Color(0xFFF6DDA8)) else listOf(Color(0xFFB4663B), Color(0xFF8F4A26), Color(0xFF6C3217)), 0f, high), Offset.Zero, Size(size.width, high), round)
    drawRoundRect(if (flat) Color(0xFF9C6331) else Color(0xFF4F2411), Offset(edge / 2, edge / 2), Size(size.width - edge, high - edge), round, style = Stroke(edge))
    if (!flat) drawRoundRect(Color(0x40FFE2BD), Offset(high * .4f, high * .14f), Size(size.width - high * .8f, high * .12f), CornerRadius(high * .06f))
    else if (size.width > 226.dp.toPx()) for (side in 0..1) for (k in 0..1) {
        val c = Offset(high * (.62f + k * .62f), high / 2).let { if (side == 0) it else Offset(size.width - it.x, it.y) }; val r = high * .13f
        drawLine(Color(0xFF5A3418), c - Offset(r, r), c + Offset(r, r), 2.6f.dp.toPx(), StrokeCap.Round); drawLine(Color(0xFF5A3418), c + Offset(-r, r), c + Offset(r, -r), 2.6f.dp.toPx(), StrokeCap.Round)
    }
    if (pressed) drawRoundRect(Color(0x26301808), Offset.Zero, Size(size.width, high), round)
}
