package com.example.foldersync.sync

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.security.MessageDigest

enum class SyncPlanAction { COPY, REPLACE, SKIP, DELETE }

data class SyncPlanItem(
    val action: SyncPlanAction,
    val path: String,
    val size: Long
)

data class SyncPlan(
    val items: List<SyncPlanItem>,
    val totalSize: Long,
    val estimatedSeconds: Long
) {
    val copies: List<SyncPlanItem> get() = items.filter { it.action == SyncPlanAction.COPY }
    val replacements: List<SyncPlanItem> get() = items.filter { it.action == SyncPlanAction.REPLACE }
    val skips: List<SyncPlanItem> get() = items.filter { it.action == SyncPlanAction.SKIP }
    val deletions: List<SyncPlanItem> get() = items.filter { it.action == SyncPlanAction.DELETE }
}

data class SyncProgress(
    val currentFile: String,
    val copied: Int,
    val replaced: Int,
    val skipped: Int,
    val failed: Int
)

data class SyncResult(
    val copied: Int,
    val replaced: Int,
    val skipped: Int,
    val failed: Int,
    val errors: List<String>
)

class SyncEngine(private val context: Context) {
    companion object {
        private const val TRASH_FOLDER = ".foldersync_trash"
        private const val LAST_MIRROR_DESTINATION_KEY = "last_mirror_destination_uri"
        private const val LAST_MIRROR_TRASH_KEY = "last_mirror_trash_name"
        private val syncMutex = Mutex()
    }

    private var copied = 0
    private var replaced = 0
    private var skipped = 0
    private var failed = 0
    private val errors = mutableListOf<String>()

    suspend fun buildPlan(
        sourceUri: Uri,
        destinationUri: Uri,
        mirrorMode: Boolean = false
    ): SyncPlan = withContext(Dispatchers.IO) {
        if (sourceUri == destinationUri || foldersOverlap(sourceUri, destinationUri)) {
            throw IllegalArgumentException("Source and destination folders must be different and non-overlapping.")
        }
        val source = DocumentFile.fromTreeUri(context, sourceUri)
            ?: throw IllegalArgumentException("Source folder is not available.")
        val destination = DocumentFile.fromTreeUri(context, destinationUri)
            ?: throw IllegalArgumentException("Destination folder is not available.")
        if (!source.exists() || !source.isDirectory || !destination.exists() || !destination.isDirectory) {
            throw IllegalArgumentException("Source and destination folders must be available.")
        }

        val items = mutableListOf<SyncPlanItem>()
        buildSourcePlan(source, destination, "", items)
        if (mirrorMode) {
            val sourceNames = source.listFiles().mapNotNull { it.name }.toSet()
            destination.listFiles()
                .filter { it.name != null && it.name !in sourceNames && it.name != TRASH_FOLDER }
                .forEach { items += SyncPlanItem(SyncPlanAction.DELETE, it.name!!, entrySize(it)) }
        }
        val totalSize = items.filter { it.action != SyncPlanAction.SKIP }
            .sumOf { it.size }
        val estimatedSeconds = if (totalSize <= 0) 0 else
            kotlin.math.max(1, (totalSize + (10 * 1024 * 1024) - 1) / (10 * 1024 * 1024))
        SyncPlan(items.sortedWith(compareBy({ it.action.name }, { it.path })), totalSize, estimatedSeconds)
    }

    private fun buildSourcePlan(
        source: DocumentFile,
        destination: DocumentFile,
        prefix: String,
        items: MutableList<SyncPlanItem>
    ) {
        val destinationChildren = destination.listFiles().associateBy { it.name }
        source.listFiles().forEach { sourceEntry ->
            val name = sourceEntry.name ?: return@forEach
            val path = if (prefix.isBlank()) name else "$prefix/$name"
            val destinationEntry = destinationChildren[name]
            if (sourceEntry.isDirectory) {
                if (destinationEntry?.isDirectory == true) {
                    buildSourcePlan(sourceEntry, destinationEntry, path, items)
                } else {
                    items += SyncPlanItem(SyncPlanAction.COPY, "$path/", entrySize(sourceEntry))
                }
            } else if (sourceEntry.isFile) {
                when {
                    destinationEntry == null -> items += SyncPlanItem(SyncPlanAction.COPY, path, sourceEntry.length())
                    !destinationEntry.isFile -> items += SyncPlanItem(SyncPlanAction.REPLACE, path, sourceEntry.length())
                    sourceEntry.length() != destinationEntry.length() ->
                        items += SyncPlanItem(SyncPlanAction.REPLACE, path, sourceEntry.length())
                    sha256(sourceEntry) == sha256(destinationEntry) ->
                        items += SyncPlanItem(SyncPlanAction.SKIP, path, sourceEntry.length())
                    else -> items += SyncPlanItem(SyncPlanAction.REPLACE, path, sourceEntry.length())
                }
            }
        }
    }

    private fun entrySize(file: DocumentFile): Long {
        if (!file.isDirectory) return file.length().coerceAtLeast(0)
        return file.listFiles().sumOf { entrySize(it) }
    }

    suspend fun undoLastMirrorSync(): Int = withContext(Dispatchers.IO) {
        val prefs = context.getSharedPreferences("folder_sync_preferences", Context.MODE_PRIVATE)
        val destinationUri = prefs.getString(LAST_MIRROR_DESTINATION_KEY, null)?.let(Uri::parse)
            ?: return@withContext 0
        val trashName = prefs.getString(LAST_MIRROR_TRASH_KEY, null)
            ?: return@withContext 0
        val destination = DocumentFile.fromTreeUri(context, destinationUri)
            ?: return@withContext 0
        val trashRoot = destination.findFile(TRASH_FOLDER)
            ?: return@withContext 0
        val trash = trashRoot.findFile(trashName.substringAfter("$TRASH_FOLDER/"))
            ?: return@withContext 0
        if (!trash.exists() || !trash.isDirectory) return@withContext 0
        var restored = 0
        trash.listFiles().forEach { entry ->
            val target = destination.findFile(entry.name ?: return@forEach)
            if (entry.isDirectory) {
                val targetDirectory = target?.takeIf { it.isDirectory } ?: destination.createDirectory(entry.name!!)
                if (targetDirectory != null) {
                    restored += restoreEntry(entry, targetDirectory)
                }
            } else {
                val targetFile = if (target?.isFile == true) target else destination.createFile(entry.type ?: "application/octet-stream", entry.name!!)
                if (targetFile != null) {
                    copyFile(entry, targetFile)
                    restored++
                }
            }
        }
        if (trash.delete() && trashRoot.listFiles().isEmpty()) trashRoot.delete()
        prefs.edit()
            .remove(LAST_MIRROR_DESTINATION_KEY)
            .remove(LAST_MIRROR_TRASH_KEY)
            .apply()
        restored
    }

    private fun restoreEntry(source: DocumentFile, destinationDirectory: DocumentFile): Int {
        var restored = 0
        source.listFiles().forEach { entry ->
            val name = entry.name ?: return@forEach
            if (entry.isDirectory) {
                val existing = destinationDirectory.findFile(name)
                val directory = existing?.takeIf { it.isDirectory } ?: destinationDirectory.createDirectory(name)
                if (directory != null) restored += restoreEntry(entry, directory)
            } else {
                val existing = destinationDirectory.findFile(name)
                val target = if (existing?.isFile == true) existing else
                    destinationDirectory.createFile(entry.type ?: "application/octet-stream", name)
                if (target != null) {
                    copyFile(entry, target)
                    restored++
                }
            }
        }
        return restored
    }

    suspend fun sync(
        sourceUri: Uri,
        destinationUri: Uri,
        mirrorMode: Boolean = false,
        onProgress: suspend (SyncProgress) -> Unit
    ): SyncResult = syncMutex.withLock {
        withContext(Dispatchers.IO) {
        currentCoroutineContext().ensureActive()
        copied = 0
        replaced = 0
        skipped = 0
        failed = 0
        errors.clear()

        if (sourceUri == destinationUri || foldersOverlap(sourceUri, destinationUri)) {
            throw IllegalArgumentException("Source and destination folders must be different and non-overlapping.")
        }

        val source = DocumentFile.fromTreeUri(context, sourceUri)
            ?: throw IllegalArgumentException("Source folder is not available.")
        val destination = DocumentFile.fromTreeUri(context, destinationUri)
            ?: throw IllegalArgumentException("Destination folder is not available.")

        if (!source.exists() || !source.isDirectory) {
            throw IllegalArgumentException("Source folder is not available.")
        }
        if (!destination.exists() || !destination.isDirectory) {
            throw IllegalArgumentException("Destination folder is not available.")
        }

        scanAndSync(source, destination, onProgress)
        if (mirrorMode) {
            quarantineMirrorEntries(destination, source.listFiles().mapNotNull { it.name }.toSet(), destinationUri)
        }
        SyncResult(copied, replaced, skipped, failed, errors.toList())
        }
    }

    private suspend fun scanAndSync(
        source: DocumentFile,
        destination: DocumentFile,
        onProgress: suspend (SyncProgress) -> Unit
    ) {
        currentCoroutineContext().ensureActive()
        val destinationChildren = destination.listFiles().associateBy { it.name }

        source.listFiles().forEach { sourceEntry ->
            currentCoroutineContext().ensureActive()
            val name = sourceEntry.name ?: return@forEach
            if (sourceEntry.isDirectory) {
                val existing = destinationChildren[name]
                val destinationDirectory = when {
                    existing?.isDirectory == true -> existing
                    existing == null -> destination.createDirectory(name)
                    else -> null
                }
                if (destinationDirectory == null) {
                    recordFailure("$name: destination entry is not a folder.")
                    publishProgress(name, onProgress)
                } else {
                    scanAndSync(sourceEntry, destinationDirectory, onProgress)
                }
            } else if (sourceEntry.isFile) {
                publishProgress(name, onProgress)
                syncFile(sourceEntry, destinationChildren[name], destination, name, onProgress)
            }
        }

    }

    private fun quarantineMirrorEntries(destination: DocumentFile, sourceNames: Set<String>, destinationUri: Uri) {
        val entries = destination.listFiles().filter {
            val name = it.name
            name != null && name !in sourceNames && name != TRASH_FOLDER
        }
        if (entries.isEmpty()) return
        val trashRoot = destination.findFile(TRASH_FOLDER)?.takeIf { it.isDirectory }
            ?: destination.createDirectory(TRASH_FOLDER)
        val quarantine = trashRoot?.createDirectory(System.currentTimeMillis().toString())
        if (quarantine == null) {
            entries.forEach { recordFailure("${it.name}: could not create mirror quarantine.") }
            return
        }
        var allQuarantined = true
        entries.forEach { entry ->
            val name = entry.name ?: return@forEach
            try {
                copyEntryTo(entry, quarantine)
                if (!entry.delete()) throw IOException("Could not remove $name after quarantine.")
            } catch (e: Exception) {
                allQuarantined = false
                recordFailure("$name: ${e.message ?: e.javaClass.simpleName}")
            }
        }
        if (allQuarantined) {
            context.getSharedPreferences("folder_sync_preferences", Context.MODE_PRIVATE).edit()
                .putString(LAST_MIRROR_DESTINATION_KEY, destinationUri.toString())
                .putString(LAST_MIRROR_TRASH_KEY, "$TRASH_FOLDER/${quarantine.name}")
                .apply()
        }
    }

    private fun copyEntryTo(source: DocumentFile, destinationDirectory: DocumentFile) {
        val name = source.name ?: throw IOException("Unnamed entry.")
        if (source.isDirectory) {
            val directory = destinationDirectory.createDirectory(name)
                ?: throw IOException("Could not create quarantine folder $name.")
            source.listFiles().forEach { copyEntryTo(it, directory) }
        } else if (source.isFile) {
            val target = destinationDirectory.createFile(source.type ?: "application/octet-stream", name)
                ?: throw IOException("Could not create quarantine file $name.")
            copyFile(source, target)
        }
    }

    private suspend fun syncFile(
        source: DocumentFile,
        destinationEntry: DocumentFile?,
        destinationDirectory: DocumentFile,
        name: String,
        onProgress: suspend (SyncProgress) -> Unit
    ) {
        try {
            currentCoroutineContext().ensureActive()
            if (destinationEntry == null) {
                val created = destinationDirectory.createFile(
                    source.type ?: "application/octet-stream",
                    name
                ) ?: throw IOException("Could not create $name")
                copyAndVerify(source, created)
                copied++
            } else if (!destinationEntry.isFile) {
                throw IOException("Destination $name is not a file.")
            } else {
                val sourceHash = if (source.length() == destinationEntry.length()) sha256(source) else null
                val destinationHash = if (sourceHash != null) sha256(destinationEntry) else null
                if (sourceHash != null && sourceHash == destinationHash) {
                    skipped++
                } else {
                    replaceAndVerify(source, destinationEntry)
                    replaced++
                }
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            recordFailure("$name: ${e.message ?: e.javaClass.simpleName}")
        }
        publishProgress(name, onProgress)
    }

    private fun copyAndVerify(source: DocumentFile, destination: DocumentFile) {
        val sourceHash = sha256(source)
        context.contentResolver.openInputStream(source.uri)?.use { input ->
            context.contentResolver.openOutputStream(destination.uri, "w")?.use { output ->
                input.copyTo(output)
            } ?: throw IOException("Could not open destination for writing.")
        } ?: throw IOException("Could not open source for reading.")

        if (sha256(destination) != sourceHash) {
            throw IOException("Copied file failed verification.")
        }
    }

    private fun replaceAndVerify(source: DocumentFile, destination: DocumentFile) {
        val sourceHash = sha256(source)
        val backup = destination.parentFile?.createFile("application/octet-stream", ".foldersync-${destination.name}")
        if (backup != null) copyFile(destination, backup)
        try {
            context.contentResolver.openInputStream(source.uri)?.use { input ->
                context.contentResolver.openOutputStream(destination.uri, "wt")?.use { output ->
                    input.copyTo(output)
                } ?: throw IOException("Could not open destination for writing.")
            } ?: throw IOException("Could not open source for reading.")

            if (sha256(destination) != sourceHash) {
                throw IOException("Replacement failed verification.")
            }
            backup?.delete()
        } catch (e: Exception) {
            if (backup != null && backup.exists()) {
                try {
                    copyFile(backup, destination)
                    backup.delete()
                } catch (_: Exception) {
                    // Preserve the backup if restoration is not possible.
                }
            }
            throw e
        }
    }

    private fun copyFile(source: DocumentFile, destination: DocumentFile) {
        context.contentResolver.openInputStream(source.uri)?.use { input ->
            context.contentResolver.openOutputStream(destination.uri, "w")?.use { output ->
                input.copyTo(output)
            } ?: throw IOException("Could not open destination for writing.")
        } ?: throw IOException("Could not open source for reading.")
    }

    private fun sha256(file: DocumentFile): String? {
        val digest = MessageDigest.getInstance("SHA-256")
        return try {
            context.contentResolver.openInputStream(file.uri)?.use { input ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    if (read > 0) digest.update(buffer, 0, read)
                }
            } ?: return null
            digest.digest().joinToString("") { "%02x".format(it) }
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun publishProgress(
        currentFile: String,
        onProgress: suspend (SyncProgress) -> Unit
    ) {
        withContext(Dispatchers.Main) {
            onProgress(
                SyncProgress(currentFile, copied, replaced, skipped, failed)
            )
        }
    }

    private fun recordFailure(message: String) {
        failed++
        errors.add(message)
    }

    private fun foldersOverlap(first: Uri, second: Uri): Boolean {
        if (first.authority != second.authority) return false
        val a = try { DocumentsContract.getTreeDocumentId(first) } catch (_: Exception) { return false }
        val b = try { DocumentsContract.getTreeDocumentId(second) } catch (_: Exception) { return false }
        return FolderUriOverlap.documentIdsOverlap(first.authority, a, second.authority, b)
    }
}
