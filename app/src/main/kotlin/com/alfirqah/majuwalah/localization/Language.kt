package com.alfirqah.majuwalah.localization

enum class Language(val code: String, val isRtl: Boolean) {
    AR("ar", true),
    EN("en", false);

    companion object {
        fun fromCode(code: String?): Language {
            return entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: AR
        }
    }
}
