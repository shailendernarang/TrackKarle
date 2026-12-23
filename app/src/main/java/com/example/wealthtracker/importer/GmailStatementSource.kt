package com.example.wealthtracker.importer

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

/** A statement PDF attached to an email in the user's Gmail. */
data class GmailStatement(
    val messageId: String,
    val attachmentId: String,
    val fileName: String,
    val subject: String,
    val date: String
)

class GmailAccessExpired : Exception("Gmail access expired")

/**
 * Finds CAS emails with the Gmail REST API, using a short-lived access token
 * for the gmail.readonly scope. Everything runs on the phone; nothing from
 * the mailbox is sent to any server other than Google's.
 */
@Singleton
class GmailStatementSource @Inject constructor() {

    private val http = OkHttpClient()
    private val base = "https://gmail.googleapis.com/gmail/v1/users/me"

    /** Searches the last year of mail for CAS PDFs, newest first. */
    suspend fun findStatements(accessToken: String, max: Int = 5): List<GmailStatement> = withContext(Dispatchers.IO) {
        val url = "$base/messages".toHttpUrl().newBuilder()
            .addQueryParameter("q", QUERY)
            .addQueryParameter("maxResults", max.toString())
            .build()
        val list = getJson(url.toString(), accessToken)
        val messages = list.optJSONArray("messages") ?: return@withContext emptyList()

        val out = mutableListOf<GmailStatement>()
        for (i in 0 until messages.length()) {
            val id = messages.getJSONObject(i).getString("id")
            val msg = getJson("$base/messages/$id?format=full", accessToken)
            val payload = msg.optJSONObject("payload") ?: continue
            val headers = payload.optJSONArray("headers")
            var subject = ""
            var date = ""
            if (headers != null) for (h in 0 until headers.length()) {
                val hdr = headers.getJSONObject(h)
                when (hdr.optString("name").lowercase()) {
                    "subject" -> subject = hdr.optString("value")
                    "date" -> date = hdr.optString("value")
                }
            }
            collectPdfParts(payload).forEach { (fileName, attachmentId) ->
                out += GmailStatement(id, attachmentId, fileName, subject, date)
            }
        }
        out
    }

    suspend fun download(accessToken: String, statement: GmailStatement): ByteArray = withContext(Dispatchers.IO) {
        val json = getJson("$base/messages/${statement.messageId}/attachments/${statement.attachmentId}", accessToken)
        Base64.decode(json.getString("data"), Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }

    private fun collectPdfParts(part: JSONObject): List<Pair<String, String>> {
        val found = mutableListOf<Pair<String, String>>()
        val name = part.optString("filename")
        val attId = part.optJSONObject("body")?.optString("attachmentId").orEmpty()
        if (name.endsWith(".pdf", ignoreCase = true) && attId.isNotEmpty()) found += name to attId
        val parts = part.optJSONArray("parts")
        if (parts != null) for (i in 0 until parts.length()) found += collectPdfParts(parts.getJSONObject(i))
        return found
    }

    private fun getJson(url: String, token: String): JSONObject {
        val req = Request.Builder().url(url).header("Authorization", "Bearer $token").build()
        http.newCall(req).execute().use { resp ->
            if (resp.code == 401) throw GmailAccessExpired()
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) error("Gmail request failed (${resp.code})")
            return JSONObject(body)
        }
    }

    companion object {
        const val SCOPE = "https://www.googleapis.com/auth/gmail.readonly"
        private const val QUERY =
            "has:attachment filename:pdf subject:(\"consolidated account statement\" OR CAS) newer_than:1y"
    }
}
