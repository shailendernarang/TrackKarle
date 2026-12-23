package com.example.wealthtracker.ui.importer

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.wealthtracker.data.repository.InvestmentRepository
import com.example.wealthtracker.importer.CasHolding
import com.example.wealthtracker.importer.CasParser
import com.example.wealthtracker.importer.CasPdfReader
import com.example.wealthtracker.importer.GmailAccessExpired
import com.example.wealthtracker.importer.GmailStatement
import com.example.wealthtracker.importer.GmailStatementSource
import com.example.wealthtracker.importer.WrongPdfPassword
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

sealed interface ImportState {
    data object Start : ImportState
    data class Working(val label: String) : ImportState
    data class GmailResults(val statements: List<GmailStatement>) : ImportState
    /** PDF loaded; waiting for the statement password. */
    data class NeedPassword(val sourceLabel: String, val wrongPassword: Boolean = false) : ImportState
    data class Preview(val holdings: List<CasHolding>) : ImportState
    data class Done(val added: Int, val updated: Int) : ImportState
    data class Failed(val message: String) : ImportState
}

@HiltViewModel
class ImportViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val gmail: GmailStatementSource,
    private val pdfReader: CasPdfReader,
    private val repo: InvestmentRepository
) : ViewModel() {

    private val _state = MutableStateFlow<ImportState>(ImportState.Start)
    val state: StateFlow<ImportState> = _state

    private var pdfBytes: ByteArray? = null
    private var gmailToken: String? = null

    fun reset() { pdfBytes = null; _state.value = ImportState.Start }

    // --- Gmail path -------------------------------------------------------

    fun onGmailToken(token: String) {
        gmailToken = token
        _state.value = ImportState.Working("Looking for statement emails…")
        viewModelScope.launch {
            runCatching { gmail.findStatements(token) }
                .onSuccess { list ->
                    _state.value = if (list.isEmpty()) ImportState.Failed(
                        "No CAS email found in the last year. Request a Detailed CAS from CAMS (link below), " +
                            "wait for the email, then try again."
                    ) else ImportState.GmailResults(list)
                }
                .onFailure { fail(it) }
        }
    }

    fun onGmailAuthFailed(message: String?) {
        _state.value = ImportState.Failed(message ?: "Gmail access wasn't granted.")
    }

    fun pickGmailStatement(statement: GmailStatement) {
        val token = gmailToken ?: return reset()
        _state.value = ImportState.Working("Downloading ${statement.fileName}…")
        viewModelScope.launch {
            runCatching { gmail.download(token, statement) }
                .onSuccess { bytes ->
                    pdfBytes = bytes
                    _state.value = ImportState.NeedPassword(statement.fileName)
                }
                .onFailure { fail(it) }
        }
    }

    // --- File / share path ------------------------------------------------

    fun onPdfUri(uri: Uri) {
        _state.value = ImportState.Working("Opening file…")
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    appContext.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: error("Couldn't open that file")
                }
            }.onSuccess { bytes ->
                pdfBytes = bytes
                _state.value = ImportState.NeedPassword(uri.lastPathSegment ?: "Statement PDF")
            }.onFailure { fail(it) }
        }
    }

    // --- Unlock, parse, save ---------------------------------------------

    fun unlock(password: String) {
        val bytes = pdfBytes ?: return reset()
        val label = (state.value as? ImportState.NeedPassword)?.sourceLabel ?: "Statement"
        _state.value = ImportState.Working("Reading statement…")
        viewModelScope.launch {
            try {
                val text = pdfReader.readText(bytes, password)
                val holdings = withContext(Dispatchers.Default) { CasParser.parse(text) }
                _state.value = if (holdings.isEmpty()) ImportState.Failed(
                    "No mutual fund holdings found. This works with the Detailed CAS from CAMS or KFintech. " +
                        "Summary statements and NSDL/CDSL statements aren't supported yet."
                ) else ImportState.Preview(holdings.sortedByDescending { it.marketValue })
            } catch (e: WrongPdfPassword) {
                _state.value = ImportState.NeedPassword(label, wrongPassword = true)
            } catch (e: Exception) {
                fail(e)
            }
        }
    }

    fun confirm(holdings: List<CasHolding>) {
        _state.value = ImportState.Working("Adding to your portfolio…")
        viewModelScope.launch {
            runCatching { repo.importCasHoldings(holdings) }
                .onSuccess {
                    pdfBytes = null
                    _state.value = ImportState.Done(it.added, it.updated)
                }
                .onFailure { fail(it) }
        }
    }

    private fun fail(t: Throwable) {
        _state.value = ImportState.Failed(
            when (t) {
                is GmailAccessExpired -> "Gmail access expired. Tap Find in Gmail again."
                else -> t.message ?: "Something went wrong"
            }
        )
    }
}
