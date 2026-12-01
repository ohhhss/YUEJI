package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Light — Warm Rice Paper & Deep Ink (宣纸暖白配深墨色)
val RicePaperBackground = Color(0xFFFAF7F2)
val RicePaperSurface = Color(0xFFFAF7F2)
val RicePaperSurfaceLow = Color(0xFFF3EDE3)
val RicePaperSurfaceContainer = Color(0xFFEEE6DA)
val RicePaperSurfaceHigh = Color(0xFFE7DDD0)
val RicePaperSurfaceHighest = Color(0xFFDFD4C4)

val DeepInk = Color(0xFF1F1D1A)
val MutedInk = Color(0xFF6B655C)
val HairlineBorderLight = Color(0xFFDCD3C5)

val VermilionSeal = Color(0xFF8C3F32)
val OnVermilionSeal = Color(0xFFFAF7F2)
val VermilionContainer = Color(0xFFF3DFDA)
val OnVermilionContainer = Color(0xFF421710)

val CeladonMoss = Color(0xFF4E6658)
val OnCeladonMoss = Color(0xFFFAF7F2)
val CeladonContainer = Color(0xFFDCE6DF)
val OnCeladonContainer = Color(0xFF1C2D23)

val OchreAmber = Color(0xFF9A6B3A)
val OnOchreAmber = Color(0xFFFAF7F2)
val OchreContainer = Color(0xFFF2E5D5)
val OnOchreContainer = Color(0xFF3E270F)

val ErrorClay = Color(0xFFA63A32)
val OnErrorClay = Color(0xFFFAF7F2)
val ErrorClayContainer = Color(0xFFF7DCD9)
val OnErrorClayContainer = Color(0xFF410E0B)

// Dark — Quiet Night Ink (夜间护眼墨灰)
val NightInkBackground = Color(0xFF141311)
val NightInkSurface = Color(0xFF141311)
val NightInkSurfaceLow = Color(0xFF1C1A17)
val NightInkSurfaceContainer = Color(0xFF23201C)
val NightInkSurfaceHigh = Color(0xFF2B2722)
val NightInkSurfaceHighest = Color(0xFF35302A)

val MoonWhite = Color(0xFFEDE8DF)
val MutedMoon = Color(0xFFA69E92)
val HairlineBorderDark = Color(0xFF36312B)

val SoftVermilion = Color(0xFFD48272)
val OnSoftVermilion = Color(0xFF3A130C)
val SoftVermilionContainer = Color(0xFF56231A)
val OnSoftVermilionContainer = Color(0xFFF6DCD7)

val SoftCeladon = Color(0xFF87A895)
val OnSoftCeladon = Color(0xFF15291E)
val SoftCeladonContainer = Color(0xFF2A3E33)
val OnSoftCeladonContainer = Color(0xFFD8E7DE)

val SoftOchre = Color(0xFFD3A675)
val OnSoftOchre = Color(0xFF38230D)
val SoftOchreContainer = Color(0xFF52381C)
val OnSoftOchreContainer = Color(0xFFF4E4D2)

val SoftErrorClay = Color(0xFFE0857E)
val OnSoftErrorClay = Color(0xFF42100C)
val SoftErrorContainer = Color(0xFF5C1E19)
val OnSoftErrorContainer = Color(0xFFF8DDD9)

/**
 * Curated 12 low-saturation Morandi / Traditional Chinese bookbinding cover tones.
 */
data class CoverColorSwatch(
    val key: String,
    val label: String,
    val background: Color,
    val titleInk: Color,
    val accentLine: Color,
    val subtleInk: Color
)

val CoverColorPalette: List<CoverColorSwatch> = listOf(
    CoverColorSwatch(
        key = "songyan",
        label = "松烟",
        background = Color(0xFF3D3B38),
        titleInk = Color(0xFFF3EFE8),
        accentLine = Color(0xFF9C9386),
        subtleInk = Color(0xFFC5BEB2)
    ),
    CoverColorSwatch(
        key = "dailan",
        label = "黛蓝",
        background = Color(0xFF3B4C5E),
        titleInk = Color(0xFFF2F4F7),
        accentLine = Color(0xFF8CA0B5),
        subtleInk = Color(0xFFC0CCD8)
    ),
    CoverColorSwatch(
        key = "cangsong",
        label = "苍松",
        background = Color(0xFF465B50),
        titleInk = Color(0xFFF3F6F4),
        accentLine = Color(0xFF94AD9F),
        subtleInk = Color(0xFFC1D1C8)
    ),
    CoverColorSwatch(
        key = "zheshi",
        label = "赭石",
        background = Color(0xFF854B3E),
        titleInk = Color(0xFFFAF5F2),
        accentLine = Color(0xFFC89B90),
        subtleInk = Color(0xFFE3C8C1)
    ),
    CoverColorSwatch(
        key = "chahe",
        label = "茶褐",
        background = Color(0xFF6B5948),
        titleInk = Color(0xFFF7F3EE),
        accentLine = Color(0xFFB3A18F),
        subtleInk = Color(0xFFD7CCC0)
    ),
    CoverColorSwatch(
        key = "ouhe",
        label = "藕荷",
        background = Color(0xFFD8CBC6),
        titleInk = Color(0xFF382D2A),
        accentLine = Color(0xFF8F7B75),
        subtleInk = Color(0xFF64544F)
    ),
    CoverColorSwatch(
        key = "yuanshan",
        label = "远山",
        background = Color(0xFFC4CED1),
        titleInk = Color(0xFF273236),
        accentLine = Color(0xFF6F8288),
        subtleInk = Color(0xFF4E5E63)
    ),
    CoverColorSwatch(
        key = "zhuqing",
        label = "竹青",
        background = Color(0xFFC7D1C5),
        titleInk = Color(0xFF283327),
        accentLine = Color(0xFF728370),
        subtleInk = Color(0xFF4E5E4D)
    ),
    CoverColorSwatch(
        key = "yuebai",
        label = "月白",
        background = Color(0xFFEAE2D3),
        titleInk = Color(0xFF2D2822),
        accentLine = Color(0xFF9E927E),
        subtleInk = Color(0xFF675F53)
    ),
    CoverColorSwatch(
        key = "dousha",
        label = "豆沙",
        background = Color(0xFF9D736C),
        titleInk = Color(0xFFFAF4F2),
        accentLine = Color(0xFFD2B2AC),
        subtleInk = Color(0xFFE7D3CF)
    ),
    CoverColorSwatch(
        key = "qiuxiang",
        label = "秋香",
        background = Color(0xFFC9BA9B),
        titleInk = Color(0xFF332C1E),
        accentLine = Color(0xFF887A5D),
        subtleInk = Color(0xFF5D533E)
    ),
    CoverColorSwatch(
        key = "dianmo",
        label = "靛墨",
        background = Color(0xFF2E3543),
        titleInk = Color(0xFFEDF0F5),
        accentLine = Color(0xFF7C889E),
        subtleInk = Color(0xFFB5BECE)
    )
)

fun coverSwatchByKey(key: String): CoverColorSwatch =
    CoverColorPalette.firstOrNull { it.key == key } ?: CoverColorPalette.first()
