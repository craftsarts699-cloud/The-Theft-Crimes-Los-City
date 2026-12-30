package com.ultragames.loscity

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.ultragames.loscity.bridge.LosCityNativeBridge
import com.ultragames.loscity.export.ApkExportResult
import com.ultragames.loscity.export.ApkExporter
import com.ultragames.loscity.ui.ApkShareDialog
import com.ultragames.loscity.ui.ApkShareFabButton
import com.ultragames.loscity.ui.GameViewModel
import com.ultragames.loscity.ui.GameWebView
import com.ultragames.loscity.ui.LandscapeGuardOverlay
import com.ultragames.loscity.ui.LoadErrorOverlay
import com.ultragames.loscity.ui.LoadingCoverOverlay
import com.ultragames.loscity.ui.OfflineBadge
import com.ultragames.loscity.ui.theme.LosCityTheme
import com.ultragames.loscity.ui.theme.MidnightBg
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: GameViewModel by viewModels()
    private lateinit var nativeBridge: LosCityNativeBridge
    private var gameWebView: WebView? = null
    private var connectivityManager: ConnectivityManager? = null

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            runOnUiThread { viewModel.setNetworkStatus(true) }
        }

        override fun onLost(network: Network) {
            runOnUiThread { viewModel.setNetworkStatus(hasValidatedNetwork()) }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        applyImmersiveFullscreen()

        nativeBridge = LosCityNativeBridge(
            context = this,
            onRequestFullscreen = {
                runOnUiThread {
                    requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    applyImmersiveFullscreen()
                }
            },
            onOpenApkShare = {
                runOnUiThread { openApkShareModal() }
            }
        )

        connectivityManager = getSystemService(ConnectivityManager::class.java)
        viewModel.setNetworkStatus(hasValidatedNetwork())
        runCatching {
            connectivityManager?.registerDefaultNetworkCallback(networkCallback)
        }

        setContent {
            LosCityTheme {
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                val configuration = LocalConfiguration.current
                val isPortrait = configuration.orientation == Configuration.ORIENTATION_PORTRAIT

                val createDocumentLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.CreateDocument(ApkExporter.APK_MIME_TYPE)
                ) { targetUri ->
                    if (targetUri == null) return@rememberLauncherForActivityResult
                    lifecycleScope.launch {
                        viewModel.setApkBusy(true, 0.05f)
                        when (
                            val result = ApkExporter.saveToDocumentUri(
                                context = this@MainActivity,
                                targetUri = targetUri,
                                onProgress = { viewModel.updateApkProgress(it) }
                            )
                        ) {
                            is ApkExportResult.Saved -> {
                                viewModel.setApkStatus(
                                    message = getString(R.string.apk_saved_message, result.locationLabel),
                                    isError = false
                                )
                            }
                            is ApkExportResult.Error -> {
                                viewModel.setApkStatus(message = result.message, isError = true)
                            }
                        }
                    }
                }

                BackHandler {
                    if (uiState.apkDialogOpen) {
                        viewModel.closeApkDialog()
                    } else {
                        val webView = gameWebView
                        if (webView != null && webView.canGoBack()) {
                            webView.goBack()
                        } else {
                            finish()
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MidnightBg)
                ) {
                    GameWebView(
                        reloadNonce = uiState.reloadNonce,
                        nativeBridge = nativeBridge,
                        onProgressChanged = viewModel::onLoadProgress,
                        onPageFinished = viewModel::onPageFinished,
                        onLoadError = viewModel::onLoadError,
                        onWebViewCreated = { gameWebView = it },
                        modifier = Modifier.fillMaxSize()
                    )

                    if (uiState.hasError) {
                        LoadErrorOverlay(
                            message = uiState.errorMessage,
                            onRetry = viewModel::retryLoad
                        )
                    } else {
                        LoadingCoverOverlay(
                            visible = uiState.isLoading,
                            progress = uiState.loadProgress
                        )
                    }

                    if (!uiState.isLoading && !uiState.hasError) {
                        ApkShareFabButton(
                            onClick = { openApkShareModal() },
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .windowInsetsPadding(WindowInsets.safeDrawing)
                                .padding(start = 12.dp, top = 12.dp)
                        )
                    }

                    if (!uiState.isOnline && !uiState.isLoading && !uiState.hasError) {
                        OfflineBadge(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .windowInsetsPadding(WindowInsets.safeDrawing)
                                .padding(16.dp)
                        )
                    }

                    if (uiState.apkDialogOpen) {
                        ApkShareDialog(
                            apkInfo = uiState.apkInfo,
                            isBusy = uiState.apkBusy,
                            progress = uiState.apkProgress,
                            statusMessage = uiState.apkStatusMessage,
                            isError = uiState.apkStatusIsError,
                            onDismiss = viewModel::closeApkDialog,
                            onDownloadApk = {
                                val info = uiState.apkInfo ?: return@ApkShareDialog
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                    saveApkToDownloads(info.fileName)
                                } else {
                                    createDocumentLauncher.launch(info.fileName)
                                }
                            },
                            onShareGoogleDrive = {
                                val info = uiState.apkInfo ?: return@ApkShareDialog
                                shareApk(
                                    fileName = info.fileName,
                                    preferGoogleDrive = true,
                                    googleDriveInstalled = info.isGoogleDriveInstalled
                                )
                            },
                            onShareOther = {
                                val info = uiState.apkInfo ?: return@ApkShareDialog
                                shareApk(
                                    fileName = info.fileName,
                                    preferGoogleDrive = false,
                                    googleDriveInstalled = info.isGoogleDriveInstalled
                                )
                            }
                        )
                    }

                    if (isPortrait && !uiState.portraitPromptDismissed && !uiState.hasError) {
                        LandscapeGuardOverlay(
                            onRequestFullscreen = {
                                requestedOrientation =
                                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                applyImmersiveFullscreen()
                            },
                            onContinueAnyway = viewModel::dismissPortraitPrompt
                        )
                    }
                }
            }
        }
    }

    private fun openApkShareModal() {
        val info = ApkExporter.readApkInfo(this)
        viewModel.openApkDialog(info)
    }

    private fun saveApkToDownloads(fileName: String) {
        lifecycleScope.launch {
            viewModel.setApkBusy(true, 0.05f)
            when (
                val result = ApkExporter.saveToDownloads(
                    context = this@MainActivity,
                    fileName = fileName,
                    onProgress = { viewModel.updateApkProgress(it) }
                )
            ) {
                is ApkExportResult.Saved -> {
                    viewModel.setApkStatus(
                        message = getString(R.string.apk_saved_message, result.locationLabel),
                        isError = false
                    )
                }
                is ApkExportResult.Error -> {
                    viewModel.setApkStatus(message = result.message, isError = true)
                }
            }
        }
    }

    private fun shareApk(
        fileName: String,
        preferGoogleDrive: Boolean,
        googleDriveInstalled: Boolean
    ) {
        lifecycleScope.launch {
            viewModel.setApkBusy(true, 0.05f)
            val uriResult = ApkExporter.prepareSharedApkUri(
                context = this@MainActivity,
                fileName = fileName,
                onProgress = { viewModel.updateApkProgress(it) }
            )
            uriResult.fold(
                onSuccess = { apkUri ->
                    val intent = ApkExporter.buildShareIntent(
                        apkUri = apkUri,
                        fileName = fileName,
                        preferGoogleDrive = preferGoogleDrive,
                        googleDriveInstalled = googleDriveInstalled
                    )
                    runCatching {
                        startActivity(intent)
                    }.onSuccess {
                        val msg = if (preferGoogleDrive && googleDriveInstalled) {
                            getString(R.string.apk_drive_opened)
                        } else {
                            getString(R.string.apk_share_opened)
                        }
                        viewModel.setApkStatus(message = msg, isError = false)
                    }.onFailure { err ->
                        viewModel.setApkStatus(
                            message = err.localizedMessage ?: "No app available to share APK.",
                            isError = true
                        )
                    }
                },
                onFailure = { err ->
                    viewModel.setApkStatus(
                        message = err.localizedMessage ?: "Could not prepare APK for sharing.",
                        isError = true
                    )
                }
            )
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            applyImmersiveFullscreen()
        }
    }

    override fun onDestroy() {
        runCatching {
            connectivityManager?.unregisterNetworkCallback(networkCallback)
        }
        if (::nativeBridge.isInitialized) {
            nativeBridge.release()
        }
        gameWebView = null
        super.onDestroy()
    }

    private fun applyImmersiveFullscreen() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    private fun hasValidatedNetwork(): Boolean {
        val cm = connectivityManager ?: return true
        val active = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(active) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}
