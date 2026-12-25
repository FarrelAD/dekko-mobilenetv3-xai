package com.farrelad.dekko.ml

import android.net.Uri
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/**
 * Single source of truth for installed ONNX models and storage mutations.
 */
class ModelRepository(
    private val store: ModelStore,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val _installedModels = MutableStateFlow<Set<DermaModel>>(emptySet())
    val installedModels: StateFlow<Set<DermaModel>> = _installedModels.asStateFlow()

    suspend fun refreshInstalled(): Set<DermaModel> =
        withContext(ioDispatcher) {
            val installed = store.installedModels()
            _installedModels.value = installed
            installed
        }

    suspend fun download(
        model: DermaModel,
        onProgress: (Float) -> Unit,
    ): Set<DermaModel> {
        try {
            withContext(ioDispatcher) {
                store.download(model, onProgress)
            }
        } finally {
            refreshInstalled()
        }
        return _installedModels.value
    }

    suspend fun importFrom(uri: Uri): Set<DermaModel> {
        try {
            withContext(ioDispatcher) {
                store.importFrom(uri)
            }
        } finally {
            refreshInstalled()
        }
        return _installedModels.value
    }

    suspend fun remove(model: DermaModel): Set<DermaModel> {
        withContext(ioDispatcher) {
            store.remove(model)
        }
        return refreshInstalled()
    }
}
