package must.kdroiders.hustlehub.ui.features.miniapp.presentation.viewmodel

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import must.kdroiders.hustlehub.ui.features.home.presentation.components.CampusMiniAppItem
import must.kdroiders.hustlehub.ui.features.miniapp.data.remote.dto.MiniAppRemoteDto
import must.kdroiders.hustlehub.ui.features.miniapp.data.remote.dto.UpdateMiniAppRequestDto
import must.kdroiders.hustlehub.ui.features.miniapp.domain.repository.MiniAppRepository
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MyMiniAppsViewModelTest {
    private val testDispatcher = UnconfinedTestDispatcher()

    private class FakeMiniAppRepository : MiniAppRepository {
        var myAppsResult: Result<List<MiniAppRemoteDto>> = Result.success(emptyList())
        var deleteResult: Result<Unit> = Result.success(Unit)

        override fun getActiveMiniAppsFlow(): Flow<List<CampusMiniAppItem>> = flowOf(emptyList())
        override suspend fun refreshMiniApps(): Result<Unit> = Result.success(Unit)
        override suspend fun getMyMiniApps(): Result<List<MiniAppRemoteDto>> = myAppsResult
        override suspend fun updateMiniApp(
            id: String,
            request: UpdateMiniAppRequestDto,
        ): Result<MiniAppRemoteDto> = throw UnsupportedOperationException()
        override suspend fun deleteMiniApp(id: String): Result<Unit> = deleteResult
    }

    private fun sampleApp(id: String = "uuid-1") =
        MiniAppRemoteDto(
            id = id,
            appId = "must-canteen",
            title = "MUST Canteen",
            description = "Order meals",
            entryUrl = "https://canteen.must.ac.ke",
            category = "SERVICES",
            status = "PENDING_REVIEW",
            developerId = "dev-1",
            createdAt = "2026-12-02T10:00:00Z",
        )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `init loads developer mini-apps on success`() =
        runTest {
            val repo = FakeMiniAppRepository().apply {
                myAppsResult = Result.success(listOf(sampleApp()))
            }

            val viewModel = MyMiniAppsViewModel(repo)

            val state = viewModel.uiState.value
            assertEquals(1, state.apps.size)
            assertFalse(state.isLoading)
            assertNull(state.error)
        }

    @Test
    fun `loadMyApps failure exposes error message`() =
        runTest {
            val repo = FakeMiniAppRepository().apply {
                myAppsResult = Result.failure(IllegalStateException("Network error"))
            }

            val viewModel = MyMiniAppsViewModel(repo)

            val state = viewModel.uiState.value
            assertEquals("Network error", state.error)
            assertFalse(state.isLoading)
        }

    @Test
    fun `deleteMiniApp failure clears isDeletingId and sets error`() =
        runTest {
            val repo = FakeMiniAppRepository().apply {
                myAppsResult = Result.success(listOf(sampleApp()))
                deleteResult = Result.failure(IllegalStateException("Forbidden"))
            }
            val viewModel = MyMiniAppsViewModel(repo)

            viewModel.deleteMiniApp("uuid-1")

            val state = viewModel.uiState.value
            assertNull(state.isDeletingId)
            assertEquals("Forbidden", state.error)
        }
}
