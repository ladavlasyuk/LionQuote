package com.zentora.app.goalshift

import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.zentora.app.goalshift.passage.PolicyReaderActivity
import java.text.NumberFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

private enum class Page { HOME, GARDENS, TABLE, GIFT, REWARDS }

class MainActivity : ComponentActivity() {
    private lateinit var art: Art
    private lateinit var ledger: SlotLedger
    private lateinit var root: LinearLayout
    private lateinit var page: LinearLayout
    private lateinit var purse: TextView
    private var screen = Page.HOME
    private var returnTo = Page.HOME
    private var garden = Garden.AMBER
    private var playing = false
    private var dayShown = 0
    private val handler = Handler(Looper.getMainLooper())
    private val midnight = Runnable { refreshDate() }
    private val numbers = NumberFormat.getIntegerInstance(Locale.US)
    private val full = -1
    private val wrap = -2

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        art = Art(this)
        ledger = SlotLedger(getSharedPreferences("lion_slots", Context.MODE_PRIVATE))
        fun restorePage(key: String) = Page.entries.firstOrNull { it.name == savedInstanceState?.getString(key) } ?: Page.HOME
        screen = restorePage("page")
        returnTo = restorePage("return")
        garden = Garden.entries.firstOrNull { it.name == savedInstanceState?.getString("garden") } ?: Garden.AMBER
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.statusBars())
        }
        root = column().apply { setBackgroundColor(ink) }
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val pad = insets.getInsets(WindowInsetsCompat.Type.navigationBars() or WindowInsetsCompat.Type.displayCutout())
            v.setPadding(pad.left, pad.top, pad.right, pad.bottom)
            insets
        }
        setContentView(root)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = back()
        })
        render()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("page", screen.name)
        outState.putString("return", returnTo.name)
        outState.putString("garden", garden.name)
    }

    override fun onResume() {
        super.onResume()
        refreshDate()
    }

    private fun refreshDate() {
        if (dayShown != localDay() && !playing) render()
        val next = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        handler.removeCallbacks(midnight)
        handler.postDelayed(midnight, (next.timeInMillis - System.currentTimeMillis()).coerceAtLeast(1L))
    }

    override fun onPause() {
        handler.removeCallbacks(midnight)
        super.onPause()
    }

    private fun go(destination: Page) {
        if (destination == Page.GIFT || destination == Page.REWARDS) returnTo = screen
        screen = destination
        playing = false
        render()
    }

    private fun open(g: Garden) {
        garden = g
        go(Page.TABLE)
    }

    private fun back() {
        when (screen) {
            Page.HOME -> finish()
            Page.GARDENS -> go(Page.HOME)
            Page.TABLE -> go(Page.GARDENS)
            Page.GIFT, Page.REWARDS -> go(returnTo)
        }
    }

    private fun dp(n: Int) = (n * resources.displayMetrics.density).roundToInt()
    private fun format(n: Number) = numbers.format(n)
    private fun column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    private fun row() = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
    private fun View.pad(x: Int, y: Int) = setPadding(dp(x), dp(y), dp(x), dp(y))
    private fun LinearLayout.put(v: View, h: Int = wrap, w: Int = full, weight: Float = 0f) {
        addView(v, LinearLayout.LayoutParams(if (w < 0) w else dp(w), if (h < 0) h else dp(h), weight))
    }
    private fun LinearLayout.gap(n: Int) = put(Space(this@MainActivity), n, n)
    private fun shape(fill: Int, radius: Int = 12, border: Int? = null) = GradientDrawable().apply {
        setColor(fill)
        cornerRadius = dp(radius).toFloat()
        if (border != null) setStroke(dp(1), border)
    }
    private fun touch(view: View, onClick: () -> Unit) {
        view.isFocusable = true
        view.setOnClickListener { onClick() }
        view.foreground = RippleDrawable(ColorStateList.valueOf(0x30FFD582), null, shape(-1))
    }
    private fun text(value: String, size: Int, tint: Int = cream, family: String = "sans-serif") =
        TextView(this).apply {
            this.text = value
            textSize = size.toFloat()
            setTextColor(tint)
            typeface = Typeface.create(family, Typeface.NORMAL)
            includeFontPadding = false
            gravity = Gravity.CENTER_VERTICAL
        }
    private fun title(value: String, size: Int) = text(value, size, cream, "serif")
    private fun small(value: String, tint: Int = mint) =
        text(value.uppercase(Locale.ENGLISH), 10, tint, "sans-serif-medium").apply { letterSpacing = .15f }
    private fun icon(name: String, tint: Int = gold) = Insignia(this, name, tint)
    private fun image(mark: Mark) = ImageView(this).apply {
        setImageBitmap(art.marks.getValue(mark))
        scaleType = ImageView.ScaleType.FIT_CENTER
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    private fun button(value: String, primary: Boolean = false, action: () -> Unit): TextView =
        text(value, 16, if (primary) ink else cream, "sans-serif-medium").apply {
            gravity = Gravity.CENTER
            minHeight = dp(50)
            pad(10, 6)
            background = shape(if (primary) gold else panel, 9, if (primary) null else line)
            touch(this, action)
        }

    private fun render() {
        dayShown = localDay()
        root.removeAllViews()
        val bar = row().apply { pad(18, 5) }
        root.put(bar, 62)
        if (screen == Page.HOME) bar.put(icon("brand"), 32, 32)
        else {
            val previous = FrameLayout(this).apply {
                background = shape(panel, 12, line)
                addView(icon("back", cream), FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER))
                contentDescription = "Back"
                touch(this) { back() }
            }
            bar.put(previous, 44, 44)
        }
        bar.gap(10)
        bar.put(title(getString(R.string.app_name), 22), wrap, 0, 1f)
        val coins = row().apply { background = shape(color("283D34"), 18, color("52604A")); pad(11, 5) }
        coins.put(icon("coin"), 17, 17)
        coins.gap(6)
        purse = text(format(ledger.balance), 15, gold, "sans-serif-medium")
        coins.put(purse, wrap, wrap)
        coins.contentDescription = "${format(ledger.balance)} coins"
        bar.put(coins, 33, wrap)
        root.put(View(this).apply { setBackgroundColor(line) }, 1)
        val scroll = ScrollView(this).apply { isVerticalScrollBarEnabled = false; isFillViewport = true }
        root.put(scroll, full)
        val center = FrameLayout(this)
        scroll.addView(center)
        page = column().apply { pad(18, 18) }
        val widthDp = resources.configuration.screenWidthDp.coerceIn(1, 560)
        center.addView(page, FrameLayout.LayoutParams(dp(widthDp), wrap, Gravity.TOP or Gravity.CENTER_HORIZONTAL))
        when (screen) {
            Page.HOME -> home()
            Page.GARDENS -> gardens()
            Page.TABLE -> table()
            Page.GIFT -> gift()
            Page.REWARDS -> rewards()
        }
    }

    private fun heading(name: String, detail: String? = null) {
        page.put(title(name, 38))
        if (detail != null) {
            page.gap(6)
            page.put(text(detail, 14, mint))
        }
        page.gap(20)
    }

    private fun scene(g: Garden, showLion: Boolean, headline: String, kicker: String, largeTitle: Boolean = false): FrameLayout {
        val frame = FrameLayout(this).apply { background = shape(panel); clipToOutline = true }
        frame.addView(Scenery(this, art, night = g == Garden.MOONWELL, showLion = showLion))
        val shade = View(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(0xE51A302B.toInt(), 0x94182E2B.toInt(), 0x07132428))
        }
        frame.addView(shade)
        val cap = column().apply { pad(if (largeTitle) 20 else 16, if (largeTitle) 20 else 12) }
        cap.put(small(kicker, color("FFDB91")))
        cap.gap(if (largeTitle) 9 else 5)
        cap.put(title(headline, if (largeTitle) 42 else 29).apply { setLineSpacing(0f, .91f) })
        frame.addView(cap, FrameLayout.LayoutParams(full, wrap, Gravity.LEFT or Gravity.CENTER_VERTICAL))
        return frame
    }

    private fun menuItem(mark: Mark, name: String, detail: String, action: () -> Unit): LinearLayout {
        val box = row().apply { background = shape(panel, 12, line); pad(14, 12) }
        val well = FrameLayout(this).apply { background = shape(color("30463A"), 9) }
        well.addView(image(mark), FrameLayout.LayoutParams(dp(39), dp(39), Gravity.CENTER))
        box.put(well, 52, 52)
        box.gap(14)
        val words = column()
        words.put(title(name, 21))
        words.gap(3)
        words.put(text(detail, 13, mint))
        box.put(words, wrap, 0, 1f)
        box.put(icon("next", mint), 18, 18)
        touch(box, action)
        return box
    }

    private fun home() {
        val feature = column().apply { background = shape(panel, 14, line); clipToOutline = true }
        feature.put(scene(Garden.AMBER, true, "Savanna\nGardens", "Reel collection", largeTitle = true), 228)
        val tray = column().apply { pad(16, 15) }
        val specs = row()
        specs.put(text("2 gardens", 14, cream, "sans-serif-medium"), wrap, 0, 1f)
        specs.put(text("9 symbols", 14, mint), wrap, wrap)
        tray.put(specs)
        tray.gap(12)
        tray.put(button("Choose a garden", true) { go(Page.GARDENS) })
        feature.put(tray)
        page.put(feature)
        page.gap(24)
        page.put(title("Your collection", 26))
        page.gap(12)
        page.put(menuItem(Mark.SUN, "Daily Gift", if (ledger.giftReady()) "Collect 100 coins" else "Next gift at midnight") { go(Page.GIFT) })
        page.gap(10)
        page.put(menuItem(Mark.CROWN, "Rewards", "Symbols and line values") { go(Page.REWARDS) })
        page.gap(12)
        val policy = text(getString(R.string.lion_policy), 13, mint).apply {
            gravity = Gravity.CENTER
            touch(this) { startActivity(Intent(this@MainActivity, PolicyReaderActivity::class.java)) }
        }
        page.put(policy, 50)
    }

    private fun gardens() {
        heading("Choose a garden", "Both gardens share your coins.")
        Garden.entries.forEach { g ->
            val group = column().apply { background = shape(panel, 12, line); clipToOutline = true }
            group.put(scene(g, g == Garden.AMBER, g.title.replace(" ", "\n"), g.period), 156)
            val strip = row().apply { pad(14, 11) }
            strip.put(text("${g.columns} reels  ·  ${g.lines.size} lines", 14, cream), wrap, 0, 1f)
            strip.put(text("Enter", 14, gold, "sans-serif-medium"), wrap, wrap)
            strip.gap(6)
            strip.put(icon("next"), 16, 16)
            group.put(strip, 47)
            touch(group) { open(g) }
            page.put(group)
            page.gap(14)
        }
    }

    private fun table() {
        val last = ledger.last(garden)
        val wager = ledger.wager(garden)
        val cost = garden.cost(wager)
        page.put(scene(garden, false, garden.title, garden.period), 92)
        page.gap(16)
        val spec = row()
        spec.put(small("${garden.columns} reels   /   ${garden.lines.size} lines", gold), wrap, 0, 1f)
        spec.put(text("Best  ${format(ledger.best(garden))}", 13, mint), wrap, wrap)
        page.put(spec)
        page.gap(8)
        val board = ReelBoard(this, art, garden, last)
        val boardWidth = resources.configuration.screenWidthDp.coerceAtMost(560) - 36
        val boardHeight = if (garden == Garden.AMBER) (boardWidth * .73f).toInt() else (boardWidth * .60f).toInt()
        page.put(board, boardHeight.coerceIn(165, 272))
        page.gap(10)
        val report = row().apply {
            background = shape(if ((last?.reward ?: 0) > 0) color("374535") else panel, 10, line)
            pad(12, 9)
        }
        val won = last != null && last.reward > 0
        report.put(icon(if (won) "brand" else "line", if (won) gold else mint), 25, 25)
        report.gap(11)
        val message = column()
        message.put(text(when { last == null -> "Ready to play"; won -> "+${format(last.reward)} coins"; else -> "No match" },
            18, if (won) gold else cream, "sans-serif-medium"))
        message.gap(3)
        val guidance = when {
            last == null -> "Match symbols from the left."
            won -> last!!.matches.joinToString("   ·   ") { if (it.line < 3) "Row ${it.line + 1}" else "Path ${it.line + 1}" }
            else -> "Try for two or more in a line."
        }
        message.put(text(guidance, 13, mint))
        report.put(message)
        page.put(report)
        page.gap(16)
        val labels = row()
        labels.put(small("Wager", gold), wrap, 0, 1f)
        labels.put(text("Coins per line", 13, mint), wrap, wrap)
        page.put(labels)
        page.gap(8)
        val selector = row()
        val switches = mutableListOf<View>()
        wagers.forEachIndexed { index, amount ->
            if (index > 0) selector.gap(8)
            val choice = text(amount.toString(), 17, if (wager == amount) gold else mint, "sans-serif-medium").apply {
                gravity = Gravity.CENTER
                background = shape(if (wager == amount) color("3B4533") else panel, 8, if (wager == amount) gold else line)
                isSelected = amount == wager
                contentDescription = "$amount coins per line"
                touch(this) { if (!playing) { ledger.choose(garden, amount); render() } }
            }
            selector.put(choice, 45, 0, 1f)
            switches += choice
        }
        page.put(selector)
        page.gap(10)
        if (ledger.balance >= cost) {
            lateinit var play: TextView
            play = button("Play · $cost", true) {
                if (!playing) {
                    playing = true
                    val round = ledger.play(garden, wager)
                    if (round == null) {
                        playing = false
                        render()
                    } else {
                        play.text = "Reels in motion"
                        play.isEnabled = false
                        switches.forEach { it.isEnabled = false }
                        report.visibility = View.INVISIBLE
                        board.reveal(round) {
                            playing = false
                            render()
                            root.announceForAccessibility(if (round.reward > 0) "${round.reward} coins won" else "No match")
                        }
                    }
                }
            }
            page.put(play)
        } else {
            shortage(wager)
        }
        page.gap(5)
        val guide = text("Rewards & rules", 13, mint).apply {
            gravity = Gravity.CENTER
            touch(this) { go(Page.REWARDS) }
        }
        page.put(guide, 46)
    }

    private fun shortage(wager: Int) {
        page.put(text("This play needs ${garden.cost(wager)} coins.", 14, cream))
        page.gap(8)
        val lower = wagers.lastOrNull { ledger.balance >= garden.cost(it) }
        val action = when {
            lower != null -> button("Use wager $lower", true) { ledger.choose(garden, lower); render() }
            ledger.balance >= Garden.AMBER.cost(1) -> button("Play Amber Grove · 3", true) { ledger.choose(Garden.AMBER, 1); open(Garden.AMBER) }
            else -> button(if (ledger.giftReady()) "Collect daily gift" else "Next gift at midnight") { go(Page.GIFT) }
        }
        page.put(action)
    }

    private fun gift() {
        val ready = ledger.giftReady()
        heading("Daily Gift")
        val card = column().apply { background = shape(panel, 15, line); gravity = Gravity.CENTER_HORIZONTAL }
        val display = FrameLayout(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(color("344D3C"), panel))
            clipToOutline = true
        }
        display.addView(GiftHalo(this))
        display.addView(image(Mark.SUN), FrameLayout.LayoutParams(dp(150), dp(150), Gravity.CENTER))
        card.clipToOutline = true
        card.put(display, 230)
        card.put(small(if (ready) "Available today" else "Gift collected", gold).apply { gravity = Gravity.CENTER })
        card.gap(6)
        card.put(title("+100", 57).apply { gravity = Gravity.CENTER })
        card.put(text("Coins", 18, mint).apply { gravity = Gravity.CENTER })
        card.gap(16)
        val giftAction = column().apply { pad(16, 12) }
        if (ready) giftAction.put(button("Collect 100 coins", true) { ledger.claim(); render() })
        else {
            giftAction.put(text("Your next gift arrives at midnight.", 15, cream).apply { gravity = Gravity.CENTER })
            giftAction.gap(14)
            giftAction.put(button("Continue", true) { back() })
        }
        card.put(giftAction)
        page.put(card)
    }

    private fun rewards() {
        heading("Rewards", "Match identical symbols from the leftmost reel.")
        val grid = column().apply { background = shape(panel, 13, line); pad(8, 8) }
        Mark.entries.chunked(3).forEachIndexed { index, marks ->
            if (index > 0) grid.gap(5)
            val line = row()
            marks.forEachIndexed { col, mark ->
                if (col > 0) line.gap(5)
                val cell = column().apply { gravity = Gravity.CENTER; background = shape(color("2A4038"), 7); pad(2, 3) }
                cell.put(image(mark), 53, 56)
                cell.put(text(mark.title, 13, cream).apply { gravity = Gravity.CENTER })
                line.put(cell, 79, 0, 1f)
            }
            grid.put(line)
        }
        page.put(grid)
        page.gap(20)
        page.put(title("Line values", 26))
        page.gap(6)
        page.put(text("Each line pays its longest match. Add all winning lines, then multiply by your wager.", 14, mint))
        page.gap(10)
        val values = row()
        prizes.entries.forEachIndexed { index, (count, multiplier) ->
            if (index > 0) values.gap(5)
            val item = column().apply { background = shape(panel, 8, line); gravity = Gravity.CENTER; pad(3, 9) }
            item.put(small("$count alike").apply { gravity = Gravity.CENTER })
            item.gap(5)
            item.put(title("×$multiplier", 23).apply { gravity = Gravity.CENTER; setTextColor(gold) })
            values.put(item, wrap, 0, 1f)
        }
        page.put(values)
        page.gap(18)
        page.put(text("Amber Grove pays on three rows. Moonwell Garden also pays on two zigzag paths.", 14, mint))
    }
}
