package must.kdroiders.hustlehub.ui.features.miniapp.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import must.kdroiders.hustlehub.ui.features.home.presentation.components.CampusMiniAppItem
import must.kdroiders.hustlehub.ui.features.home.presentation.components.defaultCampusMiniApps
import must.kdroiders.hustlehub.ui.features.miniapp.domain.repository.MiniAppRepository
import javax.inject.Inject

data class MiniAppsHubUiState(
    val miniApps: List<CampusMiniAppItem> = defaultCampusMiniApps,
    val searchQuery: String = "",
    val isRefreshing: Boolean = false,
) {
    val filteredMiniApps: List<CampusMiniAppItem>
        get() {
            val q = searchQuery.trim()
            if (q.isEmpty()) return miniApps
            return miniApps.filter {
                it.title.contains(q, ignoreCase = true) ||
                    it.description.contains(q, ignoreCase = true)
            }
        }
}

@HiltViewModel
class MiniAppsHubViewModel
    @Inject
    constructor(
        private val miniAppRepository: MiniAppRepository,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(MiniAppsHubUiState())
        val uiState: StateFlow<MiniAppsHubUiState> = _uiState.asStateFlow()

        init {
            observeMiniApps()
            refresh()
        }

        private fun observeMiniApps() {
            viewModelScope.launch {
                miniAppRepository.getActiveMiniAppsFlow().collect { apps ->
                    _uiState.update { state ->
                        state.copy(miniApps = apps.ifEmpty { defaultCampusMiniApps })
                    }
                }
            }
        }

        fun onSearchQueryChanged(query: String) {
            _uiState.update { it.copy(searchQuery = query) }
        }

        fun refresh() {
            viewModelScope.launch {
                _uiState.update { it.copy(isRefreshing = true) }
                miniAppRepository.refreshMiniApps()
                _uiState.update { it.copy(isRefreshing = false) }
            }
        }
    }
