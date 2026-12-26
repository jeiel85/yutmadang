package com.jeiel85.yutmadang.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jeiel85.yutmadang.R
import com.jeiel85.yutmadang.core.Cast
import com.jeiel85.yutmadang.core.Game
import com.jeiel85.yutmadang.core.Move
import com.jeiel85.yutmadang.core.OUT
import com.jeiel85.yutmadang.core.PIECES
import com.jeiel85.yutmadang.core.PLACES
import com.jeiel85.yutmadang.core.Score
import com.jeiel85.yutmadang.core.WAIT
import com.jeiel85.yutmadang.core.cast
import com.jeiel85.yutmadang.core.choose
import com.jeiel85.yutmadang.shop.Ads
import com.jeiel85.yutmadang.shop.NoAds
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** The player is side 0 and throws first; the computer is side 1. */
private const val ME = 0
private const val THEM = 1

/** Pieces on their way from one spot of the screen to another. */
private class Hop(val side: Int, val pieces: List<Int>, val from: Offset, val to: Offset)

/**
 * Where everything is on a screen of a given size, in pixels. Upright: the bar, the computer's row, the board, the player's row, the sticks.
 * On its side: the board at the left and the rest beside it.
 */
private class Frame(val w: Float, val h: Float, val px: Float) {
    val wide = w > h && w >= 560 * px
    /** Too low for everything at its usual size: the rows and the foot are made lower, so that the board keeps most of the height. */
    val short = !wide && h < 620 * px
    val pad = 12 * px; val bar = (if (short) 44 else 52) * px; val row = (if (short) 40 else 52) * px
    private val least = (if (short) 134 else 172) * px  // what the sticks, the throws in hand and the button need below
    val side = if (wide) min(h - 2 * pad, w * .55f) else max(min(w - 2 * pad, h - bar - 2 * row - least), 96 * px)
    /** The part of the screen that holds everything but the board. */
    val left = if (wide) side + 2 * pad else 0f
    val width = w - left
    val board = if (wide) Offset(pad, (h - side) / 2) else Offset((w - side) / 2, bar + row + max(0f, h - bar - 2 * row - least - side) * .3f)
    val theirs = bar
    val mine = if (wide) bar + row else board.y + side
    val footTop = mine + row
    val footHeight = h - footTop
    val piece = pieceOn(side)
    val waiting = (if (short) 26 else 30) * px; val gone = 24 * px
    /** How near a touch has to be to a piece or a place to mean it. */
    val reach = max(28 * px, piece * .8f)

    fun place(place: Int) = Offset(board.x + spot(place).x * side, board.y + spot(place).y * side)
    private fun rowY(side: Int) = (if (side == ME) mine else theirs) + row / 2
    /** Where the k-th waiting piece of a side lies in its row, and the k-th that has left the board. */
    fun wait(side: Int, k: Int) = Offset(left + pad + 58 * px + waiting / 2 + k * (waiting + 2 * px), rowY(side))
    fun out(side: Int, k: Int) = Offset(w - pad - gone / 2 - (PIECES - 1 - k) * 26 * px, rowY(side))
}

/**
 * What is on the table: a game, and the games won and lost before it. The title and the table share it, so that a game left can be gone on with. `keep` writes all of it down (an empty log for a game not begun).
 * `from` is the position a new game begins with, when tools/play.py asks for one; players always begin with an empty board.
 */
class Match(log: String = "", score: Score = Score(), private val from: String = "", private val keep: (log: String, score: Score) -> Unit = { _, _ -> }) {
    var game by mutableStateOf(Game(log.ifEmpty { from })); private set
    var score by mutableStateOf(score); private set
    /** Whether a game was begun and not brought to its end: such a one can be gone on with. */
    val under get() = game.winner == null && game.log != Game(from).log
    fun save() = keep(game.log, score)
    fun ended(mine: Boolean) { score = if (mine) score.copy(won = score.won + 1) else score.copy(lost = score.lost + 1); save() }
    /** A new game: nothing of the one before is left on the table. */
    fun fresh() { game = Game(from); keep("", score) }
    fun wipe() { score = Score(); keep(if (under) game.log else "", score) }
}

/**
 * The table, where the game is played: the board with the two sides' rows over and under it, the sticks, and the button that throws them.
 * `on` is whether it is played on, `awake` whether it is in front: the computer waits while it is not, and while the game is stopped. `ads` is told when a game is over and asked before the next one starts;
 * `feel` gives a little shake in the hand; `leave` goes back to the title (a game that is not over is kept in `match`). `open` is the panel to begin with ("pause", "rules" or none).
 * `tell`, if given, is told "held", "resumed", "again" and "leave".
 */
@Composable
internal fun Table(
    match: Match, sound: Sounds, random: Random, soundOn: Boolean, setSound: () -> Unit, on: Boolean = true, awake: Boolean = true, open: String = "",
    ads: Ads = NoAds, feel: (Shake) -> Unit = {}, leave: () -> Unit = {}, tell: ((String) -> Unit)? = null,
    /** A piece already in hand and sticks already fallen as the table comes up: only the previews ask for these. */
    inHand: Int? = null, fallen: Cast? = null,
) {
    // (Every game is a table of its own: whatever the one before was still doing, the computer's turn or a piece walking, is stopped with it, and cannot write itself down over the new one.)
    key(match.game) { Board(match, sound, random, soundOn, setSound, on, awake, open, ads, feel, leave, tell, inHand, fallen) }
}

@Composable
private fun Board(
    match: Match, sound: Sounds, random: Random, soundOn: Boolean, setSound: () -> Unit, on: Boolean, awake: Boolean, open: String, ads: Ads, feel: (Shake) -> Unit, leave: () -> Unit, tell: ((String) -> Unit)?, inHand: Int?, fallen: Cast?,
) {
    val game = match.game
    val scope = rememberCoroutineScope()
    val mat = ImageBitmap.imageResource(R.drawable.mat)
    val tokens = listOf(ImageBitmap.imageResource(R.drawable.token_gam), ImageBitmap.imageResource(R.drawable.token_jjok))
    val sticks = listOf(ImageBitmap.imageResource(R.drawable.stick_round), ImageBitmap.imageResource(R.drawable.stick_flat))
    val measurer = rememberTextMeasurer()
    // The game is not made of things Compose watches: whatever reads it reads this count first, and whatever changes it raises the count.
    var tick by remember { mutableIntStateOf(0) }
    // Where the pieces are shown, which lags behind where they are while they walk.
    val seen = remember { Array(2) { game.at[it].copyOf() } }
    var hop by remember { mutableStateOf<Hop?>(null) }
    val along = remember { Animatable(0f) }
    var shown by remember { mutableStateOf(fallen) }
    var tossing by remember { mutableStateOf(false) }
    /** The throw just made, said for a moment in place of whose turn it is. */
    var said by remember { mutableStateOf(fallen?.shows) }
    var picked by remember { mutableStateOf(inHand) }
    var busy by remember { mutableStateOf(false) }
    var over by remember { mutableStateOf(game.winner) }
    var sheet by rememberSaveable { mutableStateOf(open) }
    val going by rememberUpdatedState(on && awake && sheet == "")
    /** Waits while the game is stopped, or not in front. */
    suspend fun gate() { snapshotFlow { going }.first { it } }
    fun hold() { sheet = "pause"; tell?.invoke("held") }
    fun resume() { sheet = ""; tell?.invoke("resumed") }
    fun away() { sheet = ""; tell?.invoke("leave"); leave() }
    // (Back stops the game rather than leaving it. From the end panel it goes to the title.)
    BackHandler(on) { when { sheet == "rules" -> sheet = "pause"; sheet == "pause" -> resume(); over != null -> away(); else -> hold() } }
    val spin by rememberInfiniteTransition(label = "spin").animateFloat(0f, 1f, infiniteRepeatable(tween(420, easing = LinearEasing), RepeatMode.Restart), label = "spin")

    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
        val px = LocalDensity.current.density
        val frame = remember(constraints.maxWidth, constraints.maxHeight, px) { Frame(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat(), px) }
        val now by rememberUpdatedState(frame)

        suspend fun toss() {
            val fell = cast(random)
            tossing = true; shown = null; delay(520); tossing = false; shown = fell; sound.clack(); feel(Shake.Tick)
            game.take(fell.shows); match.save(); said = fell.shows; tick++
            delay(750); said = null
        }

        suspend fun perform(move: Move) {
            picked = null
            val side = game.turn; val slot = seen[side].count { it == OUT }
            var from = if (move.from == WAIT) now.wait(side, seen[side].count { it == WAIT } - 1) else now.place(move.from)
            val done = game.play(move); match.save()
            game.winner?.let { match.ended(it == ME); ads.finished() }  // counted with the move itself, not after the pieces have walked
            for (place in move.way) {
                val to = if (place == OUT) now.out(side, slot) else now.place(place)
                hop = Hop(side, done.moved, from, to); along.snapTo(0f); along.animateTo(1f, tween(if (place == OUT) 280 else 150, easing = FastOutSlowInEasing))
                for (p in done.moved) seen[side][p] = place
                hop = null; tick++; if (place == OUT) sound.out() else sound.tok()
                from = to
            }
            if (done.caught.isNotEmpty()) {
                sound.caught(); feel(if (side == ME) Shake.Good else Shake.Bad); delay(120)
                hop = Hop(1 - side, done.caught, now.place(move.to), now.wait(1 - side, seen[1 - side].count { it == WAIT })); along.snapTo(0f); along.animateTo(1f, tween(360, easing = FastOutSlowInEasing))
                for (p in done.caught) seen[1 - side][p] = WAIT
                hop = null; tick++
            }
            game.winner?.let { delay(350); over = it; if (it == ME) { sound.won(); feel(Shake.Good) } else { sound.lost(); feel(Shake.Bad) } }
        }

        /** One thing at a time: what the player asked for, then the computer's whole turn if it is its turn. */
        fun act(what: suspend () -> Unit) {
            if (busy) return
            busy = true
            scope.launch {
                try {
                    what()
                    while (game.winner == null && game.turn == THEM) { delay(480); gate(); if (game.casts > 0) toss() else perform(choose(game, random)) }
                } finally { busy = false }
            }
        }
        // A game that was left in the middle of the computer's turn goes on with it.
        LaunchedEffect(Unit) { if (game.winner == null && game.turn == THEM) act { } }

        val at = tick  // read here, so that everything below is looked at again after every change
        val mine = at >= 0 && !busy && over == null && game.turn == ME
        val options = if (mine && game.casts == 0) game.moves() else emptyList()
        val thrown = said
        val words = when {
            thrown != null -> "${thrown.word} · ${thrown.steps}칸" + if (thrown.again) " · 한 번 더" else ""
            over != null -> ""
            game.turn == THEM -> "컴퓨터 차례"
            busy -> ""  // my sticks in the air or my piece on its way: nothing is asked for yet
            game.casts > 0 -> if (game.hand.isEmpty()) "내 차례 · 윷을 던져요" else "한 번 더 던져요"
            picked != null -> "갈 곳을 골라요"
            else -> "옮길 말을 골라요"
        }

        fun choice(from: Int) {
            val ways = options.filter { it.from == from }
            // One place to go: go. Several: show them. Of several throws that all take the piece out, the smallest is used.
            if (ways.map { it.to }.distinct().size == 1) act { perform(ways.minBy { it.with.steps }) } else picked = if (picked == from) null else from
        }
        fun middle(place: Int) = when (place) { WAIT -> frame.wait(ME, seen[ME].count { it == WAIT } - 1); OUT -> frame.out(ME, seen[ME].count { it == OUT }); else -> frame.place(place) }
        /** A touch means the nearest place the picked piece can go to, else the nearest piece that can move; anywhere else puts the picked piece down. */
        val touched by rememberUpdatedState { at: Offset ->
            fun far(place: Int) = (middle(place) - at).getDistance()
            fun nearest(places: List<Int>) = places.minByOrNull { far(it) }?.takeIf { far(it) <= frame.reach }
            val from = picked
            val to = if (from == null) null else nearest(options.filter { it.from == from }.map { it.to }.distinct())
            val piece = nearest(options.map { it.from }.distinct())
            // Where places lie closer together than a finger is wide, a place to go must not win over a piece that was touched more nearly (the picked one, to put it down, or another).
            // A place and a piece on the same spot are the place: the picked piece goes to ride with the one standing there.
            if (from != null && to != null && (piece == null || far(to) <= far(piece))) act { perform(options.filter { it.from == from && it.to == to }.minBy { it.with.steps }) }
            else if (piece != null) choice(piece) else picked = null
        }

        Canvas(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { touched(it) } }) {
            if (tick < 0) return@Canvas
            board(mat, frame.board, frame.side)
            // The rows of the two sides: rings for the pieces that have left, filled as they come.
            for (side in 0..1) for (k in 0 until PIECES) drawCircle(SIDES[side].copy(alpha = .35f), frame.gone / 2 - px, frame.out(side, k), style = Stroke(1.5f * px))
            // Where the picked piece can go.
            picked?.let { from ->
                for (move in options.filter { it.from == from }) if (move.to != OUT) drawCircle(SIDES[ME], frame.piece * .62f, frame.place(move.to), style = Stroke(3f * px))
            }
            val flying = hop
            for (side in 0..1) {
                val token = tokens[side]
                // Pieces standing together are drawn a little apart, the count on the top one.
                for (place in PLACES) {
                    val here = seen[side].indices.filter { seen[side][it] == place && !(flying?.side == side && it in flying.pieces) }
                    if (here.isEmpty()) continue
                    val middle = frame.place(place)
                    if (side == ME && options.any { it.from == place }) drawCircle(INK.copy(alpha = if (picked == place) .95f else .45f + .3f * sin(spin * 6.283f)), frame.piece * .62f, middle, style = Stroke(2.5f * px))
                    for (i in here.indices) { val lifted = Offset(middle.x - i * 3 * px, middle.y - i * 4 * px); if (i == 0) shade(lifted, frame.piece); picture(token, lifted, frame.piece) }
                    if (here.size > 1) {
                        val top = Offset(middle.x - (here.size - 1) * 3 * px + frame.piece * .34f, middle.y - (here.size - 1) * 4 * px - frame.piece * .34f)
                        drawCircle(Color.White, 9 * px, top); drawCircle(INK, 9 * px, top, style = Stroke(1.2f * px))
                        val text = measurer.measure("${here.size}", TextStyle(color = INK, fontSize = 12.sp, fontWeight = FontWeight.Bold))
                        drawText(text, topLeft = Offset(top.x - text.size.width / 2f, top.y - text.size.height / 2f))
                    }
                }
                // Those waiting lie in a row; the last of them is the one that comes on next.
                val waits = (0 until PIECES).count { seen[side][it] == WAIT && !(flying?.side == side && it in flying.pieces) }
                for (k in 0 until waits) {
                    val middle = frame.wait(side, k)
                    picture(token, middle, frame.waiting)
                    if (side == ME && k == waits - 1 && options.any { it.from == WAIT }) drawCircle(INK.copy(alpha = if (picked == WAIT) .95f else .45f + .3f * sin(spin * 6.283f)), frame.waiting * .62f, middle, style = Stroke(2.5f * px))
                }
                var k = 0
                for (p in 0 until PIECES) if (seen[side][p] == OUT && !(flying?.side == side && p in flying.pieces)) picture(token, frame.out(side, k++), frame.gone)
            }
            // The pieces on their way hop: up a little in the middle of each step.
            flying?.let { f ->
                val t = along.value; val middle = Offset(f.from.x + (f.to.x - f.from.x) * t, f.from.y + (f.to.y - f.from.y) * t - sin(t * 3.1416f) * 10 * px)
                for (i in f.pieces.indices) picture(tokens[f.side], Offset(middle.x - i * 3 * px, middle.y - i * 4 * px), frame.piece)
            }
        }

        // What can be pressed on the board lies over it as things of their own, each said in words; the pieces of the computer and the player's that cannot move are only said.
        Box(Modifier.absoluteOffset((frame.board.x / px).dp, (frame.board.y / px).dp).size((frame.side / px).dp).semantics { contentDescription = "윷판" })
        // A finger is read by the touch handler above, which takes the nearest thing; these say what is where and offer the same presses to a screen reader.
        @Composable fun Over(middle: Offset, says: String, size: Float, press: (() -> Unit)? = null, inside: @Composable BoxScope.() -> Unit = {}) {
            Box(
                Modifier.absoluteOffset(((middle.x - size / 2) / px).dp, ((middle.y - size / 2) / px).dp).size((size / px).dp).semantics {
                    contentDescription = says
                    if (press != null) { role = Role.Button; onClick { press(); true } }
                },
                contentAlignment = Alignment.Center, content = inside,
            )
        }
        for (side in 0..1) {
            val name = if (side == ME) "내 말" else "컴퓨터 말"
            for (place in PLACES) {
                val count = seen[side].count { it == place }; if (count == 0) continue
                val can = side == ME && options.any { it.from == place }
                Over(frame.place(place), "$name ${count}개, ${named(place)}" + if (can) ", 옮길 수 있음" else "", frame.piece, if (can) ({ choice(place) }) else null)
            }
            val waits = seen[side].count { it == WAIT }; val can = side == ME && options.any { it.from == WAIT }
            if (waits > 0) Over(frame.wait(side, waits - 1), "기다리는 $name ${waits}개" + if (can) ", 옮길 수 있음" else "", frame.waiting, if (can) ({ choice(WAIT) }) else null)
            Over(frame.out(side, PIECES - 1), "판을 나간 $name ${seen[side].count { it == OUT }}개", frame.gone)
        }
        picked?.let { from ->
            for ((to, ways) in options.filter { it.from == from }.groupBy { it.to }) {
                val move = ways.minBy { it.with.steps }
                Over(middle(to), "${move.with.word}: " + if (to == OUT) "판 밖으로" else "${named(to)}까지", frame.piece, { act { perform(move) } }) {
                    Text(move.with.word, Modifier.clip(CircleShape).background(SIDES[ME]).padding(horizontal = 7.dp, vertical = 2.dp), color = Color.White, fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }

        // The names of the two rows.
        for (side in 0..1) Text(
            if (side == ME) "나" else "컴퓨터", Modifier.absoluteOffset((frame.left / px).dp + 12.dp, ((if (side == ME) frame.mine else frame.theirs) / px).dp).height((frame.row / px).dp).width(56.dp).wrapContentHeight(),
            color = INK, fontSize = 14.sp, lineHeight = 18.sp, fontWeight = if (game.turn == side && over == null) FontWeight.Bold else FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )

        // Above: games won and lost, and the button that stops the game.
        Row(Modifier.absoluteOffset((frame.left / px).dp, 0.dp).width((frame.width / px).dp).height((frame.bar / px).dp).padding(start = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${match.score.won}승 ${match.score.lost}패", Modifier.weight(1f), color = INK, fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            IconButton({ hold() }, Modifier.size(48.dp)) { Icon(Icons.Outlined.Pause, "잠깐 멈춤", Modifier.size(26.dp), INK) }
        }

        // Below: whose turn it is, the sticks as they fell, the throws in hand, and the button that throws.
        Column(
            Modifier.absoluteOffset((frame.left / px).dp, (frame.footTop / px).dp).width((frame.width / px).dp).height((frame.footHeight / px).dp).padding(horizontal = 16.dp).padding(bottom = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            @Composable fun Hand() = Row(Modifier.heightIn(min = 30.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (at >= 0) for (t in game.hand) Text(t.word, Modifier.clip(CircleShape).background(SIDES[game.turn].copy(alpha = .16f)).border(1.dp, SIDES[game.turn].copy(alpha = .6f), CircleShape).padding(horizontal = 11.dp, vertical = 3.dp), color = INK, fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold)
            }
            if (frame.short) Row(Modifier.fillMaxWidth().heightIn(min = 30.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(words, Modifier.weight(1f), color = INK, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = if (thrown != null) FontWeight.Bold else FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis); Hand()
            } else Text(words, Modifier.heightIn(min = 22.dp), color = INK, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = if (thrown != null) FontWeight.Bold else FontWeight.Normal, maxLines = 1)
            Box(Modifier.weight(1f).fillMaxWidth().padding(vertical = 4.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize().semantics { contentDescription = shown?.let { "윷가락: ${it.shows.word}" } ?: "윷가락" }) {
                    drawRoundRect(WOOD.copy(alpha = .13f), cornerRadius = CornerRadius(18 * px))
                    // In a low, wide box the sticks lie on their sides, so that they stay large enough to read.
                    val ratio = sticks[0].width / sticks[0].height.toFloat(); val lying = size.height < 64 * px
                    val tall = if (lying) min(size.width / 4.7f, size.height * .8f / ratio) else min(size.height * .86f, size.width * .3f)
                    val wide = tall * ratio; val gap = if (lying) tall * 1.14f else min(size.width / 5, wide * 2.3f)
                    for (i in 0..3) {
                        val middle = Offset(size.width / 2 + (i - 1.5f) * gap, size.height / 2)
                        // In the air they turn over and over; fallen, each lies a little askew, the same way for the same throw.
                        val face = if (tossing) ((spin * 4 + i * .3f).toInt() % 2 == 0) else shown?.flat?.get(i) ?: true
                        val askew = shown?.let { listOf(-14f, 9f, -5f, 17f)[(i + it.flat.count { f -> f }) % 4] } ?: 0f
                        val turn = if (tossing) spin * 360f + i * 70f else if (lying) 90f + askew * .35f else askew
                        picture(sticks[if (face) 1 else 0], if (tossing) Offset(middle.x, middle.y - sin(spin * 3.1416f) * size.height * .12f) else middle, wide, turn, if (tossing || shown != null) 1f else .45f)
                    }
                }
            }
            if (!frame.short) Hand()
            Button(
                { act { toss() } }, Modifier.padding(top = 6.dp).widthIn(max = 360.dp).fillMaxWidth().height(if (frame.short) 46.dp else 52.dp), enabled = mine && game.casts > 0,
                shape = RoundedCornerShape(26.dp), colors = ButtonDefaults.buttonColors(INK, PAPER, INK.copy(alpha = .14f), INK.copy(alpha = .45f)),
            ) { Text("윷 던지기", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
        }
    }

    // The end: who won, the count, and another game. (Between two games is where a full-screen ad may come, now and then.)
    if (on && sheet == "") over?.let { winner ->
        Panel(if (winner == ME) "이겼어요" else "졌어요", null) {
            Text("${match.score.won}승 ${match.score.lost}패", Modifier.padding(bottom = 14.dp), color = INK, fontSize = 16.sp, lineHeight = 20.sp)
            Wide("한 판 더", true) { ads.between { tell?.invoke("again"); match.fresh() } }
            TextButton({ ads.between { away() } }, Modifier.padding(top = 4.dp).heightIn(min = 48.dp)) { Text("처음 화면으로", fontSize = 15.sp, color = INK) }
        }
    }
    if (sheet == "pause") Panel("잠깐 멈춤", { resume() }) {
        Wide("계속하기", true) { resume() }
        Spacer(Modifier.height(8.dp)); Wide("놀이 방법", false) { sheet = "rules" }
        Row(
            Modifier.padding(top = 4.dp).width(210.dp).heightIn(min = 52.dp).clip(RoundedCornerShape(14.dp)).toggleable(soundOn, role = Role.Switch) { setSound() }.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
        ) { Text("소리", fontSize = 16.sp, color = INK); Switch(soundOn, null) }
        TextButton({ away() }, Modifier.padding(top = 4.dp).heightIn(min = 48.dp)) { Text("처음 화면으로", fontSize = 15.sp, color = INK) }
    }
    if (sheet == "rules") Panel("놀이 방법", { sheet = "pause" }) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { for (line in RULES) Text(line, fontSize = 14.sp, lineHeight = 20.sp, color = INK) }
        TextButton({ sheet = "pause" }, Modifier.padding(top = 6.dp).heightIn(min = 48.dp)) { Text("닫기", fontSize = 15.sp, color = INK) }
    }
}

/** A panel over the table, on its own paper. A touch beside it closes it, if it can be closed. */
@Composable
private fun Panel(title: String, close: (() -> Unit)?, content: @Composable ColumnScope.() -> Unit) = Box(
    Modifier.fillMaxSize().background(Color(0x8C2A1A10)).pointerInput(close) { detectTapGestures { close?.invoke() } }.safeDrawingPadding().padding(24.dp), contentAlignment = Alignment.Center,
) {
    Column(
        Modifier.widthIn(max = 330.dp).clip(RoundedCornerShape(10.dp)).background(PAPER).border(3.dp, WOOD, RoundedCornerShape(10.dp)).pointerInput(Unit) { detectTapGestures { } }.semantics { paneTitle = title }.verticalScroll(rememberScrollState()).padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, Modifier.padding(bottom = 12.dp), fontSize = 23.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold, color = INK, textAlign = TextAlign.Center)
        content()
    }
}
@Composable
private fun Wide(text: String, first: Boolean, onClick: () -> Unit) = Button(
    onClick, Modifier.width(210.dp).heightIn(min = 52.dp), shape = RoundedCornerShape(26.dp), colors = if (first) ButtonDefaults.buttonColors(INK, PAPER) else ButtonDefaults.buttonColors(WOOD.copy(alpha = .16f), INK),
) { Text(text, fontSize = 17.sp, fontWeight = FontWeight.Bold) }

/** How the game is played, for whoever asks. */
private val RULES = listOf(
    "윷가락 넷을 던져, 평평한 쪽이 위로 온 개수만큼 가요. 하나면 도(1칸), 둘이면 개(2칸), 셋이면 걸(3칸), 넷이면 윷(4칸), 하나도 없으면 모(5칸)예요.",
    "윷이나 모가 나오면 한 번 더 던져요.",
    "말은 오른쪽 아래에서 나와 위쪽으로 한 바퀴 돌아요. 오른쪽 위·왼쪽 위 모서리나 한가운데에 멈춘 말은 다음에 지름길로 가요.",
    "상대 말이 있는 자리에 서면 그 말을 잡아요. 잡힌 말은 처음으로 돌아가고, 잡은 쪽은 한 번 더 던져요.",
    "내 말이 있는 자리에 서면 업혀서 함께 가요.",
    "말 넷이 먼저 다 나가면 이겨요. 처음 자리에 꼭 맞게 선 말은 아직 판 위에 있고, 그 자리를 지나쳐야 나가요.",
)
