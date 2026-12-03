package com.example.tastequest.ui.viewmodel

import android.app.Application
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.example.tastequest.R
import com.example.tastequest.data.TasteServiceLocator
import com.example.tastequest.util.AuthValidationResult
import com.example.tastequest.util.TasteUtils
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.UserProfileChangeRequest
import java.util.Locale

sealed interface AuthUiState {
    data object Idle : AuthUiState
    data object Loading : AuthUiState
    data object Success : AuthUiState
    data class NameError(@param:StringRes val messageRes: Int) : AuthUiState
    data class EmailError(@param:StringRes val messageRes: Int) : AuthUiState
    data class PasswordError(@param:StringRes val messageRes: Int) : AuthUiState
    data class BannerError(@param:StringRes val messageRes: Int) : AuthUiState
}

class AuthViewModel(application: Application) : AndroidViewModel(application) {

    private val session = TasteServiceLocator.getSessionManager(application)
    private val firebaseAuth = FirebaseAuth.getInstance()

    private val _uiState = MutableLiveData<AuthUiState>(AuthUiState.Idle)
    val uiState: LiveData<AuthUiState> = _uiState

    fun isLoggedIn(): Boolean = session.isLoggedIn()

    fun clearError() {
        if (_uiState.value !is AuthUiState.Loading) {
            _uiState.value = AuthUiState.Idle
        }
    }

    fun submit(isRegisterMode: Boolean, rawName: String, rawEmail: String, password: String) {
        if (_uiState.value is AuthUiState.Loading) return

        val name = rawName.trim()
        val email = rawEmail.trim().lowercase(Locale.ROOT)

        when (val validation = TasteUtils.validateAuthInput(isRegisterMode, name, email, password)) {
            is AuthValidationResult.InvalidName -> {
                _uiState.value = AuthUiState.NameError(validation.messageRes)
                return
            }
            is AuthValidationResult.InvalidEmail -> {
                _uiState.value = AuthUiState.EmailError(validation.messageRes)
                return
            }
            is AuthValidationResult.InvalidPassword -> {
                _uiState.value = AuthUiState.PasswordError(validation.messageRes)
                return
            }
            AuthValidationResult.Valid -> Unit
        }

        _uiState.value = AuthUiState.Loading
        val task = if (isRegisterMode) {
            firebaseAuth.createUserWithEmailAndPassword(email, password)
        } else {
            firebaseAuth.signInWithEmailAndPassword(email, password)
        }
        task.addOnCompleteListener { result ->
            if (!result.isSuccessful) {
                val error = result.exception
                _uiState.value = when (error) {
                    is FirebaseAuthUserCollisionException ->
                        AuthUiState.EmailError(R.string.auth_email_registered)
                    is FirebaseAuthWeakPasswordException ->
                        AuthUiState.PasswordError(R.string.val_password_short)
                    is FirebaseAuthInvalidCredentialsException ->
                        AuthUiState.BannerError(R.string.auth_invalid_credentials)
                    else -> AuthUiState.BannerError(R.string.auth_network_error)
                }
                return@addOnCompleteListener
            }

            val user = firebaseAuth.currentUser
            if (isRegisterMode && user != null) {
                val profile = UserProfileChangeRequest.Builder()
                    .setDisplayName(name)
                    .build()
                user.updateProfile(profile).addOnCompleteListener { profileResult ->
                    if (profileResult.isSuccessful) {
                        _uiState.value = AuthUiState.Success
                    } else {
                        _uiState.value = AuthUiState.BannerError(R.string.auth_network_error)
                    }
                }
            } else if (user != null) {
                _uiState.value = AuthUiState.Success
            } else {
                _uiState.value = AuthUiState.BannerError(R.string.auth_network_error)
            }
        }
    }
}
