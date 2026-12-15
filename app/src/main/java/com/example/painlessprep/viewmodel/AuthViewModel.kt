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
import com.example.painlessprep.ui.SignupForm
import com.example.painlessprep.data.ProfileRepository

/**
 * A view model class for handling authentication*/

class AuthViewModel (
    private val repository: AuthRepository = FirebaseAuthRepo(),
    private val profileRepository: ProfileRepository = ProfileRepository()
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
     * Creates an account from the signup form then stores relevant data to the firestore's database.
     * @param[form] the form containing the user's information from the signup screen
     * @param[onResult] a callback that returns true if successful, false otherwise
     */
    fun signUp(form: SignupForm, onResult: (Boolean) -> Unit = {}){
        viewModelScope.launch{
            val uid = repository.signUp(form.email.trim(), form.password) ?: return@launch onResult(false)

            onResult(profileRepository.saveProfile(uid, form))
        }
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