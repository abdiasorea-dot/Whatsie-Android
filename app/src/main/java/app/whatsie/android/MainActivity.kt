package app.whatsie.android

import android.Manifest
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import app.whatsie.android.data.OrientationMode
import app.whatsie.android.data.ThemeMode
import app.whatsie.android.notifications.KeepAliveService
import app.whatsie.android.ui.MainViewModel
import app.whatsie.android.ui.WhatsieRoot
import app.whatsie.android.ui.theme.WhatsieTheme
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Activity única. Hereda de FragmentActivity porque BiometricPrompt lo requiere. */
class MainActivity : FragmentActivity() {
    private val vm: MainViewModel by viewModels()
    private val engine get() = (application as WhatsieApplication).container.webEngine

    private val fileChooser = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        engine.onFileChooserResult(result.resultCode, result.data)
    }
    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        engine.fileChooserLauncher = { intent -> fileChooser.launch(intent) }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    vm.settings.filterNotNull().collect { s ->
                        requestedOrientation = when (s.orientation) {
                            OrientationMode.AUTO -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                            OrientationMode.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                            OrientationMode.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                        }
                        if (s.lockEnabled && s.secureWindow) {
                            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                        } else {
                            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                        }
                        if (Build.VERSION.SDK_INT >= 33 && s.notificationsEnabled && !s.notificationPermissionAsked &&
                            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                        ) {
                            vm.markNotificationPermissionAsked()
                            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                }
                launch {
                    vm.settings.filterNotNull().map { it.keepAliveEnabled }.distinctUntilChanged().collect { on ->
                        if (on) KeepAliveService.start(this@MainActivity) else KeepAliveService.stop(this@MainActivity)
                    }
                }
            }
        }

        setContent {
            val settings by vm.settings.collectAsStateWithLifecycle()
            val dark = when (settings?.themeMode ?: ThemeMode.SYSTEM) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            LaunchedEffect(dark) { engine.setDarkTheme(dark) }
            DisposableEffect(dark) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
                    navigationBarStyle = SystemBarStyle.auto(
                        Color.argb(0xe6, 0xFF, 0xFF, 0xFF),
                        Color.argb(0x80, 0x1b, 0x1b, 0x1b),
                    ) { dark },
                )
                onDispose { }
            }
            WhatsieTheme(darkTheme = dark) { WhatsieRoot(vm) }
        }
    }

    override fun onStart() {
        super.onStart()
        vm.onAppStart()
    }

    override fun onStop() {
        vm.onAppStop()
        super.onStop()
    }

    override fun onDestroy() {
        engine.fileChooserLauncher = null
        super.onDestroy()
    }
}
