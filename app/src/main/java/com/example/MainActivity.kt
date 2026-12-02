package com.example

import android.app.PendingIntent
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.CrashReporter
import com.example.data.GeckoEngineManager
import com.example.ui.screens.AppLockScreen
import com.example.ui.screens.BrowserScreen
import com.example.ui.screens.HistorySheet
import com.example.ui.screens.ProfilePassportSheet
import com.example.ui.screens.ProfilesScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TabSwitcherSheet
import com.example.ui.screens.WallpaperGalleryScreen
import com.example.ui.theme.CloakWebTheme
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.isCloakDarkTheme
import com.example.viewmodel.CloakUiState
import com.example.viewmodel.CloakViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import java.io.File

const val ROUTE_BROWSER = "browser"
const val ROUTE_PROFILES = "profiles"
const val ROUTE_SETTINGS = "settings"
const val ROUTE_WALLPAPER_GALLERY = "wallpaper_gallery"

class MainActivity : FragmentActivity() {

    private var activeFileCallback: ((Array<Uri>?) -> Unit)? = null
    private var activeFileAllowMultiple: Boolean = true
    private var pendingGeckoIntentResult: GeckoResult<Intent>? = null
    internal var onExternalActivityStarted: (() -> Unit)? = null

    private val geckoIntentSenderLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { activityResult ->
        val pending = pendingGeckoIntentResult
        pendingGeckoIntentResult = null
        if (pending != null) {
            if (activityResult.resultCode == RESULT_OK) {
                pending.complete(activityResult.data ?: Intent())
            } else {
                pending.completeExceptionally(
                    IllegalStateException("Activity cancelled (code=${activityResult.resultCode})")
                )
            }
        }
    }

    private val geckoActivityDelegate = GeckoRuntime.ActivityDelegate { pendingIntent: PendingIntent ->
        runCatching {
            pendingGeckoIntentResult?.completeExceptionally(
                IllegalStateException("Superseded by a new activity request")
            )
        }
        val result = GeckoResult<Intent>()
        pendingGeckoIntentResult = result
        try {
            onExternalActivityStarted?.invoke()
            val request = IntentSenderRequest.Builder(pendingIntent.intentSender).build()
            geckoIntentSenderLauncher.launch(request)
        } catch (t: Throwable) {
            pendingGeckoIntentResult = null
            result.completeExceptionally(t)
        }
        result
    }

    private val pickImagesLauncher = registerForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(10)
    ) { uris ->
        val callback = activeFileCallback
        val allowMulti = activeFileAllowMultiple
        activeFileCallback = null
        runCatching {
            val selected = when {
                uris.isEmpty() -> null
                allowMulti -> uris.toTypedArray()
                else -> arrayOf(uris.first())
            }
            callback?.invoke(selected)
        }
    }

    private val pickSingleImageLauncher = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val callback = activeFileCallback
        activeFileCallback = null
        runCatching {
            callback?.invoke(uri?.let { arrayOf(it) })
        }
    }

    private val pickAnyFileLauncher = registerForActivityResult(
        ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        val callback = activeFileCallback
        val allowMulti = activeFileAllowMultiple
        activeFileCallback = null
        runCatching {
            val selected = when {
                uris.isEmpty() -> null
                allowMulti -> uris.toTypedArray()
                else -> arrayOf(uris.first())
            }
            callback?.invoke(selected)
        }
    }

    private var wallpaperCallback: ((Uri?) -> Unit)? = null

    private val pickWallpaperLauncher = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val cb = wallpaperCallback
        wallpaperCallback = null
        cb?.invoke(uri)
    }

    fun openWallpaperPicker(onPicked: (Uri?) -> Unit) {
        wallpaperCallback = onPicked
        runCatching {
            pickWallpaperLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }.onFailure {
            wallpaperCallback = null
            onPicked(null)
        }
    }

    fun openWebFileChooser(
        acceptTypes: Array<String>?,
        allowMultiple: Boolean = true,
        onResult: (Array<Uri>?) -> Unit
    ) {
        runCatching { activeFileCallback?.invoke(null) }
        activeFileCallback = onResult
        activeFileAllowMultiple = allowMultiple

        val cleanedTypes = acceptTypes
            ?.flatMap { it.split(',') }
            ?.map { it.trim().lowercase() }
            ?.filter { it.isNotEmpty() }
            .orEmpty()

        val useImagePicker = cleanedTypes.isNotEmpty() &&
            cleanedTypes.all { it.startsWith("image/") || it == "image/*" }

        try {
            if (useImagePicker) {
                if (allowMultiple) {
                    pickImagesLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                } else {
                    pickSingleImageLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                }
            } else {
                pickAnyFileLauncher.launch("*/*")
            }
        } catch (e: Exception) {
            if (useImagePicker) {
                try {
                    pickAnyFileLauncher.launch("*/*")
                    return
                } catch (fallbackEx: Exception) {
                    runCatching { activeFileCallback?.invoke(null) }
                    activeFileCallback = null
                    Toast.makeText(
                        this,
                        "Ошибка пикера: ${fallbackEx.javaClass.simpleName}: ${fallbackEx.message}",
                        Toast.LENGTH_LONG
                    ).show()
                    return
                }
            }
            runCatching { activeFileCallback?.invoke(null) }
            activeFileCallback = null
            Toast.makeText(
                this,
                "Ошибка пикера: ${e.javaClass.simpleName}: ${e.message}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashReporter.install(applicationContext)
        GeckoEngineManager.setActivityDelegate(geckoActivityDelegate)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            CloakWebRoot(
                onDarkModeChanged = { isDark ->
                    val barStyle = if (isDark) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    }
                    enableEdgeToEdge(
                        statusBarStyle = barStyle,
                        navigationBarStyle = barStyle
                    )
                },
                onFullscreenSystemBars = { fullscreen ->
                    val controller = WindowCompat.getInsetsController(window, window.decorView)
                    if (fullscreen) {
                        controller.systemBarsBehavior =
                            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                        controller.hide(WindowInsetsCompat.Type.systemBars())
                    } else {
                        controller.show(WindowInsetsCompat.Type.systemBars())
                    }
                },
                onSecureFlagChanged = { hideInRecents ->
                    if (hideInRecents) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    }
                }
            )
        }
    }

    override fun onDestroy() {
        GeckoEngineManager.setActivityDelegate(null)
        runCatching {
            pendingGeckoIntentResult?.completeExceptionally(
                IllegalStateException("Activity destroyed")
            )
        }
        pendingGeckoIntentResult = null
        onExternalActivityStarted = null
        runCatching { activeFileCallback?.invoke(null) }
        activeFileCallback = null
        wallpaperCallback = null
        super.onDestroy()
    }
}

private data class NavItemSpec(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private fun NavHostController.navigateTopLevel(route: String) {
    runCatching {
        val current = currentDestination?.route
        if (current == route) return
        if (current == ROUTE_WALLPAPER_GALLERY && route == ROUTE_SETTINGS) {
            popBackStack()
            return
        }
        val startId = graph.findStartDestination().id
        navigate(route) {
            popUpTo(startId) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }
}

@Composable
private fun CloakWebRoot(
    onDarkModeChanged: (Boolean) -> Unit,
    onFullscreenSystemBars: (Boolean) -> Unit,
    onSecureFlagChanged: (Boolean) -> Unit,
    viewModel: CloakViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val isDark = isCloakDarkTheme(state.settings.themeMode)
    val lifecycleOwner = LocalLifecycleOwner.current

    // Prevents background auto-lock from triggering when opening in-app pickers, Share, SAF, or external links
    val suppressNextAutoLock = remember { mutableStateOf(false) }

    LaunchedEffect(isDark) {
        onDarkModeChanged(isDark)
    }

    LaunchedEffect(state.settings.hideInRecents) {
        onSecureFlagChanged(state.settings.hideInRecents)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    if (suppressNextAutoLock.value) {
                        suppressNextAutoLock.value = false
                    } else {
                        viewModel.lockAppIfEnabled()
                    }
                }

                Lifecycle.Event.ON_RESUME -> {
                    suppressNextAutoLock.value = false
                }

                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val context = LocalContext.current
    DisposableEffect(context) {
        val activity = context as? MainActivity
        activity?.onExternalActivityStarted = { suppressNextAutoLock.value = true }
        onDispose {
            if (activity?.onExternalActivityStarted != null) {
                activity.onExternalActivityStarted = null
            }
        }
    }
    var pendingCrashReport by remember { mutableStateOf(CrashReporter.peekLastCrashReport(context)) }
    val crashCopiedText = stringResource(R.string.crash_dialog_copied)

    CloakWebTheme(
        themeMode = state.settings.themeMode,
        accentColor = state.settings.accentColor,
        uiScale = state.settings.uiScale
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            CloakWebApp(
                viewModel = viewModel,
                state = state,
                onFullscreenSystemBars = onFullscreenSystemBars,
                onExternalActivityLaunch = { suppressNextAutoLock.value = true }
            )

            if (state.isAppLocked) {
                AppLockScreen(
                    biometricEnabled = state.settings.appLockBiometricEnabled,
                    onVerifyPin = viewModel::verifyPinAndUnlock,
                    onBiometricSuccess = viewModel::unlockWithBiometric,
                    modifier = Modifier.fillMaxSize()
                )
            }

            val crashReport = pendingCrashReport
            if (crashReport != null) {
                AlertDialog(
                    onDismissRequest = {
                        CrashReporter.clearLastCrashReport(context)
                        pendingCrashReport = null
                    },
                    title = {
                        Text(
                            text = stringResource(R.string.crash_dialog_title),
                            style = MaterialTheme.typography.titleLarge
                        )
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = stringResource(R.string.crash_dialog_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 120.dp, max = 340.dp)
                            ) {
                                SelectionContainer {
                                    Box(
                                        modifier = Modifier
                                            .verticalScroll(rememberScrollState())
                                            .horizontalScroll(rememberScrollState())
                                            .padding(10.dp)
                                    ) {
                                        Text(
                                            text = crashReport,
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontSize = 11.sp,
                                                lineHeight = 15.sp
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                clipboard?.setPrimaryClip(
                                    ClipData.newPlainText("CloakWeb Crash Log", crashReport)
                                )
                                Toast.makeText(context, crashCopiedText, Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.testTag("crash_dialog_copy_button")
                        ) {
                            Text(stringResource(R.string.crash_dialog_copy))
                        }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = {
                                CrashReporter.clearLastCrashReport(context)
                                pendingCrashReport = null
                            },
                            modifier = Modifier.testTag("crash_dialog_close_button")
                        ) {
                            Text(stringResource(R.string.crash_dialog_close))
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun CloakWebApp(
    viewModel: CloakViewModel,
    state: CloakUiState,
    onFullscreenSystemBars: (Boolean) -> Unit,
    onExternalActivityLaunch: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_BROWSER
    val snackbarHostState = remember { SnackbarHostState() }
    val blockedUrlText = stringResource(R.string.browser_blocked_scheme)
    val wallpaperErrorText = stringResource(R.string.settings_wallpaper_error)
    var isFullscreenVideo by remember { mutableStateOf(false) }
    var isBrowserAddressFocused by remember { mutableStateOf(false) }

    LaunchedEffect(currentRoute) {
        if (currentRoute != ROUTE_BROWSER) {
            isBrowserAddressFocused = false
        }
    }

    val isBrowserRoute = currentRoute == ROUTE_BROWSER
    val hideBottomNav = currentRoute == ROUTE_WALLPAPER_GALLERY ||
        (isBrowserRoute && (
            isBrowserAddressFocused ||
                (!state.activeTab.isStartPage && state.settings.hideBottomNavOnWebPages)
            ))

    val launchCustomWallpaperPicker: () -> Unit = {
        val activity = context as? MainActivity
        if (activity == null) {
            viewModel.showMessage(wallpaperErrorText)
        } else {
            onExternalActivityLaunch()
            activity.openWallpaperPicker { uri ->
                if (uri == null) return@openWallpaperPicker
                scope.launch {
                    val savedPath = withContext(Dispatchers.IO) {
                        runCatching {
                            val dest = File(
                                context.filesDir,
                                "start_wallpaper_${System.currentTimeMillis()}.jpg"
                            )
                            context.contentResolver.openInputStream(uri)?.use { input ->
                                dest.outputStream().use { output ->
                                    input.copyTo(output)
                                }
                            } ?: return@runCatching null
                            dest.absolutePath
                        }.getOrNull()
                    }
                    if (!savedPath.isNullOrBlank()) {
                        viewModel.setCustomWallpaperFromFile(savedPath)
                    } else {
                        viewModel.showMessage(wallpaperErrorText)
                    }
                }
            }
        }
    }

    LaunchedEffect(isFullscreenVideo) {
        onFullscreenSystemBars(isFullscreenVideo)
    }

    LaunchedEffect(state.snackbarMessage) {
        val message = state.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearSnackbar()
    }

    val navItems = remember {
        listOf(
            NavItemSpec(
                route = ROUTE_BROWSER,
                labelRes = R.string.nav_browser,
                selectedIcon = Icons.Rounded.Language,
                unselectedIcon = Icons.Outlined.Language,
                testTag = "nav_item_browser"
            ),
            NavItemSpec(
                route = ROUTE_PROFILES,
                labelRes = R.string.nav_profiles,
                selectedIcon = Icons.Rounded.Shield,
                unselectedIcon = Icons.Outlined.Shield,
                testTag = "nav_item_profiles"
            ),
            NavItemSpec(
                route = ROUTE_SETTINGS,
                labelRes = R.string.nav_settings,
                selectedIcon = Icons.Rounded.Settings,
                unselectedIcon = Icons.Outlined.Settings,
                testTag = "nav_item_settings"
            )
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        val isDark = isCloakDarkTheme(state.settings.themeMode)
        val navBarContainerColor = if (isBrowserRoute) {
            if (isDark || state.activeTab.isStartPage) {
                ComposeColor.Black.copy(alpha = 0.65f)
            } else {
                MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)
            }
        } else {
            MaterialTheme.colorScheme.surface
        }

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = if (isFullscreenVideo || isBrowserRoute) WindowInsets(0) else WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavigationRail && !isFullscreenVideo && !hideBottomNav) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (isBrowserRoute) {
                            HorizontalDivider(
                                thickness = 1.dp,
                                color = ComposeColor.White.copy(alpha = 0.12f)
                            )
                        }
                        NavigationBar(
                            containerColor = navBarContainerColor,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ) {
                            navItems.forEach { item ->
                                val selected = currentRoute == item.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navController.navigateTopLevel(item.route) },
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
            }
        ) { innerPadding ->
            val externalBottomBarPadding = if (isBrowserRoute && !useNavigationRail && !isFullscreenVideo && !hideBottomNav) {
                innerPadding.calculateBottomPadding()
            } else {
                0.dp
            }
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (isBrowserRoute) Modifier else Modifier.padding(innerPadding))
            ) {
                if (useNavigationRail && !isFullscreenVideo) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
                    ) {
                        navItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navController.navigateTopLevel(item.route) },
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

                NavHost(
                    navController = navController,
                    startDestination = ROUTE_BROWSER,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                ) {
                    composable(ROUTE_BROWSER) {
                        BrowserScreen(
                            state = state,
                            onNavigateInput = viewModel::navigateActiveTab,
                            onOpenNewTabWithUrl = { url ->
                                viewModel.createNewTab(
                                    initialUrl = url,
                                    isIncognito = state.activeTab.isIncognito
                                )
                            },
                            onNewTab = { viewModel.createNewTab(isIncognito = false) },
                            onNewIncognitoTab = { viewModel.createNewTab(isIncognito = true) },
                            onSwitchAdjacentTab = viewModel::switchAdjacentTab,
                            onOpenStartPage = viewModel::openStartPageInActiveTab,
                            onReload = viewModel::requestReloadActiveTab,
                            onDesktopModeToggle = viewModel::setDesktopMode,
                            onToggleBookmark = viewModel::toggleBookmarkForActiveTab,
                            onAddBookmark = viewModel::addBookmark,
                            onUpdateBookmark = viewModel::updateBookmark,
                            onRemoveBookmark = viewModel::removeBookmark,
                            onOpenTabsSheet = { viewModel.setShowTabsSheet(true) },
                            onOpenHistorySheet = { viewModel.setShowHistorySheet(true) },
                            onOpenProfileSheet = { viewModel.setShowProfileSheet(true) },
                            onOpenProfilesTab = { navController.navigateTopLevel(ROUTE_PROFILES) },
                            onOpenSettings = { navController.navigateTopLevel(ROUTE_SETTINGS) },
                            onLockApp = viewModel::lockAppIfEnabled,
                            onFullscreenChanged = { isFullscreenVideo = it },
                            onTabNavigationUpdate = viewModel::onTabNavigationUpdate,
                            onRecordHistory = viewModel::recordHistoryVisit,
                            onDocumentStartSupported = viewModel::setDocumentStartSupported,
                            onBlockedUrl = { viewModel.showMessage(blockedUrlText) },
                            onShowMessage = viewModel::showMessage,
                            onCreateTempAccount = {
                                viewModel.createTempAccount(
                                    currentUrl = state.activeTab.url,
                                    openPanel = true
                                )
                            },
                            onShowTempAccountPanel = viewModel::setShowTempAccountPanel,
                            onRefreshTempInbox = viewModel::refreshActiveTempInbox,
                            onBindTempAccountDomain = viewModel::bindActiveTempAccountDomain,
                            onExternalActivityLaunch = onExternalActivityLaunch,
                            externalBottomBarPadding = externalBottomBarPadding,
                            onAddressBarFocusChanged = { isBrowserAddressFocused = it }
                        )
                    }

                    composable(ROUTE_PROFILES) {
                        ProfilesScreen(
                            state = state,
                            onSelectCountry = viewModel::selectCountryFilter,
                            onSelectDeviceCategory = viewModel::selectDeviceCategoryFilter,
                            onSelectBrowser = viewModel::selectBrowserFilter,
                            onGenerateProfile = { viewModel.generateAndActivateProfile() },
                            onAutoDetectIp = viewModel::detectAndSyncActiveProfileWithIp,
                            onActivateProfile = viewModel::activateProfile,
                            onRegenerateProfile = viewModel::regenerateProfile,
                            onUpdateProxy = viewModel::updateProfileProxy,
                            onDeleteProfile = viewModel::deleteProfile,
                            onOpenBrowser = { navController.navigateTopLevel(ROUTE_BROWSER) },
                            onInspectActiveProfile = { viewModel.setShowProfileSheet(true) },
                            onCreateTempAccount = {
                                viewModel.createTempAccount(
                                    currentUrl = state.activeTab.url,
                                    openPanel = true
                                )
                                navController.navigateTopLevel(ROUTE_BROWSER)
                            },
                            onActivateTempAccount = { accountId ->
                                viewModel.activateTempAccount(
                                    accountId = accountId,
                                    openPanel = false,
                                    navigateToSite = true
                                )
                                navController.navigateTopLevel(ROUTE_BROWSER)
                            },
                            onOpenTempAccountInbox = { accountId ->
                                viewModel.activateTempAccount(
                                    accountId = accountId,
                                    openPanel = true,
                                    navigateToSite = false
                                )
                                navController.navigateTopLevel(ROUTE_BROWSER)
                            },
                            onDeleteTempAccount = viewModel::deleteTempAccount,
                            onShowMessage = viewModel::showMessage
                        )
                    }

                    composable(ROUTE_SETTINGS) {
                        SettingsScreen(
                            settings = state.settings,
                            activeProfile = state.activeProfile,
                            historyCount = state.history.size,
                            documentStartSupported = state.documentStartSupported,
                            onThemeModeChange = viewModel::setThemeMode,
                            onAccentColorChange = viewModel::setAccentColor,
                            onUiScaleChange = viewModel::setUiScale,
                            onOpenWallpaperGallery = {
                                navController.navigate(ROUTE_WALLPAPER_GALLERY) {
                                    launchSingleTop = true
                                }
                            },
                            onToggleStartWidget = viewModel::toggleStartWidget,
                            onMoveStartWidget = viewModel::moveStartWidget,
                            onWeatherCityChange = viewModel::setWeatherCity,
                            onNewsRssUrlChange = viewModel::setNewsRssUrl,
                            onAddressBarBottomChange = viewModel::setAddressBarAtBottom,
                            onHideBottomNavOnWebChange = viewModel::setHideBottomNavOnWebPages,
                            onToggleToolbarButton = viewModel::toggleToolbarButton,
                            onForceDarkWebChange = viewModel::setForceDarkWebPages,
                            onHideInRecentsChange = viewModel::setHideInRecents,
                            onAutoDetectCountryOnLaunchChange = viewModel::setAutoDetectCountryOnLaunch,
                            onEnableAppLockWithPin = viewModel::enableAppLockWithPin,
                            onUpdateAppLockPin = viewModel::updateAppLockPin,
                            onDisableAppLock = viewModel::disableAppLock,
                            onBiometricLockChange = viewModel::setAppLockBiometricEnabled,
                            onAiEnabledChange = viewModel::setAiEnabled,
                            onAiProviderChange = viewModel::setAiProvider,
                            onGeminiApiKeyChange = viewModel::setGeminiApiKey,
                            onAiModelChange = viewModel::setAiModel,
                            onAiBaseUrlChange = viewModel::setAiBaseUrl,
                            onOpenAiBaseUrlChange = viewModel::setOpenAiBaseUrl,
                            onOpenAiApiKeyChange = viewModel::setOpenAiApiKey,
                            onOpenAiModelChange = viewModel::setOpenAiModel,
                            onBuildBackupJson = viewModel::buildBackupJson,
                            onImportBackupJson = viewModel::importBackupJson,
                            onSearchEngineChange = viewModel::setSearchEngine,
                            onDesktopModeChange = viewModel::setDesktopMode,
                            onOpenLinksInAppsChange = viewModel::setOpenLinksInApps,
                            onAdBlockChange = viewModel::setAdBlockEnabled,
                            onJavaScriptChange = viewModel::setJavaScriptEnabled,
                            onTextZoomChange = viewModel::setTextZoomPercent,
                            onAutoWipeChange = viewModel::setAutoWipeOnProfileSwitch,
                            onBlockThirdPartyCookiesChange = viewModel::setBlockThirdPartyCookies,
                            onDefaultWebRtcChange = viewModel::setDefaultWebRtcProtection,
                            onToggleLayer = viewModel::toggleLayer,
                            onCanvasNoiseChange = viewModel::updateCanvasNoise,
                            onRectsNoiseChange = viewModel::updateRectsNoise,
                            onRerollNoise = viewModel::rerollActiveNoise,
                            onOpenHistory = { viewModel.setShowHistorySheet(true) },
                            onWipeNow = viewModel::requestSessionWipe,
                            onRunSelfTest = {
                                viewModel.openSelfTestInActiveTab()
                                navController.navigateTopLevel(ROUTE_BROWSER)
                            },
                            onShowMessage = viewModel::showMessage,
                            onExternalActivityLaunch = onExternalActivityLaunch
                        )
                    }

                    composable(ROUTE_WALLPAPER_GALLERY) {
                        WallpaperGalleryScreen(
                            settings = state.settings,
                            onSelectGradientOrSolid = viewModel::setStartPageWallpaper,
                            onSelectBingWallpaper = viewModel::selectBingWallpaper,
                            onToggleBingDailyAuto = viewModel::setBingAutoUpdateDaily,
                            onSelectPicsumWallpaper = viewModel::selectPicsumWallpaper,
                            onPickCustomWallpaper = launchCustomWallpaperPicker,
                            onClearCustomWallpaper = viewModel::clearCustomWallpaper,
                            onWallpaperDimChange = viewModel::setWallpaperDimAlpha,
                            onCardGlassAlphaChange = viewModel::setCardGlassAlpha,
                            onCardGlassBlurChange = viewModel::setCardGlassBlur,
                            onBack = { navController.popBackStack() }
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
            onOpenSettings = { navController.navigateTopLevel(ROUTE_SETTINGS) }
        )
    }

    if (state.showTabsSheet) {
        TabSwitcherSheet(
            tabs = state.tabs,
            activeTabId = state.activeTab.id,
            onSelectTab = viewModel::selectTab,
            onCloseTab = viewModel::closeTab,
            onNewTab = { viewModel.createNewTab(isIncognito = false) },
            onNewIncognitoTab = { viewModel.createNewTab(isIncognito = true) },
            onCloseAll = viewModel::closeAllTabs,
            onDismiss = { viewModel.setShowTabsSheet(false) }
        )
    }

    if (state.showHistorySheet) {
        HistorySheet(
            history = state.history,
            onOpenUrl = { url ->
                viewModel.navigateActiveTab(url)
                navController.navigateTopLevel(ROUTE_BROWSER)
            },
            onDeleteEntry = viewModel::deleteHistoryEntry,
            onClearAll = viewModel::clearAllHistory,
            onDismiss = { viewModel.setShowHistorySheet(false) }
        )
    }
}
