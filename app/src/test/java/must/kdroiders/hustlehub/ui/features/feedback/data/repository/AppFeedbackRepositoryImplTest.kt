package must.kdroiders.hustlehub.ui.features.feedback.data.repository

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import must.kdroiders.hustlehub.core.api.ApiResponse
import must.kdroiders.hustlehub.ui.features.feedback.data.remote.AppFeedbackApiService
import must.kdroiders.hustlehub.ui.features.feedback.data.remote.dto.AppFeedbackRemoteDto
import must.kdroiders.hustlehub.ui.features.feedback.data.remote.dto.CreateAppFeedbackRequestDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class AppFeedbackRepositoryImplTest {
    private class FakeAppFeedbackApiService(
        var handler: suspend (CreateAppFeedbackRequestDto) -> ApiResponse<AppFeedbackRemoteDto>,
    ) : AppFeedbackApiService {
        override suspend fun submitFeedback(body: CreateAppFeedbackRequestDto): ApiResponse<AppFeedbackRemoteDto> = handler(body)
    }

    private fun sampleDto() =
        AppFeedbackRemoteDto(
            id = "fb-1",
            userId = "user-1",
            rating = 4,
            category = "UX",
            comment = "Smooth",
            status = "NEW",
            createdAt = "2026-12-02T10:00:00Z",
        )

    @Test
    fun `submitFeedback returns success when data is present`() =
        runTest {
            val api = FakeAppFeedbackApiService { ApiResponse(true, "Saved", sampleDto()) }
            val repo = AppFeedbackRepositoryImpl(api)

            val result = repo.submitFeedback(CreateAppFeedbackRequestDto(rating = 4, category = "UX"))

            assertTrue(result.isSuccess)
            assertEquals("fb-1", result.getOrNull()?.id)
        }

    @Test
    fun `submitFeedback returns failure when data is null`() =
        runTest {
            val api = FakeAppFeedbackApiService { ApiResponse(false, "Validation error", null) }
            val repo = AppFeedbackRepositoryImpl(api)

            val result = repo.submitFeedback(CreateAppFeedbackRequestDto(rating = 4, category = "UX"))

            assertTrue(result.isFailure)
            assertEquals("Validation error", result.exceptionOrNull()?.message)
        }

    @Test
    fun `submitFeedback returns failure on network exception`() =
        runTest {
            val api = FakeAppFeedbackApiService { throw IOException("No network") }
            val repo = AppFeedbackRepositoryImpl(api)

            val result = repo.submitFeedback(CreateAppFeedbackRequestDto(rating = 2, category = "BUG"))

            assertTrue(result.isFailure)
            assertTrue(result.exceptionOrNull() is IOException)
        }

    @Test(expected = CancellationException::class)
    fun `submitFeedback rethrows CancellationException`() =
        runTest {
            val api = FakeAppFeedbackApiService { throw CancellationException("Cancelled") }
            val repo = AppFeedbackRepositoryImpl(api)

            repo.submitFeedback(CreateAppFeedbackRequestDto(rating = 5, category = "OTHER"))
        }
}
