package com.manhwatracker.app.data

/**
 * Repaso espaciado sencillo (cajas de Leitner).
 *
 * Una palabra nueva está en la caja 0. Cada vez que la sabes sube una caja y tarda más en volver:
 * caja 1 = 1 día, 2 = 3 días, 3 = 7 días, 4 = 14 días, 5 = 30 días.
 * Si la sabes estando en la caja 5, se marca como aprendida.
 * Si fallas, vuelve a la caja 0 y se repite en 10 minutos.
 */
object Srs {
    const val MAX_BOX = 5

    /** Máximo de tarjetas por ronda, para que no se haga eterno. */
    const val SESSION_MAX = 30

    private const val MINUTE = 60_000L
    private const val DAY = 24 * 60 * MINUTE

    /** Espera según la caja a la que acaba de subir la palabra (el índice 0 no se usa). */
    private val waits = longArrayOf(0, 1 * DAY, 3 * DAY, 7 * DAY, 14 * DAY, 30 * DAY)

    /** Cómo te fue con una tarjeta. */
    enum class Grade { AGAIN, HARD, GOOD, EASY }

    /** Difícil: se queda en su caja y vuelve antes (la mitad de su espera, mínimo 12 horas). */
    private fun hardWait(box: Int): Long = maxOf(12 * 60 * MINUTE, waits[box.coerceIn(0, MAX_BOX)] / 2)

    fun grade(w: Word, g: Grade, now: Long): Word = when (g) {
        Grade.AGAIN -> w.copy(box = 0, dueAt = now + 10 * MINUTE)
        Grade.HARD -> w.copy(dueAt = now + hardWait(w.box))
        Grade.GOOD -> when {
            w.box >= MAX_BOX -> w.copy(learned = true, dueAt = now, learnedAt = now)
            else -> { val box = w.box + 1; w.copy(box = box, dueAt = now + waits[box]) }
        }
        // Fácil: salta dos cajas (o se da por aprendida si ya estaba en la última).
        Grade.EASY -> when {
            w.box >= MAX_BOX -> w.copy(learned = true, dueAt = now, learnedAt = now)
            else -> { val box = minOf(MAX_BOX, w.box + 2); w.copy(box = box, dueAt = now + waits[box]) }
        }
    }

    fun next(w: Word, known: Boolean, now: Long): Word = grade(w, if (known) Grade.GOOD else Grade.AGAIN, now)

    /** Texto corto de la espera: "10 min", "12 h", "3 d". */
    fun waitLabel(ms: Long): String = when {
        ms < 60 * MINUTE -> "${maxOf(1, ((ms + MINUTE - 1) / MINUTE).toInt())} min"
        ms < DAY -> "${((ms + 60 * MINUTE - 1) / (60 * MINUTE)).toInt()} h"
        else -> "${((ms + DAY / 2) / DAY).toInt()} d"
    }

    /** Lo que se muestra debajo de cada botón: cuándo volvería la tarjeta (o "Aprendida"). */
    fun previewLabel(w: Word, g: Grade): String {
        val n = grade(w, g, 0)
        return if (n.learned && !w.learned) "Aprendida" else waitLabel(n.dueAt)
    }

    /** Marca o desmarca una palabra como aprendida a mano, guardando la fecha. */
    fun setLearned(w: Word, learned: Boolean, now: Long): Word =
        if (learned) w.copy(learned = true, learnedAt = if (w.learnedAt > 0) w.learnedAt else now)
        else w.copy(learned = false, learnedAt = 0)

    /**
     * Las tarjetas de una ronda.
     *
     * @param all false = solo las que ya tocan; true = todas las no aprendidas.
     * @param titleKey si no es null, solo las palabras de ese manhwa (ver [titleKeyOf]).
     * @param byUsefulness true = las más útiles primero (ver [Utility]); false = las que llevan más tiempo esperando.
     * @param writing true = modo escritura: solo sirven las que tienen traducción, porque es lo que se muestra.
     */
    fun queue(
        words: List<Word>, now: Long, all: Boolean, titleKey: String?, writing: Boolean,
        byUsefulness: Boolean = true,
        extra: ((Word) -> Boolean)? = null
    ): List<Word> =
        words.asSequence()
            .filter { !it.learned }
            .filter { all || it.dueAt <= now }
            .filter { titleKey == null || it.manhwaTitle?.let { t -> titleKeyOf(t) } == titleKey }
            .filter { !writing || !it.translation.isNullOrBlank() }
            .filter { extra == null || extra(it) }
            .sortedWith(
                if (byUsefulness)
                    compareBy<Word> { Utility.rank(Utility.tier(it.freq, it.text)) }
                        .thenByDescending { it.freq }
                        .thenBy { it.dueAt }
                        .thenBy { it.createdAt }
                else compareBy<Word>({ it.dueAt }, { it.createdAt })
            )
            .take(SESSION_MAX)
            .toList()
}
