package must.kdroiders.hustlehub.ui.features.miniapp.data.repository

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import must.kdroiders.hustlehub.core.api.ApiResponse
import must.kdroiders.hustlehub.ui.features.home.presentation.components.defaultCampusMiniApps
import must.kdroiders.hustlehub.ui.features.miniapp.data.local.dao.MiniAppDao
import must.kdroiders.hustlehub.ui.features.miniapp.data.local.entity.MiniAppLocalEntity
import must.kdroiders.hustlehub.ui.features.miniapp.data.remote.MiniAppApiService
import must.kdroiders.hustlehub.ui.features.miniapp.data.remote.dto.CreateMiniAppRequestDto
import must.kdroiders.hustlehub.ui.features.miniapp.data.remote.dto.MiniAppRemoteDto
import must.kdroiders.hustlehub.ui.features.miniapp.data.remote.dto.UpdateMiniAppRequestDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class MiniAppRepositoryImplTest {
    private class FakeMiniAppDao : MiniAppDao {
        val flow = MutableStateFlow<List<MiniAppLocalEntity>>(emptyList())
        var clearCalls = 0

        override fun getActiveMiniApps(): Flow<List<MiniAppLocalEntity>> = flow

        override suspend fun getMiniAppByAppId(appId: String): MiniAppLocalEntity? = flow.value.firstOrNull { it.appId == appId }

        override suspend fun insertMiniApps(miniApps: List<MiniAppLocalEntity>) {
            flow.value = miniApps
        }

        override suspend fun clearMiniApps() {
            clearCalls++
            flow.value = emptyList()
        }
    }

    private class FakeMiniAppApiService : MiniAppApiService {
        var activeResponse: () -> ApiResponse<List<MiniAppRemoteDto>> = { ApiResponse(true, "OK", emptyList()) }
        var myAppsResponse: () -> ApiResponse<List<MiniAppRemoteDto>> = { ApiResponse(true, "OK", emptyList()) }
        var deleteResponse: () -> ApiResponse<Unit> = { ApiResponse(true, "Deleted", Unit) }

        override suspend fun getActiveMiniApps(): ApiResponse<List<MiniAppRemoteDto>> = activeResponse()

        override suspend fun getMiniApp(appId: String): ApiResponse<MiniAppRemoteDto> = throw UnsupportedOperationException()

        override suspend fun applyForMiniApp(request: CreateMiniAppRequestDto): ApiResponse<MiniAppRemoteDto> = throw UnsupportedOperationException()

        override suspend fun getMyMiniApps(): ApiResponse<List<MiniAppRemoteDto>> = myAppsResponse()

        override suspend fun updateMiniApp(
            id: String,
            request: UpdateMiniAppRequestDto,
        ): ApiResponse<MiniAppRemoteDto> = throw UnsupportedOperationException()

        override suspend fun deleteMiniApp(id: String): ApiResponse<Unit> = deleteResponse()
    }

    private fun remoteDto(appId: String = "must-canteen") =
        MiniAppRemoteDto(
            id = "uuid-1",
            appId = appId,
            title = "MUST Canteen",
            description = "Order meals",
            entryUrl = "https://canteen.must.ac.ke",
            category = "SERVICES",
            status = "ACTIVE",
            developerId = "dev-1",
            createdAt = "2026-12-02T10:00:00Z",
        )

    @Test
    fun `getActiveMiniAppsFlow falls back to defaults when Room is empty`() =
        runTest {
            val repo = MiniAppRepositoryImpl(FakeMiniAppDao(), FakeMiniAppApiService())

            val items = repo.getActiveMiniAppsFlow().first()

            assertEquals(defaultCampusMiniApps, items)
        }

    @Test
    fun `refreshMiniApps caches remote items in Room`() =
        runTest {
            val dao = FakeMiniAppDao()
            val api = FakeMiniAppApiService().apply {
                activeResponse = { ApiResponse(true, "OK", listOf(remoteDto("campus-bus"))) }
            }
            val repo = MiniAppRepositoryImpl(dao, api)

            val result = repo.refreshMiniApps()
            val items = repo.getActiveMiniAppsFlow().first()

            assertTrue(result.isSuccess)
            assertEquals(1, items.size)
            assertEquals("campus-bus", items.first().appId)
        }

    @Test
    fun `deleteMiniApp failure does not refresh or clear cache`() =
        runTest {
            val dao = FakeMiniAppDao()
            val api = FakeMiniAppApiService().apply {
                deleteResponse = { throw IOException("Timeout") }
            }
            val repo = MiniAppRepositoryImpl(dao, api)

            val result = repo.deleteMiniApp("uuid-1")

            assertTrue(result.isFailure)
            assertEquals(0, dao.clearCalls)
        }

    @Test(expected = CancellationException::class)
    fun `getMyMiniApps rethrows CancellationException`() =
        runTest {
            val api = FakeMiniAppApiService().apply {
                myAppsResponse = { throw CancellationException("Cancelled") }
            }
            val repo = MiniAppRepositoryImpl(FakeMiniAppDao(), api)

            repo.getMyMiniApps()
        }
}
