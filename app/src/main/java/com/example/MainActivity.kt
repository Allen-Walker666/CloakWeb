package com.example

import android.graphics.Color
import android.os.Bundle
import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.screens.BrowserScreen
import com.example.ui.screens.MaskingLabScreen
import com.example.ui.screens.ProfilePassportSheet
import com.example.ui.screens.ProfilesScreen
import com.example.ui.theme.CloakWebTheme
import com.example.viewmodel.AppDestination
import com.example.viewmodel.CloakViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        runCatching { WebView.setWebContentsDebuggingEnabled(false) }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            CloakWebTheme {
                CloakWebApp()
            }
        }
    }
}

private data class NavItemSpec(
    val destination: AppDestination,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@Composable
private fun CloakWebApp(
    viewModel: CloakViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val blockedUrlText = stringResource(R.string.browser_blocked_scheme)

    LaunchedEffect(state.snackbarMessage) {
        val message = state.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearSnackbar()
    }

    // Back gesture from secondary tabs returns to Profiles hub
    BackHandler(enabled = state.currentDestination != AppDestination.PROFILES) {
        viewModel.selectDestination(AppDestination.PROFILES)
    }

    val navItems = remember {
        listOf(
            NavItemSpec(
                destination = AppDestination.PROFILES,
                labelRes = R.string.nav_profiles,
                selectedIcon = Icons.Rounded.Shield,
                unselectedIcon = Icons.Outlined.Shield,
                testTag = "nav_item_profiles"
            ),
            NavItemSpec(
                destination = AppDestination.BROWSER,
                labelRes = R.string.nav_browser,
                selectedIcon = Icons.Rounded.Language,
                unselectedIcon = Icons.Outlined.Language,
                testTag = "nav_item_browser"
            ),
            NavItemSpec(
                destination = AppDestination.MASKING,
                labelRes = R.string.nav_masking,
                selectedIcon = Icons.Rounded.Tune,
                unselectedIcon = Icons.Outlined.Tune,
                testTag = "nav_item_masking"
            )
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ) {
                        navItems.forEach { item ->
                            val selected = state.currentDestination == item.destination
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectDestination(item.destination) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = stringResource(item.labelRes)
                                    )
                                },
                                label = { Text(stringResource(item.labelRes)) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
                    ) {
                        navItems.forEach { item ->
                            val selected = state.currentDestination == item.destination
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectDestination(item.destination) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = stringResource(item.labelRes)
                                    )
                                },
                                label = { Text(stringResource(item.labelRes)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (state.currentDestination) {
                        AppDestination.PROFILES -> ProfilesScreen(
                            state = state,
                            onSelectCountry = viewModel::selectCountryFilter,
                            onGenerateProfile = { viewModel.generateAndActivateProfile() },
                            onActivateProfile = viewModel::activateProfile,
                            onRegenerateProfile = viewModel::regenerateProfile,
                            onDeleteProfile = viewModel::deleteProfile,
                            onOpenBrowser = { viewModel.openBrowser(runSelfTest = false) },
                            onRunSelfTest = { viewModel.openBrowser(runSelfTest = true) },
                            onInspectActiveProfile = { viewModel.setShowProfileSheet(true) }
                        )

                        AppDestination.BROWSER -> BrowserScreen(
                            state = state,
                            onAddressBarChange = viewModel::updateAddressBarText,
                            onNavigateInput = viewModel::navigateToInput,
                            onOpenSelfTest = { viewModel.openBrowser(runSelfTest = true) },
                            onReload = viewModel::requestReload,
                            onWipeSession = viewModel::requestSessionWipe,
                            onOpenProfileSheet = { viewModel.setShowProfileSheet(true) },
                            onNavigationStateChange = viewModel::updateBrowserNavigationState,
                            onDocumentStartSupported = viewModel::setDocumentStartSupported,
                            onBlockedUrl = { viewModel.showMessage(blockedUrlText) }
                        )

                        AppDestination.MASKING -> MaskingLabScreen(
                            profile = state.activeProfile,
                            onToggleLayer = viewModel::toggleLayer,
                            onCanvasNoiseChange = viewModel::updateCanvasNoise,
                            onRectsNoiseChange = viewModel::updateRectsNoise,
                            onRerollNoise = viewModel::rerollActiveNoise,
                            onShowMessage = viewModel::showMessage
                        )
                    }
                }
            }
        }
    }

    val activeProfile = state.activeProfile
    if (state.showProfileSheet && activeProfile != null) {
        ProfilePassportSheet(
            profile = activeProfile,
            onDismiss = { viewModel.setShowProfileSheet(false) },
            onRegenerate = { viewModel.regenerateProfile(activeProfile.id) },
            onOpenLayers = { viewModel.selectDestination(AppDestination.MASKING) }
        )
    }
}
