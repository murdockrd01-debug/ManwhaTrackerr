package com.manhwatracker.app.data

/** Escribe una lista de capítulos de forma corta: [1, 2, 3, 4, 7, 9, 10] → "1–4, 7, 9–10". */
object ChapterRanges {
    fun label(numbers: List<Double>, maxGroups: Int = 6): String {
        val sorted = numbers.filter { it >= 0.0 }.distinct().sorted()
        if (sorted.isEmpty()) return ""
        val groups = ArrayList<String>()
        var i = 0
        while (i < sorted.size) {
            val start = sorted[i]
            if (!isWhole(start)) { groups += fmt(start); i++; continue }
            var j = i
            while (j + 1 < sorted.size && isWhole(sorted[j + 1]) && sorted[j + 1] - sorted[j] == 1.0) j++
            groups += if (j == i) fmt(start) else fmt(start) + "–" + fmt(sorted[j])
            i = j + 1
        }
        return if (groups.size <= maxGroups) groups.joinToString(", ")
        else groups.take(maxGroups).joinToString(", ") + "…"
    }

    private fun isWhole(d: Double) = d == Math.floor(d)
    private fun fmt(d: Double) = if (isWhole(d)) d.toLong().toString() else d.toString()
}
