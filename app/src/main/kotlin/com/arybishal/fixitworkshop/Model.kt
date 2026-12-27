package com.arybishal.fixitworkshop

import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Screw colours. Each also carries a distinct symbol for colour-blind players. */
enum class ScrewColor(val label: String, val symbol: String, val rgb: Int) {
    RED("Red", "★", 0xE23B3B),
    BLUE("Blue", "●", 0x2E7DE0),
    GREEN("Green", "▲", 0x35B558),
    AMBER("Amber", "■", 0xF2A413),
    PURPLE("Purple", "◆", 0x8B4FD8),
    TEAL("Teal", "♥", 0x12B5A5)
}

/**
 * One 3D part of the object: a cuboid (centre x/y/z, size w/h/d, rotation
 * about Z in degrees). Core parts have no screws and stay in place; panel
 * parts fall away when all their screws are removed.
 * wornRgb / restoredRgb drive the restoration moment.
 */
data class PartDef(
    val id: Int,
    val name: String,
    val x: Float, val y: Float, val z: Float,
    val w: Float, val h: Float, val d: Float,
    val rotZ: Float = 0f,
    val wornRgb: Int,
    val restoredRgb: Int,
    val core: Boolean = false,
    val shape: Shape = Shape.BOX
) {
    enum class Shape { BOX, CYLINDER_Y, SPHERE }
    val frontZ: Float get() = z + d / 2f
}

data class ScrewDef(
    val id: Int,
    val partId: Int,
    val dx: Float, val dy: Float,
    val color: ScrewColor
)

data class LevelDef(
    val number: Int,
    val objectName: String,
    val parts: List<PartDef>,
    val screws: List<ScrewDef>,
    val boxQueue: List<ScrewColor>,
    val tutorial: String? = null
) {
    fun part(id: Int): PartDef = parts.first { it.id == id }

    /** World position of a screw head centre. */
    fun screwPos(s: ScrewDef): FloatArray {
        val p = part(s.partId)
        val r = Math.toRadians(p.rotZ.toDouble())
        val c = cos(r).toFloat(); val sn = sin(r).toFloat()
        return floatArrayOf(
            p.x + s.dx * c - s.dy * sn,
            p.y + s.dx * sn + s.dy * c,
            p.frontZ + 0.07f
        )
    }
}

data class OpenBox(val color: ScrewColor, var count: Int = 0)
data class TrayItem(val screwId: Int, val color: ScrewColor)

sealed class GameEvent {
    data class ScrewToBox(val screwId: Int, val color: ScrewColor, val boxIndex: Int) : GameEvent()
    data class ScrewToTray(val screwId: Int, val color: ScrewColor, val trayIndex: Int) : GameEvent()
    data class TrayToBox(val screwId: Int, val color: ScrewColor, val boxIndex: Int) : GameEvent()
    data class BoxCompleted(val boxIndex: Int, val color: ScrewColor, val nextColor: ScrewColor?) : GameEvent()
    data class PartFell(val partId: Int) : GameEvent()
    object Won : GameEvent()
    object Lost : GameEvent()
}

enum class TapResult { OK, COVERED, NO_ROOM, NOT_THERE, GAME_OVER }

/**
 * Pure game rules (no Android dependencies) so the solver and unit tests
 * can run the exact same code on the host.
 */
class Engine(val level: LevelDef) {
    val remaining = level.screws.map { it.id }.toMutableSet()
    val screwColors = level.screws.associate { it.id to it.color }.toMutableMap()
    val fallenParts = mutableSetOf<Int>()
    val openBoxes = mutableListOf<OpenBox>()
    var queueIndex = 0
        private set
    val tray = mutableListOf<TrayItem>()
    var trayCapacity = 5
    var status = Status.PLAYING
        private set
    var moves = 0
        private set

    enum class Status { PLAYING, WON, LOST }

    init {
        repeat(2) { openNextBox() }
    }

    private fun openNextBox(): ScrewColor? {
        if (queueIndex >= level.boxQueue.size) return null
        val c = level.boxQueue[queueIndex++]
        openBoxes.add(OpenBox(c))
        return c
    }

    fun screw(id: Int): ScrewDef = level.screws.first { it.id == id }
    fun colorOf(id: Int): ScrewColor = screwColors[id]!!

    /** A screw is covered if a still-present part in front of it overlaps it. */
    fun isCovered(screwId: Int): Boolean {
        val s = screw(screwId)
        val pos = level.screwPos(s)
        for (p in level.parts) {
            if (p.id == s.partId || p.id in fallenParts) continue
            if (p.frontZ <= pos[2] + 0.02f) continue
            // point in rotated rect (shrunk slightly so edge screws stay tappable)
            val r = Math.toRadians((-p.rotZ).toDouble())
            val c = cos(r).toFloat(); val sn = sin(r).toFloat()
            val lx = pos[0] - p.x; val ly = pos[1] - p.y
            val rx = lx * c - ly * sn
            val ry = lx * sn + ly * c
            if (kotlin.math.abs(rx) < p.w / 2f - 0.06f &&
                kotlin.math.abs(ry) < p.h / 2f - 0.06f) return true
        }
        return false
    }

    fun uncoveredScrews(): List<Int> = remaining.filter { !isCovered(it) }

    private fun matchingBox(color: ScrewColor): Int =
        openBoxes.indexOfFirst { it.color == color && it.count < 3 }

    /** Can this screw be routed right now (box or tray space)? */
    fun canRoute(screwId: Int): Boolean =
        matchingBox(colorOf(screwId)) >= 0 || tray.size < trayCapacity

    /**
     * Tap a screw. Hammer ignores cover. Returns result + animation events.
     */
    fun tap(screwId: Int, hammer: Boolean = false): Pair<TapResult, List<GameEvent>> {
        if (status != Status.PLAYING) return TapResult.GAME_OVER to emptyList()
        if (screwId !in remaining) return TapResult.NOT_THERE to emptyList()
        if (!hammer && isCovered(screwId)) return TapResult.COVERED to emptyList()
        val color = colorOf(screwId)
        val boxIdx = matchingBox(color)
        if (boxIdx < 0 && tray.size >= trayCapacity) return TapResult.NO_ROOM to emptyList()

        val events = mutableListOf<GameEvent>()
        remaining.remove(screwId)
        moves++
        if (boxIdx >= 0) {
            openBoxes[boxIdx].count++
            events.add(GameEvent.ScrewToBox(screwId, color, boxIdx))
            settleBoxes(events)
        } else {
            tray.add(TrayItem(screwId, color))
            events.add(GameEvent.ScrewToTray(screwId, color, tray.size - 1))
        }
        checkPartFalls(events)
        checkEnd(events)
        return TapResult.OK to events
    }

    /** Replace full boxes, drain tray into newly opened boxes, cascade. */
    private fun settleBoxes(events: MutableList<GameEvent>) {
        var changed = true
        while (changed) {
            changed = false
            // drain tray into any open box with room
            var i = 0
            while (i < tray.size) {
                val bi = matchingBox(tray[i].color)
                if (bi >= 0) {
                    val item = tray.removeAt(i)
                    openBoxes[bi].count++
                    events.add(GameEvent.TrayToBox(item.screwId, item.color, bi))
                    changed = true
                } else i++
            }
            // replace full boxes
            var bi = 0
            while (bi < openBoxes.size) {
                if (openBoxes[bi].count >= 3) {
                    val done = openBoxes.removeAt(bi)
                    var next: ScrewColor? = null
                    if (queueIndex < level.boxQueue.size) {
                        next = level.boxQueue[queueIndex++]
                        openBoxes.add(bi, OpenBox(next))
                    }
                    events.add(GameEvent.BoxCompleted(bi, done.color, next))
                    changed = true
                } else bi++
            }
        }
    }

    private fun checkPartFalls(events: MutableList<GameEvent>) {
        for (p in level.parts) {
            if (p.core || p.id in fallenParts) continue
            val screws = level.screws.filter { it.partId == p.id }
            if (screws.isNotEmpty() && screws.none { it.id in remaining }) {
                fallenParts.add(p.id)
                events.add(GameEvent.PartFell(p.id))
            }
        }
    }

    private fun checkEnd(events: MutableList<GameEvent>) {
        if (status != Status.PLAYING) return
        if (remaining.isEmpty() && tray.isEmpty()) {
            status = Status.WON
            events.add(GameEvent.Won)
            return
        }
        val anyMoveToBox = uncoveredScrews().any { matchingBox(colorOf(it)) >= 0 }
        val stuckNoScrews = remaining.isEmpty() && tray.isNotEmpty()
        if ((tray.size >= trayCapacity && !anyMoveToBox) || stuckNoScrews) {
            status = Status.LOST
            events.add(GameEvent.Lost)
        }
    }

    // ---- Boosters (inventory/coins handled by Wallet; these apply effects) ----

    fun boosterExtraSlot(): Boolean {
        if (status != Status.PLAYING) return false
        trayCapacity += 1
        return true
    }

    /** Opens the next queued box as an extra open box; drains tray. */
    fun boosterExtraBox(): List<GameEvent>? {
        if (status != Status.PLAYING) return null
        if (queueIndex >= level.boxQueue.size) return null
        val events = mutableListOf<GameEvent>()
        openNextBox()
        settleBoxes(events)
        checkEnd(events)
        return events
    }

    /** Shuffles colours of screws still on the object (counts preserved). */
    fun boosterShuffle(random: Random = Random.Default): Boolean {
        if (status != Status.PLAYING || remaining.size < 2) return false
        val ids = remaining.toList()
        val colors = ids.map { screwColors[it]!! }.shuffled(random)
        ids.forEachIndexed { i, id -> screwColors[id] = colors[i] }
        return true
    }

    /**
     * Continue after fail: +2 tray slots and the next queued box opens
     * (so a tray full of unmatched screws can drain). Once per attempt is
     * enforced by the caller.
     */
    fun continueAfterFail(): List<GameEvent> {
        val events = mutableListOf<GameEvent>()
        trayCapacity += 2
        if (queueIndex < level.boxQueue.size) openNextBox()
        status = Status.PLAYING
        settleBoxes(events)
        checkEnd(events)
        return events
    }

    /** Compact state key for the solver's dead-state memo. */
    fun stateKey(): String {
        val rem = remaining.sorted().joinToString(",")
        val trayCounts = ScrewColor.values().joinToString(",") { c ->
            tray.count { it.color == c }.toString()
        }
        val boxes = openBoxes.map { "${it.color.ordinal}:${it.count}" }.sorted().joinToString(",")
        return "$rem|$trayCounts|$boxes|$queueIndex|$trayCapacity"
    }

    fun clone(): Engine {
        val e = Engine(level)
        e.remaining.clear(); e.remaining.addAll(remaining)
        e.screwColors.clear(); e.screwColors.putAll(screwColors)
        e.fallenParts.clear(); e.fallenParts.addAll(fallenParts)
        e.openBoxes.clear(); openBoxes.forEach { e.openBoxes.add(OpenBox(it.color, it.count)) }
        e.queueIndex = queueIndex
        e.tray.clear(); e.tray.addAll(tray)
        e.trayCapacity = trayCapacity
        e.status = status
        e.moves = moves
        return e
    }
}

/** Coins + booster inventory. Balance can never go negative. */
class Wallet(
    var coins: Int = 50,
    val boosters: MutableMap<String, Int> = mutableMapOf(
        "slot" to 1, "box" to 1, "hammer" to 1, "shuffle" to 1
    )
) {
    companion object {
        val BOOSTER_COSTS = mapOf("slot" to 100, "box" to 150, "hammer" to 120, "shuffle" to 100)
        const val WIN_COINS = 20
        const val CONTINUE_COST = 50
    }

    fun earn(amount: Int) { if (amount > 0) coins += amount }

    /** Spend coins; false (and no change) if not enough. */
    fun spend(amount: Int): Boolean {
        if (amount < 0 || coins < amount) return false
        coins -= amount
        return true
    }

    /**
     * Use a booster: consumes a free one if available, otherwise buys and
     * uses it for coins. Returns "free", "bought" or null if unaffordable.
     */
    fun useBooster(kind: String): String? {
        val have = boosters[kind] ?: 0
        if (have > 0) {
            boosters[kind] = have - 1
            return "free"
        }
        val cost = BOOSTER_COSTS[kind] ?: return null
        if (!spend(cost)) return null
        return "bought"
    }

    fun boosterCount(kind: String): Int = boosters[kind] ?: 0
}

/**
 * Combo: consecutive screws sent straight into a box (not the tray) build
 * the counter; every 5th in a row pays a small coin bonus. A tray screw
 * resets the streak. Pure logic, host-tested.
 */
class ComboTracker(var enabled: Boolean = true) {
    var streak = 0
        private set
    var best = 0
        private set
    /** Returns bonus coins earned by this screw (0 normally, 5 at milestones). */
    fun onScrewToBox(): Int {
        if (!enabled) { streak = 0; return 0 }
        streak++
        if (streak > best) best = streak
        return if (streak % 5 == 0) BONUS_COINS else 0
    }
    fun onScrewToTray() { streak = 0 }
    fun reset() { streak = 0; best = 0 }
    companion object { const val BONUS_COINS = 5 }
}
