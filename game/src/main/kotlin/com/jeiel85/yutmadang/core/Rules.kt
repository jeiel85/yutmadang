package com.jeiel85.yutmadang.core

/** Every number that decides how a run goes. */
object Rules {
    const val HORSES = 3
    /** So many throws in a yard; four or five flat sides (윷, 모) give another one. */
    const val THROWS = 6
    /** So many houses stand already when a run begins. */
    const val BEGIN = 3
    /** A walk over an empty place. */
    const val STEP = 1
    /** Home with so many horses at once: that is what stacking them is for. */
    fun home(n: Int) = when (n) { 1 -> 15; 2 -> 40; 3 -> 75; else -> 120 }
    /** Luck that a homecoming brings: one for a single horse, more for a stack. Each makes everything pay a tenth more, for the rest of the run. */
    fun luck(n: Int) = n * n
    const val LUCK = .1f
    const val CAUGHT = 8
    /** After so many payments in a row (until the sticks are thrown anew) each brings one more coin, after twice as many two more… */
    const val ROW = 5
    /** What has to be earned in a yard. */
    fun goal(yard: Int): Int { var g = 20.0; repeat(yard - 1) { g = g * 1.2 + 5 }; return (g / 5).toInt() * 5 }
    /** Goblins on the board: none at first, then more. */
    fun goblins(yard: Int) = when { yard < 2 -> 0; yard < 5 -> 1; yard < 9 -> 2; else -> 3 }
    const val OFFERS = 3
    /** A house on a house of its own kind makes it higher; each floor pays once more. */
    const val FLOORS = 3
    /** A stick falls on its round side a little more often than not. */
    const val FLAT = .56f
    /** A throw that is just right: so often a poor one is thrown again. */
    const val RIGHT = .55f
    const val MORE = 3
    /** From this yard on some are special. */
    const val DAYS = 4
    /** On a market day every house pays so much more. */
    const val MARKET = 3
    /** Under a full moon a stick falls on its round side more often. */
    const val MOON = .68f
    /** When goblins run about: so many more, each worth so many times as much. */
    const val IMPS = 2
    const val PRIZE = 4
    fun coins(yards: Int, score: Int, purse: Int) = ((yards * 8 + score / 45) * (1 + .2f * purse)).toInt()
}

/** What is special about a yard, from the fourth on: houses pay more on a market day, the sticks fall better under a full moon, goblins run about but are worth more. */
enum class Day { PLAIN, MARKET, MOON, GOBLINS }

/** What four sticks can say. */
enum class Toss(val steps: Int) { /** Off the mat: nothing. */ OUT(0), BACK(-1), DO(1), GAE(2), GEOL(3), YUT(4), MO(5); val again get() = this == YUT || this == MO }

/** What can be built on a place of the board. */
enum class House(/** Known once so many yards were won in one run. */ val from: Int = 0) {
    /** Pays well for whoever stops there. */ RICE,
    /** Pays everybody who walks by. */ TAFFY,
    /** Whoever stops there throws once more. */ INN,
    /** Whoever stops there goes on for two. */ WELL,
    /** Doubles what the rest of the walk brings. */ TOTEM,
    /** Pays more each time. */ SMITH,
    /** Pays for every horse of the stack once more. */ CLOTH,
    /** Pays a part of what was earned already. */ BARN(4),
    /** Carries on to the next ferry. */ FERRY(7),
    /** Pays for every kind of house on the board. */ SCHOOL(5),
    /** Throws out the goblins near it. */ RING,
    /** Pays for every flower bed there is, also those who walk by. */ FLOWER(3),
    /** Much or nothing. */ CAVE(8),
    /** Rings both houses beside it. */ BELL(6)
}

/** The board: 0 is where one starts and comes home; 1 to 19 go round the outside; 20, 21 and 23, 24 are the way across from the first corner, 25, 26 and 27, 28 the way home from the second; 22 is the middle. */
object Board {
    const val SIZE = 29
    const val HOME = 29
    const val WAITING = -1
    private val ACROSS = 5; private val DOWN = 10; const val MIDDLE = 22
    /** The next place. `first`: the walk begins here (only then a corner can be cut); `short`: it is to be cut. `from`: where one came from. */
    fun next(at: Int, first: Boolean, short: Boolean, from: Int): Int = when {
        at == WAITING -> 1
        at == ACROSS && first && short -> 20
        at == DOWN && first && short -> 25
        at == MIDDLE -> if (first) (if (short) 27 else 23) else if (from == 21) 23 else 27
        at == 19 || at == 28 -> HOME
        at == 24 -> 15
        at == 21 || at == 26 -> MIDDLE
        else -> at + 1
    }
    fun corner(at: Int) = at == ACROSS || at == DOWN || at == MIDDLE
    /** The places next to one, whichever way. */
    val beside: List<List<Int>> = List(SIZE) { p -> (0 until SIZE).filter { q -> q != p && (links(p).contains(q) || links(q).contains(p)) } }
    private fun links(p: Int): List<Int> = when (p) { 0 -> listOf(1); 5 -> listOf(6, 20); 10 -> listOf(11, 25); 22 -> listOf(23, 27); 19, 28 -> listOf(0); 24 -> listOf(15); 21, 26 -> listOf(22); else -> listOf(p + 1) }
    /** Where it lies: both from 0 (left, lower edge) to 1. */
    fun x(p: Int): Float = when (p) { in 0..5 -> 1f; in 6..10 -> 1 - (p - 5) / 5f; in 11..15 -> 0f; in 16..19 -> (p - 15) / 5f; 20 -> .83f; 21 -> .665f; 22 -> .5f; 23 -> .335f; 24 -> .17f; 25 -> .17f; 26 -> .335f; 27 -> .665f; 28 -> .83f; else -> 1f }
    fun y(p: Int): Float = when (p) { in 0..5 -> p / 5f; in 6..10 -> 1f; in 11..15 -> 1 - (p - 10) / 5f; in 16..19 -> 0f; 20 -> .83f; 21 -> .665f; 22 -> .5f; 23 -> .335f; 24 -> .17f; 25 -> .83f; 26 -> .665f; 27 -> .335f; 28 -> .17f; else -> 0f }
}
