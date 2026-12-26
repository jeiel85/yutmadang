package com.jeiel85.yutmadang.core

import kotlin.random.Random

/*
 * The board has 29 places. Those of the way round are numbered as a piece walks them, against the clock from the starting corner:
 * 1..4, the first corner 5, 6..9, the second corner 10, 11..14, the third corner 15, 16..19, and the starting corner again, HOME.
 * From the first corner a short way cuts across to the third: 21, 22, the middle (CENTRE), 24, 25.
 * From the second corner another cuts across to the starting corner: 26, 27, the middle, 28, 29.
 */
/** A piece that has not come onto the board yet. It stands at no place and cannot be caught. */
const val WAIT = 0
/** The starting corner, reached again after the way round. A piece standing here is still on the board; its next move takes it out. */
const val HOME = 20
const val CENTRE = 23
/** A piece that has gone all the way round and left the board. */
const val OUT = 30
/** How many pieces each side has. */
const val PIECES = 4
/** The places of the board, in no particular order. */
val PLACES = (1..19) + HOME + (21..29)

/** What four sticks can show. Yut and mo give another throw. */
enum class Throw(val steps: Int, val word: String, val again: Boolean, val chance: Double) {
    DO(1, "도", false, 4 * FLAT * BACK * BACK * BACK), GAE(2, "개", false, 6 * FLAT * FLAT * BACK * BACK), GEOL(3, "걸", false, 4 * FLAT * FLAT * FLAT * BACK),
    YUT(4, "윷", true, FLAT * FLAT * FLAT * FLAT), MO(5, "모", true, BACK * BACK * BACK * BACK),
}
/** How often a stick comes to lie flat side up: a little more often than not, as a half-round stick does. */
private const val FLAT = .6
private const val BACK = 1 - FLAT

/** How each throw is written down, in the order of [Throw]: gae and geol begin with the same letter, so geol takes its last. */
private const val LETTERS = "DGLYM"

/** Four sticks thrown: which of them lie flat side up, and what that is called. */
class Cast(val flat: List<Boolean>) {
    val shows = when (flat.count { it }) { 1 -> Throw.DO; 2 -> Throw.GAE; 3 -> Throw.GEOL; 4 -> Throw.YUT; else -> Throw.MO }
}
fun cast(random: Random) = Cast(List(4) { random.nextDouble() < FLAT })

/**
 * The places a piece passes when it moves `steps` from `from`, the last being where it comes to stand.
 * A piece that starts its move on the first or second corner takes the short way; one that only passes a corner keeps to the way round.
 * From the middle a piece that stands there turns towards the starting corner; one passing through goes straight on.
 * A piece has to move past the starting corner to leave the board: the way then ends in OUT, however many steps were left.
 */
fun way(from: Int, steps: Int): List<Int> {
    val path = ArrayList<Int>(steps); var at = from; var before = -1
    for (i in 0 until steps) {
        val to = when (at) {
            OUT -> break
            WAIT -> 1
            HOME -> OUT
            5 -> if (i == 0) 21 else 6
            10 -> if (i == 0) 26 else 11
            19, 29 -> HOME
            22, 27 -> CENTRE
            CENTRE -> if (i == 0 || before == 27) 28 else 24
            25 -> 15
            else -> at + 1
        }
        path += to; before = at; at = to
    }
    return path
}

/** How many steps a piece standing at a place still has to go to leave the board. */
fun far(place: Int) = if (place == OUT) 0 else way(place, 99).size

/** One move: a piece, the throw it uses, and the places it passes. Pieces of the same side standing with it go with it. */
data class Move(val piece: Int, val with: Throw, val from: Int, val way: List<Int>) { val to get() = way.last() }

/** What a move did: the pieces that moved, and the other side's pieces it caught and sent back to wait. */
class Done(val moved: List<Int>, val caught: List<Int>)

/**
 * A game between two sides, 0 and 1. A turn is: throw (again after yut or mo), then use every throw in hand, each on a piece of one's choice.
 * Landing on the other side's pieces catches them (they wait again) and gives one more throw. Landing on one's own, they go on together.
 * The side whose four pieces have all left the board wins.
 */
class Game(saved: String = "") {
    /** Where each piece is: `at[side][piece]`. */
    val at = Array(2) { IntArray(PIECES) }
    var turn = 0; private set
    /** The throws made and not yet used. */
    val hand = ArrayList<Throw>()
    /** How many throws the side in turn still has to make before it moves. */
    var casts = 1; private set

    init {
        // What was written down is taken only if it can be a game in play: every piece at a place, something left to do, nobody done yet.
        val parts = saved.split(";")
        if (parts.size == 6 && parts[0] == "1") {
            val side = parts[1].toIntOrNull(); val throws = parts[2].toIntOrNull(); val held = parts[3].map { c -> Throw.entries.getOrNull(LETTERS.indexOf(c)) }
            val where = parts.drop(4).map { p -> p.split(".").map { it.toIntOrNull() } }
            if (side in 0..1 && throws != null && throws in 0..9 && held.size <= 12 && null !in held && (throws > 0 || held.isNotEmpty()) &&
                where.all { w -> w.size == PIECES && w.all { it == WAIT || it == OUT || it in PLACES } && w.any { it != OUT } } &&
                PLACES.none { place -> place in where[0] && place in where[1] }
            ) {
                turn = side!!; casts = throws; hand += held.filterNotNull()
                for (s in 0..1) for (p in 0 until PIECES) at[s][p] = where[s][p]!!
            }
        }
    }

    /** The side that has won, if the game is over. */
    val winner: Int? get() = (0..1).firstOrNull { s -> at[s].all { it == OUT } }
    /** How many of a side's pieces wait, and how many have left the board. */
    fun waiting(side: Int) = at[side].count { it == WAIT }
    fun out(side: Int) = at[side].count { it == OUT }
    /** The pieces of a side standing at a place of the board. */
    fun standing(side: Int, place: Int) = at[side].indices.filter { at[side][it] == place }

    /** The side in turn throws. */
    fun take(shown: Throw) {
        check(winner == null && casts > 0)
        hand += shown; if (!shown.again) casts--
    }

    /**
     * What the side in turn may do now: nothing while it still has to throw. One move for every throw in hand and every piece that can use it;
     * of pieces standing together, and of those waiting, only the first is named, as the others would do the same.
     */
    fun moves(): List<Move> {
        if (winner != null || casts > 0) return emptyList()
        val mine = at[turn]; val leaders = mine.indices.filter { p -> mine[p] != OUT && mine.indexOfFirst { it == mine[p] } == p }
        return hand.distinct().flatMap { t -> leaders.map { p -> Move(p, t, mine[p], way(mine[p], t.steps)) } }
    }

    /** Makes a move that [moves] gave. The turn passes when nothing is left to throw or to use. */
    fun play(move: Move): Done {
        check(move in moves())
        val mine = at[turn]; val theirs = at[1 - turn]
        val moved = if (move.from == WAIT) listOf(move.piece) else standing(turn, move.from)
        for (p in moved) mine[p] = move.to
        val caught = if (move.to == OUT) emptyList() else standing(1 - turn, move.to)
        for (p in caught) theirs[p] = WAIT
        hand.remove(move.with)
        if (caught.isNotEmpty()) casts++
        if (winner == null && casts == 0 && hand.isEmpty()) { turn = 1 - turn; casts = 1 }
        return Done(moved, caught)
    }

    /** The game as it stands, to be written down. */
    val log get() = "1;$turn;$casts;${hand.joinToString("") { LETTERS[it.ordinal].toString() }};${at[0].joinToString(".")};${at[1].joinToString(".")}"
}

/**
 * The move the computer makes: the one that looks best a single move ahead. It counts what the move gains (catching, getting out, the way shortened,
 * joining pieces) against how likely the other side is to catch the moved pieces with its next throw.
 */
fun choose(game: Game, random: Random): Move {
    val side = game.turn; val theirs = game.at[1 - side]
    return game.moves().maxBy { move ->
        val together = if (move.from == WAIT) 1 else game.standing(side, move.from).size
        val joined = if (move.to == OUT) 0 else game.standing(side, move.to).size
        val caught = if (move.to == OUT) emptyList() else game.standing(1 - side, move.to)
        var worth = 3.0 * (far(move.from) - far(move.to)) * together
        if (move.to == OUT) worth += 40.0 * together
        // A caught piece loses the way it had gone, and the catcher throws again.
        worth += caught.sumOf { 60.0 + 3.0 * (far(WAIT) - far(move.to)) }
        if (joined > 0) worth += 12.0
        if (move.to != OUT) {
            // Every piece of the other side that one throw could bring here, counted once per place: those waiting to come on among them, and those this move catches, which wait from then on.
            val risk = theirs.filter { it != OUT }.map { if (it == move.to) WAIT else it }.distinct().sumOf { from -> Throw.entries.filter { way(from, it.steps).last() == move.to }.sumOf { it.chance } }.coerceAtMost(1.0)
            worth -= risk * (together + joined) * (25.0 + 3.0 * (far(WAIT) - far(move.to)))
        }
        worth + random.nextDouble() * .5
    }
}

/** What is kept between games: how many were won and how many lost. */
data class Score(val won: Int = 0, val lost: Int = 0) { val any get() = won + lost > 0 }
