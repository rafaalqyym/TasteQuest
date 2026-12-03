package com.example.tastequest.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.example.tastequest.data.TasteServiceLocator
import com.example.tastequest.model.FoodEntry
import java.util.concurrent.Executors

sealed interface DetailUiState {
    data object Loading : DetailUiState
    data class Content(val entry: FoodEntry) : DetailUiState
    data object NotFound : DetailUiState
}

sealed interface DeleteUiState {
    data object Idle : DeleteUiState
    data object Deleting : DeleteUiState
    data object Deleted : DeleteUiState
    data object Failed : DeleteUiState
}

class FoodDetailViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = TasteServiceLocator.getRepository(application)
    private val session = TasteServiceLocator.getSessionManager(application)
    private val executor = Executors.newSingleThreadExecutor()

    private val _detailState = MutableLiveData<DetailUiState>(DetailUiState.Loading)
    val detailState: LiveData<DetailUiState> = _detailState

    private val _deleteState = MutableLiveData<DeleteUiState>(DeleteUiState.Idle)
    val deleteState: LiveData<DeleteUiState> = _deleteState

    fun loadEntry(entryId: Long) {
        val userId = session.currentUserId.orEmpty()
        _detailState.value = DetailUiState.Loading
        executor.execute {
            val entry = runCatching { repository.getEntryById(entryId, userId) }.getOrNull()
            if (entry != null) {
                _detailState.postValue(DetailUiState.Content(entry))
            } else {
                _detailState.postValue(DetailUiState.NotFound)
            }
        }
    }

    fun deleteEntry(entryId: Long) {
        if (_deleteState.value is DeleteUiState.Deleting) return
        val userId = session.currentUserId.orEmpty()
        _deleteState.value = DeleteUiState.Deleting
        executor.execute {
            val deleted = runCatching { repository.deleteEntry(entryId, userId) }.getOrDefault(false)
            _deleteState.postValue(if (deleted) DeleteUiState.Deleted else DeleteUiState.Failed)
        }
    }

    override fun onCleared() {
        executor.shutdown()
        super.onCleared()
    }
}
