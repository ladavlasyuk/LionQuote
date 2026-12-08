package com.zentora.app.goalshift

import android.content.SharedPreferences
import java.util.Calendar
import kotlin.random.Random

internal const val DAILY_GIFT = 100L
internal const val OPENING_BALANCE = 300L

internal fun localDay(clock: Calendar = Calendar.getInstance()): Int =
    clock.get(Calendar.YEAR) * 10000 + (clock.get(Calendar.MONTH) + 1) * 100 + clock.get(Calendar.DAY_OF_MONTH)

internal class SlotLedger(private val data: SharedPreferences) {
    private companion object { val lock = Any() }

    val balance get() = data.getLong("coins", OPENING_BALANCE)
    fun giftReady(day: Int = localDay()) = day > data.getInt("gift_day", 0)
    fun best(garden: Garden) = data.getInt("best_${garden.name}", 0)
    fun last(garden: Garden) = Round.read(garden, data.getString("round_${garden.name}", null))
    fun wager(garden: Garden) = data.getInt("wager_${garden.name}", 1).takeIf { it in wagers } ?: 1

    fun choose(garden: Garden, wager: Int) {
        require(wager in wagers)
        data.edit().putInt("wager_${garden.name}", wager).apply()
    }

    fun claim(day: Int = localDay()): Boolean = synchronized(lock) {
        if (!giftReady(day)) return@synchronized false
        data.edit().putLong("coins", balance + DAILY_GIFT).putInt("gift_day", day).commit()
    }

    fun play(garden: Garden, wager: Int, random: Random = Random.Default): Round? = synchronized(lock) {
        require(wager in wagers)
        val cost = garden.cost(wager)
        if (balance < cost) return@synchronized null
        val round = Round.draw(garden, wager, random)
        val saved = data.edit()
            .putLong("coins", balance - cost + round.reward)
            .putString("round_${garden.name}", round.encode())
            .putInt("best_${garden.name}", maxOf(best(garden), round.reward))
            .commit()
        round.takeIf { saved }
    }
}
