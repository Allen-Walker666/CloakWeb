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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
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
import com.example.data.AppUpdateInfo
import com.example.data.AppUpdateManager
import com.example.data.CrashReporter
import com.example.data.GeckoEngineManager
import com.example.data.GeckoExtensionManager
import com.example.data.UpdateCheckResult
import com.example.ui.screens.AppLockScreen
import com.example.ui.screens.AppUpdateDialog
import com.example.ui.screens.BrowserScreen
import com.example.ui.screens.HistorySheet
import com.example.ui.screens.ProfilePassportSheet
import com.example.ui.screens.ProfilesScreen
import com.example.ui.screens.SettingsCategory
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TabSwitcherSheet
import com.example.ui.screens.WallpaperGalleryScreen
import com.example.ui.theme.CloakWebTheme
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.isCloakDarkTheme
import com.example.viewmodel.CloakUiState
import com.example.viewmodel.CloakViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import java.io.File
import java.util.Locale

const val ROUTE_BROWSER = "browser"
const val ROUTE_PROFILES = "profiles"
const val ROUTE_SETTINGS = "settings"
const val ROUTE_WALLPAPER_GALLERY = "wallpaper_gallery"

class MainActivity : FragmentActivity() {

    private var activeFileCallback: ((Array<Uri>?) -> Unit)? = null
    private var activeFileAllowMultiple: Boolean = true
    private var pendingGeckoIntentResult: GeckoResult<Intent>? = null
    internal var onExternalActivityStarted: (() -> Unit)? = null
    private val incomingIntentUrl = MutableStateFlow<String?>(null)

    private fun extractNavigableUrlFromIntent(intent: Intent?): String? {
        if (intent == null) return null
        val uri = intent.data ?: return null
        val scheme = uri.scheme?.lowercase() ?: return null
        if (scheme != "http" && scheme != "https") return null
        return uri.toString().takeIf { it.isNotBlank() }
    }

    private fun dispatchIncomingIntent(intent: Intent?) {
        val url = extractNavigableUrlFromIntent(intent) ?: return
        incomingIntentUrl.value = url
    }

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

    private var xpiCallback: ((Uri?) -> Unit)? = null

    private val pickXpiLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        val cb = xpiCallback
        xpiCallback = null
        cb?.invoke(uri)
    }

    fun openXpiPicker(onPicked: (Uri?) -> Unit) {
        xpiCallback = onPicked
        runCatching {
            pickXpiLauncher.launch(
                arrayOf(
                    "application/x-xpinstall",
                    "application/zip",
                    "application/octet-stream",
                    "*/*"
                )
            )
        }.onFailure {
            xpiCallback = null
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
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val stackTrace = android.util.Log.getStackTraceString(throwable)
                getSharedPreferences("crash_prefs", Context.MODE_PRIVATE)
                    .edit()
                    .putString("last_crash", stackTrace)
                    .commit()
            }
            defaultHandler?.uncaughtException(thread, throwable)
        }
        CrashReporter.install(applicationContext)
        AppUpdateManager.cleanupBrokenUpdates(applicationContext)
        runCatching { GeckoEngineManager.setActivityDelegate(geckoActivityDelegate) }
        if (savedInstanceState == null) {
            runCatching { dispatchIncomingIntent(intent) }
        }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            val pendingExternalUrl by incomingIntentUrl.collectAsStateWithLifecycle()
            CloakWebRoot(
                pendingExternalUrl = pendingExternalUrl,
                onConsumeExternalUrl = { incomingIntentUrl.value = null },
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

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        dispatchIncomingIntent(intent)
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
        xpiCallback = null
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
        AppUpdateManager.checkAndResumePendingInstall(this)
    }
}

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
    pendingExternalUrl: String?,
    onConsumeExternalUrl: () -> Unit,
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

    val context = LocalContext.current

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
                    AppUpdateManager.checkAndResumePendingInstall(context)
                }

                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(context) {
        val activity = context as? MainActivity
        activity?.onExternalActivityStarted = { suppressNextAutoLock.value = true }
        onDispose {
            if (activity?.onExternalActivityStarted != null) {
                activity.onExternalActivityStarted = null
            }
        }
    }
    var pendingCrashReport by remember {
        mutableStateOf(
            runCatching {
                context.getSharedPreferences("crash_prefs", Context.MODE_PRIVATE)
                    .getString("last_crash", null)?.trim()?.takeIf { it.isNotEmpty() }
            }.getOrNull() ?: CrashReporter.peekLastCrashReport(context)
        )
    }
    val crashCopiedText = stringResource(R.string.crash_dialog_copied)

    // GitHub Releases self-update state
    val updateScope = rememberCoroutineScope()
    var availableUpdate by remember { mutableStateOf<AppUpdateInfo?>(null) }
    var isCheckingUpdates by remember { mutableStateOf(false) }
    var isDownloadingUpdate by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableStateOf<Float?>(null) }
    var downloadProgressLabel by remember { mutableStateOf<String?>(null) }
    var updateError by remember { mutableStateOf<String?>(null) }
    var activeDownloadJob by remember { mutableStateOf<Job?>(null) }

    fun triggerUpdateCheck(isManual: Boolean) {
        if (isCheckingUpdates || isDownloadingUpdate) return
        isCheckingUpdates = true
        updateScope.launch {
            try {
                when (val result = AppUpdateManager.checkForUpdate()) {
                    is UpdateCheckResult.UpdateAvailable -> {
                        updateError = null
                        downloadProgress = null
                        downloadProgressLabel = null
                        availableUpdate = result.info
                    }

                    is UpdateCheckResult.UpToDate -> {
                        if (isManual) {
                            viewModel.showMessage(
                                context.getString(R.string.update_up_to_date, result.currentVersion)
                            )
                        }
                    }

                    is UpdateCheckResult.Error -> {
                        if (isManual) {
                            viewModel.showMessage(
                                context.getString(R.string.update_check_failed, result.message)
                            )
                        }
                    }
                }
            } catch (t: Throwable) {
                if (isManual) {
                    viewModel.showMessage(
                        context.getString(R.string.update_check_failed, t.localizedMessage ?: t.javaClass.simpleName)
                    )
                }
            } finally {
                isCheckingUpdates = false
            }
        }
    }

    // Background update check on app startup
    LaunchedEffect(Unit) {
        runCatching {
            triggerUpdateCheck(isManual = false)
        }
    }

    CloakWebTheme(
        themeMode = state.settings.themeMode,
        accentColor = state.settings.accentColor,
        uiScale = state.settings.uiScale
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            CloakWebApp(
                viewModel = viewModel,
                state = state,
                pendingExternalUrl = pendingExternalUrl,
                onConsumeExternalUrl = onConsumeExternalUrl,
                isCheckingUpdates = isCheckingUpdates,
                onCheckUpdates = { triggerUpdateCheck(isManual = true) },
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
                        runCatching {
                            context.getSharedPreferences("crash_prefs", Context.MODE_PRIVATE)
                                .edit().remove("last_crash").commit()
                        }
                        CrashReporter.clearLastCrashReport(context)
                        pendingCrashReport = null
                    },
                    title = {
                        Text(
                            text = "Отчёт об ошибке",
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
                                runCatching {
                                    context.getSharedPreferences("crash_prefs", Context.MODE_PRIVATE)
                                        .edit().remove("last_crash").commit()
                                }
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

            val updateInfo = availableUpdate
            LaunchedEffect(updateInfo?.buildCode) {
                val info = updateInfo ?: return@LaunchedEffect
                val activeId = AppUpdateManager.getActiveDownloadId(context)
                val activeBuildCode = AppUpdateManager.getActiveDownloadBuildCode(context)
                if (activeId != null && activeBuildCode == info.buildCode && !isDownloadingUpdate) {
                    isDownloadingUpdate = true
                    updateError = null
                    activeDownloadJob = updateScope.launch {
                        try {
                            while (isActive && isDownloadingUpdate) {
                                delay(500L)
                                when (val status = AppUpdateManager.queryDownloadStatus(context, activeId, info.buildCode)) {
                                    is AppUpdateManager.DownloadStatus.Running -> {
                                        downloadProgress = status.fraction
                                        val downloadedMb = status.downloadedBytes / (1024f * 1024f)
                                        val totalMb = status.totalBytes / (1024f * 1024f)
                                        downloadProgressLabel = if (status.totalBytes > 0L && status.fraction != null) {
                                            val pct = (status.fraction * 100f).toInt().coerceIn(0, 100)
                                            String.format(
                                                Locale.US,
                                                "%d%% (%.1f / %.1f МБ)",
                                                pct,
                                                downloadedMb,
                                                totalMb
                                            )
                                        } else {
                                            String.format(Locale.US, "%.1f МБ", downloadedMb)
                                        }
                                    }
                                    is AppUpdateManager.DownloadStatus.Success -> {
                                        isDownloadingUpdate = false
                                        suppressNextAutoLock.value = true
                                        val launchRes = AppUpdateManager.launchApkInstaller(context, status.file)
                                        launchRes.onSuccess {
                                            availableUpdate = null
                                        }.onFailure { err ->
                                            updateError = context.getString(
                                                R.string.update_install_failed,
                                                err.localizedMessage ?: err.javaClass.simpleName
                                            )
                                        }
                                        break
                                    }
                                    is AppUpdateManager.DownloadStatus.Failed -> {
                                        isDownloadingUpdate = false
                                        updateError = status.message
                                        break
                                    }
                                    is AppUpdateManager.DownloadStatus.NotFound -> {
                                        isDownloadingUpdate = false
                                        break
                                    }
                                }
                            }
                        } finally {
                            isDownloadingUpdate = false
                            activeDownloadJob = null
                        }
                    }
                }
            }

            if (updateInfo != null && !state.isAppLocked && crashReport == null) {
                AppUpdateDialog(
                    update = updateInfo,
                    isDownloading = isDownloadingUpdate,
                    downloadProgress = downloadProgress,
                    progressLabel = downloadProgressLabel,
                    errorMessage = updateError,
                    onStartDownload = {
                        if (isDownloadingUpdate) return@AppUpdateDialog
                        isDownloadingUpdate = true
                        updateError = null
                        downloadProgress = null
                        downloadProgressLabel = "0%"
                        activeDownloadJob = updateScope.launch {
                            try {
                                val downloadId = AppUpdateManager.enqueueDownload(context, updateInfo)
                                while (isActive && isDownloadingUpdate) {
                                    delay(500L)
                                    when (val status = AppUpdateManager.queryDownloadStatus(context, downloadId, updateInfo.buildCode)) {
                                        is AppUpdateManager.DownloadStatus.Running -> {
                                            downloadProgress = status.fraction
                                            val downloadedMb = status.downloadedBytes / (1024f * 1024f)
                                            val totalMb = status.totalBytes / (1024f * 1024f)
                                            downloadProgressLabel = if (status.totalBytes > 0L && status.fraction != null) {
                                                val pct = (status.fraction * 100f).toInt().coerceIn(0, 100)
                                                String.format(
                                                    Locale.US,
                                                    "%d%% (%.1f / %.1f МБ)",
                                                    pct,
                                                    downloadedMb,
                                                    totalMb
                                                )
                                            } else {
                                                String.format(Locale.US, "%.1f МБ", downloadedMb)
                                            }
                                        }
                                        is AppUpdateManager.DownloadStatus.Success -> {
                                            isDownloadingUpdate = false
                                            suppressNextAutoLock.value = true
                                            val launchRes = AppUpdateManager.launchApkInstaller(context, status.file)
                                            launchRes.onSuccess {
                                                availableUpdate = null
                                            }.onFailure { err ->
                                                updateError = context.getString(
                                                    R.string.update_install_failed,
                                                    err.localizedMessage ?: err.javaClass.simpleName
                                                )
                                            }
                                            break
                                        }
                                        is AppUpdateManager.DownloadStatus.Failed -> {
                                            isDownloadingUpdate = false
                                            updateError = status.message
                                            break
                                        }
                                        is AppUpdateManager.DownloadStatus.NotFound -> {
                                            isDownloadingUpdate = false
                                            updateError = "Загрузка не найдена"
                                            break
                                        }
                                    }
                                }
                            } catch (e: Exception) {
                                isDownloadingUpdate = false
                                updateError = e.localizedMessage ?: "Ошибка запуска загрузки"
                            } finally {
                                isDownloadingUpdate = false
                                activeDownloadJob = null
                            }
                        }
                    },
                    onDismiss = {
                        if (isDownloadingUpdate) {
                            val activeId = AppUpdateManager.getActiveDownloadId(context)
                            if (activeId != null) {
                                AppUpdateManager.cancelDownload(context, activeId)
                            }
                        }
                        activeDownloadJob?.cancel()
                        activeDownloadJob = null
                        isDownloadingUpdate = false
                        updateError = null
                        availableUpdate = null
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
    pendingExternalUrl: String?,
    onConsumeExternalUrl: () -> Unit,
    isCheckingUpdates: Boolean,
    onCheckUpdates: () -> Unit,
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
    var settingsInitialCategory by remember { mutableStateOf(SettingsCategory.APPEARANCE) }

    val isBrowserRoute = currentRoute == ROUTE_BROWSER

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

    LaunchedEffect(pendingExternalUrl) {
        val targetUrl = pendingExternalUrl?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        onConsumeExternalUrl()
        viewModel.navigateActiveTab(targetUrl)
        navController.navigateTopLevel(ROUTE_BROWSER)
    }

    LaunchedEffect(state.snackbarMessage) {
        val message = state.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearSnackbar()
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = if (isFullscreenVideo || isBrowserRoute) WindowInsets(0) else WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = ROUTE_BROWSER,
            modifier = Modifier
                .fillMaxSize()
                .then(if (isBrowserRoute) Modifier else Modifier.padding(innerPadding))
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
                    onActivateProfile = viewModel::activateProfile,
                    onCreateNewProfileByIp = { onComplete ->
                        viewModel.createAndActivateNewProfileByIp(onComplete)
                    },
                    onOpenExtensions = {
                        settingsInitialCategory = SettingsCategory.EXTENSIONS
                        viewModel.refreshInstalledExtensions()
                        navController.navigateTopLevel(ROUTE_SETTINGS)
                    },
                    onOpenSettings = {
                        settingsInitialCategory = SettingsCategory.APPEARANCE
                        navController.navigateTopLevel(ROUTE_SETTINGS)
                    },
                    onInstallXpiUrl = { xpiUrl ->
                        viewModel.installExtensionFromUrl(xpiUrl, showToast = true)
                    },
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
                    onOpenUrlInNewContainer = viewModel::openUrlInNewIsolatedContainer,
                    onExternalActivityLaunch = onExternalActivityLaunch,
                    onCloseTab = viewModel::closeTab,
                    onCloseTabsSheet = { viewModel.setShowTabsSheet(false) },
                    onCloseHistorySheet = { viewModel.setShowHistorySheet(false) },
                    onCloseProfileSheet = { viewModel.setShowProfileSheet(false) },
                    onUpdateTabSavedSessionState = viewModel::updateTabSavedSessionState,
                    onSetTabNeedsAutoRestore = viewModel::setTabNeedsAutoRestore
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
                    onShowMessage = viewModel::showMessage,
                    onCheckConnectionIp = viewModel::checkCurrentConnectionIp,
                    onBack = { navController.navigateTopLevel(ROUTE_BROWSER) }
                )
            }

            composable(ROUTE_SETTINGS) {
                SettingsScreen(
                    settings = state.settings,
                    activeProfile = state.activeProfile,
                    historyCount = state.history.size,
                    documentStartSupported = state.documentStartSupported,
                    installedExtensions = state.installedExtensions,
                    isLoadingExtensions = state.isLoadingExtensions,
                    isInstallingExtension = state.isInstallingExtension,
                    installingExtensionUrl = state.installingExtensionUrl,
                    extensionActionId = state.extensionActionId,
                    extensionError = state.extensionError,
                    initialExpandedCategory = settingsInitialCategory,
                    onThemeModeChange = viewModel::setThemeMode,
                    onAccentColorChange = viewModel::setAccentColor,
                    onUiScaleChange = viewModel::setUiScale,
                    onOpenWallpaperGallery = {
                        navController.navigate(ROUTE_WALLPAPER_GALLERY) {
                            launchSingleTop = true
                        }
                    },
                    onToolbarOpacityChange = viewModel::setToolbarOpacity,
                    onToggleStartWidget = viewModel::toggleStartWidget,
                    onMoveStartWidget = viewModel::moveStartWidget,
                    onWeatherCityChange = viewModel::setWeatherCity,
                    onAddressBarBottomChange = viewModel::setAddressBarAtBottom,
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
                    onBlockAutoplayChange = viewModel::setBlockAutoplay,
                    onTextZoomChange = viewModel::setTextZoomPercent,
                    onAutoWipeChange = viewModel::setAutoWipeOnProfileSwitch,
                    onBlockThirdPartyCookiesChange = viewModel::setBlockThirdPartyCookies,
                    onDefaultWebRtcChange = viewModel::setDefaultWebRtcProtection,
                    onBlockGeolocationChange = viewModel::setBlockGeolocation,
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
                    onRefreshExtensions = viewModel::refreshInstalledExtensions,
                    onInstallExtensionFromUrl = { url ->
                        viewModel.installExtensionFromUrl(url, showToast = true)
                    },
                    onOpenFirefoxAddonsCatalog = {
                        viewModel.createNewTab(
                            initialUrl = GeckoExtensionManager.FIREFOX_ADDONS_CATALOG_URL,
                            isIncognito = false
                        )
                        navController.navigateTopLevel(ROUTE_BROWSER)
                    },
                    onOpenExtensionOptions = { ext ->
                        val optionsUrl = ext.optionsPageUrl
                        if (!optionsUrl.isNullOrBlank()) {
                            viewModel.createNewTab(
                                initialUrl = optionsUrl,
                                isIncognito = false
                            )
                            navController.navigateTopLevel(ROUTE_BROWSER)
                        } else {
                            viewModel.showMessage(
                                context.getString(R.string.settings_ext_no_options_page)
                            )
                        }
                    },
                    onPickXpiFile = {
                        val activity = context as? MainActivity
                        if (activity != null) {
                            onExternalActivityLaunch()
                            activity.openXpiPicker { uri ->
                                if (uri != null) {
                                    viewModel.installXpiFromUri(uri)
                                }
                            }
                        }
                    },
                    onToggleExtensionEnabled = viewModel::toggleExtensionEnabled,
                    onUninstallExtension = viewModel::uninstallExtension,
                    onShowMessage = viewModel::showMessage,
                    isCheckingUpdates = isCheckingUpdates,
                    onCheckUpdates = onCheckUpdates,
                    onExternalActivityLaunch = onExternalActivityLaunch,
                    onBack = { navController.navigateTopLevel(ROUTE_BROWSER) }
                )
            }

            composable(ROUTE_WALLPAPER_GALLERY) {
                WallpaperGalleryScreen(
                    settings = state.settings,
                    onSelectGradientOrSolid = viewModel::setStartPageWallpaper,
                    onSelectBingWallpaper = viewModel::selectBingWallpaper,
                    onToggleBingDailyAuto = viewModel::setBingAutoUpdateDaily,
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

    val activeProfile = state.activeProfile
    if (state.showProfileSheet && activeProfile != null) {
        ProfilePassportSheet(
            profile = activeProfile,
            liveConnectionGeo = state.liveConnectionGeo,
            isCheckingConnectionIp = state.isCheckingConnectionIp,
            connectionIpError = state.connectionIpError,
            onCheckConnectionIp = viewModel::checkCurrentConnectionIp,
            onDismiss = { viewModel.setShowProfileSheet(false) },
            onRegenerate = { viewModel.regenerateProfile(activeProfile.id) },
            onOpenProfiles = { navController.navigateTopLevel(ROUTE_PROFILES) },
            onOpenSettings = {
                settingsInitialCategory = SettingsCategory.APPEARANCE
                navController.navigateTopLevel(ROUTE_SETTINGS)
            }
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
