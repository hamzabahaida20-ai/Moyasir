package ma.juris

import android.content.Intent
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.fragment.app.FragmentActivity
import ma.juris.data.SettingsStore
import ma.juris.ui.AppRoot
import ma.juris.ui.LockScreen
import ma.juris.ui.theme.JurisTheme

class MainActivity : FragmentActivity() {
    private val pendingRoute = mutableStateOf<String?>(null)
    private val juris: JurisApp get() = application as JurisApp

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // الترويسة داكنة دائماً، لذا تبقى أيقونات شريط الحالة فاتحة في الوضعين.
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        pendingRoute.value = intent?.getStringExtra("route")
        setContent {
            // null = الإعدادات لم تُقرأ بعد: لا نعرض المحتوى قبل معرفة هل القفل مفعّل.
            val loaded by juris.settings.flow.collectAsState(initial = null)
            val s: SettingsStore.Settings? = loaded
            JurisTheme(themeMode = s?.themeMode ?: 0, accent = s?.accent ?: 3) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        when {
                            s == null -> Unit
                            s.appLock && !juris.unlocked -> LockScreen(onUnlocked = { juris.unlocked = true })
                            else -> AppRoot(pendingRoute = pendingRoute.value, onRouteConsumed = { pendingRoute.value = null })
                        }
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        // بعد 30 ثانية في الخلفية يُقفل التطبيق من جديد (تدوير الشاشة لا يُقفله).
        val last = juris.lastStopAt
        if (juris.unlocked && last > 0 && System.currentTimeMillis() - last > LOCK_AFTER_MS) juris.unlocked = false
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) juris.lastStopAt = System.currentTimeMillis()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingRoute.value = intent.getStringExtra("route")
    }

    private companion object {
        const val LOCK_AFTER_MS = 30_000L
    }
}
