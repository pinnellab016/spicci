package it.pinnella.spicci.data.backup

import android.content.ContentResolver
import android.net.Uri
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
) {
    companion object {
        fun of(resolver: ContentResolver) = BackupDocuments(
            // "wt": write and truncate (docs/PIANO-TECNICO.md, section 5).
            openForWriting = { uri -> resolver.openOutputStream(uri, "wt") ?: throw FileNotFoundException(uri.toString()) },
            openForReading = { uri -> resolver.openInputStream(uri) ?: throw FileNotFoundException(uri.toString()) },
        )
    }
}
