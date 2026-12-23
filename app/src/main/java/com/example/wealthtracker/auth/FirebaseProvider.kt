package com.example.wealthtracker.auth

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Gives access to Firebase only when the project is configured
 * (app/google-services.json present). Without it the app still builds and
 * the login screen explains what is missing instead of crashing.
 */
@Singleton
class FirebaseProvider @Inject constructor(
    @ApplicationContext private val context: Context
) {
    val isConfigured: Boolean
        get() = FirebaseApp.getApps(context).isNotEmpty()

    val auth: FirebaseAuth?
        get() = if (isConfigured) FirebaseAuth.getInstance() else null

    val firestore: FirebaseFirestore?
        get() = if (isConfigured) FirebaseFirestore.getInstance() else null

    /** Web (server) OAuth client id generated from google-services.json. */
    val webClientId: String?
        get() {
            val res = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
            return if (res == 0) null else context.getString(res)
        }
}
