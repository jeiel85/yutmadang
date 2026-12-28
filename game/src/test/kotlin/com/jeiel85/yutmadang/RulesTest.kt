package com.jeiel85.yutmadang

import com.jeiel85.yutmadang.core.*
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class RulesTest {
    /** A run with certain throws lying ready to be walked, and no throw left after them. */
    private fun with(vararg t: Toss, houses: Map<Int, House> = emptyMap(), at: List<Int> = emptyList(), goblins: List<Int> = emptyList()): Run {
        val r = Run(1); while (r.phase == Phase.THROW) r.toss(); r.tosses.clear(); r.tosses += t; r.goblins.clear(); r.goblins += goblins; r.houses.fill(null); for ((p, h) in houses) r.houses[p] = h; for ((k, p) in at.withIndex()) r.horses[k] = p; r.events.clear(); return r
    }
    private fun Run.walk(from: Int, short: Boolean = false, toss: Int = 0) = go(ways().first { it.from == from && it.short == short && it.toss == toss })

    /** How many yards each of three hands gets through: thinking helps, and the first yard is nearly always won. */
    @Test fun balance() {
        val won = Bot.entries.associateWith { b ->
            val all = (1..if (b == Bot.SKILLED) 40 else 80).map { play(b, it) }.sortedBy { it.yards }; val n = all.size
            println("bal $b yards ${all[n / 4].yards}/${all[n / 2].yards}/${all[n * 3 / 4].yards} throws ${all.sumOf { it.throws } / n} by yard " + (0 until (all.maxOf { it.each.size })).joinToString(" ") { d -> val m = all.mapNotNull { it.each.getOrNull(d) }.sorted(); if (m.isEmpty()) "-" else "${d + 1}:%.1f(${m.size})".format(m[m.size / 2]) } + " score ${all.map { it.score }.sorted()[n / 2]} best ${all.map { it.best }.sorted()[n / 2]} chain ${all.map { it.chain }.sorted()[n / 2]}")
            all[n / 2].yards
        }
        assertTrue("$won", won[Bot.MASH]!! in 1..4 && won[Bot.CASUAL]!! in 4..8 && won[Bot.SKILLED]!! in 9..20)
    }
    @Test fun `the sticks fall as sticks do`() { val r = Run(5); val n = HashMap<Toss, Int>(); repeat(4000) { val c = r.copy(it); val t = c.toss(); n[t] = (n[t] ?: 0) + 1 }; assertTrue("$n", n[Toss.GAE]!! > n[Toss.DO]!! && n[Toss.GEOL]!! > n[Toss.YUT]!! && n[Toss.YUT]!! > n[Toss.MO]!! && n[Toss.BACK]!! > 40 && Toss.OUT !in n); var good = 0; repeat(4000) { if (r.copy(it).toss(1f).steps >= 3) good++ }; assertTrue("thrown well is better", good > n.filterKeys { it.steps >= 3 }.values.sum() * 1.15) }
    @Test fun `four or five give another throw, everything else is walked`() { for (s in 1..60) { val r = Run(s); val had = r.throws; val t = r.toss(); if (t.again) { assertEquals(Phase.THROW, r.phase); assertEquals(had, r.throws) } else assertTrue(r.phase == Phase.MOVE || t == Toss.BACK && r.throws == had - 1) } }
    @Test fun `a corner can be cut only from the corner itself`() {
        with(Toss.GAE, at = listOf(5)).let { r -> assertEquals(setOf(21, 7), r.ways().filter { it.from == 5 }.map { it.to }.toSet()) }
        with(Toss.GAE, at = listOf(4)).let { r -> assertEquals(listOf(6), r.ways().filter { it.from == 4 }.map { it.to }) }
        with(Toss.GEOL, at = listOf(10)).let { r -> r.walk(10, true); assertEquals(Board.MIDDLE, r.horses[0]) }
        with(Toss.GAE, at = listOf(21)).let { r -> r.walk(21); assertEquals("straight on through the middle", 23, r.horses[0]) }
        with(Toss.GEOL, at = listOf(22)).let { r -> assertEquals(setOf(Board.HOME, 15), r.ways().filter { it.from == 22 }.map { it.to }.toSet()) }
    }
    @Test fun `horses on one place walk together and earn together`() {
        val r = with(Toss.GAE, Toss.DO, at = listOf(2)); r.walk(Board.WAITING); assertEquals(2, r.horses.count { it == 2 }); assertTrue(r.events.any { it is Event.Stacked }); val had = r.earned; r.walk(2); assertEquals(2, r.horses.count { it == 3 }); assertEquals(had + 2, r.earned)
        val h = with(Toss.MO, Toss.DO, at = listOf(18, 18)); val e = h.earned; h.walk(18); assertEquals(e + 2 + Rules.home(2), h.earned); assertTrue(h.horses.all { it == Board.WAITING })
    }
    @Test fun `one back goes where one came from, and from the first place home`() { with(Toss.GEOL, Toss.BACK, Toss.GAE, at = listOf(10)).let { r -> r.walk(10, true); r.go(r.ways().first { it.from == Board.MIDDLE && r.tosses[it.toss] == Toss.BACK }); assertEquals(26, r.horses[0]) }; with(Toss.BACK, Toss.DO, at = listOf(1)).let { r -> val e = r.earned; r.walk(1); assertEquals(e + Rules.home(1), r.earned) } }
    @Test fun `a goblin that is met is caught, one that comes sends home`() {
        with(Toss.GEOL, Toss.DO, goblins = listOf(3)).let { r -> val t = r.throws; r.walk(Board.WAITING); assertEquals(t + 1, r.throws); assertTrue(r.goblins.isEmpty()) }
        var sent = 0; for (s in 1..30) { val r = with(Toss.DO, at = listOf(9), goblins = listOf(8)).copy(s); r.go(r.ways().first { it.from == Board.WAITING }); if (r.horses[0] == Board.WAITING) sent++ }; assertTrue("$sent", sent in 5..25)
    }
    @Test fun `every house does what it says`() {
        fun gain(h: Map<Int, House>, t: Toss = Toss.GEOL, at: List<Int> = emptyList(), from: Int = Board.WAITING): Pair<Int, Run> { val r = with(t, Toss.DO, houses = h, at = at); val e = r.earned; r.go(r.ways().first { it.from == from && it.toss == 0 }); return r.earned - e to r }
        assertEquals(1 + 1 + 9, gain(mapOf(3 to House.RICE)).first); assertEquals(1 + 4 + 1, gain(mapOf(2 to House.TAFFY)).first); assertEquals(1 + 2 * 1, gain(mapOf(2 to House.TOTEM)).first)
        gain(mapOf(3 to House.INN)).let { (_, r) -> assertTrue(r.events.any { it is Event.Extra }) }; gain(mapOf(3 to House.WELL)).let { (_, r) -> assertEquals(5, r.horses.max()) }; gain(mapOf(3 to House.FERRY, 8 to House.FERRY)).let { (_, r) -> assertEquals(8, r.horses.max()) }
        assertEquals("two flower beds, one walked by", 1 + 2 + 6, gain(mapOf(2 to House.FLOWER, 3 to House.FLOWER)).first); assertEquals("each of two horses, for each of two", 2 + 2 + 5 * 2 * 2, gain(mapOf(6 to House.CLOTH), at = listOf(3, 3), from = 3).first); assertEquals(1 + 1 + 3 * 1, gain(mapOf(3 to House.SCHOOL)).first)
        assertEquals("the bell and the rice beside it", 1 + 1 + 3 + 9, gain(mapOf(3 to House.BELL, 4 to House.RICE)).first)
        with(Toss.DO, Toss.DO, houses = mapOf(3 to House.SMITH), at = listOf(2, Board.WAITING)).let { r -> var e = r.earned; r.walk(2); assertEquals(4, r.earned - e); r.tosses += Toss.GEOL; e = r.earned; r.go(r.ways().first { it.from == Board.WAITING && r.tosses[it.toss] == Toss.GEOL }); assertEquals("dearer the second time", 2 + 8, r.earned - e) }
        with(Toss.DO, Toss.DO, houses = mapOf(3 to House.RING), at = listOf(2), goblins = listOf(5, 15)).let { r -> r.walk(2); assertEquals(listOf(15), r.goblins.toList()) }
    }
    @Test fun `whatever is done, every run ends or goes on`() {
        for (seed in 1..120) { val rng = Random(seed); val r = Run(seed); var n = 0
            while (!r.lost && n++ < 4000 && r.yard < 40) { when (r.phase) { Phase.THROW -> if (r.enough && rng.nextInt(4) == 0) r.stop() else r.toss(rng.nextFloat(), rng.nextInt(5) == 0); Phase.MOVE -> { val w = r.ways(); assertTrue("seed $seed: nothing can be done", w.isNotEmpty()); r.go(w.random(rng)) }; Phase.BUILD -> { r.build(r.offers.random(rng), rng.nextInt(1, Board.SIZE)); r.next() }; Phase.LOST -> Unit }
                assertTrue(r.horses.all { it in -1 until Board.SIZE } && r.throws >= 0 && r.goblins.size <= 3 + (if (r.day == Day.GOBLINS) Rules.IMPS else 0) && r.goblins.toSet().size == r.goblins.size && 0 !in r.goblins); r.events.clear() }
            assertTrue("seed $seed goes on for ever", n < 4000) }
    }
    @Test fun `after a loss one has a few more throws`() { val r = Run(3); while (!r.lost) { if (r.phase == Phase.THROW) r.toss() else if (r.phase == Phase.MOVE) r.go(r.ways().first()) else r.next() }; val e = r.earned; r.revive(); assertEquals(Phase.THROW, r.phase); assertEquals(Rules.MORE, r.throws); assertEquals(e, r.earned) }
    @Test fun `the same seed and the same hand give the same run`() {
        fun one() = play(Bot.CASUAL, 9).let { listOf(it.yards, it.score, it.throws) }
        assertEquals(one(), one())
    }
}
