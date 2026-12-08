package com.zentora.app.goalshift

import android.content.Context
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

class SlotUiTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext
    private val data get() = context.getSharedPreferences("lion_slots", Context.MODE_PRIVATE)
    private val ledger get() = SlotLedger(data)

    private fun View.findLabel(value: String): View? {
        if (this is TextView && text.toString() == value || contentDescription?.toString() == value) return this
        if (this is ViewGroup) for (index in 0 until childCount) {
            getChildAt(index).findLabel(value)?.let { return it }
        }
        return null
    }

    private fun click(session: ActivityScenario<MainActivity>, label: String) = session.onActivity { activity ->
        var v = activity.window.decorView.findLabel(label) ?: error("Missing control: $label")
        while (!v.isClickable) v = v.parent as? View ?: error("Inactive control: $label")
        assertTrue(v.isEnabled && v.performClick())
    }

    private fun settle(session: ActivityScenario<MainActivity>, label: String) {
        val deadline = SystemClock.elapsedRealtime() + 5000
        do {
            var found = false
            session.onActivity { found = it.window.decorView.findLabel(label) != null }
            if (found) return
            SystemClock.sleep(40)
        } while (SystemClock.elapsedRealtime() < deadline)
        error("Timed out waiting for $label")
    }

    private fun capture(game: ActivityScenario<MainActivity>, name: String) {
        instrumentation.waitForIdleSync()
        SystemClock.sleep(300)
        game.onActivity { activity ->
            val insets = requireNotNull(ViewCompat.getRootWindowInsets(activity.window.decorView))
            assertFalse("Status bar is visible on $name", insets.isVisible(WindowInsetsCompat.Type.statusBars()))
        }
        val bitmap = instrumentation.uiAutomation.takeScreenshot() ?: error("Display capture failed")
        try {
            val dir = File(context.cacheDir, "garden-captures")
            dir.mkdirs()
            File(dir, "$name.png").outputStream().use { out ->
                check(bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out))
            }
        } finally { bitmap.recycle() }
    }

    @Test fun lowBalanceAndInterruptedPlay() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("exerciseWallet") == "true")
        check(data.all.isEmpty()) { "This check requires fresh game data on the disposable emulator." }
        try {
            data.edit().putLong("coins", 4).putInt("gift_day", localDay()).commit()
            ActivityScenario.launch(MainActivity::class.java).use { game ->
                click(game, "Choose a garden")
                click(game, "Moonwell\nGarden")
                click(game, "Play Amber Grove · 3")
                click(game, "5 coins per line")
                click(game, "Use wager 1")
                game.onActivity {
                    val play = it.window.decorView.findLabel("Play · 3")!!
                    play.performClick()
                    val settled = ledger.balance
                    play.performClick()
                    assertEquals(settled, ledger.balance)
                }
                val round = ledger.last(Garden.AMBER)!!
                val settled = ledger.balance
                game.recreate()
                assertEquals(round, ledger.last(Garden.AMBER))
                assertEquals(settled, ledger.balance)
            }
            data.edit().putLong("coins", 0).commit()
            ActivityScenario.launch(MainActivity::class.java).use { game ->
                click(game, "Choose a garden")
                click(game, "Amber\nGrove")
                click(game, "Next gift at midnight")
                settle(game, "Your next gift arrives at midnight.")
                assertEquals(0L, ledger.balance)
            }
        } finally {
            data.edit().clear().commit()
        }
    }

    @Test fun reopenAfterProcessStop() {
        val args = InstrumentationRegistry.getArguments()
        val expected = args.getString("expectedCoins")?.toLongOrNull()
        assumeTrue(expected != null)
        ActivityScenario.launch(MainActivity::class.java).use { game ->
            assertEquals(expected!!, ledger.balance)
            click(game, "Choose a garden")
            for (garden in Garden.entries) {
                val round = ledger.last(garden)!!
                assertEquals(args.getString(garden.name), round.encode())
                click(game, garden.title.replace(" ", "\n"))
                settle(game, "+${round.reward} coins")
                click(game, "Back")
            }
        }
    }

    @Test fun captureMediumPhone() {
        // Explicit opt-in for an isolated emulator. The ordinary test suite preserves the player's wallet.
        assumeTrue(InstrumentationRegistry.getArguments().getString("captureGardens") == "true")
        check(data.all.isEmpty()) { "Captures require fresh game data on the disposable emulator." }
        ActivityScenario.launch(MainActivity::class.java).use { game ->
            capture(game, "01-home")
            click(game, "Choose a garden")
            capture(game, "02-gardens")
            click(game, "Back")
            click(game, "Daily Gift")
            click(game, "Collect 100 coins")
            assertEquals(400L, ledger.balance)
            capture(game, "03-daily-gift")
            click(game, "Continue")
            click(game, "Choose a garden")
            click(game, "Amber\nGrove")
            click(game, "2 coins per line")
            capture(game, "04-amber-wager")
            fun playUntil(garden: Garden, cost: Int, desired: (Round) -> Boolean) {
                repeat(90) {
                    val before = ledger.balance
                    click(game, "Play · $cost")
                    val result = ledger.last(garden)!!
                    assertEquals(before - cost + result.reward, ledger.balance)
                    settle(game, "Play · $cost")
                    if (desired(result)) return
                }
                error("No qualifying line appeared during capture")
            }
            playUntil(Garden.AMBER, 6) { it.reward > 0 }
            capture(game, "05-amber-win")
            val after = ledger.balance
            game.recreate()
            assertEquals(after, ledger.balance)
            settle(game, "Play · 6")
            click(game, "Back")
            click(game, "Moonwell\nGarden")
            capture(game, "06-moonwell-wager")
            playUntil(Garden.MOONWELL, 5) { round -> round.matches.any { it.line >= 3 } }
            capture(game, "07-moonwell-win")
            click(game, "Rewards & rules")
            capture(game, "08-rewards")
        }
    }
}
