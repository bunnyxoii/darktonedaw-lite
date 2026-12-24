package com.bunny.cryptwave

import com.bunny.cryptwave.engine.SynthBrowser
import com.bunny.cryptwave.engine.SynthPresets
import org.junit.Assert.*
import org.junit.Test

/** 260-sound browser pop-up logic + order permutations (Dec 15). */
class SynthBrowserTest {
    @Test fun allSoundsReachableByCategoryAndSearch() {
        assertEquals(260, SynthPresets.ALL.size)
        assertEquals(260, SynthBrowser.filter(SynthPresets.ALL, "", "All").size)
        var total = 0
        for (cat in SynthPresets.CATEGORIES) {
            val inCat = SynthBrowser.filter(SynthPresets.ALL, "", cat)
            assertTrue("$cat empty", inCat.isNotEmpty())
            assertTrue(inCat.all { it.category == cat })
            total += inCat.size
        }
        assertEquals(260, total)
        assertTrue(SynthBrowser.filter(SynthPresets.ALL, "bell", "All").size >= 14)
        assertTrue(SynthBrowser.filter(SynthPresets.ALL, "horror", "Horror")
            .all { it.category == "Horror" })
        assertTrue(SynthBrowser.filter(SynthPresets.ALL, "zzzznope", "All").isEmpty())
    }

    @Test fun mySoundsAndPrevNextWrapInAnyOrder() {
        val mine = SynthPresets.byName("Glass Lead").copy()
            .apply { name = "My Glass"; category = "My Sounds" }
        val all = SynthPresets.ALL + mine
        assertEquals(listOf("My Glass"),
            SynthBrowser.filter(all, "", "My Sounds").map { it.name })
        // Rapid prev/next in awkward orders never crashes or sticks.
        var cur = SynthPresets.ALL.first().name
        repeat(300) { cur = SynthBrowser.neighbor(SynthPresets.ALL, cur, 1).name }
        repeat(300) { cur = SynthBrowser.neighbor(SynthPresets.ALL, cur, -1).name }
        assertEquals(SynthPresets.ALL.first().name, cur)
        assertEquals(SynthPresets.ALL.first().name,
            SynthBrowser.neighbor(SynthPresets.ALL, "Init Synth", 1).name)
        assertEquals("Init Synth",
            SynthBrowser.neighbor(SynthPresets.ALL,
                SynthPresets.ALL.first().name, -1).name)
        // Unknown current (deleted My Sound) lands safely on first.
        assertEquals(SynthPresets.ALL.first().name,
            SynthBrowser.neighbor(SynthPresets.ALL, "Gone Sound", 1).name)
    }

    @Test fun filterOrderDoesNotChangeResult() {
        val a = SynthBrowser.filter(SynthPresets.ALL, "dark", "Pad")
        val b = SynthBrowser.filter(
            SynthBrowser.filter(SynthPresets.ALL, "", "Pad"), "dark", "All")
        assertEquals(a.map { it.name }, b.map { it.name })
    }

    @Test fun clearedFilterAlwaysShowsEverySound() {
        // The browser resets to All + empty search on every open,
        // and Show All clears both: that state is the whole library,
        // including My Sounds, whatever was filtered before.
        val mine = SynthPresets.byName("Glass Lead").copy()
            .apply { name = "My Glass"; category = "My Sounds" }
        val all = SynthPresets.ALL + mine
        assertEquals(all.size, SynthBrowser.filter(all, "", "All").size)
        assertEquals(all.map { it.name },
            SynthBrowser.filter(all, "   ", "All").map { it.name })
        // Narrowing then clearing brings everything back.
        assertTrue(SynthBrowser.filter(all, "bell", "Bell").size < all.size)
        assertEquals(all.size, SynthBrowser.filter(all, "", "All").size)
        // Every category chip count adds up to the library, so no
        // sound is hidden between categories.
        var chipTotal = SynthBrowser.filter(all, "", "My Sounds").size
        for (cat in SynthPresets.CATEGORIES) {
            chipTotal += SynthBrowser.filter(all, "", cat).size
        }
        assertEquals(all.size, chipTotal)
    }

    @Test fun multiWordSearchFindsSoundsInsteadOfNothing() {
        val darkPads = SynthBrowser.filter(SynthPresets.ALL, "dark pad", "All")
        assertTrue("dark pad found nothing", darkPads.isNotEmpty())
        assertTrue(darkPads.all {
            "dark" in (it.name + it.category).lowercase() &&
                "pad" in (it.name + it.category).lowercase()
        })
        // Word order does not matter; extra spaces do not matter.
        assertEquals(darkPads.map { it.name },
            SynthBrowser.filter(SynthPresets.ALL, "  pad   dark ", "All")
                .map { it.name })
        // Searching a sound's own name always finds that sound.
        for (patch in SynthPresets.ALL) {
            val found = SynthBrowser.filter(
                SynthPresets.ALL, patch.name, "All")
            assertTrue("${patch.name} not findable by name",
                found.any { it.name == patch.name })
        }
    }

    @Test fun prevNextCyclesThroughWholeLibrary() {
        var cur = SynthPresets.ALL.first().name
        val seen = mutableSetOf(cur)
        repeat(SynthPresets.ALL.size - 1) {
            cur = SynthBrowser.neighbor(SynthPresets.ALL, cur, 1).name
            seen.add(cur)
        }
        assertEquals(SynthPresets.ALL.size, seen.size)
        assertEquals(SynthPresets.ALL.first().name,
            SynthBrowser.neighbor(SynthPresets.ALL, cur, 1).name)
    }
}
