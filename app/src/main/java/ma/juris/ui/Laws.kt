@file:OptIn(ExperimentalMaterial3Api::class)

package ma.juris.ui

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Star
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Balance
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import kotlinx.coroutines.launch
import ma.juris.core.ArabicText
import ma.juris.data.ArticleHead
import ma.juris.ui.theme.brand

@Composable
fun LawsScreen(nav: NavHostController) {
    val app = rememberApp()
    val laws by app.repo.laws.collectAsState(initial = emptyList())
    var q by remember { mutableStateOf("") }
    val shown = remember(laws, q) {
        if (q.isBlank()) laws else {
            val n = ArabicText.normalize(q)
            laws.filter { ArabicText.normalize(it.title).contains(n) }
        }
    }
    Column(Modifier.fillMaxSize()) {
        ScreenHero("القوانين", "تصفح القوانين المغربية المتوفرة دون إنترنت", Icons.Filled.Balance) {
            HeroSearchField(q, { q = it }, "بحث عن قانون...")
        }
        when {
            laws.isEmpty() -> EmptyState("لا توجد قوانين محمّلة في التطبيق بعد. استورد حزمة نص قانوني من الإعدادات.", icon = Icons.Filled.Gavel) {
                Button(onClick = { nav.navigate("settings") }) { Text("فتح الإعدادات") }
            }
            shown.isEmpty() -> EmptyState("لا يوجد قانون بهذا الاسم.", icon = Icons.Filled.Search)
            else -> LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(shown, key = { it.id }) { law -> LawCard(law, onClick = { nav.navigate("law/${law.id}") }, modifier = Modifier.fillMaxWidth()) }
            }
        }
    }
}

@Composable
fun LawScreen(nav: NavHostController, lawId: String) {
    val app = rememberApp()
    val ctx = LocalContext.current
    val law by app.repo.laws.collectAsState(initial = emptyList())
    val current = law.firstOrNull { it.id == lawId }
    val heads by app.repo.heads(lawId).collectAsState(initial = emptyList<ArticleHead>())
    var goTo by remember { mutableStateOf("") }

    fun jump() {
        val key = ArabicText.articleKey(goTo)
        val h = heads.firstOrNull { it.numberKey == key }
        if (h == null) Toast.makeText(ctx, "لم يتم العثور على هذه المادة في هذا القانون", Toast.LENGTH_SHORT).show()
        else nav.navigate("reader/$lawId/${h.ordinal}")
    }

    Column(Modifier.fillMaxSize()) {
        if (current == null) {
            AppTopBar("القانون", onBack = { nav.popBackStack() })
            return@Column
        }
        ScreenHero(
            title = current.title,
            subtitle = "اختر ${current.articleLabel} الذي تريد مراجعته",
            icon = Icons.Filled.Balance,
            iconTint = MaterialTheme.brand.accent,
            iconSize = 64,
            trailing = {
                val isFav by app.repo.isFavorite(lawId, FavKeys.LAW).collectAsState(initial = false)
                val scopeFav = rememberCoroutineScope()
                IconButton(onClick = { scopeFav.launch { app.repo.toggleFavorite(lawId, FavKeys.LAW) } }) {
                    Icon(
                        if (isFav) Icons.Filled.Star else Icons.Filled.StarBorder,
                        contentDescription = if (isFav) "إزالة القانون من المفضلة" else "إضافة القانون إلى المفضلة",
                        tint = if (isFav) Color(0xFFFFC107) else Color.White,
                    )
                }
            },
        ) {
            if (heads.isNotEmpty()) {
                HeroSearchField(
                    goTo, { goTo = it }, "انتقل إلى ${current.articleLabel} رقم…",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { jump() }),
                )
            }
        }
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (heads.isEmpty()) {
                item {
                    EmptyState("لا توجد مواد محمّلة لهذا القانون بعد. استورد حزمة النص الرسمي من الإعدادات (انظر README).") {
                        Button(onClick = { nav.navigate("settings") }) { Text("فتح الإعدادات") }
                    }
                }
            } else {
                var last = ""
                heads.forEach { h ->
                    if (h.heading.isNotBlank() && h.heading != last) {
                        last = h.heading
                        item(key = "h-${h.id}") {
                            Text(
                                h.heading,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 10.dp, start = 4.dp),
                            )
                        }
                    }
                    item(key = "a-${h.id}") {
                        FlatCard(Modifier.fillMaxWidth(), onClick = { nav.navigate("reader/$lawId/${h.ordinal}") }) {
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                ArticleBadge(articleTitle(current.articleLabel, h.number), Modifier.widthIn(min = 92.dp))
                                Text(
                                    h.preview,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                CircleChevron()
                            }
                        }
                    }
                }
            }
        }
    }
}
