package must.kdroiders.hustlehub.ui.features.miniapp.presentation.viewmodel

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import must.kdroiders.hustlehub.core.api.ApiResponse
import must.kdroiders.hustlehub.ui.features.media.domain.repository.StorageRepository
import must.kdroiders.hustlehub.ui.features.media.domain.repository.UploadResult
import must.kdroiders.hustlehub.ui.features.miniapp.data.remote.MiniAppApiService
import must.kdroiders.hustlehub.ui.features.miniapp.data.remote.dto.CreateMiniAppRequestDto
import must.kdroiders.hustlehub.ui.features.miniapp.data.remote.dto.MiniAppRemoteDto
import must.kdroiders.hustlehub.ui.features.miniapp.data.remote.dto.UpdateMiniAppRequestDto
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SubmitMiniAppViewModelTest {
    private val testDispatcher = UnconfinedTestDispatcher()

    private class FakeMiniAppApiService : MiniAppApiService {
        var applyResponse: () -> ApiResponse<MiniAppRemoteDto> = {
            ApiResponse(true, "Submitted", sampleDto())
        }
        var getResponse: () -> ApiResponse<MiniAppRemoteDto> = {
            ApiResponse(true, "Loaded", sampleDto())
        }
        var updateResponse: () -> ApiResponse<MiniAppRemoteDto> = {
            ApiResponse(true, "Updated", sampleDto())
        }

        override suspend fun getActiveMiniApps(): ApiResponse<List<MiniAppRemoteDto>> = ApiResponse(true, "OK", emptyList())

        override suspend fun getMiniApp(appId: String): ApiResponse<MiniAppRemoteDto> = getResponse()

        override suspend fun applyForMiniApp(request: CreateMiniAppRequestDto): ApiResponse<MiniAppRemoteDto> = applyResponse()

        override suspend fun getMyMiniApps(): ApiResponse<List<MiniAppRemoteDto>> = ApiResponse(true, "OK", emptyList())

        override suspend fun updateMiniApp(
            id: String,
            request: UpdateMiniAppRequestDto,
        ): ApiResponse<MiniAppRemoteDto> = updateResponse()

        override suspend fun deleteMiniApp(id: String): ApiResponse<Unit> = ApiResponse(true, "Deleted", Unit)
    }

    private companion object {
        fun sampleDto() =
            MiniAppRemoteDto(
                id = "uuid-1",
                appId = "must-canteen",
                title = "MUST Canteen",
                description = "Order meals quickly across campus.",
                entryUrl = "https://canteen.must.ac.ke",
                category = "SERVICES",
                status = "PENDING_REVIEW",
                developerId = "dev-1",
                createdAt = "2026-12-02T10:00:00Z",
            )
    }

    private class FakeStorageRepository : StorageRepository {
        var nextUploadResult: UploadResult = UploadResult.Success("https://storage.googleapis.com/bucket/miniapp.jpg")

        override fun uploadPortfolioImage(
            serviceId: String,
            imageBytes: ByteArray,
        ): Flow<UploadResult> = flowOf(UploadResult.Progress(0.5f), nextUploadResult)

        override fun uploadMiniAppImage(
            miniAppId: String,
            imageBytes: ByteArray,
        ): Flow<UploadResult> = flowOf(UploadResult.Progress(0.5f), nextUploadResult)

        override fun enqueueResumableUpload(filePath: String): java.util.UUID = java.util.UUID.randomUUID()
    }

    private lateinit var apiService: FakeMiniAppApiService
    private lateinit var storageRepository: FakeStorageRepository
    private lateinit var viewModel: SubmitMiniAppViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        apiService = FakeMiniAppApiService()
        storageRepository = FakeStorageRepository()
        viewModel = SubmitMiniAppViewModel(apiService, storageRepository)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `onTitleChange auto-generates slugified appId until manually edited`() {
        viewModel.onTitleChange("MUST Canteen")
        assertEquals("must-canteen", viewModel.uiState.value.appId)

        viewModel.onAppIdChange("custom-id")
        viewModel.onTitleChange("Changed Title")
        assertEquals("custom-id", viewModel.uiState.value.appId)
    }

    @Test
    fun `submit rejects appId shorter than 3 characters`() {
        viewModel.onTitleChange("AB")
        viewModel.onAppIdChange("ab")
        viewModel.onEntryUrlChange("https://example.com")
        viewModel.onDescriptionChange("Valid long description for mini-app.")

        viewModel.submit()

        assertNotNull(viewModel.uiState.value.appIdError)
        assertFalse(viewModel.uiState.value.isSuccess)
    }

    @Test
    fun `submit creates mini-app and sets isSuccess on valid input`() =
        runTest {
            viewModel.onTitleChange("MUST Canteen")
            viewModel.onEntryUrlChange("https://canteen.must.ac.ke")
            viewModel.onDescriptionChange("Order campus meals and snacks online.")

            viewModel.submit()

            val state = viewModel.uiState.value
            assertTrue(state.isSuccess)
            assertFalse(state.isLoading)
            assertNull(state.error)
        }

    @Test
    fun `loadForEdit and submit updates existing mini-app`() =
        runTest {
            viewModel.loadForEdit("must-canteen")
            assertTrue(viewModel.uiState.value.isEditMode)
            assertEquals("uuid-1", viewModel.uiState.value.editingId)

            viewModel.submit()

            assertTrue(viewModel.uiState.value.isSuccess)
        }

    @Test
    fun `onEntryUrlChange forces lowercase and strips whitespace`() {
        viewModel.onEntryUrlChange(" Https://Canteen.MUST.ac.ke ")

        assertEquals("https://canteen.must.ac.ke", viewModel.uiState.value.entryUrl)
        assertNull(viewModel.uiState.value.entryUrlError)
    }

    @Test
    fun `onIconUrlChange and onCoverPhotoUrlChange lowercase scheme and host while keeping path case`() {
        viewModel.onIconUrlChange(" HTTPS://CDN.Example.com/Assets/Logo.PNG ")
        viewModel.onCoverPhotoUrlChange("HTTPS://CDN.Example.com/Banner.jpg")

        assertEquals("https://cdn.example.com/Assets/Logo.PNG", viewModel.uiState.value.iconUrl)
        assertEquals("https://cdn.example.com/Banner.jpg", viewModel.uiState.value.coverPhotoUrl)
        assertNull(viewModel.uiState.value.iconUrlError)
        assertNull(viewModel.uiState.value.coverPhotoUrlError)
    }

    @Test
    fun `onIconUrlChange rejects non-HTTPS urls`() {
        viewModel.onIconUrlChange("http://example.com/icon.png")

        assertNotNull(viewModel.uiState.value.iconUrlError)
    }

    @Test
    fun `uploadMiniAppImage populates target url on success and sets error on failure`() =
        runTest {
            storageRepository.nextUploadResult = UploadResult.Success("https://storage.googleapis.com/icon.jpg")
            viewModel.uploadMiniAppImage(MiniAppImageTarget.ICON, ByteArray(4))

            assertEquals("https://storage.googleapis.com/icon.jpg", viewModel.uiState.value.iconUrl)
            assertFalse(viewModel.uiState.value.isUploadingIcon)
            assertNull(viewModel.uiState.value.iconUrlError)

            storageRepository.nextUploadResult = UploadResult.Error("Upload failed")
            viewModel.uploadMiniAppImage(MiniAppImageTarget.COVER, ByteArray(4))

            assertFalse(viewModel.uiState.value.isUploadingCover)
            assertEquals("Upload failed", viewModel.uiState.value.coverPhotoUrlError)
        }
}
