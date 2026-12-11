package ma.juris.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/*
 * الهوية البصرية — «الميسر»
 * ثلاث لوحات متناسقة، كل واحدة بلون أساسي عميق (يوحي بالرصانة القانونية) ولون ثانوي دافئ (للإبراز):
 *   0) نيلي مراكشي  : أزرق ماجوريل العميق + زعفراني   (الافتراضية)
 *   1) زمردي        : أخضر زمردي + ذهبي
 *   2) عنابي        : عنابي دافئ + رملي
 * الترويسة (Hero) تتدرّج دائماً بين لونين داكنين لتبقى الأيقونات والنصوص البيضاء مقروءة في الوضعين.
 */

val CorrectGreen = Color(0xFF2E7D32)
val WrongRed = Color(0xFFC62828)

@Immutable
data class Brand(
    val heroTop: Color,
    val heroBottom: Color,
    val onHero: Color,
    /** لون الإبراز (نتائج البحث، الشارات) */
    val accent: Color,
    val accentContainer: Color,
    val onAccentContainer: Color,
    val success: Color,
    val warning: Color,
)

val LocalBrand = staticCompositionLocalOf {
    Brand(
        heroTop = Color(0xFF1A2468), heroBottom = Color(0xFF2E3FA8), onHero = Color.White,
        accent = Color(0xFFE8A33D), accentContainer = Color(0xFFFFE9BF), onAccentContainer = Color(0xFF3A2500),
        success = CorrectGreen, warning = Color(0xFFB26A00),
    )
}

val MaterialTheme.brand: Brand
    @Composable @ReadOnlyComposable get() = LocalBrand.current

private class Seed(
    val primary: Long, val onPrimary: Long, val primaryContainer: Long, val onPrimaryContainer: Long,
    val secondary: Long, val onSecondary: Long, val secondaryContainer: Long, val onSecondaryContainer: Long,
    val background: Long, val surface: Long, val onSurface: Long,
    val low: Long, val container: Long, val high: Long,
    val variant: Long, val onVariant: Long, val outline: Long, val outlineVariant: Long,
    val heroTop: Long, val heroBottom: Long,
    val accent: Long, val accentContainer: Long, val onAccentContainer: Long,
    val warning: Long,
)

private fun c(v: Long) = Color(0xFF000000 or v)

private fun Seed.toScheme(dark: Boolean): ColorScheme =
    if (dark) darkColorScheme(
        primary = c(primary), onPrimary = c(onPrimary),
        primaryContainer = c(primaryContainer), onPrimaryContainer = c(onPrimaryContainer),
        secondary = c(secondary), onSecondary = c(onSecondary),
        secondaryContainer = c(secondaryContainer), onSecondaryContainer = c(onSecondaryContainer),
        tertiary = c(accent), onTertiary = c(onAccentContainer),
        background = c(background), onBackground = c(onSurface),
        surface = c(surface), onSurface = c(onSurface),
        surfaceVariant = c(variant), onSurfaceVariant = c(onVariant),
        surfaceContainerLowest = c(background), surfaceContainerLow = c(low),
        surfaceContainer = c(container), surfaceContainerHigh = c(high), surfaceContainerHighest = c(high),
        outline = c(outline), outlineVariant = c(outlineVariant),
        error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
        errorContainer = Color(0xFF93000A), onErrorContainer = Color(0xFFFFDAD6),
    ) else lightColorScheme(
        primary = c(primary), onPrimary = c(onPrimary),
        primaryContainer = c(primaryContainer), onPrimaryContainer = c(onPrimaryContainer),
        secondary = c(secondary), onSecondary = c(onSecondary),
        secondaryContainer = c(secondaryContainer), onSecondaryContainer = c(onSecondaryContainer),
        tertiary = c(accent), onTertiary = c(onAccentContainer),
        background = c(background), onBackground = c(onSurface),
        surface = c(surface), onSurface = c(onSurface),
        surfaceVariant = c(variant), onSurfaceVariant = c(onVariant),
        surfaceContainerLowest = Color.White, surfaceContainerLow = c(low),
        surfaceContainer = c(container), surfaceContainerHigh = c(high), surfaceContainerHighest = c(high),
        outline = c(outline), outlineVariant = c(outlineVariant),
        error = Color(0xFFBA1A1A), onError = Color.White,
        errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF410002),
    )

private fun Seed.toBrand(): Brand = Brand(
    heroTop = c(heroTop), heroBottom = c(heroBottom), onHero = Color.White,
    accent = c(accent), accentContainer = c(accentContainer), onAccentContainer = c(onAccentContainer),
    success = CorrectGreen, warning = c(warning),
)

// ───────── 0) نيلي مراكشي + زعفراني ─────────
private val IndigoLight = Seed(
    primary = 0x2B3990, onPrimary = 0xFFFFFF, primaryContainer = 0xE0E3FA, onPrimaryContainer = 0x0E1550,
    secondary = 0x8A5A00, onSecondary = 0xFFFFFF, secondaryContainer = 0xFFE9BF, onSecondaryContainer = 0x2D1B00,
    background = 0xF5F6FB, surface = 0xFFFFFF, onSurface = 0x181A24,
    low = 0xF0F2F9, container = 0xEBEEF7, high = 0xE4E8F3,
    variant = 0xE8EBF5, onVariant = 0x464B63, outline = 0x7A8099, outlineVariant = 0xD9DDEC,
    heroTop = 0x1A2468, heroBottom = 0x2E3FA8,
    accent = 0xE8A33D, accentContainer = 0xFFE9BF, onAccentContainer = 0x3A2500, warning = 0xB26A00,
)
private val IndigoDark = Seed(
    primary = 0xB4BEFF, onPrimary = 0x0E1A66, primaryContainer = 0x26338A, onPrimaryContainer = 0xDEE1FF,
    secondary = 0xF2BE6B, onSecondary = 0x432C00, secondaryContainer = 0x5E4100, onSecondaryContainer = 0xFFDEA6,
    background = 0x0D1020, surface = 0x141833, onSurface = 0xE4E5F2,
    low = 0x121630, container = 0x191E3C, high = 0x232848,
    variant = 0x232848, onVariant = 0xC3C7DE, outline = 0x8D92AD, outlineVariant = 0x333858,
    heroTop = 0x141A55, heroBottom = 0x26338A,
    accent = 0xF2BE6B, accentContainer = 0x5E4100, onAccentContainer = 0xFFDEA6, warning = 0xF2BE6B,
)

// ───────── 1) زمردي + ذهبي ─────────
private val EmeraldLight = Seed(
    primary = 0x0F6B5C, onPrimary = 0xFFFFFF, primaryContainer = 0xD3F1E8, onPrimaryContainer = 0x00201A,
    secondary = 0x7F6000, onSecondary = 0xFFFFFF, secondaryContainer = 0xFBE7A6, onSecondaryContainer = 0x261A00,
    background = 0xF4F8F6, surface = 0xFFFFFF, onSurface = 0x171C1A,
    low = 0xEEF4F1, container = 0xE9F0ED, high = 0xE2EAE6,
    variant = 0xE4EDE9, onVariant = 0x3F4945, outline = 0x6F7975, outlineVariant = 0xD2DCD8,
    heroTop = 0x08362F, heroBottom = 0x0F6B5C,
    accent = 0xD9A82B, accentContainer = 0xFBE7A6, onAccentContainer = 0x3A2B00, warning = 0xA36B00,
)
private val EmeraldDark = Seed(
    primary = 0x7FD6C0, onPrimary = 0x00382F, primaryContainer = 0x0B4F44, onPrimaryContainer = 0xB8F2E1,
    secondary = 0xEBC25A, onSecondary = 0x3F2E00, secondaryContainer = 0x5A4400, onSecondaryContainer = 0xFFE08C,
    background = 0x0A1513, surface = 0x111E1B, onSurface = 0xE0E4E2,
    low = 0x0F1A18, container = 0x15251F, high = 0x1D302B,
    variant = 0x1D302B, onVariant = 0xBFC9C5, outline = 0x899390, outlineVariant = 0x2E403B,
    heroTop = 0x07261F, heroBottom = 0x0D4A40,
    accent = 0xEBC25A, accentContainer = 0x5A4400, onAccentContainer = 0xFFE08C, warning = 0xEBC25A,
)

// ───────── 2) عنابي + رملي ─────────
private val BurgundyLight = Seed(
    primary = 0x8E2C3B, onPrimary = 0xFFFFFF, primaryContainer = 0xFFDADC, onPrimaryContainer = 0x3F0010,
    secondary = 0x7A5A2E, onSecondary = 0xFFFFFF, secondaryContainer = 0xF6E1C3, onSecondaryContainer = 0x2A1700,
    background = 0xFAF5F3, surface = 0xFFFFFF, onSurface = 0x211A1A,
    low = 0xF6EFEC, container = 0xF2E9E6, high = 0xECE2DF,
    variant = 0xF1E5E3, onVariant = 0x524343, outline = 0x857372, outlineVariant = 0xE0D0CE,
    heroTop = 0x5A1020, heroBottom = 0x8E2C3B,
    accent = 0xD9A25C, accentContainer = 0xF6E1C3, onAccentContainer = 0x3A2200, warning = 0xA35A00,
)
private val BurgundyDark = Seed(
    primary = 0xFFB2B9, onPrimary = 0x5B0F20, primaryContainer = 0x7A2030, onPrimaryContainer = 0xFFDADC,
    secondary = 0xE6C08A, onSecondary = 0x432C07, secondaryContainer = 0x5C4219, onSecondaryContainer = 0xFFDDB0,
    background = 0x16100F, surface = 0x201718, onSurface = 0xEDE0DE,
    low = 0x1B1314, container = 0x271D1F, high = 0x33272A,
    variant = 0x33272A, onVariant = 0xD7C2C0, outline = 0xA08C8A, outlineVariant = 0x4A3A3C,
    heroTop = 0x3A0B16, heroBottom = 0x6A1D2B,
    accent = 0xE6C08A, accentContainer = 0x5C4219, onAccentContainer = 0xFFDDB0, warning = 0xE6C08A,
)

// ───────── 3) بنفسجي (الهوية الافتراضية) ─────────
private val VioletLight = Seed(
    primary = 0x5B2BD6, onPrimary = 0xFFFFFF, primaryContainer = 0xE9E0FF, onPrimaryContainer = 0x23005F,
    secondary = 0x8A5A00, onSecondary = 0xFFFFFF, secondaryContainer = 0xFFEFC2, onSecondaryContainer = 0x2D1B00,
    background = 0xF5F0FF, surface = 0xFFFFFF, onSurface = 0x1C1730,
    low = 0xF1EBFD, container = 0xECE5FB, high = 0xE5DDF8,
    variant = 0xEDE6FF, onVariant = 0x4A4560, outline = 0x7B7592, outlineVariant = 0xDDD3F5,
    heroTop = 0x4A24C4, heroBottom = 0x7A3FE6,
    accent = 0xF2B01E, accentContainer = 0xFFEFC2, onAccentContainer = 0x3A2500, warning = 0xB26A00,
)
private val VioletDark = Seed(
    primary = 0xCDBDFF, onPrimary = 0x2D0A82, primaryContainer = 0x4A2EA0, onPrimaryContainer = 0xE9DDFF,
    secondary = 0xF2C75B, onSecondary = 0x432C00, secondaryContainer = 0x5E4100, onSecondaryContainer = 0xFFDEA6,
    background = 0x120B24, surface = 0x1B1233, onSurface = 0xE9E3F8,
    low = 0x170F2C, container = 0x201640, high = 0x2B1F52,
    variant = 0x2B1F52, onVariant = 0xCBC3E3, outline = 0x958DB0, outlineVariant = 0x3A2F63,
    heroTop = 0x2B1A78, heroBottom = 0x5A2FC0,
    accent = 0xF2C75B, accentContainer = 0x5C4500, onAccentContainer = 0xFFE08C, warning = 0xF2C75B,
)

private fun seedFor(accent: Int, dark: Boolean): Seed = when (accent) {
    3 -> if (dark) VioletDark else VioletLight
    1 -> if (dark) EmeraldDark else EmeraldLight
    2 -> if (dark) BurgundyDark else BurgundyLight
    else -> if (dark) IndigoDark else IndigoLight
}

/** أسماء اللوحات وألوان معاينتها (الأساسي، الثانوي) لشاشة الإعدادات. */
val AccentNames = listOf("نيلي مراكشي", "زمردي", "عنابي", "بنفسجي")
val AccentPreview: List<Pair<Color, Color>> = listOf(
    c(0x2B3990) to c(0xE8A33D),
    c(0x0F6B5C) to c(0xD9A82B),
    c(0x8E2C3B) to c(0xD9A25C),
    c(0x5B2BD6) to c(0xF2B01E),
)

private val base = Typography()
private val AppTypography = Typography(
    headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.Bold),
    headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.Bold),
    titleLarge = base.titleLarge.copy(fontWeight = FontWeight.Bold),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.Bold),
    titleSmall = base.titleSmall.copy(fontWeight = FontWeight.SemiBold),
    bodyLarge = base.bodyLarge.copy(lineHeight = base.bodyLarge.lineHeight * 1.1f),
    bodyMedium = base.bodyMedium.copy(lineHeight = base.bodyMedium.lineHeight * 1.15f),
    labelLarge = base.labelLarge.copy(fontWeight = FontWeight.SemiBold),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun JurisTheme(themeMode: Int, accent: Int = 0, content: @Composable () -> Unit) {
    val dark = when (themeMode) {
        1 -> false
        2 -> true
        else -> isSystemInDarkTheme()
    }
    val seed = seedFor(accent, dark)
    CompositionLocalProvider(LocalBrand provides seed.toBrand()) {
        MaterialTheme(
            colorScheme = seed.toScheme(dark),
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}
