package com.manhwatracker.app.data

/** Ayuda para el primer uso: qué extensiones sugerir a alguien que todavía no instaló ninguna. */
object Onboarding {
    /** Nombres de fuentes conocidas y de uso general, en el orden en que se sugieren. */
    private val keys = listOf("mangadex", "webtoon", "mangaplus", "manga plus")

    /**
     * Hasta [max] extensiones para empezar: de las fuentes conocidas, sin contenido +18, que sean del idioma del teléfono
     * o de "varios idiomas" y que todavía no estén instaladas. Vacío si el repositorio no trae ninguna.
     */
    fun startHere(all: List<RepoExt>, installedPkgs: Set<String>, deviceLang: String, max: Int = 4): List<RepoExt> {
        val ok = all.filter { it.nsfw == 0 && it.pkg !in installedPkgs && (it.lang == "all" || it.lang.equals(deviceLang, true)) }
        return keys.flatMap { k -> ok.filter { Sources.displayName(it).lowercase().contains(k) } }
            .distinctBy { it.pkg }
            .take(max)
    }

    /** ¿Mostrar la guía de primeros pasos? Solo mientras no haya ninguna extensión instalada. */
    fun isFirstTime(installedCodes: Collection<Long?>): Boolean = installedCodes.none { it != null }
}
