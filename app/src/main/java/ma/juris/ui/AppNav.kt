@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package ma.juris.ui

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Balance
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.Surface
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument

private data class TopDest(val route: String, val label: String, val icon: ImageVector)

/** أربعة تبويبات فقط: الرئيسية (فيها البحث القانوني)، القوانين، مكتبتي، الإعدادات. */
private val TOPS = listOf(
    TopDest("home", "الرئيسية", Icons.Filled.Home),
    TopDest("laws", "القوانين", Icons.Filled.Balance),
    TopDest("quizzes", "الاختبارات", Icons.Filled.School),
    TopDest("library", "المفضلة", Icons.Filled.Star),
    TopDest("settings", "المزيد", Icons.Filled.Menu),
)

@Composable
fun AppRoot(pendingRoute: String?, onRouteConsumed: () -> Unit) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val base = entry?.destination?.route?.substringBefore('?')?.substringBefore('/')
    val showBar = base in TOPS.map { it.route } || base == "law"
    val selected = if (base == "law") "laws" else base

    LaunchedEffect(pendingRoute) {
        if (pendingRoute != null) {
            // مسارات قديمة (اختبارات/بحث منفصل) من إشعارات سابقة تُحوَّل إلى الرئيسية.
            val route = if (pendingRoute in setOf("home", "laws", "quizzes", "library", "settings", "updates")) pendingRoute else "home"
            nav.navigate(route) { launchSingleTop = true }
            onRouteConsumed()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.systemBars.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
        bottomBar = {
            if (showBar) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 16.dp,
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                ) {
                    Row(
                        Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 8.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        TOPS.forEach { d ->
                            BottomItem(d, selected == d.route, Modifier.weight(1f)) {
                                nav.navigate(d.route) {
                                    popUpTo("home") { saveState = false }
                                    launchSingleTop = true
                                }
                            }
                        }
                    }
                }
            }
        },
    ) { inner ->
        NavHost(navController = nav, startDestination = "home", modifier = Modifier.padding(inner)) {
            composable("home") { HomeScreen(nav) }
            composable("laws") { LawsScreen(nav) }
            composable(
                "law/{lawId}",
                arguments = listOf(navArgument("lawId") { type = NavType.StringType }),
            ) { e -> LawScreen(nav, e.arguments?.getString("lawId") ?: "") }
            composable(
                "reader/{lawId}/{ordinal}",
                arguments = listOf(
                    navArgument("lawId") { type = NavType.StringType },
                    navArgument("ordinal") { type = NavType.IntType },
                ),
            ) { e -> ReaderScreen(nav, e.arguments?.getString("lawId") ?: "", e.arguments?.getInt("ordinal") ?: 0) }
            composable("quizzes") { QuizzesScreen(nav) }
            composable(
                "quiz/{lawId}",
                arguments = listOf(navArgument("lawId") { type = NavType.StringType }),
            ) { e -> QuizScreen(nav, e.arguments?.getString("lawId") ?: "") }
            composable("library") { LibraryScreen(nav) }
            composable("updates") { UpdatesScreen(nav) }
            composable("settings") { SettingsScreen(nav) }
        }
    }
}

/** عنصر الشريط السفلي: أيقونة مملوءة ونص؛ المحدد بخلفية بنفسجية فاتحة وخط سميك أسفله. */
@Composable
private fun BottomItem(d: TopDest, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val tint = if (selected) cs.primary else cs.primary.copy(alpha = 0.65f)
    Box(modifier.padding(horizontal = 2.dp), contentAlignment = Alignment.BottomCenter) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(if (selected) cs.primaryContainer else Color.Transparent)
                .clickable(onClick = onClick)
                .padding(top = 8.dp, bottom = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Icon(d.icon, contentDescription = d.label, tint = tint, modifier = Modifier.size(26.dp))
            Text(d.label, style = MaterialTheme.typography.labelSmall, fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold, color = tint, maxLines = 1)
        }
        if (selected) {
            Box(Modifier.width(36.dp).height(4.dp).clip(RoundedCornerShape(50)).background(cs.primary))
        }
    }
}
