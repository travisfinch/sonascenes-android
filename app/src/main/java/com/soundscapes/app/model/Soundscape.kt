package com.soundscapes.app.model

import androidx.compose.ui.graphics.Color

/**
 * Curated twelve ambient environments for the balanced 4x3 tablet Soundscapes gallery,
 * with Soft Noise, Dark Noise, and Resonance grouped as the final three abstract/tonal scenes.
 */
enum class Soundscape(
    val id: String,
    val title: String,
    val subtitle: String,
    val moodTag: String,
    val primaryColor: Color,
    val secondaryColor: Color,
    val accentColor: Color,
    val deepBackground: Color,
    val highlightColor: Color
) {
    FIREPLACE(
        id = "fireplace",
        title = "Fireplace",
        subtitle = "Warm embers & hearth crackle",
        moodTag = "Cozy",
        primaryColor = Color(0xFFD9531E),
        secondaryColor = Color(0xFF7B2118),
        accentColor = Color(0xFFFFB454),
        deepBackground = Color(0xFF1A0906),
        highlightColor = Color(0xFFFFDF9E)
    ),
    FOREST(
        id = "forest",
        title = "Forest",
        subtitle = "Sunlit woodland breeze & birds",
        moodTag = "Restore",
        primaryColor = Color(0xFF3E9C6B),
        secondaryColor = Color(0xFF226148),
        accentColor = Color(0xFFA8E6B4),
        deepBackground = Color(0xFF133A2C),
        highlightColor = Color(0xFFFFF4C8)
    ),
    NIGHT(
        id = "night",
        title = "Aurora Lullaby",
        subtitle = "Northern lights & synth lullaby",
        moodTag = "Sleep",
        primaryColor = Color(0xFF213C73),
        secondaryColor = Color(0xFF11193D),
        accentColor = Color(0xFF56E8BE),
        deepBackground = Color(0xFF060918),
        highlightColor = Color(0xFFD7E8FF)
    ),
    OCEAN(
        id = "ocean",
        title = "Ocean",
        subtitle = "Sunset tides & coastal surf",
        moodTag = "Unwind",
        primaryColor = Color(0xFF1A6E82),
        secondaryColor = Color(0xFF14354F),
        accentColor = Color(0xFFF4976C),
        deepBackground = Color(0xFF102033),
        highlightColor = Color(0xFFFFDF9B)
    ),
    THUNDERSTORM(
        id = "thunderstorm",
        title = "Thunderstorm",
        subtitle = "Steady rainfall & distant thunder",
        moodTag = "Storm",
        primaryColor = Color(0xFF3A527A),
        secondaryColor = Color(0xFF1A243D),
        accentColor = Color(0xFFA2B8EC),
        deepBackground = Color(0xFF080D18),
        highlightColor = Color(0xFFE0EBFF)
    ),
    WATERFALL(
        id = "waterfall",
        title = "Waterfall",
        subtitle = "Cascading falls & misty jade pool",
        moodTag = "Refresh",
        primaryColor = Color(0xFF1A7A72),
        secondaryColor = Color(0xFF0E3835),
        accentColor = Color(0xFF8BEAD8),
        deepBackground = Color(0xFF051717),
        highlightColor = Color(0xFFE5FFF9)
    ),
    WINTER_WIND(
        id = "winter_wind",
        title = "Winter Wind",
        subtitle = "Crisp alpine breeze & snowdrift",
        moodTag = "Clarity",
        primaryColor = Color(0xFF5D99C6),
        secondaryColor = Color(0xFF335F87),
        accentColor = Color(0xFFC9ECFF),
        deepBackground = Color(0xFF1B3A57),
        highlightColor = Color(0xFFFFFFFF)
    ),
    CITY_NIGHT(
        id = "city_night",
        title = "City Night",
        subtitle = "Neon skyline & midnight synth",
        moodTag = "Nocturne",
        primaryColor = Color(0xFF1B5570),
        secondaryColor = Color(0xFF171836),
        accentColor = Color(0xFF47D1E6),
        deepBackground = Color(0xFF070914),
        highlightColor = Color(0xFFE878B4)
    ),
    NIGHT_TRAIN(
        id = "night_train",
        title = "Night Train",
        subtitle = "Muffled cabin hum & rail lullaby",
        moodTag = "Journey",
        primaryColor = Color(0xFF27426B),
        secondaryColor = Color(0xFF151F3A),
        accentColor = Color(0xFFF0B86E),
        deepBackground = Color(0xFF080C19),
        highlightColor = Color(0xFFFFE1B3)
    ),
    SOFT_NOISE(
        id = "soft_noise",
        title = "Soft Noise",
        subtitle = "Balanced velvet acoustic veil",
        moodTag = "Deep Focus",
        primaryColor = Color(0xFF9C8476),
        secondaryColor = Color(0xFF473A34),
        accentColor = Color(0xFFEBD4C4),
        deepBackground = Color(0xFF16110F),
        highlightColor = Color(0xFFFFF4EC)
    ),
    DARK_NOISE(
        id = "dark_noise",
        title = "Dark Noise",
        subtitle = "Warm deep brownian stillness",
        moodTag = "Shield",
        primaryColor = Color(0xFF56325C),
        secondaryColor = Color(0xFF24132B),
        accentColor = Color(0xFFC98EC2),
        deepBackground = Color(0xFF0B0610),
        highlightColor = Color(0xFFF0D5EE)
    ),
    RESONANCE(
        id = "resonance",
        title = "Resonance",
        subtitle = "Warm harmonic singing-bowl pads",
        moodTag = "Meditate",
        primaryColor = Color(0xFF9E6B3B),
        secondaryColor = Color(0xFF3E2646),
        accentColor = Color(0xFFF3C677),
        deepBackground = Color(0xFF130B18),
        highlightColor = Color(0xFFFFEDC2)
    );

    companion object {
        val all: List<Soundscape> = entries

        /**
         * The 9 visual scenic environments (excluding Soft Noise, Dark Noise, and Resonance).
         */
        val scenic: List<Soundscape> = listOf(
            FIREPLACE,
            FOREST,
            NIGHT,
            OCEAN,
            THUNDERSTORM,
            WATERFALL,
            WINTER_WIND,
            CITY_NIGHT,
            NIGHT_TRAIN
        )

        fun fromId(id: String?): Soundscape {
            if (id == "rain") return THUNDERSTORM
            if (id == "stream") return WATERFALL
            return entries.firstOrNull { it.id == id } ?: THUNDERSTORM
        }

        fun fromIdOrNull(id: String?): Soundscape? {
            if (id.isNullOrBlank()) return null
            if (id == "rain") return THUNDERSTORM
            if (id == "stream") return WATERFALL
            return entries.firstOrNull { it.id == id }
        }
    }
}
