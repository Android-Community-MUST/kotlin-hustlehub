package must.kdroiders.hustlehub.core.api

import com.google.android.gms.tasks.Tasks
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GetTokenResult
import io.mockk.every
import io.mockk.mockk
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.concurrent.Executors

@RunWith(RobolectricTestRunner::class)
class AuthInterceptorTest {
    private fun executeRequest(
        interceptor: AuthInterceptor,
        url: String,
    ): Request {
        var capturedRequest: Request? = null
        val client = OkHttpClient
            .Builder()
            .addInterceptor(interceptor)
            .addInterceptor { chain ->
                capturedRequest = chain.request()
                Response
                    .Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body("{}".toResponseBody())
                    .build()
            }.build()

        val executor = Executors.newSingleThreadExecutor()
        try {
            executor
                .submit {
                    client.newCall(Request.Builder().url(url).build()).execute().close()
                }.get()
        } finally {
            executor.shutdown()
        }
        return requireNotNull(capturedRequest)
    }

    private fun mockedFirebaseAuth(token: String): FirebaseAuth {
        val tokenResult = mockk<GetTokenResult>()
        every { tokenResult.token } returns token
        val user = mockk<FirebaseUser>()
        every { user.getIdToken(false) } returns Tasks.forResult(tokenResult)
        val auth = mockk<FirebaseAuth>()
        every { auth.currentUser } returns user
        return auth
    }

    @Test
    fun `attaches Authorization header for matching backend host`() {
        val interceptor = AuthInterceptor(
            firebaseAuth = mockedFirebaseAuth("test-jwt-123"),
            allowedHost = "api.hustlehub.app",
        )

        val captured = executeRequest(interceptor, "https://api.hustlehub.app/api/v1/services")

        assertEquals("Bearer test-jwt-123", captured.header("Authorization"))
    }

    @Test
    fun `does not attach Authorization header for third-party hosts`() {
        val interceptor = AuthInterceptor(
            firebaseAuth = mockedFirebaseAuth("test-jwt-123"),
            allowedHost = "api.hustlehub.app",
        )

        val captured = executeRequest(interceptor, "https://firebasestorage.googleapis.com/v0/b/bucket/img.jpg")

        assertNull(captured.header("Authorization"))
    }

    @Test
    fun `does not attach Authorization header when user is signed out`() {
        val auth = mockk<FirebaseAuth>()
        every { auth.currentUser } returns null
        val interceptor = AuthInterceptor(firebaseAuth = auth, allowedHost = "api.hustlehub.app")

        val captured = executeRequest(interceptor, "https://api.hustlehub.app/api/v1/services")

        assertNull(captured.header("Authorization"))
    }
}
