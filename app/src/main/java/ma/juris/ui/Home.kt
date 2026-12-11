@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package ma.juris.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavHostController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ma.juris.JurisApp
import ma.juris.R
import ma.juris.core.ArabicText
import ma.juris.data.SettingsStore
import ma.juris.data.Stats
import ma.juris.ui.theme.brand

// ───────────────────────── نموذج البحث (يعمل في الرئيسية فقط) ─────────────────────────

class SearchHit(
    val lawId: String,
    val lawTitle: String,
    val label: String,
    val number: String,
    val ordinal: Int,
    val snippet: String,
    val highlights: List<IntRange>,
)

/** يحوّل الأرقام العربية-الهندية (٠-٩ و۰-۹) إلى الفرنسية/اللاتينية (0-9) ويُبقي الأرقام وحدها. */
fun digitsOnly(s: String): String {
    val sb = StringBuilder()
    for (c in s) {
        when (c) {
            in '0'..'9' -> sb.append(c)
            in '\u0660'..'\u0669' -> sb.append('0' + (c - '\u0660'))
            in '\u06F0'..'\u06F9' -> sb.append('0' + (c - '\u06F0'))
        }
    }
    return sb.toString()
}

class SearchViewModel(private val app: JurisApp) : ViewModel() {
    var query by mutableStateOf("")
    /** true = جميع القوانين، false = قانون محدد يختاره المستخدم من القوانين المدرجة فعلاً */
    var scopeAll by mutableStateOf(true)
    var lawId by mutableStateOf("")
    /** 0 = كلمات وعبارات، 1 = رقم المادة */
    var mode by mutableStateOf(0)
    /** في البحث برقم المادة: إضافة «مكرر» */
    var bis by mutableStateOf(false)
    var hits by mutableStateOf<List<SearchHit>>(emptyList())
    var partial by mutableStateOf(false)
    var loading by mutableStateOf(false)
    var searched by mutableStateOf(false)
    private var job: Job? = null

    init {
        viewModelScope.launch { mode = app.settings.current().searchMode }
    }

    fun changeMode(m: Int) {
        if (m == mode) return
        mode = m
        bis = false
        clear()
    }

    fun trigger() {
        job?.cancel()
        job = viewModelScope.launch {
            delay(250)
            run()
        }
    }

    fun clear() {
        job?.cancel()
        query = ""
        hits = emptyList()
        partial = false
        searched = false
        loading = false
    }

    /** يُسجَّل في السجل (للبحث النصي فقط) عند الضغط على «بحث» أو فتح نتيجة، لا مع كل حرف. */
    fun commit() {
        val q = query.trim()
        if (mode == 0 && q.isNotEmpty()) viewModelScope.launch { app.settings.addHistory(q) }
    }

    private suspend fun run() {
        val q = query.trim()
        if (q.isEmpty() || (!scopeAll && lawId.isEmpty())) {
            hits = emptyList()
            partial = false
            searched = false
            loading = false
            return
        }
        loading = true
        val laws = app.repo.lawsNow().associateBy { it.id }
        val lawOrder = laws.keys.withIndex().associate { it.value to it.index }
        val currentMode = mode
        val scopeLaw = if (scopeAll) "" else lawId
        val withBis = bis
        var isPartial = false
        val result = withContext(Dispatchers.Default) {
            if (currentMode == 1) {
                val raw = if (withBis) "$q مكرر" else q
                app.repo.searchNumber(scopeLaw, raw)
                    .filter { laws.containsKey(it.lawId) }
                    .map { a ->
                        val l = laws[a.lawId]
                        SearchHit(
                            a.lawId, l?.title ?: a.lawId, l?.articleLabel ?: "المادة", a.number, a.ordinal,
                            ArabicText.excerpt(a.text, 30), emptyList(),
                        )
                    }
            } else {
                val terms = ArabicText.terms(q)
                val phrase = ArabicText.normalize(q)
                var found = app.repo.searchRows(scopeLaw, terms, any = false)
                if (found.isEmpty() && terms.size > 1) {
                    found = app.repo.searchRows(scopeLaw, terms, any = true)
                    isPartial = found.isNotEmpty()
                }
                // المرحلة 1: ترتيب بأعمدة خفيفة. المرحلة 2: النص الكامل لأفضل 300 نتيجة فقط.
                val top = found
                    .filter { laws.containsKey(it.lawId) }
                    .map { a ->
                        var score = if (a.searchText.contains(phrase)) 1000 else 0
                        for (t in terms) {
                            var i = a.searchText.indexOf(t)
                            if (i >= 0) score += 10
                            while (i >= 0) { score++; i = a.searchText.indexOf(t, i + t.length) }
                        }
                        a to score
                    }
                    .sortedByDescending { it.second }
                    .take(300)
                    .map { it.first }
                    // العرض بترتيب القوانين ثم بترتيب المواد (الأولى فالتي تليها)
                    .sortedWith(compareBy<ma.juris.data.SearchRow>({ lawOrder[it.lawId] ?: Int.MAX_VALUE }, { it.ordinal }))
                val texts = app.repo.textsFor(top.map { it.id })
                top.map { a ->
                    val l = laws[a.lawId]
                    val sn = ArabicText.snippet(texts[a.id].orEmpty(), terms)
                    SearchHit(a.lawId, l?.title ?: a.lawId, l?.articleLabel ?: "المادة", a.number, a.ordinal, sn.text, sn.highlights)
                }
            }
        }
        hits = result
        partial = isPartial
        searched = true
        loading = false
    }

    companion object {
        fun factory(app: JurisApp): ViewModelProvider.Factory = viewModelFactory {
            initializer { SearchViewModel(app) }
        }
    }
}

// ───────────────────────── الشاشة الرئيسية ─────────────────────────

@Composable
fun HomeScreen(nav: NavHostController) {
    val app = rememberApp()
    val vm: SearchViewModel = viewModel(factory = SearchViewModel.factory(app))
    val laws by app.repo.laws.collectAsState(initial = emptyList())
    val settings by app.settings.flow.collectAsState(initial = SettingsStore.Settings())
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    val cs = MaterialTheme.colorScheme
    val b = MaterialTheme.brand
    var menuOpen by remember { mutableStateOf(false) }

    LaunchedEffect(vm.query, vm.lawId, vm.scopeAll, vm.mode, vm.bis) { vm.trigger() }

    val searching = vm.query.isNotBlank()
    val lastLaw = laws.firstOrNull { it.id == settings.lastLawId }
    val chosenLaw = laws.firstOrNull { it.id == vm.lawId }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // ── الترويسة + لوحة البحث ──
        item {
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(listOf(b.heroTop, b.heroBottom)),
                        RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp),
                    )
                    .statusBarsPadding()
                    .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 22.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium, color = b.onHero, fontWeight = FontWeight.Bold)
                            Text(
                                stringResource(R.string.app_tagline),
                                style = MaterialTheme.typography.bodyMedium,
                                color = b.onHero.copy(alpha = 0.85f),
                            )
                        }
                    }

                    ModeToggle(mode = vm.mode, onChange = { vm.changeMode(it) })

                    // نطاق البحث: جميع القوانين، أو قانون محدد من القوانين المدرجة فعلاً
                    ModeToggle(
                        mode = if (vm.scopeAll) 0 else 1,
                        labels = listOf("جميع القوانين", "قانون محدد"),
                        onChange = { vm.scopeAll = it == 0 },
                    )
                    if (!vm.scopeAll) {
                        Box {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .background(Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
                                    .clickable { menuOpen = true }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    chosenLaw?.title ?: "اختر القانون…",
                                    color = b.onHero,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(Icons.Filled.ExpandMore, contentDescription = null, tint = b.onHero)
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                laws.forEach { l ->
                                    DropdownMenuItem(
                                        text = { Text(l.title) },
                                        onClick = { vm.lawId = l.id; menuOpen = false },
                                    )
                                }
                            }
                        }
                    }

                    TextField(
                        value = vm.query,
                        onValueChange = { vm.query = if (vm.mode == 1) digitsOnly(it) else it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        placeholder = {
                            Text(if (vm.mode == 1) "رقم المادة، مثال: 12" else "كلمة أو عبارة قانونية: التقادم، قرينة البراءة…")
                        },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        trailingIcon = {
                            if (vm.query.isNotEmpty()) {
                                IconButton(onClick = { vm.clear() }) { Icon(Icons.Filled.Clear, contentDescription = "مسح") }
                            }
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (vm.mode == 1) KeyboardType.Number else KeyboardType.Text,
                            imeAction = ImeAction.Search,
                        ),
                        keyboardActions = KeyboardActions(onSearch = {
                            vm.commit()
                            vm.trigger()
                            focus.clearFocus()
                        }),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = cs.surface,
                            unfocusedContainerColor = cs.surface,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            disabledIndicatorColor = Color.Transparent,
                        ),
                    )
                }
            }
        }

        if (searching) {
            // ── نتائج البحث ──
            when {
                !vm.scopeAll && vm.lawId.isEmpty() -> item {
                    EmptyState("اختر القانون الذي تريد البحث فيه من القائمة أعلاه.", icon = Icons.Filled.Search)
                }
                vm.loading -> item {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                }
                vm.searched && vm.hits.isEmpty() -> item {
                    EmptyState(
                        if (vm.mode == 1) "لا توجد مادة بهذا الرقم في النطاق المحدد."
                        else "لا توجد نتائج مطابقة في النطاق المحدد. جرّب كلمات أقل أو أبسط.",
                        icon = Icons.Filled.Search,
                    )
                }
                vm.searched -> {
                    item {
                        Text(
                            (if (vm.partial) "لا توجد مادة تحوي كل الكلمات؛ هذه مواد تحوي بعضها — " else "") + "${vm.hits.size} نتيجة",
                            style = MaterialTheme.typography.labelLarge,
                            color = cs.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 20.dp),
                        )
                    }
                    items(vm.hits, key = { it.lawId + "|" + it.ordinal }) { h ->
                        HitCard(h, Modifier.padding(horizontal = 16.dp)) {
                            vm.commit()
                            nav.navigate("reader/${h.lawId}/${h.ordinal}")
                        }
                    }
                }
            }
        } else {
            // ── محتوى الرئيسية الافتراضي: بسيط ──
            if (laws.isEmpty() && app.preparing) {
                item {
                    Column(
                        Modifier.fillMaxWidth().padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator()
                        Text("جارٍ تجهيز القوانين… (أول تشغيل فقط)", color = cs.onSurfaceVariant)
                    }
                }
            } else if (laws.isEmpty()) {
                item {
                    EmptyState(
                        "لا توجد قوانين في التطبيق بعد. استورد حزمة نص قانوني رسمي من الإعدادات لتبدأ البحث.",
                        icon = Icons.Filled.AutoStories,
                    ) {
                        TextButton(onClick = { nav.navigate("settings") }) { Text("فتح الإعدادات") }
                    }
                }
            }

            if (vm.mode == 0 && settings.historyEnabled && settings.history.isNotEmpty()) {
                item {
                    Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.History, contentDescription = null, tint = cs.onSurfaceVariant)
                            Spacer(Modifier.padding(horizontal = 4.dp))
                            Text("عمليات البحث الأخيرة", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            TextButton(onClick = { scope.launch { app.settings.clearHistory() } }) { Text("مسح") }
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            settings.history.forEach { h ->
                                FilterChip(selected = false, onClick = { vm.query = h }, label = { Text(h) })
                            }
                        }
                    }
                }
            }

            if (lastLaw != null) {
                item {
                    FlatCard(Modifier.padding(horizontal = 16.dp).fillMaxWidth(), onClick = {
                        nav.navigate("reader/${lastLaw.id}/${settings.lastOrdinal}")
                    }) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            IconBadge(Icons.Filled.AutoStories, container = b.accentContainer, tint = b.onAccentContainer)
                            Column(Modifier.weight(1f)) {
                                Text("تابع القراءة", style = MaterialTheme.typography.titleSmall)
                                Text(lastLaw.title, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                            }
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = cs.primary)
                        }
                    }
                }
            }
        }
    }
}

/** مفتاح تبديل بين نوعي البحث: بالكلمات والعبارات / برقم المادة. */
@Composable
private fun ModeToggle(mode: Int, onChange: (Int) -> Unit, labels: List<String> = listOf("كلمات وعبارات", "رقم المادة")) {
    val b = MaterialTheme.brand
    Row(
        Modifier
            .fillMaxWidth()
            .background(Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        labels.forEachIndexed { v, label ->
            val on = mode == v
            Box(
                Modifier
                    .weight(1f)
                    .background(if (on) Color.White else Color.Transparent, RoundedCornerShape(12.dp))
                    .clickable { onChange(v) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
                    color = if (on) b.heroTop else b.onHero,
                )
            }
        }
    }
}

@Composable
private fun HeroChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val b = MaterialTheme.brand
    Box(
        Modifier
            .background(
                if (selected) b.accent else Color.White.copy(alpha = 0.14f),
                RoundedCornerShape(50),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) Color(0xFF1B1300) else b.onHero,
        )
    }
}

@Composable
private fun HitCard(h: SearchHit, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val b = MaterialTheme.brand
    FlatCard(modifier.fillMaxWidth(), onClick = onClick) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ArticleBadge(articleTitle(h.label, h.number))
                Text(h.lawTitle, style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
            }
            Text(
                buildAnnotatedString {
                    append(h.snippet)
                    h.highlights.forEach { r ->
                        addStyle(
                            SpanStyle(background = b.accentContainer, color = b.onAccentContainer, fontWeight = FontWeight.Bold),
                            r.first, r.last + 1,
                        )
                    }
                },
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}
