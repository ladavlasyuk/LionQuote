package com.zentora.app.goalshift

import kotlin.random.Random

internal enum class Mark(val title: String, val image: Int) {
    LION("Lion", R.drawable.symbol_lion),
    PAW("Paw", R.drawable.symbol_paw),
    CRYSTAL("Sunstone", R.drawable.symbol_crystal),
    SUN("Sun", R.drawable.symbol_sun),
    MOON("Crescent", R.drawable.symbol_moon),
    ACACIA("Acacia", R.drawable.symbol_acacia),
    GATE("Garden Gate", R.drawable.symbol_gate),
    CROWN("Crown", R.drawable.symbol_crown),
    SCARAB("Scarab", R.drawable.symbol_scarab)
}

internal enum class Garden(val title: String, val period: String, val columns: Int) {
    AMBER("Amber Grove", "Day garden", 3),
    MOONWELL("Moonwell Garden", "Night garden", 5);

    val lines: List<List<Int>> = (0..2).map { row -> List(columns) { row } } +
        if (columns == 5) listOf(listOf(0, 1, 2, 1, 0), listOf(2, 1, 0, 1, 2)) else emptyList()

    fun cost(wager: Int) = lines.size * wager
    fun preview() = List(columns * 3) { Mark.entries[(it * 4 + ordinal * 2) % Mark.entries.size] }
}

internal val wagers = listOf(1, 2, 5)
internal val prizes = mapOf(2 to 5, 3 to 36, 4 to 60, 5 to 120)
internal data class Match(val line: Int, val length: Int, val value: Int)

internal data class Round(val garden: Garden, val wager: Int, val marks: List<Mark>) {
    init {
        require(wager in wagers && marks.size == garden.columns * 3)
    }
    val matches = garden.lines.mapIndexedNotNull { index, rows ->
        val first = marks[rows[0] * garden.columns]
        val length = rows.indices.takeWhile { col -> marks[rows[col] * garden.columns + col] == first }.size
        prizes[length]?.let { Match(index, length, it * wager) }
    }
    val reward = matches.sumOf { it.value }

    fun encode() = wager.toString() + ":" + marks.joinToString("") { it.ordinal.toString() }

    companion object {
        fun draw(garden: Garden, wager: Int, random: Random = Random.Default) =
            Round(garden, wager, List(garden.columns * 3) { Mark.entries[random.nextInt(Mark.entries.size)] })

        fun read(garden: Garden, stored: String?): Round? {
            if (stored == null) return null
            val parts = stored.split(':', limit = 2)
            val wager = parts[0].toIntOrNull() ?: return null
            if (parts.size != 2 || wager !in wagers || parts[1].length != garden.columns * 3) return null
            val marks = parts[1].map { Mark.entries.getOrNull(it.digitToIntOrNull() ?: return null) ?: return null }
            return Round(garden, wager, marks)
        }
    }
}
