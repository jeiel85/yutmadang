package com.jeiel85.yutmadang.core

import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

enum class Phase { /** The sticks have to be thrown. */ THROW, /** What was thrown has to be walked. */ MOVE, /** The yard is won: something is to be built. */ BUILD, LOST }

sealed class Event {
    /** The sticks fell: which of them show the flat side; the first is the marked one. */
    class Thrown(val toss: Toss, val flat: BooleanArray, /** It was thrown just right, and that helped. */ val lucky: Boolean) : Event()
    /** Horses went one place on (`to` may be `Board.HOME` or, back at the beginning, `Board.WAITING`). */
    class Step(val from: Int, val to: Int, val horses: Int, val last: Boolean) : Event()
    /** Coins at a place; `chain`: how many times in this walk it paid already. */
    class Paid(val at: Int, val coins: Int, val house: House?, val chain: Int, val times: Int) : Event()
    class Home(val horses: Int, val coins: Int, val luck: Int) : Event()
    class Stacked(val at: Int, val horses: Int) : Event()
    class Caught(val at: Int, val coins: Int) : Event()
    class Extra(val at: Int) : Event()
    class Doubled(val at: Int, val times: Int) : Event()
    class Ferried(val from: Int, val to: Int) : Event()
    /** A goblin went to a place; `sent`: so many horses it sent home. */
    class Goblin(val from: Int, val to: Int, val sent: Int) : Event()
    class Enough : Event()
    class Won(val rest: Int) : Event()
    class Lost : Event()
    class Useless(val toss: Toss) : Event()
}
/** One thing that can be done with what was thrown: which throw, from where, and whether the corner is cut. */
data class Way(val toss: Int, val from: Int, val short: Boolean, val to: Int)

/** One run: yard after yard on the same board, where more and more is built. Nothing here is drawn or heard: what happens is put into `events`. */
class Run(val seed: Int, private val gear: IntArray = IntArray(Gear.entries.size), val sticks: Sticks = Sticks.BIRCH, /** The most yards ever won: some houses are known only later. */ private val far: Int = 99, private var rng: Random = Random(seed)) {
    private fun g(x: Gear) = gear[x.ordinal]
    val events = ArrayList<Event>()
    var yard = 0; private set
    var phase = Phase.THROW; private set
    /** Where each horse is, and the places it came by (for the way back). */
    val horses = IntArray(Rules.HORSES + g(Gear.HORSE)) { Board.WAITING }
    private val trails = Array(horses.size) { ArrayList<Int>() }
    val houses = arrayOfNulls<House>(Board.SIZE)
    /** How many floors each house has. */
    val floors = IntArray(Board.SIZE) { 1 }
    private val grown = IntArray(Board.SIZE)
    private val used = BooleanArray(Board.SIZE)
    val goblins = ArrayList<Int>()
    /** What was thrown and not walked yet. */
    val tosses = ArrayList<Toss>()
    var throws = 0; private set
    /** Earned in this yard, and altogether. */
    var earned = 0; private set
    var score = 0; private set
    var enough = false; private set
    /** What came home so far makes everything pay more. */
    var luck = 0; private set
    var thrown = 0; private set
    var best = 0; private set
    var bestChain = 0; private set
    private var streak = 0
    val goal get() = Rules.goal(yard)
    /** What is special about a yard: always the same for the same run, never the same twice running. */
    fun day(at: Int): Day = drawn(at).takeIf { it == Day.PLAIN || it != drawn(at - 1) } ?: Day.PLAIN
    private fun drawn(at: Int) = if (at < Rules.DAYS) Day.PLAIN else when (Random(seed * 53 + at).nextInt(5)) { 0 -> Day.MARKET; 1 -> Day.MOON; 2 -> Day.GOBLINS; else -> Day.PLAIN }
    val day get() = day(yard)
    private val prize get() = Rules.CAUGHT * if (day == Day.GOBLINS) Rules.PRIZE else 1
    val lost get() = phase == Phase.LOST
    var offers = emptyList<House>(); private set
    var built = 0; private set

    init { val here = (2..9).filter { it != 5 }.shuffled(rng); for ((k, h) in listOf(House.RICE, House.TAFFY, listOf(House.INN, House.TOTEM, House.WELL, House.SMITH).random(rng)).withIndex()) houses[here[k]] = h; sticks.house?.let { houses[1] = it }; next() }
    /** The next yard: the houses stay, the horses begin again. */
    fun next() {
        yard++; horses.fill(Board.WAITING); trails.forEach { it.clear() }; used.fill(false); tosses.clear(); earned = 0; enough = false; throws = Rules.THROWS + g(Gear.ARM); goblins.clear(); streak = 0
        repeat(Rules.goblins(yard) + if (day == Day.GOBLINS) Rules.IMPS else 0) { goblins += (6..19).filter { it !in goblins }.random(rng) }; phase = Phase.THROW
    }
    /** For bots and tests: the same run once more, going its own way from here. */
    fun copy(seed: Int): Run { val r = Run(this.seed, gear, sticks, far, Random(seed)); r.yard = yard; r.phase = phase; horses.copyInto(r.horses); for (k in trails.indices) { r.trails[k].clear(); r.trails[k] += trails[k] }; houses.copyInto(r.houses); grown.copyInto(r.grown); floors.copyInto(r.floors); used.copyInto(r.used); r.goblins.clear(); r.goblins += goblins; r.tosses.clear(); r.tosses += tosses; r.throws = throws; r.earned = earned; r.score = score; r.luck = luck; r.chain = chain; r.enough = enough; r.events.clear(); return r }

    // ---- Throwing
    /** Throws the four sticks. `right`: how well it was done, 0 to 1 (1 is just right); `far`: so hard that they may fall off the mat. */
    fun toss(right: Float = 0f, far: Boolean = false): Toss {
        check(phase == Phase.THROW); if (tosses.isEmpty()) chain = 0; thrown++; var flat = fall(); var t = read(flat); var lucky = false
        if (far && rng.nextFloat() < .5f - .12f * g(Gear.MAT)) { t = Toss.OUT } else if (t.steps in -1..2 && rng.nextFloat() < Rules.RIGHT * right) { val f = fall(); val u = read(f); if (u.steps > t.steps) { flat = f; t = u; lucky = true } }
        events += Event.Thrown(t, flat, lucky); if (t.again) streak++ else { streak = 0; throws-- }; if (t != Toss.OUT) tosses += t
        if (!t.again) { phase = Phase.MOVE; settle() }; return t
    }
    private fun fall() = BooleanArray(4) { rng.nextFloat() < if (day == Day.MOON) Rules.MOON else Rules.FLAT }
    private fun read(f: BooleanArray) = when (f.count { it }) { 0 -> Toss.MO; 1 -> if (f[0]) Toss.BACK else Toss.DO; 2 -> Toss.GAE; 3 -> Toss.GEOL; else -> Toss.YUT }

    // ---- Walking
    private fun path(from: Int, steps: Int, short: Boolean): List<Int> { val p = ArrayList<Int>(); var at = from; var before = if (from == Board.MIDDLE || from < 0) -1 else from; for (k in 0 until steps) { val n = Board.next(at, k == 0, short, before); p += n; before = at; at = n; if (n == Board.HOME) break }; return p }
    /** Everything that can be done now. */
    fun ways(): List<Way> {
        val all = ArrayList<Way>(); if (phase != Phase.MOVE) return all
        for ((i, t) in tosses.withIndex()) { if (tosses.indexOf(t) < i) continue
            for (from in horses.toSet()) { if (t == Toss.BACK) { if (from != Board.WAITING) all += Way(i, from, false, back(from)); continue }
                if (Board.corner(from)) all += Way(i, from, true, path(from, t.steps, true).last()); all += Way(i, from, false, path(from, t.steps, false).last()) } }
        return all
    }
    /** One back: from the first place that is home. */
    private fun back(from: Int): Int = if (from == 1) Board.HOME else trails[horses.indexOf(from)].lastOrNull() ?: (from - 1)
    fun go(w: Way) {
        check(phase == Phase.MOVE && w in ways()) { "$w is not possible now" }; val t = tosses.removeAt(w.toss); val who = if (w.from == Board.WAITING) listOf(horses.indexOf(Board.WAITING)) else horses.indices.filter { horses[it] == w.from }
        times = 1; var gain = 0; val had = earned; val steps = if (t == Toss.BACK) listOf(w.to) else path(w.from, t.steps, w.short); var at = w.from
        for ((k, to) in steps.withIndex()) { events += Event.Step(at, to, who.size, k == steps.lastIndex); for (h in who) { if (t == Toss.BACK) trails[h].removeLastOrNull() else if (at >= 0) trails[h] += at; horses[h] = to }; at = to; if (to == Board.HOME) break; if (k < steps.lastIndex) pass(to, who.size) else land(to, who, 0) }
        if (at == Board.HOME) home(who); gain = earned - had; best = max(best, gain); bestChain = max(bestChain, chain); settle()
    }
    /** Payments in a row since the sticks were thrown. */
    var chain = 0; private set
    private var times = 1
    private fun pay(at: Int, coins: Int, horses: Int, h: House?) { if (coins * horses <= 0) return; val c = lucky(((coins + if (h != null && day == Day.MARKET) Rules.MARKET else 0) * horses + chain / Rules.ROW) * times); earned += c; score += c; chain++; events += Event.Paid(at, c, h, chain, horses * times); if (!enough && earned >= goal) { enough = true; events += Event.Enough() } }
    private fun lucky(coins: Int) = (coins * (1 + Rules.LUCK * luck) + .001f).toInt()
    private fun home(who: List<Int>) { val c = lucky(Rules.home(who.size) * times); luck += Rules.luck(who.size); for (h in who) { horses[h] = Board.WAITING; trails[h].clear() }; earned += c; score += c; chain++; events += Event.Home(who.size, c, luck); if (!enough && earned >= goal) { enough = true; events += Event.Enough() } }
    private fun count(h: House) = houses.count { it == h }
    private fun pass(at: Int, n: Int) { when (val h = houses[at]) { House.TAFFY -> pay(at, 4 * floors[at], n, h); House.FLOWER -> pay(at, count(House.FLOWER) * floors[at], n, h); House.TOTEM -> { times *= 1 + floors[at]; events += Event.Doubled(at, times) }; else -> pay(at, Rules.STEP + g(Gear.SHOES), n, null) } }
    private fun land(at: Int, who: List<Int>, deep: Int) {
        val n = who.size
        // Goblins that are met are caught, and that is worth another throw.
        if (goblins.remove(at)) { val c = lucky(prize * times); earned += c; score += c; events += Event.Caught(at, c); throws++; if (!enough && earned >= goal) { enough = true; events += Event.Enough() } }
        val here = horses.count { it == at }; if (here > n && deep == 0) events += Event.Stacked(at, here)
        when (val h = houses[at]) {
            null -> pay(at, Rules.STEP + g(Gear.SHOES), n, null)
            House.INN -> { pay(at, 3, n, h); if (!used[at]) { used[at] = true; throws++; events += Event.Extra(at) } }
            House.WELL -> { pay(at, 3, n, h); if (deep < 3) { var a = at; for (k in 0..1) { val to = Board.next(a, k == 0, true, trails[who[0]].lastOrNull() ?: -1); events += Event.Step(a, to, n, k == 1 || to == Board.HOME); for (q in who) { trails[q] += a; horses[q] = to }; a = to; if (to == Board.HOME) { home(who); return }; if (k == 0) pass(to, n) else land(to, who, deep + 1) } } }
            House.FERRY -> { pay(at, 5, n, h); if (deep < 3) { val to = ((1 until Board.SIZE).map { (at + it) % Board.SIZE }).firstOrNull { houses[it] == House.FERRY && it > at }; if (to != null) { events += Event.Ferried(at, to); for (q in who) { trails[q] += at; horses[q] = to }; pay(to, 5, n, h) } } }
            House.TOTEM -> { times *= 1 + floors[at]; events += Event.Doubled(at, times); pay(at, 4, n, h) }
            House.RING -> { pay(at, 5, n, h); for (q in goblins.filter { abs(it - at) <= 3 || it in Board.beside[at] }) { goblins.remove(q); val c = lucky(prize * times); earned += c; score += c; throws++; events += Event.Caught(q, c) } }
            House.BELL -> { pay(at, 3, n, h); for (q in Board.beside[at]) if (houses[q] != null && houses[q] != House.BELL) worth(q)?.let { pay(q, it, n, houses[q]) } }
            else -> worth(at, true)?.let { pay(at, it, n * if (h == House.CLOTH) n else 1, h) }
        }
    }
    private fun abs(n: Int) = if (n < 0) -n else n
    /** What a house pays by itself. */
    private fun worth(at: Int, grows: Boolean = false): Int? = when (houses[at]) {
        House.RICE -> 9; House.TAFFY -> 5; House.SMITH -> 4 + grown[at].also { if (grows) grown[at] += 4 }; House.CLOTH -> 5; House.BARN -> 3 + min(24, earned / 6); House.SCHOOL -> 3 * houses.filterNotNull().toSet().size; House.FLOWER -> 3 * count(House.FLOWER); House.CAVE -> if (rng.nextInt(5) < 2) 28 else 0; House.INN, House.WELL, House.TOTEM, House.FERRY, House.RING -> 3; House.BELL, null -> null
    }?.times(floors[at])
    /** After a walk: what cannot be walked is dropped; with nothing left the goblins go, and the yard may be over. */
    private fun settle() {
        if (phase != Phase.MOVE) return
        while (tosses.isNotEmpty() && ways().isEmpty()) events += Event.Useless(tosses.removeAt(0))
        if (tosses.isNotEmpty()) return
        prowl(); if (throws > 0) phase = Phase.THROW else if (earned >= goal) won() else { phase = Phase.LOST; events += Event.Lost() }
    }
    private fun prowl() { for (i in goblins.indices) { val from = goblins[i]; var to = from; repeat(1 + rng.nextInt(2)) { to = (to + 1) % 20 }; if (to == 0) to = 1; if (goblins.withIndex().any { it.index != i && it.value == to }) continue; goblins[i] = to; val sent = horses.indices.filter { horses[it] == to }; for (h in sent) { horses[h] = Board.WAITING; trails[h].clear() }; events += Event.Goblin(from, to, sent.size) } }
    /** Goes on to building before all throws are used: each of them is worth something. */
    fun stop() { check(enough && phase == Phase.THROW); score += throws * 6 * yard; won() }
    private fun won() { events += Event.Won(throws); phase = Phase.BUILD; built = 0; again() }
    /** New houses to choose from. */
    fun again() { offers = House.entries.filter { it.from <= maxOf(far, yard) }.shuffled(rng).take(Rules.OFFERS) }
    fun free(at: Int) = at in 1 until Board.SIZE
    fun build(h: House, at: Int) { check(phase == Phase.BUILD && h in offers && free(at)); if (houses[at] == h && floors[at] < Rules.FLOORS) floors[at]++ else if (houses[at] != h) { houses[at] = h; grown[at] = 0; floors[at] = 1 }; built++ }
    /** One house more from the beginning. */
    fun gift() { val at = (2..12).filter { houses[it] == null && !Board.corner(it) }.ifEmpty { (1 until Board.SIZE).filter { houses[it] == null } }.randomOrNull(rng) ?: return; houses[at] = House.entries.filter { it.from <= far }.random(rng) }
    /** Lost, and going on all the same: a few more throws. */
    fun revive() { check(lost); throws = Rules.MORE; phase = Phase.THROW }
    /** The run as it stands, as one line: what is left of it when the system closes the game. The rules decide everything at once, so it can be written at any time: also a throw that is still in the air is in it. */
    val line: String get() = (listOf(1, seed, sticks.ordinal, far, yard, phase.ordinal, throws, earned, score, if (enough) 1 else 0, luck, thrown, best, bestChain, streak, chain, built) + listOf(gear.toList(), horses.toList(), houses.map { it?.ordinal ?: -1 }, floors.toList(), grown.toList(), used.map { if (it) 1 else 0 }, goblins, tosses.map { it.ordinal }, offers.map { it.ordinal }).map { it.joinToString(",") } + trails.joinToString("/") { it.joinToString(",") }).joinToString(";")

    /** (For tests and pictures.) */
    fun skip(to: Int) { yard = to - 1; next() }

    companion object {
        /** The run that wrote this line; null where the line makes no sense. */
        fun read(line: String): Run? {
            val p = line.split(";"); if (p.size != 27 || p[0] != "1") return null
            val n = p.subList(0, 17).map { it.toIntOrNull() ?: return null }; val sticks = Sticks.entries.getOrNull(n[2]) ?: return null; val phase = Phase.entries.getOrNull(n[5]) ?: return null; if (n[4] !in 1..9999 || n[6] !in 0..99 || n[9] !in 0..1 || n.drop(2).any { it < 0 }) return null
            fun numbers(s: String, from: Int, to: Int, size: Int = -1): List<Int>? { val l = if (s.isEmpty()) emptyList() else s.split(",").map { it.toIntOrNull() ?: return null }; return l.takeIf { (size < 0 || l.size == size) && l.all { it in from..to } } }
            val gear = numbers(p[17], 0, 99, Gear.entries.size)?.takeIf { l -> Gear.entries.all { l[it.ordinal] <= it.most } } ?: return null
            // (Dice of its own from here on, the same every time this line is read.)
            val r = Run(n[1], gear.toIntArray(), sticks, n[3], Random(line.hashCode())); val all = Board.SIZE
            val horses = numbers(p[18], Board.WAITING, all - 1, r.horses.size) ?: return null; val houses = numbers(p[19], -1, House.entries.size - 1, all) ?: return null; val floors = numbers(p[20], 1, Rules.FLOORS, all) ?: return null; val grown = numbers(p[21], 0, 1_000_000, all) ?: return null
            val used = numbers(p[22], 0, 1, all) ?: return null; val goblins = numbers(p[23], 0, all - 1) ?: return null; val tosses = numbers(p[24], 1, Toss.entries.size - 1) ?: return null; val offers = numbers(p[25], 0, House.entries.size - 1) ?: return null
            val trails = p[26].split("/").map { numbers(it, 0, all - 1) ?: return null }; if (trails.size != horses.size) return null
            r.yard = n[4]; r.phase = phase; r.throws = n[6]; r.earned = n[7]; r.score = n[8]; r.enough = n[9] == 1; r.luck = n[10]; r.thrown = n[11]; r.best = n[12]; r.bestChain = n[13]; r.streak = n[14]; r.chain = n[15]; r.built = n[16]
            for (i in 0 until all) { r.houses[i] = House.entries.getOrNull(houses[i]); r.floors[i] = floors[i]; r.grown[i] = grown[i]; r.used[i] = used[i] == 1 }; for (i in horses.indices) { r.horses[i] = horses[i]; r.trails[i].clear(); r.trails[i] += trails[i] }
            r.goblins.clear(); r.goblins += goblins; r.tosses.clear(); r.tosses += tosses.map { Toss.entries[it] }; r.offers = offers.map { House.entries[it] }; r.events.clear()
            // Something must be there to do.
            return r.takeIf { when (phase) { Phase.THROW -> r.throws > 0; Phase.MOVE -> r.ways().isNotEmpty(); Phase.BUILD -> r.offers.isNotEmpty(); Phase.LOST -> true } }
        }
    }
}
