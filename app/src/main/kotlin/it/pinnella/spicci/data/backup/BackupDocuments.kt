package it.pinnella.spicci.data.backup

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import java.io.FileNotFoundException
import java.io.InputStream
import java.io.OutputStream

/**
 * Opens the file the user picked in the system file picker. The picker needs no permission.
 * Tests pass plain files instead of the content resolver.
 */
class BackupDocuments(
    /** Opens for writing and truncates: an older, longer file never leaves a tail behind. */
    val openForWriting: (Uri) -> OutputStream,
    val openForReading: (Uri) -> InputStream,
    /**
     * Removes a file the picker created for an export that then failed, so no empty or partial
     * backup file is left to be mistaken for a good one. Best effort: false if it stays.
     */
    val delete: (Uri) -> Boolean,
) {
    companion object {
        fun of(resolver: ContentResolver) = BackupDocuments(
            openForWriting = { uri ->
                // "wt": write and truncate (docs/PIANO-TECNICO.md, section 5). Some providers refuse the
                // mode, with one of these exceptions (FileNotFoundException "Unsupported mode" is the
                // common one): the picker has just created the file empty, so plain "w" is safe then.
                // If the file itself is missing, "w" fails too and its exception goes to the caller.
                val stream = try {
                    resolver.openOutputStream(uri, "wt")
                } catch (e: FileNotFoundException) {
                    resolver.openOutputStream(uri, "w")
                } catch (e: IllegalArgumentException) {
                    resolver.openOutputStream(uri, "w")
                } catch (e: UnsupportedOperationException) {
                    resolver.openOutputStream(uri, "w")
                }
                stream ?: throw FileNotFoundException(uri.toString())
            },
            openForReading = { uri -> resolver.openInputStream(uri) ?: throw FileNotFoundException(uri.toString()) },
            delete = { uri -> runCatching { DocumentsContract.deleteDocument(resolver, uri) }.getOrDefault(false) },
        )
    }
}
