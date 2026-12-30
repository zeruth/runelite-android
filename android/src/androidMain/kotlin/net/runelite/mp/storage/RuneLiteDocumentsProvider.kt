package net.runelite.mp.storage

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.database.MatrixCursor
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.provider.DocumentsContract.Root
import android.provider.DocumentsProvider
import android.webkit.MimeTypeMap
import android.widget.Toast
import net.runelite.mp.R
import java.io.File
import java.io.FileNotFoundException

/**
 * Exposes RuneLite's internal `.runelite` directory (`filesDir/.runelite`) through Android's
 * Storage Access Framework (SAF) so users on non-rooted devices can browse, back up, and
 * restore plugin data (such as Chance Man JSON files, profiles, screenshots, and logs) from
 * the system Files app or any SAF-compatible file manager.
 *
 * App-private account stores (`filesDir/accounts`, `filesDir/jagex-accounts`) live outside
 * `.runelite` and are unreachable. Auth-sensitive top-level files inside `.runelite`
 * (`session`, `credentials.properties`) are also hidden and blocked.
 */
class RuneLiteDocumentsProvider : DocumentsProvider()
{
    private val defaultRootProjection = arrayOf(
        Root.COLUMN_ROOT_ID,
        Root.COLUMN_MIME_TYPES,
        Root.COLUMN_FLAGS,
        Root.COLUMN_ICON,
        Root.COLUMN_TITLE,
        Root.COLUMN_SUMMARY,
        Root.COLUMN_DOCUMENT_ID,
        Root.COLUMN_AVAILABLE_BYTES,
    )

    private val defaultDocumentProjection = arrayOf(
        Document.COLUMN_DOCUMENT_ID,
        Document.COLUMN_MIME_TYPE,
        Document.COLUMN_DISPLAY_NAME,
        Document.COLUMN_LAST_MODIFIED,
        Document.COLUMN_FLAGS,
        Document.COLUMN_SIZE,
    )

    private fun rootDir(): File
    {
        val ctx = context ?: throw FileNotFoundException("Provider context unavailable")
        return File(ctx.filesDir, ".runelite").apply { mkdirs() }
    }

    private fun authority(): String
    {
        val ctx = context ?: throw FileNotFoundException("Provider context unavailable")
        return authorityFor(ctx)
    }

    override fun onCreate(): Boolean = true

    override fun queryRoots(projection: Array<out String>?): Cursor
    {
        val root = rootDir()
        val result = MatrixCursor(projection ?: defaultRootProjection)
        result.newRow().apply {
            add(Root.COLUMN_ROOT_ID, ROOT_ID)
            add(Root.COLUMN_DOCUMENT_ID, ROOT_DOC_ID)
            add(Root.COLUMN_TITLE, "RuneLite")
            add(Root.COLUMN_SUMMARY, ".runelite")
            add(Root.COLUMN_ICON, R.mipmap.ic_launcher)
            add(Root.COLUMN_MIME_TYPES, "*/*")
            add(Root.COLUMN_AVAILABLE_BYTES, root.usableSpace)
            add(
                Root.COLUMN_FLAGS,
                Root.FLAG_SUPPORTS_CREATE or Root.FLAG_LOCAL_ONLY or Root.FLAG_SUPPORTS_IS_CHILD,
            )
        }
        return result
    }

    override fun queryDocument(documentId: String, projection: Array<out String>?): Cursor
    {
        val file = resolveExistingFile(documentId)
        val result = MatrixCursor(projection ?: defaultDocumentProjection)
        includeFile(result, documentId, file)
        return result
    }

    override fun queryChildDocuments(
        parentDocumentId: String,
        projection: Array<out String>?,
        sortOrder: String?,
    ): Cursor
    {
        val parent = resolveExistingFile(parentDocumentId)
        if (!parent.isDirectory) throw FileNotFoundException("Not a directory: $parentDocumentId")
        val root = rootDir().canonicalFile
        val isRoot = parent.canonicalFile == root
        val result = MatrixCursor(projection ?: defaultDocumentProjection)
        val children = parent.listFiles()
            ?.filter { child -> !(isRoot && isBlockedTopLevel(child.name)) }
            ?.sortedWith(compareBy<File> { !it.isDirectory }.thenBy { it.name.lowercase() })
            .orEmpty()
        for (child in children)
        {
            includeFile(result, docIdFor(child), child)
        }
        context?.contentResolver?.let { resolver ->
            result.setNotificationUri(
                resolver,
                DocumentsContract.buildChildDocumentsUri(authority(), parentDocumentId),
            )
        }
        return result
    }

    override fun openDocument(
        documentId: String,
        mode: String,
        signal: CancellationSignal?,
    ): ParcelFileDescriptor
    {
        val file = resolveExistingFile(documentId)
        if (file.isDirectory) throw FileNotFoundException("Cannot open directory: $documentId")
        val accessMode = ParcelFileDescriptor.parseMode(mode)
        return ParcelFileDescriptor.open(file, accessMode)
    }

    override fun createDocument(
        parentDocumentId: String,
        mimeType: String,
        displayName: String,
    ): String
    {
        val parent = resolveExistingFile(parentDocumentId)
        if (!parent.isDirectory) throw FileNotFoundException("Parent is not a directory: $parentDocumentId")
        val cleanName = sanitizeName(displayName)
        val root = rootDir().canonicalFile
        if (parent.canonicalFile == root && isBlockedTopLevel(cleanName))
        {
            throw FileNotFoundException("Reserved file name: $cleanName")
        }

        val target = uniqueChild(parent, cleanName, mimeType == Document.MIME_TYPE_DIR)
        assertWithinRoot(target)
        val created = if (mimeType == Document.MIME_TYPE_DIR) target.mkdir() else target.createNewFile()
        if (!created) throw FileNotFoundException("Failed to create ${target.name}")
        notifyChildrenChanged(parentDocumentId)
        return docIdFor(target)
    }

    override fun deleteDocument(documentId: String)
    {
        val file = resolveExistingFile(documentId)
        val root = rootDir().canonicalFile
        if (file.canonicalFile == root) throw FileNotFoundException("Cannot delete root directory")
        val parentDocId = file.parentFile?.let { docIdFor(it) }
        val deleted = if (file.isDirectory) file.deleteRecursively() else file.delete()
        if (!deleted) throw FileNotFoundException("Failed to delete $documentId")
        if (parentDocId != null) notifyChildrenChanged(parentDocId)
    }

    override fun removeDocument(documentId: String, parentDocumentId: String)
    {
        deleteDocument(documentId)
    }

    override fun renameDocument(documentId: String, displayName: String): String
    {
        val file = resolveExistingFile(documentId)
        val root = rootDir().canonicalFile
        if (file.canonicalFile == root) throw FileNotFoundException("Cannot rename root directory")
        val parent = file.parentFile ?: throw FileNotFoundException("Missing parent for $documentId")
        val cleanName = sanitizeName(displayName)
        if (parent.canonicalFile == root && isBlockedTopLevel(cleanName))
        {
            throw FileNotFoundException("Reserved file name: $cleanName")
        }
        val target = File(parent, cleanName)
        assertWithinRoot(target)
        if (target.exists()) throw FileNotFoundException("Target already exists: $cleanName")
        if (!file.renameTo(target)) throw FileNotFoundException("Failed to rename $documentId to $cleanName")
        notifyChildrenChanged(docIdFor(parent))
        return docIdFor(target)
    }

    override fun isChildDocument(parentDocumentId: String, documentId: String): Boolean
    {
        return try
        {
            val parent = resolveExistingFile(parentDocumentId).canonicalFile
            val child = resolveExistingFile(documentId).canonicalFile
            child == parent || child.path.startsWith(parent.path + File.separator)
        }
        catch (_: Throwable)
        {
            false
        }
    }

    private fun includeFile(result: MatrixCursor, docId: String, file: File)
    {
        val isRoot = docId == ROOT_DOC_ID
        val isDir = file.isDirectory
        var flags = 0
        if (isDir)
        {
            flags = flags or Document.FLAG_DIR_SUPPORTS_CREATE
        }
        else if (file.canWrite())
        {
            flags = flags or Document.FLAG_SUPPORTS_WRITE
        }
        if (!isRoot && file.canWrite())
        {
            flags = flags or Document.FLAG_SUPPORTS_DELETE or Document.FLAG_SUPPORTS_RENAME or Document.FLAG_SUPPORTS_REMOVE
        }
        result.newRow().apply {
            add(Document.COLUMN_DOCUMENT_ID, docId)
            add(Document.COLUMN_DISPLAY_NAME, if (isRoot) "RuneLite (.runelite)" else file.name)
            add(Document.COLUMN_MIME_TYPE, if (isDir) Document.MIME_TYPE_DIR else mimeTypeFor(file))
            add(Document.COLUMN_LAST_MODIFIED, file.lastModified())
            add(Document.COLUMN_FLAGS, flags)
            add(Document.COLUMN_SIZE, if (isDir) 0L else file.length())
        }
    }

    private fun resolveExistingFile(documentId: String): File
    {
        if (!documentId.startsWith(ROOT_DOC_ID))
        {
            throw FileNotFoundException("Unknown documentId: $documentId")
        }
        val rel = documentId.removePrefix(ROOT_DOC_ID)
        val root = rootDir()
        if (rel.isEmpty()) return root
        val segments = rel.split('/')
        if (segments.any { it.isEmpty() || it == "." || it == ".." || it.contains('\\') })
        {
            throw FileNotFoundException("Invalid documentId: $documentId")
        }
        if (isBlockedTopLevel(segments.first()))
        {
            throw FileNotFoundException("Access denied: $documentId")
        }
        val file = File(root, rel)
        assertWithinRoot(file)
        if (!file.exists()) throw FileNotFoundException("Missing file: $documentId")
        return file
    }

    private fun assertWithinRoot(file: File)
    {
        val rootCanon = rootDir().canonicalFile
        val targetCanon = file.canonicalFile
        val inside = targetCanon == rootCanon || targetCanon.path.startsWith(rootCanon.path + File.separator)
        if (!inside) throw FileNotFoundException("Path escapes .runelite root")
    }

    private fun docIdFor(file: File): String
    {
        val rootCanon = rootDir().canonicalFile
        val targetCanon = file.canonicalFile
        if (targetCanon == rootCanon) return ROOT_DOC_ID
        val prefix = rootCanon.path + File.separator
        if (!targetCanon.path.startsWith(prefix))
        {
            throw FileNotFoundException("Path escapes .runelite root")
        }
        val rel = targetCanon.path.removePrefix(prefix).replace(File.separatorChar, '/')
        return "$ROOT_DOC_ID$rel"
    }

    private fun sanitizeName(raw: String): String
    {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed == "." || trimmed == ".." || trimmed.contains('/') || trimmed.contains('\\'))
        {
            throw FileNotFoundException("Invalid name: $raw")
        }
        return trimmed
    }

    private fun uniqueChild(parent: File, name: String, isDir: Boolean): File
    {
        var candidate = File(parent, name)
        if (!candidate.exists()) return candidate
        val dot = if (isDir) -1 else name.lastIndexOf('.')
        val base = if (dot > 0) name.substring(0, dot) else name
        val ext = if (dot > 0) name.substring(dot) else ""
        var i = 1
        while (candidate.exists())
        {
            candidate = File(parent, "$base ($i)$ext")
            i++
        }
        return candidate
    }

    private fun isBlockedTopLevel(name: String): Boolean =
        BLOCKED_TOP_LEVEL.contains(name.lowercase())

    private fun mimeTypeFor(file: File): String
    {
        val ext = file.extension.lowercase()
        return when (ext)
        {
            "json" -> "application/json"
            "properties", "log", "txt", "cfg", "ini" -> "text/plain"
            "png" -> "image/png"
            "jpg", "jpeg" -> "image/jpeg"
            "zip" -> "application/zip"
            else -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
        }
    }

    private fun notifyChildrenChanged(parentDocumentId: String)
    {
        context?.contentResolver?.notifyChange(
            DocumentsContract.buildChildDocumentsUri(authority(), parentDocumentId),
            null,
        )
    }

    companion object
    {
        const val ROOT_ID = "runelite"
        const val ROOT_DOC_ID = "runelite:"
        private val BLOCKED_TOP_LEVEL = setOf("credentials.properties", "session")

        fun authorityFor(context: Context): String = "${context.packageName}.documents"

        /**
         * Opens Android's Files app directly at the RuneLite `.runelite` provider root.
         * Falls back to a document-URI view or a short guidance toast if the ROM hides DocumentsUI.
         */
        fun openDataFolder(context: Context): Boolean
        {
            val authority = authorityFor(context)
            val rootUri = DocumentsContract.buildRootUri(authority, ROOT_ID)
            val intents = listOf(
                Intent(Intent.ACTION_VIEW)
                    .setDataAndType(rootUri, Root.MIME_TYPE_ITEM)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                Intent(Intent.ACTION_VIEW)
                    .setDataAndType(
                        DocumentsContract.buildDocumentUri(authority, ROOT_DOC_ID),
                        Document.MIME_TYPE_DIR,
                    )
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            for (intent in intents)
            {
                try
                {
                    context.startActivity(intent)
                    return true
                }
                catch (_: ActivityNotFoundException)
                {
                    // Try next fallback.
                }
            }
            Toast.makeText(
                context,
                "Open your Files app and choose RuneLite from the sidebar",
                Toast.LENGTH_LONG,
            ).show()
            return false
        }
    }
}
