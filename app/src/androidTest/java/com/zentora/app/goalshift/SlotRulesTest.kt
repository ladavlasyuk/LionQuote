package com.zentora.app.goalshift

import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class SlotRulesTest {
    private fun <T> withLedger(check: (android.content.SharedPreferences, SlotLedger) -> T): T {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "test-ledger-" + java.util.UUID.randomUUID()
        val data = context.getSharedPreferences(name, Context.MODE_PRIVATE)
        try { return check(data, SlotLedger(data)) }
        finally { context.deleteSharedPreferences(name) }
    }

    @Test fun rewardsUseLongestPrefixOnEachLine() {
        val g = Garden.MOONWELL
        for ((length, multiplier) in prizes) {
            val marks = g.preview().toMutableList()
            for (col in 0 until g.columns) marks[col] = if (col < length) Mark.LION else Mark.CROWN
            val round = Round(g, 2, marks)
            assertEquals(Match(0, length, multiplier * 2), round.matches.single { it.line == 0 })
        }
        val notFromLeft = listOf(Mark.PAW, Mark.SUN, Mark.SUN, Mark.SUN, Mark.SUN) + g.preview().drop(5)
        assertFalse(Round(g, 1, notFromLeft).matches.any { it.line == 0 })
        for (garden in Garden.entries) {
            val count = garden.columns * 3
            val round = Round(garden, 5, List(count) { Mark.LION })
            assertEquals(garden.lines.size, round.matches.size)
            assertEquals(garden.cost(5) * prizes.getValue(garden.columns), round.reward)
            assertEquals(round, Round.read(garden, round.encode()))
            assertNull(Round.read(garden, "5:123"))
        }
    }

    @Test fun diagonalsFollowBothGardenPaths() {
        for ((line, rows) in listOf(listOf(0, 1, 2, 1, 0), listOf(2, 1, 0, 1, 2)).withIndex()) {
            val marks = Garden.MOONWELL.preview().map { if (it == Mark.LION) Mark.PAW else it }.toMutableList()
            rows.forEachIndexed { col, row -> marks[row * 5 + col] = Mark.LION }
            val round = Round(Garden.MOONWELL, 2, marks)
            assertTrue(Match(line + 3, 5, 240) in round.matches)
        }
    }

    @Test fun balanceAndBestSurviveNewLedgerInstances() = withLedger { data, ledger ->
        assertEquals(300L, ledger.balance)
        val best = mutableMapOf<Garden, Int>()
        repeat(15) { index ->
            val garden = Garden.entries[index % 2]
            ledger.choose(garden, 2)
            val before = ledger.balance
            val round = ledger.play(garden, 2, Random(index))!!
            best[garden] = maxOf(best[garden] ?: 0, round.reward)
            val restored = SlotLedger(data)
            assertEquals(before - garden.cost(2) + round.reward, restored.balance)
            assertEquals(round, restored.last(garden))
            assertEquals(best.getValue(garden), restored.best(garden))
            assertEquals(2, restored.wager(garden))
        }
    }

    @Test fun giftIsOncePerLocalDayAcrossRestarts() = withLedger { data, ledger ->
        assertTrue(ledger.claim(20261231))
        assertFalse(SlotLedger(data).claim(20261231))
        assertFalse(ledger.claim(20261230))
        assertTrue(ledger.claim(20270101))
        assertFalse(ledger.giftReady(20270101))
        assertEquals(500L, ledger.balance)
    }

    @Test fun unaffordablePlayDoesNotTouchLastRoundOrFunds() = withLedger { data, ledger ->
        val previous = ledger.play(Garden.AMBER, 1, Random(7))
        data.edit().putLong("coins", 3L).commit()
        assertNull(ledger.play(Garden.MOONWELL, 1))
        assertNull(ledger.play(Garden.AMBER, 2))
        assertEquals(previous, ledger.last(Garden.AMBER))
        assertEquals(3L, ledger.balance)
        assertNotNull(ledger.play(Garden.AMBER, 1))
    }
}
