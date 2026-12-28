package com.jeiel85.yutmadang.view

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.math.Interpolation
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.utils.Align
import com.jeiel85.yutmadang.core.Board
import com.jeiel85.yutmadang.core.Day
import com.jeiel85.yutmadang.core.Event
import com.jeiel85.yutmadang.core.House
import com.jeiel85.yutmadang.core.Phase
import com.jeiel85.yutmadang.core.Rules
import com.jeiel85.yutmadang.core.Run
import com.jeiel85.yutmadang.core.Toss
import com.jeiel85.yutmadang.core.Way
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** The yard as it is seen, heard and felt: the board with its houses, horses that hop, goblins, and the four sticks. What the rules decide at once is shown here one thing after another. */
class Yard(private val kit: Kit, private val ui: Ui, private val feel: Feel, val run: Run) {
    private val bits = Bits(kit); private val dice = Random(4)
    var time = 0f; private set
    /** Since the yard was over and everything was shown. */
    var done = 0f; private set
    private var shake = 0f; private var stop = 0f; private var busy = 0f
    private val queue = ArrayDeque<Event>()
    /** Things to be done a little later. */
    private class Later(var wait: Float, val act: () -> Unit)
    private val laters = ArrayList<Later>()

    /** A horse on the board: it glides or hops from where it was. */
    private class Piece(val id: Int) { var at = Board.WAITING; var x0 = 0f; var y0 = 0f; var x1 = 0f; var y1 = 0f; var t = 1f; var long = .16f; var lift = 0f; var lean = 0f }
    private val pieces = List(run.horses.size) { Piece(it) }
    private var moving = emptyList<Piece>()
    private class Imp(var at: Int) { var x = 0f; var y = 0f; var t = 1f; var x0 = 0f; var y0 = 0f; var tied = 0f }
    private val imps = ArrayList<Imp>()
    private val pop = FloatArray(Board.SIZE)
    /** The throw in the air. `air`: since when. */
    private class Stick { var x0 = 0f; var x1 = 0f; var y1 = 0f; var turn = 0f; var flat = true; var lands = .7f; var spins = 3; var down = false }
    private val sticks = List(4) { Stick().also { s -> s.x1 = Float.NaN } }
    private var air = -1f; private var tense = false; private var word: Toss? = null; private var wordFor = 0f
    private val chips = ArrayList<Toss>(); private var chipPop = 0f
    /** The throw that is about to be walked. */
    var pick = 0; private set
    private var got = 0; private var shown = 0f; private var shownScore = 0f; private var luck = 0; private var luckPop = 0f; private var gotPop = 0f; private var stepFor = 0f
    /** What is special about this yard, under its number. */
    private var note = ""
    private var sign = ""; private var signFor = 0f; private var signColor = Ink.RED
    /** The finger is down and the hand swings: 0 is low, 1 is just right, more is too hard. */
    var swing = -1f; private set
    private var swung = 0f
    var taught = true
    /** What is to be built, and where (-1: not chosen yet). */
    var plan: House? = null
    var plot = -1
    private var guesses: List<Pair<Way, Int>> = emptyList(); private var guessed = -1L

    init { meet() }
    /** A new yard: the horses wait, the goblins stand where they stand. */
    fun meet() { queue.clear(); laters.clear(); run.events.clear(); busy = 0f; done = 0f; got = run.earned; shown = got.toFloat(); luck = run.luck; chips.clear(); chips += run.tosses; pick = 0; plan = null; plot = -1; swing = -1f; imps.clear(); run.goblins.forEach { g -> imps += Imp(g).also { it.x = x(g); it.y = y(g) } }; for (p in pieces) { p.at = run.horses[p.id]; put(p) }; moving = emptyList(); word = null; wordFor = 0f; say("${run.yard}번째 마당", Ink.GREEN, if (run.day == Day.PLAIN || run.thrown > 0 && run.throws < Rules.THROWS) 1.3f else 2.6f); note = if (run.day == Day.PLAIN) "" else "${Words.name(run.day)}, ${Words.effect(run.day)}"; feel.sound("tick", .8f, .8f) }
    fun again() { done = 0f; note = ""; say("세 번 더!", Ink.RED, 1.2f) }
    val idle get() = queue.isEmpty() && busy <= 0f && laters.isEmpty() && air < 0f

    // ---- Where things are
    /** (On a short screen the board is smaller, so that the houses of the far row stay under the dark band.) */
    private val side get() = min(min(ui.w - 1.7f, 9.4f), (ui.high - ui.low - 10.3f) / .94f)
    /** How large things are on it. */
    private val grain get() = min(1f, side / 8.3f)
    private val cx get() = ui.w / 2
    private val cy get() = min((ui.low + 5.7f + ui.high - 2.5f) / 2, ui.high - 4.15f - side * .47f)
    fun x(p: Int) = cx + (Board.x(p) - .5f) * side
    fun y(p: Int) = cy + (Board.y(p) - .5f) * side * .94f
    private val matY get() = ui.low + 2.55f
    private fun homeX(k: Int) = x(0) - .95f * k - .1f
    private fun seat(p: Piece): Pair<Float, Float> {
        if (p.at == Board.WAITING) { val k = pieces.filter { it.at == Board.WAITING }.indexOf(p); return homeX(max(0, k)) to y(0) - 1.45f }
        val k = pieces.filter { it.at == p.at }.indexOf(p); val house = run.houses[min(p.at, Board.SIZE - 1)] != null; return x(p.at) + (if (house) -.12f else 0f) + k * .10f to y(p.at) + (if (house) -.18f else .12f) + k * .52f
    }
    private fun put(p: Piece) { val (x, y) = seat(p); p.x0 = x; p.y0 = y; p.x1 = x; p.y1 = y; p.t = 1f }
    private fun send(p: Piece, long: Float, lift: Float) { p.x0 = px(p); p.y0 = py(p); val (x, y) = seat(p); p.x1 = x; p.y1 = y; p.t = 0f; p.long = long; p.lift = lift }
    private fun px(p: Piece) = MathUtils.lerp(p.x0, p.x1, p.t)
    private fun py(p: Piece) = MathUtils.lerp(p.y0, p.y1, p.t) + sin(p.t * MathUtils.PI) * p.lift

    // ---- The finger
    private var aiming = false
    fun down(x: Float, y: Float) {
        if (!idle) return
        when (run.phase) {
            Phase.THROW -> if (y < matY + 2.4f) { swing = 0f; swung = 0f; aiming = true; feel.sound("roll", .5f) }
            Phase.MOVE -> choose(x, y)
            Phase.BUILD -> if (plan != null) { val p = (1 until Board.SIZE).minBy { hypot(x(it) - x, y(it) - y) }; if (hypot(x(p) - x, y(p) - y) < .95f) { plot = p; feel.sound("hop", .8f, 1.2f); feel.knock(12, .3f) } }
            Phase.LOST -> Unit
        }
    }
    fun up() { if (!aiming) return; aiming = false; val s = swing; swing = -1f; if (run.phase == Phase.THROW && idle) toss(right(s), s > FAR) }
    fun cancel() { aiming = false; swing = -1f }
    private fun right(s: Float) = if (s in GOOD..FAR) 1f else if (s > FAR) .5f else (s / GOOD).let { it * it * .8f }
    fun toss(right: Float, far: Boolean) { run.toss(right, far); gather() }
    private fun choose(x: Float, y: Float) {
        if (y < matY + 1.6f) { for ((k, c) in slots().withIndex()) if (abs(x - c) < .85f && abs(y - matY) < 1.2f) { pick = tosses()[k].first; feel.sound("tick", .7f, 1.2f); return } }
        val ways = ways(); if (ways.isEmpty()) return
        // The place one goes to, or the horse that goes, if it can only go one way.
        val hit = ways.minBy { (w, _) -> hypot(x(min(w.to, 28)).let { if (w.to == Board.HOME) x(0) else it } - x, y(if (w.to == Board.HOME) 0 else w.to) - y) }.first; val hx = x(if (hit.to == Board.HOME) 0 else hit.to); val hy = y(if (hit.to == Board.HOME) 0 else hit.to)
        if (hypot(hx - x, hy - y) < .95f) { go(hit); return }
        val p = pieces.minBy { hypot(px(it) - x, py(it) + .3f - y) }; if (hypot(px(p) - x, py(p) + .3f - y) < .95f) { val mine = ways.filter { it.first.from == p.at }; if (mine.size == 1) go(mine[0].first) else if (mine.size > 1) { sign = "갈 곳을 눌러요"; signFor = .9f; signColor = Ink.BLUE; feel.sound("tick") } }
    }
    fun go(w: Way) { moving = if (w.from == Board.WAITING) listOf(pieces.first { it.at == Board.WAITING }) else pieces.filter { it.at == w.from }; chips.remove(run.tosses[w.toss]); stepFor = 0f; run.go(w); pick = 0; gather() }
    /** Shows what the rules said when something was done from outside. */
    fun gather() { queue += run.events; run.events.clear() }
    /** Each different throw once: its place in the run's list, and what it is. */
    private fun tosses() = run.tosses.withIndex().distinctBy { it.value }.map { it.index to it.value }
    private fun slots(): List<Float> { val n = tosses().size; return List(n) { cx + (it - (n - 1) / 2f) * 1.9f } }
    /** What can be done with the chosen throw, and what each would bring. */
    fun ways(): List<Pair<Way, Int>> {
        if (run.phase != Phase.MOVE) return emptyList(); val key = run.thrown * 1000L + run.tosses.size * 100 + pick * 7 + run.score * 31L + run.yard * 1_000_003L; if (key == guessed) return guesses; guessed = key
        if (tosses().none { it.first == pick }) pick = tosses().firstOrNull()?.first ?: 0
        guesses = run.ways().filter { it.toss == pick }.map { w -> w to run.copy(1).also { it.go(w) }.earned - run.earned }; return guesses
    }

    fun step(dt: Float) {
        time += dt; if (stop > 0f) { stop -= dt; return }
        bits.step(dt); shake = max(0f, shake - dt * (1.4f + shake * 4f)); for (k in pop.indices) pop[k] = max(0f, pop[k] - dt * 3.5f); chipPop = max(0f, chipPop - dt * 4f); luckPop = max(0f, luckPop - dt * 2.5f); gotPop = max(0f, gotPop - dt * 5f); signFor = max(0f, signFor - dt); wordFor = max(0f, wordFor - dt); shown += (got - shown) * min(1f, dt * 9f); shownScore += (run.score - shownScore) * min(1f, dt * 7f)
        if (swing >= 0f) { swung += dt; val k = swung % 1.9f; swing = if (k < .95f) k / .95f * TOP else (1.9f - k) / .95f * TOP }
        for (p in pieces) { if (p.t < 1f) p.t = min(1f, p.t + dt / p.long); p.lean *= 1 - min(1f, dt * 8f) }
        var i = 0; while (i < imps.size) { val m = imps[i]; if (m.t < 1f) { m.t = min(1f, m.t + dt * 2.6f); m.x = MathUtils.lerp(m.x0, x(m.at), m.t); m.y = MathUtils.lerp(m.y0, y(m.at), m.t) + abs(sin(m.t * MathUtils.PI * 2)) * .35f }; if (m.tied > 0f) { m.tied -= dt; m.y += dt * 7f; if (m.tied <= 0f) { imps.removeAt(i); continue } }; i++ }
        fly(dt)
        var n = 0; while (n < laters.size) { val l = laters[n]; l.wait -= dt; if (l.wait <= 0f) { laters.removeAt(n); l.act() } else n++ }
        if (busy > 0f) busy -= dt; while (busy <= 0f && queue.isNotEmpty() && air < 0f) show(queue.removeFirst())
        if (idle && (run.phase == Phase.BUILD || run.phase == Phase.LOST)) done += dt
    }
    private fun later(t: Float, act: () -> Unit) { laters += Later(t, act) }
    private fun say(t: String, color: Color, long: Float) { sign = t; signFor = long; signColor = color }

    // ---- The sticks
    private fun fly(dt: Float) {
        if (air < 0f) return; air += dt
        for ((k, s) in sticks.withIndex()) if (!s.down && air >= s.lands) { s.down = true; feel.sound("clack", .8f, .9f + .08f * k); feel.knock(14, .45f); shake = max(shake, .16f); bits.dust(s.x1, s.y1 - .4f, 3, 2.4f, Ink.CREAM, 1.2f) }
        if (air >= sticks.maxOf { it.lands } + .22f) { air = -1f; told() }
    }
    private var last: Event.Thrown? = null
    private fun told() {
        val e = last ?: return; val t = e.toss; word = t; wordFor = if (t.again) 1.35f else .85f; busy = if (t.again) .75f else .3f
        when { t.again -> { feel.sound("yut", 1f, if (t == Toss.MO) 1.12f else 1f); feel.knock(140, 1f); shake = max(shake, .7f); stop = .07f; bits.strips(cx, matY, 34, 3.6f, 13f) }; t == Toss.OUT -> { feel.sound("out"); feel.knock(60, .5f) }; else -> feel.sound("do", .8f, .8f + .12f * t.steps) }
        if (e.lucky) bits.word("손맛!", cx + 2.6f, matY + 1.5f, .5f, Ink.GOLD, .8f)
        if (t != Toss.OUT) { chips += t; chipPop = 1f }
    }

    // ---- What happens
    /** Whoever else wants to know what is shown (the goals). */
    var seen: (Event) -> Unit = {}
    private fun show(e: Event) {
        seen(e)
        when (e) {
            is Event.Thrown -> {
                last = e; air = 0f; word = null; val same = e.flat.take(3).all { it } || e.flat.take(3).none { it }; tense = same && e.toss != Toss.OUT; feel.sound("throw"); feel.knock(25, .5f)
                for ((k, s) in sticks.withIndex()) { s.x0 = cx + (k - 1.5f) * .55f; s.x1 = cx + (k - 1.5f) * 1.5f + (dice.nextFloat() - .5f) * .5f; s.y1 = matY + (dice.nextFloat() - .5f) * .7f; s.turn = (dice.nextFloat() - .5f) * 46f; s.flat = e.flat[k]; s.lands = .62f + .07f * k; s.spins = 2 + dice.nextInt(3); s.down = false }
                if (e.toss == Toss.OUT) sticks[3].let { it.x1 = ui.w + .3f; it.y1 = matY - 1f; it.turn = 70f }; if (tense) sticks[3].lands = 1.35f
            }
            is Event.Step -> {
                stepFor += 1f; val quick = max(.10f, .17f - .006f * stepFor); for (p in moving) { p.lean = if (e.to != Board.HOME && e.from >= 0) ((x(e.to) - x(e.from)) * -6f).coerceIn(-9f, 9f) else 0f; p.at = if (e.to == Board.HOME) 0 else e.to; send(p, quick, .5f) }; if (e.from == Board.WAITING) for (p in pieces) if (p !in moving && p.at == Board.WAITING) send(p, .2f, 0f)
                busy = quick; later(quick) { feel.sound("hop", .55f, .95f + .02f * stepFor); val at = if (e.to == Board.HOME) 0 else e.to; bits.dust(x(at), y(at) - .2f, 2, 1.8f, STRAW, .8f); if (at < pop.size) pop[at] = max(pop[at], .35f) }
            }
            is Event.Paid -> { val big = e.coins >= max(12, run.goal / 6); got += e.coins; gotPop = 1f; pop[e.at] = 1f; val step = min(e.chain, 18); feel.sound(if (e.house != null) "pay" else "coin", if (e.house != null) .85f else .5f, min(1.95f, .82f + .055f * step)); feel.knock(if (big) 60 else 10, if (big) .8f else .2f)
                bits.word("+${e.coins}", x(e.at), y(e.at) + 1.0f, if (big) .82f else if (e.house != null) .6f else .42f, if (big) Ink.RED else if (e.house != null) Ink.GOLD else Ink.PAPER, if (big) 1f else .7f); bits.coins(x(e.at), y(e.at) + .3f, min(12, 1 + e.coins / 4)); if (big) { shake = max(shake, .5f); feel.sound("big", .9f, min(1.4f, .9f + .02f * step)); stop = .05f }; if (e.house != null) busy = .13f
                if (e.chain >= 5 && e.chain % 5 == 0) bits.word("${e.chain}번 잇달아!", cx, cy + side * .36f, .6f, Ink.PAPER, .8f) }
            is Event.Home -> { got += e.coins; gotPop = 1f; luck = e.luck; luckPop = 1f; feel.sound("home", 1f, .9f + .1f * e.horses); feel.knock(120, .9f); shake = max(shake, .35f + .2f * e.horses); bits.strips(x(0), y(0) + .4f, 12 + 14 * e.horses, 1.2f, 10f + e.horses); bits.word("+${e.coins}", x(0) - .4f, y(0) + 1.4f, .7f + .16f * e.horses, Ink.RED, 1.1f); bits.word(if (e.horses > 1) "말 ${e.horses}마리가 한꺼번에!" else "집에 왔다!", cx + 1.2f, y(0) + 2.9f, .5f, Ink.PAPER, 1f)
                busy = .45f; later(.4f) { for (p in moving) { p.at = Board.WAITING }; for (p in pieces) if (p.at == Board.WAITING) send(p, .3f, .5f) } }
            is Event.Stacked -> { feel.sound("stack"); bits.word(if (e.horses == 2) "업었다!" else "${e.horses}마리 업기!", x(e.at), y(e.at) + 1.9f, .56f, Ink.PAPER, .9f); for (p in pieces) if (p.at == e.at) send(p, .18f, .3f); busy = .25f }
            is Event.Caught -> { imps.firstOrNull { it.at == e.at && it.tied <= 0f }?.tied = .9f; got += e.coins; gotPop = 1f; feel.sound("caught"); feel.knock(90, 1f); shake = max(shake, .55f); stop = .06f; bits.splinters(x(e.at), y(e.at) + .3f, 16, 8f, Ink.GREEN, 1.5f); say("도깨비 잡았다! 한 번 더!", Ink.GREEN, 1.1f); bits.word("+${e.coins}", x(e.at), y(e.at) + 1.2f, .6f, Ink.GOLD, .9f); busy = .4f }
            is Event.Extra -> { feel.sound("extra"); say("주막에서 한 번 더!", Ink.RED, 1f); busy = .3f }
            is Event.Doubled -> { pop[e.at] = 1f; feel.sound("double", 1f, .9f + .12f * min(e.times, 8)); bits.word("×${e.times}", x(e.at), y(e.at) + 1.4f, .85f, Ink.RED, .9f); shake = max(shake, .3f); busy = .12f }
            is Event.Ferried -> { feel.sound("ferry"); for (p in moving) { p.at = e.to; send(p, .5f, 1.4f) }; busy = .55f }
            is Event.Goblin -> { val m = imps.firstOrNull { it.at == e.from && it.tied <= 0f }; if (m != null) { m.x0 = m.x; m.y0 = m.y; m.at = e.to; m.t = 0f }; if (e.from != e.to) feel.sound("goblin", .5f); if (e.sent > 0) { busy = .4f; later(.38f) { feel.sound("sent"); feel.knock(120, .8f); shake = .6f; bits.splinters(x(e.to), y(e.to), 14, 7f, Ink.CARD, 1.4f); say(if (e.sent > 1) "말 ${e.sent}마리가 쫓겨났어요" else "말이 쫓겨났어요", Ink.DARK, 1.1f); for (p in pieces) if (p.at == e.to) { p.at = Board.WAITING; send(p, .45f, 2f) } } } else busy = .12f }
            is Event.Enough -> { feel.sound("enough"); feel.knock(140, .9f); say("목표를 채웠어요!", Ink.RED, 1.2f); bits.strips(cx, ui.high - 2f, 26, 4f, 3f) }
            is Event.Won -> { feel.sound("won"); feel.knock(200, 1f); say("${run.yard}번째 마당 끝!", Ink.RED, 1.6f); bits.strips(cx, cy, 60, 4.5f, 14f); shake = .8f; busy = .5f }
            is Event.Lost -> { feel.sound("lost"); feel.knock(220, .7f); say("${run.goal - got}냥이 모자라요", Ink.DARK, 1.8f); busy = .6f }
            is Event.Useless -> { chips.remove(e.toss); say("${Words.name(e.toss)}는 쓸 데가 없어요", Ink.DARK, .9f); feel.sound("wrong", .6f); busy = .4f }
        }
    }
    /** The house on the plot is really built. */
    fun build() { val h = plan ?: return; val p = plot; if (p < 0) return; run.build(h, p); plan = null; plot = -1; pop[p] = 1.6f; feel.sound("build"); feel.knock(120, 1f); shake = .5f; bits.dust(x(p), y(p), 16, 5f, STRAW, 1.6f); bits.splinters(x(p), y(p) + .4f, 10, 6f, Ink.CARD, 1.2f); bits.word(if (run.floors[p] > 1) "${Words.name(h)} ${run.floors[p]}층!" else Words.name(h), x(p), y(p) + 1.5f, .56f, Ink.PAPER, 1.2f) }

    // ---- What is seen
    fun draw() {
        val j = shake * shake * .3f; val dx = sin(time * 83f) * j; val dy = sin(time * 97f) * j; kit.batch.projectionMatrix = kit.batch.projectionMatrix.translate(dx, dy, 0f)
        ground(); board(); if (idle) marks(); things(); if (run.phase != Phase.BUILD) hand(); bits.draw(); kit.batch.projectionMatrix = kit.batch.projectionMatrix.translate(-dx, -dy, 0f)
        head(); if (run.phase == Phase.MOVE || chips.isNotEmpty()) chips(); bits.words(ui.px, ui.w, ui.high - 2.9f); word(); if (signFor > 0f) sign(); if (!taught && idle && signFor <= 0f && wordFor <= 0f) teach()
    }
    private fun ground() { val p = kit.picture("land${(run.yard - 1) / 3 % 4}"); val k = max(ui.w / p.regionWidth, ui.h / p.regionHeight) * 1.03f; kit.draw(p, ui.w / 2, ui.h / 2, p.regionWidth * k, p.regionHeight * k) }
    private fun board() {
        for ((a, b) in LINES) { kit.line(x(a), y(a) - .06f, x(b), y(b) - .06f, .22f, Ink.NIGHT, .35f); kit.line(x(a), y(a), x(b), y(b), .16f, Ink.CREAM, .9f) }
        val choosing = run.phase == Phase.BUILD && plan != null
        for (p in 0 until Board.SIZE) { val corner = p == 0 || Board.corner(p) || p == 15; val z = (if (corner) 1.36f else 1.0f) * grain * (1 + pop[p] * .12f); if (choosing && p > 0) kit.draw(kit.soft, x(p), y(p), 2f, 1.9f, 0f, if (p == plot) Ink.RED else Ink.GOLD, .5f + .3f * sin(time * 6f)); kit.draw(kit.disc, x(p) + .05f, y(p) - .1f, z, z * .9f, 0f, Ink.NIGHT, .45f); kit.draw(kit.picture(if (corner) "corner" else "spot"), x(p), y(p), z, z * .92f) }
        ui.title("집", x(0), y(0), .5f, Ink.DARK)
    }
    /** Where the chosen throw leads: a dotted way, a ring that beats, and what it would bring. */
    private fun marks() {
        for ((w, gain) in ways()) { val at = if (w.to == Board.HOME) 0 else w.to; val z = (1.55f + .16f * sin(time * 7f)) * grain
            var a = w.from; var before = a; if (run.tosses[w.toss] != Toss.BACK) for (k in 0 until run.tosses[w.toss].steps) { val n = Board.next(a, k == 0, w.short, if (a == Board.MIDDLE) -1 else before); if (n == Board.HOME) break; kit.draw(kit.disc, x(n), y(n), .3f, .3f, 0f, Ink.GOLD, .55f + .45f * sin(time * 9f - k)); before = a; a = n }
            kit.draw(kit.soft, x(at), y(at), z * 1.7f, z * 1.6f, 0f, Ink.GOLD, .8f); kit.draw(kit.disc, x(at), y(at), z, z * .92f, 0f, Ink.RED, .95f); kit.draw(kit.disc, x(at), y(at), z * .82f, z * .75f, 0f, Ink.PAPER)
            if (run.houses[at] == null) ui.title(if (gain > 0) "+$gain" else "0", x(at), y(at), .5f, Ink.RED, within = 1.05f) }
    }
    private fun house(h: House, floors: Int, x: Float, y: Float, size: Float, alpha: Float = 1f) { val z = size * (1 + .1f * (floors - 1)); if (alpha == 1f) kit.draw(kit.soft, x + .16f, y - .12f, z * 1.15f, z * .55f, 0f, Ink.NIGHT, .55f); ui.fit("house${h.ordinal}", x, y + z * .3f, z, z, alpha = alpha); if (floors > 1) for (k in 0 until floors) { kit.draw(kit.disc, x + (k - (floors - 1) / 2f) * .3f, y - z * .27f, .3f, .3f, 0f, Ink.NIGHT, alpha); kit.draw(kit.disc, x + (k - (floors - 1) / 2f) * .3f, y - z * .27f, .22f, .22f, 0f, Ink.GOLD, alpha) } }
    /** Everything that stands on the board, from the far side to the near one. */
    private fun things() {
        val all = ArrayList<Pair<Float, () -> Unit>>()
        for (p in 0 until Board.SIZE) run.houses[p]?.let { h -> if (!(p == plot && plan != null)) all += y(p) + .1f to { house(h, run.floors[p], x(p), y(p) + .05f, 1.42f * grain * (1 + pop[p] * .22f)) } }
        plan?.let { h -> if (plot >= 0) all += y(plot) + .1f to { house(h, if (run.houses[plot] == h) min(3, run.floors[plot] + 1) else 1, x(plot), y(plot) + .25f + .08f * sin(time * 6f), 1.65f * grain, .9f) } }
        for (m in imps) all += (if (m.tied > 0f) 0f else m.y - .02f) to { val z = 1.32f * grain; if (m.tied <= 0f) kit.draw(kit.soft, m.x + .1f, m.y - .2f, z, z * .5f, 0f, Ink.NIGHT, .5f); ui.fit(if (m.tied > 0f) "goblin1" else "goblin0", m.x, m.y + z * .32f + if (m.tied > 0f) 0f else abs(sin(time * 3f + m.at)) * .06f, z, z, turn = if (m.tied > 0f) m.tied * 700f else sin(time * 2.4f + m.at) * 4f) }
        val ways = if (idle) ways() else emptyList()
        for (p in pieces) all += y1of(p) - .05f - p.id * .001f to { val z = 1.3f * grain; val can = ways.any { it.first.from == p.at } && (p.at != Board.WAITING || pieces.first { it.at == Board.WAITING } == p); val hop = if (can) abs(sin(time * 5f + p.id)) * .12f else 0f; val k = p.t; kit.draw(kit.soft, px(p) + .1f, MathUtils.lerp(p.y0, p.y1, k) - .22f, z * 1.05f, z * .5f, 0f, Ink.NIGHT, .5f); ui.fit("horse${p.id}", px(p), py(p) + z * .3f + hop, z, z, turn = p.lean, alpha = 1f) }
        all.sortByDescending { it.first }; for (a in all) a.second()
        for ((w, gain) in ways) { val at = if (w.to == Board.HOME) 0 else w.to; if (run.houses[at] != null) { kit.draw(kit.picture("bar"), x(at), y(at) + 1.35f * grain, 1.35f, .62f, 0f, Ink.RED); ui.title(if (run.houses[at] == House.CAVE) "?" else "+$gain", x(at), y(at) + 1.35f * grain, .42f, Ink.PAPER, within = 1.1f) } }
    }
    private fun y1of(p: Piece) = MathUtils.lerp(p.y0, p.y1, p.t) - pieces.filter { it.at == p.at }.indexOf(p).let { if (p.at == Board.WAITING) 0f else it * .54f }
    private fun stick(k: Int, x: Float, y: Float, size: Float, turn: Float, flat: Boolean, squeeze: Float, shadow: Float) {
        val p = kit.picture(if (flat) "flat${run.sticks.ordinal}" else "round${run.sticks.ordinal}"); val h = 3.3f * size; val w = h * p.regionWidth / p.regionHeight * squeeze; kit.draw(p, x + .06f + shadow * .4f, y - .1f - shadow, w, h, turn, Color.BLACK, .4f / (1 + shadow)); kit.draw(p, x, y, w, h, turn)
        // The burnt marks on the flat side; the marked stick has its own.
        if (flat) for (m in -1..1) { val r = turn * MathUtils.degreesToRadians; val d = m * .85f * size; val mx = x - sin(r) * d; val my = y + cos(r) * d; val a = .17f * size; val n = if (k == 0) 1 else 2; for (q in 0 until n) { val s = if (q == 0) 45f else -45f; val t = (turn + s) * MathUtils.degreesToRadians; if (k == 0) { if (m == 0) { kit.draw(kit.disc, mx, my, a * 1.7f * squeeze, a * 1.7f, 0f, Ink.RED, .9f) } } else kit.line(mx - cos(t) * a * squeeze, my - sin(t) * a, mx + cos(t) * a * squeeze, my + sin(t) * a, .07f, Ink.NIGHT, .85f) } }
    }
    /** The sticks: lying on the ground, in the raised hand, or in the air. */
    private fun hand() {
        if (air >= 0f) { for ((k, s) in sticks.withIndex()) {
            val t = min(1f, air / s.lands); if (s.down) stick(k, s.x1, s.y1, 1f, s.turn, s.flat, 1f, 0f) else if (tense && k == 3 && air > .8f) { val r = sin((air - .8f) * 17f) * (1.35f - air) * 1.7f; stick(k, s.x1, s.y1 + .1f, 1f, s.turn + r * 12f, if (r > 0) s.flat else !s.flat, max(.3f, 1 - abs(r) * .5f), .05f) }
            else { val u = min(1f, air / if (tense && k == 3) .8f else s.lands); val up = sin(u * MathUtils.PI); val f = cos(u * s.spins * MathUtils.PI2 + if (s.flat) 0f else MathUtils.PI); stick(k, MathUtils.lerp(s.x0, s.x1, u), MathUtils.lerp(matY, s.y1, u) + up * (6.2f + k * .4f), 1 + up * .5f, s.turn + (1 - u) * 300f * (if (k % 2 == 0) 1 else -1), f > 0, max(.25f, abs(f)), up * 2.2f) } }; return }
        if (run.phase == Phase.MOVE || !idle || chips.isNotEmpty()) return
        val g = max(0f, swing); val y = matY + .15f + g * 1.0f; val wob = if (swing >= 0f) sin(time * 40f) * .03f * g else 0f; for (k in 0..3) stick(k, cx + (k - 1.5f) * .74f + wob, y + abs(k - 1.5f) * -.1f, 1f, -(k - 1.5f) * 5f, true, 1f, g * .5f)
        if (swing >= 0f) gauge() else if (run.phase == Phase.THROW) ui.title("꾹 눌렀다 놓아 던지기", cx, ui.low + .45f, .46f, Ink.PAPER, shade = Ink.NIGHT)
    }
    private fun gauge() { val w = 7.4f; val x0 = cx - w / 2; val y = ui.low + .45f; val g = GOOD / TOP * w; val f = FAR / TOP * w; kit.plate(x0 - .12f, y - .32f, w + .24f, .64f, .2f, Ink.NIGHT); kit.box(x0, y - .2f, g, .4f, Ink.CARD); kit.box(x0 + g, y - .2f, f - g, .4f, Ink.GOLD); kit.box(x0 + f, y - .2f, w - f, .4f, Ink.RED); val m = x0 + swing / TOP * w; kit.box(m - .09f, y - .42f, .18f, .84f, Ink.PAPER); if (swing in GOOD..FAR) kit.draw(kit.soft, m, y, 1.6f, 1.6f, 0f, Ink.GOLD, .8f) }
    private fun chips() {
        val list = if (run.phase == Phase.MOVE && idle) tosses().map { it.second } else chips.distinct(); val n = list.size; val at = tosses(); for ((k, t) in list.withIndex()) { val x = cx + (k - (n - 1) / 2f) * 1.9f; val on = idle && run.phase == Phase.MOVE && at.getOrNull(k)?.first == pick; val z = if (k == n - 1) 1 + chipPop * .3f else 1f; val many = (if (idle && run.phase == Phase.MOVE) run.tosses else chips).count { it == t }
            val y = matY + if (on) .22f else 0f; kit.draw(kit.picture("slab"), x + .06f, y - .14f, 1.75f * z, 2.1f * z, 0f, Ink.NIGHT, .6f); kit.draw(kit.picture("slab"), x, y, 1.75f * z, 2.1f * z, 0f, if (on) Ink.RED else Ink.CREAM); ui.title(Words.name(t), x, y + .3f, .82f * z, if (on) Ink.PAPER else Ink.DARK, within = 1.4f); ui.words(Words.steps(t), x, y - .55f, .32f, if (on) Ink.PAPER else Ink.CARD, within = 1.5f); if (many > 1) { kit.draw(kit.disc, x + .75f, y + .95f, .62f, .62f, 0f, Ink.NIGHT); ui.title("$many", x + .75f, y + .95f, .4f, Ink.GOLD) } }
        if (idle && run.phase == Phase.MOVE) ui.title(if (n > 1) "윷을 고르고, 갈 곳을 눌러요" else "말이나 갈 곳을 눌러요", cx, ui.low + .45f, .42f, Ink.PAPER, shade = Ink.NIGHT)
    }
    /** A throw is being called out. */
    val calling get() = wordFor > 0f
    private fun word() { val t = word ?: return; if (wordFor <= 0f) return; val whole = if (t.again) 1.35f else .85f; val u = whole - wordFor; val z = Interpolation.swingOut.apply(min(1f, u * 6f)); val a = min(1f, wordFor * 5f); val y = matY + 3.6f; val s = if (t.again) 2.6f else 1.5f; ui.title(Words.name(t) + if (t.again) "!" else "", cx, y, s * z, if (t.again) Ink.RED else if (t == Toss.OUT || t == Toss.BACK) Ink.PAPER else Ink.GOLD, alpha = a, shade = Ink.NIGHT); if (t.again) ui.title("한 번 더!", cx, y - 1.7f, .7f * z, Ink.PAPER, alpha = a, shade = Ink.NIGHT) }
    private fun head() {
        val tall = ui.h - ui.high + 2.55f; kit.draw(kit.picture("band"), ui.w / 2, ui.h - tall / 2, ui.w + .6f, tall, 0f, Ink.DARK); val y = ui.high - .68f; ui.title("${run.yard}마당", .4f, y, .62f, Ink.GOLD, Align.left, within = 2.1f)
        val x0 = 2.55f; val w = ui.w - 4.4f; val f = min(1f, shown / run.goal); kit.plate(x0, y - .37f, w, .74f, .2f, Ink.NIGHT); if (f > .04f) kit.plate(x0 + .07f, y - .30f, (w - .14f) * f, .60f, .16f, if (run.enough) Ink.GREEN else Ink.RED); ui.title("${(shown + .5f).toInt()} / ${run.goal}냥", x0 + w / 2, y, .46f * (1 + gotPop * .22f), Ink.PAPER)
        val z = y - 1.12f; val left = run.throws + if (air >= 0f) 1 else 0; ui.words("남은 윷", .4f, z, .34f, Ink.CREAM, Align.left); for (k in 0 until min(left, 10)) { kit.box(1.75f + k * .24f, z - .24f, .15f, .48f, Ink.GOLD) }; if (left > 10) ui.words("+${left - 10}", 4.25f, z, .32f, Ink.GOLD, Align.left)
        ui.fit("luck", ui.w * .56f, z, .62f * (1 + luckPop * .5f), .62f * (1 + luckPop * .5f)); ui.title("×%.1f".format(java.util.Locale.ROOT, 1 + luck * .1f), ui.w * .56f + .42f, z, .46f * (1 + luckPop * .4f), if (luckPop > 0f) Ink.GOLD else Ink.PAPER, Align.left); ui.title("%,d점".format((shownScore + .5f).toInt()), ui.w - .4f, z, .42f, Ink.CREAM, Align.right, within = 2.6f)
    }
    private fun sign() { val y = cy + side * .10f; val a = min(1f, signFor * 5f); kit.draw(kit.picture("bar"), cx + .1f, y - .16f, 8.4f, 1.6f, -1.5f, Ink.NIGHT, .6f * a); kit.draw(kit.picture("bar"), cx, y, 8.4f, 1.6f, -1.5f, signColor, a); ui.title(sign, cx, y, .8f, Ink.PAPER, alpha = a, within = 7.4f)
        if (note.isNotEmpty() && signColor == Ink.GREEN) { kit.draw(kit.picture("bar"), cx, y - 1.45f, 8.4f, 1.1f, 0f, Ink.PAPER, a); ui.title(note, cx, y - 1.45f, .46f, Ink.RED, alpha = a, within = 7f) } }
    /** What the first yards have to say. */
    private fun teach() {
        if (run.yard > 2 || swing >= 0f) return; val at = pieces.map { it.at }
        val t = when { run.phase == Phase.THROW && run.thrown == 0 -> "누르고 있다가 금빛에서 놓으면 윷이 잘 나와요"; run.phase == Phase.THROW && run.enough -> return; run.phase == Phase.MOVE && at.any { it >= 0 && Board.corner(it) } -> "모서리에 딱 선 말은 지름길로 갈 수 있어요"; run.phase == Phase.MOVE && run.goblins.isNotEmpty() -> "도깨비 자리에 딱 서면 잡아요. 앞에 서면 쫓겨나요"; run.phase == Phase.MOVE && at.count { it >= 0 } == 1 && run.thrown in 2..5 -> "같은 자리에 서면 업고 함께 벌어요"; run.phase == Phase.MOVE && run.thrown <= 2 -> "집이 있는 칸에 서면 돈을 벌어요"; run.phase == Phase.THROW && run.thrown in 1..3 -> "윷이 다 떨어지기 전에 목표만큼 벌어요"; else -> return }
        val y = matY + 2.9f; ui.panel(cx, y, 9.2f, .95f, Ink.PAPER); ui.words(t, cx, y, .4f, Ink.DARK, within = 8.4f)
    }
    /** For tools/play.py: what can be done, with places in parts of the screen. */
    val where: String get() { val r = java.util.Locale.ROOT; return "ways " + (if (idle) ways() else emptyList()).joinToString(",") { (w, g) -> val at = if (w.to == Board.HOME) 0 else w.to; "%d:%d:%.3f:%.3f".format(r, w.from, g, x(at) / ui.w, 1 - y(at) / ui.h) } + " sticks %.3f:%.3f".format(r, cx / ui.w, 1 - matY / ui.h) + " plots " + (if (plan != null) (1..4).joinToString(",") { "%.3f:%.3f".format(r, x(it) / ui.w, 1 - y(it) / ui.h) } else "") }
    companion object {
        /** The swing is just right between these two, too hard beyond; it goes up to `TOP`. */
        const val GOOD = .82f; const val FAR = 1.02f; const val TOP = 1.2f
        private val STRAW: Color = Color.valueOf("D9B46A")
        private val LINES = listOf(0 to 5, 5 to 10, 10 to 15, 15 to 0, 5 to 15, 10 to 0)
    }
}
