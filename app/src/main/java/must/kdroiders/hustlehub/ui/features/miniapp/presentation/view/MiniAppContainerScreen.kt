package must.kdroiders.hustlehub.ui.features.miniapp.presentation.view

import android.Manifest
import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.PermissionRequest
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import must.kdroiders.hustlehub.ui.features.miniapp.presentation.bridge.HustleBridgeImpl
import must.kdroiders.hustlehub.ui.features.miniapp.presentation.bridge.MiniAppPaymentRequest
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
    var webViewCanGoBack by remember { mutableStateOf(false) }
    var webviewRef by remember { mutableStateOf<WebView?>(null) }
    var loadingProgress by remember { mutableIntStateOf(0) }
    var pendingPayment by remember { mutableStateOf<MiniAppPaymentRequest?>(null) }
    var pendingPermissionDialog by remember { mutableStateOf<PendingMiniAppPermission?>(null) }
    var awaitingRuntimePermission by remember { mutableStateOf<PendingMiniAppPermission?>(null) }
    var pendingFilePathCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }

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
                    pending.callback.invoke(pending.origin, granted, false)
                }
                null -> Unit
            }
            awaitingRuntimePermission = null
        }

    val fileChooserLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.StartActivityForResult(),
        ) { result ->
            val uris = extractFileChooserUris(result.resultCode, result.data)
            pendingFilePathCallback?.onReceiveValue(uris)
            pendingFilePathCallback = null
        }

    DisposableEffect(Unit) {
        onDispose {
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

    BackHandler(enabled = webViewCanGoBack) {
        webviewRef?.goBack()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = {
                        if (webViewCanGoBack) webviewRef?.goBack() else onBack()
                    }) {
                        Icon(
                            imageVector = if (webViewCanGoBack) {
                                Icons.AutoMirrored.Filled.ArrowBack
                            } else {
                                Icons.Filled.Close
                            },
                            contentDescription = if (webViewCanGoBack) "Go Back" else "Close mini-app",
                        )
                    }
                },
                actions = {
                    IconButton(onClick = {
                        webviewRef?.reload()
                    }) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Reload",
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding(),
        ) {
            AndroidView(
                factory = { viewContext ->
                    WebView(viewContext)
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
                                setGeolocationEnabled(true)

                                // Match mobile Chrome viewport & responsive scaling
                                useWideViewPort = true
                                loadWithOverviewMode = true
                                layoutAlgorithm = WebSettings.LayoutAlgorithm.TEXT_AUTOSIZING
                                setSupportZoom(true)
                                builtInZoomControls = true
                                displayZoomControls = false
                                mediaPlaybackRequiresUserGesture = false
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
                            )
                            addJavascriptInterface(bridge, "HustleBridge")

                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView,
                                    request: WebResourceRequest,
                                ): Boolean {
                                    val uri = request.url
                                    val scheme = uri.scheme ?: return false
                                    return when (scheme) {
                                        "https", "http", "file" -> false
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
                                    webViewCanGoBack = view.canGoBack()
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
                                override fun onProgressChanged(
                                    view: WebView,
                                    newProgress: Int,
                                ) {
                                    loadingProgress = newProgress
                                    webViewCanGoBack = view.canGoBack()
                                }

                                override fun onPermissionRequest(request: PermissionRequest) {
                                    val permissionTypes = mapWebResourcesToPermissionTypes(request.resources)
                                    if (permissionTypes.isEmpty()) {
                                        request.deny()
                                        return
                                    }
                                    when (val existing = pendingPermissionDialog) {
                                        is PendingMiniAppPermission.WebResources -> existing.request.deny()
                                        is PendingMiniAppPermission.Geolocation ->
                                            existing.callback.invoke(existing.origin, false, false)
                                        null -> Unit
                                    }
                                    pendingPermissionDialog =
                                        PendingMiniAppPermission.WebResources(
                                            request = request,
                                            types = permissionTypes,
                                        )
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
                                    when (val existing = pendingPermissionDialog) {
                                        is PendingMiniAppPermission.WebResources -> existing.request.deny()
                                        is PendingMiniAppPermission.Geolocation ->
                                            existing.callback.invoke(existing.origin, false, false)
                                        null -> Unit
                                    }
                                    pendingPermissionDialog =
                                        PendingMiniAppPermission.Geolocation(
                                            origin = origin,
                                            callback = callback,
                                        )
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
                            loadUrl(url)
                        }.also { webviewRef = it }
                },
                modifier = Modifier.fillMaxSize(),
            )

            if (loadingProgress < 100) {
                LinearProgressIndicator(
                    progress = { loadingProgress / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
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
                            pending.callback.invoke(pending.origin, true, false)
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
