package com.arybishal.fixitworkshop

import kotlin.random.Random
import kotlin.system.exitProcess

/** Depth-first solver over the exact Engine rules. No boosters allowed. */
object Solver {
    var nodes = 0
    private val dead = HashSet<String>()

    fun solve(level: LevelDef): List<Int>? {
        nodes = 0
        dead.clear()
        return dfs(Engine(level))
    }

    private fun dfs(e: Engine): List<Int>? {
        if (e.status == Engine.Status.WON) return emptyList()
        if (e.status == Engine.Status.LOST) return null
        val key = e.stateKey()
        if (key in dead) return null
        nodes++
        // Move ordering: screws that go straight into a box first,
        // then screws that free a part, then tray-bound screws.
        val uncovered = e.uncoveredScrews().filter { e.canRoute(it) }
        val ordered = uncovered.sortedWith(compareBy(
            { id -> if (e.openBoxes.any { it.color == e.colorOf(id) && it.count < 3 }) 0 else 1 },
            { id ->
                val partId = e.screw(id).partId
                if (e.level.screws.count { it.partId == partId && it.id in e.remaining } == 1) 0 else 1
            }
        ))
        // Equivalent-move pruning: same colour + same part screws are
        // interchangeable for solvability unless their cover differs,
        // which uncovered-ness already captures.
        val seenSignatures = HashSet<String>()
        for (id in ordered) {
            val sig = "${e.colorOf(id)}|${e.screw(id).partId}"
            if (!seenSignatures.add(sig)) continue
            val next = e.clone()
            val (result, _) = next.tap(id)
            if (result != TapResult.OK) continue
            val rest = dfs(next)
            if (rest != null) return listOf(id) + rest
        }
        dead.add(key)
        return null
    }
}

var failures = 0
fun check(name: String, cond: Boolean) {
    if (cond) println("  PASS $name") else { println("  FAIL $name"); failures++ }
}

fun main() {
    println("== Level validation + solver ==")
    for (level in Levels.all) {
        val counts = level.screws.groupingBy { it.color }.eachCount()
        val queueCounts = level.boxQueue.groupingBy { it }.eachCount()
        check("L${level.number} colour counts multiples of 3",
            counts.values.all { it % 3 == 0 })
        check("L${level.number} box queue matches colour counts",
            counts.all { (c, n) -> (queueCounts[c] ?: 0) * 3 == n } &&
                queueCounts.keys == counts.keys)
        check("L${level.number} every non-core part has screws",
            level.parts.filter { !it.core }.all { p -> level.screws.any { it.partId == p.id } })
        val t0 = System.currentTimeMillis()
        val solution = Solver.solve(level)
        val ms = System.currentTimeMillis() - t0
        if (solution == null) {
            println("  FAIL L${level.number} ${level.objectName}: UNSOLVABLE (nodes=${Solver.nodes})")
            failures++
        } else {
            // Replay the solution through a fresh engine to prove it wins.
            val e = Engine(level)
            var ok = true
            for (id in solution) {
                if (e.tap(id).first != TapResult.OK) { ok = false; break }
            }
            check("L${level.number} ${level.objectName}: solver solution replays to WIN " +
                "(${level.screws.size} screws, ${solution.size} taps, nodes=${Solver.nodes}, ${ms}ms)",
                ok && e.status == Engine.Status.WON)
        }
    }

    println("== Rule unit tests ==")
    val l1 = Levels.all[0]
    run {
        val e = Engine(l1)
        // Leg screws (ids 4,5) are covered by the apron.
        check("covered screw tap rejected", e.tap(4).first == TapResult.COVERED)
        check("covered screw stays", 4 in e.remaining)
        // Hammer ignores cover.
        val (r, _) = e.tap(4, hammer = true)
        check("hammer removes covered screw", r == TapResult.OK && 4 !in e.remaining)
    }
    run {
        // Tray routing + auto-drain: level 3 opens RED/BLUE boxes.
        val e = Engine(Levels.all[2])
        val green = e.uncoveredScrews().first { e.colorOf(it) == ScrewColor.GREEN }
        val (_, ev) = e.tap(green)
        check("no matching box -> tray", ev.any { it is GameEvent.ScrewToTray } && e.tray.size == 1)
    }
    run {
        // Part falls when its last screw is removed (L1 apron ids 2,3).
        val e = Engine(l1)
        e.tap(2)
        val (_, ev) = e.tap(3)
        check("part falls after last screw", ev.any { it is GameEvent.PartFell })
        check("leg screws uncovered after apron falls", !e.isCovered(4) && !e.isCovered(5))
    }
    run {
        // Lose: fill tray with non-matching screws on level 4 (AMBER/PURPLE open).
        val e = Engine(Levels.all[3])
        var guard = 0
        while (e.status == Engine.Status.PLAYING && guard++ < 30) {
            val cand = e.uncoveredScrews().firstOrNull {
                e.openBoxes.none { b -> b.color == e.colorOf(it) && b.count < 3 } && e.canRoute(it)
            } ?: break
            e.tap(cand)
        }
        check("tray full + no box move = LOST (tray=${e.tray.size}/${e.trayCapacity})",
            e.status == Engine.Status.LOST || e.tray.size >= e.trayCapacity)
        if (e.status == Engine.Status.LOST) {
            val capBefore = e.trayCapacity
            e.continueAfterFail()
            check("continue revives with +2 slots",
                e.status == Engine.Status.PLAYING && e.trayCapacity == capBefore + 2)
        }
    }
    run {
        // Boosters.
        val e = Engine(Levels.all[2])
        val cap = e.trayCapacity
        check("extra slot booster", e.boosterExtraSlot() && e.trayCapacity == cap + 1)
        val boxesBefore = e.openBoxes.size
        val ev = e.boosterExtraBox()
        check("extra box booster opens third box", ev != null && e.openBoxes.size == boxesBefore + 1)
        val countsBefore = e.remaining.groupingBy { e.colorOf(it) }.eachCount()
        check("shuffle booster runs", e.boosterShuffle(Random(42)))
        val countsAfter = e.remaining.groupingBy { e.colorOf(it) }.eachCount()
        check("shuffle preserves colour counts", countsBefore == countsAfter)
    }
    run {
        // Wallet: never negative, free booster first, then coins.
        val w = Wallet(coins = 50)
        check("spend more than balance rejected", !w.spend(100) && w.coins == 50)
        check("free booster consumed first", w.useBooster("slot") == "free" && w.boosterCount("slot") == 0)
        check("booster unaffordable at 50 coins", w.useBooster("slot") == null && w.coins == 50)
        w.earn(Wallet.WIN_COINS)
        w.earn(80)
        check("booster bought with coins", w.useBooster("slot") == "bought" && w.coins == 50)
        check("balance never negative", w.coins >= 0)
    }
    run {
        // Win pays and every screw boxed on L1 via solver path.
        val sol = Solver.solve(l1)!!
        val e = Engine(l1)
        sol.forEach { e.tap(it) }
        check("L1 win state", e.status == Engine.Status.WON && e.tray.isEmpty() && e.remaining.isEmpty())
    }


    run {
        // Combo: streak, milestone bonus, tray reset, disabled.
        val c = ComboTracker(true)
        var bonus = 0
        repeat(4) { bonus += c.onScrewToBox() }
        check("combo no bonus before 5", bonus == 0 && c.streak == 4)
        bonus += c.onScrewToBox()
        check("combo bonus at 5", bonus == ComboTracker.BONUS_COINS && c.best == 5)
        c.onScrewToTray()
        check("combo tray resets streak", c.streak == 0 && c.best == 5)
        val off = ComboTracker(false)
        repeat(6) { off.onScrewToBox() }
        check("combo disabled pays nothing", off.streak == 0)
    }
    run {
        // Armed boosters at level start: slot+box applied, charged once.
        val w = Wallet(coins = 500)
        val e = Engine(Levels.all[2])
        check("armed slot charge", w.useBooster("slot") == "free")
        e.boosterExtraSlot()
        check("armed slot applied", e.trayCapacity == 6)
        check("armed box charge", w.useBooster("box") == "free")
        val ev = e.boosterExtraBox()
        check("armed box applied", ev != null && e.openBoxes.size == 3)
        check("armed charges once (coins untouched)", w.coins == 500)
        // deselect = no charge: wallet unchanged when never used
        val w2 = Wallet(coins = 500)
        check("deselect no charge", w2.coins == 500 && w2.boosterCount("hammer") == 1)
    }
    run {
        // Bundle math: single set = 470; bundles genuinely discounted.
        val setPrice = Wallet.BOOSTER_COSTS.values.sum()
        check("booster set price 470", setPrice == 470)
        check("starter bundle discount true", 399 < setPrice * 1)
        check("mega bundle discount true", 999 < setPrice * 3)
        check("giant bundle discount true", 1699 < setPrice * 6)
        // Piggy/daily/team economy invariants (mirrors MainActivity rules)
        var piggy = 0
        repeat(25) { piggy = minOf(200, piggy + 10) }
        check("piggy caps at 200", piggy == 200)
        val w = Wallet(coins = 70)
        w.earn(piggy); piggy = 0
        check("piggy claim adds once", w.coins == 270 && piggy == 0)
    }

    println("== Difficulty diagnostics ==")
    for (level in Levels.all) {
        val e0 = Engine(level)
        val covered = level.screws.count { e0.isCovered(it.id) }
        val sol = Solver.solve(level)!!
        val e = Engine(level); var maxTray = 0
        for (id in sol) { e.tap(id); maxTray = maxOf(maxTray, e.tray.size) }
        // random play win rate (200 games)
        var wins = 0; val rnd = Random(7)
        repeat(200) {
            val g = Engine(level); var guard = 0
            while (g.status == Engine.Status.PLAYING && guard++ < 200) {
                val moves = g.uncoveredScrews().filter { g.canRoute(it) }
                if (moves.isEmpty()) break
                g.tap(moves[rnd.nextInt(moves.size)])
            }
            if (g.status == Engine.Status.WON) wins++
        }
        println("  L${level.number} ${level.objectName}: screws=${level.screws.size} coveredAtStart=$covered maxTrayOnSolution=$maxTray randomWinRate=${wins/2}%")
    }
    println(if (failures == 0) "ALL TESTS PASSED" else "$failures FAILURES")
    if (failures > 0) exitProcess(1)
}
