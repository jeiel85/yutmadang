package com.jeiel85.yutmadang.core

import kotlin.random.Random

/** Plays by itself, to see how hard the yards are and whether thinking matters. `right`: how well it throws. */
enum class Bot(val right: Float) { /** Walks with any horse, builds anywhere. */ MASH(.2f), /** Takes what pays most now. */ CASUAL(.45f), /** Thinks of what comes next, and builds where it is often walked. */ SKILLED(.8f) }

/** How far a place is from home, in steps (the short way where it can be taken from here). */
private fun rest(at: Int): Float = when (at) { Board.WAITING -> 20f; Board.HOME -> 0f; 5 -> 11f; 10 -> 6f; Board.MIDDLE -> 3f; in 1..4 -> 20f - at; in 6..9 -> 20f - at; in 11..19 -> 20f - at; 20 -> 10f; 21 -> 9f; 23 -> 7f; 24 -> 6f; 25 -> 5f; 26 -> 4f; 27 -> 2f; 28 -> 1f; else -> 20f }
fun choose(bot: Bot, run: Run, rng: Random): Way {
    val all = run.ways(); if (bot == Bot.MASH) return all.random(rng)
    return all.maxBy { w ->
        var sum = 0f; val times = if (bot == Bot.SKILLED) 3 else 1
        repeat(times) { k -> val c = run.copy(w.hashCode() * 31 + k); c.go(w); var v = (c.earned - run.earned).toFloat(); if (bot == Bot.SKILLED) { v += (c.throws - run.throws) * 9f + (c.luck - run.luck) * run.goal * .06f; for (h in c.horses) { v -= rest(h) * .8f; if (h >= 0 && c.horses.count { it == h } > 1) v += 5f; if (h in 1..19 && c.goblins.any { g -> h - g in 1..2 }) v -= 7f; if (Board.corner(h)) v += 4f } }; if (c.phase == Phase.MOVE) v += c.ways().maxOf { w2 -> val d = c.copy(k); d.go(w2); (d.earned - c.earned).toFloat() }; sum += v }
        sum / times + if (bot == Bot.CASUAL) rng.nextFloat() * 6f else 0f
    }
}
/** What to build, and where. */
fun place(bot: Bot, run: Run, rng: Random): Pair<House, Int> {
    val empty = (1 until Board.SIZE).filter { run.houses[it] == null }.ifEmpty { (1 until Board.SIZE).toList() }; if (bot == Bot.MASH) return run.offers.random(rng) to empty.random(rng)
    if (bot == Bot.CASUAL) return run.offers.random(rng) to (empty.filter { it < 11 }.ifEmpty { empty }).random(rng)
    // (Often walked: the first places, and the way home from the second corner and the middle.)
    val often = listOf(3, 2, 4, 5, 1, 22, 10, 27, 28, 7, 8, 6, 9, 25, 26); val good = listOf(House.TAFFY, House.TOTEM, House.FLOWER, House.RICE, House.INN, House.SCHOOL, House.SMITH, House.WELL, House.BELL, House.CLOTH, House.BARN, House.RING, House.CAVE, House.FERRY)
    // (A floor more on a house that pays is as good as a new one, and it stands where it is walked.)
    for (h in listOf(House.TOTEM, House.TAFFY, House.FLOWER, House.RICE, House.SMITH, House.SCHOOL)) if (h in run.offers) often.firstOrNull { run.houses[it] == h && run.floors[it] < Rules.FLOORS }?.let { return h to it }
    val h = run.offers.minBy { good.indexOf(it) - if (it == House.FLOWER && run.houses.any { x -> x == House.FLOWER }) 5 else 0 }; return h to (often.firstOrNull { it in empty } ?: empty.random(rng))
}
class Played(val yards: Int, val score: Int, val throws: Int, val each: List<Float>, val best: Int, val chain: Int)
fun play(bot: Bot, seed: Int, most: Int = 30, built: (Run) -> Unit = {}, see: (Run, Event) -> Unit = { _, _ -> }): Played {
    val r = Run(seed); val rng = Random(seed + 7); val each = ArrayList<Float>(); var n = 0
    while (!r.lost && r.yard <= most) { check(n++ < 20_000) { "a yard without end: $bot $seed ${r.yard}" }
        when (r.phase) { Phase.THROW -> if (r.enough && bot != Bot.MASH && r.earned > r.goal * 1.2f) r.stop() else r.toss(bot.right); Phase.MOVE -> r.go(choose(bot, r, rng)); Phase.BUILD -> { r.events.toList().forEach { see(r, it) }; r.events.clear(); each += r.earned.toFloat() / r.goal; val (h, at) = place(bot, r, rng); r.build(h, at); built(r); r.next() }; Phase.LOST -> Unit }; r.events.toList().forEach { see(r, it) }; r.events.clear() }
    return Played(r.yard - 1, r.score, r.thrown, each, r.best, r.bestChain)
}

/** One who plays run after run and tries for the goals. `then` is told after each: the run, the goals and the minutes gone by. */
fun career(bot: Bot, seed: Int, runs: Int, then: (Int, Goals, Double) -> Unit) { val goals = Goals(); val save = Save(); var t = 0.0; repeat(runs) { t += one(bot, seed * 1009 + it, goals, save) / 60; goals.fresh.clear(); then(it, goals, t) } }
/** How many are done after each run, the minutes, and for how many runs each goal stood open. */
fun pace(runs: Int, who: Int = 5, bots: List<Pair<Bot, Int>> = listOf(Bot.MASH to runs, Bot.CASUAL to runs, Bot.SKILLED to runs / 4)) {
    for ((bot, many) in bots) {
        val done = Array(many) { IntArray(who) }; val min = DoubleArray(many); val open = IntArray(Goal.entries.size)
        (0 until who).toList().parallelStream().forEach { w -> val seen = IntArray(Goal.entries.size); career(bot, w + 1, many) { n, g, t -> done[n][w] = g.finished; synchronized(min) { min[n] += t / who }; for (i in 0 until Goals.OPEN) g[i]?.let { seen[it.ordinal]++ } }; synchronized(open) { seen.forEachIndexed { i, v -> open[i] += v } } }
        println("$bot, goals done after a run: " + done.indices.filter { it < 5 || it % 5 == 4 }.joinToString("  ") { "${it + 1}: ${done[it].sorted()[who / 2]} (%.0f min)".format(min[it]) }); println("   runs each stood open: " + Goal.entries.joinToString(" ") { "$it %.1f".format(open[it.ordinal].toFloat() / who) })
    }
}
/** One run of a bot that also tries for the goals; about how many seconds a person takes for it. */
private fun one(bot: Bot, seed: Int, goals: Goals, save: Save): Double { goals.begin(); goals.top(Goal.STICKS_3, 1 + save.runs / 6); var watch: Watch? = null; fun of(r: Run) = watch ?: Watch(goals, r).also { watch = it }
    val p = play(bot, seed, 14, built = { of(it).built() }) { r, e -> of(r).see(e); of(r).rest() }; save.note(p.score, p.yards); return p.throws * 6.5 + p.yards * 8 + 12 }

/** ./gradlew :game:balance -Pruns=20 */
fun main(args: Array<String>) {
    val runs = args.firstOrNull()?.toInt() ?: 20
    for (b in Bot.entries) { val p = (1..40).toList().parallelStream().map { play(b, it) }.toList(); println("$b: yards ${p.map { it.yards }.sorted()[20]}, score ${p.map { it.score }.sorted()[20]}, best walk ${p.map { it.best }.sorted()[20]}, chain ${p.map { it.chain }.sorted()[20]}, throws ${p.map { it.throws }.sorted()[20]}") }
    pace(runs, 3, listOf(Bot.MASH to runs, Bot.CASUAL to runs, Bot.SKILLED to runs / 4))
}
