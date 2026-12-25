package dev.redfox.alarmzy.domain.model

/**
 * Accent options: Bedrock's six mid-bright families. [swatch] is the family's main tone, shown in
 * the picker; the full tonal family lives in `ui/theme` (`toBedrock()`).
 */
enum class AccentColor(val displayName: String, val swatch: Long) {
    EMBER("Ember", 0xFFF2884B),
    TIDE("Tide", 0xFF4FA6E6),
    MOSS("Moss", 0xFF5CC28A),
    RED("Red", 0xFFEF3355),
    IRIS("Iris", 0xFF8E8BF0),
    SAND("Sand", 0xFFE3B04F);

    companion object {
        val DEFAULT = EMBER

        /**
         * Parses a persisted name. Names saved by older versions map to the nearest accent, so an
         * update keeps the user's choice; unknown names fall back to [DEFAULT].
         */
        fun fromName(name: String?): AccentColor = when (name) {
            // Alarmzy 2.x (Obsidian). Its white LUMINOUS has no counterpart and takes the default.
            "CRIMSON" -> RED
            "ELECTRIC" -> TIDE
            "SOLAR" -> SAND
            "EMERALD" -> MOSS
            // Renamed in Bedrock 0.2.0.
            "ROSE" -> RED
            else -> entries.firstOrNull { it.name == name } ?: DEFAULT
        }
    }
}
