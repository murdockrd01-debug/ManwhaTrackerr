package com.manhwatracker.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingTest {
    private fun ext(name: String, pkg: String, lang: String = "all", nsfw: Int = 0) = RepoExt(name = "Tachiyomi: $name", pkg = pkg, lang = lang, nsfw = nsfw)

    private val repo = listOf(
        ext("WEBTOON", "w", "en"), ext("WEBTOON", "w_es", "es"), ext("MangaDex", "md"),
        ext("Otra", "o"), ext("MangaDex Adult", "mda", nsfw = 1), ext("MANGA Plus by SHUEISHA", "mp", "en")
    )

    @Test fun suggestsKnownSourcesInOrderForDeviceLanguage() {
        assertEquals(listOf("md", "w_es"), Onboarding.startHere(repo, emptySet(), "es").map { it.pkg })
        assertEquals(listOf("md", "w", "mp"), Onboarding.startHere(repo, emptySet(), "en").map { it.pkg })
    }

    @Test fun skipsInstalledAdultAndRespectsMax() {
        assertEquals(listOf("w"), Onboarding.startHere(repo, setOf("md", "mp"), "en").map { it.pkg })
        assertEquals(1, Onboarding.startHere(repo, emptySet(), "en", max = 1).size)
        assertTrue(Onboarding.startHere(repo, emptySet(), "en").none { it.pkg == "mda" })
        assertTrue(Onboarding.startHere(emptyList(), emptySet(), "es").isEmpty())
    }

    @Test fun firstTimeOnlyWhenNothingInstalled() {
        assertTrue(Onboarding.isFirstTime(listOf(null, null)))
        assertTrue(Onboarding.isFirstTime(emptyList()))
        assertFalse(Onboarding.isFirstTime(listOf(null, 3L)))
    }
}
