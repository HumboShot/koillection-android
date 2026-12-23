package com.humboshot.koillection.offline

import org.junit.Assert.assertEquals
import org.junit.Test

class SearchPatternTest {
    @Test
    fun pattern_isLowerCaseAndTrimmed() {
        assertEquals("%blå bog%", likePattern("  Blå BOG "))
    }

    @Test
    fun pattern_escapesLikeCharacters() {
        assertEquals("%100\\% a\\_b \\\\%", likePattern("100% a_b \\"))
    }

    @Test
    fun searchText_matchesPatternCase() {
        assertEquals("ærø", searchText("ÆRØ"))
    }
}
