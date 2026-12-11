@file:OptIn(ExperimentalMaterial3Api::class)

package ma.juris.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TextField
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Balance
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CardColors
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ma.juris.JurisApp
import ma.juris.data.LawEntity
import ma.juris.ui.theme.brand
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun rememberApp(): JurisApp = LocalContext.current.applicationContext as JurisApp

/** شريط علوي بلون الترويسة (داكن في الوضعين) ليتناسق مع الرئيسية. */
@Composable
fun AppTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val b = MaterialTheme.brand
    TopAppBar(
        title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold) },
        navigationIcon = {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                }
            }
        },
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = b.heroTop,
            titleContentColor = b.onHero,
            navigationIconContentColor = b.onHero,
            actionIconContentColor = b.onHero,
        ),
    )
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = modifier,
    )
}

/** بطاقة مسطّحة بحدّ رفيع بدل الظلال الثقيلة: مظهر عصري هادئ. */
@Composable
fun flatCardColors(): CardColors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)

@Composable
fun flatBorder(): BorderStroke = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)

@Composable
fun FlatCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    if (onClick != null) {
        Card(
            onClick = onClick, modifier = modifier,
            shape = MaterialTheme.shapes.large, colors = flatCardColors(), border = flatBorder(),
            elevation = CardDefaults.cardElevation(0.dp), content = content,
        )
    } else {
        Card(
            modifier = modifier,
            shape = MaterialTheme.shapes.large, colors = flatCardColors(), border = flatBorder(),
            elevation = CardDefaults.cardElevation(0.dp), content = content,
        )
    }
}

@Composable
fun EmptyState(
    message: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    Column(
        modifier.fillMaxWidth().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (icon != null) {
            IconBadge(icon, size = 56)
        }
        Text(message, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
        content()
    }
}

/** أيقونة داخل مربع مستدير بلون خفيف. */
@Composable
fun IconBadge(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    size: Int = 44,
    container: Color = MaterialTheme.colorScheme.primaryContainer,
    tint: Color = MaterialTheme.colorScheme.onPrimaryContainer,
) {
    Box(
        modifier.size(size.dp).clip(RoundedCornerShape((size / 3).dp)).background(container),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size((size * 0.55f).dp))
    }
}

fun lawIcon(id: String): ImageVector = when (id) {
    "civil-procedure" -> Icons.Filled.Balance
    "criminal-procedure" -> Icons.Filled.Gavel
    "obligations-contracts" -> Icons.Filled.Description
    "family-code" -> Icons.Filled.Groups
    "labor-code" -> Icons.Filled.Work
    "constitution" -> Icons.Filled.MenuBook
    "judicial-organization" -> Icons.Filled.AccountBalance
    "penal-code" -> Icons.Filled.Shield
    "real-rights-code" -> Icons.Filled.Home
    "advocacy-law" -> Icons.Filled.Gavel
    "commercial-code" -> Icons.Filled.AccountBalance
    "adoul-profession-law" -> Icons.Filled.Description
    "land-registration-dahir" -> Icons.Filled.Map
    else -> Icons.Filled.Policy
}

fun formatDate(ms: Long): String = SimpleDateFormat("yyyy/MM/dd", Locale.US).format(Date(ms))

fun formatDateDmy(ms: Long): String = SimpleDateFormat("dd/MM/yyyy", Locale.US).format(Date(ms))

/** تدرّج لوني لكل قانون (ثابت بحسب المعرّف): أزرق، أخضر، برتقالي، تركوازي، بنفسجي، نعناعي، وردي، رمادي مزرق. */
fun lawGradient(id: String): Pair<Color, Color> {
    val palette = listOf(
        Color(0xFF2E8BFF) to Color(0xFF1556D6),
        Color(0xFF8BE03A) to Color(0xFF1E9E4A),
        Color(0xFFFFC21A) to Color(0xFFFF6A00),
        Color(0xFF00D9E6) to Color(0xFF007FA8),
        Color(0xFFC24BFF) to Color(0xFF6E2BD6),
        Color(0xFF6EE7B7) to Color(0xFF16936E),
        Color(0xFFFF6FA1) to Color(0xFFD6286B),
        Color(0xFF6F86B5) to Color(0xFF3E4F7E),
    )
    val fixed = mapOf(
        "civil-procedure" to 0, "obligations-contracts" to 1, "family-code" to 2, "labor-code" to 3,
        "penal-code" to 4, "constitution" to 5, "criminal-procedure" to 6, "land-registration-dahir" to 7,
    )
    return palette[fixed[id] ?: ((id.hashCode() and 0x7fffffff) % palette.size)]
}

fun lawAccent(id: String): Color = lawGradient(id).second

/** مربع مستدير ملوّن بأيقونة القانون (أيقونات Material، دون رموز تعبيرية). */
@Composable
fun LawIconSquare(lawId: String, modifier: Modifier = Modifier, size: Int = 52) {
    Box(
        modifier.size(size.dp).clip(RoundedCornerShape((size * 0.3f).dp)).background(Brush.linearGradient(lawGradient(lawId).toList())),
        contentAlignment = Alignment.Center,
    ) {
        Icon(lawIcon(lawId), contentDescription = null, tint = Color.White, modifier = Modifier.size((size * 0.52f).dp))
    }
}

/** دائرة بسهم للدلالة على الانتقال (تتعكس تلقائياً في الاتجاه من اليمين لليسار). */
@Composable
fun CircleChevron(modifier: Modifier = Modifier) {
    Box(
        modifier.size(34.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
    }
}

fun lawCountText(law: LawEntity): String =
    "${law.articleCount} ${if (law.articleLabel == "الفصل") "فصل" else "مادة"}"

/** بطاقة قانون: أيقونة ملوّنة على اليمين، العنوان والعدد في الوسط، وسهم دائري على اليسار. */
@Composable
fun LawCard(law: LawEntity, onClick: () -> Unit, modifier: Modifier = Modifier, subtitle: String? = null) {
    val cs = MaterialTheme.colorScheme
    FlatCard(modifier = modifier, onClick = onClick) {
        Row(
            Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            LawIconSquare(law.id)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(law.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(subtitle ?: lawCountText(law), style = MaterialTheme.typography.bodyMedium, color = cs.primary, fontWeight = FontWeight.SemiBold)
            }
            CircleChevron()
        }
    }
}

/** ترويسة الشاشات الرئيسية (القوانين، الاختبارات): تدرّج لوني بزوايا سفلية مستديرة وأيقونة وعنوان فرعي وخانة اختيارية. */
@Composable
fun ScreenHero(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconTint: Color? = null,
    iconSize: Int = 44,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    val b = MaterialTheme.brand
    Box(
        Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(listOf(b.heroTop, b.heroBottom)),
                RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp),
            )
            .statusBarsPadding(),
    ) {
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.headlineMedium, color = b.onHero, fontWeight = FontWeight.Bold)
                    Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = b.onHero.copy(alpha = 0.85f))
                }
                trailing?.invoke()
                Icon(icon, contentDescription = null, tint = iconTint ?: b.onHero, modifier = Modifier.size(iconSize.dp))
            }
            content()
        }
    }
}

@Composable
fun HeroSearchField(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    val cs = MaterialTheme.colorScheme
    TextField(
        value = value,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        shape = RoundedCornerShape(18.dp),
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        placeholder = { Text(placeholder) },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        trailingIcon = {
            if (value.isNotEmpty()) IconButton(onClick = { onChange("") }) { Icon(Icons.Filled.Clear, contentDescription = "مسح") }
        },
        colors = TextFieldDefaults.colors(
            focusedContainerColor = cs.surface,
            unfocusedContainerColor = cs.surface,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent,
        ),
    )
}

@Composable
fun StatBox(label: String, value: String, modifier: Modifier = Modifier) {
    FlatCard(modifier) {
        Column(Modifier.fillMaxWidth().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(2.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * قراءة دافئة: يخفّض الأزرق (والأخضر قليلاً) بطبقة ضرب لونية عنبرية.
 * mode: 0 = إيقاف، 1 = في الوضع الليلي فقط، 2 = دائماً. strength بين 0.1 و1.
 */
@Composable
fun Modifier.warmFilter(mode: Int, strength: Float): Modifier {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val on = mode == 2 || (mode == 1 && dark)
    if (!on) return this
    val tint = Color(red = 1f, green = 1f - 0.22f * strength, blue = 1f - 0.62f * strength)
    return this.drawWithContent {
        drawContent()
        drawRect(tint, blendMode = BlendMode.Multiply)
    }
}
