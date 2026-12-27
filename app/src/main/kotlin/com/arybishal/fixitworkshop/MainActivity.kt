package com.arybishal.fixitworkshop

import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioAttributes
import android.media.SoundPool
import android.opengl.GLSurfaceView
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.*
import kotlin.math.abs

class MainActivity : Activity() {
    private lateinit var prefs: android.content.SharedPreferences
    private lateinit var wallet: Wallet
    private var unlocked = 1
    private val completed = mutableSetOf<Int>()
    private var soundOn = true
    private var vibOn = true
    private var musicOn = true
    private var darkTheme = false
    private var comboOn = true
    private var colorblindOn = true
    private var screwStyle = 0
    private var themeId = 0
    private lateinit var homeBg: ImageView
    private lateinit var themeView: View
    private lateinit var themeList: LinearLayout
    private lateinit var infoOverlay: FrameLayout
    private lateinit var infoTitle: TextView
    private lateinit var infoText: TextView
    private val combo = ComboTracker(true)

    private lateinit var root: FrameLayout
    private lateinit var loadingView: View
    private lateinit var homeView: View
    private lateinit var levelsView: View
    private lateinit var gameView: View
    private lateinit var workshopView: View
    private lateinit var settingsView: View
    private lateinit var shopView: View
    private lateinit var glView: GLSurfaceView
    private lateinit var homeGlHolder: FrameLayout
    private lateinit var gameGlHolder: FrameLayout
    private val renderer = GameRenderer()
    private var screen = "loading"
    private var loadingDone = false
    private var loadingStartAt = 0L

    private lateinit var homeCoins: TextView
    private lateinit var gameCoins: TextView
    private lateinit var playButton: ChunkyButton
    private lateinit var heroLabel: TextView
    private lateinit var levelGrid: GridLayout
    private lateinit var workshopList: LinearLayout
    private lateinit var shopList: LinearLayout
    private lateinit var shopCoins: TextView
    private lateinit var gameTitle: TextView
    private lateinit var counterPill: TextView
    private lateinit var levelProgress: GameProgress
    private lateinit var nextPreview: TextView
    private lateinit var tutorialBanner: TextView
    private lateinit var hammerBanner: LinearLayout
    private val boosterTiles = mutableMapOf<String, LinearLayout>()
    private val boosterTileLabels = mutableMapOf<String, TextView>()
    private lateinit var pauseOverlay: FrameLayout
    private lateinit var winOverlay: FrameLayout
    private lateinit var failOverlay: FrameLayout
    private lateinit var preLevelOverlay: FrameLayout
    private lateinit var preLevelTitle: TextView
    private lateinit var preLevelSub: TextView
    private val preLevelTiles = mutableMapOf<String, LinearLayout>()
    private val preLevelTileLabels = mutableMapOf<String, TextView>()
    private lateinit var winText: TextView
    private lateinit var winStars: LinearLayout
    private lateinit var continueButton: ChunkyButton
    private lateinit var updateOverlay: FrameLayout
    private lateinit var updateTitle: TextView
    private lateinit var updateFeatures: TextView
    private lateinit var updateProgress: TextView
    private lateinit var updateBar: GameProgress
    private lateinit var updateInstallBtn: ChunkyButton
    private lateinit var zoomSlider: ZoomSliderView

    private var engine: Engine? = null
    private var currentLevel = 1
    private var pendingLevel = 1
    private val armedBoosters = mutableSetOf<String>()
    private val readyBoosters = mutableSetOf<String>() // hammer/shuffle armed, charged on use
    private var animating = false
    private var hammerMode = false
    private var continueUsed = false
    private var winRewarded = false
    private var generation = 0
    private var pendingRelease: Updater.Release? = null
    private var updateShownThisSession = false
    private var updateDownloading = false
    private var lastToastAt = 0L
    private var toast: Toast? = null
    private val handler = Handler(Looper.getMainLooper())

    private lateinit var soundPool: SoundPool
    private val soundIds = mutableMapOf<String, Int>()

    private fun dp(v: Int): Int = dpI(v)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences("fixit", Context.MODE_PRIVATE)
        loadProgress()
        initSound()
        root = FrameLayout(this)
        root.setBackgroundColor(GC.DEEP)
        glView = GLSurfaceView(this)
        glView.setEGLContextClientVersion(2)
        glView.setEGLConfigChooser(8, 8, 8, 8, 16, 0)
        glView.holder.setFormat(PixelFormat.TRANSLUCENT)
        glView.setRenderer(renderer)
        glView.renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        glView.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_DOWN && screen == "game")
                onGlTap(event.x, event.y)
            true
        }
        loadingView = buildLoading()
        homeView = buildHome()
        levelsView = buildLevels()
        gameView = buildGame()
        workshopView = buildWorkshop()
        settingsView = buildSettings()
        shopView = buildShop()
        themeView = buildTheme()
        teamView = buildTeam()
        root.addView(homeView); root.addView(levelsView); root.addView(gameView)
        root.addView(workshopView); root.addView(settingsView); root.addView(shopView)
        root.addView(themeView); root.addView(teamView)
        preLevelOverlay = buildPreLevelOverlay(); root.addView(preLevelOverlay)
        pauseOverlay = buildPauseOverlay(); root.addView(pauseOverlay)
        winOverlay = buildWinOverlay(); root.addView(winOverlay)
        failOverlay = buildFailOverlay(); root.addView(failOverlay)
        updateOverlay = buildUpdateOverlay(); root.addView(updateOverlay)
        infoOverlay = buildInfoOverlay(); root.addView(infoOverlay)
        confirmOverlay = buildConfirmOverlay(); root.addView(confirmOverlay)
        root.addView(loadingView)
        renderer.darkTheme = darkTheme
        renderer.showSymbols = colorblindOn
        renderer.screwStyle = screwStyle
        renderer.themeId = themeId
        setContentView(root)
        showScreen("loading")
        updateMusic()
        startLoading()
        // Background update check on every open: silent, never blocks launch.
        Thread {
            val rel = Updater.fetchLatest()
            if (rel != null) runOnUiThread {
                val show = Runnable { if (!updateShownThisSession) showUpdateCard(rel) }
                if (loadingDone) show.run()
                else handler.postDelayed(show, 2400)
            }
        }.start()
    }

    override fun onPause() { super.onPause(); if (::glView.isInitialized) glView.onPause(); try { musicPlayer?.pause() } catch (e: Exception) {} }
    override fun onResume() { super.onResume(); if (::glView.isInitialized) glView.onResume(); if (musicOn) updateMusic() }

    // ---------------- persistence ----------------
    private fun loadProgress() {
        wallet = Wallet(
            coins = prefs.getInt("coins", 50),
            boosters = mutableMapOf(
                "slot" to prefs.getInt("b_slot", 1),
                "box" to prefs.getInt("b_box", 1),
                "hammer" to prefs.getInt("b_hammer", 1),
                "shuffle" to prefs.getInt("b_shuffle", 1)
            )
        )
        unlocked = prefs.getInt("unlocked", 1).coerceIn(1, 10)
        completed.clear()
        prefs.getStringSet("completed", emptySet())?.forEach {
            it.toIntOrNull()?.let { n -> completed.add(n) }
        }
        soundOn = prefs.getBoolean("sound", true)
        vibOn = prefs.getBoolean("vibration", true)
        musicOn = prefs.getBoolean("music", true)
        darkTheme = prefs.getBoolean("darkTheme", false)
        comboOn = prefs.getBoolean("combo", true)
        colorblindOn = prefs.getBoolean("colorblind", true)
        screwStyle = prefs.getInt("screwStyle", 0).coerceIn(0, 1)
        themeId = prefs.getInt("themeId", 0).coerceIn(0, 2)
        piggyCoins = prefs.getInt("piggy", 0).coerceIn(0, 200)
        lastDailyClaim = prefs.getString("lastDaily", "") ?: ""
        teamBonusClaimed = prefs.getBoolean("teamBonus", false)
        combo.enabled = comboOn
    }

    private fun saveProgress() {
        prefs.edit()
            .putInt("coins", wallet.coins)
            .putInt("b_slot", wallet.boosterCount("slot"))
            .putInt("b_box", wallet.boosterCount("box"))
            .putInt("b_hammer", wallet.boosterCount("hammer"))
            .putInt("b_shuffle", wallet.boosterCount("shuffle"))
            .putInt("unlocked", unlocked)
            .putStringSet("completed", completed.map { it.toString() }.toSet())
            .putBoolean("sound", soundOn)
            .putBoolean("vibration", vibOn)
            .putBoolean("music", musicOn)
            .putBoolean("darkTheme", darkTheme)
            .putBoolean("combo", comboOn)
            .putBoolean("colorblind", colorblindOn)
            .putInt("screwStyle", screwStyle)
            .putInt("themeId", themeId)
            .putInt("piggy", piggyCoins)
            .putString("lastDaily", lastDailyClaim)
            .putBoolean("teamBonus", teamBonusClaimed)
            .apply()
    }

    // ---------------- sound / vibration ----------------
    private fun initSound() {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
        soundPool = SoundPool.Builder().setMaxStreams(6).setAudioAttributes(attrs).build()
        val names = listOf("click", "screw", "land", "boxfull", "fall", "denied", "booster", "win", "fail")
        for (n in names) {
            val id = resources.getIdentifier(n, "raw", packageName)
            if (id != 0) soundIds[n] = soundPool.load(this, id, 1)
        }
    }

    private fun playSound(name: String, delayMs: Long = 0) {
        if (!soundOn) return
        val id = soundIds[name] ?: return
        if (delayMs <= 0) soundPool.play(id, 0.9f, 0.9f, 1, 0, 1f)
        else handler.postDelayed({ if (soundOn) soundPool.play(id, 0.9f, 0.9f, 1, 0, 1f) }, delayMs)
    }

    private fun vibrate(ms: Long, delayMs: Long = 0) {
        if (!vibOn) return
        val run = {
            try {
                val v = getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
                v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
            } catch (e: Exception) { /* no vibrator */ }
        }
        if (delayMs <= 0) run() else handler.postDelayed(run, delayMs)
    }

    private fun showToast(msg: String, throttle: Boolean = false) {
        val now = System.currentTimeMillis()
        if (throttle && now - lastToastAt < 1600) return
        lastToastAt = now
        toast?.cancel()
        toast = Toast.makeText(this, msg, Toast.LENGTH_SHORT)
        toast?.show()
    }

    // ---------------- shared UI helpers ----------------
    private fun bgImage(resId: Int): ImageView {
        val iv = ImageView(this)
        iv.setImageResource(resId)
        iv.scaleType = ImageView.ScaleType.CENTER_CROP
        return iv
    }

    private fun coinPillView(onPlus: (() -> Unit)? = null): Pair<LinearLayout, TextView> {
        val pill = LinearLayout(this)
        pill.orientation = LinearLayout.HORIZONTAL
        pill.gravity = Gravity.CENTER_VERTICAL
        pill.background = bevelBg(this, Color.WHITE, Color.rgb(220, 236, 255),
            Color.rgb(150, 180, 220), radiusDp = 24f, bevelDp = 4f)
        pill.setPadding(dp(4), dp(3), dp(6), dp(3))
        val coin = IconView(this, "coin")
        pill.addView(coin, LinearLayout.LayoutParams(dp(34), dp(34)))
        val label = gameText(this, "0", 17f, color = GC.NAVY, outline = Color.argb(60, 18, 42, 110))
        label.setPadding(dp(4), 0, dp(6), 0)
        pill.addView(label)
        if (onPlus != null) {
            val plus = TextView(this)
            plus.text = "+"; plus.textSize = 18f; plus.setTextColor(Color.WHITE)
            plus.typeface = gameTypeface(this); plus.gravity = Gravity.CENTER
            plus.background = bevelBg(this, GC.GREEN_L, GC.GREEN, GC.GREEN_D, radiusDp = 13f, bevelDp = 3f)
            plus.setOnClickListener { playSound("click"); onPlus() }
            pill.addView(plus, LinearLayout.LayoutParams(dp(28), dp(28)))
        }
        return pill to label
    }

    private fun updateCoinLabels() {
        if (::homeCoins.isInitialized) homeCoins.text = "${wallet.coins}"
        if (::gameCoins.isInitialized) gameCoins.text = "${wallet.coins}"
        if (::shopCoins.isInitialized) shopCoins.text = "${wallet.coins}"
    }

    private fun iconButton(kind: String, sizeDp: Int, style: String = "blue",
                           onClick: () -> Unit): FrameLayout {
        val f = FrameLayout(this)
        f.background = when (style) {
            "green" -> bevelBg(this, GC.GREEN_L, GC.GREEN, GC.GREEN_D, 16f, 5f)
            "red" -> bevelBg(this, Color.rgb(255, 110, 100), GC.RED, GC.RED_D, 16f, 5f)
            "orange" -> bevelBg(this, GC.ORANGE_L, GC.ORANGE, GC.ORANGE_D, 16f, 5f)
            else -> bevelBg(this, GC.BLUE_L, GC.BLUE, GC.BLUE_D, 16f, 5f,
                Color.rgb(170, 215, 255))
        }
        val icon = IconView(this, kind)
        val p = FrameLayout.LayoutParams(dp(sizeDp - 16), dp(sizeDp - 16))
        p.gravity = Gravity.CENTER
        f.addView(icon, p)
        f.isClickable = true
        f.setOnClickListener { playSound("click"); onClick() }
        f.setOnTouchListener { v, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> v.animate().scaleX(0.92f).scaleY(0.92f).setDuration(60).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                    v.animate().scaleX(1f).scaleY(1f).setDuration(120).start()
            }
            false
        }
        return f
    }

    private fun attachGl(toHome: Boolean) {
        (glView.parent as? ViewGroup)?.removeView(glView)
        val holder = if (toHome) homeGlHolder else gameGlHolder
        holder.addView(glView, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        renderer.mode = if (toHome) GameRenderer.Mode.HOME else GameRenderer.Mode.GAME
    }

    private fun showScreen(name: String) {
        screen = name
        loadingView.visibility = if (name == "loading") View.VISIBLE else View.GONE
        homeView.visibility = if (name == "home") View.VISIBLE else View.GONE
        levelsView.visibility = if (name == "levels") View.VISIBLE else View.GONE
        gameView.visibility = if (name == "game") View.VISIBLE else View.GONE
        workshopView.visibility = if (name == "workshop") View.VISIBLE else View.GONE
        settingsView.visibility = if (name == "settings") View.VISIBLE else View.GONE
        shopView.visibility = if (name == "shop") View.VISIBLE else View.GONE
        themeView.visibility = if (name == "theme") View.VISIBLE else View.GONE
        teamView.visibility = if (name == "team") View.VISIBLE else View.GONE
        when (name) {
            "home" -> { attachGl(true); refreshHome() }
            "game" -> attachGl(false)
            "levels" -> refreshLevels()
            "workshop" -> refreshWorkshop()
            "shop" -> refreshShop()
            "theme" -> refreshTheme()
            "team" -> refreshTeam()
            "settings" -> refreshSettingsControls()
        }
        updateCoinLabels()
    }

    private fun nextLevel(): Int = (1..10).firstOrNull { it !in completed } ?: 10

    // ---------------- Loading ----------------
    private lateinit var loadBar: GameProgress
    private lateinit var loadTip: TextView
    private fun buildLoading(): View {
        val frame = FrameLayout(this)
        frame.addView(bgImage(R.drawable.loading_bg), FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.gravity = Gravity.CENTER_HORIZONTAL
        col.setPadding(dp(28), dp(30), dp(28), dp(26))
        val logo = LogoView(this)
        col.addView(logo, LinearLayout.LayoutParams(dp(300), dp(156)))
        col.addView(View(this), LinearLayout.LayoutParams(1, 0, 1f))
        loadTip = gameText(this, "Tip: Toolbox can add 1 box", 16f)
        loadTip.setPadding(dp(10), dp(6), dp(10), dp(10))
        col.addView(loadTip)
        loadBar = GameProgress(this)
        col.addView(loadBar, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(30)))
        val loading = gameText(this, "Loading...", 17f)
        loading.setPadding(0, dp(10), 0, 0)
        col.addView(loading)
        frame.addView(col, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        frame.setOnClickListener {
            if (System.currentTimeMillis() - loadingStartAt > 600) finishLoading()
        }
        return frame
    }

    private fun startLoading() {
        loadingStartAt = System.currentTimeMillis()
        val tips = listOf(
            "Tip: Extra Box opens one more colour box",
            "Tip: Hammer removes even a covered screw",
            "Tip: Watch the tray — 5 slots only!",
            "Tip: Matching screws jump from tray to box")
        loadTip.text = tips[(System.currentTimeMillis() / 1000 % tips.size).toInt()]
        val start = System.currentTimeMillis()
        val tick = object : Runnable {
            override fun run() {
                if (loadingDone) return
                val t = (System.currentTimeMillis() - start) / 1900f
                loadBar.fraction = minOf(1f, t)
                if (t >= 1f) finishLoading() else handler.postDelayed(this, 30)
            }
        }
        handler.post(tick)
    }

    private fun finishLoading() {
        if (loadingDone) return
        loadingDone = true
        loadBar.fraction = 1f
        showScreen("home")
    }

    // ---------------- Home ----------------
    private fun buildHome(): View {
        val frame = FrameLayout(this)
        homeBg = bgImage(themeBgRes())
        frame.addView(homeBg, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        homeGlHolder = FrameLayout(this)
        frame.addView(homeGlHolder, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))

        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(14), dp(12), dp(14), 0)

        // top bar: avatar | coin pill | gear
        val top = LinearLayout(this)
        top.orientation = LinearLayout.HORIZONTAL
        top.gravity = Gravity.CENTER_VERTICAL
        val avatar = FrameLayout(this)
        avatar.background = bevelBg(this, Color.rgb(120, 205, 255), GC.BLUE, GC.BLUE_D, 16f, 5f)
        val avatarImg = ImageView(this)
        avatarImg.setImageResource(R.drawable.avatar)
        avatarImg.scaleType = ImageView.ScaleType.CENTER_CROP
        val avp = FrameLayout.LayoutParams(dp(48), dp(48)); avp.gravity = Gravity.CENTER
        avatarImg.clipToOutline = true
        avatar.addView(avatarImg, avp)
        top.addView(avatar, LinearLayout.LayoutParams(dp(58), dp(58)))
        top.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        val (pill, coinLabel) = coinPillView { showScreen("shop") }
        homeCoins = coinLabel
        top.addView(pill)
        val gear = iconButton("gear", 52) { showScreen("settings") }
        val gearP = LinearLayout.LayoutParams(dp(52), dp(52)); gearP.marginStart = dp(10)
        top.addView(gear, gearP)
        col.addView(top)

        val logo = LogoView(this, 0.82f)
        val logoP = LinearLayout.LayoutParams(dp(240), dp(100))
        logoP.gravity = Gravity.CENTER_HORIZONTAL; logoP.topMargin = dp(2)
        col.addView(logo, logoP)

        col.addView(View(this), LinearLayout.LayoutParams(1, 0, 1f))

        heroLabel = gameText(this, "", 17f)
        heroLabel.background = bevelBg(this, Color.argb(200, 24, 64, 170),
            Color.argb(200, 16, 44, 130), Color.argb(200, 10, 30, 90), 18f, 4f)
        heroLabel.setPadding(dp(16), dp(7), dp(16), dp(9))
        val heroP = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        heroP.gravity = Gravity.CENTER_HORIZONTAL; heroP.bottomMargin = dp(10)
        col.addView(heroLabel, heroP)

        playButton = ChunkyButton(this)
        playButton.green(); playButton.textSize = 27f
        playButton.setOnClickListener { playSound("click"); openPreLevel(nextLevel()) }
        val playP = LinearLayout.LayoutParams(dp(270), dp(74))
        playP.gravity = Gravity.CENTER_HORIZONTAL; playP.bottomMargin = dp(12)
        col.addView(playButton, playP)

        col.addView(bottomNav("home"), LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(86)))
        frame.addView(col, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        return frame
    }

    private fun bottomNav(active: String): View {
        val nav = LinearLayout(this)
        nav.orientation = LinearLayout.HORIZONTAL
        nav.gravity = Gravity.BOTTOM
        nav.background = bevelBg(this, Color.rgb(66, 150, 250), Color.rgb(30, 100, 225),
            Color.rgb(18, 64, 170), radiusDp = 22f, bevelDp = 6f)
        nav.setPadding(dp(6), dp(6), dp(6), dp(8))
        val items = listOf(
            Triple("levels", "map", "Levels"),
            Triple("theme", "theme", "Theme"),
            Triple("home", "home", "Home"),
            Triple("shop", "cart", "Shop"),
            Triple("team", "trophy", "Team"))
        for ((key, icon, label) in items) {
            val cell = LinearLayout(this)
            cell.orientation = LinearLayout.VERTICAL
            cell.gravity = Gravity.CENTER
            val isActive = key == active
            if (key == "home") {
                cell.background = bevelBg(this, Color.rgb(255, 205, 80), GC.ORANGE,
                    GC.ORANGE_D, 18f, 5f)
            } else if (isActive) {
                cell.background = bevelBg(this, Color.rgb(110, 190, 255), Color.rgb(60, 140, 245),
                    GC.BLUE_D, 16f, 4f)
            }
            val iv = IconView(this, icon)
            cell.addView(iv, LinearLayout.LayoutParams(dp(42), dp(42)))
            cell.addView(gameText(this, label, 11.5f))
            cell.isClickable = true
            cell.setOnClickListener { playSound("click"); showScreen(key) }
            cell.setOnTouchListener { v, e ->
                when (e.action) {
                    MotionEvent.ACTION_DOWN -> v.animate().scaleX(0.93f).scaleY(0.93f).setDuration(60).start()
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                        v.animate().scaleX(1f).scaleY(1f).setDuration(120).start()
                }
                false
            }
            val p = LinearLayout.LayoutParams(0, dp(72), 1f)
            p.setMargins(dp(3), if (key == "home") 0 else dp(8), dp(3), 0)
            nav.addView(cell, p)
        }
        return nav
    }

    private fun refreshHome() {
        updateCoinLabels()
        val next = nextLevel()
        val level = Levels.all[next - 1]
        renderer.heroLevel = level
        playButton.text = if (completed.size >= 10) "Play Level 10" else "Level $next"
        heroLabel.text = if (completed.size >= 10)
            "All 10 objects restored!" else "Next: ${level.objectName} — restore it!"
    }

    // ---------------- Levels map ----------------
    private fun buildLevels(): View {
        val frame = FrameLayout(this)
        frame.addView(bgImage(R.drawable.home_bg), FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        val dim = View(this); dim.setBackgroundColor(Color.argb(120, 10, 24, 70))
        frame.addView(dim, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(16), dp(14), dp(16), 0)
        val header = LinearLayout(this)
        header.orientation = LinearLayout.HORIZONTAL
        header.gravity = Gravity.CENTER_VERTICAL
        header.addView(iconButton("x", 48, "red") { showScreen("home") },
            LinearLayout.LayoutParams(dp(48), dp(48)))
        val title = gameText(this, "Levels", 27f, gravity = Gravity.START)
        title.setPadding(dp(14), 0, 0, 0)
        header.addView(title, LinearLayout.LayoutParams(0,
            LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        header.addView(iconButton("shelf", 48, "orange") { showScreen("workshop") },
            LinearLayout.LayoutParams(dp(48), dp(48)))
        col.addView(header)
        val sub = gameText(this, "Restore every object to fill the shelf", 14f,
            gravity = Gravity.START)
        sub.setPadding(dp(62), dp(2), 0, dp(14))
        col.addView(sub)
        levelGrid = GridLayout(this)
        levelGrid.columnCount = 3
        col.addView(levelGrid)
        col.addView(View(this), LinearLayout.LayoutParams(1, 0, 1f))
        col.addView(bottomNav("levels"), LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(86)))
        frame.addView(col, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        return frame
    }

    private val shortNames = listOf("Stool", "Stool", "Radio", "Lamp", "Toolbox",
        "Chair", "Clock", "Radio", "Toolbox", "Bench")

    private fun refreshLevels() {
        levelGrid.removeAllViews()
        for (n in 1..10) {
            val done = n in completed
            val locked = n > unlocked
            val cell = LinearLayout(this)
            cell.orientation = LinearLayout.VERTICAL
            cell.gravity = Gravity.CENTER
            cell.background = when {
                locked -> bevelBg(this, Color.rgb(150, 165, 190), Color.rgb(105, 120, 150),
                    Color.rgb(75, 88, 115), 20f, 6f)
                done -> bevelBg(this, Color.rgb(140, 230, 90), Color.rgb(70, 190, 60),
                    Color.rgb(45, 145, 40), 20f, 6f)
                else -> bevelBg(this, GC.ORANGE_L, GC.ORANGE, GC.ORANGE_D, 20f, 6f)
            }
            if (locked) {
                cell.addView(IconView(this, "lock"), LinearLayout.LayoutParams(dp(36), dp(36)))
                cell.addView(gameText(this, "Level $n", 14f))
            } else {
                cell.addView(gameText(this, "$n", 30f))
                cell.addView(gameText(this, shortNames[n - 1], 13f))
                if (done) {
                    val stars = LinearLayout(this)
                    stars.orientation = LinearLayout.HORIZONTAL
                    repeat(3) {
                        stars.addView(IconView(this, "star"),
                            LinearLayout.LayoutParams(dp(20), dp(20)))
                    }
                    cell.addView(stars)
                }
            }
            cell.isClickable = true
            cell.setOnClickListener {
                playSound("click")
                if (locked) showToast("Finish level ${n - 1} to unlock this one.")
                else openPreLevel(n)
            }
            val p = GridLayout.LayoutParams()
            p.width = 0; p.height = dp(104)
            p.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
            p.setMargins(dp(6), dp(6), dp(6), dp(6))
            levelGrid.addView(cell, p)
        }
    }

    // ---------------- Workshop shelf ----------------
    private fun buildWorkshop(): View {
        val frame = FrameLayout(this)
        frame.addView(bgImage(R.drawable.home_bg), FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        val dim = View(this); dim.setBackgroundColor(Color.argb(90, 10, 24, 70))
        frame.addView(dim, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(16), dp(14), dp(16), 0)
        val header = LinearLayout(this)
        header.orientation = LinearLayout.HORIZONTAL
        header.gravity = Gravity.CENTER_VERTICAL
        header.addView(iconButton("x", 48, "red") { showScreen("home") },
            LinearLayout.LayoutParams(dp(48), dp(48)))
        val title = gameText(this, "Workshop Shelf", 25f, gravity = Gravity.START)
        title.setPadding(dp(14), 0, 0, 0)
        header.addView(title)
        col.addView(header)
        val sub = gameText(this, "Every object you restore lives here", 14f,
            gravity = Gravity.START)
        sub.setPadding(dp(62), dp(2), 0, dp(12))
        col.addView(sub)
        val scroll = ScrollView(this)
        workshopList = LinearLayout(this)
        workshopList.orientation = LinearLayout.VERTICAL
        scroll.addView(workshopList)
        col.addView(scroll, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        col.addView(bottomNav("workshop"), LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(86)))
        frame.addView(col, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        return frame
    }

    private fun refreshWorkshop() {
        workshopList.removeAllViews()
        if (completed.isEmpty()) {
            val empty = gameText(this,
                "The shelf is empty.\nFinish level 1 to restore your first object.", 17f)
            empty.background = panelBg(this)
            empty.setPadding(dp(20), dp(26), dp(20), dp(26))
            workshopList.addView(empty)
            return
        }
        val done = completed.sorted()
        var i = 0
        while (i < done.size) {
            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            for (j in 0 until 2) {
                if (i + j >= done.size) {
                    row.addView(View(this), LinearLayout.LayoutParams(0, dp(10), 1f))
                    continue
                }
                val level = Levels.all[done[i + j] - 1]
                val card = LinearLayout(this)
                card.orientation = LinearLayout.VERTICAL
                card.gravity = Gravity.CENTER_HORIZONTAL
                card.background = creamCardBg(this)
                card.setPadding(dp(10), dp(12), dp(10), dp(12))
                card.addView(MiniObjectView(this, level.objectName),
                    LinearLayout.LayoutParams(dp(118), dp(90)))
                card.addView(gameText(this, level.objectName, 16f, color = GC.NAVY,
                    outline = Color.argb(50, 18, 42, 110)))
                val stars = LinearLayout(this)
                stars.orientation = LinearLayout.HORIZONTAL
                repeat(3) {
                    stars.addView(IconView(this, "star"),
                        LinearLayout.LayoutParams(dp(22), dp(22)))
                }
                card.addView(stars)
                card.addView(gameText(this, "Level ${level.number} restored", 12f,
                    color = Color.rgb(70, 160, 60), outline = Color.argb(40, 18, 42, 110)))
                val p = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                p.setMargins(dp(5), dp(5), dp(5), dp(5))
                row.addView(card, p)
            }
            workshopList.addView(row)
            val plank = View(this)
            plank.background = bevelBg(this, Color.rgb(205, 140, 70), Color.rgb(165, 105, 45),
                Color.rgb(120, 72, 28), radiusDp = 6f, bevelDp = 4f)
            val pp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(16))
            pp.setMargins(dp(2), dp(2), dp(2), dp(16))
            workshopList.addView(plank, pp)
            i += 2
        }
    }

    /** Restored-object miniature with shading for shelf cards. */
    private class MiniObjectView(context: Context, private val objectName: String) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat(); val h = height.toFloat()
            // soft shadow
            paint.color = Color.argb(50, 60, 40, 20); paint.style = Paint.Style.FILL
            canvas.drawOval(w * 0.14f, h * 0.86f, w * 0.86f, h * 0.99f, paint)
            fun rect(l: Float, t: Float, r: Float, b: Float, color: Int) {
                paint.shader = android.graphics.LinearGradient(0f, t * h, 0f, b * h,
                    lighten(color, 1.18f), darken(color, 0.85f),
                    android.graphics.Shader.TileMode.CLAMP)
                paint.style = Paint.Style.FILL
                canvas.drawRoundRect(l * w, t * h, r * w, b * h, 10f, 10f, paint)
                paint.shader = null
                paint.color = Color.argb(90, 255, 255, 255)
                canvas.drawRoundRect(l * w + 4f, t * h + 3f, r * w - 4f, t * h + (b - t) * h * 0.38f, 8f, 8f, paint)
            }
            fun circle(cx: Float, cy: Float, rad: Float, color: Int) {
                paint.shader = android.graphics.RadialGradient(
                    cx * w - rad * w * 0.3f, cy * h - rad * w * 0.3f, rad * w * 1.8f,
                    lighten(color, 1.3f), darken(color, 0.85f),
                    android.graphics.Shader.TileMode.CLAMP)
                paint.style = Paint.Style.FILL
                canvas.drawCircle(cx * w, cy * h, rad * w, paint)
                paint.shader = null
            }
            when (objectName) {
                "Wooden Stool" -> {
                    rect(0.12f, 0.20f, 0.88f, 0.36f, Color.rgb(201, 138, 75))
                    rect(0.20f, 0.36f, 0.32f, 0.90f, Color.rgb(169, 111, 53))
                    rect(0.68f, 0.36f, 0.80f, 0.90f, Color.rgb(169, 111, 53))
                    rect(0.20f, 0.64f, 0.80f, 0.75f, Color.rgb(140, 90, 42))
                }
                "Retro Radio" -> {
                    rect(0.10f, 0.30f, 0.90f, 0.88f, Color.rgb(31, 168, 160))
                    rect(0.18f, 0.42f, 0.52f, 0.80f, Color.rgb(243, 229, 195))
                    circle(0.72f, 0.54f, 0.09f, Color.rgb(214, 69, 65))
                    circle(0.72f, 0.75f, 0.07f, Color.rgb(59, 42, 30))
                    paint.color = Color.rgb(150, 158, 170); paint.strokeWidth = 6f
                    paint.style = Paint.Style.STROKE
                    canvas.drawLine(0.62f * w, 0.30f * h, 0.92f * w, 0.05f * h, paint)
                }
                "Desk Lamp" -> {
                    paint.shader = android.graphics.LinearGradient(0f, 0f, 0f, h * 0.45f,
                        Color.rgb(255, 210, 90), Color.rgb(245, 160, 30),
                        android.graphics.Shader.TileMode.CLAMP)
                    paint.style = Paint.Style.FILL
                    val path = android.graphics.Path()
                    path.moveTo(0.32f * w, 0.08f * h); path.lineTo(0.68f * w, 0.08f * h)
                    path.lineTo(0.84f * w, 0.42f * h); path.lineTo(0.16f * w, 0.42f * h)
                    path.close(); canvas.drawPath(path, paint); paint.shader = null
                    rect(0.46f, 0.42f, 0.54f, 0.82f, Color.rgb(150, 158, 170))
                    rect(0.24f, 0.82f, 0.76f, 0.92f, Color.rgb(214, 69, 65))
                }
                "Red Toolbox" -> {
                    rect(0.10f, 0.38f, 0.90f, 0.88f, Color.rgb(214, 69, 65))
                    rect(0.10f, 0.38f, 0.90f, 0.52f, Color.rgb(192, 57, 43))
                    paint.color = Color.rgb(59, 42, 30); paint.strokeWidth = 9f
                    paint.style = Paint.Style.STROKE
                    canvas.drawArc(0.30f * w, 0.08f * h, 0.70f * w, 0.50f * h, 180f, 180f, false, paint)
                    rect(0.44f, 0.48f, 0.56f, 0.66f, Color.rgb(201, 206, 214))
                }
                "Garden Chair" -> {
                    rect(0.16f, 0.06f, 0.84f, 0.20f, Color.rgb(169, 111, 53))
                    rect(0.16f, 0.30f, 0.84f, 0.44f, Color.rgb(201, 138, 75))
                    rect(0.12f, 0.52f, 0.88f, 0.64f, Color.rgb(78, 155, 71))
                    rect(0.18f, 0.64f, 0.30f, 0.94f, Color.rgb(169, 111, 53))
                    rect(0.70f, 0.64f, 0.82f, 0.94f, Color.rgb(169, 111, 53))
                }
                "Wall Clock" -> {
                    rect(0.24f, 0.04f, 0.76f, 0.96f, Color.rgb(169, 111, 53))
                    circle(0.50f, 0.34f, 0.19f, Color.rgb(243, 229, 195))
                    paint.color = Color.rgb(59, 42, 30); paint.strokeWidth = 6f
                    paint.style = Paint.Style.STROKE
                    canvas.drawLine(0.50f * w, 0.34f * h, 0.50f * w, 0.20f * h, paint)
                    canvas.drawLine(0.50f * w, 0.34f * h, 0.62f * w, 0.40f * h, paint)
                    rect(0.38f, 0.62f, 0.62f, 0.88f, Color.rgb(62, 124, 177))
                }
                else -> {
                    rect(0.08f, 0.30f, 0.92f, 0.42f, Color.rgb(201, 138, 75))
                    rect(0.14f, 0.42f, 0.86f, 0.82f, Color.rgb(62, 124, 177))
                    rect(0.20f, 0.48f, 0.46f, 0.62f, Color.rgb(31, 168, 160))
                    rect(0.54f, 0.48f, 0.80f, 0.62f, Color.rgb(31, 168, 160))
                    rect(0.16f, 0.82f, 0.26f, 0.95f, Color.rgb(169, 111, 53))
                    rect(0.74f, 0.82f, 0.84f, 0.95f, Color.rgb(169, 111, 53))
                    rect(0.20f, 0.08f, 0.80f, 0.26f, Color.rgb(78, 155, 71))
                }
            }
        }
    }

    // ---------------- Settings / Pause panel ----------------
    private val toggleCircles = mutableMapOf<String, FrameLayout>()
    private lateinit var themePill: LinearLayout
    private lateinit var themePillLabel: TextView
    private lateinit var themePillIcon: IconView
    private lateinit var comboSwitch: FrameLayout
    private lateinit var comboSwitchLabel: TextView
    private lateinit var comboKnob: View

    private fun circleToggle(kind: String, icon: String, onTap: () -> Unit): LinearLayout {
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.gravity = Gravity.CENTER_HORIZONTAL
        val circle = FrameLayout(this)
        val iv = IconView(this, icon)
        val p = FrameLayout.LayoutParams(dp(42), dp(42)); p.gravity = Gravity.CENTER
        circle.addView(iv, p)
        circle.isClickable = true
        circle.setOnClickListener { onTap() }
        toggleCircles[kind] = circle
        col.addView(circle, LinearLayout.LayoutParams(dp(72), dp(72)))
        col.addView(gameText(this, when (kind) {
            "sound" -> "Sound"; "music" -> "Music"; else -> "Vibrate"
        }, 13f, color = GC.NAVY, outline = Color.argb(40, 18, 42, 110)))
        return col
    }

    private fun refreshSettingsControls() {
        val states = mapOf("sound" to soundOn, "music" to musicOn, "vibration" to vibOn)
        for ((kind, view) in toggleCircles) {
            val on = states[kind] ?: true
            view.background = if (on)
                bevelBg(this, GC.GREEN_L, GC.GREEN, GC.GREEN_D, 36f, 6f,
                    Color.rgb(90, 170, 255))
            else
                bevelBg(this, Color.rgb(190, 200, 215), Color.rgb(140, 152, 172),
                    Color.rgb(105, 116, 135), 36f, 6f, Color.rgb(90, 170, 255))
            view.alpha = if (on) 1f else 0.75f
        }
        if (::themePill.isInitialized) {
            themePill.background = if (darkTheme)
                bevelBg(this, Color.rgb(90, 110, 190), Color.rgb(55, 72, 150),
                    Color.rgb(35, 48, 105), 24f, 5f)
            else bevelBg(this, GC.ORANGE_L, GC.ORANGE, GC.ORANGE_D, 24f, 5f)
            themePillLabel.text = if (darkTheme) "Dark" else "Bright"
            themePillIcon.kind = if (darkTheme) "moon" else "sun"
            themePillIcon.invalidate()
        }
        if (::comboSwitch.isInitialized) {
            comboSwitch.background = if (comboOn)
                bevelBg(this, GC.GREEN_L, GC.GREEN, GC.GREEN_D, 24f, 5f)
            else bevelBg(this, Color.rgb(190, 200, 215), Color.rgb(140, 152, 172),
                Color.rgb(105, 116, 135), 24f, 5f)
            comboSwitchLabel.text = if (comboOn) "ON" else "OFF"
            val kp = comboKnob.layoutParams as FrameLayout.LayoutParams
            kp.gravity = Gravity.CENTER_VERTICAL or
                (if (comboOn) Gravity.END else Gravity.START)
            kp.marginStart = dp(5); kp.marginEnd = dp(5)
            comboKnob.layoutParams = kp
        }
    }

    /** Chunky blue panel + orange plaque + red X. Returns overlay to card. */
    private fun panelOverlay(title: String,
                             plaqueRef: ((TextView) -> Unit)? = null,
                             onClose: () -> Unit):
            Pair<FrameLayout, LinearLayout> {
        val overlay = FrameLayout(this)
        overlay.setBackgroundColor(Color.argb(150, 8, 16, 48))
        overlay.visibility = View.GONE
        overlay.isClickable = true
        val wrap = FrameLayout(this)
        val card = LinearLayout(this)
        card.orientation = LinearLayout.VERTICAL
        card.gravity = Gravity.CENTER_HORIZONTAL
        card.background = panelBg(this)
        card.setPadding(dp(18), dp(44), dp(18), dp(20))
        val cardP = FrameLayout.LayoutParams(dp(340), FrameLayout.LayoutParams.WRAP_CONTENT)
        cardP.gravity = Gravity.CENTER
        cardP.topMargin = dp(26)
        wrap.addView(card, cardP)
        val plaque = gameText(this, title, 25f)
        plaque.background = plaqueBg(this)
        plaque.setPadding(dp(30), dp(10), dp(30), dp(14))
        val plaqueP = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT)
        plaqueP.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        wrap.addView(plaque, plaqueP)
        plaqueRef?.invoke(plaque)
        val close = iconButton("x", 46, "red") { onClose() }
        val closeP = FrameLayout.LayoutParams(dp(46), dp(46))
        closeP.gravity = Gravity.TOP or Gravity.END
        closeP.topMargin = dp(14); closeP.marginEnd = dp(2)
        wrap.addView(close, closeP)
        val wrapP = FrameLayout.LayoutParams(dp(360), FrameLayout.LayoutParams.WRAP_CONTENT)
        wrapP.gravity = Gravity.CENTER
        overlay.addView(wrap, wrapP)
        return overlay to card
    }

    private fun panelButton(label: String, style: String, onClick: () -> Unit): ChunkyButton {
        val b = ChunkyButton(this)
        b.text = label; b.textSize = 20f
        when (style) {
            "green" -> b.green(); "red" -> b.red(); "orange" -> b.orange()
            "purple" -> b.purple(); else -> b.blue()
        }
        b.setOnClickListener { playSound("click"); onClick() }
        val p = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(60))
        p.topMargin = dp(12)
        b.layoutParams = p
        return b
    }

    private fun settingsControlsCard(): LinearLayout {
        val inner = LinearLayout(this)
        inner.orientation = LinearLayout.VERTICAL
        inner.background = creamCardBg(this)
        inner.setPadding(dp(16), dp(16), dp(16), dp(14))
        // 3 circular toggles
        val toggles = LinearLayout(this)
        toggles.orientation = LinearLayout.HORIZONTAL
        toggles.gravity = Gravity.CENTER
        toggles.background = bevelBg(this, Color.rgb(255, 246, 220),
            Color.rgb(250, 232, 190), Color.rgb(232, 205, 155), 20f, 4f)
        toggles.setPadding(dp(8), dp(12), dp(8), dp(10))
        val t1 = circleToggle("sound", "speaker") {
            soundOn = !soundOn; saveProgress(); refreshSettingsControls()
            if (soundOn) playSound("click")
        }
        val t2 = circleToggle("music", "music") {
            musicOn = !musicOn; saveProgress(); refreshSettingsControls(); updateMusic()
            playSound("click")
        }
        val t3 = circleToggle("vibration", "vibrate") {
            vibOn = !vibOn; saveProgress(); refreshSettingsControls()
            if (vibOn) vibrate(40)
            playSound("click")
        }
        for (t in listOf(t1, t2, t3))
            toggles.addView(t, LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        inner.addView(toggles)
        // Theme row
        val themeRow = LinearLayout(this)
        themeRow.orientation = LinearLayout.HORIZONTAL
        themeRow.gravity = Gravity.CENTER_VERTICAL
        themeRow.setPadding(dp(4), dp(16), dp(4), dp(6))
        themeRow.addView(gameText(this, "Theme", 19f, color = GC.NAVY,
            gravity = Gravity.START, outline = Color.argb(40, 18, 42, 110)),
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        themePill = LinearLayout(this)
        themePill.orientation = LinearLayout.HORIZONTAL
        themePill.gravity = Gravity.CENTER_VERTICAL
        themePill.setPadding(dp(6), dp(4), dp(16), dp(6))
        themePillIcon = IconView(this, "sun")
        themePill.addView(themePillIcon, LinearLayout.LayoutParams(dp(34), dp(34)))
        themePillLabel = gameText(this, "Bright", 16f)
        themePillLabel.setPadding(dp(6), 0, 0, 0)
        themePill.addView(themePillLabel)
        themePill.isClickable = true
        themePill.setOnClickListener {
            darkTheme = !darkTheme
            renderer.darkTheme = darkTheme
            saveProgress(); refreshSettingsControls(); playSound("click")
            showToast(if (darkTheme) "Dark theme: evening workshop"
                      else "Bright theme: light blue workshop")
        }
        themeRow.addView(themePill, LinearLayout.LayoutParams(dp(132), dp(48)))
        inner.addView(themeRow)
        // divider
        val div = View(this); div.setBackgroundColor(Color.rgb(235, 215, 175))
        inner.addView(div, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(2)))
        // Combo row
        val comboRow = LinearLayout(this)
        comboRow.orientation = LinearLayout.HORIZONTAL
        comboRow.gravity = Gravity.CENTER_VERTICAL
        comboRow.setPadding(dp(4), dp(12), dp(4), dp(4))
        comboRow.addView(gameText(this, "Combo", 19f, color = GC.NAVY,
            gravity = Gravity.START, outline = Color.argb(40, 18, 42, 110)))
        val help = gameText(this, "?", 15f)
        help.background = bevelBg(this, GC.BLUE_L, GC.BLUE, GC.BLUE_D, 14f, 3f)
        help.isClickable = true
        help.setOnClickListener {
            playSound("click")
            showToast("Combo: screws straight into boxes in a row build a streak. " +
                "Every 5 in a row = +${ComboTracker.BONUS_COINS} coins. Tray breaks it.")
        }
        val helpP = LinearLayout.LayoutParams(dp(28), dp(28)); helpP.marginStart = dp(10)
        comboRow.addView(help, helpP)
        comboRow.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        comboSwitch = FrameLayout(this)
        comboSwitchLabel = gameText(this, "ON", 16f)
        val labelP = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT)
        labelP.gravity = Gravity.CENTER
        comboSwitch.addView(comboSwitchLabel, labelP)
        comboKnob = View(this)
        comboKnob.background = bevelBg(this, Color.WHITE, Color.rgb(225, 238, 252),
            Color.rgb(170, 190, 215), 19f, 3f)
        val knobP = FrameLayout.LayoutParams(dp(38), dp(38))
        knobP.gravity = Gravity.CENTER_VERTICAL or Gravity.END
        knobP.marginEnd = dp(5)
        comboSwitch.addView(comboKnob, knobP)
        comboSwitch.isClickable = true
        comboSwitch.setOnClickListener {
            comboOn = !comboOn
            combo.enabled = comboOn
            if (!comboOn) combo.reset()
            saveProgress(); refreshSettingsControls(); playSound("click")
            updateComboLabel()
        }
        comboRow.addView(comboSwitch, LinearLayout.LayoutParams(dp(104), dp(48)))
        inner.addView(comboRow)
        return inner
    }

    private lateinit var colorblindSwitch: FrameLayout
    private lateinit var colorblindLabel: TextView
    private lateinit var colorblindKnob: View
    private val screwModeCards = mutableMapOf<Int, FrameLayout>()

    private fun pillSwitch(on: Boolean): Triple<FrameLayout, TextView, View> {
        val sw = FrameLayout(this)
        val label = gameText(this, if (on) "ON" else "OFF", 16f)
        val lp = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT)
        lp.gravity = Gravity.CENTER
        sw.addView(label, lp)
        val knob = View(this)
        knob.background = bevelBg(this, Color.WHITE, Color.rgb(225, 238, 252),
            Color.rgb(170, 190, 215), 19f, 3f)
        val kp = FrameLayout.LayoutParams(dp(38), dp(38))
        kp.gravity = Gravity.CENTER_VERTICAL or (if (on) Gravity.END else Gravity.START)
        kp.marginStart = dp(5); kp.marginEnd = dp(5)
        sw.addView(knob, kp)
        sw.background = if (on) bevelBg(this, GC.GREEN_L, GC.GREEN, GC.GREEN_D, 24f, 5f)
            else bevelBg(this, Color.rgb(190, 200, 215), Color.rgb(140, 152, 172),
                Color.rgb(105, 116, 135), 24f, 5f)
        return Triple(sw, label, knob)
    }

    private fun refreshColorblindSwitch() {
        if (!::colorblindSwitch.isInitialized) return
        colorblindSwitch.background = if (colorblindOn)
            bevelBg(this, GC.GREEN_L, GC.GREEN, GC.GREEN_D, 24f, 5f)
        else bevelBg(this, Color.rgb(190, 200, 215), Color.rgb(140, 152, 172),
            Color.rgb(105, 116, 135), 24f, 5f)
        colorblindLabel.text = if (colorblindOn) "ON" else "OFF"
        val kp = colorblindKnob.layoutParams as FrameLayout.LayoutParams
        kp.gravity = Gravity.CENTER_VERTICAL or
            (if (colorblindOn) Gravity.END else Gravity.START)
        kp.marginStart = dp(5); kp.marginEnd = dp(5)
        colorblindKnob.layoutParams = kp
        for ((style, card) in screwModeCards) {
            card.background = if (style == screwStyle)
                bevelBg(this, Color.rgb(170, 245, 130), Color.rgb(95, 210, 70),
                    GC.GREEN_D, 20f, 6f)
            else bevelBg(this, Color.rgb(70, 120, 210), Color.rgb(45, 92, 180),
                Color.rgb(30, 64, 135), 20f, 6f)
        }
    }

    private fun buildSettings(): View {
        val frame = FrameLayout(this)
        frame.setBackgroundColor(Color.rgb(28, 62, 140))
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        val titleBar = LinearLayout(this)
        titleBar.orientation = LinearLayout.HORIZONTAL
        titleBar.gravity = Gravity.CENTER_VERTICAL
        titleBar.background = bevelBg(this, GC.BLUE_L, GC.BLUE, GC.BLUE_D, 0f, 5f)
        titleBar.setPadding(dp(16), dp(14), dp(16), dp(16))
        titleBar.addView(gameText(this, "Settings", 26f),
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        titleBar.addView(iconButton("x", 46, "red") { showScreen("home") },
            LinearLayout.LayoutParams(dp(46), dp(46)))
        col.addView(titleBar)

        val scroll = ScrollView(this)
        val body = LinearLayout(this)
        body.orientation = LinearLayout.VERTICAL
        body.setPadding(dp(16), dp(16), dp(16), dp(18))

        fun section(): LinearLayout {
            val s = LinearLayout(this)
            s.orientation = LinearLayout.VERTICAL
            s.background = bevelBg(this, Color.rgb(84, 150, 235), Color.rgb(52, 112, 205),
                Color.rgb(34, 78, 160), 24f, 6f)
            s.setPadding(dp(16), dp(16), dp(16), dp(16))
            val p = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT)
            p.bottomMargin = dp(16)
            s.layoutParams = p
            body.addView(s)
            return s
        }

        // toggles + colorblind + combo + theme
        val s1 = section()
        val toggles = LinearLayout(this)
        toggles.orientation = LinearLayout.HORIZONTAL
        toggles.gravity = Gravity.CENTER
        val t1 = circleToggle("sound", "speaker") {
            soundOn = !soundOn; saveProgress(); refreshSettingsControls()
            if (soundOn) playSound("click")
        }
        val t2 = circleToggle("music", "music") {
            musicOn = !musicOn; saveProgress(); refreshSettingsControls(); updateMusic()
            playSound("click")
        }
        val t3 = circleToggle("vibration", "vibrate") {
            vibOn = !vibOn; saveProgress(); refreshSettingsControls()
            if (vibOn) vibrate(40); playSound("click")
        }
        for (t in listOf(t1, t2, t3))
            toggles.addView(t, LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        s1.addView(toggles)
        fun divider(parent: LinearLayout) {
            val d = View(this); d.setBackgroundColor(Color.argb(90, 255, 255, 255))
            val p = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(2))
            p.topMargin = dp(14); p.bottomMargin = dp(6)
            parent.addView(d, p)
        }
        divider(s1)
        // Colorblind row
        val cbRow = LinearLayout(this)
        cbRow.orientation = LinearLayout.HORIZONTAL
        cbRow.gravity = Gravity.CENTER_VERTICAL
        cbRow.setPadding(dp(2), dp(8), dp(2), dp(4))
        cbRow.addView(gameText(this, "Colorblind", 19f, gravity = Gravity.START),
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        val (cbSw, cbLabel, cbKnob) = pillSwitch(colorblindOn)
        colorblindSwitch = cbSw; colorblindLabel = cbLabel; colorblindKnob = cbKnob
        cbSw.isClickable = true
        cbSw.setOnClickListener {
            colorblindOn = !colorblindOn
            renderer.showSymbols = colorblindOn
            saveProgress(); refreshColorblindSwitch(); playSound("click")
            showToast(if (colorblindOn) "Symbols on screws: ON" else "Symbols hidden")
        }
        cbRow.addView(cbSw, LinearLayout.LayoutParams(dp(104), dp(48)))
        s1.addView(cbRow)
        // Combo + Theme rows reuse pause controls card pieces via full card below
        divider(s1)
        val comboTheme = settingsControlsCard()
        // settingsControlsCard is cream; embed only its rows visually by
        // adding as-is (cream inset inside blue section, matches pause style)
        s1.addView(comboTheme)

        // Screw mode
        val s2 = section()
        s2.addView(gameText(this, "Screw mode", 20f, gravity = Gravity.START).apply {
            setPadding(dp(2), 0, 0, dp(12))
        })
        val modeRow = LinearLayout(this)
        modeRow.orientation = LinearLayout.HORIZONTAL
        val modes = listOf(
            Triple(0, "screw_gold", "Classic"),
            Triple(1, "screw_blue", "Threaded"))
        for ((style, icon, name) in modes) {
            val card = FrameLayout(this)
            val inner = LinearLayout(this)
            inner.orientation = LinearLayout.VERTICAL
            inner.gravity = Gravity.CENTER_HORIZONTAL
            inner.background = bevelBg(this, Color.rgb(52, 104, 190),
                Color.rgb(38, 82, 160), Color.rgb(26, 58, 120), 18f, 4f)
            inner.setPadding(dp(8), dp(12), dp(8), dp(10))
            inner.addView(IconView(this, icon), LinearLayout.LayoutParams(dp(84), dp(84)))
            inner.addView(gameText(this, name, 15f))
            val ip = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT)
            ip.setMargins(dp(6), dp(6), dp(6), dp(6))
            card.addView(inner, ip)
            val check = FrameLayout(this)
            check.background = bevelBg(this, GC.GREEN_L, GC.GREEN, GC.GREEN_D, 18f, 3f)
            val civ = IconView(this, "check")
            val civp = FrameLayout.LayoutParams(dp(24), dp(24)); civp.gravity = Gravity.CENTER
            check.addView(civ, civp)
            check.tag = "check"
            val checkP = FrameLayout.LayoutParams(dp(38), dp(38))
            checkP.gravity = Gravity.BOTTOM or Gravity.END
            checkP.marginEnd = dp(4); checkP.bottomMargin = dp(4)
            card.addView(check, checkP)
            screwModeCards[style] = card
            card.isClickable = true
            card.setOnClickListener {
                screwStyle = style
                renderer.screwStyle = style
                saveProgress(); refreshColorblindSwitch(); playSound("booster")
                showToast("$name screws selected")
            }
            val p = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            p.setMargins(dp(5), 0, dp(5), 0)
            modeRow.addView(card, p)
        }
        s2.addView(modeRow)

        // Buttons grid
        fun greenBtn(label: String, onClick: () -> Unit): ChunkyButton {
            val b = ChunkyButton(this)
            b.green(); b.text = label; b.textSize = 18f
            b.setOnClickListener { playSound("click"); onClick() }
            return b
        }
        val btnRow1 = LinearLayout(this); btnRow1.orientation = LinearLayout.HORIZONTAL
        val feedback = greenBtn("FeedBack") {
            openUrl("https://github.com/arybishal/FixItWorkshop/issues")
        }
        val share = greenBtn("SHARE") { shareGame() }
        for (b in listOf(feedback, share)) {
            val p = LinearLayout.LayoutParams(0, dp(60), 1f)
            p.setMargins(dp(5), dp(5), dp(5), dp(5))
            btnRow1.addView(b, p)
        }
        body.addView(btnRow1)
        val btnRow2 = LinearLayout(this); btnRow2.orientation = LinearLayout.HORIZONTAL
        val update = greenBtn("Check for Updates") { manualUpdateCheck() }
        update.textSize = 16f
        val mail = greenBtn("Mail") { openUrl("https://bishalaryal.com.np") }
        for (b in listOf(update, mail)) {
            val p = LinearLayout.LayoutParams(0, dp(60), 1f)
            p.setMargins(dp(5), dp(5), dp(5), dp(5))
            btnRow2.addView(b, p)
        }
        body.addView(btnRow2)

        val version = gameText(this, "Fix-It Workshop v${Updater.CURRENT_VERSION} • Prototype",
            14f, color = Color.rgb(190, 220, 255))
        version.setPadding(0, dp(16), 0, dp(6))
        body.addView(version)
        val links = LinearLayout(this)
        links.orientation = LinearLayout.HORIZONTAL
        links.gravity = Gravity.CENTER
        val privacy = gameText(this, "Privacy Policy", 15f, color = Color.rgb(170, 210, 255))
        privacy.isClickable = true
        privacy.setPadding(dp(16), dp(8), dp(16), dp(8))
        privacy.setOnClickListener {
            playSound("click")
            showInfo("Privacy", PRIVACY_TEXT)
        }
        val terms = gameText(this, "User Agreement", 15f, color = Color.rgb(170, 210, 255))
        terms.isClickable = true
        terms.setPadding(dp(16), dp(8), dp(16), dp(8))
        terms.setOnClickListener {
            playSound("click")
            showInfo("Agreement", TERMS_TEXT)
        }
        links.addView(privacy); links.addView(terms)
        body.addView(links)

        scroll.addView(body)
        col.addView(scroll, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        frame.addView(col, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        refreshSettingsControls()
        refreshColorblindSwitch()
        return frame
    }

    private fun openUrl(url: String) {
        try {
            startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW,
                android.net.Uri.parse(url)))
        } catch (e: Exception) {
            showToast("Could not open link: $url")
        }
    }

    private fun shareGame() {
        try {
            val intent = android.content.Intent(android.content.Intent.ACTION_SEND)
            intent.type = "text/plain"
            intent.putExtra(android.content.Intent.EXTRA_SUBJECT, "Fix-It Workshop")
            intent.putExtra(android.content.Intent.EXTRA_TEXT,
                "Play Fix-It Workshop — a 3D screw puzzle! Unscrew, restore and fill the shelf.\n" +
                "https://github.com/arybishal/FixItWorkshop/releases")
            startActivity(android.content.Intent.createChooser(intent, "Share Fix-It Workshop"))
        } catch (e: Exception) {
            showToast("Sharing is not available on this device.")
        }
    }

    companion object {
        const val PRIVACY_TEXT =
            "Fix-It Workshop — Privacy Policy\n\n" +
            "This prototype works offline. It has no accounts, no ads, no " +
            "in-app purchases and no tracking or analytics.\n\n" +
            "Your progress, coins, boosters and settings are saved only on " +
            "this phone. Deleting the app deletes that save.\n\n" +
            "The only internet use is checking GitHub for a newer version " +
            "when the game opens or when you tap Check for Updates, and " +
            "downloading that update if you choose to install it. " +
            "Feedback, Share and Mail buttons open your browser or share " +
            "apps only when you tap them.\n\n" +
            "If a future version adds ads, purchases or accounts, this " +
            "policy will be updated before those features are enabled."
        const val TERMS_TEXT =
            "Fix-It Workshop — User Agreement\n\n" +
            "This is a prototype provided as-is for testing. Gameplay, " +
            "levels, coins and boosters may change between versions.\n\n" +
            "Coins and boosters are virtual items inside the game. They " +
            "have no real-money value and cannot be exchanged or refunded.\n\n" +
            "Please do not redistribute modified copies of the game as " +
            "your own. Feedback is welcome through the FeedBack button.\n\n" +
            "By playing you agree to use the game fairly and not to " +
            "attempt to break its update or save systems."
    }

    // ---------------- Shop (honest coin economy) ----------------
    private val boosterDefs = listOf(
        Triple("slot", "Extra Slot", "One more tray slot"),
        Triple("box", "Extra Box", "Open the next colour box"),
        Triple("hammer", "Hammer", "Remove any screw, even covered"),
        Triple("shuffle", "Shuffle", "Shuffle remaining screw colours"))
    private val boosterIcons = mapOf(
        "slot" to "slot", "box" to "box", "hammer" to "hammer", "shuffle" to "shuffle")

    // Piggy bank: +10 per level win, cap 200, claim free anytime.
    private var piggyCoins = 0
    private var lastDailyClaim = ""
    private var teamBonusClaimed = false

    private fun todayKey(): String =
        java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
            .format(java.util.Date())

    private class AwningView(context: Context) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        override fun onDraw(canvas: Canvas) {
            val stripes = 7
            val sw = width.toFloat() / stripes
            for (i in 0 until stripes) {
                paint.color = if (i % 2 == 0) Color.rgb(232, 48, 64) else Color.rgb(250, 246, 240)
                val path = android.graphics.Path()
                path.moveTo(i * sw, 0f)
                path.lineTo((i + 1) * sw, 0f)
                path.lineTo((i + 1) * sw, height * 0.72f)
                path.arcTo(i * sw, height * 0.72f - sw / 2, (i + 1) * sw,
                    height * 0.72f + sw / 2, 0f, 180f, false)
                path.close()
                canvas.drawPath(path, paint)
                paint.color = Color.argb(45, 0, 0, 0)
                canvas.drawRect((i + 1) * sw - 3f, 0f, (i + 1) * sw, height * 0.72f, paint)
            }
        }
    }

    private fun buildShop(): View {
        val frame = FrameLayout(this)
        frame.setBackgroundColor(Color.rgb(28, 62, 140))
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        val header = FrameLayout(this)
        header.addView(AwningView(this), FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, dp(86)))
        val title = gameText(this, "SHOP", 30f)
        val titleP = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT)
        titleP.gravity = Gravity.CENTER
        header.addView(title, titleP)
        val (pill, label) = coinPillView(null)
        shopCoins = label
        val pillP = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT)
        pillP.gravity = Gravity.CENTER_VERTICAL or Gravity.END
        pillP.marginEnd = dp(14)
        header.addView(pill, pillP)
        col.addView(header, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(86)))
        val scroll = ScrollView(this)
        shopList = LinearLayout(this)
        shopList.orientation = LinearLayout.VERTICAL
        shopList.setPadding(dp(14), dp(14), dp(14), dp(14))
        scroll.addView(shopList)
        col.addView(scroll, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        col.addView(bottomNav("shop"), LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(86)))
        frame.addView(col, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        return frame
    }

    private fun shopCard(top: Int, bottom: Int, bevel: Int): LinearLayout {
        val card = LinearLayout(this)
        card.orientation = LinearLayout.VERTICAL
        card.background = bevelBg(this, top, bottom, bevel, 24f, 7f,
            Color.rgb(255, 196, 64))
        card.setPadding(dp(14), dp(12), dp(14), dp(14))
        val p = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT)
        p.bottomMargin = dp(16)
        card.layoutParams = p
        return card
    }

    private fun refreshShop() {
        updateCoinLabels()
        shopList.removeAllViews()

        // --- Piggy Bank ---
        val piggy = shopCard(Color.rgb(178, 92, 245), Color.rgb(128, 55, 215),
            Color.rgb(95, 38, 170))
        piggy.addView(gameText(this, "PIGGY BANK", 22f, gravity = Gravity.START))
        val pigRow = LinearLayout(this)
        pigRow.orientation = LinearLayout.HORIZONTAL
        pigRow.gravity = Gravity.CENTER_VERTICAL
        pigRow.addView(IconView(this, "coin"), LinearLayout.LayoutParams(dp(74), dp(74)))
        val pigMid = LinearLayout(this)
        pigMid.orientation = LinearLayout.VERTICAL
        pigMid.setPadding(dp(10), 0, dp(10), 0)
        val bar = GameProgress(this)
        bar.fraction = piggyCoins / 200f
        pigMid.addView(bar, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(26)))
        pigMid.addView(gameText(this,
            "$piggyCoins / 200 coins  •  +10 every level win", 14f,
            gravity = Gravity.START).apply { setPadding(0, dp(6), 0, 0) })
        pigRow.addView(pigMid, LinearLayout.LayoutParams(0,
            LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        piggy.addView(pigRow)
        val claim = ChunkyButton(this)
        claim.green(); claim.textSize = 18f
        claim.text = if (piggyCoins > 0) "Claim $piggyCoins coins FREE"
                     else "Win a level to fill the piggy"
        claim.isEnabled = piggyCoins > 0
        claim.alpha = if (piggyCoins > 0) 1f else 0.6f
        claim.setOnClickListener {
            if (piggyCoins <= 0) return@setOnClickListener
            val amount = piggyCoins
            piggyCoins = 0
            wallet.earn(amount)
            saveProgress(); playSound("win"); vibrate(40)
            coinFlyAnimation()
            showToast("Piggy bank claimed: +$amount coins!")
            refreshShop()
        }
        val claimP = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(56))
        claimP.topMargin = dp(10)
        piggy.addView(claim, claimP)
        shopList.addView(piggy)

        // --- Daily free coins ---
        val daily = shopCard(Color.rgb(150, 205, 255), Color.rgb(95, 165, 245),
            Color.rgb(60, 120, 205))
        val dailyRow = LinearLayout(this)
        dailyRow.orientation = LinearLayout.HORIZONTAL
        dailyRow.gravity = Gravity.CENTER_VERTICAL
        dailyRow.addView(IconView(this, "coin"), LinearLayout.LayoutParams(dp(56), dp(56)))
        val dailyTexts = LinearLayout(this)
        dailyTexts.orientation = LinearLayout.VERTICAL
        dailyTexts.setPadding(dp(10), 0, dp(8), 0)
        dailyTexts.addView(gameText(this, "Daily FREE coins", 18f, gravity = Gravity.START))
        val claimedToday = lastDailyClaim == todayKey()
        dailyTexts.addView(gameText(this,
            if (claimedToday) "Claimed today — come back tomorrow"
            else "50 coins, once every day", 13.5f, gravity = Gravity.START))
        dailyRow.addView(dailyTexts, LinearLayout.LayoutParams(0,
            LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        val freeBtn = ChunkyButton(this)
        freeBtn.orange(); freeBtn.textSize = 18f
        freeBtn.text = if (claimedToday) "Claimed" else "FREE 50"
        freeBtn.isEnabled = !claimedToday
        freeBtn.alpha = if (claimedToday) 0.6f else 1f
        freeBtn.setOnClickListener {
            if (lastDailyClaim == todayKey()) return@setOnClickListener
            lastDailyClaim = todayKey()
            wallet.earn(50)
            saveProgress(); playSound("win"); vibrate(40)
            coinFlyAnimation()
            showToast("+50 daily coins!")
            refreshShop()
        }
        dailyRow.addView(freeBtn, LinearLayout.LayoutParams(dp(118), dp(54)))
        daily.addView(dailyRow)
        shopList.addView(daily)

        // --- Booster bundles (coins, true discount math) ---
        // Single prices: slot 100, box 150, hammer 120, shuffle 100 = 470 per set.
        val bundles = listOf(
            Triple("Starter Bundle", 1, 399),
            Triple("Mega Bundle", 3, 999),
            Triple("Giant Bundle", 6, 1699))
        for ((name, sets, price) in bundles) {
            val singleTotal = 470 * sets
            val off = ((singleTotal - price) * 100 / singleTotal)
            val card = shopCard(Color.rgb(150, 205, 255), Color.rgb(95, 165, 245),
                Color.rgb(60, 120, 205))
            val topRow = LinearLayout(this)
            topRow.orientation = LinearLayout.HORIZONTAL
            topRow.gravity = Gravity.CENTER_VERTICAL
            val pile = LinearLayout(this)
            pile.orientation = LinearLayout.VERTICAL
            pile.gravity = Gravity.CENTER_HORIZONTAL
            pile.addView(IconView(this, "coin"), LinearLayout.LayoutParams(dp(64), dp(64)))
            pile.addView(gameText(this, "x$sets each", 15f))
            topRow.addView(pile, LinearLayout.LayoutParams(dp(96),
                LinearLayout.LayoutParams.WRAP_CONTENT))
            val icons = GridLayout(this)
            icons.columnCount = 2
            for ((kind, _, _) in boosterDefs) {
                val cell = LinearLayout(this)
                cell.orientation = LinearLayout.HORIZONTAL
                cell.gravity = Gravity.CENTER_VERTICAL
                cell.background = bevelBg(this, Color.argb(120, 255, 255, 255),
                    Color.argb(80, 220, 240, 255), Color.argb(80, 150, 190, 230), 14f, 3f)
                cell.setPadding(dp(6), dp(4), dp(8), dp(4))
                cell.addView(IconView(this, boosterIcons[kind] ?: "box"),
                    LinearLayout.LayoutParams(dp(38), dp(38)))
                cell.addView(gameText(this, "x$sets", 15f, color = GC.NAVY,
                    outline = Color.argb(40, 18, 42, 110)))
                val cp = GridLayout.LayoutParams()
                cp.width = 0; cp.height = dp(50)
                cp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                cp.setMargins(dp(4), dp(4), dp(4), dp(4))
                icons.addView(cell, cp)
            }
            topRow.addView(icons, LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            card.addView(topRow)
            val bottomRow = LinearLayout(this)
            bottomRow.orientation = LinearLayout.HORIZONTAL
            bottomRow.gravity = Gravity.CENTER_VERTICAL
            bottomRow.setPadding(dp(2), dp(10), 0, 0)
            val nameCol = LinearLayout(this)
            nameCol.orientation = LinearLayout.VERTICAL
            nameCol.addView(gameText(this, name, 19f, gravity = Gravity.START))
            nameCol.addView(gameText(this,
                "Worth $singleTotal coins singly • save $off%", 13f,
                gravity = Gravity.START, color = Color.rgb(230, 245, 255)))
            bottomRow.addView(nameCol, LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            val buy = ChunkyButton(this)
            buy.green(); buy.text = "$price coins"; buy.textSize = 17f
            buy.setOnClickListener {
                playSound("click")
                confirmSpend(name, price) {
                    for ((kind, _, _) in boosterDefs)
                        wallet.boosters[kind] = wallet.boosterCount(kind) + sets
                    saveProgress(); playSound("booster"); vibrate(40)
                    showToast("$name added: $sets of every booster!")
                    refreshShop()
                }
            }
            bottomRow.addView(buy, LinearLayout.LayoutParams(dp(138), dp(56)))
            card.addView(bottomRow)
            shopList.addView(card)
        }

        // --- Single boosters ---
        shopList.addView(gameText(this, "Single Boosters", 20f,
            gravity = Gravity.START).apply { setPadding(dp(4), dp(2), 0, dp(10)) })
        for ((kind, name, desc) in boosterDefs) {
            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            row.gravity = Gravity.CENTER_VERTICAL
            row.background = creamCardBg(this)
            row.setPadding(dp(12), dp(10), dp(12), dp(12))
            val badge = FrameLayout(this)
            badge.addView(StarburstView(this, Color.rgb(255, 240, 200)),
                FrameLayout.LayoutParams(dp(70), dp(70)))
            val iv = IconView(this, boosterIcons[kind] ?: "box")
            val ivp = FrameLayout.LayoutParams(dp(50), dp(50)); ivp.gravity = Gravity.CENTER
            badge.addView(iv, ivp)
            row.addView(badge, LinearLayout.LayoutParams(dp(70), dp(70)))
            val texts = LinearLayout(this)
            texts.orientation = LinearLayout.VERTICAL
            texts.setPadding(dp(10), 0, dp(8), 0)
            texts.addView(gameText(this, name, 17f, color = GC.NAVY,
                gravity = Gravity.START, outline = Color.argb(40, 18, 42, 110)))
            texts.addView(gameText(this, desc, 13f, color = Color.rgb(110, 120, 150),
                gravity = Gravity.START, outline = Color.TRANSPARENT))
            texts.addView(gameText(this, "You have: ${wallet.boosterCount(kind)} free",
                13f, color = Color.rgb(70, 160, 60), gravity = Gravity.START,
                outline = Color.TRANSPARENT))
            row.addView(texts, LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            val cost = Wallet.BOOSTER_COSTS[kind] ?: 0
            val buy = ChunkyButton(this)
            buy.green(); buy.text = "$cost"; buy.textSize = 17f
            buy.setOnClickListener {
                playSound("click")
                if (wallet.spend(cost)) {
                    wallet.boosters[kind] = wallet.boosterCount(kind) + 1
                    saveProgress(); playSound("booster"); vibrate(30)
                    showToast("$name added. You have ${wallet.boosterCount(kind)} free.")
                    refreshShop()
                } else {
                    playSound("denied")
                    showToast("Need $cost coins. You have ${wallet.coins}.")
                }
            }
            row.addView(buy, LinearLayout.LayoutParams(dp(82), dp(54)))
            val p = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT)
            p.bottomMargin = dp(12)
            shopList.addView(row, p)
        }

        // --- Coin packs: future, honestly disabled ---
        shopList.addView(gameText(this, "Coin Packs", 20f,
            gravity = Gravity.START).apply { setPadding(dp(4), dp(8), 0, dp(4)) })
        shopList.addView(gameText(this,
            "Coming with the Play Store launch — not for sale in this prototype.",
            13.5f, gravity = Gravity.START, color = Color.rgb(190, 220, 255)).apply {
            setPadding(dp(4), 0, 0, dp(12))
        })
        val packs = listOf(250, 750, 1650, 5000, 12000, 25000)
        var packRow: LinearLayout? = null
        packs.forEachIndexed { idx, amount ->
            if (idx % 3 == 0) {
                packRow = LinearLayout(this)
                packRow!!.orientation = LinearLayout.HORIZONTAL
                shopList.addView(packRow)
            }
            val card = LinearLayout(this)
            card.orientation = LinearLayout.VERTICAL
            card.gravity = Gravity.CENTER_HORIZONTAL
            card.background = bevelBg(this, Color.rgb(150, 205, 255),
                Color.rgb(95, 165, 245), Color.rgb(60, 120, 205), 20f, 6f,
                Color.rgb(255, 196, 64))
            card.setPadding(dp(6), dp(12), dp(6), dp(10))
            card.alpha = 0.75f
            card.addView(IconView(this, "coin"), LinearLayout.LayoutParams(dp(52), dp(52)))
            card.addView(gameText(this, "$amount", 19f))
            val soon = gameText(this, "Coming soon", 13f)
            soon.background = bevelBg(this, Color.rgb(190, 200, 215),
                Color.rgb(140, 152, 172), Color.rgb(105, 116, 135), 14f, 4f)
            soon.setPadding(dp(10), dp(6), dp(10), dp(8))
            val soonP = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT)
            soonP.topMargin = dp(8)
            card.addView(soon, soonP)
            card.isClickable = true
            card.setOnClickListener {
                playSound("click")
                showToast("Coin packs arrive with the Play Store launch. " +
                    "Earn coins by winning levels for now!")
            }
            val p = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            p.setMargins(dp(5), dp(5), dp(5), dp(5))
            packRow!!.addView(card, p)
        }
    }

    private var pendingConfirm: (() -> Unit)? = null
    private lateinit var confirmOverlay: FrameLayout
    private lateinit var confirmText: TextView
    private fun buildConfirmOverlay(): FrameLayout {
        lateinit var overlayRef: FrameLayout
        val (overlay, card) = panelOverlay("Confirm") {
            overlayRef.visibility = View.GONE
        }
        overlayRef = overlay
        val inner = LinearLayout(this)
        inner.orientation = LinearLayout.VERTICAL
        inner.gravity = Gravity.CENTER_HORIZONTAL
        inner.background = creamCardBg(this)
        inner.setPadding(dp(16), dp(18), dp(16), dp(16))
        inner.addView(IconView(this, "coin"), LinearLayout.LayoutParams(dp(72), dp(72)))
        confirmText = gameText(this, "", 17f, color = GC.NAVY,
            outline = Color.argb(40, 18, 42, 110))
        confirmText.setPadding(0, dp(12), 0, dp(2))
        inner.addView(confirmText)
        card.addView(inner)
        card.addView(panelButton("Buy", "green") {
            overlay.visibility = View.GONE
            pendingConfirm?.invoke()
            pendingConfirm = null
        })
        card.addView(panelButton("Cancel", "red") {
            overlay.visibility = View.GONE
            pendingConfirm = null
        })
        return overlay
    }

    private fun confirmSpend(name: String, price: Int, action: () -> Unit) {
        if (wallet.coins < price) {
            playSound("denied")
            showToast("Need $price coins for $name. You have ${wallet.coins}.")
            return
        }
        confirmText.text = "Buy $name for $price coins?\nBalance after: ${wallet.coins - price} coins"
        pendingConfirm = {
            if (wallet.spend(price)) action()
            else showToast("Not enough coins.")
        }
        confirmOverlay.visibility = View.VISIBLE
    }

    // ---------------- Team (honest future feature) ----------------
    private lateinit var teamView: View
    private lateinit var teamList: LinearLayout
    private fun buildTeam(): View {
        val frame = FrameLayout(this)
        frame.setBackgroundColor(Color.rgb(28, 62, 140))
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        val titleBar = LinearLayout(this)
        titleBar.orientation = LinearLayout.HORIZONTAL
        titleBar.gravity = Gravity.CENTER_VERTICAL
        titleBar.background = bevelBg(this, GC.BLUE_L, GC.BLUE, GC.BLUE_D, 0f, 5f)
        titleBar.setPadding(dp(16), dp(14), dp(16), dp(16))
        titleBar.addView(gameText(this, "Team", 26f),
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        titleBar.addView(iconButton("x", 46, "red") { showScreen("home") },
            LinearLayout.LayoutParams(dp(46), dp(46)))
        col.addView(titleBar)
        val scroll = ScrollView(this)
        teamList = LinearLayout(this)
        teamList.orientation = LinearLayout.VERTICAL
        teamList.setPadding(dp(16), dp(16), dp(16), dp(16))
        scroll.addView(teamList)
        col.addView(scroll, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        col.addView(bottomNav("team"), LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(86)))
        frame.addView(col, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        return frame
    }

    private fun refreshTeam() {
        teamList.removeAllViews()
        val done = completed.size
        val remaining = (10 - done).coerceAtLeast(0)
        val card = LinearLayout(this)
        card.orientation = LinearLayout.VERTICAL
        card.background = bevelBg(this, Color.rgb(84, 150, 235), Color.rgb(52, 112, 205),
            Color.rgb(34, 78, 160), 26f, 7f)
        card.setPadding(dp(14), dp(14), dp(14), dp(18))
        val crewWrap = FrameLayout(this)
        val crew = ImageView(this)
        crew.setImageResource(R.drawable.team_crew)
        crew.scaleType = ImageView.ScaleType.CENTER_CROP
        crewWrap.addView(crew, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, dp(300)))
        val headline = gameText(this,
            if (remaining > 0) "Complete $remaining more level${if (remaining == 1) "" else "s"} to unlock Teams!"
            else "You finished all 10 levels — Teams are coming!",
            19f)
        headline.background = bevelBg(this, Color.argb(190, 24, 64, 170),
            Color.argb(190, 16, 44, 130), Color.argb(190, 10, 30, 90), 16f, 4f)
        headline.setPadding(dp(14), dp(8), dp(14), dp(10))
        val headP = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.WRAP_CONTENT)
        headP.gravity = Gravity.TOP
        headP.setMargins(dp(10), dp(10), dp(10), 0)
        crewWrap.addView(headline, headP)
        card.addView(crewWrap)
        val bar = GameProgress(this)
        bar.fraction = done / 10f
        val barP = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(28))
        barP.topMargin = dp(16)
        card.addView(bar, barP)
        card.addView(gameText(this, "$done / 10 levels completed", 15f).apply {
            setPadding(0, dp(8), 0, dp(4))
        })
        if (remaining == 0 && !teamBonusClaimed) {
            val claim = ChunkyButton(this)
            claim.green(); claim.textSize = 18f
            claim.text = "Claim milestone bonus: 100 coins"
            claim.setOnClickListener {
                if (teamBonusClaimed) return@setOnClickListener
                teamBonusClaimed = true
                wallet.earn(100)
                saveProgress(); playSound("win"); vibrate(50)
                coinFlyAnimation()
                showToast("Milestone bonus claimed: +100 coins!")
                refreshTeam()
            }
            val claimP = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(58))
            claimP.topMargin = dp(10)
            card.addView(claim, claimP)
        }
        card.addView(gameText(this,
            "Creating or joining a team will allow you to:", 17f).apply {
            setPadding(0, dp(16), 0, dp(10))
        })
        val benefits = listOf(
            "coin" to "Claim free coins with your crew",
            "shelf" to "Collaborate to earn rewards together",
            "trophy" to "Team events and shared goals")
        for ((icon, text) in benefits) {
            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            row.gravity = Gravity.CENTER_VERTICAL
            row.setPadding(dp(18), dp(5), dp(10), dp(5))
            row.addView(IconView(this, icon), LinearLayout.LayoutParams(dp(42), dp(42)))
            row.addView(gameText(this, text, 16f, gravity = Gravity.START).apply {
                setPadding(dp(12), 0, 0, 0)
            })
            card.addView(row)
        }
        val coming = gameText(this,
            "Coming in the full version — Teams need online accounts,\n" +
            "so they are not in this offline prototype yet.",
            14f, color = Color.rgb(255, 230, 150))
        coming.setPadding(dp(8), dp(16), dp(8), dp(2))
        card.addView(coming)
        teamList.addView(card)
    }

    // ---------------- Game screen ----------------
    private lateinit var comboLabel: TextView
    private fun buildGame(): View {
        val frame = FrameLayout(this)
        frame.setBackgroundColor(Color.rgb(168, 214, 250))
        gameGlHolder = FrameLayout(this)
        frame.addView(gameGlHolder, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))

        // top HUD: pause | progress | coins
        val top = LinearLayout(this)
        top.orientation = LinearLayout.HORIZONTAL
        top.gravity = Gravity.CENTER_VERTICAL
        top.setPadding(dp(12), dp(10), dp(12), 0)
        top.addView(iconButton("pause", 52) {
            if (screen == "game") {
                renderer.dimmed = true
                refreshSettingsControls()
                pauseOverlay.visibility = View.VISIBLE
            }
        }, LinearLayout.LayoutParams(dp(52), dp(52)))
        val mid = LinearLayout(this)
        mid.orientation = LinearLayout.VERTICAL
        mid.gravity = Gravity.CENTER_HORIZONTAL
        mid.setPadding(dp(12), 0, dp(12), 0)
        gameTitle = gameText(this, "Lv.1", 15f)
        gameTitle.background = bevelBg(this, GC.GREEN_L, GC.GREEN, GC.GREEN_D, 14f, 4f)
        gameTitle.setPadding(dp(16), dp(3), dp(16), dp(5))
        mid.addView(gameTitle, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        levelProgress = GameProgress(this)
        val progP = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(20))
        progP.topMargin = dp(5)
        mid.addView(levelProgress, progP)
        nextPreview = gameText(this, "", 13f)
        nextPreview.setPadding(0, dp(4), 0, 0)
        mid.addView(nextPreview)
        top.addView(mid, LinearLayout.LayoutParams(0,
            LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        val (pill, coinLabel) = coinPillView(null)
        gameCoins = coinLabel
        top.addView(pill)
        val topP = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.WRAP_CONTENT)
        topP.gravity = Gravity.TOP
        frame.addView(top, topP)

        // screw counter pill (left, under boxes)
        counterPill = gameText(this, "0/0", 15f)
        counterPill.background = bevelBg(this, Color.argb(210, 70, 90, 130),
            Color.argb(210, 50, 68, 105), Color.argb(210, 35, 48, 78), 16f, 4f)
        counterPill.setPadding(dp(14), dp(5), dp(14), dp(7))
        val counterP = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT)
        counterP.gravity = Gravity.TOP or Gravity.START
        counterP.topMargin = dp(196); counterP.marginStart = dp(12)
        frame.addView(counterPill, counterP)

        // combo popup label
        comboLabel = gameText(this, "", 26f, color = Color.rgb(255, 220, 60))
        comboLabel.visibility = View.GONE
        val comboP = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT)
        comboP.gravity = Gravity.CENTER
        comboP.bottomMargin = dp(190)
        frame.addView(comboLabel, comboP)

        // tutorial banner
        tutorialBanner = gameText(this, "", 15f)
        tutorialBanner.background = bevelBg(this, GC.ORANGE_L, GC.ORANGE, GC.ORANGE_D, 16f, 4f)
        tutorialBanner.setPadding(dp(16), dp(8), dp(16), dp(10))
        val tutP = FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT)
        tutP.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        tutP.topMargin = dp(248)
        frame.addView(tutorialBanner, tutP)

        // hammer banner
        hammerBanner = LinearLayout(this)
        hammerBanner.orientation = LinearLayout.HORIZONTAL
        hammerBanner.gravity = Gravity.CENTER_VERTICAL
        hammerBanner.background = bevelBg(this, Color.rgb(255, 230, 160),
            Color.rgb(255, 205, 100), GC.ORANGE_D, 16f, 4f)
        hammerBanner.setPadding(dp(14), dp(6), dp(6), dp(8))
        hammerBanner.addView(gameText(this, "Hammer: tap any screw!", 15f,
            color = GC.NAVY, outline = Color.argb(40, 18, 42, 110)),
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        val cancel = ChunkyButton(this)
        cancel.red(); cancel.text = "Cancel"; cancel.textSize = 14f
        cancel.setOnClickListener { playSound("click"); setHammerMode(false) }
        hammerBanner.addView(cancel, LinearLayout.LayoutParams(dp(88), dp(42)))
        hammerBanner.visibility = View.GONE
        val hbP = FrameLayout.LayoutParams(dp(330), FrameLayout.LayoutParams.WRAP_CONTENT)
        hbP.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        hbP.topMargin = dp(248)
        frame.addView(hammerBanner, hbP)

        // zoom controls (left)
        val zoomCol = LinearLayout(this)
        zoomCol.orientation = LinearLayout.VERTICAL
        zoomCol.gravity = Gravity.CENTER_HORIZONTAL
        zoomCol.addView(iconButton("target", 46) {
            renderer.zoom = 1f; zoomSlider.value = 0.35f; zoomSlider.invalidate()
            showToast("View reset")
        }, LinearLayout.LayoutParams(dp(46), dp(46)))
        val plus = gameText(this, "+", 20f)
        plus.setPadding(0, dp(8), 0, dp(2))
        zoomCol.addView(plus)
        zoomSlider = ZoomSliderView(this)
        zoomSlider.onChange = { v -> renderer.zoom = 0.82f + v * 0.85f }
        zoomCol.addView(zoomSlider, LinearLayout.LayoutParams(dp(44), dp(150)))
        val minus = gameText(this, "−", 20f)
        zoomCol.addView(minus)
        val zoomP = FrameLayout.LayoutParams(dp(56), FrameLayout.LayoutParams.WRAP_CONTENT)
        zoomP.gravity = Gravity.CENTER_VERTICAL or Gravity.START
        zoomP.marginStart = dp(6); zoomP.topMargin = dp(120)
        frame.addView(zoomCol, zoomP)

        // booster bar (bottom)
        val boosters = LinearLayout(this)
        boosters.orientation = LinearLayout.HORIZONTAL
        boosters.setPadding(dp(8), 0, dp(8), dp(12))
        for ((kind, name, _) in boosterDefs) {
            val tile = LinearLayout(this)
            tile.orientation = LinearLayout.VERTICAL
            tile.gravity = Gravity.CENTER
            tile.background = bevelBg(this, GC.BLUE_L, GC.BLUE, GC.BLUE_D, 18f, 6f,
                Color.rgb(170, 215, 255))
            tile.setPadding(dp(2), dp(6), dp(2), dp(6))
            tile.addView(IconView(this, boosterIcons[kind] ?: "box"),
                LinearLayout.LayoutParams(dp(44), dp(44)))
            tile.addView(gameText(this, name.replace("Extra ", "+"), 12f))
            val count = gameText(this, "", 12f, color = Color.rgb(255, 230, 130))
            tile.addView(count)
            boosterTileLabels[kind] = count
            tile.isClickable = true
            tile.setOnClickListener { playSound("click"); onBooster(kind) }
            tile.setOnTouchListener { v, e ->
                when (e.action) {
                    MotionEvent.ACTION_DOWN -> v.animate().scaleX(0.93f).scaleY(0.93f).setDuration(60).start()
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                        v.animate().scaleX(1f).scaleY(1f).setDuration(120).start()
                }
                false
            }
            val p = LinearLayout.LayoutParams(0, dp(96), 1f)
            p.setMargins(dp(4), 0, dp(4), 0)
            boosters.addView(tile, p)
            boosterTiles[kind] = tile
        }
        val boostP = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.WRAP_CONTENT)
        boostP.gravity = Gravity.BOTTOM
        frame.addView(boosters, boostP)
        return frame
    }

    /** Vertical zoom slider with chunky knob. */
    private class ZoomSliderView(context: Context) : View(context) {
        var value: Float = 0.35f
        var onChange: ((Float) -> Unit)? = null
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        override fun onDraw(canvas: Canvas) {
            val cx = width / 2f; val top = height * 0.06f; val bottom = height * 0.94f
            paint.color = Color.argb(110, 30, 60, 120)
            canvas.drawRoundRect(cx - width * 0.16f, top, cx + width * 0.16f, bottom,
                width * 0.16f, width * 0.16f, paint)
            val knobY = bottom - value * (bottom - top)
            paint.shader = android.graphics.LinearGradient(0f, knobY, 0f, bottom,
                GC.GREEN_L, GC.GREEN_D, android.graphics.Shader.TileMode.CLAMP)
            canvas.drawRoundRect(cx - width * 0.16f, knobY, cx + width * 0.16f, bottom,
                width * 0.16f, width * 0.16f, paint)
            paint.shader = android.graphics.RadialGradient(
                cx - width * 0.12f, knobY - width * 0.14f, width * 0.85f,
                Color.rgb(150, 210, 255), GC.BLUE,
                android.graphics.Shader.TileMode.CLAMP)
            canvas.drawCircle(cx, knobY, width * 0.40f, paint)
            paint.shader = null
            paint.color = Color.argb(150, 255, 255, 255)
            canvas.drawOval(cx - width * 0.28f, knobY - width * 0.34f,
                cx + width * 0.05f, knobY - width * 0.10f, paint)
        }
        override fun onTouchEvent(event: MotionEvent): Boolean {
            when (event.action) {
                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                    val top = height * 0.06f; val bottom = height * 0.94f
                    value = ((bottom - event.y) / (bottom - top)).coerceIn(0f, 1f)
                    onChange?.invoke(value)
                    invalidate()
                    return true
                }
            }
            return super.onTouchEvent(event)
        }
    }

    private fun refreshBoosterButtons() {
        for ((kind, label) in boosterTileLabels) {
            val count = wallet.boosterCount(kind)
            val cost = Wallet.BOOSTER_COSTS[kind] ?: 0
            label.text = when {
                kind in readyBoosters -> "READY!"
                count > 0 -> "×$count free"
                else -> "$cost coins"
            }
            label.setTextColor(when {
                kind in readyBoosters -> Color.rgb(150, 255, 140)
                count > 0 || wallet.coins >= cost -> Color.rgb(255, 230, 130)
                else -> Color.rgb(255, 170, 160)
            })
        }
    }

    private fun refreshHud() {
        val e = engine ?: return
        gameTitle.text = "Lv.${e.level.number} • ${e.level.objectName}"
        updateCoinLabels()
        refreshBoosterButtons()
        val total = e.level.screws.size
        val boxed = total - e.remaining.size - e.tray.size
        counterPill.text = "$boxed/$total"
        levelProgress.fraction = if (total > 0) boxed.toFloat() / total else 0f
        val sb = SpannableStringBuilder("Next: ")
        val upcoming = e.level.boxQueue.drop(e.queueIndex).take(4)
        if (upcoming.isEmpty()) sb.append("—")
        for (c in upcoming) {
            val start = sb.length
            sb.append("${c.symbol} ")
            sb.setSpan(ForegroundColorSpan(c.rgb or (0xFF shl 24)), start, start + 1,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        sb.append(" Tray ${e.tray.size}/${e.trayCapacity}")
        nextPreview.text = sb
        nextPreview.setShadowLayer(dpF(2f), 0f, dpF(1.5f), GC.NAVY)
    }

    private fun updateTutorial() {
        val e = engine ?: return
        val show = e.level.number <= 3 && e.level.number !in completed &&
            e.level.tutorial != null
        tutorialBanner.visibility = if (show) View.VISIBLE else View.GONE
        if (show) tutorialBanner.text = e.level.tutorial
        renderer.tutorialScrewId = if (show) {
            val uncovered = e.uncoveredScrews()
            uncovered.firstOrNull { id ->
                e.openBoxes.any { it.color == e.colorOf(id) && it.count < 3 }
            } ?: uncovered.firstOrNull() ?: -1
        } else -1
    }

    private fun updateComboLabel(bonus: Int = 0) {
        if (!comboOn || combo.streak < 2) {
            if (bonus == 0) comboLabel.visibility = View.GONE
            return
        }
        comboLabel.text = if (bonus > 0) "COMBO x${combo.streak}  +$bonus coins!"
                          else "COMBO x${combo.streak}!"
        comboLabel.visibility = View.VISIBLE
        comboLabel.scaleX = 0.6f; comboLabel.scaleY = 0.6f; comboLabel.alpha = 1f
        comboLabel.animate().scaleX(1.15f).scaleY(1.15f).setDuration(140)
            .withEndAction {
                comboLabel.animate().scaleX(1f).scaleY(1f).alpha(0.0f)
                    .setStartDelay(650).setDuration(350).start()
            }.start()
    }

    // ---------------- Pre-level popup ----------------
    private fun openPreLevel(n: Int) {
        pendingLevel = n
        armedBoosters.clear()
        val level = Levels.all[n - 1]
        preLevelTitle.text = "Level $n"
        preLevelSub.text = "${level.objectName} • ${level.screws.size} screws"
        refreshPreLevelTiles()
        preLevelOverlay.visibility = View.VISIBLE
        preLevelOverlay.alpha = 0f
        preLevelOverlay.animate().alpha(1f).setDuration(160).start()
    }

    private fun refreshPreLevelTiles() {
        for ((kind, tile) in preLevelTiles) {
            val selected = kind in armedBoosters
            tile.background = if (selected)
                bevelBg(this, Color.rgb(170, 245, 130), Color.rgb(95, 210, 70),
                    GC.GREEN_D, 20f, 6f, Color.rgb(255, 240, 150))
            else
                bevelBg(this, Color.rgb(225, 238, 252), Color.rgb(185, 210, 240),
                    Color.rgb(140, 170, 210), 20f, 6f)
            tile.scaleX = if (selected) 1.05f else 1f
            tile.scaleY = if (selected) 1.05f else 1f
            val count = wallet.boosterCount(kind)
            val cost = Wallet.BOOSTER_COSTS[kind] ?: 0
            preLevelTileLabels[kind]?.text = when {
                selected && count > 0 -> "✓ free ×$count"
                selected -> "✓ $cost coins"
                count > 0 -> "×$count free"
                else -> "$cost coins"
            }
        }
    }

    private fun buildPreLevelOverlay(): FrameLayout {
        lateinit var overlayRef: FrameLayout
        val (overlay, card) = panelOverlay("Level 1",
            plaqueRef = { plaque -> preLevelTitle = plaque }) {
            overlayRef.visibility = View.GONE
        }
        overlayRef = overlay
        preLevelSub = gameText(this, "", 15f, color = GC.NAVY,
            outline = Color.argb(40, 18, 42, 110))
        val inner = LinearLayout(this)
        inner.orientation = LinearLayout.VERTICAL
        inner.gravity = Gravity.CENTER_HORIZONTAL
        inner.background = creamCardBg(this)
        inner.setPadding(dp(16), dp(14), dp(16), dp(16))
        inner.addView(preLevelSub)
        inner.addView(gameText(this, "Select Boosters:", 20f, color = GC.NAVY,
            outline = Color.argb(40, 18, 42, 110)).apply {
            setPadding(0, dp(8), 0, dp(12))
        })
        // 2x2 booster tiles
        var row: LinearLayout? = null
        boosterDefs.forEachIndexed { idx, (kind, name, _) ->
            if (idx % 2 == 0) {
                row = LinearLayout(this)
                row!!.orientation = LinearLayout.HORIZONTAL
                inner.addView(row)
            }
            val tile = LinearLayout(this)
            tile.orientation = LinearLayout.VERTICAL
            tile.gravity = Gravity.CENTER
            tile.setPadding(dp(4), dp(10), dp(4), dp(8))
            val badge = FrameLayout(this)
            badge.addView(StarburstView(this, Color.rgb(255, 240, 200)),
                FrameLayout.LayoutParams(dp(68), dp(68)))
            val iv = IconView(this, boosterIcons[kind] ?: "box")
            val ivp = FrameLayout.LayoutParams(dp(48), dp(48)); ivp.gravity = Gravity.CENTER
            badge.addView(iv, ivp)
            tile.addView(badge, LinearLayout.LayoutParams(dp(68), dp(68)))
            tile.addView(gameText(this, name, 14f, color = GC.NAVY,
                outline = Color.argb(40, 18, 42, 110)))
            val label = gameText(this, "", 13f, color = Color.rgb(70, 160, 60),
                outline = Color.TRANSPARENT)
            tile.addView(label)
            preLevelTiles[kind] = tile
            preLevelTileLabels[kind] = label
            tile.isClickable = true
            tile.setOnClickListener {
                playSound("click")
                if (kind in armedBoosters) {
                    armedBoosters.remove(kind) // deselect: never charged
                } else {
                    val count = wallet.boosterCount(kind)
                    val cost = Wallet.BOOSTER_COSTS[kind] ?: 0
                    // total armed cost must stay affordable
                    val armedCost = armedBoosters.sumOf {
                        if (wallet.boosterCount(it) > 0) 0
                        else Wallet.BOOSTER_COSTS[it] ?: 0
                    }
                    val thisCost = if (count > 0) 0 else cost
                    if (armedCost + thisCost > wallet.coins) {
                        playSound("denied")
                        showToast("Not enough coins for that booster.")
                        return@setOnClickListener
                    }
                    armedBoosters.add(kind)
                }
                refreshPreLevelTiles()
            }
            val p = LinearLayout.LayoutParams(0, dp(132), 1f)
            p.setMargins(dp(5), dp(5), dp(5), dp(5))
            row!!.addView(tile, p)
        }
        val note = gameText(this,
            "Extra Slot/Box apply at start. Hammer/Shuffle\nare charged only when you use them.",
            12f, color = Color.rgb(110, 120, 150), outline = Color.TRANSPARENT)
        note.setPadding(0, dp(10), 0, 0)
        inner.addView(note)
        card.addView(inner)
        val play = panelButton("PLAY", "green") {
            overlay.visibility = View.GONE
            startLevel(pendingLevel, armedBoosters.toSet())
        }
        play.textSize = 26f
        card.addView(play)
        return overlay
    }

    // ---------------- Pause / Win / Fail overlays ----------------
    private fun buildPauseOverlay(): FrameLayout {
        lateinit var overlayRef: FrameLayout
        val (overlay, card) = panelOverlay("Settings") {
            overlayRef.visibility = View.GONE; renderer.dimmed = false
        }
        overlayRef = overlay
        card.addView(settingsControlsCard())
        card.addView(panelButton("Continue", "green") {
            overlay.visibility = View.GONE; renderer.dimmed = false
        })
        card.addView(panelButton("Restart Level", "orange") {
            overlay.visibility = View.GONE; renderer.dimmed = false
            openPreLevel(currentLevel)
        })
        card.addView(panelButton("Home", "red") {
            overlay.visibility = View.GONE; renderer.dimmed = false; goHome()
        })
        return overlay
    }

    private fun buildWinOverlay(): FrameLayout {
        lateinit var overlayRef: FrameLayout
        val (overlay, card) = panelOverlay("Restored!") {
            overlayRef.visibility = View.GONE; goHome()
        }
        overlayRef = overlay
        val inner = LinearLayout(this)
        inner.orientation = LinearLayout.VERTICAL
        inner.gravity = Gravity.CENTER_HORIZONTAL
        inner.background = creamCardBg(this)
        inner.setPadding(dp(16), dp(14), dp(16), dp(16))
        val trophy = IconView(this, "trophy")
        inner.addView(trophy, LinearLayout.LayoutParams(dp(84), dp(84)))
        winStars = LinearLayout(this)
        winStars.orientation = LinearLayout.HORIZONTAL
        winStars.gravity = Gravity.CENTER
        repeat(3) {
            winStars.addView(IconView(this, "star"),
                LinearLayout.LayoutParams(dp(44), dp(44)))
        }
        inner.addView(winStars)
        winText = gameText(this, "", 16f, color = GC.NAVY,
            outline = Color.argb(40, 18, 42, 110))
        winText.setPadding(0, dp(10), 0, dp(2))
        inner.addView(winText)
        card.addView(inner)
        card.addView(panelButton("Next Level", "green") {
            overlay.visibility = View.GONE
            if (currentLevel < 10) openPreLevel(currentLevel + 1)
            else { goHome(); showToast("All 10 objects restored. Amazing work!") }
        })
        card.addView(panelButton("Workshop Shelf", "orange") {
            overlay.visibility = View.GONE; showScreen("workshop")
        })
        card.addView(panelButton("Home", "red") {
            overlay.visibility = View.GONE; goHome()
        })
        return overlay
    }

    private fun buildFailOverlay(): FrameLayout {
        lateinit var overlayRef: FrameLayout
        val (overlay, card) = panelOverlay("Tray Full!") {
            overlayRef.visibility = View.GONE; renderer.dimmed = false; goHome()
        }
        overlayRef = overlay
        val inner = LinearLayout(this)
        inner.orientation = LinearLayout.VERTICAL
        inner.gravity = Gravity.CENTER_HORIZONTAL
        inner.background = creamCardBg(this)
        inner.setPadding(dp(16), dp(16), dp(16), dp(16))
        inner.addView(IconView(this, "slot"), LinearLayout.LayoutParams(dp(80), dp(80)))
        val sub = gameText(this,
            "No screw can reach a matching box.\nPlan the tray colours before you tap.",
            15f, color = GC.NAVY, outline = Color.argb(40, 18, 42, 110))
        sub.setPadding(0, dp(10), 0, dp(2))
        inner.addView(sub)
        card.addView(inner)
        continueButton = panelButton("Continue", "green") { onContinue() }
        card.addView(continueButton)
        card.addView(panelButton("Retry Level", "orange") {
            overlay.visibility = View.GONE; renderer.dimmed = false
            openPreLevel(currentLevel)
        })
        card.addView(panelButton("Home", "red") {
            overlay.visibility = View.GONE; renderer.dimmed = false; goHome()
        })
        return overlay
    }

    // ---------------- Update card (fixed size, scrollable features) ----------------
    private fun buildUpdateOverlay(): FrameLayout {
        lateinit var overlayRef: FrameLayout
        val (overlay, card) = panelOverlay("Update!") {
            if (!updateDownloading) overlayRef.visibility = View.GONE
        }
        overlayRef = overlay
        val inner = LinearLayout(this)
        inner.orientation = LinearLayout.VERTICAL
        inner.background = creamCardBg(this)
        inner.setPadding(dp(16), dp(14), dp(16), dp(14))
        updateTitle = gameText(this, "", 18f, color = GC.NAVY,
            outline = Color.argb(40, 18, 42, 110))
        inner.addView(updateTitle)
        inner.addView(gameText(this, "What's new:", 15f, color = GC.NAVY,
            gravity = Gravity.START, outline = Color.argb(40, 18, 42, 110)).apply {
            setPadding(0, dp(10), 0, dp(6))
        })
        updateFeatures = gameText(this, "", 14.5f, color = Color.rgb(60, 72, 105),
            gravity = Gravity.START, outline = Color.TRANSPARENT)
        updateFeatures.setLineSpacing(dpF(3f), 1f)
        val scroll = ScrollView(this)
        scroll.addView(updateFeatures)
        // fixed-height scroll area: card never grows off-screen
        inner.addView(scroll, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(190)))
        updateBar = GameProgress(this)
        updateBar.visibility = View.GONE
        val barP = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(24))
        barP.topMargin = dp(12)
        inner.addView(updateBar, barP)
        updateProgress = gameText(this, "", 14f, color = GC.NAVY,
            outline = Color.argb(40, 18, 42, 110))
        updateProgress.setPadding(0, dp(8), 0, 0)
        inner.addView(updateProgress)
        card.addView(inner)
        updateInstallBtn = panelButton("Download & Install", "green") { downloadUpdate() }
        card.addView(updateInstallBtn)
        card.addView(panelButton("Later", "red") {
            if (!updateDownloading) overlay.visibility = View.GONE
        })
        return overlay
    }

    // ---------------- Game flow ----------------
    private fun goHome() {
        generation++
        animating = false
        setHammerMode(false)
        renderer.resetScene()
        showScreen("home")
    }

    private fun startLevel(n: Int, armed: Set<String> = emptySet()) {
        generation++
        currentLevel = n
        val level = Levels.all[n - 1]
        engine = Engine(level)
        renderer.resetScene()
        renderer.engine = engine
        renderer.zoom = 0.82f + zoomSlider.value * 0.85f
        animating = false
        continueUsed = false
        winRewarded = false
        combo.reset()
        readyBoosters.clear()
        setHammerMode(false)
        pauseOverlay.visibility = View.GONE
        winOverlay.visibility = View.GONE
        failOverlay.visibility = View.GONE
        showScreen("game")
        // Armed boosters: Extra Slot/Box charged + applied now;
        // Hammer/Shuffle marked READY, charged only on actual use.
        val e = engine!!
        for (kind in armed) {
            when (kind) {
                "slot" -> if (chargeBooster(kind)) {
                    e.boosterExtraSlot()
                    showToast("Extra tray slot applied (${e.trayCapacity} slots).")
                }
                "box" -> if (chargeBooster(kind)) {
                    val events = e.boosterExtraBox()
                    if (events != null) showToast("Extra colour box opened.")
                }
                "hammer", "shuffle" -> readyBoosters.add(kind)
            }
        }
        if (readyBoosters.isNotEmpty())
            showToast("${readyBoosters.joinToString(" + ") {
                it.replaceFirstChar { c -> c.uppercase() } }} ready — charged when used.")
        refreshHud()
        updateTutorial()
    }

    private fun setHammerMode(on: Boolean) {
        hammerMode = on
        renderer.hammerMode = on
        if (::hammerBanner.isInitialized)
            hammerBanner.visibility = if (on) View.VISIBLE else View.GONE
    }

    private fun onGlTap(x: Float, y: Float) {
        val e = engine ?: return
        if (animating || screen != "game") return
        if (pauseOverlay.visibility == View.VISIBLE ||
            winOverlay.visibility == View.VISIBLE ||
            failOverlay.visibility == View.VISIBLE ||
            preLevelOverlay.visibility == View.VISIBLE) return
        if (e.status != Engine.Status.PLAYING) return
        val threshold = dp(56).toFloat()
        var bestId = -1; var bestDist = Float.MAX_VALUE
        for ((id, pos) in renderer.projectedScrews) {
            val d = abs(pos[0] - x) + abs(pos[1] - y)
            if (d < bestDist) { bestDist = d; bestId = id }
        }
        if (bestId < 0 || bestDist > threshold * 1.6f) return
        onScrewTap(bestId)
    }

    private fun onScrewTap(id: Int) {
        val e = engine ?: return
        if (hammerMode) {
            if (!e.canRoute(id)) {
                playSound("denied"); vibrate(50)
                showToast("Tray is full and no box matches that screw.", throttle = true)
                return
            }
            if (!chargeBooster("hammer")) { setHammerMode(false); return }
            readyBoosters.remove("hammer")
            setHammerMode(false)
            doTap(id, hammer = true)
            return
        }
        if (e.isCovered(id)) {
            renderer.shake(id)
            playSound("denied"); vibrate(45)
            showToast("Covered screw — remove the part in front first.", throttle = true)
            return
        }
        if (!e.canRoute(id)) {
            renderer.shake(id)
            playSound("denied"); vibrate(45)
            showToast("Tray is full and no box matches that colour.", throttle = true)
            return
        }
        doTap(id, hammer = false)
    }

    private fun chargeBooster(kind: String): Boolean {
        val result = wallet.useBooster(kind)
        if (result == null) {
            val cost = Wallet.BOOSTER_COSTS[kind] ?: 0
            showToast("Need $cost coins for that booster. You have ${wallet.coins}.")
            playSound("denied")
            return false
        }
        saveProgress()
        refreshHud()
        return true
    }

    private fun onBooster(kind: String) {
        val e = engine ?: return
        if (animating || e.status != Engine.Status.PLAYING) return
        when (kind) {
            "slot" -> {
                if (e.trayCapacity >= 9) { showToast("Tray is already at maximum size."); return }
                if (!chargeBooster(kind)) return
                e.boosterExtraSlot()
                playSound("booster"); vibrate(30)
                showToast("Extra tray slot added (${e.trayCapacity} slots).")
                refreshHud()
            }
            "box" -> {
                if (e.queueIndex >= e.level.boxQueue.size) {
                    showToast("No more boxes in the queue."); return
                }
                val preTray = e.tray.toList()
                val preCap = e.trayCapacity
                if (!chargeBooster(kind)) return
                val events = e.boosterExtraBox() ?: return
                playSound("booster"); vibrate(30)
                animateTrayDrain(preTray, preCap, events)
                refreshHud()
            }
            "hammer" -> {
                val count = wallet.boosterCount("hammer")
                val cost = Wallet.BOOSTER_COSTS["hammer"] ?: 0
                if (count == 0 && wallet.coins < cost) {
                    showToast("Need $cost coins for the hammer. You have ${wallet.coins}.")
                    playSound("denied"); return
                }
                setHammerMode(true)
                playSound("click")
            }
            "shuffle" -> {
                if (e.remaining.size < 2) { showToast("Not enough screws left to shuffle."); return }
                if (!chargeBooster(kind)) return
                readyBoosters.remove("shuffle")
                e.boosterShuffle()
                renderer.pulseScrews()
                playSound("booster"); vibrate(30)
                showToast("Screw colours shuffled.")
                updateTutorial()
                refreshHud()
            }
        }
    }

    /** Animate tray screws flying into boxes after extra-box / continue. */
    private fun animateTrayDrain(preTray: List<TrayItem>, preCap: Int,
                                 events: List<GameEvent>) {
        val e = engine ?: return
        val gen = generation
        val boxCounts = e.openBoxes.map { it.count }.toMutableList()
        val drainedPerBox = mutableMapOf<Int, Int>()
        events.filterIsInstance<GameEvent.TrayToBox>()
            .forEach { drainedPerBox[it.boxIndex] = (drainedPerBox[it.boxIndex] ?: 0) + 1 }
        drainedPerBox.forEach { (bi, n) -> if (bi < boxCounts.size) boxCounts[bi] -= n }
        val total = maxOf(2, e.openBoxes.size)
        val flying = mutableListOf<FlySpec>()
        var delay = 60L
        for (ev in events.filterIsInstance<GameEvent.TrayToBox>()) {
            val trayIdx = preTray.indexOfFirst { it.screwId == ev.screwId }
            val from = if (trayIdx >= 0) renderer.traySlotPos(trayIdx, preCap)
                       else renderer.traySlotPos(0, preCap)
            val slot = if (ev.boxIndex < boxCounts.size) boxCounts[ev.boxIndex]++ else 0
            val to = renderer.boxSlotPos(ev.boxIndex, total, minOf(slot, 2))
            flying.add(FlySpec(ev.screwId, ev.color, from, to, delay))
            delay += 140
        }
        if (flying.isEmpty()) { afterMove(); return }
        animating = true
        val totalMs = delay + 420
        renderer.playAnim(AnimPlan(flying, emptyList(), emptyList(),
            flying.map { it.screwId }.toSet(), totalMs) {
            runOnUiThread {
                if (gen != generation) return@runOnUiThread
                animating = false
                afterMove()
            }
        })
        playSound("land", 380)
    }

    private fun doTap(id: Int, hammer: Boolean) {
        val e = engine ?: return
        val gen = generation
        val level = e.level
        val preBoxCounts = e.openBoxes.map { it.count }.toMutableList()
        val preBoxTotal = maxOf(2, e.openBoxes.size)
        val screwFrom = level.screwPos(level.screws.first { it.id == id }).copyOf()
        val preTray = e.tray.toList()
        val preCap = e.trayCapacity

        val (result, events) = e.tap(id, hammer)
        if (result != TapResult.OK) return

        // combo: direct-to-box builds streak, tray resets
        var comboBonus = 0
        if (events.any { it is GameEvent.ScrewToBox }) comboBonus = combo.onScrewToBox()
        else if (events.any { it is GameEvent.ScrewToTray }) combo.onScrewToTray()
        if (comboBonus > 0) {
            wallet.earn(comboBonus)
            saveProgress()
        }
        updateComboLabel(comboBonus)

        playSound("screw"); vibrate(18)
        val flying = mutableListOf<FlySpec>()
        val falling = mutableListOf<Pair<Int, Long>>()
        val slides = mutableListOf<BoxSlide>()
        val boxCounts = preBoxCounts.toMutableList()
        var completions = 0
        var totalMs = 460L
        for (ev in events) {
            when (ev) {
                is GameEvent.ScrewToBox -> {
                    val slot = if (ev.boxIndex < boxCounts.size) boxCounts[ev.boxIndex]++ else 0
                    flying.add(FlySpec(id, ev.color, screwFrom,
                        renderer.boxSlotPos(ev.boxIndex, preBoxTotal, minOf(slot, 2)), 0))
                    playSound("land", 340)
                }
                is GameEvent.ScrewToTray -> {
                    flying.add(FlySpec(id, ev.color, screwFrom,
                        renderer.traySlotPos(ev.trayIndex, e.trayCapacity), 0))
                    playSound("land", 340)
                }
                is GameEvent.BoxCompleted -> {
                    val delay = 400L + completions * 720L
                    slides.add(BoxSlide(ev.boxIndex, ev.color, ev.nextColor, delay))
                    if (ev.boxIndex < boxCounts.size) boxCounts[ev.boxIndex] = 0
                    completions++
                    totalMs = maxOf(totalMs, delay + 460)
                    playSound("boxfull", delay)
                    vibrate(35, delay)
                }
                is GameEvent.TrayToBox -> {
                    val delay = 400L + (completions - 1).coerceAtLeast(0) * 720L + 320L
                    val slot = if (ev.boxIndex < boxCounts.size) boxCounts[ev.boxIndex]++ else 0
                    val trayIdx = preTray.indexOfFirst { it.screwId == ev.screwId }
                    val from = renderer.traySlotPos(maxOf(0, trayIdx), preCap)
                    flying.add(FlySpec(ev.screwId, ev.color, from,
                        renderer.boxSlotPos(ev.boxIndex, preBoxTotal, minOf(slot, 2)), delay))
                    totalMs = maxOf(totalMs, delay + 420)
                }
                is GameEvent.PartFell -> {
                    falling.add(ev.partId to 140L)
                    totalMs = maxOf(totalMs, 1000L)
                    playSound("fall", 300)
                    vibrate(45, 300)
                }
                else -> {}
            }
        }
        animating = true
        refreshHud()
        renderer.playAnim(AnimPlan(flying, falling, slides,
            flying.map { it.screwId }.toSet(), totalMs) {
            runOnUiThread {
                if (gen != generation) return@runOnUiThread
                animating = false
                afterMove()
            }
        })
    }

    private fun afterMove() {
        val e = engine ?: return
        refreshHud()
        updateTutorial()
        when (e.status) {
            Engine.Status.WON -> onWin()
            Engine.Status.LOST -> onLose()
            else -> {}
        }
    }

    private fun coinFlyAnimation() {
        val rootW = root.width.toFloat(); val rootH = root.height.toFloat()
        if (rootW <= 0) return
        repeat(8) { i ->
            val coin = IconView(this, "coin")
            val p = FrameLayout.LayoutParams(dp(40), dp(40))
            p.leftMargin = (rootW / 2 - dp(20)).toInt()
            p.topMargin = (rootH * 0.52f).toInt()
            root.addView(coin, p)
            coin.animate()
                .translationX(rootW * 0.36f + (i % 3) * dp(10))
                .translationY(-rootH * 0.44f + (i / 3) * dp(12))
                .scaleX(0.55f).scaleY(0.55f)
                .setStartDelay(i * 70L).setDuration(650)
                .withEndAction { root.removeView(coin) }
                .start()
        }
    }

    private fun onWin() {
        val e = engine ?: return
        if (!winRewarded) {
            winRewarded = true
            wallet.earn(Wallet.WIN_COINS)
            piggyCoins = minOf(200, piggyCoins + 10)
            completed.add(e.level.number)
            if (e.level.number < 10) unlocked = maxOf(unlocked, e.level.number + 1)
            saveProgress()
        }
        renderer.startCelebration()
        playSound("win")
        vibrate(60); vibrate(60, 160); vibrate(90, 330)
        coinFlyAnimation()
        winText.text = "The ${e.level.objectName} is restored and on the shelf.\n" +
            "+${Wallet.WIN_COINS} coins  •  Piggy +10  •  Balance: ${wallet.coins}" +
            if (comboOn && combo.best >= 3) "\nBest combo: x${combo.best}" else ""
        refreshHud()
        val gen = generation
        handler.postDelayed({
            if (gen == generation && screen == "game") {
                winOverlay.visibility = View.VISIBLE
                winStars.childrenAnimate()
            }
        }, 1500)
    }

    private fun LinearLayout.childrenAnimate() {
        for (i in 0 until childCount) {
            val c = getChildAt(i)
            c.scaleX = 0f; c.scaleY = 0f
            c.animate().scaleX(1f).scaleY(1f)
                .setStartDelay(i * 160L).setDuration(320).start()
        }
    }

    private fun onLose() {
        playSound("fail"); vibrate(90)
        renderer.dimmed = true
        continueButton.text = when {
            continueUsed -> "Continue (already used)"
            wallet.coins < Wallet.CONTINUE_COST ->
                "Continue — need ${Wallet.CONTINUE_COST} coins"
            else -> "Continue +2 slots (${Wallet.CONTINUE_COST} coins)"
        }
        continueButton.isEnabled = !continueUsed && wallet.coins >= Wallet.CONTINUE_COST
        continueButton.alpha = if (continueButton.isEnabled) 1f else 0.55f
        failOverlay.visibility = View.VISIBLE
    }

    private fun onContinue() {
        val e = engine ?: return
        if (continueUsed) return
        if (!wallet.spend(Wallet.CONTINUE_COST)) {
            showToast("Need ${Wallet.CONTINUE_COST} coins to continue.")
            return
        }
        continueUsed = true
        saveProgress()
        failOverlay.visibility = View.GONE
        renderer.dimmed = false
        val preTray = e.tray.toList()
        val preCap = e.trayCapacity
        val events = e.continueAfterFail()
        playSound("booster"); vibrate(35)
        showToast("Continuing with ${e.trayCapacity} tray slots.")
        animateTrayDrain(preTray, preCap, events)
        refreshHud()
    }

    // ---------------- Updater UI ----------------
    private fun manualUpdateCheck() {
        showToast("Checking for updates…")
        Thread {
            val result = Updater.fetchLatestResult()
            runOnUiThread {
                when (result) {
                    is Updater.CheckResult.Update -> showUpdateCard(result.release)
                    is Updater.CheckResult.UpToDate ->
                        showToast("You're up to date (v${Updater.CURRENT_VERSION}).")
                    is Updater.CheckResult.Failed ->
                        showToast("Update check failed: ${result.reason}. Try again later.")
                }
            }
        }.start()
    }

    private fun showUpdateCard(rel: Updater.Release) {
        pendingRelease = rel
        updateShownThisSession = true
        updateTitle.text = "Version ${rel.version} is ready!\nYou have v${Updater.CURRENT_VERSION}."
        updateFeatures.text = Updater.parseFeatures(rel.notes)
            .joinToString("\n") { "•  $it" }
        updateProgress.text = ""
        updateBar.visibility = View.GONE
        updateBar.fraction = 0f
        updateInstallBtn.isEnabled = true
        updateInstallBtn.alpha = 1f
        updateInstallBtn.text = "Download & Install"
        updateOverlay.visibility = View.VISIBLE
    }

    private fun downloadUpdate() {
        val rel = pendingRelease ?: return
        if (updateDownloading) return
        updateDownloading = true
        updateInstallBtn.isEnabled = false
        updateInstallBtn.alpha = 0.6f
        updateBar.visibility = View.VISIBLE
        updateBar.fraction = 0f
        updateProgress.text = "Downloading… 0%"
        Thread {
            val file = Updater.downloadApk(this, rel) { pct ->
                runOnUiThread {
                    updateBar.fraction = pct / 100f
                    updateProgress.text = "Downloading… $pct%"
                }
            }
            runOnUiThread {
                updateDownloading = false
                updateInstallBtn.isEnabled = true
                updateInstallBtn.alpha = 1f
                if (file == null) {
                    updateProgress.text =
                        "Download failed or file did not verify.\nCheck your connection and tap to retry."
                    updateInstallBtn.text = "Retry Download"
                } else {
                    updateBar.fraction = 1f
                    updateProgress.text = "Download verified. Opening installer…"
                    val ok = Updater.installApk(this, file)
                    if (ok) updateOverlay.visibility = View.GONE
                    else {
                        updateProgress.text =
                            "Allow installing apps from Fix-It Workshop,\nthen tap Download & Install again."
                        updateInstallBtn.text = "Download & Install"
                    }
                }
            }
        }.start()
    }

    // ---------------- Music ----------------
    private var musicPlayer: android.media.MediaPlayer? = null
    private fun updateMusic() {
        try {
            if (musicOn) {
                if (musicPlayer == null) {
                    musicPlayer = android.media.MediaPlayer.create(this, R.raw.music)
                    musicPlayer?.isLooping = true
                    musicPlayer?.setVolume(0.55f, 0.55f)
                }
                if (musicPlayer?.isPlaying != true) musicPlayer?.start()
            } else {
                musicPlayer?.pause()
            }
        } catch (e: Exception) { /* music is optional */ }
    }


    // ---------------- Themes ----------------
    private data class ThemeDef(val name: String, val unlockAt: Int, val desc: String)
    private val themes = listOf(
        ThemeDef("Cozy Workshop", 0, "Warm wood and bright blue sky"),
        ThemeDef("Night Workshop", 3, "Deep blue evening, glowing ring"),
        ThemeDef("Garden Bench", 6, "Sunny garden pergola and green ring"))

    private fun themeBgRes(id: Int = themeId): Int = when (id) {
        1 -> R.drawable.night_bg
        2 -> R.drawable.garden_bg
        else -> R.drawable.home_bg
    }

    private fun applyTheme(id: Int) {
        themeId = id
        renderer.themeId = id
        if (::homeBg.isInitialized) homeBg.setImageResource(themeBgRes())
        saveProgress()
    }

    private fun buildTheme(): View {
        val frame = FrameLayout(this)
        frame.setBackgroundColor(Color.rgb(28, 62, 140))
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        // title bar
        val titleBar = LinearLayout(this)
        titleBar.orientation = LinearLayout.HORIZONTAL
        titleBar.gravity = Gravity.CENTER_VERTICAL
        titleBar.background = bevelBg(this, GC.BLUE_L, GC.BLUE, GC.BLUE_D, 0f, 5f)
        titleBar.setPadding(dp(16), dp(14), dp(16), dp(16))
        titleBar.addView(gameText(this, "THEME", 26f),
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        titleBar.addView(iconButton("x", 46, "red") { showScreen("home") },
            LinearLayout.LayoutParams(dp(46), dp(46)))
        col.addView(titleBar)
        val scroll = ScrollView(this)
        themeList = LinearLayout(this)
        themeList.orientation = LinearLayout.VERTICAL
        themeList.setPadding(dp(18), dp(18), dp(18), dp(18))
        scroll.addView(themeList)
        col.addView(scroll, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        col.addView(bottomNav("theme"), LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(86)))
        frame.addView(col, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        return frame
    }

    private fun refreshTheme() {
        themeList.removeAllViews()
        val restored = completed.size
        themes.forEachIndexed { id, theme ->
            val unlockedTheme = restored >= theme.unlockAt
            val selected = id == themeId
            val wrap = FrameLayout(this)
            val card = FrameLayout(this)
            card.background = bevelBg(this,
                if (selected) Color.rgb(140, 230, 110) else GC.BLUE_L,
                if (selected) Color.rgb(70, 190, 60) else GC.BLUE,
                if (selected) GC.GREEN_D else GC.BLUE_D, 26f, 7f)
            val preview = ImageView(this)
            preview.setImageResource(themeBgRes(id))
            preview.scaleType = ImageView.ScaleType.CENTER_CROP
            if (!unlockedTheme) {
                // greyscale locked preview
                val matrix = android.graphics.ColorMatrix()
                matrix.setSaturation(0f)
                preview.colorFilter = android.graphics.ColorMatrixColorFilter(matrix)
                preview.alpha = 0.75f
            }
            val prevP = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, dp(215))
            prevP.setMargins(dp(8), dp(34), dp(8), dp(8))
            card.addView(preview, prevP)
            if (!unlockedTheme) {
                val lock = IconView(this, "lock")
                val lockP = FrameLayout.LayoutParams(dp(96), dp(96))
                lockP.gravity = Gravity.CENTER
                card.addView(lock, lockP)
            }
            if (selected) {
                val check = FrameLayout(this)
                check.background = bevelBg(this, GC.GREEN_L, GC.GREEN, GC.GREEN_D, 24f, 4f)
                val iv = IconView(this, "check")
                val ivp = FrameLayout.LayoutParams(dp(30), dp(30)); ivp.gravity = Gravity.CENTER
                check.addView(iv, ivp)
                val checkP = FrameLayout.LayoutParams(dp(48), dp(48))
                checkP.gravity = Gravity.BOTTOM or Gravity.END
                checkP.marginEnd = dp(16); checkP.bottomMargin = dp(16)
                card.addView(check, checkP)
            }
            // progress pill
            val pill = gameText(this,
                if (unlockedTheme) "Restored $restored/10 objects"
                else "Restore ${theme.unlockAt} objects  •  $restored/${theme.unlockAt}",
                14f)
            pill.background = bevelBg(this, Color.argb(225, 24, 64, 140),
                Color.argb(225, 16, 44, 105), Color.argb(225, 10, 30, 75), 18f, 4f)
            pill.setPadding(dp(18), dp(6), dp(18), dp(8))
            val pillP = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT)
            pillP.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            pillP.bottomMargin = dp(18)
            card.addView(pill, pillP)
            card.isClickable = true
            card.setOnClickListener {
                playSound("click")
                if (!unlockedTheme) {
                    playSound("denied")
                    showToast("${theme.name} unlocks after restoring ${theme.unlockAt} objects. " +
                        "You have restored $restored.")
                } else {
                    applyTheme(id)
                    showToast("${theme.name} theme applied!")
                    refreshTheme()
                }
            }
            val cardP = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT)
            cardP.topMargin = dp(24)
            wrap.addView(card, cardP)
            // name plaque
            val plaque = LinearLayout(this)
            plaque.orientation = LinearLayout.VERTICAL
            plaque.gravity = Gravity.CENTER_HORIZONTAL
            val tab = gameText(this, "Theme ${id + 1}", 13f, color = GC.NAVY,
                outline = Color.argb(40, 18, 42, 110))
            tab.background = bevelBg(this, Color.rgb(190, 225, 255),
                Color.rgb(150, 200, 250), Color.rgb(110, 165, 225), 14f, 3f)
            tab.setPadding(dp(18), dp(3), dp(18), dp(5))
            plaque.addView(tab)
            val name = gameText(this, theme.name, 21f)
            name.background = bevelBg(this, GC.BLUE_L, GC.BLUE, GC.BLUE_D, 18f, 5f,
                Color.rgb(255, 210, 90))
            name.setPadding(dp(30), dp(7), dp(30), dp(10))
            plaque.addView(name)
            val plaqueP = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT)
            plaqueP.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            wrap.addView(plaque, plaqueP)
            val desc = gameText(this, theme.desc +
                if (selected) "  •  Selected" else "", 13f,
                color = Color.rgb(190, 220, 255))
            desc.setPadding(0, dp(8), 0, dp(20))
            val outer = LinearLayout(this)
            outer.orientation = LinearLayout.VERTICAL
            outer.gravity = Gravity.CENTER_HORIZONTAL
            outer.addView(wrap, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT))
            outer.addView(desc)
            themeList.addView(outer)
        }
        val note = gameText(this,
            "Theme sets the scene. Bright/Dark in Settings\nadjusts lighting inside the theme.",
            13f, color = Color.rgb(170, 205, 250))
        note.setPadding(0, dp(4), 0, dp(10))
        themeList.addView(note)
    }

    // ---------------- Info overlay (Privacy / Terms) ----------------
    private fun buildInfoOverlay(): FrameLayout {
        lateinit var overlayRef: FrameLayout
        val (overlay, card) = panelOverlay("Info",
            plaqueRef = { plaque -> infoTitle = plaque }) {
            overlayRef.visibility = View.GONE
        }
        overlayRef = overlay
        val inner = LinearLayout(this)
        inner.orientation = LinearLayout.VERTICAL
        inner.background = creamCardBg(this)
        inner.setPadding(dp(16), dp(14), dp(16), dp(14))
        infoText = gameText(this, "", 14f, color = Color.rgb(60, 72, 105),
            gravity = Gravity.START, outline = Color.TRANSPARENT)
        infoText.setLineSpacing(dpF(3f), 1f)
        val scroll = ScrollView(this)
        scroll.addView(infoText)
        inner.addView(scroll, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(330)))
        card.addView(inner)
        card.addView(panelButton("Close", "green") { overlay.visibility = View.GONE })
        return overlay
    }

    private fun showInfo(title: String, body: String) {
        infoTitle.text = title
        infoText.text = body
        infoOverlay.visibility = View.VISIBLE
    }

    // ---------------- Back: one press = one step ----------------
    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        when {
            screen == "loading" -> finishLoading()
            updateOverlay.visibility == View.VISIBLE -> {
                if (!updateDownloading) updateOverlay.visibility = View.GONE
            }
            confirmOverlay.visibility == View.VISIBLE ->
                confirmOverlay.visibility = View.GONE
            infoOverlay.visibility == View.VISIBLE ->
                infoOverlay.visibility = View.GONE
            preLevelOverlay.visibility == View.VISIBLE ->
                preLevelOverlay.visibility = View.GONE
            hammerMode -> setHammerMode(false)
            pauseOverlay.visibility == View.VISIBLE -> {
                pauseOverlay.visibility = View.GONE; renderer.dimmed = false
            }
            winOverlay.visibility == View.VISIBLE -> {
                winOverlay.visibility = View.GONE; goHome()
            }
            failOverlay.visibility == View.VISIBLE -> {
                failOverlay.visibility = View.GONE; renderer.dimmed = false; goHome()
            }
            screen == "game" -> goHome()
            screen != "home" -> showScreen("home")
            else -> super.onBackPressed()
        }
    }
}
