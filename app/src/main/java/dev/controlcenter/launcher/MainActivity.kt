package dev.controlcenter.launcher

import android.app.role.RoleManager
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.controlcenter.launcher.home.HomeScreen
import dev.controlcenter.launcher.home.HomeViewModel
import dev.controlcenter.launcher.ui.theme.ControlCenterTheme

class MainActivity : ComponentActivity() {

    private val viewModel: HomeViewModel by viewModels()
    private val roleManager by lazy { getSystemService(RoleManager::class.java) }
    private var isDefaultHome by mutableStateOf(true)
    private var roleRequestedAt = 0L

    private val requestHomeRole = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        refreshDefaultHome()
        // After repeated denials the role dialog is no longer shown and the result comes back
        // at once. Only then open the system setting; a normal Cancel just stays here.
        val answeredInstantly = SystemClock.elapsedRealtime() - roleRequestedAt < DIALOG_NOT_SHOWN_MS
        if (!isDefaultHome && answeredInstantly) startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Always light bar icons over the wallpaper, no scrim.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            ControlCenterTheme {
                HomeScreen(
                    viewModel = viewModel,
                    isDefaultHome = isDefaultHome,
                    onSetDefaultHome = ::requestDefaultHome,
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshDefaultHome()
        // Cheap and conflated; also catches HOME role changes, which decide Private Space visibility.
        viewModel.refreshApps()
        viewModel.refreshWeather()
    }

    /** Home pressed while the launcher is already open: go back to favorites. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) {
            viewModel.reset()
        }
    }

    private fun requestDefaultHome() {
        roleRequestedAt = SystemClock.elapsedRealtime()
        requestHomeRole.launch(roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME))
    }

    private fun refreshDefaultHome() {
        isDefaultHome = !roleManager.isRoleAvailable(RoleManager.ROLE_HOME) || roleManager.isRoleHeld(RoleManager.ROLE_HOME)
    }

    private companion object {
        const val DIALOG_NOT_SHOWN_MS = 500L
    }
}
