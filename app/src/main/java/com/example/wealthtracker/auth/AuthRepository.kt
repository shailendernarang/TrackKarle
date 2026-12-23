package com.example.wealthtracker.auth

import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import com.example.wealthtracker.data.local.InvestmentDao
import com.example.wealthtracker.data.sync.CloudSync
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/** Simplified view of the signed-in Google account. */
data class AppUser(val uid: String, val name: String?, val email: String?, val photoUrl: String?)

class SignInCancelled : Exception("Sign-in cancelled")

@Singleton
class AuthRepository @Inject constructor(
    private val firebase: FirebaseProvider,
    private val dao: InvestmentDao,
    private val cloud: CloudSync
) {
    private val _user = MutableStateFlow(firebase.auth?.currentUser?.toAppUser())
    val user: StateFlow<AppUser?> = _user

    private val listener = FirebaseAuth.AuthStateListener { a -> _user.value = a.currentUser?.toAppUser() }

    init {
        firebase.auth?.addAuthStateListener(listener)
    }

    val isConfigured: Boolean get() = firebase.isConfigured && firebase.webClientId != null

    /**
     * Shows the "Sign in with Google" sheet, then signs in to Firebase with the
     * Google ID token. [activityContext] must be an Activity context.
     */
    suspend fun signInWithGoogle(activityContext: Context): AppUser {
        val auth = firebase.auth ?: error("Firebase is not set up. Add app/google-services.json (see docs/SETUP_GOOGLE_FIREBASE.md).")
        val idToken = googleIdToken(activityContext)
        val result = auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
        return result.user?.toAppUser() ?: error("Sign-in returned no user")
    }

    /**
     * Permanently deletes the account: confirms it's the user (Firebase needs a
     * recent sign-in), deletes their cloud data, deletes the account, then
     * clears this phone. Required by Google Play for apps with sign-in.
     */
    suspend fun deleteAccount(activityContext: Context) {
        val auth = firebase.auth ?: error("Not signed in")
        val user = auth.currentUser ?: error("Not signed in")
        val idToken = googleIdToken(activityContext)
        user.reauthenticate(GoogleAuthProvider.getCredential(idToken, null)).await()
        cloud.deleteAllCloudData()
        user.delete().await()
        runCatching { CredentialManager.create(activityContext).clearCredentialState(ClearCredentialStateRequest()) }
        dao.deleteAll()
    }

    /** Shows the Google account sheet and returns a fresh ID token. */
    private suspend fun googleIdToken(activityContext: Context): String {
        val clientId = firebase.webClientId ?: error("Web client ID missing. Enable Google sign-in in Firebase and re-download google-services.json.")

        val option = GetSignInWithGoogleOption.Builder(clientId).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()

        val credential = try {
            CredentialManager.create(activityContext).getCredential(activityContext, request).credential
        } catch (e: GetCredentialCancellationException) {
            throw SignInCancelled()
        } catch (e: GetCredentialException) {
            throw IllegalStateException("Google sign-in failed: ${e.message}", e)
        }

        if (credential !is CustomCredential ||
            credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) error("Unexpected credential type")

        return GoogleIdTokenCredential.createFrom(credential.data).idToken
    }

    /**
     * Signs out and removes this account's data from the phone. The data
     * stays in the cloud and comes back on the next sign-in, and another
     * person signing in on this phone won't see (or upload) it.
     */
    suspend fun signOut(context: Context) {
        firebase.auth?.signOut()
        runCatching { CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest()) }
        dao.deleteAll()
    }

    private fun FirebaseUser.toAppUser() = AppUser(uid, displayName, email, photoUrl?.toString())
}
