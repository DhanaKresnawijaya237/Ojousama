package com.ojousama.ittgtb.auth

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.messaging.FirebaseMessaging
import com.ojousama.ittgtb.BuildConfig
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class AuthManager {

    private val firebaseAuth: FirebaseAuth
        get() = FirebaseAuth.getInstance()

    val currentUser: FirebaseUser?
        get() = firebaseAuth.currentUser

    val isSignedIn: Boolean
        get() = currentUser != null

    suspend fun signInWithEmail(email: String, password: String): FirebaseUser =
        suspendCancellableCoroutine { cont ->
            firebaseAuth.signInWithEmailAndPassword(email.trim(), password)
                .addOnSuccessListener { res ->
                    val user = res.user
                    if (user != null) cont.resume(user)
                    else cont.resumeWithException(IllegalStateException("Signed-in user was null"))
                }
                .addOnFailureListener { cont.resumeWithException(it) }
        }

    suspend fun signUpWithEmail(email: String, password: String): FirebaseUser =
        suspendCancellableCoroutine { cont ->
            firebaseAuth.createUserWithEmailAndPassword(email.trim(), password)
                .addOnSuccessListener { res ->
                    val user = res.user
                    if (user != null) cont.resume(user)
                    else cont.resumeWithException(IllegalStateException("Created user was null"))
                }
                .addOnFailureListener { cont.resumeWithException(it) }
        }

    suspend fun signInWithGoogle(activityContext: Context): FirebaseUser {
        val credentialManager = CredentialManager.create(activityContext)
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(BuildConfig.GOOGLE_WEB_CLIENT_ID)
            .setAutoSelectEnabled(false)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        val result = credentialManager.getCredential(
            request = request,
            context = activityContext,
        )

        val credential = result.credential
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
            val firebaseCred = GoogleAuthProvider.getCredential(googleCred.idToken, null)
            return suspendCancellableCoroutine { cont ->
                firebaseAuth.signInWithCredential(firebaseCred)
                    .addOnSuccessListener { res ->
                        val user = res.user
                        if (user != null) cont.resume(user)
                        else cont.resumeWithException(IllegalStateException("Google sign-in returned null user"))
                    }
                    .addOnFailureListener { cont.resumeWithException(it) }
            }
        } else {
            throw IllegalStateException("Unexpected credential type returned from CredentialManager")
        }
    }

    suspend fun getIdToken(forceRefresh: Boolean = false): String? {
        val user = currentUser ?: return null
        return suspendCancellableCoroutine { cont ->
            user.getIdToken(forceRefresh)
                .addOnSuccessListener { res -> cont.resume(res.token) }
                .addOnFailureListener { cont.resume(null) }
        }
    }

    suspend fun getFcmTokenOrNull(): String? = suspendCancellableCoroutine { cont ->
        try {
            FirebaseMessaging.getInstance().token
                .addOnSuccessListener { token -> cont.resume(token) }
                .addOnFailureListener { cont.resume(null) }
        } catch (_: Exception) {
            cont.resume(null)
        }
    }

    fun signOut() {
        firebaseAuth.signOut()
    }
}
