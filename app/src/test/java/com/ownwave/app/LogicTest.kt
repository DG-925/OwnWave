package com.ownwave.app

import com.ownwave.app.data.LyricLine
import com.ownwave.app.data.LyricsRepository
import com.ownwave.app.ui.screens.currentLineIndex
import com.ownwave.app.update.UpdateManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LogicTest {
    @Test fun versionComparison() {
        assertTrue(UpdateManager.isNewer("1.1.0", "1.0.0"))
        assertTrue(UpdateManager.isNewer("1.10.0", "1.9.3"))
        assertTrue(UpdateManager.isNewer("2.0", "1.9.9"))
        assertFalse(UpdateManager.isNewer("1.0.0", "1.0.0"))
        assertFalse(UpdateManager.isNewer("1.0.0", "1.0.1"))
        assertFalse(UpdateManager.isNewer("1.0", "1.0.0"))
    }

    @Test fun parsesLrc() {
        val lines = LyricsRepository.parseLrc(
            """
            [ar:Someone]
            [00:12.34]First line
            [00:05.5]Earlier line
            [01:02.123][01:30.00]Chorus
            [00:20.00]
            """.trimIndent()
        )
        assertEquals(
            listOf(
                LyricLine(5_500, "Earlier line"), LyricLine(12_340, "First line"), LyricLine(20_000, ""),
                LyricLine(62_123, "Chorus"), LyricLine(90_000, "Chorus"),
            ),
            lines
        )
    }

    @Test fun findsCurrentLine() {
        val lines = listOf(LyricLine(1000, "a"), LyricLine(5000, "b"), LyricLine(9000, "c"))
        assertEquals(-1, currentLineIndex(lines, 0))
        assertEquals(0, currentLineIndex(lines, 1000))
        assertEquals(1, currentLineIndex(lines, 6000))
        assertEquals(2, currentLineIndex(lines, 100_000))
    }
}
