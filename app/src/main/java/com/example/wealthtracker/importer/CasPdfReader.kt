package com.example.wealthtracker.importer

import android.content.Context
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.text.PDFTextStripper
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

class WrongPdfPassword : Exception("Wrong statement password")

/** Unlocks a password-protected CAS PDF on the phone and returns its text. */
@Singleton
class CasPdfReader @Inject constructor(
    @ApplicationContext private val context: Context
) {
    @Volatile private var initialised = false

    suspend fun readText(pdf: ByteArray, password: String): String = withContext(Dispatchers.IO) {
        if (!initialised) {
            PDFBoxResourceLoader.init(context)
            initialised = true
        }
        try {
            PDDocument.load(pdf, password).use { doc ->
                PDFTextStripper().apply { sortByPosition = true }.getText(doc)
            }
        } catch (e: InvalidPasswordException) {
            throw WrongPdfPassword()
        }
    }
}
