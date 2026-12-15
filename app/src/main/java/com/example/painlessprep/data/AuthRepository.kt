package com.example.painlessprep.data

import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import com.google.firebase.auth.FirebaseUser

/**
 * Repository that handles authentication logic
 */
data class AuthUser(val uid: String, val email: String)

interface AuthRepository{
    /**
     * Returns the current user ID or null if not available
     * @return the current signed-in AuthUser or null when signed out*/
    fun currentUser(): AuthUser?

    /**
     * Reports changes in the current user EX: sign in, sign out, etc.
     * @return a flow of the current signed-in user or null when signed out
     */
    fun observeUser(): Flow<AuthUser?>
    /**
     * Signs in a user with an email and password
     * @param[email] the email of the user
     * @param[password] the password of the user
     * @return true if successful, false otherwise
     */
    suspend fun signIn(email: String, password: String): Boolean

    /**
     * Signs up a user with an email and password
     * @param[email] the email of the user
     * @param[password] the password of the user
     * @return true if successful, false otherwise
     */
    suspend fun signUp(email: String, password: String): String?

    /**
     * Sends a password reset email to the user
     * @param[email] the email of the user
     * @return true if successful, false otherwise
     */
    suspend fun sendPasswordResetEmail(email: String): Boolean

    /**
     * Signs out the current user
     */
    fun signOut()
}

/**
 * Firebase implementation of AuthRepository
 */
class FirebaseAuthRepo(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) : AuthRepository {
    override fun currentUser(): AuthUser? =
        auth.currentUser?.toAuthUser()

    override fun observeUser(): Flow<AuthUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { fa ->
            trySend(fa.currentUser?.toAuthUser())
        }
        auth.addAuthStateListener(listener)
        awaitClose {auth.removeAuthStateListener(listener)}
    }

    override suspend fun signIn(email: String, password: String): Boolean =
        runCatching {auth.signInWithEmailAndPassword(email, password).await()}.isSuccess

    override suspend fun signUp(email: String, password: String): String? =
        runCatching {auth.createUserWithEmailAndPassword(email, password).await().user?.uid}.getOrNull()

    override suspend fun sendPasswordResetEmail(email: String): Boolean =
        runCatching {auth.sendPasswordResetEmail(email).await()}.isSuccess

    override fun signOut() = auth.signOut()
}

/**
 * Converts FirebaseUser to an AuthUser, null if user has no email
 */
private fun FirebaseUser.toAuthUser(): AuthUser? =
        email?.let{AuthUser(uid,it)}