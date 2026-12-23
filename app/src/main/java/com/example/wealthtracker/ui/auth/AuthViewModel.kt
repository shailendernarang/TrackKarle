package com.example.wealthtracker.ui.auth

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.wealthtracker.auth.AppUser
import com.example.wealthtracker.auth.AuthRepository
import com.example.wealthtracker.auth.SignInCancelled
import com.example.wealthtracker.data.sync.CloudSync
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val auth: AuthRepository,
    private val cloud: CloudSync
) : ViewModel() {

    val user: StateFlow<AppUser?> = auth.user
    val isConfigured: Boolean get() = auth.isConfigured

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    /** One-off message shown as a snackbar, e.g. "Backed up 12 entries". */
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message
    fun consumeMessage() { _message.value = null }

    init {
        // Already signed in from an earlier launch: pick up changes from other devices
        if (auth.user.value != null) sync(announce = false)
    }

    fun signIn(activityContext: Context) {
        if (_busy.value) return
        _error.value = null
        _busy.value = true
        viewModelScope.launch {
            try {
                auth.signInWithGoogle(activityContext)
                sync(announce = true)
            } catch (e: SignInCancelled) {
                // user closed the sheet; nothing to show
            } catch (e: Exception) {
                _error.value = e.message ?: "Sign-in failed"
            } finally {
                _busy.value = false
            }
        }
    }

    /** Deletes the account and all its data; [onDeleted] runs once it's gone. */
    fun deleteAccount(activityContext: Context, onDeleted: () -> Unit) {
        if (_busy.value) return
        _busy.value = true
        viewModelScope.launch {
            try {
                auth.deleteAccount(activityContext)
                _message.value = "Your account and all its data were deleted."
                onDeleted()
            } catch (e: SignInCancelled) {
                // user closed the confirmation sheet
            } catch (e: Exception) {
                _message.value = "Couldn't finish deleting your account (${e.message}). Please try again."
            } finally {
                _busy.value = false
            }
        }
    }

    fun signOut(context: Context) {
        viewModelScope.launch { auth.signOut(context) }
    }

    private fun sync(announce: Boolean) {
        viewModelScope.launch {
            runCatching { cloud.syncAfterSignIn() }
                .onSuccess { r ->
                    if (announce) {
                        val parts = buildList {
                            if (r.uploaded > 0) add("backed up ${r.uploaded}")
                            if (r.downloaded > 0) add("restored ${r.downloaded}")
                        }
                        _message.value = if (parts.isEmpty()) "Signed in. Your data is in sync."
                        else "Signed in: " + parts.joinToString(", ") + " entries"
                    }
                }
                .onFailure { if (announce) _message.value = "Signed in, but backup failed: ${it.message}. It will retry next launch." }
        }
    }
}
