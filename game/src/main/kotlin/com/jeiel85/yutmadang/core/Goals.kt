package com.jeiel85.yutmadang.core

import kotlin.math.max
import kotlin.math.min

/** How a goal is counted: over all runs, anew in every run, or as the most there was at a time. */
enum class Sort { ALL, RUN, ONCE }

/** Things to try, the easy ones first. Later ones ask for what one would not do by oneself. */
enum class Goal(val sort: Sort, val need: Int, val pay: Int) {
    /** Throws of four or five. */ YUT_2(Sort.ALL, 2, 30), /** Horses that came home. */ HOME_2(Sort.ALL, 2, 30), /** Yards won. */ YARD_1(Sort.RUN, 1, 30),
    /** Houses built. */ BUILD_3(Sort.ALL, 3, 30), /** Payments in one walk. */ CHAIN_5(Sort.ONCE, 5, 40),
    YARD_2(Sort.RUN, 2, 40), /** Goblins. */ CATCH_2(Sort.ALL, 2, 40), /** Coins from one walk. */ WALK_40(Sort.ONCE, 40, 50),
    /** The rarest throw. */ MO_3(Sort.ALL, 3, 50), SCORE_300(Sort.RUN, 300, 50), /** Horses that came home together. */ PACK_2(Sort.ONCE, 2, 50),
    /** Throws again in a row. */ STREAK_2(Sort.ONCE, 2, 60), /** Corners cut. */ CUT_6(Sort.ALL, 6, 60), YARD_4(Sort.RUN, 4, 60),
    /** A house on a house. */ FLOOR_2(Sort.ONCE, 2, 60), HOME_15(Sort.ALL, 15, 70), /** Yards with something special about them. */ DAY_2(Sort.ALL, 2, 70), /** Kinds of houses on the board. */ KINDS_7(Sort.ONCE, 7, 70),
    WALK_100(Sort.ONCE, 100, 80), YARD_6(Sort.RUN, 6, 80), /** Luck. */ LUCK_10(Sort.RUN, 10, 80), PACK_3(Sort.ONCE, 3, 90),
    CHAIN_12(Sort.ONCE, 12, 90), /** Sets of sticks. */ STICKS_3(Sort.ONCE, 3, 90), FLOOR_3(Sort.ONCE, 3, 100), /** Throws left when a yard was won. */ REST_3(Sort.ONCE, 3, 100),
    YARD_8(Sort.RUN, 8, 120), SCORE_4000(Sort.RUN, 4000, 120), WALK_300(Sort.ONCE, 300, 150), YARD_11(Sort.RUN, 11, 180)
}

/** Three goals at a time. What is done stays in its place until the next run begins (or `turn`). It is written as one line: `1;done (0 or 1),…;the open ones (-1: none left);how far each is (-1: no more in this run)`. */
class Goals(line: String = "") {
    private val done = IntArray(Goal.entries.size)
    private val open = IntArray(OPEN) { it }
    private val count = IntArray(OPEN)
    /** Done since this was last looked at. */
    val fresh = ArrayDeque<Goal>()

    init {
        val p = line.split(";")
        fun numbers(s: String, n: Int, within: IntRange) = s.split(",").map { it.toIntOrNull() ?: -9 }.takeIf { it.size == n && it.all { v -> v in within } }
        if (p.size == 4 && p[0] == "1") {
            val d = numbers(p[1], done.size, 0..1); val o = numbers(p[2], OPEN, -1 until done.size); val c = numbers(p[3], OPEN, -1..Int.MAX_VALUE)
            // (All or nothing: a line that makes no sense is not half believed.)
            if (d != null && o != null && c != null && o.filter { it >= 0 }.let { it.toSet().size == it.size }) { d.forEachIndexed { i, v -> done[i] = v }; o.forEachIndexed { i, v -> open[i] = v }; 
                // (What is asked for may have been more when this was written: one that is still open is never further than just before its end.)
                c.forEachIndexed { i, v -> count[i] = if (o[i] >= 0 && d[o[i]] == 0) min(v, Goal.entries[o[i]].need - 1) else v }; if (o.any { it < 0 }) turn() }
        }
    }
    val line get() = "1;${done.joinToString(",")};${open.joinToString(",")};${count.joinToString(",")}"
    operator fun get(slot: Int): Goal? = open[slot].takeIf { it >= 0 }?.let { Goal.entries[it] }
    /** How far the one in this place is; -1: no more in this run. */
    fun far(slot: Int) = count[slot]
    fun has(g: Goal) = done[g.ordinal] == 1
    val finished get() = done.sum()
    val all get() = finished == done.size

    private fun set(g: Goal, to: (Int) -> Int) {
        val i = open.indexOf(g.ordinal); if (i < 0 || has(g) || count[i] < 0) return
        count[i] = to(count[i]).coerceAtMost(g.need); if (count[i] >= g.need) { done[g.ordinal] = 1; fresh += g }
    }
    fun add(g: Goal, n: Int = 1) = set(g) { it + n }
    fun top(g: Goal, n: Int) = set(g) { max(it, n) }
    /** It cannot be done in this run any more. */
    fun fail(g: Goal) { val i = open.indexOf(g.ordinal); if (i >= 0 && !has(g)) count[i] = -1 }
    /** A run begins. */
    fun begin() { turn(); for (i in open.indices) if (this[i]?.sort == Sort.RUN) count[i] = 0 }
    /** The next ones take the place of those that are done. Says which places changed. */
    fun turn(): List<Int> = open.indices.filter { i -> open[i] < 0 || done[open[i]] == 1 }.filter { i -> val was = open[i]; open[i] = done.indices.firstOrNull { done[it] == 0 && it !in open } ?: -1; count[i] = 0; open[i] != was }
    /** Lets one be, without its coins. */
    fun skip(slot: Int) { val g = this[slot] ?: return; done[g.ordinal] = 1; turn() }
    fun wipe() { done.fill(0); count.fill(0); for (i in open.indices) open[i] = i; fresh.clear() }
    companion object { const val OPEN = 3 }
}

/** Looks on while a run goes on, and counts what the goals ask for. */
class Watch(private val goals: Goals, private val run: Run) {
    private var again = 0
    fun see(e: Event) {
        when (e) {
            is Event.Thrown -> { if (e.toss.again) { goals.add(Goal.YUT_2); again++; goals.top(Goal.STREAK_2, again) } else again = 0; if (e.toss == Toss.MO) goals.add(Goal.MO_3) }
            is Event.Step -> if (Board.corner(e.from) && e.to in SHORT) goals.add(Goal.CUT_6)
            is Event.Paid -> { goals.top(Goal.CHAIN_5, e.chain); goals.top(Goal.CHAIN_12, e.chain) }
            is Event.Home -> { goals.add(Goal.HOME_2, e.horses); goals.add(Goal.HOME_15, e.horses); goals.top(Goal.PACK_2, e.horses); goals.top(Goal.PACK_3, e.horses); goals.top(Goal.LUCK_10, e.luck) }
            is Event.Caught -> goals.add(Goal.CATCH_2)
            is Event.Won -> { for (g in listOf(Goal.YARD_1, Goal.YARD_2, Goal.YARD_4, Goal.YARD_6, Goal.YARD_8, Goal.YARD_11)) goals.top(g, run.yard); goals.top(Goal.REST_3, e.rest); if (run.day != Day.PLAIN) goals.add(Goal.DAY_2) }
            else -> Unit
        }
    }
    /** Everything that was done has been shown: what the walk brought may be known now. */
    fun rest() { for (g in listOf(Goal.WALK_40, Goal.WALK_100, Goal.WALK_300)) goals.top(g, run.best); goals.top(Goal.SCORE_300, run.score); goals.top(Goal.SCORE_4000, run.score) }
    fun built() { goals.add(Goal.BUILD_3); val high = run.houses.indices.maxOf { if (run.houses[it] == null) 0 else run.floors[it] }; goals.top(Goal.FLOOR_2, high); goals.top(Goal.FLOOR_3, high); goals.top(Goal.KINDS_7, run.houses.filterNotNull().distinct().size) }
    private companion object { /** The first place after a corner that was cut. */ val SHORT = listOf(20, 25, 27) }
}
