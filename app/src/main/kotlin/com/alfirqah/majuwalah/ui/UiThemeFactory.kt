package com.alfirqah.majuwalah.ui

import com.alfirqah.majuwalah.localization.Language
import com.alfirqah.majuwalah.localization.LocalizationManager
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator
import com.badlogic.gdx.scenes.scene2d.ui.Label
import com.badlogic.gdx.scenes.scene2d.ui.ProgressBar
import com.badlogic.gdx.scenes.scene2d.ui.Skin
import com.badlogic.gdx.scenes.scene2d.ui.Slider
import com.badlogic.gdx.scenes.scene2d.ui.TextButton
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable
import com.badlogic.gdx.utils.Disposable

/**
 * Generates military Scene2D skin and FreeType fonts with full Arabic + Presentation Forms-B
 * and English character sets.
 */
class UiThemeFactory : Disposable {

    val skin: Skin = Skin()
    private val generatedTextures = mutableListOf<Texture>()

    lateinit var titleFont: BitmapFont
        private set
    lateinit var bodyFont: BitmapFont
        private set
    lateinit var smallFont: BitmapFont
        private set

    init {
        rebuildForLanguage(LocalizationManager.currentLanguage)
    }

    fun rebuildForLanguage(language: Language) {
        disposeFontsOnly()
        disposeGeneratedTextures()

        val boldPath = if (language == Language.AR) {
            "fonts/NotoSansArabic-Bold.ttf"
        } else {
            "fonts/NotoSans-Bold.ttf"
        }
        val regularPath = if (language == Language.AR) {
            "fonts/NotoSansArabic-Regular.ttf"
        } else {
            "fonts/NotoSans-Regular.ttf"
        }

        val charset = buildSupportedCharset()
        titleFont = generateFont(boldPath, 34, charset, Color(0.95f, 0.89f, 0.72f, 1f))
        bodyFont = generateFont(regularPath, 21, charset, Color(0.93f, 0.94f, 0.91f, 1f))
        smallFont = generateFont(regularPath, 16, charset, Color(0.82f, 0.84f, 0.79f, 1f))

        configureSkinStyles()
    }

    private fun generateFont(path: String, sizePx: Int, charset: String, color: Color): BitmapFont {
        val generator = FreeTypeFontGenerator(Gdx.files.internal(path))
        val param = FreeTypeFontGenerator.FreeTypeFontParameter().apply {
            size = sizePx
            characters = charset
            this.color = color
            shadowOffsetX = 1
            shadowOffsetY = 1
            shadowColor = Color(0f, 0f, 0f, 0.65f)
            minFilter = Texture.TextureFilter.Linear
            magFilter = Texture.TextureFilter.Linear
        }
        val font = generator.generateFont(param)
        generator.dispose()
        return font
    }

    private fun buildSupportedCharset(): String {
        val sb = StringBuilder()
        sb.append(FreeTypeFontGenerator.DEFAULT_CHARS)
        // Standard Arabic block (0600..06FF)
        for (c in '\u0600'..'\u06FF') sb.append(c)
        // Arabic Presentation Forms-B (FE70..FEFF) used by ArabicTextShaper
        for (c in '\uFE70'..'\uFEFF') sb.append(c)
        // Tactical symbols
        sb.append("•⚡$+")
        return sb.toString()
    }

    private fun makeSolidDrawable(color: Color): TextureRegionDrawable {
        val pm = Pixmap(2, 2, Pixmap.Format.RGBA8888)
        pm.setColor(color)
        pm.fill()
        val tex = Texture(pm)
        pm.dispose()
        generatedTextures.add(tex)
        return TextureRegionDrawable(TextureRegion(tex))
    }

    private fun configureSkinStyles() {
        val panelBg = makeSolidDrawable(Color(0.08f, 0.11f, 0.09f, 0.86f))
        val cardBg = makeSolidDrawable(Color(0.13f, 0.17f, 0.14f, 0.92f))
        val btnUp = makeSolidDrawable(Color(0.20f, 0.27f, 0.20f, 0.95f))
        val btnOver = makeSolidDrawable(Color(0.28f, 0.37f, 0.27f, 0.98f))
        val btnDown = makeSolidDrawable(Color(0.58f, 0.45f, 0.18f, 0.98f))
        val btnAccent = makeSolidDrawable(Color(0.68f, 0.50f, 0.17f, 0.96f))
        val sliderTrack = makeSolidDrawable(Color(0.22f, 0.25f, 0.22f, 1f))
        val sliderKnob = makeSolidDrawable(Color(0.85f, 0.67f, 0.26f, 1f))

        skin.add("panelBg", panelBg)
        skin.add("cardBg", cardBg)
        skin.add("btnAccent", btnAccent)

        skin.add("title", Label.LabelStyle(titleFont, Color.WHITE))
        skin.add("default", Label.LabelStyle(bodyFont, Color.WHITE))
        skin.add("small", Label.LabelStyle(smallFont, Color.WHITE))
        skin.add("gold", Label.LabelStyle(bodyFont, Color(0.92f, 0.75f, 0.32f, 1f)))

        skin.add(
            "default",
            TextButton.TextButtonStyle(btnUp, btnDown, btnDown, bodyFont).apply {
                over = btnOver
                fontColor = Color(0.95f, 0.95f, 0.90f, 1f)
            }
        )

        skin.add(
            "accent",
            TextButton.TextButtonStyle(btnAccent, btnDown, btnDown, bodyFont).apply {
                over = btnOver
                fontColor = Color(0.08f, 0.09f, 0.07f, 1f)
            }
        )

        skin.add(
            "small",
            TextButton.TextButtonStyle(btnUp, btnDown, btnDown, smallFont).apply {
                over = btnOver
                fontColor = Color(0.94f, 0.94f, 0.89f, 1f)
            }
        )

        skin.add(
            "default-horizontal",
            Slider.SliderStyle(sliderTrack, sliderKnob).apply {
                knobBefore = makeSolidDrawable(Color(0.75f, 0.58f, 0.22f, 1f))
            }
        )

        skin.add(
            "default-horizontal",
            ProgressBar.ProgressBarStyle(sliderTrack, sliderKnob)
        )
    }

    private fun disposeFontsOnly() {
        if (::titleFont.isInitialized) titleFont.dispose()
        if (::bodyFont.isInitialized) bodyFont.dispose()
        if (::smallFont.isInitialized) smallFont.dispose()
    }

    private fun disposeGeneratedTextures() {
        generatedTextures.forEach { it.dispose() }
        generatedTextures.clear()
    }

    override fun dispose() {
        disposeFontsOnly()
        disposeGeneratedTextures()
        skin.dispose()
    }
}
