package com.saksham.hinglishcaptions.model

data class CaptionTemplate(
    val id: String,
    val name: String,
    val category: String,
    val tagline: String,
    val style: CaptionStyleConfig
)

object CaptionTemplates {

    val categories: List<String> = listOf(
        "All",
        "Viral",
        "Neon",
        "Desi",
        "Minimal",
        "Bold",
        "Aesthetic"
    )

    val all: List<CaptionTemplate> = listOf(
        CaptionTemplate(
            id = "hormozi_classic",
            name = "Hormozi Gold",
            category = "Viral",
            tagline = "Bold yellow pop · UPPER",
            style = CaptionStyleConfig(
                preset = CaptionPreset.BOLD_BOUNCE,
                fontStyle = CaptionFontStyle.MONTSERRAT_BLACK,
                fontSizeSp = 36f,
                primaryColorHex = 0xFFFFFFFF,
                highlightColorHex = 0xFFFFE600,
                position = CaptionPosition.BOTTOM,
                emojiEnabled = true,
                textCase = CaptionTextCase.UPPERCASE,
                glowEnabled = false,
                strokeEnabled = true
            )
        ),
        CaptionTemplate(
            id = "hormozi_beast_green",
            name = "Beast Neon",
            category = "Viral",
            tagline = "Toxic green glow · Anton",
            style = CaptionStyleConfig(
                preset = CaptionPreset.DOUBLE_STACK,
                fontStyle = CaptionFontStyle.ANTON,
                fontSizeSp = 38f,
                primaryColorHex = 0xFFFFFFFF,
                highlightColorHex = 0xFF39FF14,
                position = CaptionPosition.CENTER,
                emojiEnabled = true,
                textCase = CaptionTextCase.UPPERCASE,
                glowEnabled = true,
                glowColorHex = 0xFF39FF14,
                glowRadius = 20f,
                strokeEnabled = true
            )
        ),
        CaptionTemplate(
            id = "desi_viral_pill",
            name = "Desi Viral",
            category = "Desi",
            tagline = "Hot pink box · Poppins",
            style = CaptionStyleConfig(
                preset = CaptionPreset.LINE_BOX,
                fontStyle = CaptionFontStyle.POPPINS_BLACK,
                fontSizeSp = 35f,
                primaryColorHex = 0xFFFFFFFF,
                highlightColorHex = 0xFFFFFFFF,
                boxColorHex = 0xFFE11D48,
                position = CaptionPosition.BOTTOM,
                emojiEnabled = true,
                textCase = CaptionTextCase.TITLE_CASE,
                glowEnabled = false,
                strokeEnabled = true
            )
        ),
        CaptionTemplate(
            id = "cyber_neon_cyan",
            name = "Cyber Cyan",
            category = "Neon",
            tagline = "Electric cyan bloom",
            style = CaptionStyleConfig(
                preset = CaptionPreset.KARAOKE_FLOW,
                fontStyle = CaptionFontStyle.AUDIOWIDE,
                fontSizeSp = 32f,
                primaryColorHex = 0xFFE0F2FE,
                highlightColorHex = 0xFF00F5D4,
                position = CaptionPosition.BOTTOM,
                emojiEnabled = false,
                textCase = CaptionTextCase.UPPERCASE,
                glowEnabled = true,
                glowColorHex = 0xFF00F5D4,
                glowRadius = 26f,
                strokeEnabled = true
            )
        ),
        CaptionTemplate(
            id = "iman_clean_glow",
            name = "Clean Creator",
            category = "Minimal",
            tagline = "Soft white glow · lower",
            style = CaptionStyleConfig(
                preset = CaptionPreset.WORD_SPOTLIGHT,
                fontStyle = CaptionFontStyle.POPPINS_BLACK,
                fontSizeSp = 30f,
                primaryColorHex = 0xFFFFFFFF,
                highlightColorHex = 0xFFFFFFFF,
                position = CaptionPosition.BOTTOM,
                emojiEnabled = false,
                textCase = CaptionTextCase.LOWERCASE,
                glowEnabled = true,
                glowColorHex = 0xFFFFFFFF,
                glowRadius = 14f,
                strokeEnabled = false
            )
        ),
        CaptionTemplate(
            id = "big_punch_reel",
            name = "One-Word Punch",
            category = "Bold",
            tagline = "Huge center impact",
            style = CaptionStyleConfig(
                preset = CaptionPreset.BIG_CENTER_POP,
                fontStyle = CaptionFontStyle.BEBAS_NEUE,
                fontSizeSp = 44f,
                primaryColorHex = 0xFFFFFFFF,
                highlightColorHex = 0xFFFFE600,
                position = CaptionPosition.CENTER,
                emojiEnabled = true,
                textCase = CaptionTextCase.UPPERCASE,
                glowEnabled = true,
                glowColorHex = 0xFFFFE600,
                glowRadius = 16f,
                strokeEnabled = true
            )
        ),
        CaptionTemplate(
            id = "podcast_studio",
            name = "Podcast Studio",
            category = "Minimal",
            tagline = "Sleek pill banner · Blue",
            style = CaptionStyleConfig(
                preset = CaptionPreset.FULL_PILL_BAR,
                fontStyle = CaptionFontStyle.SANS_BOLD,
                fontSizeSp = 31f,
                primaryColorHex = 0xFFF8FAFC,
                highlightColorHex = 0xFF38BDF8,
                boxColorHex = 0xCC0F172A,
                position = CaptionPosition.BOTTOM,
                emojiEnabled = false,
                textCase = CaptionTextCase.SENTENCE_CASE,
                glowEnabled = false,
                strokeEnabled = false
            )
        ),
        CaptionTemplate(
            id = "neon_magenta_outline",
            name = "Neon Hollow",
            category = "Neon",
            tagline = "Hollow neon border",
            style = CaptionStyleConfig(
                preset = CaptionPreset.NEON_OUTLINE,
                fontStyle = CaptionFontStyle.RIGHTEOUS,
                fontSizeSp = 36f,
                primaryColorHex = 0xFFFF2A85,
                highlightColorHex = 0xFF00F5D4,
                position = CaptionPosition.CENTER,
                emojiEnabled = false,
                textCase = CaptionTextCase.UPPERCASE,
                glowEnabled = true,
                glowColorHex = 0xFFFF2A85,
                glowRadius = 26f,
                strokeEnabled = true
            )
        ),
        CaptionTemplate(
            id = "comedy_meme_comic",
            name = "Meme Comic",
            category = "Desi",
            tagline = "Bangers comic · 1-word",
            style = CaptionStyleConfig(
                preset = CaptionPreset.BIG_CENTER_POP,
                fontStyle = CaptionFontStyle.BANGERS,
                fontSizeSp = 40f,
                primaryColorHex = 0xFFFFFFFF,
                highlightColorHex = 0xFFFF4D6D,
                position = CaptionPosition.CENTER,
                emojiEnabled = true,
                textCase = CaptionTextCase.UPPERCASE,
                glowEnabled = false,
                strokeEnabled = true
            )
        ),
        CaptionTemplate(
            id = "underline_hustle",
            name = "Hustle Bar",
            category = "Bold",
            tagline = "Glowing underline accent",
            style = CaptionStyleConfig(
                preset = CaptionPreset.UNDERLINE_ACCENT,
                fontStyle = CaptionFontStyle.OSWALD_BOLD,
                fontSizeSp = 36f,
                primaryColorHex = 0xFFFFFFFF,
                highlightColorHex = 0xFFFFE600,
                position = CaptionPosition.BOTTOM,
                emojiEnabled = true,
                textCase = CaptionTextCase.UPPERCASE,
                glowEnabled = true,
                glowColorHex = 0xFFFFE600,
                glowRadius = 14f,
                strokeEnabled = true
            )
        ),
        CaptionTemplate(
            id = "shayari_rose",
            name = "Shayari Rose",
            category = "Aesthetic",
            tagline = "Pacifico script · Pink glow",
            style = CaptionStyleConfig(
                preset = CaptionPreset.KARAOKE_FLOW,
                fontStyle = CaptionFontStyle.PACIFICO,
                fontSizeSp = 33f,
                primaryColorHex = 0xFFFFF1F2,
                highlightColorHex = 0xFFFB7185,
                position = CaptionPosition.CENTER,
                emojiEnabled = true,
                textCase = CaptionTextCase.TITLE_CASE,
                glowEnabled = true,
                glowColorHex = 0xFFF43F5E,
                glowRadius = 22f,
                strokeEnabled = true
            )
        ),
        CaptionTemplate(
            id = "bollywood_gold",
            name = "Royal Gold",
            category = "Desi",
            tagline = "Editorial serif · Amber glow",
            style = CaptionStyleConfig(
                preset = CaptionPreset.WORD_SPOTLIGHT,
                fontStyle = CaptionFontStyle.SERIF,
                fontSizeSp = 34f,
                primaryColorHex = 0xFFFEF3C7,
                highlightColorHex = 0xFFFBBF24,
                position = CaptionPosition.BOTTOM,
                emojiEnabled = false,
                textCase = CaptionTextCase.TITLE_CASE,
                glowEnabled = true,
                glowColorHex = 0xFFF59E0B,
                glowRadius = 20f,
                strokeEnabled = true
            )
        ),
        CaptionTemplate(
            id = "breaking_news",
            name = "Breaking Alert",
            category = "Bold",
            tagline = "Red pill · Teko condensed",
            style = CaptionStyleConfig(
                preset = CaptionPreset.LINE_BOX,
                fontStyle = CaptionFontStyle.TEKO_BOLD,
                fontSizeSp = 40f,
                primaryColorHex = 0xFFFFFFFF,
                highlightColorHex = 0xFFFFFFFF,
                boxColorHex = 0xFFDC2626,
                position = CaptionPosition.TOP,
                emojiEnabled = false,
                textCase = CaptionTextCase.UPPERCASE,
                glowEnabled = false,
                strokeEnabled = true
            )
        ),
        CaptionTemplate(
            id = "hacker_terminal",
            name = "Hacker Code",
            category = "Neon",
            tagline = "Mono · Matrix green glow",
            style = CaptionStyleConfig(
                preset = CaptionPreset.FULL_PILL_BAR,
                fontStyle = CaptionFontStyle.MONO_TYPE,
                fontSizeSp = 28f,
                primaryColorHex = 0xFFD1FAE5,
                highlightColorHex = 0xFF22C55E,
                boxColorHex = 0xD9052E16,
                position = CaptionPosition.BOTTOM,
                emojiEnabled = false,
                textCase = CaptionTextCase.LOWERCASE,
                glowEnabled = true,
                glowColorHex = 0xFF22C55E,
                glowRadius = 18f,
                strokeEnabled = false
            )
        ),
        CaptionTemplate(
            id = "vlog_handwritten",
            name = "Vlog Diary",
            category = "Aesthetic",
            tagline = "Caveat notes · Warm glow",
            style = CaptionStyleConfig(
                preset = CaptionPreset.WORD_SPOTLIGHT,
                fontStyle = CaptionFontStyle.CAVEAT_BOLD,
                fontSizeSp = 38f,
                primaryColorHex = 0xFFFFFBEB,
                highlightColorHex = 0xFFFDE047,
                position = CaptionPosition.BOTTOM,
                emojiEnabled = true,
                textCase = CaptionTextCase.SENTENCE_CASE,
                glowEnabled = true,
                glowColorHex = 0xFFFBBF24,
                glowRadius = 14f,
                strokeEnabled = true
            )
        ),
        CaptionTemplate(
            id = "street_graffiti",
            name = "Street Marker",
            category = "Bold",
            tagline = "Brush marker · High contrast",
            style = CaptionStyleConfig(
                preset = CaptionPreset.BOLD_BOUNCE,
                fontStyle = CaptionFontStyle.PERMANENT_MARKER,
                fontSizeSp = 34f,
                primaryColorHex = 0xFFFFFFFF,
                highlightColorHex = 0xFFFF4D6D,
                position = CaptionPosition.CENTER,
                emojiEnabled = true,
                textCase = CaptionTextCase.UPPERCASE,
                glowEnabled = true,
                glowColorHex = 0xFFFF4D6D,
                glowRadius = 16f,
                strokeEnabled = true
            )
        ),
        CaptionTemplate(
            id = "retro_sunset",
            name = "Retro Sunset",
            category = "Aesthetic",
            tagline = "Lobster · Orange sunset glow",
            style = CaptionStyleConfig(
                preset = CaptionPreset.UNDERLINE_ACCENT,
                fontStyle = CaptionFontStyle.LOBSTER,
                fontSizeSp = 35f,
                primaryColorHex = 0xFFFFEDD5,
                highlightColorHex = 0xFFFB923C,
                position = CaptionPosition.BOTTOM,
                emojiEnabled = false,
                textCase = CaptionTextCase.TITLE_CASE,
                glowEnabled = true,
                glowColorHex = 0xFFF97316,
                glowRadius = 22f,
                strokeEnabled = true
            )
        ),
        CaptionTemplate(
            id = "cinema_strip",
            name = "Cinema Sub",
            category = "Minimal",
            tagline = "Wide movie subtitle bar",
            style = CaptionStyleConfig(
                preset = CaptionPreset.SUBTITLE_CINEMA,
                fontStyle = CaptionFontStyle.SANS_BOLD,
                fontSizeSp = 27f,
                primaryColorHex = 0xFFF8FAFC,
                highlightColorHex = 0xFFFFE600,
                boxColorHex = 0xB8000000,
                position = CaptionPosition.BOTTOM,
                emojiEnabled = false,
                textCase = CaptionTextCase.SENTENCE_CASE,
                glowEnabled = false,
                strokeEnabled = false
            )
        ),
        CaptionTemplate(
            id = "gaming_esports",
            name = "Esports Clutch",
            category = "Neon",
            tagline = "Russo One · Violet/Cyan",
            style = CaptionStyleConfig(
                preset = CaptionPreset.LINE_BOX,
                fontStyle = CaptionFontStyle.RUSSO_ONE,
                fontSizeSp = 33f,
                primaryColorHex = 0xFFFFFFFF,
                highlightColorHex = 0xFFFFFFFF,
                boxColorHex = 0xFF7C3AED,
                position = CaptionPosition.BOTTOM,
                emojiEnabled = true,
                textCase = CaptionTextCase.UPPERCASE,
                glowEnabled = true,
                glowColorHex = 0xFFA855F7,
                glowRadius = 22f,
                strokeEnabled = true
            )
        ),
        CaptionTemplate(
            id = "pixel_arcade",
            name = "8-Bit Arcade",
            category = "Neon",
            tagline = "Pixel retro · Electric blue",
            style = CaptionStyleConfig(
                preset = CaptionPreset.DOUBLE_STACK,
                fontStyle = CaptionFontStyle.PRESS_START,
                fontSizeSp = 24f,
                primaryColorHex = 0xFFFFFFFF,
                highlightColorHex = 0xFF38BDF8,
                position = CaptionPosition.CENTER,
                emojiEnabled = false,
                textCase = CaptionTextCase.UPPERCASE,
                glowEnabled = true,
                glowColorHex = 0xFF38BDF8,
                glowRadius = 20f,
                strokeEnabled = true
            )
        ),
        CaptionTemplate(
            id = "glitch_chaos",
            name = "Glitch Shock",
            category = "Bold",
            tagline = "Rubik Glitch · Pink/Cyan",
            style = CaptionStyleConfig(
                preset = CaptionPreset.BIG_CENTER_POP,
                fontStyle = CaptionFontStyle.RUBIK_GLITCH,
                fontSizeSp = 38f,
                primaryColorHex = 0xFFFFFFFF,
                highlightColorHex = 0xFF00F5D4,
                position = CaptionPosition.CENTER,
                emojiEnabled = false,
                textCase = CaptionTextCase.UPPERCASE,
                glowEnabled = true,
                glowColorHex = 0xFFFF2A85,
                glowRadius = 24f,
                strokeEnabled = true
            )
        ),
        CaptionTemplate(
            id = "bubble_pop_fun",
            name = "Bubble Pop",
            category = "Desi",
            tagline = "Titan One · Playful yellow",
            style = CaptionStyleConfig(
                preset = CaptionPreset.BOLD_BOUNCE,
                fontStyle = CaptionFontStyle.TITAN_ONE,
                fontSizeSp = 34f,
                primaryColorHex = 0xFFFFFFFF,
                highlightColorHex = 0xFFFACC15,
                position = CaptionPosition.BOTTOM,
                emojiEnabled = true,
                textCase = CaptionTextCase.TITLE_CASE,
                glowEnabled = true,
                glowColorHex = 0xFFEC4899,
                glowRadius = 16f,
                strokeEnabled = true
            )
        ),
        CaptionTemplate(
            id = "cartoon_luckiest",
            name = "Cartoon Boom",
            category = "Viral",
            tagline = "Luckiest Guy · Orange pop",
            style = CaptionStyleConfig(
                preset = CaptionPreset.LINE_BOX,
                fontStyle = CaptionFontStyle.LUCKIEST_GUY,
                fontSizeSp = 34f,
                primaryColorHex = 0xFFFFFFFF,
                highlightColorHex = 0xFFFFFFFF,
                boxColorHex = 0xFFEA580C,
                position = CaptionPosition.BOTTOM,
                emojiEnabled = true,
                textCase = CaptionTextCase.UPPERCASE,
                glowEnabled = false,
                strokeEnabled = true
            )
        ),
        CaptionTemplate(
            id = "army_tactical",
            name = "Tactical Ops",
            category = "Bold",
            tagline = "Black Ops · Stencil lime",
            style = CaptionStyleConfig(
                preset = CaptionPreset.UNDERLINE_ACCENT,
                fontStyle = CaptionFontStyle.BLACK_OPS,
                fontSizeSp = 34f,
                primaryColorHex = 0xFFE2E8F0,
                highlightColorHex = 0xFF84CC16,
                position = CaptionPosition.BOTTOM,
                emojiEnabled = false,
                textCase = CaptionTextCase.UPPERCASE,
                glowEnabled = true,
                glowColorHex = 0xFF84CC16,
                glowRadius = 18f,
                strokeEnabled = true
            )
        ),
        CaptionTemplate(
            id = "lofi_lavender",
            name = "Lo-Fi Lavender",
            category = "Aesthetic",
            tagline = "Satisfy · Soft purple glow",
            style = CaptionStyleConfig(
                preset = CaptionPreset.KARAOKE_FLOW,
                fontStyle = CaptionFontStyle.SATISFY,
                fontSizeSp = 34f,
                primaryColorHex = 0xFFF3E8FF,
                highlightColorHex = 0xFFD8B4FE,
                position = CaptionPosition.BOTTOM,
                emojiEnabled = false,
                textCase = CaptionTextCase.LOWERCASE,
                glowEnabled = true,
                glowColorHex = 0xFFA855F7,
                glowRadius = 20f,
                strokeEnabled = true
            )
        ),
        CaptionTemplate(
            id = "desi_chai_pill",
            name = "Chai & Chill",
            category = "Desi",
            tagline = "Warm amber pill · Rounded",
            style = CaptionStyleConfig(
                preset = CaptionPreset.FULL_PILL_BAR,
                fontStyle = CaptionFontStyle.ROUNDED,
                fontSizeSp = 32f,
                primaryColorHex = 0xFFFFFBEB,
                highlightColorHex = 0xFFFCD34D,
                boxColorHex = 0xCC78350F,
                position = CaptionPosition.BOTTOM,
                emojiEnabled = true,
                textCase = CaptionTextCase.TITLE_CASE,
                glowEnabled = false,
                strokeEnabled = false
            )
        ),
        CaptionTemplate(
            id = "minimal_white_pill",
            name = "Ice Glass",
            category = "Minimal",
            tagline = "Dark glass · Crisp cyan",
            style = CaptionStyleConfig(
                preset = CaptionPreset.SUBTITLE_CINEMA,
                fontStyle = CaptionFontStyle.POPPINS_BLACK,
                fontSizeSp = 29f,
                primaryColorHex = 0xFFFFFFFF,
                highlightColorHex = 0xFF38BDF8,
                boxColorHex = 0xAA090B10,
                position = CaptionPosition.BOTTOM,
                emojiEnabled = false,
                textCase = CaptionTextCase.LOWERCASE,
                glowEnabled = true,
                glowColorHex = 0xFF38BDF8,
                glowRadius = 12f,
                strokeEnabled = false
            )
        ),
        CaptionTemplate(
            id = "neon_purple_fire",
            name = "Ultra Violet",
            category = "Neon",
            tagline = "Montserrat · Purple aura",
            style = CaptionStyleConfig(
                preset = CaptionPreset.BOLD_BOUNCE,
                fontStyle = CaptionFontStyle.MONTSERRAT_BLACK,
                fontSizeSp = 35f,
                primaryColorHex = 0xFFFFFFFF,
                highlightColorHex = 0xFFE879F9,
                position = CaptionPosition.CENTER,
                emojiEnabled = true,
                textCase = CaptionTextCase.UPPERCASE,
                glowEnabled = true,
                glowColorHex = 0xFFD946EF,
                glowRadius = 26f,
                strokeEnabled = true
            )
        ),
        CaptionTemplate(
            id = "editorial_quote",
            name = "Quote Card",
            category = "Aesthetic",
            tagline = "Playfair · Top clean quote",
            style = CaptionStyleConfig(
                preset = CaptionPreset.UNDERLINE_ACCENT,
                fontStyle = CaptionFontStyle.SERIF,
                fontSizeSp = 32f,
                primaryColorHex = 0xFFFFFFFF,
                highlightColorHex = 0xFFFDE047,
                position = CaptionPosition.TOP,
                emojiEnabled = false,
                textCase = CaptionTextCase.TITLE_CASE,
                glowEnabled = true,
                glowColorHex = 0xFFFFFFFF,
                glowRadius = 12f,
                strokeEnabled = true
            )
        ),
        CaptionTemplate(
            id = "electric_blue_outline",
            name = "Tron Outline",
            category = "Neon",
            tagline = "Bebas Neue · Neon outline",
            style = CaptionStyleConfig(
                preset = CaptionPreset.NEON_OUTLINE,
                fontStyle = CaptionFontStyle.BEBAS_NEUE,
                fontSizeSp = 40f,
                primaryColorHex = 0xFF38BDF8,
                highlightColorHex = 0xFFFFE600,
                position = CaptionPosition.CENTER,
                emojiEnabled = false,
                textCase = CaptionTextCase.UPPERCASE,
                glowEnabled = true,
                glowColorHex = 0xFF38BDF8,
                glowRadius = 24f,
                strokeEnabled = true
            )
        )
    )
}
