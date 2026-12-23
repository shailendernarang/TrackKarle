package com.example.wealthtracker.ui.importer

import android.accounts.Account
import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.Check
import androidx.compose.ui.graphics.graphicsLayer
import com.example.wealthtracker.ui.motion.AnimatedAmount
import com.example.wealthtracker.ui.motion.Motion
import com.example.wealthtracker.ui.motion.enterStaggered
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Email
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.wealthtracker.importer.CasHolding
import com.example.wealthtracker.importer.GmailStatement
import com.example.wealthtracker.importer.GmailStatementSource
import com.example.wealthtracker.util.FormatUtils
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope

private const val CAMS_CAS_URL = "https://www.camsonline.com/Investors/Statements/Consolidated-Account-Statement"
private const val KFIN_CAS_URL = "https://mfs.kfintech.com/investor/General/ConsolidatedAccountStatement"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportStatementScreen(
    onBack: () -> Unit,
    onFinished: () -> Unit,
    userEmail: String?,
    sharedPdf: Uri? = null,
    onSharedPdfConsumed: () -> Unit = {},
    vm: ImportViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val state by vm.state.collectAsState()

    // A PDF shared into the app from the email app
    LaunchedEffect(sharedPdf) {
        if (sharedPdf != null) { vm.onPdfUri(sharedPdf); onSharedPdfConsumed() }
    }

    val pickPdf = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.onPdfUri(uri)
    }

    val gmailConsent = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            runCatching { Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(res.data) }
                .onSuccess { r -> r.accessToken?.let(vm::onGmailToken) ?: vm.onGmailAuthFailed(null) }
                .onFailure { vm.onGmailAuthFailed(it.message) }
        } else vm.onGmailAuthFailed("Gmail access wasn't granted.")
    }

    fun requestGmail() {
        val builder = AuthorizationRequest.builder()
            .setRequestedScopes(listOf(Scope(GmailStatementSource.SCOPE)))
        if (!userEmail.isNullOrBlank()) builder.setAccount(Account(userEmail, "com.google"))
        Identity.getAuthorizationClient(context).authorize(builder.build())
            .addOnSuccessListener { result ->
                val pending = result.pendingIntent
                if (result.hasResolution() && pending != null) {
                    gmailConsent.launch(IntentSenderRequest.Builder(pending.intentSender).build())
                } else {
                    result.accessToken?.let(vm::onGmailToken) ?: vm.onGmailAuthFailed(null)
                }
            }
            .addOnFailureListener { vm.onGmailAuthFailed(it.message) }
    }

    fun open(url: String): Unit = context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Import statement") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back") } }
            )
        }
    ) { inner ->
        ImportSteps(
            state = state,
            modifier = Modifier.padding(inner),
            onGmail = ::requestGmail,
            onPick = { pickPdf.launch(arrayOf("application/pdf")) },
            onOpenUrl = ::open,
            onPickGmail = vm::pickGmailStatement,
            onUnlock = vm::unlock,
            onReset = vm::reset,
            onConfirm = vm::confirm,
            onFinished = onFinished
        )
    }
}

/** The import steps, sliding into each other: forward moves left, back moves right. */
@Composable
internal fun ImportSteps(
    state: ImportState,
    modifier: Modifier = Modifier,
    onGmail: () -> Unit = {},
    onPick: () -> Unit = {},
    onOpenUrl: (String) -> Unit = {},
    onPickGmail: (GmailStatement) -> Unit = {},
    onUnlock: (String) -> Unit = {},
    onReset: () -> Unit = {},
    onConfirm: (List<CasHolding>) -> Unit = {},
    onFinished: () -> Unit = {}
) {
        AnimatedContent(
            targetState = state,
            contentKey = { it::class },
            transitionSpec = {
                val forward = stepOrder(targetState) >= stepOrder(initialState)
                val dir = if (forward) 1 else -1
                (fadeIn(tween(Motion.SCREEN_MS, delayMillis = 40, easing = Motion.Emphasized)) +
                    slideInHorizontally(tween(Motion.SCREEN_MS, easing = Motion.Emphasized)) { dir * it / 5 }) togetherWith
                    (fadeOut(tween(Motion.SHORT_MS)) +
                        slideOutHorizontally(tween(Motion.SCREEN_MS, easing = Motion.Emphasized)) { -dir * it / 8 })
            },
            modifier = modifier,
            label = "import-step"
        ) { s ->
        Column(Modifier.padding(horizontal = 20.dp).fillMaxSize()) {
            when (s) {
                ImportState.Start -> StartStep(
                    onGmail = onGmail,
                    onPick = onPick,
                    onCams = { onOpenUrl(CAMS_CAS_URL) },
                    onKfin = { onOpenUrl(KFIN_CAS_URL) }
                )
                is ImportState.Working -> Column(
                    Modifier.fillMaxWidth().padding(top = 64.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(16.dp))
                    Text(s.label)
                }
                is ImportState.GmailResults -> {
                    Text("Pick a statement", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(vertical = 12.dp))
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        itemsIndexed(s.statements) { index, st ->
                            Card(Modifier.fillMaxWidth().enterStaggered(index).clickable { onPickGmail(st) }) {
                                Column(Modifier.padding(14.dp)) {
                                    Text(st.subject.ifBlank { st.fileName }, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Text("${st.fileName} • ${st.date}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
                is ImportState.NeedPassword -> PasswordStep(s, onUnlock = onUnlock, onCancel = onReset)
                is ImportState.Preview -> PreviewStep(s.holdings, onConfirm = { onConfirm(s.holdings) }, onCancel = onReset)
                is ImportState.Done -> DoneStep(s, onFinished)
                is ImportState.Failed -> Column(Modifier.padding(top = 32.dp)) {
                    Text(s.message, color = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = onReset) { Text("Try again") }
                    TextButton(onClick = { onOpenUrl(CAMS_CAS_URL) }) { Text("Request a Detailed CAS from CAMS") }
                }
            }
        }
        }
}

private fun stepOrder(s: ImportState): Int = when (s) {
    ImportState.Start -> 0
    is ImportState.Working -> 1
    is ImportState.GmailResults -> 2
    is ImportState.NeedPassword -> 3
    is ImportState.Preview -> 4
    is ImportState.Done -> 5
    is ImportState.Failed -> 5
}

@Composable
internal fun DoneStep(s: ImportState.Done, onFinished: () -> Unit) {
    // Check mark springs in, then the text and button follow
    val pop = remember { Animatable(0f) }
    LaunchedEffect(Unit) { pop.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessLow)) }
    Column(
        Modifier.fillMaxWidth().padding(top = 56.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier
                .size(88.dp)
                .graphicsLayer { scaleX = pop.value; scaleY = pop.value }
                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(48.dp))
        }
        Spacer(Modifier.height(20.dp))
        Text("Portfolio updated", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.enterStaggered(2))
        Spacer(Modifier.height(8.dp))
        Text(
            "${s.added} added, ${s.updated} updated. Your backup is updated too.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.enterStaggered(3)
        )
        Spacer(Modifier.height(28.dp))
        Button(onClick = onFinished, modifier = Modifier.fillMaxWidth().height(52.dp).enterStaggered(5)) { Text("View portfolio") }
    }
}

@Composable
internal fun StartStep(onGmail: () -> Unit, onPick: () -> Unit, onCams: () -> Unit, onKfin: () -> Unit) {
    Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            "Add all your mutual funds at once from your Consolidated Account Statement (CAS).",
            style = MaterialTheme.typography.bodyLarge
        )
        if (com.ss.wealthtracker.BuildConfig.GMAIL_IMPORT) {
            Button(onClick = onGmail, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Icon(Icons.Default.Email, contentDescription = null)
                Text("  Find in Gmail")
            }
            OutlinedButton(onClick = onPick, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Icon(Icons.Default.Description, contentDescription = null)
                Text("  Choose PDF file")
            }
        } else {
            // Release builds: picking or sharing the PDF needs no Gmail permission
            Button(onClick = onPick, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Icon(Icons.Default.Description, contentDescription = null)
                Text("  Choose statement PDF")
            }
        }
        Text(
            "Tip: you can also open the CAS email, tap the PDF and Share it to TrackKaro.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        Text("Don't have a CAS yet?", style = MaterialTheme.typography.titleSmall)
        Text(
            "Request one by email. Choose \"Detailed\" and set a password you'll remember. It arrives in a few minutes.",
            style = MaterialTheme.typography.bodyMedium
        )
        Row {
            TextButton(onClick = onCams) { Text("Request from CAMS") }
            TextButton(onClick = onKfin) { Text("Request from KFintech") }
        }
        Text(
            "Your statement is unlocked and read on this phone. Only the resulting holdings are saved to your backup.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
internal fun PasswordStep(s: ImportState.NeedPassword, onUnlock: (String) -> Unit, onCancel: () -> Unit) {
    var password by remember { mutableStateOf("") }
    Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(s.sourceLabel, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("Enter the password you set when requesting this statement.")
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Statement password") },
            singleLine = true,
            isError = s.wrongPassword,
            supportingText = { if (s.wrongPassword) Text("That password didn't work. Try again.") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth()
        )
        Button(onClick = { onUnlock(password) }, enabled = password.isNotEmpty(), modifier = Modifier.fillMaxWidth()) {
            Text("Unlock and read")
        }
        TextButton(onClick = onCancel) { Text("Cancel") }
    }
}

@Composable
internal fun PreviewStep(holdings: List<CasHolding>, onConfirm: () -> Unit, onCancel: () -> Unit) {
    val total = holdings.sumOf { it.marketValue }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${holdings.size} holdings • ", style = MaterialTheme.typography.titleMedium)
            AnimatedAmount(total, MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), MaterialTheme.colorScheme.primary)
        }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(holdings, key = { _, h -> h.folio + h.isin }) { index, h ->
                Card(Modifier.fillMaxWidth().enterStaggered(index, key = h.folio + h.isin)) {
                    Column(Modifier.padding(14.dp)) {
                        Text(h.schemeName, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(
                            "Folio ${h.folio} • ${"%,.3f".format(h.units)} units",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(FormatUtils.formatINR(h.marketValue), style = MaterialTheme.typography.titleSmall)
                            h.costValue?.takeIf { it > 0 }?.let { cost ->
                                val gain = h.marketValue - cost
                                Text(
                                    (if (gain >= 0) "+" else "") + FormatUtils.formatINR(gain),
                                    color = if (gain >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                }
            }
        }
        Button(onClick = onConfirm, modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
            Text("Add ${holdings.size} to portfolio")
        }
        TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) { Text("Cancel") }
    }
}
