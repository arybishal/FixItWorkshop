package com.arybishal.fixitworkshop

import com.arybishal.fixitworkshop.ScrewColor.*

/**
 * The 10 prototype levels. Objects are built from 3D cuboid/cylinder parts;
 * front panels overlap and cover screws on parts behind them. Every level
 * is verified solvable without boosters by the host solver (tests/).
 *
 * Screw colours are assigned round-robin from a pattern so counts per colour
 * are always multiples of 3 (boxes hold 3). The box queue order is part of
 * the puzzle design.
 */
object Levels {

    private class Builder {
        val parts = mutableListOf<PartDef>()
        val screws = mutableListOf<ScrewDef>()
        private var nextPart = 0
        private var nextScrew = 0
        private val colorIter: Iterator<ScrewColor>
        constructor(colors: List<ScrewColor>) { colorIter = colors.iterator() }

        fun part(
            name: String, x: Float, y: Float, z: Float,
            w: Float, h: Float, d: Float, rotZ: Float = 0f,
            worn: Int, restored: Int, core: Boolean = false,
            shape: PartDef.Shape = PartDef.Shape.BOX,
            screwOffsets: List<Pair<Float, Float>> = emptyList()
        ): Builder {
            val id = nextPart++
            parts.add(PartDef(id, name, x, y, z, w, h, d, rotZ, worn, restored, core, shape))
            for ((dx, dy) in screwOffsets) {
                screws.add(ScrewDef(nextScrew++, id, dx, dy, colorIter.next()))
            }
            return this
        }

        fun build(number: Int, objectName: String, queue: List<ScrewColor>,
                  tutorial: String? = null): LevelDef {
            check(!colorIter.hasNext()) { "unused colours in level $number" }
            return LevelDef(number, objectName, parts, screws, queue, tutorial)
        }
    }

    /** Round-robin colour assignment: e.g. counts R6 B3 G3 -> R B G R B G R R R */
    private fun assign(vararg counts: Pair<ScrewColor, Int>): List<ScrewColor> {
        val left = counts.map { it.first to it.second }.toMutableList()
        val out = mutableListOf<ScrewColor>()
        var i = 0
        while (left.any { it.second > 0 }) {
            val (c, n) = left[i % left.size]
            if (n > 0) { out.add(c); left[i % left.size] = c to n - 1 }
            i++
        }
        return out
    }

    // Worn -> restored palettes
    private const val WOOD_W = 0x8A6F52; private const val WOOD_R = 0xC98A4B
    private const val WOOD2_W = 0x77603F; private const val WOOD2_R = 0xA96F35
    private const val RED_W = 0x9A5A52; private const val RED_R = 0xD64541
    private const val TEAL_W = 0x5F7A76; private const val TEAL_R = 0x1FA8A0
    private const val CREAM_W = 0xB8AC93; private const val CREAM_R = 0xF3E5C3
    private const val METAL_W = 0x7C7F82; private const val METAL_R = 0xC9CED6
    private const val BLUE_W = 0x5D6E85; private const val BLUE_R = 0x3E7CB1
    private const val GREEN_W = 0x68785C; private const val GREEN_R = 0x4E9B47
    private const val DARK_W = 0x4C443C; private const val DARK_R = 0x6B4F35

    private fun stool(number: Int, colors: List<ScrewColor>, queue: List<ScrewColor>,
                      full: Boolean, tutorial: String? = null): LevelDef {
        val b = Builder(colors)
        // seat (2 screws)
        b.part("Seat", 0f, 1.55f, 0.25f, 3.2f, 0.45f, 0.5f, worn = WOOD_W, restored = WOOD_R,
            screwOffsets = listOf(-1.3f to 0f, 1.3f to 0f))
        // apron (2) - covers leg-top screws
        b.part("Apron", 0f, 1.05f, 0.55f, 2.7f, 0.7f, 0.24f, worn = WOOD2_W, restored = WOOD2_R,
            screwOffsets = listOf(-0.72f to 0f, 0.72f to 0f))
        if (full) {
            // legs (3 each: top covered by apron, middle, low covered by crossbar)
            for (sx in listOf(-1.25f, 1.25f)) {
                b.part("Leg", sx, -0.35f, 0.1f, 0.52f, 2.8f, 0.4f, worn = WOOD_W, restored = WOOD_R,
                    screwOffsets = listOf(0f to 1.15f, 0f to 0.1f, 0f to -0.7f))
            }
            // crossbar (2) - covers leg-low screws at y=-1.05
            b.part("Crossbar", 0f, -1.05f, 0.55f, 2.6f, 0.5f, 0.24f, worn = WOOD2_W, restored = WOOD2_R,
                screwOffsets = listOf(-0.7f to 0f, 0.7f to 0f))
        } else {
            for (sx in listOf(-1.25f, 1.25f)) {
                b.part("Leg", sx, -0.35f, 0.1f, 0.52f, 2.8f, 0.4f, worn = WOOD_W, restored = WOOD_R,
                    screwOffsets = listOf(0f to 1.15f))
            }
        }
        return b.build(number, "Wooden Stool", queue, tutorial)
    }

    private fun radio(number: Int, colors: List<ScrewColor>, queue: List<ScrewColor>,
                      withTrim: Boolean, tutorial: String? = null): LevelDef {
        val b = Builder(colors)
        b.part("Body", 0f, 0.05f, -0.15f, 3.35f, 2.35f, 0.7f, worn = TEAL_W, restored = TEAL_R, core = true)
        // inner grille (2, covered by speaker panel)
        b.part("Inner grille", -0.88f, 0.05f, 0.28f, 1.2f, 1.7f, 0.18f, worn = DARK_W, restored = DARK_R,
            screwOffsets = listOf(0f to 0.42f, 0f to -0.42f))
        // speaker panel (3)
        b.part("Speaker panel", -0.88f, 0.05f, 0.55f, 1.4f, 1.9f, 0.22f, worn = CREAM_W, restored = CREAM_R,
            screwOffsets = listOf(-0.48f to 0.72f, 0.48f to 0.72f, 0f to -0.72f))
        // dial panel (2)
        b.part("Dial panel", 0.88f, 0.68f, 0.42f, 1.4f, 0.95f, 0.22f, worn = CREAM_W, restored = CREAM_R,
            screwOffsets = listOf(-0.42f to 0.3f, 0.42f to 0.3f))
        // knob panel (2)
        b.part("Knob panel", 0.88f, -0.5f, 0.42f, 1.4f, 0.95f, 0.22f, worn = WOOD_W, restored = WOOD_R,
            screwOffsets = listOf(-0.48f to 0f, 0.48f to 0f))
        // handle (2)
        b.part("Handle", 0f, 1.62f, 0.3f, 2.1f, 0.34f, 0.34f, worn = WOOD2_W, restored = WOOD2_R,
            screwOffsets = listOf(-0.8f to 0f, 0.8f to 0f))
        b.part("Handle post", -0.85f, 1.36f, 0.25f, 0.3f, 0.4f, 0.3f, worn = WOOD2_W, restored = WOOD2_R, core = true)
        b.part("Handle post", 0.85f, 1.36f, 0.25f, 0.3f, 0.4f, 0.3f, worn = WOOD2_W, restored = WOOD2_R, core = true)
        // antenna (1 or 2)
        if (withTrim) {
            // top trim (2) - covers dial screws
            b.part("Top trim", 0f, 1.12f, 0.62f, 3.35f, 0.5f, 0.2f, worn = RED_W, restored = RED_R,
                screwOffsets = listOf(-1.52f to 0f, 1.52f to 0f))
            b.part("Antenna", 1.25f, 2.0f, 0.1f, 1.8f, 0.15f, 0.15f, rotZ = 32f,
                worn = METAL_W, restored = METAL_R,
                screwOffsets = listOf(-0.15f to 0f, 0.7f to 0f))
        } else {
            b.part("Antenna", 1.25f, 2.0f, 0.1f, 1.8f, 0.15f, 0.15f, rotZ = 32f,
                worn = METAL_W, restored = METAL_R,
                screwOffsets = listOf(0.6f to 0f))
        }
        return b.build(number, "Retro Radio", queue, tutorial)
    }

    private fun lamp(number: Int, colors: List<ScrewColor>, queue: List<ScrewColor>): LevelDef {
        val b = Builder(colors)
        b.part("Bulb", 0f, 1.05f, 0.05f, 0.62f, 0.62f, 0.62f, worn = 0xA99F83, restored = 0xFFE9A3,
            core = true, shape = PartDef.Shape.SPHERE)
        b.part("Stem", 0f, -0.55f, -0.05f, 0.34f, 2.3f, 0.34f, worn = METAL_W, restored = METAL_R,
            core = true, shape = PartDef.Shape.CYLINDER_Y)
        // shade side panels (2 each; inner screw covered by centre shade)
        b.part("Shade left", -1.02f, 1.32f, 0.3f, 1.35f, 1.25f, 0.2f, rotZ = 16f,
            worn = AMBER_W, restored = AMBER_R,
            screwOffsets = listOf(-0.4f to 0.35f, 0.42f to -0.3f))
        b.part("Shade right", 1.02f, 1.32f, 0.3f, 1.35f, 1.25f, 0.2f, rotZ = -16f,
            worn = AMBER_W, restored = AMBER_R,
            screwOffsets = listOf(0.4f to 0.35f, -0.42f to -0.3f))
        // shade centre (2)
        b.part("Shade centre", 0f, 1.42f, 0.58f, 1.45f, 1.3f, 0.22f, worn = AMBER2_W, restored = AMBER2_R,
            screwOffsets = listOf(-0.45f to 0.4f, 0.45f to 0.4f))
        // collar (2) - covers stem panel top screw
        b.part("Collar", 0f, 0.48f, 0.45f, 1.15f, 0.5f, 0.24f, worn = RED_W, restored = RED_R,
            screwOffsets = listOf(-0.38f to 0f, 0.38f to 0f))
        // stem panel (2: top covered by collar, bottom covered by base panel)
        b.part("Stem panel", 0f, -0.55f, 0.22f, 0.72f, 2.0f, 0.2f, worn = TEAL_W, restored = TEAL_R,
            screwOffsets = listOf(0f to 0.95f, 0f to -0.95f))
        // base panel (2)
        b.part("Base", 0f, -1.62f, 0.4f, 2.3f, 0.55f, 0.7f, worn = RED_W, restored = RED_R,
            screwOffsets = listOf(-0.8f to 0f, 0.8f to 0f))
        return b.build(number, "Desk Lamp", queue)
    }

    private const val AMBER_W = 0xA98A5A; private const val AMBER_R = 0xF5B83D
    private const val AMBER2_W = 0x96794C; private const val AMBER2_R = 0xE89B25

    private fun toolbox(number: Int, colors: List<ScrewColor>, queue: List<ScrewColor>,
                        big: Boolean): LevelDef {
        val b = Builder(colors)
        b.part("Body", 0f, -0.55f, -0.15f, 3.35f, 1.9f, 0.8f, worn = RED_W, restored = RED_R, core = true)
        // body screws under latches (2, covered)
        b.part("Latch plate", -1.1f, 0.28f, 0.3f, 0.62f, 0.85f, 0.18f, worn = METAL_W, restored = METAL_R,
            screwOffsets = listOf(0f to 0f))
        b.part("Latch plate", 1.1f, 0.28f, 0.3f, 0.62f, 0.85f, 0.18f, worn = METAL_W, restored = METAL_R,
            screwOffsets = listOf(0f to 0f))
        // lid (3)
        b.part("Lid", 0f, 0.72f, 0.42f, 3.45f, 0.72f, 0.85f, worn = RED2_W, restored = RED2_R,
            screwOffsets = listOf(-1.48f to 0f, 0f to 0f, 1.48f to 0f))
        // latches (2 each, front) - cover latch-plate screws
        for (sx in listOf(-1.1f, 1.1f)) {
            b.part("Latch", sx, 0.28f, 0.62f, 0.55f, 0.95f, 0.2f, worn = DARK_W, restored = METAL_R,
                screwOffsets = listOf(0f to 0.34f, 0f to -0.34f))
        }
        // front pocket (3)
        b.part("Front pocket", 0f, -0.95f, 0.48f, 2.2f, 0.95f, 0.24f, worn = RED2_W, restored = RED2_R,
            screwOffsets = listOf(-0.85f to 0.28f, 0.85f to 0.28f, 0f to -0.28f))
        // handle (2)
        b.part("Handle", 0f, 1.5f, 0.3f, 1.9f, 0.34f, 0.34f, worn = DARK_W, restored = DARK_R,
            screwOffsets = listOf(-0.7f to 0f, 0.7f to 0f))
        b.part("Handle post", -0.75f, 1.24f, 0.25f, 0.28f, 0.35f, 0.3f, worn = DARK_W, restored = DARK_R, core = true)
        b.part("Handle post", 0.75f, 1.24f, 0.25f, 0.28f, 0.35f, 0.3f, worn = DARK_W, restored = DARK_R, core = true)
        if (big) {
            // side panels (3 each) + base trim (2)... total +8 -> handled by caller counts
            b.part("Side panel", -1.45f, -0.55f, 0.45f, 0.55f, 1.7f, 0.2f, worn = METAL_W, restored = METAL_R,
                screwOffsets = listOf(0f to 0.6f, 0f to 0f, 0f to -0.6f))
            b.part("Side panel", 1.45f, -0.55f, 0.45f, 0.55f, 1.7f, 0.2f, worn = METAL_W, restored = METAL_R,
                screwOffsets = listOf(0f to 0.6f, 0f to 0f, 0f to -0.6f))
            b.part("Base trim", 0f, -1.62f, 0.45f, 3.35f, 0.42f, 0.3f, worn = DARK_W, restored = DARK_R,
                screwOffsets = listOf(0f to 0f))
        } else {
            // base trim (1)
            b.part("Base trim", 0f, -1.62f, 0.45f, 3.35f, 0.42f, 0.3f, worn = DARK_W, restored = DARK_R,
                screwOffsets = listOf(0f to 0f))
        }
        return b.build(number, "Red Toolbox", queue)
    }

    private const val RED2_W = 0x8A4A44; private const val RED2_R = 0xC0392B

    private fun chair(number: Int, colors: List<ScrewColor>, queue: List<ScrewColor>): LevelDef {
        val b = Builder(colors)
        // back posts (core)
        for (sx in listOf(-1.3f, 1.3f)) {
            b.part("Back post", sx, 1.15f, 0.0f, 0.42f, 2.1f, 0.4f, worn = WOOD_W, restored = WOOD_R, core = true)
        }
        // back slats (3 each)
        b.part("Top slat", 0f, 1.95f, 0.42f, 3.0f, 0.55f, 0.24f, worn = WOOD2_W, restored = WOOD2_R,
            screwOffsets = listOf(-1.25f to 0f, 0f to 0f, 1.25f to 0f))
        b.part("Mid slat", 0f, 1.2f, 0.42f, 3.0f, 0.55f, 0.24f, worn = WOOD_W, restored = WOOD_R,
            screwOffsets = listOf(-1.25f to 0f, 0f to 0f, 1.25f to 0f))
        // seat (3)
        b.part("Seat", 0f, 0.28f, 0.3f, 3.25f, 0.45f, 0.65f, worn = GREEN_W, restored = GREEN_R,
            screwOffsets = listOf(-1.35f to 0f, 0f to 0f, 1.35f to 0f))
        // apron (3) - covers leg-top screws
        b.part("Apron", 0f, -0.18f, 0.55f, 2.85f, 0.55f, 0.24f, worn = WOOD2_W, restored = WOOD2_R,
            screwOffsets = listOf(-0.72f to 0f, 0f to 0f, 0.72f to 0f))
        // legs (2 each: top covered by apron, low covered by crossbar)
        for (sx in listOf(-1.3f, 1.3f)) {
            b.part("Leg", sx, -1.05f, 0.08f, 0.48f, 1.85f, 0.4f, worn = WOOD_W, restored = WOOD_R,
                screwOffsets = listOf(0f to 0.82f, 0f to -0.35f))
        }
        // crossbar (2)
        b.part("Crossbar", 0f, -1.4f, 0.5f, 2.75f, 0.45f, 0.24f, worn = WOOD2_W, restored = WOOD2_R,
            screwOffsets = listOf(-0.75f to 0f, 0.75f to 0f))
        return b.build(number, "Garden Chair", queue)
    }

    private fun clock(number: Int, colors: List<ScrewColor>, queue: List<ScrewColor>): LevelDef {
        val b = Builder(colors)
        b.part("Case", 0f, 0.0f, -0.15f, 2.7f, 4.1f, 0.65f, worn = WOOD2_W, restored = WOOD2_R, core = true)
        // inner dial (2, covered by face panel)
        b.part("Inner dial", 0f, 0.95f, 0.28f, 1.7f, 1.7f, 0.18f, worn = DARK_W, restored = DARK_R,
            screwOffsets = listOf(0f to 0.55f, 0f to -0.55f))
        // crest (3)
        b.part("Crest", 0f, 2.12f, 0.4f, 2.9f, 0.5f, 0.3f, worn = WOOD_W, restored = WOOD_R,
            screwOffsets = listOf(-1.15f to 0f, 0f to 0f, 1.15f to 0f))
        // face panel (4)
        b.part("Face panel", 0f, 0.95f, 0.55f, 2.15f, 2.0f, 0.24f, worn = CREAM_W, restored = CREAM_R,
            screwOffsets = listOf(-0.82f to 0.75f, 0.82f to 0.75f, -0.82f to -0.75f, 0.82f to -0.75f))
        // side trims (2 each)
        for (sx in listOf(-1.22f, 1.22f)) {
            b.part("Side trim", sx, -0.85f, 0.45f, 0.42f, 1.9f, 0.22f, worn = WOOD_W, restored = WOOD_R,
                screwOffsets = listOf(0f to 0.65f, 0f to -0.65f))
        }
        // pendulum panel (3)
        b.part("Pendulum panel", 0f, -0.95f, 0.5f, 1.5f, 1.75f, 0.22f, worn = BLUE_W, restored = BLUE_R,
            screwOffsets = listOf(-0.5f to 0.62f, 0.5f to 0.62f, 0f to -0.62f))
        // base (2)
        b.part("Base", 0f, -2.08f, 0.4f, 2.95f, 0.48f, 0.5f, worn = WOOD_W, restored = WOOD_R,
            screwOffsets = listOf(-1.1f to 0f, 1.1f to 0f))
        return b.build(number, "Wall Clock", queue)
    }

    private fun workbench(number: Int, colors: List<ScrewColor>, queue: List<ScrewColor>): LevelDef {
        val b = Builder(colors)
        b.part("Cabinet", 0f, -0.45f, -0.2f, 3.35f, 2.0f, 0.7f, worn = BLUE_W, restored = BLUE_R, core = true)
        // bench top (3)
        b.part("Bench top", 0f, 1.15f, 0.35f, 3.6f, 0.5f, 0.9f, worn = WOOD_W, restored = WOOD_R,
            screwOffsets = listOf(-1.45f to 0f, 0f to 0f, 1.45f to 0f))
        // tool panel (3) above bench
        b.part("Tool panel", 0f, 1.95f, 0.25f, 3.1f, 0.95f, 0.24f, worn = GREEN_W, restored = GREEN_R,
            screwOffsets = listOf(-1.25f to 0.22f, 0f to -0.22f, 1.25f to 0.22f))
        // drawers (3 each)
        b.part("Drawer left", -0.88f, 0.35f, 0.5f, 1.5f, 0.85f, 0.26f, worn = TEAL_W, restored = TEAL_R,
            screwOffsets = listOf(-0.55f to 0.22f, 0.55f to 0.22f, 0f to -0.22f))
        b.part("Drawer right", 0.88f, 0.35f, 0.5f, 1.5f, 0.85f, 0.26f, worn = TEAL_W, restored = TEAL_R,
            screwOffsets = listOf(-0.55f to 0.22f, 0.55f to 0.22f, 0f to -0.22f))
        // cabinet doors (3 each)
        b.part("Door left", -0.88f, -0.85f, 0.45f, 1.5f, 1.35f, 0.24f, worn = BLUE2_W, restored = BLUE2_R,
            screwOffsets = listOf(-0.55f to 0.45f, 0.55f to 0.45f, 0f to -0.45f))
        b.part("Door right", 0.88f, -0.85f, 0.45f, 1.5f, 1.35f, 0.24f, worn = BLUE2_W, restored = BLUE2_R,
            screwOffsets = listOf(-0.55f to 0.45f, 0.55f to 0.45f, 0f to -0.45f))
        // apron (3) - covers leg tops... legs below cabinet
        b.part("Apron", 0f, -1.62f, 0.55f, 3.1f, 0.5f, 0.24f, worn = WOOD2_W, restored = WOOD2_R,
            screwOffsets = listOf(-0.8f to 0f, 0f to 0f, 0.8f to 0f))
        // legs (2 each: top covered by apron, bottom free)
        for (sx in listOf(-1.4f, 1.4f)) {
            b.part("Leg", sx, -1.95f, 0.1f, 0.45f, 0.95f, 0.4f, worn = WOOD_W, restored = WOOD_R,
                screwOffsets = listOf(0f to 0.33f, 0f to -0.3f))
        }
        // shelf panel (2)
        b.part("Shelf panel", 0f, -2.18f, 0.5f, 2.4f, 0.4f, 0.24f, worn = WOOD2_W, restored = WOOD2_R,
            screwOffsets = listOf(-0.85f to 0f, 0.85f to 0f))
        return b.build(number, "Grand Workbench", queue)
    }

    private const val BLUE2_W = 0x4E5E73; private const val BLUE2_R = 0x2F6690

    val all: List<LevelDef> = listOf(
        // 1: 6 screws, 2 colours. Apron covers leg screws.
        stool(1, listOf(BLUE, BLUE, RED, RED, RED, BLUE),
            queue = listOf(RED, BLUE), full = false,
            tutorial = "Tap a glowing screw to unscrew it."),
        // 2: 12 screws, 3 colours, full stool with crossbar.
        stool(2, assign(RED to 6, BLUE to 3, GREEN to 3),
            queue = listOf(RED, BLUE, GREEN, RED), full = true,
            tutorial = "Screws fly to the matching colour box. Others wait in the tray."),
        // 3: radio 12, 4 colours - tray pressure begins.
        radio(3, assign(RED to 3, BLUE to 3, GREEN to 3, AMBER to 3),
            queue = listOf(RED, BLUE, GREEN, AMBER), withTrim = false,
            tutorial = "Covered screws cannot move. Remove the panel in front first."),
        // 4: lamp 12
        lamp(4, assign(AMBER to 3, PURPLE to 3, TEAL to 3, RED to 3),
            queue = listOf(PURPLE, RED, AMBER, TEAL)),
        // 5: toolbox 15
        toolbox(5, assign(RED to 6, BLUE to 3, GREEN to 3, AMBER to 3),
            queue = listOf(RED, BLUE, GREEN, AMBER, RED), big = false),
        // 6: chair 18
        chair(6, assign(GREEN to 6, AMBER to 3, PURPLE to 3, TEAL to 3, RED to 3),
            queue = listOf(AMBER, PURPLE, RED, TEAL, GREEN, GREEN)),
        // 7: clock 18
        clock(7, assign(BLUE to 6, RED to 3, AMBER to 3, PURPLE to 3, TEAL to 3),
            queue = listOf(RED, BLUE, TEAL, BLUE, PURPLE, AMBER)),
        // 8: radio with trim 15... speaker3+inner2+dial2+knob2+handle2+trim2+antenna2 = 15
        radio(8, assign(TEAL to 6, RED to 3, AMBER to 3, PURPLE to 3),
            queue = listOf(TEAL, TEAL, RED, PURPLE, AMBER), withTrim = true),
        // 9: big toolbox 23? latchplates2+lid3+latches4+pocket3+handle2+side6+trim2 = 22 -> fix below
        toolbox(9, assign(RED to 6, BLUE to 6, GREEN to 3, PURPLE to 3, TEAL to 3),
            queue = listOf(BLUE, RED, BLUE, GREEN, RED, TEAL, PURPLE), big = true),
        // 10: workbench: top3+tool3+drawers6+doors6+apron3+legs4+shelf2 = 27
        workbench(10, assign(BLUE to 6, AMBER to 6, GREEN to 3, PURPLE to 3, TEAL to 3, RED to 6),
            queue = listOf(RED, GREEN, BLUE, TEAL, RED, BLUE, AMBER, AMBER, PURPLE))
    )
}
