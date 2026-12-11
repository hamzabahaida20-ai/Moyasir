@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package ma.juris.ui

import android.Manifest
import android.app.TimePickerDialog
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ManageSearch
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import kotlinx.coroutines.launch
import ma.juris.data.LawEntity
import ma.juris.data.PackException
import ma.juris.data.SettingsStore
import ma.juris.ui.theme.AccentNames
import ma.juris.work.UpdateChecks
import ma.juris.ui.theme.AccentPreview

@Composable
fun SettingsScreen(nav: NavHostController) {
    val app = rememberApp()
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val s by app.settings.flow.collectAsState(initial = SettingsStore.Settings())
    val laws by app.repo.laws.collectAsState(initial = emptyList())
    var urlField by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var confirmReset by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<PendingImport?>(null) }
    var deleting by remember { mutableStateOf<LawEntity?>(null) }
    var showLaws by remember { mutableStateOf(false) }
    LaunchedEffect(s.updateUrl) { if (urlField.isEmpty()) urlField = s.updateUrl }

    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) Toast.makeText(ctx, "لن تظهر الإشعارات دون السماح بها من إعدادات النظام", Toast.LENGTH_LONG).show()
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                try {
                    val json = ctx.contentResolver.openInputStream(uri)!!.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    val peek = app.importer.peek(json)
                    val existing = app.repo.law(peek.lawId)?.takeIf { it.articleCount > 0 }
                    pending = PendingImport(json, peek.title, peek.articles, existing)
                } catch (e: Exception) {
                    status = "تعذّر قراءة الملف: ${e.message}"
                }
            }
        }
    }

    val versionName = remember {
        try {
            ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: ""
        } catch (e: Exception) {
            ""
        }
    }

    Column(Modifier.fillMaxSize()) {
        ScreenHero("الإعدادات", "خصّص التطبيق كما يناسبك", Icons.Filled.Settings, iconSize = 56)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // ───────── المظهر ─────────
            SettingsGroup("المظهر", Icons.Filled.Palette) {
                Text("الوضع", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "حسب النظام", 1 to "فاتح", 2 to "ليلي").forEach { (v, label) ->
                        FilterChip(selected = s.themeMode == v, onClick = { scope.launch { app.settings.setTheme(v) } }, label = { Text(label) })
                    }
                }
                Text("لوحة الألوان", style = MaterialTheme.typography.labelLarge)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AccentNames.forEachIndexed { i, name ->
                        AccentOption(
                            name = name,
                            primary = AccentPreview[i].first,
                            secondary = AccentPreview[i].second,
                            selected = s.accent == i,
                            modifier = Modifier.weight(1f),
                        ) { scope.launch { app.settings.setAccent(i) } }
                    }
                }
            }

            // ───────── القراءة ─────────
            SettingsGroup("القراءة", Icons.Filled.TextFields) {
                ReadingPreview(s.fontScale, s.lineSpacing, remember(s.readerFont) { ReaderFonts.resolve(ctx, s.readerFont) }, s.warmMode, s.warmStrength)
                SliderRow("حجم الخط", "${(s.fontScale * 100).toInt()}%", s.fontScale, 0.8f..1.8f) {
                    scope.launch { app.settings.setFontScale(it) }
                }
                SliderRow("المسافة بين الأسطر", String.format("%.1f", s.lineSpacing), s.lineSpacing, 1.4f..2.4f) {
                    scope.launch { app.settings.setLineSpacing(it) }
                }
                Text("نوع الخط", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ReaderFonts.available(ctx).forEach { f ->
                        FilterChip(
                            selected = s.readerFont == f.key,
                            onClick = { scope.launch { app.settings.setReaderFont(f.key) } },
                            label = { Text(f.label, fontFamily = ReaderFonts.resolve(ctx, f.key)) },
                        )
                    }
                }
                SwitchRow("إبقاء الشاشة مضاءة أثناء القراءة", "لا ينطفئ الهاتف وأنت تقرأ مادة", s.keepScreenOn) {
                    scope.launch { app.settings.setKeepScreenOn(it) }
                }
                Text("القراءة الدافئة (تخفيف الضوء الأزرق)", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "إيقاف", 1 to "في الوضع الليلي", 2 to "دائماً").forEach { (v, label) ->
                        FilterChip(selected = s.warmMode == v, onClick = { scope.launch { app.settings.setWarmMode(v) } }, label = { Text(label) })
                    }
                }
                if (s.warmMode != 0) {
                    SliderRow("شدة الدفء", "${(s.warmStrength * 100).toInt()}%", s.warmStrength, 0.1f..1f) {
                        scope.launch { app.settings.setWarmStrength(it) }
                    }
                }
            }

            // ───────── البحث ─────────
            SettingsGroup("البحث القانوني", Icons.Filled.ManageSearch) {
                Text("نوع البحث عند فتح التطبيق", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "كلمات وعبارات", 1 to "رقم المادة").forEach { (v, label) ->
                        FilterChip(selected = s.searchMode == v, onClick = { scope.launch { app.settings.setSearchMode(v) } }, label = { Text(label) })
                    }
                }
                SwitchRow("حفظ عمليات البحث الأخيرة", "تظهر في الرئيسية لإعادة البحث بنقرة", s.historyEnabled) {
                    scope.launch { app.settings.setHistoryEnabled(it) }
                }
                if (s.history.isNotEmpty()) {
                    OutlinedButton(onClick = { scope.launch { app.settings.clearHistory() } }, modifier = Modifier.fillMaxWidth()) {
                        Text("مسح سجل البحث (${s.history.size})")
                    }
                }
            }

            // ───────── الأمان ─────────
            SettingsGroup("الأمان", Icons.Filled.Lock) {
                SwitchRow("قفل التطبيق", "يطلب البصمة أو رمز الهاتف عند الفتح وبعد 30 ثانية في الخلفية", s.appLock) { on ->
                    val act = ctx.findFragmentActivity()
                    if (!on) {
                        scope.launch { app.settings.setAppLock(false) }
                    } else if (act == null || !AppLock.available(ctx)) {
                        Toast.makeText(ctx, "فعّل قفل الشاشة أو البصمة في إعدادات الهاتف أولاً", Toast.LENGTH_LONG).show()
                    } else {
                        // نتحقق مرة واحدة قبل التفعيل حتى لا يُقفل المستخدم خارج تطبيقه.
                        AppLock.prompt(act, "تفعيل قفل التطبيق", onSuccess = {
                            app.unlocked = true
                            scope.launch { app.settings.setAppLock(true) }
                        })
                    }
                }
            }

            // ───────── بياناتي ─────────
            SettingsGroup("بياناتي", Icons.Filled.PrivacyTip) {
                Text(
                    "المفضلة محفوظة على هاتفك فقط، ولا تتأثر بتحديث النصوص.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(
                    onClick = { scope.launch { app.settings.clearLastRead(); status = null; Toast.makeText(ctx, "تم مسح موضع القراءة", Toast.LENGTH_SHORT).show() } },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("مسح موضع «تابع القراءة»") }
                OutlinedButton(
                    onClick = { scope.launch { app.quizHistory.clear(); Toast.makeText(ctx, "تم مسح سجل الأسئلة المطروحة", Toast.LENGTH_SHORT).show() } },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("مسح سجل أسئلة الاختبارات المطروحة") }
                OutlinedButton(onClick = { confirmReset = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("مسح المفضلة", color = MaterialTheme.colorScheme.error)
                }
            }

            // ───────── حول ─────────
            SettingsGroup("حول التطبيق", Icons.Filled.Info) {
                if (versionName.isNotBlank()) Text("الإصدار $versionName", fontWeight = FontWeight.Bold)
                Text(
                    "«الميسر» — تيسير الوصول إلى النصوص القانونية. أداة مساعدة للدراسة والبحث، ولا تغني عن الرجوع إلى النصوص المنشورة في الجريدة الرسمية. " +
                        "لا يحتوي التطبيق على أي نص قانوني افتراضي؛ تُحمَّل النصوص من حزم تستوردها من مصادر رسمية، ويُسجَّل لكل نص مصدره.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(8.dp))
        }
    }

    pending?.let { p ->
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text(if (p.existing != null) "تحديث قانون موجود" else "إضافة قانون جديد") },
            text = {
                Text(
                    if (p.existing != null)
                        "«${p.title}» موجود في التطبيق (${p.existing.articleCount} مادة). سيُستبدل نصه بالنسخة الجديدة (${p.count} مادة). المفضلة تبقى محفوظة."
                    else "سيُضاف «${p.title}» (${p.count} مادة) إلى القوانين."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val cur = p
                    pending = null
                    busy = true
                    scope.launch {
                        status = try {
                            val r = app.importer.importJson(cur.json)
                            app.settings.removeDeletedLaw(r.lawId)
                            (if (cur.existing != null) "تم تحديث «${r.title}»: " else "تمت إضافة «${r.title}»: ") + "${r.articles} مادة."
                        } catch (e: Exception) {
                            "تعذّر الاستيراد: ${e.message}"
                        }
                        busy = false
                    }
                }) { Text(if (p.existing != null) "تحديث" else "إضافة") }
            },
            dismissButton = { TextButton(onClick = { pending = null }) { Text("إلغاء") } },
        )
    }

    deleting?.let { l ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("حذف «${l.title}»؟") },
            text = { Text("سيُحذف نص القانون من التطبيق. لا يمكن التراجع إلا بإعادة إضافته من ملف الحزمة. المفضلة لا تُحذف.") },
            confirmButton = {
                TextButton(onClick = {
                    deleting = null
                    scope.launch {
                        app.repo.clearLaw(l.id)
                        app.settings.addDeletedLaw(l.id)
                        Toast.makeText(ctx, "تم حذف «${l.title}»", Toast.LENGTH_SHORT).show()
                    }
                }) { Text("حذف", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("إلغاء") } },
        )
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("مسح بياناتك؟") },
            text = { Text("ستُحذف كل المواد المحفوظة في المفضلة. لا يمكن التراجع عن هذا الإجراء.") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { app.repo.clearUserData() }
                    confirmReset = false
                    Toast.makeText(ctx, "تم المسح", Toast.LENGTH_SHORT).show()
                }) { Text("مسح", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("إلغاء") } },
        )
    }
}

// ───────────────────────── مكوّنات الإعدادات ─────────────────────────

@Composable
private fun SettingsGroup(title: String, icon: ImageVector, content: @Composable () -> Unit) {
    FlatCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                IconBadge(icon, size = 36)
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            content()
        }
    }
}

@Composable
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun SliderRow(title: String, valueLabel: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(valueLabel, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        }
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}

@Composable
private fun AccentOption(
    name: String,
    primary: androidx.compose.ui.graphics.Color,
    secondary: androidx.compose.ui.graphics.Color,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    FlatCard(
        modifier = modifier,
        onClick = onClick,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Box(Modifier.size(40.dp).clip(CircleShape).background(primary))
                Box(Modifier.size(14.dp).clip(CircleShape).background(secondary))
            }
            Text(
                name,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                color = if (selected) cs.primary else cs.onSurfaceVariant,
            )
            if (selected) Icon(Icons.Filled.Check, contentDescription = "محدد", tint = cs.primary, modifier = Modifier.size(16.dp))
            else Spacer(Modifier.size(16.dp))
        }
    }
}

/** معاينة مباشرة لتأثير حجم الخط والمسافة والنوع. النص مجرّد مثال وليس نصاً قانونياً. */
@Composable
private fun ReadingPreview(fontScale: Float, lineSpacing: Float, family: FontFamily, warmMode: Int, warmStrength: Float) {
    val size = 18f * fontScale
    Box(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .warmFilter(warmMode, warmStrength)
            .padding(14.dp),
    ) {
        Text(
            "هكذا سيظهر نص المادة أثناء القراءة؛ اضبط الحجم والمسافة حتى تجد ما يريح عينيك.",
            fontSize = size.sp,
            lineHeight = (size * lineSpacing).sp,
            fontFamily = family,
        )
    }
}

private class PendingImport(val json: String, val title: String, val count: Int, val existing: LawEntity?)
