package com.jeiel85.yutmadang.core

/** What is bought with coins, for every run to come. */
enum class Gear(val most: Int, private val price: Int, private val dearer: Int) {
    /** One horse more. */ HORSE(1, 260, 0), /** One throw more in every yard. */ ARM(2, 180, 220), /** The sticks stay on the mat more often. */ MAT(3, 40, 40), /** Every step pays more. */ SHOES(2, 120, 160), /** More coins. */ PURSE(5, 60, 60);
    fun cost(level: Int) = price + dearer * level
}
/** The four sticks; each but the first brings a house that stands from the beginning. */
enum class Sticks(val price: Int, val house: House?) { BIRCH(0, null), PLUM(150, House.RICE), BAMBOO(260, House.TAFFY), DATE(380, House.SMITH), PINE(500, House.INN), LACQUER(700, House.TOTEM) }

/** What is kept between runs. It is written as one line: `2;best score;farthest yard;runs;coins;gear,…;sticks (0 or 1),…;those in use`. */
class Save(line: String = "") {
    var best = 0; private set
    var yards = 0; private set
    var runs = 0; private set
    var coins = 0; private set
    val gear = IntArray(Gear.entries.size)
    private val sets = IntArray(Sticks.entries.size) { if (it == 0) 1 else 0 }
    var sticks = Sticks.BIRCH; private set

    init {
        val p = line.split(";")
        fun numbers(s: String, n: Int, most: (Int) -> Int) = s.split(",").map { it.toIntOrNull() ?: -1 }.takeIf { it.size == n && it.withIndex().all { (i, v) -> v in 0..most(i) } }
        if (p.size == 8 && p[0] == "2") {
            val whole = p.subList(1, 5).map { it.toIntOrNull() ?: -1 }; val g = numbers(p[5], gear.size) { Gear.entries[it].most }; val b = numbers(p[6], sets.size) { 1 }; val u = p[7].toIntOrNull() ?: -1
            // (All or nothing: a line that makes no sense is not half believed.)
            if (whole.all { it >= 0 } && g != null && b != null && b[0] == 1 && u in b.indices && b[u] == 1) { best = whole[0]; yards = whole[1]; runs = whole[2]; coins = whole[3]; g.forEachIndexed { i, v -> gear[i] = v }; b.forEachIndexed { i, v -> sets[i] = v }; sticks = Sticks.entries[u] }
        }
    }
    operator fun get(g: Gear) = gear[g.ordinal]
    fun has(s: Sticks) = sets[s.ordinal] == 1
    val line get() = "2;$best;$yards;$runs;$coins;${gear.joinToString(",")};${sets.joinToString(",")};${sticks.ordinal}"

    fun buy(g: Gear): Boolean { val l = this[g]; if (l >= g.most || coins < g.cost(l)) return false; coins -= g.cost(l); gear[g.ordinal]++; return true }
    fun buy(s: Sticks): Boolean { if (has(s) || coins < s.price) return false; coins -= s.price; sets[s.ordinal] = 1; sticks = s; return true }
    fun use(s: Sticks) { if (has(s)) sticks = s }
    fun earn(n: Int) { coins = (coins + n).coerceAtMost(9_999_999) }
    /** A run is over. Says whether it brought more than any before. */
    fun note(score: Int, won: Int): Boolean { val more = runs > 0 && score > best; runs++; best = maxOf(best, score); yards = maxOf(yards, won); return more }
    fun wipe() { best = 0; yards = 0; runs = 0; coins = 0; gear.fill(0); sets.fill(0); sets[0] = 1; sticks = Sticks.BIRCH }
}
