package com.jeiel85.yutmadang

import com.jeiel85.yutmadang.core.*
import com.jeiel85.yutmadang.view.Words
import org.junit.Assert.*
import org.junit.Test

class SaveTest {
    @Test fun `what is written is read again`() {
        val s = Save(); s.earn(900); assertTrue(s.buy(Gear.HORSE)); assertTrue(s.buy(Sticks.PLUM)); assertFalse("the first run is no record", s.note(900, 2)); assertTrue(s.note(1500, 1)); assertFalse(s.note(1000, 5))
        val r = Save(s.line); assertEquals(s.line, r.line); assertEquals(1500, r.best); assertEquals(5, r.yards); assertEquals(3, r.runs); assertEquals(1, r[Gear.HORSE]); assertTrue(r.has(Sticks.PLUM)); assertEquals("what is bought is used", Sticks.PLUM, r.sticks); assertFalse(r.has(Sticks.PINE)); assertEquals(900 - 260 - 150, r.coins)
    }
    @Test fun `a line that makes no sense is not believed`() {
        val good = Save().also { it.earn(9); it.note(300, 3) }.line; assertEquals(9, Save(good).coins)
        for (bad in listOf("", "x", "1;2;3", good.replaceFirst("2;", "3;"), good.dropLast(1) + "-1", good + ";1", good.replaceFirst("0,0", "99,0"), good.replace(";9;", ";-9;"), good.dropLast(1) + "3", good.replace("1,0,0,0,0,0", "0,0,0,0,0,0"))) { val s = Save(bad); assertEquals(bad, 0, s.coins); assertEquals(bad, 0, s.best); assertEquals(bad, Sticks.BIRCH, s.sticks) }
    }
    @Test fun `nothing is bought without coins or beyond its limit`() { val s = Save(); assertFalse(s.buy(Gear.MAT)); assertFalse(s.buy(Sticks.LACQUER)); s.earn(9_000); var n = 0; while (s.buy(Gear.MAT)) n++; assertEquals(Gear.MAT.most, n); assertTrue(s.buy(Sticks.LACQUER)); val c = s.coins; assertFalse(s.buy(Sticks.LACQUER)); assertEquals(c, s.coins); s.use(Sticks.DATE); assertEquals(Sticks.LACQUER, s.sticks) }
    @Test fun `what is bought makes a difference`() {
        val g = IntArray(Gear.entries.size) { 1 }; val r = Run(3, g); val p = Run(3); assertEquals(p.horses.size + 1, r.horses.size); assertEquals(p.throws + 1, r.throws); assertTrue(Rules.coins(5, 900, 1) > Rules.coins(5, 900, 0))
        fun out(level: Int) = (1..2000).count { Run(it, IntArray(Gear.entries.size) { k -> if (k == Gear.MAT.ordinal) level else 0 }).toss(0f, true) == Toss.OUT }
        assertTrue(out(3) < out(0) * .5)
        for (s in Sticks.entries) s.house?.let { assertEquals(it, Run(3, IntArray(Gear.entries.size), s).houses[1]) }
        val known = (1..200).flatMap { Run(it, far = 0).also { q -> while (q.phase != Phase.BUILD && !q.lost) if (q.phase == Phase.THROW) q.toss(1f) else q.go(q.ways().last()) }.offers }.toSet(); assertTrue("$known", known.isNotEmpty() && known.all { it.from <= 1 })
    }
    @Test fun `wiping leaves the beginning`() { val s = Save(); s.earn(999); s.buy(Gear.PURSE); s.buy(Sticks.PLUM); s.note(7, 1); s.wipe(); assertEquals(Save().line, s.line) }
    @Test fun `everything has words of its own`() { for (said in listOf(House.entries.map { Words.name(it) }, House.entries.map { Words.effect(it) }, Gear.entries.map { Words.name(it) }, Gear.entries.map { Words.effect(it, 1) }, Sticks.entries.map { Words.name(it) }, Sticks.entries.map { Words.effect(it) }, Toss.entries.map { Words.name(it) })) { assertEquals(said.size, said.toSet().size); assertTrue(said.none { it.isBlank() }) } }
    @Test fun `no ad before the second run is over nor soon after another`() { val b = Breaks(); assertFalse(b.due(1000)); b.finished(); assertFalse(b.due(1000)); b.finished(); assertTrue(b.due(1000)); b.shown(1000); assertFalse(b.due(1179)); assertTrue(b.due(1180)) }

    @Test fun `a run goes on just as it stood`() {
        var won = 0; var lost = 0; val seen = HashSet<Phase>()
        for (seed in 1..30) {
            val r = Run(seed, IntArray(Gear.entries.size) { minOf(seed % 3, Gear.entries[it].most) }, Sticks.entries[seed % Sticks.entries.size], seed % 9); val dice = kotlin.random.Random(seed); var n = 0
            fun same(): Run {
                val q = Run.read(r.line)!!; assertEquals(r.line, q.line); assertEquals(r.phase, q.phase); assertEquals(r.goal, q.goal); assertEquals(r.ways(), q.ways()); assertEquals(r.offers, q.offers); assertEquals("the same dice every time", Run.read(r.line)!!.also { it.again() }.offers, q.also { it.again() }.offers); seen += r.phase
                // What a walk brings is the same as well (but for what luck decides).
                if (r.houses.none { it == House.CAVE }) for (w in r.ways()) assertEquals(r.copy(3).also { it.go(w) }.earned, Run.read(r.line)!!.also { it.go(w) }.earned); return Run.read(r.line)!!
            }
            while (!r.lost && r.yard < 12 && n++ < 600) { same(); when (r.phase) { Phase.THROW -> r.toss(dice.nextFloat(), dice.nextInt(9) == 0); Phase.MOVE -> r.go(r.ways().random(dice)); Phase.BUILD -> { won++; r.build(r.offers.random(dice), 1 + dice.nextInt(Board.SIZE - 1)); same(); r.next() }; Phase.LOST -> Unit } }
            if (r.lost) { lost++; val q = same(); q.revive(); assertEquals(Phase.THROW, q.phase); assertEquals(Rules.MORE, q.throws) }
        }
        assertEquals(Phase.entries.toSet(), seen); assertTrue("won $won", won > 10); assertTrue("lost $lost", lost > 5)
    }
    @Test fun `a line of a run that makes no sense is not believed`() {
        val good = Run(7).line; assertNotNull(Run.read(good)); val p = good.split(";")
        fun with(i: Int, v: String) = p.toMutableList().also { it[i] = v }.joinToString(";")
        for (bad in listOf("", "x", "$good;1", with(0, "2"), with(2, "99"), with(4, "0"), with(5, "1"), with(5, "2"), with(5, "9"), with(6, "0"), with(6, "-1"), with(9, "2"), with(17, "0,0"), with(17, p[17].replaceFirst("0", "99")), with(18, p[18] + ",0"), with(18, "77" + p[18].drop(2)), with(19, "1"), with(20, p[20].replaceFirst("1", "0")), with(23, "99"), with(24, "0"), with(25, "99"), with(26, ""))) assertNull(bad, Run.read(bad))
    }

    @Test fun `goals are counted, paid once, and make room for the next`() {
        val g = Goals(); val all = Goal.entries; assertEquals(all.take(Goals.OPEN), (0 until Goals.OPEN).map { g[it] })
        fun open(s: Sort): Int { while (true) { val i = (0 until Goals.OPEN).firstOrNull { g[it]?.sort == s && g[it]!!.need > 2 }; if (i != null) return i; g.skip((0 until Goals.OPEN).first { g[it] != null }) } }
        val i = open(Sort.ALL); val a = g[i]!!; g.add(a, a.need - 1); assertEquals(a.need - 1, g.far(i)); assertTrue("skipping pays nothing", g.fresh.isEmpty()); g.add(a); assertEquals(listOf(a), g.fresh.toList()); g.add(a, 50); assertEquals("only once", 1, g.fresh.size); assertEquals("stays until the run is over", a, g[i])
        val closed = all.last(); g.top(closed, closed.need); assertFalse("one that is not open does not count", g.has(closed)); g.begin(); assertNotEquals(a, g[i]); assertEquals(0, g.far(i)); assertTrue(g.turn().isEmpty())
        val j = open(Sort.RUN); val b = g[j]!!; g.top(b, 2); g.top(b, 1); assertEquals(2, g.far(j)); g.begin(); assertEquals("anew in every run", 0, g.far(j)); g.fail(b); g.top(b, b.need); assertFalse("given away in this run", g.has(b)); assertEquals(-1, Goals(g.line).far(j)); g.begin(); g.top(b, b.need); assertTrue(g.has(b))
        val k = open(Sort.ONCE); val c = g[k]!!; g.top(c, c.need - 1); g.begin(); assertEquals("the most at a time stays", c.need - 1, g.far(k))
    }
    @Test fun `goals are kept, and a line of them that makes no sense is not believed`() {
        val g = Goals(); val a = g[0]!!; val b = g[1]!!; g.top(a, a.need - 1); g.top(b, b.need); val again = Goals(g.line); assertEquals(g.line, again.line); assertTrue(again.has(b)); assertEquals(a.need - 1, again.far(0)); assertEquals(1, again.finished)
        val none = Goals().line; val p = g.line.split(";"); for (bad in listOf("", "x", "2;" + p.drop(1).joinToString(";"), g.line + ";1", "1;1,1;${p[2]};${p[3]}", "1;${p[1]};0,0,1;${p[3]}", "1;${p[1]};0,1,99;${p[3]}", "1;${p[1]};${p[2]};0,-2,0", "1;${p[1]};${p[2]};0,0")) assertEquals("read: $bad", none, Goals(bad).line)
        val more = Goals("1;${p[1]};${p[2]};999999,${p[3].split(",").drop(1).joinToString(",")}"); assertEquals("asked for less than it was", a.need - 1, more.far(0)); assertFalse(more.has(a))
        while (!g.all) g.skip((0 until Goals.OPEN).first { g[it] != null }); val end = Goals(g.line); assertTrue(end.all); assertNull(end[0]); assertEquals(Goal.entries.size, end.finished); end.begin(); assertNull(end[0]); g.wipe(); assertEquals(none, g.line)
        assertEquals("each has words of its own", Goal.entries.size, Goal.entries.map(Words::goal).toSet().size)
    }

    @Test fun `the first goals come at once, the last ones only to who has learned to play`() {
        val new = (1..3).toList().parallelStream().map { w -> ArrayList<Int>().also { career(Bot.CASUAL, w, 4) { _, g, _ -> it += g.finished } } }.toList(); assertTrue("something in the first run: $new", new.all { it[0] >= 1 }); assertTrue("$new", new.sumOf { it.last() } >= 12); assertTrue("not all at once $new", new.all { it.last() < Goal.entries.size / 2 })
    }

    @Test fun `every kind of yard comes from the fourth on, never twice running, and does what it says`() {
        val met = HashSet<Day>(); for (seed in 1..60) { val r = Run(seed); var was = Day.PLAIN; for (y in 1..14) { val d = r.day(y); if (y < Rules.DAYS) assertEquals(Day.PLAIN, d); if (d != Day.PLAIN) assertTrue("$d twice", d != was); was = d; met += d } }; assertEquals(Day.entries.toSet(), met)
        fun on(d: Day): Run { for (seed in 1..999) { val r = Run(seed); if (r.day(5) == d) { r.skip(5); assertEquals(d, r.day); return r } }; error("none") }
        assertEquals(Rules.goblins(5) + Rules.IMPS, on(Day.GOBLINS).goblins.size); assertEquals(Rules.goblins(5), on(Day.PLAIN).goblins.size)
        fun again(r: Run) = (1..3000).count { r.copy(it).toss().steps >= 3 }
        val moon = again(on(Day.MOON)); val plain = again(on(Day.PLAIN)); assertTrue("$moon to $plain", moon > plain * 1.2f)
    }
}
