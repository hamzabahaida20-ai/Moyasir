@file:OptIn(ExperimentalMaterial3Api::class)

package ma.juris.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import kotlinx.coroutines.launch
import ma.juris.data.SettingsStore

/**
 * «القانون والمستجدات»: يعرض ما يرد في ملف التحديث الذي يحدده المستخدم (مصدر، تاريخ، وصف الحالة).
 * التطبيق لا يختلق مستجدات ولا يولّدها بالذكاء الاصطناعي؛ المحتوى كله يأتي من الملف مع رابط مصدره.
 */
@Composable
fun UpdatesScreen(nav: NavHostController) {
    val app = rememberApp()
    val list by app.repo.updates.collectAsState(initial = emptyList())
    val settings by app.settings.flow.collectAsState(initial = SettingsStore.Settings())
    val laws by app.repo.laws.collectAsState(initial = emptyList())
    val uri = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize()) {
        AppTopBar(
            "القانون والمستجدات",
            onBack = { nav.popBackStack() },
            actions = {
                IconButton(enabled = !busy && settings.updateUrl.isNotBlank(), onClick = {
                    busy = true
                    scope.launch {
                        val r = app.updater.run(settings.updateUrl)
                        message = "حُدّثت ${r.packsUpdated} حزمة، و${r.updatesLoaded} مستجداً" + if (r.errors.isNotEmpty()) " — أخطاء: " + r.errors.joinToString("؛ ") else ""
                        busy = false
                    }
                }) { Icon(Icons.Filled.Refresh, contentDescription = "تحديث") }
            },
        )
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (message != null) item { Text(message ?: "", color = MaterialTheme.colorScheme.primary) }
            if (list.isEmpty()) {
                item {
                    EmptyState(
                        if (settings.updateUrl.isBlank()) "لا توجد مستجدات. أضف رابط ملف التحديث (HTTPS) من الإعدادات ثم اضغط تحديث."
                        else "لا توجد مستجدات محمّلة. اضغط زر التحديث أعلاه عند الاتصال بالإنترنت.",
                    ) { Button(onClick = { nav.navigate("settings") }) { Text("الإعدادات") } }
                }
            }
            items(list, key = { it.id }) { u ->
                FlatCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (u.status.isNotBlank()) Text(u.status, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        Text(u.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        if (u.summary.isNotBlank()) Text(u.summary)
                        val lawTitle = laws.firstOrNull { it.id == u.lawId }?.title
                        if (lawTitle != null) Text("القانون المعني: $lawTitle", style = MaterialTheme.typography.labelMedium)
                        Text(
                            listOf(u.sourceName, u.date).filter { it.isNotBlank() }.joinToString(" — ").ifEmpty { "المصدر غير محدد" },
                            style = MaterialTheme.typography.labelMedium,
                        )
                        if (u.sourceUrl.startsWith("https://")) TextButton(onClick = { uri.openUri(u.sourceUrl) }) { Text("فتح المصدر") }
                    }
                }
            }
        }
    }
}
