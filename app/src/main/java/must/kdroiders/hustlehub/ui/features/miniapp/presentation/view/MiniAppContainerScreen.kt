package must.kdroiders.hustlehub.ui.features.miniapp.presentation.view

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import must.kdroiders.hustlehub.sharedComposables.HustlePullToRefreshBox
import must.kdroiders.hustlehub.ui.features.miniapp.presentation.bridge.HustleBridgeImpl
import must.kdroiders.hustlehub.ui.features.miniapp.presentation.bridge.MiniAppPaymentRequest
import must.kdroiders.hustlehub.ui.theme.HustleHubTheme
import must.kdroiders.hustlehub.ui.theme.LocalIsDarkTheme
import timber.log.Timber

/**
 * Sandboxed mini-app host screen.
 *
 * Renders an external web mini-app inside a hardened [WebView]. The host shell
 * keeps full control over hardware-back navigation (web history is drained first),
 * intent-scheme interception (tel:, mailto:, intent://), and the page title / progress bar.
 *
 * @param appId  Unique identifier for this mini-app. Reserved for bridge calls and analytics.
 * @param title  Display name shown in the [TopAppBar].
 * @param url    HTTPS entry-point URL the WebView loads on creation.
 * @param onBack Called when the user wants to leave the mini-app entirely (backstack pop).
 */
@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MiniAppContainerScreen(
    appId: String,
    title: String,
    url: String,
    onBack: () -> Unit = {},
) {
    val context = LocalContext.current
    val permissionStore = remember(context) { MiniAppPermissionStore(context) }
    val policy = remember(appId) { MiniAppPolicy.forApp(appId) }
    val telemetry = remember(appId) { MiniAppTelemetryTracker(appId).apply { onLaunchStarted() } }
    val effectiveEntryUrl = remember(appId, url) { normalizeMiniAppEntryUrl(appId, url) }
    val isLocalMiniApp = remember(effectiveEntryUrl) {
        effectiveEntryUrl.contains(MINIAPP_LOCAL_HOST_SUFFIX)
    }
    var currentPageUrl by remember(effectiveEntryUrl) { mutableStateOf(effectiveEntryUrl) }
    var isDeviceOnline by remember { mutableStateOf(isNetworkAvailable(context)) }
    var rendererCrashed by remember { mutableStateOf(false) }
    var hasNetworkError by remember(effectiveEntryUrl) {
        mutableStateOf(!isLocalMiniApp && !isDeviceOnline)
    }
    var isRetrying by remember { mutableStateOf(false) }
    var isPullRefreshing by remember { mutableStateOf(false) }
    var hasOwnPullToRefresh by remember(effectiveEntryUrl) { mutableStateOf(false) }
    var miniAppSystemBarBg by remember(effectiveEntryUrl) { mutableStateOf(Color.White) }
    var webViewCanGoBack by remember { mutableStateOf(false) }
    var webviewRef by remember { mutableStateOf<NestedScrollingWebView?>(null) }
    var loadingProgress by remember { mutableIntStateOf(0) }
    var pendingPayment by remember { mutableStateOf<MiniAppPaymentRequest?>(null) }
    var pendingPermissionDialog by remember { mutableStateOf<PendingMiniAppPermission?>(null) }
    var awaitingRuntimePermission by remember { mutableStateOf<PendingMiniAppPermission?>(null) }
    var pendingFilePathCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
    var lastBackPressTimeMs by remember { mutableLongStateOf(0L) }

    val runtimePermissionLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestMultiplePermissions(),
        ) { results ->
            when (val pending = awaitingRuntimePermission) {
                is PendingMiniAppPermission.WebResources -> {
                    val grantedResources =
                        filterGrantedWebResources(pending.request.resources) { permission ->
                            results[permission] == true ||
                                ContextCompat.checkSelfPermission(context, permission) ==
                                PackageManager.PERMISSION_GRANTED
                        }
                    if (grantedResources.isNotEmpty()) {
                        permissionStore.grant(appId, pending.types)
                        pending.request.grant(grantedResources)
                    } else {
                        pending.request.deny()
                    }
                }
                is PendingMiniAppPermission.Geolocation -> {
                    val granted =
                        results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                            results[Manifest.permission.ACCESS_COARSE_LOCATION] == true ||
                            ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.ACCESS_FINE_LOCATION,
                            ) == PackageManager.PERMISSION_GRANTED ||
                            ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.ACCESS_COARSE_LOCATION,
                            ) == PackageManager.PERMISSION_GRANTED
                    if (granted) {
                        permissionStore.grant(appId, pending.types)
                    }
                    pending.callback.invoke(pending.origin, granted, granted)
                }
                null -> Unit
            }
            awaitingRuntimePermission = null
        }

    fun grantWithRuntimeCheck(pending: PendingMiniAppPermission) {
        when (pending) {
            is PendingMiniAppPermission.WebResources -> {
                val requiredPermissions =
                    mapWebResourcesToAndroidPermissions(pending.request.resources)
                val missingPermissions =
                    requiredPermissions.filter { perm ->
                        ContextCompat.checkSelfPermission(context, perm) !=
                            PackageManager.PERMISSION_GRANTED
                    }
                if (missingPermissions.isEmpty()) {
                    val granted =
                        filterGrantedWebResources(pending.request.resources) { true }
                    if (granted.isNotEmpty()) {
                        permissionStore.grant(appId, pending.types)
                        pending.request.grant(granted)
                    } else {
                        pending.request.deny()
                    }
                } else {
                    awaitingRuntimePermission = pending
                    runtimePermissionLauncher.launch(missingPermissions.toTypedArray())
                }
            }
            is PendingMiniAppPermission.Geolocation -> {
                val hasLocation =
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.ACCESS_FINE_LOCATION,
                    ) == PackageManager.PERMISSION_GRANTED ||
                        ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.ACCESS_COARSE_LOCATION,
                        ) == PackageManager.PERMISSION_GRANTED
                if (hasLocation) {
                    permissionStore.grant(appId, pending.types)
                    pending.callback.invoke(pending.origin, true, true)
                } else {
                    awaitingRuntimePermission = pending
                    runtimePermissionLauncher.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION,
                        ),
                    )
                }
            }
        }
    }

    val fileChooserLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.StartActivityForResult(),
        ) { result ->
            val uris = extractFileChooserUris(result.resultCode, result.data)
            pendingFilePathCallback?.onReceiveValue(uris)
            pendingFilePathCallback = null
        }

    DisposableEffect(context) {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        val callback =
            object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    isDeviceOnline = isNetworkAvailable(context)
                }

                override fun onLost(network: Network) {
                    isDeviceOnline = isNetworkAvailable(context)
                    if (!isLocalMiniApp && !isDeviceOnline && isRetrying) {
                        isRetrying = false
                        hasNetworkError = true
                    }
                }

                override fun onCapabilitiesChanged(
                    network: Network,
                    networkCapabilities: NetworkCapabilities,
                ) {
                    isDeviceOnline =
                        networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                        networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                    if (!isLocalMiniApp && !isDeviceOnline && isRetrying) {
                        isRetrying = false
                        hasNetworkError = true
                    }
                }
            }
        runCatching { cm?.registerDefaultNetworkCallback(callback) }
        onDispose {
            runCatching { cm?.unregisterNetworkCallback(callback) }
        }
    }

    LaunchedEffect(isRetrying) {
        if (isRetrying) {
            kotlinx.coroutines.delay(10_000L)
            if (isRetrying) {
                isRetrying = false
                hasNetworkError = true
            }
        }
    }

    LaunchedEffect(isPullRefreshing) {
        if (isPullRefreshing) {
            kotlinx.coroutines.delay(8_000L)
            isPullRefreshing = false
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            CookieManager.getInstance().flush()
            webviewRef?.let { MiniAppWebViewPool.recycle(it) }
            webviewRef = null
            pendingFilePathCallback?.onReceiveValue(null)
            pendingFilePathCallback = null
            when (val pending = pendingPermissionDialog) {
                is PendingMiniAppPermission.WebResources -> pending.request.deny()
                is PendingMiniAppPermission.Geolocation -> pending.callback.invoke(pending.origin, false, false)
                null -> Unit
            }
            pendingPermissionDialog = null
        }
    }

    BackHandler {
        if (webViewCanGoBack) {
            webviewRef?.goBack()
        } else {
            val now = System.currentTimeMillis()
            if (now - lastBackPressTimeMs < EXIT_DOUBLE_BACK_WINDOW_MS) {
                onBack()
            } else {
                lastBackPressTimeMs = now
                Toast
                    .makeText(
                        context,
                        "Press back again to exit $title",
                        Toast.LENGTH_SHORT,
                    ).show()
            }
        }
    }

    val view = LocalView.current
    val hostIsDark = LocalIsDarkTheme.current

    HustleHubTheme(darkTheme = false) {
        DisposableEffect(view, miniAppSystemBarBg, hostIsDark) {
            val window = (view.context as? Activity)?.window
            val insetsController = window?.let { WindowCompat.getInsetsController(it, view) }
            val isLightMiniAppBg = miniAppSystemBarBg.luminance() > 0.5f
            insetsController?.isAppearanceLightStatusBars = isLightMiniAppBg
            insetsController?.isAppearanceLightNavigationBars = isLightMiniAppBg
            onDispose {
                insetsController?.isAppearanceLightStatusBars = !hostIsDark
                insetsController?.isAppearanceLightNavigationBars = !hostIsDark
            }
        }

        HustlePullToRefreshBox(
            isRefreshing = isPullRefreshing,
            onRefresh = {
                isPullRefreshing = true
                webviewRef?.let { wv ->
                    wv.settings.cacheMode =
                        if (isNetworkAvailable(context)) {
                            WebSettings.LOAD_DEFAULT
                        } else {
                            WebSettings.LOAD_CACHE_ELSE_NETWORK
                        }
                    wv.reload()
                }
            },
            enabled = !rendererCrashed && !isRetrying && !hasNetworkError && !hasOwnPullToRefresh,
            modifier = Modifier
                .fillMaxSize()
                .background(miniAppSystemBarBg)
                .imePadding(),
        ) {
            AndroidView(
                factory = { viewContext ->
                    MiniAppWebViewPool
                        .acquire(viewContext)
                        .apply {
                            layoutParams =
                                ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                )
                            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
                            isVerticalScrollBarEnabled = true
                            isHorizontalScrollBarEnabled = false

                            CookieManager.getInstance().let { cookieManager ->
                                cookieManager.setAcceptCookie(true)
                                cookieManager.setAcceptThirdPartyCookies(this, true)
                            }

                            settings.apply {
                                javaScriptEnabled = true
                                domStorageEnabled = true
                                @Suppress("DEPRECATION")
                                databaseEnabled = true
                                cacheMode =
                                    if (isNetworkAvailable(viewContext)) {
                                        WebSettings.LOAD_DEFAULT
                                    } else {
                                        WebSettings.LOAD_CACHE_ELSE_NETWORK
                                    }
                                setGeolocationEnabled(true)

                                // Match mobile Chrome viewport & responsive scaling
                                useWideViewPort = true
                                loadWithOverviewMode = true
                                layoutAlgorithm = WebSettings.LayoutAlgorithm.TEXT_AUTOSIZING
                                setSupportZoom(true)
                                builtInZoomControls = true
                                displayZoomControls = false
                                mediaPlaybackRequiresUserGesture = false
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    isAlgorithmicDarkeningAllowed = false
                                }
                                @Suppress("DEPRECATION")
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                    forceDark = WebSettings.FORCE_DARK_OFF
                                }
                                userAgentString =
                                    userAgentString
                                        .replace("; wv)", ")")
                                        .replace("; wv", "")

                                // Zero-trust local file isolation
                                allowFileAccess = false
                                allowContentAccess = false
                                @Suppress("DEPRECATION")
                                allowFileAccessFromFileURLs = false
                                @Suppress("DEPRECATION")
                                allowUniversalAccessFromFileURLs = false
                            }

                            val bridge = HustleBridgeImpl(
                                appId = appId,
                                onPaymentRequested = { request ->
                                    pendingPayment = request
                                },
                                getPublicProfile = {
                                    """{"appId":"$appId","platform":"HustleHub-Android","version":"1.0"}"""
                                },
                                onClose = onBack,
                                isOriginAllowed = {
                                    HustleBridgeImpl.isSameOrigin(currentPageUrl, effectiveEntryUrl)
                                },
                                checkPermission = { permissionName ->
                                    runCatching {
                                        val type = MiniAppPermissionType.valueOf(permissionName.uppercase())
                                        permissionStore.isGranted(appId, listOf(type))
                                    }.getOrDefault(false)
                                },
                                isCapabilityAllowed = { capability ->
                                    policy.hasCapability(capability)
                                },
                            )
                            addJavascriptInterface(bridge, "HustleBridge")

                            webViewClient = object : WebViewClient() {
                                override fun shouldInterceptRequest(
                                    view: WebView,
                                    request: WebResourceRequest,
                                ): WebResourceResponse? {
                                    return interceptLocalMiniAppRequest(
                                        context = view.context,
                                        appId = appId,
                                        requestUri = request.url,
                                    ) ?: super.shouldInterceptRequest(view, request)
                                }

                                override fun onPageStarted(
                                    view: WebView,
                                    url: String?,
                                    favicon: Bitmap?,
                                ) {
                                    if (!url.isNullOrBlank() &&
                                        !url.startsWith("chrome-error://") &&
                                        url != "about:blank" &&
                                        !url.startsWith("data:")
                                    ) {
                                        currentPageUrl = url
                                    }
                                    super.onPageStarted(view, url, favicon)
                                }

                                override fun onPageFinished(
                                    view: WebView,
                                    url: String?,
                                ) {
                                    telemetry.onFirstPageFinished()
                                    webViewCanGoBack = canWebViewGoBack(view)
                                    isPullRefreshing = false
                                    if (url?.startsWith("chrome-error://") == true ||
                                        view.url?.startsWith("chrome-error://") == true ||
                                        view.title?.contains("Webpage not available", ignoreCase = true) == true
                                    ) {
                                        view.stopLoading()
                                        isRetrying = false
                                        hasNetworkError = true
                                    } else if (url != "about:blank" &&
                                        !url.isNullOrBlank() &&
                                        !url.startsWith("data:")
                                    ) {
                                        view.evaluateJavascript(
                                            "(function(){var t=((document.body&&document.body.innerText)||(document.documentElement&&document.documentElement.textContent)||'');return t.indexOf('Webpage not available')!==-1||t.indexOf('could not be loaded')!==-1||t.indexOf('ERR_INTERNET_DISCONNECTED')!==-1||t.indexOf('ERR_NAME_NOT_RESOLVED')!==-1||t.indexOf('ERR_FAILED')!==-1||t.indexOf('net::ERR_')!==-1;})()",
                                        ) { result ->
                                            if (result == "true") {
                                                view.stopLoading()
                                                isRetrying = false
                                                hasNetworkError = true
                                            } else if (result == "false" && isRetrying) {
                                                isRetrying = false
                                                hasNetworkError = false
                                            }
                                        }
                                        view.evaluateJavascript(
                                            "(function(){var h=getComputedStyle(document.documentElement).overscrollBehaviorY;var b=document.body?getComputedStyle(document.body).overscrollBehaviorY:'auto';return h==='contain'||h==='none'||b==='contain'||b==='none';})()",
                                        ) { ownPtr ->
                                            hasOwnPullToRefresh = (ownPtr == "true")
                                        }
                                        view.evaluateJavascript(
                                            "(function(){var m=document.querySelector('meta[name=\"theme-color\"]');if(m&&m.content)return m.content;var b=document.body?getComputedStyle(document.body).backgroundColor:'';if(b&&b!=='rgba(0, 0, 0, 0)'&&b!=='transparent')return b;return getComputedStyle(document.documentElement).backgroundColor||'';})()",
                                        ) { rawColor ->
                                            parseCssColor(rawColor)?.let { parsed ->
                                                miniAppSystemBarBg = parsed
                                            }
                                        }
                                    }
                                    super.onPageFinished(view, url)
                                }

                                override fun onReceivedError(
                                    view: WebView,
                                    request: WebResourceRequest,
                                    error: WebResourceError,
                                ) {
                                    if (request.isForMainFrame) {
                                        view.stopLoading()
                                        isRetrying = false
                                        isPullRefreshing = false
                                        hasNetworkError = true
                                        telemetry.onNetworkError("${error.errorCode}: ${error.description}")
                                    }
                                    super.onReceivedError(view, request, error)
                                }

                                override fun onRenderProcessGone(
                                    view: WebView,
                                    detail: RenderProcessGoneDetail,
                                ): Boolean {
                                    val didCrash =
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                            detail.didCrash()
                                        } else {
                                            true
                                        }
                                    telemetry.onRendererCrash(didCrash)
                                    rendererCrashed = true
                                    webviewRef = null
                                    runCatching {
                                        (view.parent as? ViewGroup)?.removeView(view)
                                        view.destroy()
                                    }
                                    return true
                                }

                                override fun shouldOverrideUrlLoading(
                                    view: WebView,
                                    request: WebResourceRequest,
                                ): Boolean {
                                    val uri = request.url
                                    val scheme = uri.scheme?.lowercase() ?: return false
                                    return when (scheme) {
                                        "https" -> false
                                        "http" -> {
                                            if (policy.requireHttps) {
                                                Timber
                                                    .tag("MiniAppSecurity")
                                                    .w("[$appId] Blocked insecure http:// navigation: $uri")
                                                true
                                            } else {
                                                false
                                            }
                                        }
                                        else -> {
                                            runCatching {
                                                val intent = Intent(Intent.ACTION_VIEW, uri)
                                                view.context.startActivity(intent)
                                            }
                                            true
                                        }
                                    }
                                }

                                override fun doUpdateVisitedHistory(
                                    view: WebView,
                                    url: String,
                                    isReload: Boolean,
                                ) {
                                    if (!url.startsWith("chrome-error://") &&
                                        url != "about:blank" &&
                                        !url.startsWith("data:")
                                    ) {
                                        currentPageUrl = url
                                    }
                                    webViewCanGoBack = canWebViewGoBack(view)
                                }
                            }

                            setDownloadListener { downloadUrl, _, _, _, _ ->
                                val uri = Uri.parse(downloadUrl)
                                if (uri.scheme == "https") {
                                    runCatching {
                                        viewContext.startActivity(Intent(Intent.ACTION_VIEW, uri))
                                    }.onFailure { e ->
                                        Timber.w(e, "No handler for mini-app download URL")
                                    }
                                }
                            }

                            webChromeClient = object : WebChromeClient() {
                                override fun onConsoleMessage(consoleMessage: ConsoleMessage): Boolean {
                                    val msg = consoleMessage.message()
                                    if (consoleMessage.messageLevel() == ConsoleMessage.MessageLevel.ERROR) {
                                        telemetry.onJsError(
                                            "${consoleMessage.sourceId()}:${consoleMessage.lineNumber()} $msg",
                                        )
                                    }
                                    return super.onConsoleMessage(consoleMessage)
                                }

                                override fun onProgressChanged(
                                    view: WebView,
                                    newProgress: Int,
                                ) {
                                    loadingProgress = newProgress
                                    webViewCanGoBack = canWebViewGoBack(view)
                                }

                                override fun onPermissionRequest(request: PermissionRequest) {
                                    val permissionTypes = mapWebResourcesToPermissionTypes(request.resources)
                                    if (permissionTypes.isEmpty()) {
                                        request.deny()
                                        return
                                    }
                                    val pending =
                                        PendingMiniAppPermission.WebResources(
                                            request = request,
                                            types = permissionTypes,
                                        )
                                    if (permissionStore.isGranted(appId, permissionTypes)) {
                                        grantWithRuntimeCheck(pending)
                                        return
                                    }
                                    when (val existing = pendingPermissionDialog) {
                                        is PendingMiniAppPermission.WebResources -> existing.request.deny()
                                        is PendingMiniAppPermission.Geolocation ->
                                            existing.callback.invoke(existing.origin, false, false)
                                        null -> Unit
                                    }
                                    pendingPermissionDialog = pending
                                }

                                override fun onPermissionRequestCanceled(request: PermissionRequest) {
                                    val current = pendingPermissionDialog
                                    if (current is PendingMiniAppPermission.WebResources && current.request == request) {
                                        pendingPermissionDialog = null
                                    }
                                }

                                override fun onGeolocationPermissionsShowPrompt(
                                    origin: String,
                                    callback: GeolocationPermissions.Callback,
                                ) {
                                    val pending =
                                        PendingMiniAppPermission.Geolocation(
                                            origin = origin,
                                            callback = callback,
                                        )
                                    if (permissionStore.isGranted(appId, pending.types)) {
                                        grantWithRuntimeCheck(pending)
                                        return
                                    }
                                    when (val existing = pendingPermissionDialog) {
                                        is PendingMiniAppPermission.WebResources -> existing.request.deny()
                                        is PendingMiniAppPermission.Geolocation ->
                                            existing.callback.invoke(existing.origin, false, false)
                                        null -> Unit
                                    }
                                    pendingPermissionDialog = pending
                                }

                                override fun onGeolocationPermissionsHidePrompt() {
                                    if (pendingPermissionDialog is PendingMiniAppPermission.Geolocation) {
                                        pendingPermissionDialog = null
                                    }
                                }

                                override fun onShowFileChooser(
                                    webView: WebView,
                                    filePathCallback: ValueCallback<Array<Uri>>,
                                    fileChooserParams: FileChooserParams,
                                ): Boolean {
                                    pendingFilePathCallback?.onReceiveValue(null)
                                    pendingFilePathCallback = filePathCallback

                                    val chooserIntent =
                                        runCatching { fileChooserParams.createIntent() }
                                            .getOrElse {
                                                Intent(Intent.ACTION_GET_CONTENT).apply {
                                                    addCategory(Intent.CATEGORY_OPENABLE)
                                                    type = "*/*"
                                                }
                                            }

                                    return try {
                                        fileChooserLauncher.launch(chooserIntent)
                                        true
                                    } catch (e: ActivityNotFoundException) {
                                        Timber.w(e, "No file chooser activity found for mini-app")
                                        pendingFilePathCallback?.onReceiveValue(null)
                                        pendingFilePathCallback = null
                                        false
                                    }
                                }
                            }
                            if (isLocalMiniApp || isNetworkAvailable(viewContext)) {
                                loadUrl(effectiveEntryUrl)
                            }
                        }.also { webviewRef = it }
                },
                update = { webView ->
                    webView.smartPullToRefreshEnabled = !hasOwnPullToRefresh
                    webView.visibility =
                        if (rendererCrashed || isRetrying || hasNetworkError) {
                            View.GONE
                        } else {
                            View.VISIBLE
                        }
                },
                modifier = Modifier.fillMaxSize(),
            )

            if (rendererCrashed) {
                MiniAppFallbackScreen(
                    appTitle = title,
                    icon = Icons.Filled.ErrorOutline,
                    badgeText = "Session Paused",
                    headline = "Stopped unexpectedly",
                    message = "Your HustleHub session is safe. Return to the app or reopen $title.",
                    isError = true,
                    primaryButtonText = null,
                    onPrimaryClick = null,
                    onBackClick = onBack,
                )
            } else if (isRetrying) {
                MiniAppLoadingScreen(appTitle = title)
            } else if (hasNetworkError) {
                val online = isNetworkAvailable(context)
                MiniAppFallbackScreen(
                    appTitle = title,
                    icon = Icons.Filled.CloudOff,
                    badgeText = if (online) "Connection Issue" else "Offline",
                    headline = if (online) "Unable to connect" else "You're offline",
                    message = if (online) {
                        "We couldn't load $title right now. Please try again in a moment."
                    } else {
                        "Reconnect to the internet and try again."
                    },
                    isError = false,
                    primaryButtonText = "Try Again",
                    onPrimaryClick = {
                        val online = isNetworkAvailable(context)
                        if (!isLocalMiniApp && !online) {
                            hasNetworkError = true
                            isRetrying = false
                        } else {
                            hasNetworkError = false
                            isRetrying = true
                            loadingProgress = 0
                            webviewRef?.let { wv ->
                                wv.settings.cacheMode =
                                    if (online) {
                                        WebSettings.LOAD_DEFAULT
                                    } else {
                                        WebSettings.LOAD_CACHE_ELSE_NETWORK
                                    }
                                wv.loadUrl(currentPageUrl)
                            }
                        }
                    },
                    onBackClick = onBack,
                )
            } else if (loadingProgress < 100) {
                LinearProgressIndicator(
                    progress = { loadingProgress / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        // Native M-Pesa Payment Bottom Sheet
        pendingPayment?.let { request ->
            ModalBottomSheet(
                onDismissRequest = {
                    // User dismissed without paying -> notify JS
                    webviewRef?.let { wv ->
                        HustleBridgeImpl.dispatchPaymentResult(
                            webView = wv,
                            callbackId = request.callbackId,
                            success = false,
                            errorMessage = "Payment cancelled by student",
                        )
                    }
                    pendingPayment = null
                },
                sheetState = rememberModalBottomSheetState(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                ) {
                    Text(
                        text = "Authorize Campus Payment",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "App: $title",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "Purpose: ${request.memo}",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Amount: KES ${request.amount}",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    Button(
                        onClick = {
                            // Simulate successful STK completion for now
                            webviewRef?.let { wv ->
                                HustleBridgeImpl.dispatchPaymentResult(
                                    webView = wv,
                                    callbackId = request.callbackId,
                                    success = true,
                                    receiptNumber = "MHK" + System.currentTimeMillis().toString().takeLast(7),
                                )
                            }
                            pendingPayment = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Pay with M-Pesa")
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            webviewRef?.let { wv ->
                                HustleBridgeImpl.dispatchPaymentResult(
                                    webView = wv,
                                    callbackId = request.callbackId,
                                    success = false,
                                    errorMessage = "User cancelled payment",
                                )
                            }
                            pendingPayment = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Cancel")
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }

        pendingPermissionDialog?.let { pending ->
            MiniAppPermissionDialog(
                appTitle = title,
                permissionTypes = pending.types,
                onAllow = {
                    pendingPermissionDialog = null
                    grantWithRuntimeCheck(pending)
                },
                onDeny = {
                    pendingPermissionDialog = null
                    when (pending) {
                        is PendingMiniAppPermission.WebResources -> pending.request.deny()
                        is PendingMiniAppPermission.Geolocation ->
                            pending.callback.invoke(pending.origin, false, false)
                    }
                },
            )
        }
    }
}

internal fun parseCssColor(rawJsonResult: String?): Color? {
    val trimmed = rawJsonResult?.trim()?.removeSurrounding("\"")?.trim() ?: return null
    if (trimmed.isEmpty() || trimmed == "null" || trimmed == "transparent") return null

    if (trimmed.startsWith("#")) {
        return runCatching {
            Color(android.graphics.Color.parseColor(trimmed))
        }.getOrNull()
    }

    val match = Regex("""rgba?\(\s*(\d+)\s*,\s*(\d+)\s*,\s*(\d+)""").find(trimmed) ?: return null
    val r = match.groupValues[1].toIntOrNull()?.coerceIn(0, 255) ?: return null
    val g = match.groupValues[2].toIntOrNull()?.coerceIn(0, 255) ?: return null
    val b = match.groupValues[3].toIntOrNull()?.coerceIn(0, 255) ?: return null
    return Color(red = r, green = g, blue = b)
}

private fun canWebViewGoBack(view: WebView): Boolean {
    if (!view.canGoBack()) return false
    val list = view.copyBackForwardList()
    val prevIndex = list.currentIndex - 1
    return prevIndex >= 0 && list.getItemAtIndex(prevIndex)?.url != "about:blank"
}

private fun isNetworkAvailable(context: Context): Boolean {
    val cm = context.getSystemService(ConnectivityManager::class.java) ?: return true
    val network = cm.activeNetwork ?: return false
    val capabilities = cm.getNetworkCapabilities(network) ?: return false
    return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
        capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
}

@Composable
private fun MiniAppLoadingScreen(appTitle: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            border = BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
            ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 36.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(48.dp),
                    color = MaterialTheme.colorScheme.primary,
                    strokeWidth = 4.dp,
                )
                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = appTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Connecting...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun MiniAppFallbackScreen(
    appTitle: String,
    icon: ImageVector,
    badgeText: String,
    headline: String,
    message: String,
    isError: Boolean,
    primaryButtonText: String?,
    onPrimaryClick: (() -> Unit)?,
    onBackClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            border = BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
            ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Surface(
                    modifier = Modifier.size(80.dp),
                    shape = CircleShape,
                    color = if (isError) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            modifier = Modifier.size(38.dp),
                            tint = if (isError) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = appTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = headline,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(28.dp))

                if (primaryButtonText != null && onPrimaryClick != null) {
                    Button(
                        onClick = onPrimaryClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = primaryButtonText,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                OutlinedButton(
                    onClick = onBackClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text(
                        text = "Return to HustleHub",
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
}

private const val EXIT_DOUBLE_BACK_WINDOW_MS = 2000L
private const val MINIAPP_LOCAL_HOST_SUFFIX = ".miniapp.hustlehub.local"
private const val FILE_MINIAPP_ASSET_PREFIX = "file:///android_asset/miniapps/"

internal fun normalizeMiniAppEntryUrl(
    appId: String,
    rawUrl: String,
): String {
    if (rawUrl.startsWith(FILE_MINIAPP_ASSET_PREFIX)) {
        val relative = rawUrl.removePrefix(FILE_MINIAPP_ASSET_PREFIX)
        val pathWithoutFolder = relative.substringAfter('/', missingDelimiterValue = "index.html")
        return "https://$appId$MINIAPP_LOCAL_HOST_SUFFIX/$pathWithoutFolder"
    }
    return rawUrl
}

private fun interceptLocalMiniAppRequest(
    context: Context,
    appId: String,
    requestUri: Uri,
): WebResourceResponse? {
    val expectedHost = "$appId$MINIAPP_LOCAL_HOST_SUFFIX"
    if (!requestUri.host.equals(expectedHost, ignoreCase = true)) return null

    val assetFolder = appId.removePrefix("must-")
    val rawPath = requestUri.path
        ?.trimStart('/')
        .orEmpty()
        .ifEmpty { "index.html" }
    if (rawPath.contains("..")) return null

    val candidatePaths =
        listOf(
            "miniapps/$appId/$rawPath",
            "miniapps/$assetFolder/$rawPath",
        ).distinct()

    for (assetPath in candidatePaths) {
        val stream = runCatching { context.assets.open(assetPath) }.getOrNull() ?: continue
        return WebResourceResponse(
            guessMimeType(rawPath),
            "UTF-8",
            stream,
        )
    }
    return null
}

private fun guessMimeType(path: String): String =
    when (path.substringAfterLast('.', "").lowercase()) {
        "html", "htm" -> "text/html"
        "js", "mjs" -> "application/javascript"
        "css" -> "text/css"
        "json" -> "application/json"
        "svg" -> "image/svg+xml"
        "png" -> "image/png"
        "jpg", "jpeg" -> "image/jpeg"
        "webp" -> "image/webp"
        "woff2" -> "font/woff2"
        else -> "application/octet-stream"
    }
