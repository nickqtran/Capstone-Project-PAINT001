package com.example.painlessprep.data

import com.google.firebase.firestore.FirebaseFirestore
import com.example.painlessprep.ui.SignupForm
import kotlinx.coroutines.tasks.await

class ProfileRepository (
    val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    /**
     * Saves the sign-up details to firestore database
     *
     * @param[uid] the new user's Firebase ID
     * @param[form] the sign-up form from SignupScreen
     * @return true if the profile was saved, false if not
     */
    suspend fun saveProfile(uid: String, form: SignupForm): Boolean = runCatching {
        db.collection("users").document(uid).set(
            mapOf(
                "name" to form.name,
                "phone" to form.phone,
                "address" to form.address,
                "businessName" to form.businessName,
                "businessAddress" to form.businessAddress,
                "dateOfBirth" to form.dateOfBirth,
                "accountType" to form.accountType.name
            )
        ).await()
    }.isSuccess
}