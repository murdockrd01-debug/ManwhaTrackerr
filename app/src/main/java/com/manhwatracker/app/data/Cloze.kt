package com.manhwatracker.app.data

/**
 * Tarjeta de "completar el hueco": una frase de ejemplo con la palabra tapada.
 * Lógica pura, con pruebas.
 */
object Cloze {
    /** [answer] es la palabra tal como aparece en la frase (puede ser una forma como "running"). */
    class Item(val before: String, val after: String, val answer: String) {
        val prompt: String get() = before + "_____" + after
        val full: String get() = before + answer + after
    }

    /** Busca, entre las frases de ejemplo, la primera que contiene la palabra (o una forma simple: -s, -ed, -ing, running, making…). */
    fun build(text: String, example: String?): Item? {
        val t = text.trim()
        if (t.length < 2 || example.isNullOrBlank()) return null
        val single = t.all { it.isLetter() || it == '\'' }
        var body = Regex.escape(t)
        if (single) {
            // Formas simples: run → runs, running (la última letra se repite), make → making.
            val last = Regex.escape(t.last().toString())
            body += "(?:$last?(?:ed|ing)|s|es|d)?"
            if (t.length > 2 && t.endsWith("e")) body = "(?:$body|" + Regex.escape(t.dropLast(1)) + "ing)"
        }
        val re = Regex("(?i)(?<![\\p{L}\\p{N}])" + body + "(?![\\p{L}\\p{N}])")
        for (raw in example.lines()) {
            val line = raw.trim()
            if (line.length < 12) continue
            val m = re.find(line) ?: continue
            val before = line.substring(0, m.range.first)
            val after = line.substring(m.range.last + 1)
            if ((before + after).isBlank()) continue
            return Item(before, after, m.value)
        }
        return null
    }

    fun eligible(w: Word): Boolean = build(w.text, w.example) != null

    /** Vale escribir la forma de la frase o la palabra base; gana el mejor resultado. */
    fun accepts(typed: String, item: Item, base: String): Typing.Result {
        val a = Typing.check(typed, item.answer)
        val b = Typing.check(typed, base)
        return when {
            a == Typing.Result.EXACT || b == Typing.Result.EXACT -> Typing.Result.EXACT
            a == Typing.Result.CLOSE || b == Typing.Result.CLOSE -> Typing.Result.CLOSE
            else -> Typing.Result.WRONG
        }
    }
}
