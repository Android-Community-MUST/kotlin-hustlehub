package must.kdroiders.hustlehub.ui.features.miniapp.presentation.view

import android.Manifest
import android.content.SharedPreferences
import android.webkit.PermissionRequest
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MiniAppWebViewPermissionsTest {
    @Test
    fun `mapWebResourcesToAndroidPermissions maps camera and microphone`() {
        val resources =
            arrayOf(
                PermissionRequest.RESOURCE_VIDEO_CAPTURE,
                PermissionRequest.RESOURCE_AUDIO_CAPTURE,
            )

        val result = mapWebResourcesToAndroidPermissions(resources)

        assertEquals(
            listOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO),
            result,
        )
    }

    @Test
    fun `mapWebResourcesToAndroidPermissions ignores unsupported resources`() {
        val resources =
            arrayOf(
                PermissionRequest.RESOURCE_MIDI_SYSEX,
                PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID,
            )

        val result = mapWebResourcesToAndroidPermissions(resources)

        assertTrue(result.isEmpty())
    }

    @Test
    fun `mapWebResourcesToPermissionTypes maps camera and microphone types`() {
        val resources =
            arrayOf(
                PermissionRequest.RESOURCE_VIDEO_CAPTURE,
                PermissionRequest.RESOURCE_AUDIO_CAPTURE,
                PermissionRequest.RESOURCE_VIDEO_CAPTURE,
            )

        val result = mapWebResourcesToPermissionTypes(resources)

        assertEquals(
            listOf(MiniAppPermissionType.CAMERA, MiniAppPermissionType.MICROPHONE),
            result,
        )
    }

    @Test
    fun `filterGrantedWebResources returns only granted and supported resources`() {
        val resources =
            arrayOf(
                PermissionRequest.RESOURCE_VIDEO_CAPTURE,
                PermissionRequest.RESOURCE_AUDIO_CAPTURE,
                PermissionRequest.RESOURCE_MIDI_SYSEX,
                "android.webkit.resource.UNKNOWN",
            )

        val granted =
            filterGrantedWebResources(resources) { permission ->
                permission == Manifest.permission.CAMERA
            }

        assertArrayEquals(
            arrayOf(
                PermissionRequest.RESOURCE_VIDEO_CAPTURE,
                PermissionRequest.RESOURCE_MIDI_SYSEX,
            ),
            granted,
        )
    }

    @Test
    fun `filterGrantedWebResources returns empty when all permissions denied`() {
        val resources =
            arrayOf(
                PermissionRequest.RESOURCE_VIDEO_CAPTURE,
                PermissionRequest.RESOURCE_AUDIO_CAPTURE,
            )

        val granted = filterGrantedWebResources(resources) { false }

        assertEquals(0, granted.size)
    }

    @Test
    fun `MiniAppPermissionStore persists grants per appId`() {
        val backing = mutableMapOf<String, Set<String>>()
        val editor = mockk<SharedPreferences.Editor>(relaxed = true)
        val prefs = mockk<SharedPreferences>()
        every { prefs.getStringSet(any(), any()) } answers {
            backing[arg<String>(0)] ?: arg<Set<String>?>(1)
        }
        every { prefs.edit() } returns editor
        every { editor.putStringSet(any(), any()) } answers {
            backing[arg<String>(0)] = arg<Set<String>>(1).toSet()
            editor
        }
        every { editor.remove(any()) } answers {
            backing.remove(arg<String>(0))
            editor
        }

        val store = MiniAppPermissionStore(prefs)
        assertFalse(store.isGranted("connect-inc", listOf(MiniAppPermissionType.LOCATION)))

        store.grant("connect-inc", listOf(MiniAppPermissionType.LOCATION))
        assertTrue(store.isGranted("connect-inc", listOf(MiniAppPermissionType.LOCATION)))
        assertFalse(store.isGranted("connect-inc", listOf(MiniAppPermissionType.CAMERA)))
        assertFalse(store.isGranted("other-app", listOf(MiniAppPermissionType.LOCATION)))

        store.revokeAll("connect-inc")
        assertFalse(store.isGranted("connect-inc", listOf(MiniAppPermissionType.LOCATION)))
    }

    @Test
    fun `MiniAppPolicy enforces capability matrix`() {
        val restricted =
            MiniAppPolicy(
                appId = "untrusted-app",
                allowedCapabilities = setOf(MiniAppCapability.PROFILE, MiniAppCapability.CLOSE),
                requireHttps = true,
            )

        assertTrue(restricted.hasCapability(MiniAppCapability.PROFILE))
        assertFalse(restricted.hasCapability(MiniAppCapability.PAYMENT))
        assertFalse(restricted.hasCapability(MiniAppCapability.AUTH_CODE))
        assertTrue(restricted.requireHttps)
    }

    @Test
    fun `MiniAppTelemetryTracker records startup and error counts`() {
        var nowMs = 1000L
        val tracker = MiniAppTelemetryTracker(appId = "connect-inc", clockMs = { nowMs })
        tracker.onLaunchStarted()
        nowMs = 1420L
        tracker.onFirstPageFinished()
        nowMs = 2000L
        tracker.onFirstPageFinished()
        tracker.onJsError("ReferenceError: x is not defined")
        tracker.onNetworkError("-2: net::ERR_NAME_NOT_RESOLVED")
        tracker.onRendererCrash(didCrash = true)

        assertEquals(420L, tracker.firstLoadDurationMs)
        assertEquals(1, tracker.jsErrorCount)
        assertEquals(1, tracker.networkErrorCount)
        assertEquals(1, tracker.rendererCrashCount)
    }

    @Test
    fun `parseCssColor parses rgb and ignores transparent`() {
        val rgb = parseCssColor("\"rgb(15, 23, 42)\"")
        assertTrue(rgb != null)
        assertEquals(0, (rgb!!.red * 255).toInt() - 15)
        assertEquals(0, (rgb.green * 255).toInt() - 23)
        assertEquals(0, (rgb.blue * 255).toInt() - 42)
        assertEquals(null, parseCssColor("\"transparent\""))
        assertEquals(null, parseCssColor("null"))
    }
}
