package must.kdroiders.hustlehub.ui.features.feedback.presentation.viewmodel

import android.app.Activity
import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import must.kdroiders.hustlehub.core.review.AppReviewManager
import must.kdroiders.hustlehub.ui.features.feedback.data.remote.dto.AppFeedbackRemoteDto
import must.kdroiders.hustlehub.ui.features.feedback.data.remote.dto.CreateAppFeedbackRequestDto
import must.kdroiders.hustlehub.ui.features.feedback.domain.repository.AppFeedbackRepository
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AppRatingViewModelTest {
    private val testDispatcher = UnconfinedTestDispatcher()

    private class FakeAppFeedbackRepository : AppFeedbackRepository {
        var nextResult: Result<AppFeedbackRemoteDto> = Result.success(
            AppFeedbackRemoteDto(
                id = "fb-1",
                userId = "u-1",
                rating = 3,
                category = "BUG",
                status = "NEW",
                createdAt = "2026-12-02T10:00:00Z",
            ),
        )
        var lastRequest: CreateAppFeedbackRequestDto? = null

        override suspend fun submitFeedback(request: CreateAppFeedbackRequestDto): Result<AppFeedbackRemoteDto> {
            lastRequest = request
            return nextResult
        }
    }

    private class FakeAppReviewManager : AppReviewManager {
        override suspend fun isEligibleForReview(): Boolean = true
        override suspend fun recordAppOpen() = Unit
        override suspend fun recordSignificantAction() = Unit
        override suspend fun launchReviewIfEligible(activity: Activity): Boolean = true
        override suspend fun launchDirectReview(activity: Activity): Boolean = true
        override fun openPlayStorePage(context: Context) = Unit
    }

    private lateinit var repository: FakeAppFeedbackRepository
    private lateinit var viewModel: AppRatingViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        repository = FakeAppFeedbackRepository()
        viewModel = AppRatingViewModel(repository, FakeAppReviewManager())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `submitFeedback success sets isSuccess and invokes onComplete`() =
        runTest {
            var completed = false

            viewModel.submitFeedback(rating = 3, category = "UX", comment = "   ", onComplete = { completed = true })

            val state = viewModel.uiState.value
            assertTrue(completed)
            assertTrue(state.isSuccess)
            assertFalse(state.isSubmitting)
            assertNull(state.error)
            assertNull(repository.lastRequest?.comment)
        }

    @Test
    fun `submitFeedback failure sets error message`() =
        runTest {
            repository.nextResult = Result.failure(IllegalStateException("Server unavailable"))
            var completed = false

            viewModel.submitFeedback(rating = 1, category = "CRASH", comment = "App froze", onComplete = { completed = true })

            val state = viewModel.uiState.value
            assertFalse(completed)
            assertFalse(state.isSuccess)
            assertFalse(state.isSubmitting)
            assertEquals("Server unavailable", state.error)
        }

    @Test
    fun `clearState resets uiState`() =
        runTest {
            repository.nextResult = Result.failure(IllegalStateException("Boom"))
            viewModel.submitFeedback(1, "BUG", "Err") {}

            viewModel.clearState()

            assertEquals(AppRatingUiState(), viewModel.uiState.value)
        }
}
