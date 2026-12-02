package must.kdroiders.hustlehub.ui.features.admin.presentation.viewmodel

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import must.kdroiders.hustlehub.ui.features.admin.domain.model.AdminAnalytics
import must.kdroiders.hustlehub.ui.features.admin.domain.repository.AdminRepository
import must.kdroiders.hustlehub.ui.features.feedback.data.remote.dto.AppFeedbackRemoteDto
import must.kdroiders.hustlehub.ui.features.miniapp.data.remote.dto.MiniAppRemoteDto
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AdminViewModelTest {
    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var adminRepository: AdminRepository
    private lateinit var viewModel: AdminViewModel

    private fun sampleMiniApp(status: String = "PENDING_REVIEW") =
        MiniAppRemoteDto(
            id = "app-uuid-1",
            appId = "must-canteen",
            title = "MUST Canteen",
            description = "Order meals",
            entryUrl = "https://canteen.must.ac.ke",
            category = "SERVICES",
            status = status,
            developerId = "dev-1",
            createdAt = "2026-12-02T10:00:00Z",
        )

    private fun sampleFeedback(status: String = "NEW") =
        AppFeedbackRemoteDto(
            id = "fb-1",
            userId = "user-1",
            rating = 2,
            category = "UX",
            comment = "Slow",
            status = status,
            createdAt = "2026-12-02T10:00:00Z",
        )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        adminRepository = mockk(relaxed = true)
        coEvery { adminRepository.getAnalytics() } returns Result.success(
            AdminAnalytics(0, 0, 0, 0, 0.0),
        )
        coEvery { adminRepository.getReports(any(), any(), any()) } returns Result.success(emptyList())
        coEvery { adminRepository.getUsers(any(), any()) } returns Result.success(emptyList())
        coEvery { adminRepository.getPendingMiniApps(any(), any()) } returns Result.success(listOf(sampleMiniApp()))
        coEvery { adminRepository.getAppFeedback(any(), any(), any(), any()) } returns Result.success(listOf(sampleFeedback()))
        viewModel = AdminViewModel(adminRepository)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `approveMiniApp updates successMessage and reloads pending apps`() =
        runTest {
            coEvery { adminRepository.reviewMiniApp("app-uuid-1", "ACTIVE", null) } returns
                Result.success(sampleMiniApp("ACTIVE"))

            viewModel.approveMiniApp("app-uuid-1")

            assertEquals("Mini-app approved and published successfully.", viewModel.uiState.value.successMessage)
            assertFalse(viewModel.uiState.value.isActionLoading)
            coVerify(atLeast = 2) { adminRepository.getPendingMiniApps(any(), any()) }
        }

    @Test
    fun `rejectMiniApp with blank reason sets validation error without calling repository`() =
        runTest {
            viewModel.rejectMiniApp("app-uuid-1", "   ")

            assertEquals("Feedback or reason is required to reject a mini-app.", viewModel.uiState.value.error)
            coVerify(exactly = 0) { adminRepository.reviewMiniApp(any(), "REJECTED", any()) }
        }

    @Test
    fun `loadAppFeedback populates appFeedback list`() =
        runTest {
            viewModel.loadAppFeedback()

            assertEquals(1, viewModel.uiState.value.appFeedback.size)
            assertNull(viewModel.uiState.value.error)
        }

    @Test
    fun `updateFeedbackStatus failure exposes error message`() =
        runTest {
            coEvery { adminRepository.updateFeedbackStatus("fb-1", "RESOLVED", "Fixed") } returns
                Result.failure(IllegalStateException("Update failed"))

            viewModel.updateFeedbackStatus("fb-1", "RESOLVED", "Fixed")

            assertEquals("Update failed", viewModel.uiState.value.error)
            assertFalse(viewModel.uiState.value.isActionLoading)
        }
}
