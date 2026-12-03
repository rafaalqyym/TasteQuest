package com.example.tastequest.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.example.tastequest.R
import com.example.tastequest.data.TasteServiceLocator
import com.example.tastequest.model.FoodEntry
import com.example.tastequest.util.ImageHelper
import com.example.tastequest.util.LocationHelper
import java.io.File
import java.util.concurrent.Executors

sealed interface EditorBusyState {
    data object Idle : EditorBusyState
    data class Busy(@param:StringRes val messageRes: Int) : EditorBusyState
}

sealed interface EditorSaveState {
    data object Idle : EditorSaveState
    data object Saved : EditorSaveState
    data object Error : EditorSaveState
}

class FoodEditorViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = TasteServiceLocator.getRepository(application)
    private val session = TasteServiceLocator.getSessionManager(application)
    private val executor = Executors.newSingleThreadExecutor()

    private val _busyState = MutableLiveData<EditorBusyState>(EditorBusyState.Idle)
    val busyState: LiveData<EditorBusyState> = _busyState

    private val _saveState = MutableLiveData<EditorSaveState>(EditorSaveState.Idle)
    val saveState: LiveData<EditorSaveState> = _saveState

    fun loadExistingEntry(entryId: Long): FoodEntry? {
        if (entryId <= 0L) return null
        return repository.getEntryById(entryId, session.currentUserId.orEmpty())
    }

    fun persistPhotoFromUri(uri: Uri, onResult: (String?) -> Unit) {
        _busyState.value = EditorBusyState.Busy(R.string.state_loading_photo)
        executor.execute {
            val savedPath = ImageHelper.persistImageFromUri(getApplication(), uri)
            _busyState.postValue(EditorBusyState.Idle)
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                onResult(savedPath)
            }
        }
    }

    fun persistPhotoFromCameraFile(file: File, onResult: (String?) -> Unit) {
        _busyState.value = EditorBusyState.Busy(R.string.state_loading_photo)
        executor.execute {
            val savedPath = ImageHelper.persistImageFromFile(getApplication(), file)
            file.delete()
            _busyState.postValue(EditorBusyState.Idle)
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                onResult(savedPath)
            }
        }
    }

    fun detectCurrentLocation(onResult: (String?) -> Unit) {
        _busyState.value = EditorBusyState.Busy(R.string.state_loading_location)
        executor.execute {
            val place = LocationHelper.resolveCurrentPlaceName(getApplication())
            _busyState.postValue(EditorBusyState.Idle)
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                onResult(place)
            }
        }
    }

    fun saveEntry(entry: FoodEntry) {
        _busyState.value = EditorBusyState.Busy(R.string.state_saving_note)
        executor.execute {
            val userId = session.currentUserId.orEmpty()
            var finalPhotoUrl = entry.photoUrl
            if (finalPhotoUrl.isNotBlank() && !finalPhotoUrl.startsWith("http://") && !finalPhotoUrl.startsWith("https://")) {
                val latch = java.util.concurrent.CountDownLatch(1)
                ImageHelper.uploadPhotoToFirebaseStorage(finalPhotoUrl, userId) { uploadedUrl ->
                    if (!uploadedUrl.isNullOrBlank()) {
                        finalPhotoUrl = uploadedUrl
                    }
                    latch.countDown()
                }
                latch.await(15, java.util.concurrent.TimeUnit.SECONDS)
            }
            val withUserAndPhoto = entry.copy(userId = userId, photoUrl = finalPhotoUrl)
            val result = runCatching {
                repository.saveEntry(withUserAndPhoto)
            }
            _busyState.postValue(EditorBusyState.Idle)
            _saveState.postValue(
                if (result.isSuccess) EditorSaveState.Saved else EditorSaveState.Error
            )
        }
    }

    override fun onCleared() {
        executor.shutdown()
        super.onCleared()
    }
}
