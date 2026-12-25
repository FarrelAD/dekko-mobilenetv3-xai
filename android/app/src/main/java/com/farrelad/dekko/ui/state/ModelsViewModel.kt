package com.farrelad.dekko.ui.state

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.farrelad.dekko.R
import com.farrelad.dekko.ml.DermaModel
import com.farrelad.dekko.ml.DermaScanEngine
import com.farrelad.dekko.ml.ModelIntegrityException
import com.farrelad.dekko.ml.ModelRepository
import com.farrelad.dekko.ml.ModelValidationException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ModelsUiState(
    val selectedModel: DermaModel = DermaModel.MOBILENET_V3_SMALL,
    val installedModels: Set<DermaModel> = emptySet(),
    val downloadProgress: Map<DermaModel, Float> = emptyMap(),
    val isImportingModel: Boolean = false,
    val errorMessage: UiText? = null,
)

class ModelsViewModel(
    private val modelRepository: ModelRepository,
    private val engine: DermaScanEngine,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {
    private val downloadJobs = mutableMapOf<DermaModel, Job>()

    private val _uiState = MutableStateFlow(ModelsUiState())
    val uiState: StateFlow<ModelsUiState> = _uiState.asStateFlow()

    init {
        modelRepository.installedModels
            .onEach { installed ->
                _uiState.update { state ->
                    val selected =
                        if (state.selectedModel in installed) {
                            state.selectedModel
                        } else {
                            installed.firstOrNull() ?: state.selectedModel
                        }
                    state.copy(installedModels = installed, selectedModel = selected)
                }
            }.launchIn(viewModelScope)

        refreshInstalledModels()
    }

    fun refreshInstalledModels() {
        viewModelScope.launch {
            modelRepository.refreshInstalled()
        }
    }

    fun selectModel(model: DermaModel): Boolean {
        val current = _uiState.value
        val changed = current.selectedModel != model && model in current.installedModels
        if (current.selectedModel != model && model !in current.installedModels) {
            _uiState.update { it.copy(errorMessage = UiText.Resource(R.string.error_model_not_installed)) }
        } else if (changed) {
            _uiState.update { it.copy(selectedModel = model) }
        }
        return changed
    }

    fun downloadModel(model: DermaModel) {
        if (model.isCustom || downloadJobs[model]?.isActive == true) return
        _uiState.update { it.copy(downloadProgress = it.downloadProgress + (model to 0f)) }
        downloadJobs[model] =
            viewModelScope.launch {
                try {
                    val installed =
                        modelRepository.download(model) { progress ->
                            _uiState.update { it.copy(downloadProgress = it.downloadProgress + (model to progress)) }
                        }
                    withContext(ioDispatcher) {
                        engine.release(model)
                    }
                    _uiState.update {
                        val needsSelect = it.selectedModel !in installed
                        it.copy(
                            installedModels = installed,
                            selectedModel = if (needsSelect) model else it.selectedModel,
                        )
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: ModelIntegrityException) {
                    _uiState.update { it.copy(errorMessage = UiText.Resource(R.string.error_model_integrity)) }
                } catch (
                    @Suppress("TooGenericExceptionCaught") _: Exception,
                ) {
                    _uiState.update { it.copy(errorMessage = UiText.Resource(R.string.error_model_download_failed)) }
                } finally {
                    downloadJobs.remove(model)
                    _uiState.update { it.copy(downloadProgress = it.downloadProgress - model) }
                }
            }
    }

    fun cancelDownload(model: DermaModel) {
        downloadJobs[model]?.cancel()
    }

    fun removeModel(model: DermaModel) {
        viewModelScope.launch {
            withContext(ioDispatcher) {
                engine.release(model)
            }
            val installed = modelRepository.remove(model)
            _uiState.update {
                val selected =
                    if (it.selectedModel == model) installed.firstOrNull() ?: it.selectedModel else it.selectedModel
                it.copy(installedModels = installed, selectedModel = selected)
            }
        }
    }

    fun importModel(uri: Uri) {
        if (_uiState.value.isImportingModel) return
        _uiState.update { it.copy(isImportingModel = true) }
        viewModelScope.launch {
            try {
                withContext(ioDispatcher) {
                    engine.release(DermaModel.CUSTOM)
                }
                val installed = modelRepository.importFrom(uri)
                _uiState.update { it.copy(installedModels = installed, selectedModel = DermaModel.CUSTOM) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: ModelValidationException) {
                _uiState.update { it.copy(errorMessage = UiText.Dynamic(e.message.orEmpty())) }
            } catch (
                @Suppress("TooGenericExceptionCaught") _: Exception,
            ) {
                _uiState.update { it.copy(errorMessage = UiText.Resource(R.string.error_model_import_failed)) }
            } finally {
                _uiState.update { it.copy(isImportingModel = false) }
            }
        }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    companion object {
        fun factory(
            modelRepository: ModelRepository,
            engine: DermaScanEngine,
            ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
        ): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    ModelsViewModel(
                        modelRepository = modelRepository,
                        engine = engine,
                        ioDispatcher = ioDispatcher,
                    ) as T
            }
    }
}
