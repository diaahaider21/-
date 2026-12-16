package com.alfirqah.majuwalah.localization

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ArabicTextShaperTest {

    @Test
    fun englishTextPassesThroughUnchanged() {
        val input = "Desert Conflict - Phase 8"
        assertEquals(input, ArabicTextShaper.shapeAndReorder(input))
    }

    @Test
    fun arabicTextIsShapedAndReordered() {
        val input = "الفرقة المجوقلة"
        val output = ArabicTextShaper.shapeAndReorder(input)
        assertNotEquals(input, output)
        assertTrue(output.isNotEmpty())
    }

    @Test
    fun lamAlefLigatureIsApplied() {
        val output = ArabicTextShaper.shapeAndReorder("لا")
        assertEquals("\uFEFB", output)
    }

    @Test
    fun mixedArabicWithParenthesesAndDigitsShapesCleanly() {
        val input = "الحملة العسكرية (6 مهام)"
        val output = ArabicTextShaper.shapeAndReorder(input)
        assertTrue(output.contains("6"))
        assertTrue(output.contains("(") && output.contains(")"))
        assertNotEquals(input, output)
    }

    @Test
    fun localizationSwitchesBetweenArabicRtlAndEnglishLtr() {
        LocalizationManager.setLanguage(Language.AR)
        assertTrue(LocalizationManager.isRtl())
        assertEquals("الفرقة المجوقلة", LocalizationManager.raw("app_title"))
        assertNotEquals("menu_load_saved", LocalizationManager.t("menu_load_saved"))
        assertNotEquals("hud_save_match", LocalizationManager.t("hud_save_match"))

        LocalizationManager.setLanguage(Language.EN)
        assertFalse(LocalizationManager.isRtl())
        assertEquals("AL-FIRQAH AL-MUJAWWALAH", LocalizationManager.t("app_title"))
        assertEquals("Load Saved Match", LocalizationManager.t("menu_load_saved"))
        assertEquals("Save Match", LocalizationManager.t("hud_save_match"))

        // Restore default AR
        LocalizationManager.setLanguage(Language.AR)
    }
}
