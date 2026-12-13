package com.example.painlessprep.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.painlessprep.data.AuthRepository
import com.example.painlessprep.data.FirebaseAuthRepo
import com.example.painlessprep.data.AuthUser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * A view model class for handling authentication*/

class AuthViewModel (
    private val repository: AuthRepository = FirebaseAuthRepo()
) : ViewModel() {
    /**
     * The current user, returns null if not signed in
     */
    private val _user = MutableStateFlow(repository.currentUser())

    /**
     * Read-only version of _user for UI to observe
     */
    val user: StateFlow<AuthUser?> = _user.asStateFlow()

    /**
     * Keeps _user in sync with the Firebase auth state for the life of the ViewModel
     */
    init {
        viewModelScope.launch{
            repository.observeUser().collect{_user.value = it}
        }
    }

    /**
     * Signs in a user with the email and password they used to sign up
     * @param[email] the email of the user
     * @param[password] the password of the user
     * @param[onResult] a callback that returns true if successful, false otherwise
     */
    fun signIn(email: String, password: String, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            onResult(repository.signIn(email.trim(), password))
        }
    }

    /**
     * Creates an account with the user's email and password
     * @param[email] the email of the user
     * @param[password] the password of the user
     * @param[onResult] a callback that returns true if successful, false otherwise
     */
    fun signUp(email: String, password: String, onResult: (Boolean) -> Unit = {}){
        viewModelScope.launch{ onResult(repository.signUp(email.trim(), password))}
    }

    /**
     * Sends a password reset email to the user
     * @param[email] the email of the user
     * @param[onResult] a callback that returns true if successful, false otherwise
     */
    fun sendPasswordResetEmail(email: String, onResult: (Boolean) -> Unit = {}){
        viewModelScope.launch{ onResult(repository.sendPasswordResetEmail(email.trim()))}
    }
    /*Signs the current user out*/
    fun signOut() = repository.signOut()
}