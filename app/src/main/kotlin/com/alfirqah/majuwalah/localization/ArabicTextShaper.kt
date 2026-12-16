package com.alfirqah.majuwalah.localization

/**
 * Contextual Arabic letter shaper and BiDi visual-order converter for LibGDX BitmapFont / Scene2D.
 * LibGDX renders glyphs strictly left-to-right using Unicode codepoints; this shaper:
 *  1. Combines Lam + Alef variants into Arabic Presentation Forms-B ligatures.
 *  2. Selects Isolated, Final, Initial, or Medial presentation forms based on joining rules.
 *  3. Reorders RTL runs visually (while preserving LTR numbers and English tokens) per line.
 */
object ArabicTextShaper {

    private data class GlyphForms(
        val isolated: Char,
        val finalForm: Char,
        val initial: Char?,
        val medial: Char?
    )

    // Standard Arabic characters mapped to Unicode Presentation Forms-B
    private val formsMap: Map<Char, GlyphForms> = mapOf(
        '\u0621' to GlyphForms('\uFE80', '\uFE80', null, null), // Hamza
        '\u0622' to GlyphForms('\uFE81', '\uFE82', null, null), // Alef Madda
        '\u0623' to GlyphForms('\uFE83', '\uFE84', null, null), // Alef Hamza Above
        '\u0624' to GlyphForms('\uFE85', '\uFE86', null, null), // Waw Hamza
        '\u0625' to GlyphForms('\uFE87', '\uFE88', null, null), // Alef Hamza Below
        '\u0626' to GlyphForms('\uFE89', '\uFE8A', '\uFE8B', '\uFE8C'), // Yeh Hamza
        '\u0627' to GlyphForms('\uFE8D', '\uFE8E', null, null), // Alef
        '\u0628' to GlyphForms('\uFE8F', '\uFE90', '\uFE91', '\uFE92'), // Beh
        '\u0629' to GlyphForms('\uFE93', '\uFE94', null, null), // Teh Marbuta
        '\u062A' to GlyphForms('\uFE95', '\uFE96', '\uFE97', '\uFE98'), // Teh
        '\u062B' to GlyphForms('\uFE99', '\uFE9A', '\uFE9B', '\uFE9C'), // Theh
        '\u062C' to GlyphForms('\uFE9D', '\uFE9E', '\uFE9F', '\uFEA0'), // Jeem
        '\u062D' to GlyphForms('\uFEA1', '\uFEA2', '\uFEA3', '\uFEA4'), // Hah
        '\u062E' to GlyphForms('\uFEA5', '\uFEA6', '\uFEA7', '\uFEA8'), // Khah
        '\u062F' to GlyphForms('\uFEA9', '\uFEAA', null, null), // Dal
        '\u0630' to GlyphForms('\uFEAB', '\uFEAC', null, null), // Thal
        '\u0631' to GlyphForms('\uFEAD', '\uFEAE', null, null), // Reh
        '\u0632' to GlyphForms('\uFEAF', '\uFEB0', null, null), // Zain
        '\u0633' to GlyphForms('\uFEB1', '\uFEB2', '\uFEB3', '\uFEB4'), // Seen
        '\u0634' to GlyphForms('\uFEB5', '\uFEB6', '\uFEB7', '\uFEB8'), // Sheen
        '\u0635' to GlyphForms('\uFEB9', '\uFEBA', '\uFEBB', '\uFEBC'), // Sad
        '\u0636' to GlyphForms('\uFEBD', '\uFEBE', '\uFEBF', '\uFEC0'), // Dad
        '\u0637' to GlyphForms('\uFEC1', '\uFEC2', '\uFEC3', '\uFEC4'), // Tah
        '\u0638' to GlyphForms('\uFEC5', '\uFEC6', '\uFEC7', '\uFEC8'), // Zah
        '\u0639' to GlyphForms('\uFEC9', '\uFECA', '\uFECB', '\uFECC'), // Ain
        '\u063A' to GlyphForms('\uFECD', '\uFECE', '\uFECF', '\uFED0'), // Ghain
        '\u0640' to GlyphForms('\u0640', '\u0640', '\u0640', '\u0640'), // Tatweel
        '\u0641' to GlyphForms('\uFED1', '\uFED2', '\uFED3', '\uFED4'), // Feh
        '\u0642' to GlyphForms('\uFED5', '\uFED6', '\uFED7', '\uFED8'), // Qaf
        '\u0643' to GlyphForms('\uFED9', '\uFEDA', '\uFEDB', '\uFEDC'), // Kaf
        '\u0644' to GlyphForms('\uFEDD', '\uFEDE', '\uFEDF', '\uFEE0'), // Lam
        '\u0645' to GlyphForms('\uFEE1', '\uFEE2', '\uFEE3', '\uFEE4'), // Meem
        '\u0646' to GlyphForms('\uFEE5', '\uFEE6', '\uFEE7', '\uFEE8'), // Noon
        '\u0647' to GlyphForms('\uFEE9', '\uFEEA', '\uFEEB', '\uFEEC'), // Heh
        '\u0648' to GlyphForms('\uFEED', '\uFEEE', null, null), // Waw
        '\u0649' to GlyphForms('\uFEEF', '\uFEF0', null, null), // Alef Maksura
        '\u064A' to GlyphForms('\uFEF1', '\uFEF2', '\uFEF3', '\uFEF4')  // Yeh
    )

    private val lamAlefIsolated = mapOf(
        '\u0622' to '\uFEF5',
        '\u0623' to '\uFEF7',
        '\u0625' to '\uFEF9',
        '\u0627' to '\uFEFB'
    )

    private val lamAlefFinal = mapOf(
        '\u0622' to '\uFEF6',
        '\u0623' to '\uFEF8',
        '\u0625' to '\uFEFA',
        '\u0627' to '\uFEFC'
    )

    private fun isDiacritic(ch: Char): Boolean {
        return ch in '\u064B'..'\u065F' || ch == '\u0670'
    }

    private fun isArabicLetter(ch: Char): Boolean {
        return formsMap.containsKey(ch)
    }

    private fun isArabicPresentationOrLetter(ch: Char): Boolean {
        return isArabicLetter(ch) ||
            ch in '\uFE70'..'\uFEFF' ||
            ch == '\u060C' || ch == '\u061B' || ch == '\u061F'
    }

    private fun connectsLeft(ch: Char): Boolean {
        val forms = formsMap[ch] ?: return false
        return forms.initial != null || forms.medial != null
    }

    private fun connectsRight(ch: Char): Boolean {
        return formsMap.containsKey(ch)
    }

    fun shapeAndReorder(input: String): String {
        if (input.isEmpty()) return input
        return input.split('\n').joinToString("\n") { line ->
            shapeLine(line)
        }
    }

    private fun shapeLine(line: String): String {
        val hasArabic = line.any { isArabicLetter(it) }
        if (!hasArabic) return line

        val shaped = shapeArabicLetters(line)
        return reorderRtlLine(shaped)
    }

    private fun shapeArabicLetters(line: String): String {
        // Remove combining Arabic harakat before glyph shaping so FreeType renders crisp ligatures
        val clean = line.filterNot { isDiacritic(it) }
        val result = StringBuilder(clean.length)
        var i = 0
        while (i < clean.length) {
            val ch = clean[i]
            if (!isArabicLetter(ch)) {
                result.append(ch)
                i++
                continue
            }

            val prevConnects = i > 0 && connectsLeft(clean[i - 1])

            // Check Lam-Alef ligature
            if (ch == '\u0644' && i + 1 < clean.length && lamAlefIsolated.containsKey(clean[i + 1])) {
                val alef = clean[i + 1]
                val ligature = if (prevConnects) lamAlefFinal[alef]!! else lamAlefIsolated[alef]!!
                result.append(ligature)
                i += 2
                continue
            }

            val nextConnects = i + 1 < clean.length && connectsRight(clean[i + 1])
            val forms = formsMap[ch]!!

            val shapedChar = when {
                prevConnects && nextConnects && forms.medial != null -> forms.medial
                prevConnects && !nextConnects -> forms.finalForm
                !prevConnects && nextConnects && forms.initial != null -> forms.initial
                prevConnects && nextConnects && forms.medial == null -> forms.finalForm
                else -> forms.isolated
            }

            result.append(shapedChar)
            i++
        }
        return result.toString()
    }

    private enum class RunType { RTL, LTR, NEUTRAL }

    private fun charType(ch: Char): RunType {
        return when {
            isArabicPresentationOrLetter(ch) -> RunType.RTL
            ch.isLetterOrDigit() -> RunType.LTR
            else -> RunType.NEUTRAL
        }
    }

    /**
     * Reorders an RTL line into visual LTR drawing order while keeping embedded English words
     * and numbers in natural left-to-right reading order.
     */
    private fun reorderRtlLine(shaped: String): String {
        val tokens = mutableListOf<Pair<RunType, String>>()
        var i = 0
        while (i < shaped.length) {
            val ch = shaped[i]
            val type = charType(ch)
            val sb = StringBuilder()
            sb.append(ch)
            var j = i + 1
            while (j < shaped.length && charType(shaped[j]) == type) {
                sb.append(shaped[j])
                j++
            }
            tokens.add(type to sb.toString())
            i = j
        }

        val visual = StringBuilder(shaped.length)
        for (idx in tokens.indices.reversed()) {
            val (type, text) = tokens[idx]
            when (type) {
                RunType.RTL -> visual.append(text.reversed())
                RunType.LTR -> visual.append(text)
                RunType.NEUTRAL -> visual.append(swapMirroredChars(text.reversed()))
            }
        }
        return visual.toString()
    }

    private fun swapMirroredChars(text: String): String {
        return buildString(text.length) {
            for (ch in text) {
                append(
                    when (ch) {
                        '(' -> ')'
                        ')' -> '('
                        '[' -> ']'
                        ']' -> '['
                        '{' -> '}'
                        '}' -> '{'
                        '<' -> '>'
                        '>' -> '<'
                        else -> ch
                    }
                )
            }
        }
    }
}
