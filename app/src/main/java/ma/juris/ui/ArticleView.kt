package ma.juris.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Balance
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ma.juris.core.ArticleCounter
import ma.juris.data.ArticleEntity
import ma.juris.data.LawEntity

/** عنوان المادة: «المادة 12»؛ أما الأقسام غير الرقمية (مثل «تصدير» في الدستور) فتُعرض باسمها فقط. */
fun articleTitle(label: String, number: String): String =
    if (number.firstOrNull()?.isDigit() == true) "$label $number" else number

/** شارة موحّدة لرقم المادة تُستعمل في القراءة والبحث والمفضلة وقائمة المواد. */
@Composable
fun ArticleBadge(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onPrimaryContainer,
        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        modifier = modifier
            .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 4.dp),
    )
}

private enum class BlockKind { PARA, LEAD, ITEM, SUB }

private class Block(val kind: BlockKind, val marker: String, val text: String)

private val itemRe = Regex("^\\s*([0-9٠-٩]{1,3})\\s*[-–.)ـ]\\s*(.+)$")
private val subRe = Regex("^\\s*([أ-ي])\\s*[-–.)ـ]\\s+(.+)$")
private val parenRe = Regex("^\\s*\\(\\s*([0-9٠-٩أ-ي]{1,3})\\s*\\)\\s*(.+)$")
private val bulletRe = Regex("^\\s*[-•*]\\s+(.+)$")

/** يحوّل نص المادة إلى فقرات وبنود مرقّمة وبنود فرعية ليسهل مسح الفقرات بالعين. */
private fun parseBlocks(text: String): List<Block> =
    text.replace("\r", "").split('\n').map { it.trim() }.filter { it.isNotEmpty() }.map { line ->
        val item = itemRe.find(line)
        val sub = subRe.find(line)
        val paren = parenRe.find(line)
        val bullet = bulletRe.find(line)
        when {
            item != null -> Block(BlockKind.ITEM, item.groupValues[1], item.groupValues[2])
            paren != null -> Block(BlockKind.ITEM, paren.groupValues[1], paren.groupValues[2])
            sub != null -> Block(BlockKind.SUB, sub.groupValues[1], sub.groupValues[2])
            bullet != null -> Block(BlockKind.SUB, "•", bullet.groupValues[1])
            line.endsWith(":") -> Block(BlockKind.LEAD, "", line)
            else -> Block(BlockKind.PARA, "", line)
        }
    }

/** نص المادة بتنسيق مقروء: فقرات متباعدة، وبنود مرقّمة بعلامة ملوّنة وإزاحة معلّقة. */
@Composable
fun ArticleBody(text: String, fontScale: Float, lineSpacing: Float, family: FontFamily, modifier: Modifier = Modifier) {
    val blocks = remember(text) { parseBlocks(text) }
    val size = 18f * fontScale
    val lh = (size * lineSpacing).sp
    val cs = MaterialTheme.colorScheme
    Column(modifier, verticalArrangement = Arrangement.spacedBy((size * 0.6f).dp)) {
        blocks.forEach { b ->
            when (b.kind) {
                BlockKind.PARA -> Text(b.text, fontSize = size.sp, lineHeight = lh, fontFamily = family, color = cs.onSurface)
                BlockKind.LEAD -> Text(b.text, fontSize = size.sp, lineHeight = lh, fontFamily = family, fontWeight = FontWeight.SemiBold, color = cs.onSurface)
                BlockKind.ITEM, BlockKind.SUB -> Row(
                    Modifier.padding(start = if (b.kind == BlockKind.SUB) 22.dp else 0.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Text(
                        b.marker,
                        fontSize = size.sp,
                        lineHeight = lh,
                        fontWeight = FontWeight.Bold,
                        color = cs.primary,
                        modifier = Modifier.widthIn(min = 26.dp),
                    )
                    Text(b.text, fontSize = size.sp, lineHeight = lh, fontFamily = family, color = cs.onSurface, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

/** ترويسة المادة: اسم القانون ورقم المادة بخط كبير مع أيقونة الميزان، وشارة موضع المادة «4 / 589». */
@Composable
fun ArticleHeader(law: LawEntity, a: ArticleEntity, index: Int, total: Int, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    Surface(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge, color = cs.primaryContainer) {
        Box {
            Icon(
                Icons.Filled.Balance,
                contentDescription = null,
                tint = cs.onPrimaryContainer.copy(alpha = 0.10f),
                modifier = Modifier.align(Alignment.CenterStart).padding(start = 12.dp).size(96.dp),
            )
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(law.title, style = MaterialTheme.typography.labelLarge, color = cs.onPrimaryContainer.copy(alpha = 0.75f))
                Text(
                    articleTitle(law.articleLabel, a.number),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = cs.onPrimaryContainer,
                )
                Surface(shape = CircleShape, color = cs.surface) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.Description, contentDescription = null, tint = cs.primary, modifier = Modifier.size(16.dp))
                        val base = ArticleCounter.baseNumber(a.number)
                        Text(
                            if (base != null) "$base / $total" else "$total ${if (law.articleLabel == "الفصل") "فصل" else "مادة"}",
                            style = MaterialTheme.typography.labelLarge,
                            color = cs.primary,
                        )
                    }
                }
            }
        }
    }
}

/** سطر المصدر، هادئ ومنفصل عن النص. */
@Composable
fun SourceNote(law: LawEntity, modifier: Modifier = Modifier) {
    val parts = listOf(
        if (law.source.isNotBlank()) "المصدر: ${law.source}" else "",
    ).filter { it.isNotEmpty() }
    if (parts.isEmpty()) return
    Row(modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
        Icon(Icons.Filled.Info, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
        Text(parts.joinToString(" — "), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
