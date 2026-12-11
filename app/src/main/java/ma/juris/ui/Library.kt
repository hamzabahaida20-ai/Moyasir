@file:OptIn(ExperimentalMaterial3Api::class)

package ma.juris.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Balance
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import kotlinx.coroutines.launch
import ma.juris.core.ArabicText
import ma.juris.data.QuizSerializer
import ma.juris.data.SettingsStore
import ma.juris.data.QuizQuestion
import ma.juris.ui.theme.brand

/**
 * مفاتيح المفضلة الخاصة (تُخزَّن في جدول المفضلة نفسه دون تغيير بنية القاعدة):
 * «#law» لقانون كامل، و«#q:<معرّف السؤال>» لسؤال اختبار؛ وأي مفتاح آخر هو مادة/فصل.
 */
object FavKeys {
    const val LAW = "#law"
    fun question(id: String) = "#q:$id"
    fun isQuestion(key: String) = key.startsWith("#q:")
}

private enum class FavKind(val label: String, val icon: ImageVector) {
    ARTICLE("المواد", Icons.Filled.Balance),
    FASL("الفصول", Icons.Filled.FormatListBulleted),
    LAW("القوانين", Icons.Filled.Gavel),
    QUESTION("أسئلة الاختبارات", Icons.Filled.School),
}

private class FavItem(
    val kind: FavKind,
    val lawId: String,
    val key: String,
    val addedAt: Long,
    val title: String,
    val excerpt: String,
    val sortKey: String,
    val ordinal: Int = -1,
    val lawLabel: String = "المادة",
    val lawTitle: String = "",
    val question: QuizQuestion? = null,
)

/** «المفضلة»: مكتبة قانونية شخصية: مواد وفصول وقوانين وأسئلة اختبارات، بحث وتصنيف وترتيب. */
@Composable
fun LibraryScreen(nav: NavHostController) {
    val app = rememberApp()
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val favs by app.repo.favorites.collectAsState(initial = emptyList())
    val settings by app.settings.flow.collectAsState(initial = SettingsStore.Settings())
    var items by remember { mutableStateOf<List<FavItem>>(emptyList()) }
    var loaded by remember { mutableStateOf(false) }
    var kind by remember { mutableStateOf(FavKind.ARTICLE) }
    var query by remember { mutableStateOf("") }
    var sortByName by remember { mutableStateOf(false) }
    var sortMenu by remember { mutableStateOf(false) }
    var detail by remember { mutableStateOf<FavItem?>(null) }

    // تُحلَّل كل مادة محفوظة إلى قانونها؛ وما لم يعد موجوداً في التطبيق (قانون محذوف أو سؤال غير موجود) لا يُعرض.
    LaunchedEffect(favs, settings.favQuestions) {
        val snaps = settings.favQuestions.mapNotNull { QuizSerializer.fromJson(it) }.associateBy { it.id }
        val laws = app.repo.lawsNow().associateBy { it.id }
        items = favs.mapNotNull { f ->
            val law = laws[f.lawId] ?: return@mapNotNull null
            when {
                f.numberKey == FavKeys.LAW -> FavItem(
                    FavKind.LAW, f.lawId, f.numberKey, f.addedAt, law.title, lawCountText(law), law.title,
                    lawLabel = law.articleLabel, lawTitle = law.title,
                )
                FavKeys.isQuestion(f.numberKey) -> {
                    val qid = f.numberKey.removePrefix("#q:")
                    val q = snaps[qid] ?: return@mapNotNull null
                    FavItem(
                        FavKind.QUESTION, f.lawId, f.numberKey, f.addedAt, "سؤال من اختبار ${law.title}", q.text, q.text,
                        lawLabel = law.articleLabel, lawTitle = law.title, question = q,
                    )
                }
                else -> {
                    val r = app.repo.resolve(f.lawId, f.numberKey) ?: return@mapNotNull null
                    FavItem(
                        if (r.label == "الفصل") FavKind.FASL else FavKind.ARTICLE,
                        f.lawId, f.numberKey, f.addedAt, articleTitle(r.label, r.number) + " — " + law.title, r.preview,
                        law.title + String.format("%06d", r.ordinal), ordinal = r.ordinal, lawLabel = r.label, lawTitle = law.title,
                    )
                }
            }
        }
        loaded = true
    }

    val counts = FavKind.values().associateWith { k -> items.count { it.kind == k } }
    val shown = remember(items, kind, query, sortByName) {
        val n = ArabicText.normalize(query)
        items.filter { it.kind == kind && (n.isEmpty() || ArabicText.normalize(it.title + " " + it.excerpt).contains(n)) }
            .let { l -> if (sortByName) l.sortedBy { it.sortKey } else l.sortedByDescending { it.addedAt } }
    }
    val cs = MaterialTheme.colorScheme

    fun openSource(item: FavItem, src: String) {
        scope.launch {
            val key = ArabicText.articleKey(src)
            // بحث مباشر بالمفتاح (مفهرس) بدل تحميل نصوص القانون كلها؛ والمسار القديم احتياطاً.
            val i = app.repo.article(item.lawId, key)?.ordinal
                ?: app.repo.headsNow(item.lawId).indexOfFirst { it.number == src || it.numberKey == key }
            if (i >= 0) { detail = null; nav.navigate("reader/${item.lawId}/$i") }
            else Toast.makeText(ctx, "تعذّر العثور على المادة", Toast.LENGTH_SHORT).show()
        }
    }

    Column(Modifier.fillMaxSize()) {
        ScreenHero("المفضلة", "مراجعك القانونية في مكان واحد", Icons.Filled.Star, iconTint = MaterialTheme.brand.accent, iconSize = 56)
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                TextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    placeholder = { Text("البحث في المفضلة...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Clear, contentDescription = "مسح") }
                    },
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = cs.primaryContainer.copy(alpha = 0.45f),
                        unfocusedContainerColor = cs.primaryContainer.copy(alpha = 0.45f),
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                    ),
                )
            }
            // أربعة تصنيفات بعدّاد لكل تصنيف
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FavKind.values().forEach { k ->
                        CategoryChip(k, counts[k] ?: 0, selected = k == kind, modifier = Modifier.weight(1f)) { kind = k }
                    }
                }
            }
            // الترتيب حسب تاريخ الإضافة أو الاسم
            item {
                Surface(shape = RoundedCornerShape(20.dp), color = cs.primaryContainer.copy(alpha = 0.45f)) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Sort, contentDescription = null, tint = cs.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("ترتيب حسب:", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                        Spacer(Modifier.weight(1f))
                        Box {
                            Surface(shape = RoundedCornerShape(50), color = cs.surface, onClick = { sortMenu = true }) {
                                Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Filled.DateRange, contentDescription = null, tint = cs.primary, modifier = Modifier.size(18.dp))
                                    Text(if (sortByName) "الاسم" else "تاريخ الإضافة", fontWeight = FontWeight.SemiBold)
                                    Icon(Icons.Filled.ExpandMore, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                            }
                            DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                                DropdownMenuItem(text = { Text("تاريخ الإضافة") }, onClick = { sortByName = false; sortMenu = false })
                                DropdownMenuItem(text = { Text("الاسم") }, onClick = { sortByName = true; sortMenu = false })
                            }
                        }
                    }
                }
            }

            if (loaded && items.isEmpty()) {
                item { EmptyFavorites { nav.navigate("laws") } }
            } else if (loaded && shown.isEmpty()) {
                item {
                    EmptyState(
                        if (query.isNotBlank()) "لا توجد نتائج مطابقة في المفضلة." else "لا توجد عناصر محفوظة في «${kind.label}» بعد.",
                        icon = kind.icon,
                    )
                }
            } else {
                items(shown, key = { it.lawId + "|" + it.key }) { item ->
                    FavCard(
                        item,
                        onOpen = {
                            when (item.kind) {
                                FavKind.LAW -> nav.navigate("law/${item.lawId}")
                                FavKind.QUESTION -> detail = item
                                else -> nav.navigate("reader/${item.lawId}/${item.ordinal}")
                            }
                        },
                        onRemove = { scope.launch { app.repo.toggleFavorite(item.lawId, item.key) } },
                    )
                }
            }
        }
    }

    detail?.let { item ->
        val q = item.question
        if (q != null) {
            AlertDialog(
                onDismissRequest = { detail = null },
                title = { Text(item.title) },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(q.text, fontWeight = FontWeight.Bold)
                        q.options.forEachIndexed { i, o ->
                            val ok = o.id in q.correct
                            Text(
                                "${i + 1}. ${o.text}" + if (ok) "  ✓" else "",
                                color = if (ok) MaterialTheme.brand.success else cs.onSurface,
                                fontWeight = if (ok) FontWeight.Bold else FontWeight.Normal,
                            )
                        }
                        Text(
                            "${q.options.size + 1}. جميع الأجوبة خاطئة" + if (q.correct.isEmpty()) "  ✓" else "",
                            color = if (q.correct.isEmpty()) MaterialTheme.brand.success else cs.onSurface,
                            fontWeight = if (q.correct.isEmpty()) FontWeight.Bold else FontWeight.Normal,
                        )
                        if (q.explanation.isNotBlank()) Text(q.explanation, color = cs.onSurfaceVariant)
                        if (q.sources.isNotEmpty()) {
                            Text(
                                "السند القانوني: " + q.sources.joinToString("، ") { articleTitle(item.lawLabel, it) } + " من " + item.lawTitle,
                                color = cs.primary,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                },
                confirmButton = {
                    if (q.sources.isNotEmpty()) TextButton(onClick = { openSource(item, q.sources.first()) }) { Text("فتح المادة") }
                },
                dismissButton = { TextButton(onClick = { detail = null }) { Text("إغلاق") } },
            )
        }
    }
}

@Composable
private fun CategoryChip(kind: FavKind, count: Int, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = if (selected) cs.primary else cs.surface,
        shadowElevation = if (selected) 6.dp else 1.dp,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(vertical = 10.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(kind.icon, contentDescription = null, tint = if (selected) cs.onPrimary else cs.primary, modifier = Modifier.size(24.dp))
            Text(
                kind.label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                color = if (selected) cs.onPrimary else cs.onSurface,
            )
            Box(
                Modifier.size(22.dp).clip(CircleShape).background(if (selected) cs.surface else cs.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Text("$count", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = cs.primary)
            }
        }
    }
}

@Composable
private fun FavCard(item: FavItem, onOpen: () -> Unit, onRemove: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    FlatCard(Modifier.fillMaxWidth(), onClick = onOpen) {
        Row(
            Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (item.kind == FavKind.QUESTION) {
                Box(
                    Modifier.size(52.dp).clip(RoundedCornerShape(16.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFFFFC21A), Color(0xFFFF6A00)))),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Filled.School, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp)) }
            } else {
                LawIconSquare(item.lawId)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(item.excerpt, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.size(20.dp))
            Box(Modifier.width(1.dp).height(46.dp).background(cs.outlineVariant))
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(onClick = onRemove, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Filled.Star, contentDescription = "إزالة من المفضلة", tint = Color(0xFFFFC107))
                }
                Text(
                    formatDateDmy(item.addedAt),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onPrimaryContainer,
                    modifier = Modifier.background(cs.primaryContainer, RoundedCornerShape(10.dp)).padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }
    }
}

/** حالة فارغة توجّه المستخدم إلى تصفح القوانين وإضافة أول عنصر. */
@Composable
private fun EmptyFavorites(onBrowse: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(28.dp), color = cs.primaryContainer.copy(alpha = 0.55f)) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconBadge(Icons.Filled.MenuBook, size = 64)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("لم تقم بإضافة أي عنصر بعد!", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = cs.onPrimaryContainer)
                Text(
                    "يمكنك حفظ المواد أو الفصول أو القوانين أو أسئلة الاختبارات بالضغط على أيقونة القلب.",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onPrimaryContainer.copy(alpha = 0.85f),
                )
                Button(onClick = onBrowse, shape = RoundedCornerShape(50)) {
                    Icon(Icons.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text("تصفح القوانين")
                }
            }
        }
    }
}
