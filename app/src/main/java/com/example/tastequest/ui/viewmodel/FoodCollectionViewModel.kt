package com.example.tastequest.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.SavedStateHandle
import com.example.tastequest.data.TasteServiceLocator
import com.example.tastequest.model.FoodCategories
import com.example.tastequest.model.FoodEntry
import com.example.tastequest.model.FoodStats
import com.example.tastequest.model.SortMode
import com.example.tastequest.util.TasteUtils
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.UserProfileChangeRequest
import java.util.concurrent.Executors

sealed interface CollectionUiState {
    data object Loading : CollectionUiState
    data class Content(
        val entries: List<FoodEntry>,
        val accountName: String,
        val userEmail: String,
        val stats: FoodStats,
        val profilePhotoUrl: String? = null
    ) : CollectionUiState
    data object Error : CollectionUiState
}

class FoodCollectionViewModel(
    application: Application,
    private val savedStateHandle: SavedStateHandle
) : AndroidViewModel(application) {

    private val repository = TasteServiceLocator.getRepository(application)
    private val session = TasteServiceLocator.getSessionManager(application)
    private val executor = Executors.newSingleThreadExecutor()

    private val _collectionState = MutableLiveData<CollectionUiState>(CollectionUiState.Loading)
    val collectionState: LiveData<CollectionUiState> = _collectionState

    private val _filteredEntries = MutableLiveData<List<FoodEntry>>(emptyList())
    val filteredEntries: LiveData<List<FoodEntry>> = _filteredEntries

    var searchQuery: String
        get() = savedStateHandle.get<String>(KEY_QUERY).orEmpty()
        set(value) {
            savedStateHandle[KEY_QUERY] = value
            recomputeFiltered()
        }

    var selectedCategory: String
        get() = savedStateHandle.get<String>(KEY_CATEGORY) ?: FoodCategories.ALL_FILTER
        set(value) {
            savedStateHandle[KEY_CATEGORY] = value
            recomputeFiltered()
        }

    var sortMode: SortMode
        get() = SortMode.entries.getOrElse(savedStateHandle.get<Int>(KEY_SORT) ?: 0) {
            SortMode.LATEST
        }
        set(value) {
            savedStateHandle[KEY_SORT] = value.ordinal
            recomputeFiltered()
        }

    private var cachedEntries: List<FoodEntry> = emptyList()

    init {
        loadEntries(showLoading = true)
    }

    fun loadEntries(showLoading: Boolean = false) {
        val userId = session.currentUserId.orEmpty()
        if (userId.isBlank()) {
            _collectionState.value = CollectionUiState.Error
            return
        }
        if (showLoading) {
            _collectionState.value = CollectionUiState.Loading
        }
        executor.execute {
            try {
                repository.syncWithCloud(userId)
                val entries = repository.getAllEntries(userId)
                val name = session.currentUserDisplayName?.takeIf { it.isNotBlank() }
                    ?: repository.getAccountName(userId)
                val stats = TasteUtils.computeStats(entries)
                cachedEntries = entries
                val photoUrl = session.profilePhotoUrl
                _collectionState.postValue(
                    CollectionUiState.Content(
                        entries = entries,
                        accountName = name,
                        userEmail = userId,
                        stats = stats,
                        profilePhotoUrl = photoUrl
                    )
                )
                _filteredEntries.postValue(
                    TasteUtils.filterEntries(entries, searchQuery, selectedCategory, sortMode)
                )
            } catch (_: Exception) {
                _collectionState.postValue(CollectionUiState.Error)
            }
        }
    }

    fun updateAccountName(newName: String, onDone: (Boolean) -> Unit) {
        val user = FirebaseAuth.getInstance().currentUser
        if (user == null) {
            onDone(false)
            return
        }
        val request = UserProfileChangeRequest.Builder()
            .setDisplayName(newName)
            .build()
        user.updateProfile(request).addOnCompleteListener { task ->
            if (task.isSuccessful) loadEntries(showLoading = false)
            onDone(task.isSuccessful)
        }
    }

    fun updateProfilePhoto(photoUrl: String?, onDone: (Boolean) -> Unit) {
        session.profilePhotoUrl = photoUrl
        val user = FirebaseAuth.getInstance().currentUser
        if (user != null) {
            val uri = photoUrl?.let { android.net.Uri.parse(it) }
            val request = UserProfileChangeRequest.Builder()
                .setPhotoUri(uri)
                .build()
            user.updateProfile(request).addOnCompleteListener {
                loadEntries(showLoading = false)
                onDone(true)
            }
        } else {
            loadEntries(showLoading = false)
            onDone(true)
        }
    }

    private fun recomputeFiltered() {
        _filteredEntries.value = TasteUtils.filterEntries(
            cachedEntries,
            searchQuery,
            selectedCategory,
            sortMode
        )
    }

    override fun onCleared() {
        executor.shutdown()
        super.onCleared()
    }

    companion object {
        private const val KEY_QUERY = "history_query"
        private const val KEY_CATEGORY = "history_category"
        private const val KEY_SORT = "history_sort"
    }
}
