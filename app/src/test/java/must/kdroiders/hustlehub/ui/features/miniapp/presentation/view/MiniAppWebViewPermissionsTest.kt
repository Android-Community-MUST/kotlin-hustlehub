package must.kdroiders.hustlehub.ui.features.miniapp.presentation.view

import android.Manifest
import android.webkit.PermissionRequest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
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
}
