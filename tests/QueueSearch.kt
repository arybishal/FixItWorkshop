package com.arybishal.fixitworkshop

import kotlin.random.Random

fun randomWinRate(level: LevelDef, games: Int = 150): Int {
    var wins = 0; val rnd = Random(11)
    repeat(games) {
        val g = Engine(level); var guard = 0
        while (g.status == Engine.Status.PLAYING && guard++ < 300) {
            val moves = g.uncoveredScrews().filter { g.canRoute(it) }
            if (moves.isEmpty()) break
            g.tap(moves[rnd.nextInt(moves.size)])
        }
        if (g.status == Engine.Status.WON) wins++
    }
    return wins * 100 / games
}

fun main() {
    // Target random-play win rate per level (humans plan, so this is a floor).
    val targets = mapOf(3 to 85, 5 to 80)
    for (level in Levels.all.filter { it.number in targets }) {
        val target = targets[level.number] ?: 70
        var best: Pair<List<ScrewColor>, Int>? = null
        val rnd = Random(level.number * 1000L)
        val tried = HashSet<List<ScrewColor>>()
        var attempts = 0
        while (attempts < 400) {
            attempts++
            val q = level.boxQueue.shuffled(rnd)
            if (!tried.add(q)) continue
            val variant = level.copy(boxQueue = q)
            if (Solver.solve(variant) == null) continue
            val rate = randomWinRate(variant)
            if (best == null || (if (rate > target) (rate-target)*3 else target-rate) < (if (best!!.second > target) (best!!.second-target)*3 else target-best!!.second)) {
                best = q to rate
                if (rate in target-5..target) break
            }
        }
        println("L${level.number} target=$target bestRate=${best?.second} queue=${best?.first} attempts=$attempts")
    }
}
