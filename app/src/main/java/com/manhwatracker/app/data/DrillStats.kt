package com.manhwatracker.app.data

/** Aciertos y fallos por estructura en los ejercicios, para repetir más las que fallas. */
object DrillStats {
    class Stat(val right: Int, val wrong: Int, val last: Long) {
        val total get() = right + wrong
        val accuracy get() = if (total == 0) 0f else right.toFloat() / total
    }

    private const val DAY = 86_400_000.0

    /** Formato guardado: "id:aciertos:fallos:últimaVez;id:…". Ignora entradas dañadas. */
    fun parse(s: String): Map<String, Stat> {
        val out = LinkedHashMap<String, Stat>()
        for (part in s.split(';')) {
            val f = part.split(':')
            if (f.size != 4) continue
            val r = f[1].toIntOrNull() ?: continue
            val w = f[2].toIntOrNull() ?: continue
            val t = f[3].toLongOrNull() ?: continue
            if (f[0].isNotBlank() && r >= 0 && w >= 0) out[f[0]] = Stat(r, w, t)
        }
        return out
    }

    fun encode(m: Map<String, Stat>): String = m.entries.joinToString(";") { "${it.key}:${it.value.right}:${it.value.wrong}:${it.value.last}" }

    fun record(m: Map<String, Stat>, id: String, ok: Boolean, now: Long): Map<String, Stat> {
        val old = m[id]
        val n = Stat((old?.right ?: 0) + if (ok) 1 else 0, (old?.wrong ?: 0) + if (ok) 0 else 1, now)
        return m + (id to n)
    }

    /** Qué tanto conviene practicar esta estructura (siempre > 0): más si fallas más y si hace tiempo que no la ves. */
    fun weight(s: Stat?, now: Long): Double {
        if (s == null || s.total == 0) return 1.5
        val days = ((now - s.last) / DAY).coerceIn(0.0, 30.0)
        return 0.3 + (1.0 - s.accuracy) * 3.0 + days * 0.05
    }

    /** Las [n] estructuras con peor porcentaje de aciertos (solo las que tienen algún fallo). */
    fun weakest(m: Map<String, Stat>, n: Int): List<Pair<String, Stat>> =
        m.entries.filter { it.value.wrong > 0 }.sortedWith(compareBy({ it.value.accuracy }, { -it.value.wrong })).take(n).map { it.key to it.value }
}
