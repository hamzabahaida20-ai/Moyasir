@file:OptIn(ExperimentalMaterial3Api::class)

package ma.juris.ui

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Star
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.AlertDialog
import ma.juris.data.LawEntity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.clip
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.background
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavHostController
import kotlinx.coroutines.launch
import ma.juris.JurisApp
import ma.juris.core.ArabicText
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ma.juris.data.QuizSerializer
import ma.juris.quiz.QuizGenerators
import ma.juris.quiz.SourceArticle
import ma.juris.data.QuizQuestion
import ma.juris.data.SettingsStore
import ma.juris.ui.theme.brand

enum class Outcome { CORRECT, WRONG, BLANK }

/**
 * جلسة اختبار واحدة. الأسئلة تُختار عشوائياً بالعدد المحدد في الإعدادات وتُخلَط خياراتها.
 * القاعدة: السؤال «صحيح» فقط إذا طابقت اختياراتك مجموعة الإجابات الصحيحة تماماً؛
 * «لا يوجد خيار صحيح» إجابة بحد ذاتها (صحيحة حين تكون كل الخيارات خاطئة)؛ وترك السؤال دون أي اختيار = بدون جواب.
 */
class QuizViewModel(private val app: JurisApp, val lawId: String) : ViewModel() {
    var loading by mutableStateOf(true)
    var questions by mutableStateOf<List<QuizQuestion>>(emptyList())
    var index by mutableIntStateOf(0)
    var finished by mutableStateOf(false)
    var mode by mutableIntStateOf(0)
    var lawTitle by mutableStateOf("")
    var lawLabel by mutableStateOf("الفصل")
    var available by mutableIntStateOf(0)
    var requested by mutableIntStateOf(0)
    val picked = mutableStateMapOf<Int, Set<String>>()
    val none = mutableStateMapOf<Int, Boolean>()

    init { start() }

    fun start() {
        viewModelScope.launch {
            loading = true
            finished = false
            index = 0
            picked.clear()
            none.clear()
            val s = app.settings.current()
            mode = s.quizMode
            requested = s.quizCount
            val law = app.repo.law(lawId)
            lawTitle = law?.title ?: ""
            lawLabel = law?.articleLabel ?: "الفصل"
            // الأسئلة تُولَّد الآن من نص القانون نفسه، وتُتجنَّب الأسئلة التي سبق طرحها
            val arts = app.repo.articles(lawId).map { SourceArticle(it.number, it.text) }
            val snap = app.quizHistory.load(lawId)
            val gen = QuizGenerators.get(lawId, lawTitle, arts)
            val test = withContext(Dispatchers.Default) { gen.generate(s.quizCount, snap, Random(System.nanoTime())) }
            app.quizHistory.save(lawId, snap)
            available = gen.factCount
            questions = test.questions.map { q ->
                QuizQuestion(q.id, q.lawId, q.text, q.options.shuffled(), q.correct, q.explanation, q.sources, q.group, q.multi)
            }
            loading = false
        }
    }

    /** اختيار خيار: سؤال بإجابة واحدة يستبدل الاختيار (والضغط عليه ثانية يلغيه)، وسؤال متعدد الإجابات يبدّل الخيار. */
    fun select(optionId: String, multi: Boolean) {
        val cur = picked[index].orEmpty()
        picked[index] = when {
            optionId in cur -> cur - optionId
            multi -> cur + optionId
            else -> setOf(optionId)
        }
        none[index] = false
    }

    fun toggleNone() {
        val now = none[index] == true
        none[index] = !now
        if (!now) picked[index] = emptySet()
    }

    fun outcome(i: Int): Outcome {
        val sel = picked[i].orEmpty()
        val nn = none[i] == true
        if (sel.isEmpty() && !nn) return Outcome.BLANK
        return if (sel == questions[i].correct) Outcome.CORRECT else Outcome.WRONG
    }

    val correctCount: Int get() = questions.indices.count { outcome(it) == Outcome.CORRECT }
    val wrongCount: Int get() = questions.indices.count { outcome(it) == Outcome.WRONG }
    val blankCount: Int get() = questions.indices.count { outcome(it) == Outcome.BLANK }

    /** النظام العادي: +1 للصحيح فقط. النظام الكندي: +1 للصحيح و −1 للخاطئ، والمتروك 0. */
    val score: Int get() = correctCount - if (mode == 1) wrongCount else 0

    companion object {
        fun factory(app: JurisApp, lawId: String): ViewModelProvider.Factory = viewModelFactory {
            initializer { QuizViewModel(app, lawId) }
        }
    }
}

// ───────────────────────── قائمة القوانين المتاحة للاختبار ─────────────────────────

@Composable
fun QuizzesScreen(nav: NavHostController) {
    val app = rememberApp()
    val laws by app.repo.laws.collectAsState(initial = emptyList())
    val settings by app.settings.flow.collectAsState(initial = SettingsStore.Settings())
    val scope = rememberCoroutineScope()
    var q by remember { mutableStateOf("") }
    val withQuiz = laws
    val shown = remember(withQuiz, q) {
        if (q.isBlank()) withQuiz else {
            val n = ArabicText.normalize(q)
            withQuiz.filter { ArabicText.normalize(it.title).contains(n) }
        }
    }

    Column(Modifier.fillMaxSize()) {
        ScreenHero("الاختبارات", "اختبر فهمك للقوانين المغربية", Icons.Filled.School, iconSize = 72) {
            HeroSearchField(q, { q = it }, "بحث عن اختبار...")
        }
        when {
            withQuiz.isEmpty() -> EmptyState(
                "لا توجد قوانين في التطبيق بعد، فلا اختبارات. أضف قانوناً من الإعدادات.",
                icon = Icons.Filled.School,
            )
            else -> LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // شريط الإحصاءات: عدد الاختبارات المتاحة وعدد أسئلة كل اختبار
                item {
                    Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)) {
                        Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                            QuizStat(Icons.Filled.BarChart, "${withQuiz.size}", "اختبارات متاحة", Modifier.weight(1f))
                            Box(Modifier.width(1.dp).height(44.dp).background(MaterialTheme.colorScheme.outlineVariant))
                            QuizStat(Icons.Filled.EmojiEvents, "${settings.quizCount}", "سؤالاً في كل اختبار", Modifier.weight(1f))
                        }
                    }
                }
                if (shown.isEmpty()) item { EmptyState("لا يوجد اختبار بهذا الاسم.", icon = Icons.Filled.Search) }
                items(shown.chunked(2), key = { row -> row.first().id }) { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        row.forEach { law ->
                            QuizGradientCard(
                                law = law,
                                subtitle = "أسئلة متجددة",
                                onClick = { nav.navigate("quiz/${law.id}") },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                // إعدادات الاختبار: تظهر هنا فقط (عدد الأسئلة يُكتب بالضغط عليه، ونظام التنقيط يُختار من قائمة)
                item {
                    var countDialog by remember { mutableStateOf(false) }
                    var modeMenu by remember { mutableStateOf(false) }
                    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)) {
                        Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                QuickSetting(Icons.Filled.Checklist, "عدد الأسئلة", "${settings.quizCount}", Modifier.weight(1f)) { countDialog = true }
                                Box(Modifier.width(1.dp).height(40.dp).background(MaterialTheme.colorScheme.outlineVariant))
                                Box(Modifier.weight(1f)) {
                                    QuickSetting(
                                        Icons.Filled.Calculate, "نظام التنقيط", if (settings.quizMode == 1) "كندي" else "عادي", Modifier.fillMaxWidth(),
                                    ) { modeMenu = true }
                                    DropdownMenu(expanded = modeMenu, onDismissRequest = { modeMenu = false }) {
                                        DropdownMenuItem(
                                            text = { Text("عادي: +1 للصحيح، 0 للخاطئ أو المتروك") },
                                            onClick = { modeMenu = false; scope.launch { app.settings.setQuizMode(0) } },
                                        )
                                        DropdownMenuItem(
                                            text = { Text("كندي: +1 للصحيح، −1 للخاطئ، 0 للمتروك") },
                                            onClick = { modeMenu = false; scope.launch { app.settings.setQuizMode(1) } },
                                        )
                                    }
                                }
                            }
                            Text(
                                "تُولَّد أسئلة كل اختبار من نص القانون نفسه وتتجدد في كل مرة. اضغط «عدد الأسئلة» لكتابة العدد الذي تريده.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                        }
                    }
                    if (countDialog) {
                        var text by remember { mutableStateOf(settings.quizCount.toString()) }
                        AlertDialog(
                            onDismissRequest = { countDialog = false },
                            title = { Text("عدد أسئلة الاختبار") },
                            text = {
                                OutlinedTextField(
                                    value = text,
                                    onValueChange = { v -> text = digitsOnly(v).take(3) },
                                    singleLine = true,
                                    label = { Text("اكتب رقماً من 1 إلى 200") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                )
                            },
                            confirmButton = {
                                TextButton(onClick = {
                                    val n = text.toIntOrNull()
                                    if (n != null && n >= 1) scope.launch { app.settings.setQuizCount(n.coerceIn(1, 200)) }
                                    countDialog = false
                                }) { Text("حفظ") }
                            },
                            dismissButton = { TextButton(onClick = { countDialog = false }) { Text("إلغاء") } },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuizStat(icon: ImageVector, value: String, label: String, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    Row(modifier, horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = cs.primary, modifier = Modifier.size(30.dp))
        Spacer(Modifier.size(10.dp))
        Column {
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = cs.onPrimaryContainer)
            Text(label, style = MaterialTheme.typography.labelMedium, color = cs.onPrimaryContainer.copy(alpha = 0.8f))
        }
    }
}

@Composable
private fun QuickSetting(icon: ImageVector, title: String, value: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier.clickable(onClick = onClick).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Icon(icon, contentDescription = null, tint = cs.primary, modifier = Modifier.size(22.dp))
        Text(title, style = MaterialTheme.typography.labelSmall, color = cs.onPrimaryContainer.copy(alpha = 0.8f))
        Text(value, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = cs.onPrimaryContainer)
    }
}

/** بطاقة اختبار بتدرّج لوني: أيقونة القانون في أعلى اليمين، الاسم وعدد الأسئلة، ودائرة بيضاء بسهم في أسفل اليسار. */
@Composable
private fun QuizGradientCard(law: LawEntity, subtitle: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val (c1, c2) = lawGradient(law.id)
    Box(
        modifier
            .height(150.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(c1, c2)))
            .clickable(onClick = onClick)
            .padding(16.dp),
    ) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Icon(lawIcon(law.id), contentDescription = null, tint = Color.White.copy(alpha = 0.95f), modifier = Modifier.size(34.dp))
            Column {
                Text(law.title, style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.9f))
            }
        }
        Box(
            Modifier.align(Alignment.BottomEnd).size(34.dp).clip(CircleShape).background(Color.White),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = c2, modifier = Modifier.size(22.dp))
        }
    }
}

// ───────────────────────── شاشة الاختبار ─────────────────────────

@Composable
fun QuizScreen(nav: NavHostController, lawId: String) {
    val app = rememberApp()
    val vm: QuizViewModel = viewModel(key = "quiz-$lawId", factory = QuizViewModel.factory(app, lawId))

    Column(Modifier.fillMaxSize()) {
        AppTopBar(if (vm.lawTitle.isNotEmpty()) vm.lawTitle else "الاختبار", onBack = { nav.popBackStack() })
        when {
            vm.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            vm.questions.isEmpty() -> EmptyState("لا توجد أسئلة لهذا القانون بعد.", icon = Icons.Filled.School)
            vm.finished -> QuizResult(nav, vm)
            else -> QuizQuestionPage(vm)
        }
    }
}

@Composable
private fun QuizQuestionPage(vm: QuizViewModel) {
    val q = vm.questions[vm.index]
    val sel = vm.picked[vm.index].orEmpty()
    val nn = vm.none[vm.index] == true
    val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge, color = cs.primaryContainer) {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(vm.lawTitle, style = MaterialTheme.typography.labelLarge, color = cs.onPrimaryContainer.copy(alpha = 0.75f))
                            Text("السؤال ${vm.index + 1}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = cs.onPrimaryContainer)
                        }
                        Surface(shape = CircleShape, color = cs.surface) {
                            Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Filled.School, contentDescription = null, tint = cs.primary, modifier = Modifier.size(16.dp))
                                Text("${vm.index + 1} / ${vm.questions.size}", style = MaterialTheme.typography.labelLarge, color = cs.primary)
                            }
                        }
                    }
                    LinearProgressIndicator(
                        progress = { (vm.index + 1f) / vm.questions.size },
                        modifier = Modifier.fillMaxWidth(),
                        color = cs.primary,
                        trackColor = cs.onPrimaryContainer.copy(alpha = 0.15f),
                    )
                }
            }
            FlatCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.FormatQuote, contentDescription = null, tint = MaterialTheme.brand.accent, modifier = Modifier.size(28.dp))
                    Text(
                        q.text,
                        style = MaterialTheme.typography.titleMedium,
                        lineHeight = MaterialTheme.typography.titleMedium.lineHeight * 1.25f,
                    )
                }
            }
            val multi = q.multi
            Text(
                (if (multi) "قد يكون صحيحاً خيار واحد أو أكثر أو كلها أو لا شيء: اختر كل ما يصح. " else "اختر إجابة واحدة، أو اترك السؤال دون جواب. ") +
                    if (vm.mode == 1) "صحيحة +1 • خاطئة −1 • بدون جواب 0" else "صحيحة +1 • خاطئة 0 • بدون جواب 0",
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
            )
            if (vm.questions.size < vm.requested) {
                Text(
                    "ملاحظة: لم يتسنَّ توليد أكثر من ${vm.questions.size} سؤالاً من نص هذا القانون، وقد طلبت ${vm.requested}.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.brand.warning,
                )
            }
            // الخيارات مرقّمة 1، 2، 3…، والأخير ثابت دائماً: «جميع الأجوبة خاطئة»
            q.options.forEachIndexed { i, o ->
                NumberedChoice(i + 1, o.text, checked = o.id in sel) { vm.select(o.id, multi) }
            }
            NumberedChoice(q.options.size + 1, "جميع الأجوبة خاطئة", checked = nn, emphasized = true) { vm.toggleNone() }
        }
        Surface(shadowElevation = 12.dp, color = cs.surface, shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)) {
            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = { vm.index-- },
                    enabled = vm.index > 0,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(50),
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.size(8.dp))
                    Text("السابق")
                }
                val last = vm.index == vm.questions.lastIndex
                Button(
                    onClick = { if (last) vm.finished = true else vm.index++ },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(50),
                ) {
                    Text(if (last) "إنهاء الاختبار" else if (sel.isEmpty() && !nn) "تخطّي" else "التالي")
                    if (!last) {
                        Spacer(Modifier.size(8.dp))
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun NumberedChoice(number: Int, text: String, checked: Boolean, emphasized: Boolean = false, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = if (checked) cs.primaryContainer else cs.surface,
        border = BorderStroke(if (checked) 1.5.dp else 1.dp, if (checked) cs.primary else cs.outlineVariant),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                Modifier.size(32.dp).clip(CircleShape).background(if (checked) cs.primary else cs.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                Text("$number", fontWeight = FontWeight.Bold, color = if (checked) cs.onPrimary else cs.onSurfaceVariant)
            }
            Text(
                text,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (emphasized) FontWeight.SemiBold else FontWeight.Normal,
                color = if (checked) cs.onPrimaryContainer else cs.onSurface,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

// ───────────────────────── النتيجة والمراجعة ─────────────────────────

@Composable
private fun QuizResult(nav: NavHostController, vm: QuizViewModel) {
    val app = rememberApp()
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val cs = MaterialTheme.colorScheme
    val b = MaterialTheme.brand
    val total = vm.questions.size
    val favList by app.repo.favorites.collectAsState(initial = emptyList())

    fun openSource(src: String) {
        scope.launch {
            val key = ArabicText.articleKey(src)
            // بحث مباشر بالمفتاح (مفهرس) بدل تحميل نصوص القانون كلها؛ والمسار القديم احتياطاً.
            val i = app.repo.article(vm.lawId, key)?.ordinal
                ?: app.repo.headsNow(vm.lawId).indexOfFirst { it.number == src || it.numberKey == key }
            if (i >= 0) nav.navigate("reader/${vm.lawId}/$i")
            else Toast.makeText(ctx, "تعذّر العثور على المادة", Toast.LENGTH_SHORT).show()
        }
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            FlatCard(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("نتيجتك", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
                    Text("${vm.score} / $total", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold, color = cs.primary)
                    Text(
                        if (vm.mode == 1) "النظام الكندي: +1 للصحيح، −1 للخاطئ، 0 لما تركته" else "النظام العادي: +1 للصحيح، 0 للخاطئ أو المتروك",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.size(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        Stat("صحيحة", vm.correctCount, b.success)
                        Stat("خاطئة", vm.wrongCount, cs.error)
                        Stat("بدون جواب", vm.blankCount, cs.onSurfaceVariant)
                    }
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = { vm.start() }, modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.large) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.size(8.dp))
                    Text("اختبار جديد")
                }
                OutlinedButton(onClick = { nav.popBackStack() }, modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.large) {
                    Text("قانون آخر")
                }
            }
        }
        item { SectionTitle("مراجعة الإجابات") }
        items(total) { i ->
            val q = vm.questions[i]
            val out = vm.outcome(i)
            val sel = vm.picked[i].orEmpty()
            val saidNone = vm.none[i] == true
            FlatCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val (icon, tint, label) = when (out) {
                            Outcome.CORRECT -> Triple(Icons.Filled.CheckCircle, b.success, "إجابة صحيحة")
                            Outcome.WRONG -> Triple(Icons.Filled.Cancel, cs.error, "إجابة خاطئة")
                            Outcome.BLANK -> Triple(Icons.Filled.RemoveCircleOutline, cs.onSurfaceVariant, "بدون جواب")
                        }
                        Icon(icon, contentDescription = null, tint = tint)
                        Text("${i + 1}. $label", fontWeight = FontWeight.Bold, color = tint, modifier = Modifier.weight(1f))
                        val qKey = FavKeys.question(q.id)
                        val isFavQ = favList.any { it.lawId == vm.lawId && it.numberKey == qKey }
                        IconButton(onClick = {
                            scope.launch {
                                if (!isFavQ) app.settings.addFavQuestion(QuizSerializer.toJson(q))
                                app.repo.toggleFavorite(vm.lawId, qKey)
                                if (isFavQ) app.settings.removeFavQuestion(q.id)
                            }
                        }) {
                            Icon(
                                if (isFavQ) Icons.Filled.Star else Icons.Filled.StarBorder,
                                contentDescription = if (isFavQ) "إزالة السؤال من المفضلة" else "حفظ السؤال في المفضلة",
                                tint = if (isFavQ) Color(0xFFFFC107) else cs.onSurfaceVariant,
                            )
                        }
                    }
                    Text(q.text, style = MaterialTheme.typography.titleSmall)
                    q.options.forEach { o ->
                        val isCorrect = o.id in q.correct
                        val chosen = o.id in sel
                        val tint = when {
                            isCorrect -> b.success
                            chosen -> cs.error
                            else -> cs.onSurfaceVariant
                        }
                        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(
                                if (isCorrect) Icons.Filled.CheckCircle else if (chosen) Icons.Filled.Cancel else Icons.Filled.RemoveCircleOutline,
                                contentDescription = if (isCorrect) "صحيح" else if (chosen) "اخترته وهو خاطئ" else "خاطئ",
                                tint = tint,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                o.text + if (chosen) "  (اختيارك)" else "",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isCorrect || chosen) tint else cs.onSurface,
                                fontWeight = if (isCorrect) FontWeight.SemiBold else FontWeight.Normal,
                            )
                        }
                    }
                    if (q.correct.isEmpty()) {
                        Text(
                            if (saidNone) "الصواب: جميع الأجوبة خاطئة (اخترته)" else "الصواب: جميع الأجوبة خاطئة",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = b.success,
                        )
                    }
                    if (q.sources.isNotEmpty()) {
                        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.MenuBook, contentDescription = null, tint = cs.primary, modifier = Modifier.size(20.dp))
                            Text(
                                "السند القانوني: " + q.sources.joinToString("، ") { articleTitle(vm.lawLabel, it) } + " من " + vm.lawTitle,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = cs.primary,
                            )
                        }
                    }
                    if (q.explanation.isNotBlank()) {
                        Surface(shape = MaterialTheme.shapes.medium, color = cs.surfaceVariant) {
                            Text(q.explanation, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.fillMaxWidth().padding(12.dp))
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        q.sources.forEach { src ->
                            TextButton(onClick = { openSource(src) }) {
                                Icon(Icons.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.size(6.dp))
                                Text("فتح المادة $src")
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.size(12.dp)) }
    }
}

@Composable
private fun Stat(label: String, value: Int, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("$value", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = color)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
