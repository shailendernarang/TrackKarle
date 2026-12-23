package com.example.wealthtracker.ui.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Row
import com.example.wealthtracker.ui.motion.SharedKeys
import com.example.wealthtracker.ui.motion.enterStaggered
import com.example.wealthtracker.ui.motion.shared

@Composable
fun LoginScreen(vm: AuthViewModel) {
    val context = LocalContext.current
    val busy by vm.busy.collectAsState()
    val error by vm.error.collectAsState()
    LoginContent(
        isConfigured = vm.isConfigured,
        busy = busy,
        error = error,
        onSignIn = { vm.signIn(context) }
    )
}

/** Stateless login UI, so it can be previewed and tested without Firebase. */
@Composable
fun LoginContent(isConfigured: Boolean, busy: Boolean, error: String?, onSignIn: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            "TrackKarle",
            style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.shared(SharedKeys.BRAND)
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "All your investments in one place",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.enterStaggered(0)
        )
        Spacer(Modifier.height(36.dp))

        Benefit(Icons.Default.CloudDone, "Backed up to your account, restored on any phone", Modifier.enterStaggered(2))
        Benefit(Icons.Default.MarkEmailRead, "Import mutual funds from your CAS statement email", Modifier.enterStaggered(3))
        Benefit(Icons.Default.Lock, "Statements are read on your phone, never on our servers", Modifier.enterStaggered(4))

        Spacer(Modifier.height(36.dp))

        if (!isConfigured) {
            Text(
                "Sign-in isn't set up in this build yet. Add app/google-services.json from Firebase " +
                    "(see docs/SETUP_GOOGLE_FIREBASE.md) and rebuild.",
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center
            )
        } else {
            Button(
                onClick = onSignIn,
                enabled = !busy,
                modifier = Modifier.enterStaggered(6).fillMaxWidth().height(52.dp)
            ) {
                if (busy) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                } else {
                    Text("Continue with Google", style = MaterialTheme.typography.titleMedium)
                }
            }
        }

        error?.let {
            Spacer(Modifier.height(16.dp))
            Text(it, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun Benefit(icon: ImageVector, text: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(14.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}
