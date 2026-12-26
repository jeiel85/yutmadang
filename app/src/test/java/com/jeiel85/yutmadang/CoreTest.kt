package com.jeiel85.yutmadang

import com.jeiel85.yutmadang.core.Breaks
import com.jeiel85.yutmadang.core.CENTRE
import com.jeiel85.yutmadang.core.Cast
import com.jeiel85.yutmadang.core.Game
import com.jeiel85.yutmadang.core.HOME
import com.jeiel85.yutmadang.core.OUT
import com.jeiel85.yutmadang.core.PIECES
import com.jeiel85.yutmadang.core.PLACES
import com.jeiel85.yutmadang.core.Score
import com.jeiel85.yutmadang.core.Throw
import com.jeiel85.yutmadang.core.WAIT
import com.jeiel85.yutmadang.core.cast
import com.jeiel85.yutmadang.core.choose
import com.jeiel85.yutmadang.core.far
import com.jeiel85.yutmadang.core.way
import com.jeiel85.yutmadang.ui.Match
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class CoreTest {
    @Test fun `the way round, the short ways and the way out`() {
        assertEquals(listOf(1, 2, 3), way(WAIT, 3))
        assertEquals(listOf(4, 5), way(3, 2))                       // comes to stand on the first corner
        assertEquals(listOf(4, 5, 6), way(3, 3))                    // only passes it: keeps to the way round
        assertEquals(listOf(21, 22, CENTRE), way(5, 3))             // from the corner: the short way
        assertEquals(listOf(21, 22, CENTRE, 24, 25), way(5, 5))     // through the middle: straight on, to the third corner
        assertEquals(listOf(CENTRE, 24), way(22, 2))
        assertEquals(listOf(25, 15, 16), way(24, 3))
        assertEquals(listOf(28, 29, HOME), way(CENTRE, 3))          // standing in the middle: towards the starting corner
        assertEquals(listOf(10, 11), way(9, 2))
        assertEquals(listOf(26, 27, CENTRE, 28, 29), way(10, 5))    // from the second corner: straight to the starting corner
        assertEquals(listOf(CENTRE, 28), way(27, 2))
        assertEquals(listOf(15, 16), way(14, 2)); assertEquals(listOf(16, 17), way(15, 2))   // the third corner has no short way
        // A piece has to move past the starting corner to leave.
        assertEquals(listOf(HOME), way(19, 1)); assertEquals(listOf(HOME, OUT), way(19, 2)); assertEquals(listOf(HOME, OUT), way(19, 5))
        assertEquals(listOf(HOME, OUT), way(29, 3)); assertEquals(listOf(OUT), way(HOME, 1)); assertEquals(listOf(OUT), way(HOME, 4))
        assertEquals(21, far(WAIT)); assertEquals(12, far(5)); assertEquals(7, far(10)); assertEquals(4, far(CENTRE)); assertEquals(1, far(HOME)); assertEquals(0, far(OUT))
    }

    @Test fun `every place leads out, and every place can be reached`() {
        assertEquals(29, PLACES.size); assertEquals(29, PLACES.toSet().size)
        for (place in PLACES + WAIT) for (t in Throw.entries) {
            val w = way(place, t.steps)
            assertTrue(w.isNotEmpty() && w.all { it == OUT || it in PLACES } && w.toSet().size == w.size)
            if (w.last() == OUT) assertEquals(w.size - 1, w.indexOf(OUT)) else assertEquals(t.steps, w.size)
            assertTrue("$place by ${t.steps}", far(w.last()) < far(place))
        }
        val reached = HashSet<Int>(); var edge = setOf(WAIT)
        while (edge.isNotEmpty()) edge = edge.flatMap { from -> Throw.entries.map { way(from, it.steps).last() } }.filter { it != OUT && reached.add(it) }.toSet()
        assertEquals(PLACES.toSet(), reached)
    }

    @Test fun `sticks fall as often as their chances say`() {
        assertEquals(1.0, Throw.entries.sumOf { it.chance }, 1e-9)
        assertEquals(Throw.DO, Cast(listOf(false, true, false, false)).shows); assertEquals(Throw.GAE, Cast(listOf(true, true, false, false)).shows)
        assertEquals(Throw.GEOL, Cast(listOf(true, true, false, true)).shows); assertEquals(Throw.YUT, Cast(List(4) { true }).shows); assertEquals(Throw.MO, Cast(List(4) { false }).shows)
        assertEquals(listOf(1, 2, 3, 4, 5), Throw.entries.map { it.steps }); assertEquals(listOf(Throw.YUT, Throw.MO), Throw.entries.filter { it.again })
        val random = Random(1); val seen = IntArray(5); val times = 40000
        repeat(times) { val c = cast(random); assertEquals(4, c.flat.size); seen[c.shows.ordinal]++ }
        for (t in Throw.entries) assertEquals(t.word, t.chance, seen[t.ordinal] / times.toDouble(), .01)
    }

    @Test fun `a turn is throwing, then using every throw`() {
        val g = Game(); assertEquals(0, g.turn); assertEquals(1, g.casts); assertTrue(g.moves().isEmpty()); assertEquals(PIECES, g.waiting(0)); assertNull(g.winner)
        g.take(Throw.YUT); assertEquals(1, g.casts); assertTrue(g.moves().isEmpty())   // yut: once more before anything moves
        g.take(Throw.GAE); assertEquals(0, g.casts)
        // Of the four waiting pieces only the first is named, once for each throw in hand.
        val first = g.moves(); assertEquals(setOf(Throw.YUT, Throw.GAE), first.map { it.with }.toSet()); assertEquals(2, first.size); assertTrue(first.all { it.piece == 0 && it.from == WAIT })
        g.play(first.first { it.with == Throw.YUT }); assertEquals(4, g.at[0][0]); assertEquals(0, g.turn); assertEquals(listOf(Throw.GAE), g.hand.toList())
        val second = g.moves(); assertEquals(listOf(0, 1), second.map { it.piece }.sorted()); assertEquals(listOf(5, 6), second.first { it.piece == 0 }.way)
        g.play(second.first { it.piece == 1 }); assertEquals(2, g.at[0][1])
        // Nothing left to throw or to use: the other side's turn, with one throw to make.
        assertEquals(1, g.turn); assertEquals(1, g.casts); assertTrue(g.hand.isEmpty())
        // Two throws of the same kind are one choice, and both get used.
        g.take(Throw.MO); g.take(Throw.MO); g.take(Throw.DO); assertEquals(2, g.moves().size)
        g.play(g.moves().first { it.with == Throw.MO }); assertEquals(listOf(Throw.MO, Throw.DO), g.hand.toList()); assertEquals(5, g.at[1][0])
        assertThrows(IllegalStateException::class.java) { g.take(Throw.DO) }             // nothing to throw now
        assertThrows(IllegalStateException::class.java) { g.play(first[0]) }              // not a move of this moment
    }

    @Test fun `catching sends pieces back and gives one more throw`() {
        val g = Game("1;0;0;G;3.0.0.0;5.5.9.0")
        val done = g.play(g.moves().first { it.from == 3 })
        assertEquals(listOf(0), done.moved); assertEquals(listOf(0, 1), done.caught)
        assertEquals(listOf(WAIT, WAIT, 9, WAIT), g.at[1].toList()); assertEquals(5, g.at[0][0])
        assertEquals(0, g.turn); assertEquals(1, g.casts); assertTrue(g.moves().isEmpty())   // one more throw, however many were caught
        // Passing over a piece does nothing to it, and neither does standing beside it.
        val h = Game("1;1;0;L;0.4.0.0;2.0.0.0"); val passing = h.play(h.moves().first { it.from == 2 })
        assertTrue(passing.caught.isEmpty()); assertEquals(4, h.at[0][1]); assertEquals(5, h.at[1][0]); assertEquals(0, h.turn)
        // The starting corner is a place like any other for a piece that has come round to it.
        val k = Game("1;0;0;D;19.0.0.0;20.0.0.0"); assertEquals(listOf(0), k.play(k.moves().first { it.from == 19 }).caught); assertEquals(WAIT, k.at[1][0])
    }

    @Test fun `pieces standing together move together`() {
        val g = Game("1;0;0;DG;3.2.0.0;9.0.0.0")
        g.play(g.moves().first { it.from == 2 && it.with == Throw.DO }); assertEquals(listOf(3, 3, WAIT, WAIT), g.at[0].toList())
        // The two are now one choice; the waiting pieces another.
        assertEquals(listOf(0, 2), g.moves().map { it.piece }.sorted())
        val done = g.play(g.moves().first { it.from == 3 }); assertEquals(listOf(0, 1), done.moved); assertEquals(listOf(5, 5, WAIT, WAIT), g.at[0].toList()); assertEquals(1, g.turn)
        // Waiting pieces come on one at a time.
        val h = Game("1;0;0;D;0.0.0.0;9.0.0.0"); assertEquals(listOf(0), h.play(h.moves().single()).moved); assertEquals(listOf(1, WAIT, WAIT, WAIT), h.at[0].toList())
        // Three go out together.
        val k = Game("1;0;0;M;19.19.19.0;9.0.0.0"); k.play(k.moves().first { it.from == 19 }); assertEquals(3, k.out(0)); assertEquals(1, k.waiting(0)); assertNull(k.winner)
    }

    @Test fun `the game ends when four pieces are out`() {
        val g = Game("1;0;0;DGG;19.19.19.19;9.0.0.0")
        g.play(g.moves().first { it.with == Throw.DO }); assertEquals(List(PIECES) { HOME }, g.at[0].toList()); assertNull(g.winner)   // at the corner is not yet out
        g.play(g.moves().first()); assertEquals(0, g.winner); assertEquals(PIECES, g.out(0))
        // Over at once, with a throw still in hand: nothing more to do for either side.
        assertEquals(listOf(Throw.GAE), g.hand.toList()); assertTrue(g.moves().isEmpty()); assertThrows(IllegalStateException::class.java) { g.take(Throw.DO) }
        // A finished game is not one to come back to.
        assertEquals(Game().log, Game(g.log).log)
    }

    @Test fun `what is written down brings the same game back, and nonsense a new one`() {
        for (seed in 1..20) {
            val random = Random(seed); val g = Game(); var steps = 0
            while (g.winner == null) {
                if (g.casts > 0) g.take(cast(random).shows) else g.play(g.moves().random(random))
                if (g.winner == null) { val back = Game(g.log); assertEquals(g.log, back.log); assertEquals(g.moves(), back.moves()); assertEquals(g.turn, back.turn) }
                assertTrue(++steps < 20000)
            }
        }
        val fresh = Game().log; assertEquals("1;0;1;;0.0.0.0;0.0.0.0", fresh)
        for (nonsense in listOf(
            "", "nothing", "2;0;1;;0.0.0.0;0.0.0.0", "1;2;1;;0.0.0.0;0.0.0.0", "1;0;x;;0.0.0.0;0.0.0.0", "1;0;0;;0.0.0.0;0.0.0.0", "1;0;1;X;0.0.0.0;0.0.0.0",
            "1;0;1;;0.0.0;0.0.0.0", "1;0;1;;0.0.0.0.0;0.0.0.0", "1;0;1;;31.0.0.0;0.0.0.0", "1;0;1;;-1.0.0.0;0.0.0.0", "1;0;1;;5.0.0.0;5.0.0.0", "1;0;1;;30.30.30.30;0.0.0.0", "1;0;1;;0.0.0.0",
        )) assertEquals(nonsense, fresh, Game(nonsense).log)
        // Both sides may wait and be out at once: only the places of the board hold one side at a time.
        assertEquals("1;1;2;YM;30.0.7.7;30.0.20.23", Game("1;1;2;YM;30.0.7.7;30.0.20.23").log)
    }

    @Test fun `the computer plays by the rules, takes what is offered, and its games end`() {
        val random = Random(3)
        // It catches when it can.
        repeat(20) { val g = Game("1;1;0;G;5.0.0.0;3.0.0.0"); assertEquals(5, choose(g, random).to) }
        // It takes a piece out rather than bringing a new one on.
        repeat(20) { val g = Game("1;1;0;M;9.0.0.0;19.0.0.0"); assertEquals(OUT, choose(g, random).to) }
        // It would rather stand on the corner with the short way than one step past it.
        repeat(20) { val g = Game("1;1;0;GL;0.0.0.0;3.0.0.0"); val m = choose(g, random); assertEquals(3, m.from); assertEquals(Throw.GAE, m.with) }
        // It keeps away from where the other side's piece is most likely to land, when nothing else differs: two steps behind a piece is the worst place to be.
        repeat(20) { val g = Game("1;1;0;D;11.0.0.0;12.16.0.0"); assertFalse(choose(g, random).from == 12) }
        val wins = IntArray(2)
        for (seed in 1..80) {
            val dice = Random(seed); val g = Game(); var steps = 0
            while (g.winner == null) { if (g.casts > 0) g.take(cast(dice).shows) else g.play(choose(g, dice)); assertTrue(++steps < 3000) }
            wins[g.winner!!]++
        }
        assertTrue("both sides win some: ${wins.toList()}", wins.all { it >= 15 })
    }

    @Test fun `a full-screen ad comes after the first two games, and not again for a while`() {
        val b = Breaks(); assertFalse(b.due(0)); b.finished(); assertFalse(b.due(500)); b.finished(); assertTrue(b.due(500)); b.shown(500); b.finished()
        assertFalse(b.due(501)); assertFalse(b.due(649)); assertTrue(b.due(650))
    }

    @Test fun `a game can be gone on with once something was done in it, until it is over, and a new one or a wiped count is written down`() {
        var log = "?"; var score = Score(); val m = Match(keep = { l, s -> log = l; score = s }); assertFalse(m.under)
        m.game.take(Throw.DO); m.save(); assertTrue(m.under); assertEquals(m.game.log, log); assertTrue(Match(log).under)
        m.fresh(); assertFalse(m.under); assertEquals("", log)
        m.ended(true); m.ended(false); m.ended(true); assertEquals(Score(2, 1), score); assertTrue(score.any)
        m.game.take(Throw.GAE); m.wipe(); assertEquals(Score(), score); assertEquals("a game under way is kept", m.game.log, log)
        val last = Match("1;0;0;D;20.30.30.30;0.3.27.30"); assertTrue(last.under); last.game.play(last.game.moves().single()); assertEquals(0, last.game.winner); assertFalse("a game that is over cannot be gone on with", last.under)
    }
}
