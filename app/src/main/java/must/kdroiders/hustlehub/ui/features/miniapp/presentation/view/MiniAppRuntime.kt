package must.kdroiders.hustlehub.ui.features.miniapp.presentation.view

import android.content.Context
import android.content.MutableContextWrapper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.ViewGroup
import android.webkit.WebView
import androidx.core.view.NestedScrollingChild3
import androidx.core.view.NestedScrollingChildHelper
import androidx.core.view.ViewCompat
import timber.log.Timber
import java.util.ArrayDeque

enum class MiniAppCapability {
    PROFILE,
    PAYMENT,
    AUTH_CODE,
    CAMERA,
    MICROPHONE,
    LOCATION,
    FILE_CHOOSER,
    CLOSE,
}

/**
 * Per-mini-app security and capability policy.
 *
 * Enforces mandatory HTTPS (except local asset origins mapped to https://<appId>.miniapp.hustlehub.local)
 * and restricts which native bridge capabilities a given mini-app may invoke.
 */
data class MiniAppPolicy(
    val appId: String,
    val allowedCapabilities: Set<MiniAppCapability>,
    val requireHttps: Boolean = true,
) {
    fun hasCapability(capability: MiniAppCapability): Boolean = capability in allowedCapabilities

    companion object {
        val DEFAULT_CAPABILITIES: Set<MiniAppCapability> =
            setOf(
                MiniAppCapability.PROFILE,
                MiniAppCapability.PAYMENT,
                MiniAppCapability.AUTH_CODE,
                MiniAppCapability.CAMERA,
                MiniAppCapability.MICROPHONE,
                MiniAppCapability.LOCATION,
                MiniAppCapability.FILE_CHOOSER,
                MiniAppCapability.CLOSE,
            )

        fun forApp(appId: String): MiniAppPolicy =
            MiniAppPolicy(
                appId = appId,
                allowedCapabilities = DEFAULT_CAPABILITIES,
                requireHttps = true,
            )
    }
}

/**
 * Tracks per-mini-app startup latency, JS/network errors, and renderer crashes.
 */
class MiniAppTelemetryTracker(
    private val appId: String,
    private val clockMs: () -> Long = SystemClock::elapsedRealtime,
) {
    private var launchStartMs: Long = clockMs()
    var firstLoadDurationMs: Long? = null
        private set
    var jsErrorCount: Int = 0
        private set
    var networkErrorCount: Int = 0
        private set
    var rendererCrashCount: Int = 0
        private set

    fun onLaunchStarted() {
        launchStartMs = clockMs()
    }

    fun onFirstPageFinished() {
        if (firstLoadDurationMs == null) {
            firstLoadDurationMs = (clockMs() - launchStartMs).coerceAtLeast(0L)
            Timber.tag(TAG).i("[$appId] startup_ms=$firstLoadDurationMs")
        }
    }

    fun onJsError(message: String) {
        jsErrorCount++
        Timber.tag(TAG).w("[$appId] js_error #$jsErrorCount: $message")
    }

    fun onNetworkError(description: String) {
        networkErrorCount++
        Timber.tag(TAG).w("[$appId] network_error #$networkErrorCount: $description")
    }

    fun onRendererCrash(didCrash: Boolean) {
        rendererCrashCount++
        Timber.tag(TAG).e("[$appId] renderer_crash #$rendererCrashCount (didCrash=$didCrash)")
    }

    companion object {
        private const val TAG = "MiniAppTelemetry"
    }
}

/**
 * [WebView] with [NestedScrollingChild3] support so Compose's [PullToRefreshBox]
 * can respond to pull-down gestures when the page is at the top (`scrollY == 0`)
 * without interfering with normal scrolling or mini-apps that handle their own pull-to-refresh.
 */
class NestedScrollingWebView(
    context: Context,
) : WebView(context), NestedScrollingChild3 {
    private val childHelper = NestedScrollingChildHelper(this)
    private val scrollConsumed = IntArray(2)
    private val scrollOffset = IntArray(2)
    private var lastTouchY = 0
    private var isPullingFromTop = false
    var smartPullToRefreshEnabled: Boolean = true

    init {
        isNestedScrollingEnabled = true
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!smartPullToRefreshEnabled) {
            return super.onTouchEvent(event)
        }

        val y = event.y.toInt()
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                lastTouchY = y
                isPullingFromTop = false
                startNestedScroll(ViewCompat.SCROLL_AXIS_VERTICAL, ViewCompat.TYPE_TOUCH)
            }
            MotionEvent.ACTION_MOVE -> {
                var deltaY = lastTouchY - y
                lastTouchY = y

                val atTop = scrollY == 0 && !canScrollVertically(-1)
                if (atTop && (deltaY < 0 || isPullingFromTop)) {
                    if (dispatchNestedPreScroll(0, deltaY, scrollConsumed, scrollOffset, ViewCompat.TYPE_TOUCH)) {
                        deltaY -= scrollConsumed[1]
                    }
                    if (deltaY < 0) {
                        scrollConsumed[1] = 0
                        dispatchNestedScroll(0, 0, 0, deltaY, scrollOffset, ViewCompat.TYPE_TOUCH, scrollConsumed)
                        if (scrollConsumed[1] != 0) {
                            isPullingFromTop = true
                        }
                    } else if (isPullingFromTop && scrollConsumed[1] == 0) {
                        isPullingFromTop = false
                    }
                }
            }
            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_CANCEL,
            -> {
                if (isPullingFromTop) {
                    if (!dispatchNestedPreFling(0f, 0f)) {
                        dispatchNestedFling(0f, 0f, false)
                    }
                }
                isPullingFromTop = false
                stopNestedScroll(ViewCompat.TYPE_TOUCH)
            }
        }
        return super.onTouchEvent(event)
    }

    override fun setNestedScrollingEnabled(enabled: Boolean) {
        childHelper.isNestedScrollingEnabled = enabled
    }

    override fun isNestedScrollingEnabled(): Boolean = childHelper.isNestedScrollingEnabled

    override fun startNestedScroll(
        axes: Int,
        type: Int,
    ): Boolean = childHelper.startNestedScroll(axes, type)

    override fun stopNestedScroll(type: Int) {
        childHelper.stopNestedScroll(type)
    }

    override fun hasNestedScrollingParent(type: Int): Boolean = childHelper.hasNestedScrollingParent(type)

    override fun dispatchNestedScroll(
        dxConsumed: Int,
        dyConsumed: Int,
        dxUnconsumed: Int,
        dyUnconsumed: Int,
        offsetInWindow: IntArray?,
        type: Int,
        consumed: IntArray,
    ) {
        childHelper.dispatchNestedScroll(
            dxConsumed,
            dyConsumed,
            dxUnconsumed,
            dyUnconsumed,
            offsetInWindow,
            type,
            consumed,
        )
    }

    override fun dispatchNestedScroll(
        dxConsumed: Int,
        dyConsumed: Int,
        dxUnconsumed: Int,
        dyUnconsumed: Int,
        offsetInWindow: IntArray?,
        type: Int,
    ): Boolean =
        childHelper.dispatchNestedScroll(
            dxConsumed,
            dyConsumed,
            dxUnconsumed,
            dyUnconsumed,
            offsetInWindow,
            type,
        )

    override fun dispatchNestedPreScroll(
        dx: Int,
        dy: Int,
        consumed: IntArray?,
        offsetInWindow: IntArray?,
        type: Int,
    ): Boolean = childHelper.dispatchNestedPreScroll(dx, dy, consumed, offsetInWindow, type)

    override fun dispatchNestedFling(
        velocityX: Float,
        velocityY: Float,
        consumed: Boolean,
    ): Boolean = childHelper.dispatchNestedFling(velocityX, velocityY, consumed)

    override fun dispatchNestedPreFling(
        velocityX: Float,
        velocityY: Float,
    ): Boolean = childHelper.dispatchNestedPreFling(velocityX, velocityY)
}

/**
 * Pre-warms and recycles [WebView] instances using [MutableContextWrapper] so opening
 * a mini-app avoids cold WebView initialization overhead while keeping DOM/bridge state clean.
 */
object MiniAppWebViewPool {
    private const val MAX_POOL_SIZE = 2
    private val pool = ArrayDeque<NestedScrollingWebView>()

    fun warmUp(context: Context) {
        if (pool.size >= MAX_POOL_SIZE) return
        val appContext = context.applicationContext
        val webView = NestedScrollingWebView(MutableContextWrapper(appContext))
        pool.addLast(webView)
    }

    fun acquire(context: Context): NestedScrollingWebView {
        val webView =
            if (pool.isNotEmpty()) {
                pool.removeFirst()
            } else {
                NestedScrollingWebView(MutableContextWrapper(context.applicationContext))
            }
        webView.smartPullToRefreshEnabled = true
        (webView.context as? MutableContextWrapper)?.baseContext = context
        return webView
    }

    fun recycle(webView: WebView) {
        runCatching {
            (webView.parent as? ViewGroup)?.removeView(webView)
            webView.stopLoading()
            webView.removeJavascriptInterface("HustleBridge")
            webView.loadUrl("about:blank")
            webView.clearHistory()
            (webView.context as? MutableContextWrapper)?.baseContext =
                webView.context.applicationContext

            if (webView is NestedScrollingWebView && pool.size < MAX_POOL_SIZE) {
                pool.addLast(webView)
            } else {
                webView.destroy()
            }
        }.onFailure {
            runCatching { webView.destroy() }
        }
    }
}
