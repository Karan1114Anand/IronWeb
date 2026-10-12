package app.ironweb.ui.settings

import android.content.ContentResolver
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/** Content-resolver side of backup. Both calls run on Dispatchers.IO and never throw. */
object BackupFiles {
    suspend fun write(resolver: ContentResolver, uri: Uri, text: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val out = resolver.openOutputStream(uri, "wt") ?: return@withContext Result.failure(IOException("no stream"))
            out.use { it.write(text.toByteArray(Charsets.UTF_8)) }
            Result.success(Unit)
        } catch (e: IOException) {
            Result.failure(IllegalStateException("Couldn't save the backup. Check there is free space and try again."))
        } catch (e: SecurityException) {
            Result.failure(IllegalStateException("Ironweb isn't allowed to write to that location. Choose another one."))
        }
    }

    suspend fun read(resolver: ContentResolver, uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        try {
            val input = resolver.openInputStream(uri) ?: return@withContext Result.failure(IOException("no stream"))
            input.use { BackupIo.readLimited(it) }
        } catch (e: IOException) {
            Result.failure(IllegalStateException("Couldn't read that file. Pick it again or choose another one."))
        } catch (e: SecurityException) {
            Result.failure(IllegalStateException("Ironweb isn't allowed to read that file. Choose another one."))
        }
    }
}
