package com.arybishal.fixitworkshop

import java.io.File
import kotlin.system.exitProcess

/** Host tests for updater pure logic (version compare, notes parsing,
 *  download verification). Network/install only prove at first release. */
fun main() {
    var failures = 0
    fun check(name: String, cond: Boolean) {
        println((if (cond) "PASS " else "FAIL ") + name)
        if (!cond) failures++
    }
    check("0.2.0 is current", Updater.CURRENT_VERSION == "0.2.0")
    check("0.2.1 newer", Updater.isNewer("0.2.1"))
    check("v0.3.0 newer", Updater.isNewer("v0.3.0"))
    check("1.0.0 newer", Updater.isNewer("1.0.0"))
    check("0.2.0 not newer", !Updater.isNewer("0.2.0"))
    check("0.1.9 not newer", !Updater.isNewer("0.1.9"))
    check("0.2.0.1 newer", Updater.isNewer("0.2.0.1"))

    val notes = """
        ## What's new in v0.3.0
        - **Fully 3D** home scene
        * New Garden theme
        • Combo bonuses

        Plain line feature
        ${"- " + "x".repeat(300)}
    """.trimIndent()
    val features = Updater.parseFeatures(notes)
    check("features parsed", features.size == 5)
    check("heading skipped", features.none { it.contains("What's new") })
    check("bold stripped", features[0] == "Fully 3D home scene")
    check("long line truncated for card", features.last().length <= 220)
    check("empty notes fallback",
        Updater.parseFeatures("") == listOf("Improvements and fixes"))
    val many = (1..60).joinToString("\n") { "- Feature $it" }
    check("feature list capped at 40 (scrollable card bound)",
        Updater.parseFeatures(many).size == 40)

    // verifyFile: size + sha256
    val tmp = File.createTempFile("fiw-test", ".apk")
    tmp.writeBytes("fake-apk-bytes".toByteArray())
    val digest = java.security.MessageDigest.getInstance("SHA-256")
        .digest(tmp.readBytes()).joinToString("") { "%02x".format(it) }
    val good = Updater.Release("0.3.0", "", "https://example.invalid/x.apk",
        sizeBytes = tmp.length(), sha256 = "sha256:$digest")
    check("verify size+hash ok", Updater.verifyFile(tmp, good))
    check("verify wrong size rejected",
        !Updater.verifyFile(tmp, good.copy(sizeBytes = tmp.length() + 1)))
    check("verify wrong hash rejected",
        !Updater.verifyFile(tmp, good.copy(sha256 = "sha256:" + "0".repeat(64))))
    check("verify missing file rejected",
        !Updater.verifyFile(File("/nonexistent/x.apk"), good))
    tmp.delete()

    println(if (failures == 0) "ALL UPDATER TESTS PASSED" else "$failures FAILURES")
    if (failures > 0) exitProcess(1)
}
