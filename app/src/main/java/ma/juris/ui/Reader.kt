@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package ma.juris.ui

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import kotlinx.coroutines.launch
import ma.juris.JurisApp
import ma.juris.core.ArabicText
import ma.juris.data.ArticleEntity
import ma.juris.data.ArticleHead
import ma.juris.data.LawEntity
import ma.juris.data.SettingsStore
import ma.juris.ui.theme.brand

@Composable
fun ReaderScreen(nav: NavHostController, lawId: String, startOrdinal: Int) {
    val app = rememberApp()
    val settings by app.settings.flow.collectAsState(initial = SettingsStore.Settings())
    var law by remember { mutableStateOf<LawEntity?>(null) }
    // رؤوس المواد فقط (بلا النصوص الكاملة): النص يُحمَّل لكل صفحة عند ظهورها.
    var articles by remember { mutableStateOf<List<ArticleHead>?>(null) }
    LaunchedEffect(lawId) {
        law = app.repo.law(lawId)
        articles = app.repo.headsNow(lawId)
    }
    val list = articles
    val l = law

    Column(Modifier.fillMaxSize()) {
        when {
            list == null || l == null -> {
                AppTopBar("…", onBack = { nav.popBackStack() })
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            }
            list.isEmpty() -> {
                AppTopBar(l.title, onBack = { nav.popBackStack() })
                EmptyState("لا توجد مواد في هذا القانون.")
            }
            else -> ReaderContent(nav, app, l, list, startOrdinal, settings)
        }
    }
}

@Composable
private fun ColumnScope.ReaderContent(
    nav: NavHostController,
    app: JurisApp,
    law: LawEntity,
    list: List<ArticleHead>,
    startOrdinal: Int,
    settings: SettingsStore.Settings,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val pager = rememberPagerState(initialPage = startOrdinal.coerceIn(0, list.lastIndex)) { list.size }
    val cur = list[pager.currentPage]

    // نافذة صغيرة من المواد المحمّلة (الحالية وجارتاها) بدل تحميل القانون كاملاً في الذاكرة.
    val cache = remember(law.id) { mutableStateMapOf<Int, ArticleEntity>() }
    LaunchedEffect(law.id, pager.currentPage) {
        val p = pager.currentPage
        for (q in intArrayOf(p, p + 1, p - 1)) {
            if (q in list.indices && cache[q] == null) {
                app.repo.articleAt(law.id, list[q].ordinal)?.let { cache[q] = it }
            }
        }
        cache.keys.filter { kotlin.math.abs(it - p) > 3 }.forEach { cache.remove(it) }
    }

    // «تابع القراءة» في الرئيسية
    LaunchedEffect(pager.currentPage) { app.settings.setLastRead(law.id, pager.currentPage) }

    val readerFamily = remember(settings.readerFont) { ReaderFonts.resolve(ctx, settings.readerFont) }
    val view = LocalView.current
    DisposableEffect(settings.keepScreenOn) {
        val previous = view.keepScreenOn
        view.keepScreenOn = settings.keepScreenOn
        onDispose { view.keepScreenOn = previous }
    }

    val favFlow = remember(law.id, cur.numberKey) { app.repo.isFavorite(law.id, cur.numberKey) }
    val fav by favFlow.collectAsState(initial = false)

    fun articleText(): String? = cache[pager.currentPage]?.let { art ->
        "${articleTitle(law.articleLabel, art.number)} — ${law.title}\n\n${art.text}" +
            (if (law.source.isNotBlank()) "\n\nالمصدر: ${law.source}" else "")
    }

    AppTopBar(title = law.title, onBack = { nav.popBackStack() })

    // الترتيب الحقيقي للمواد كما استُورد (يشمل «مكرر» والمواد ذات الفقرات)؛ التنقل يتبع هذا الترتيب حرفياً.
    HorizontalPager(
        state = pager,
        modifier = Modifier.weight(1f).fillMaxWidth().warmFilter(settings.warmMode, settings.warmStrength),
        key = { list[it].id },
    ) { page ->
        // يُحمَّل نص الصفحة عند ظهورها إن لم يكن في النافذة بعد.
        LaunchedEffect(law.id, page) {
            if (cache[page] == null) app.repo.articleAt(law.id, list[page].ordinal)?.let { cache[page] = it }
        }
        ArticlePage(law, list[page], cache[page], page, law.articleCount, settings.fontScale, settings.lineSpacing, readerFamily)
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 12.dp,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // التنقل بين المواد بترتيب القانون الحقيقي
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage - 1) } },
                    enabled = pager.currentPage > 0,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(50),
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.size(8.dp))
                    Text("السابقة")
                }
                Button(
                    onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } },
                    enabled = pager.currentPage < list.lastIndex,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(50),
                ) {
                    Text("الموالية")
                    Spacer(Modifier.size(8.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(20.dp))
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                BarAction(
                    if (fav) Icons.Filled.Star else Icons.Filled.StarBorder,
                    if (fav) "إزالة من المفضلة" else "المفضلة", Modifier.weight(1f),
                    tint = if (fav) Color(0xFFFFC107) else MaterialTheme.colorScheme.onSurfaceVariant,
                ) { scope.launch { app.repo.toggleFavorite(law.id, cur.numberKey) } }
                BarAction(Icons.Filled.ContentCopy, "نسخ", Modifier.weight(1f)) {
                    articleText()?.let {
                        clipboard.setText(AnnotatedString(it))
                        Toast.makeText(ctx, "تم نسخ النص", Toast.LENGTH_SHORT).show()
                    }
                }
                BarAction(Icons.Filled.Share, "مشاركة", Modifier.weight(1f)) {
                    articleText()?.let { txt ->
                        val i = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, txt)
                        }
                        ctx.startActivity(Intent.createChooser(i, "مشاركة المادة"))
                    }
                }
            }
        }
    }
}

@Composable
private fun BarAction(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    onClick: () -> Unit,
) {
    val c = if (enabled) tint else MaterialTheme.colorScheme.outlineVariant
    Column(
        modifier.clip(MaterialTheme.shapes.medium).clickable(enabled = enabled, onClick = onClick).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = label, tint = c, modifier = Modifier.size(24.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = c, maxLines = 1)
    }
}

@Composable
private fun ArticlePage(law: LawEntity, head: ArticleHead, art: ArticleEntity?, index: Int, total: Int, fontScale: Float, lineSpacing: Float, family: FontFamily) {
    // الترويسة تظهر فوراً من رأس المادة، والنص يظهر حال وصوله من القاعدة (ميلي ثوانٍ).
    val shell = art ?: remember(head.id) {
        ArticleEntity(
            id = head.id, lawId = law.id, ordinal = head.ordinal, number = head.number,
            numberKey = head.numberKey, heading = head.heading, text = "", searchText = "",
        )
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ArticleHeader(law, shell, index, total)
        if (art != null) {
            FlatCard(Modifier.fillMaxWidth()) {
                SelectionContainer {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Filled.FormatQuote, contentDescription = null, tint = MaterialTheme.brand.accent, modifier = Modifier.size(30.dp))
                        ArticleBody(art.text, fontScale, lineSpacing, family)
                    }
                }
            }
            SourceNote(law)
        }
        Spacer(Modifier.size(6.dp))
    }
}
