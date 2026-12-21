package com.example.foldersync.sync

object FolderUriOverlap {
    fun documentIdsOverlap(authority: String?, firstId: String, secondAuthority: String?, secondId: String): Boolean {
        if (authority != secondAuthority) return false
        val first = normalizeDocumentId(firstId)
        val second = normalizeDocumentId(secondId)
        if (first == second || first.startsWith("$second/") || second.startsWith("$first/")) return true
        if (!first.contains(':') && second.startsWith("$first:")) return true
        if (!second.contains(':') && first.startsWith("$second:")) return true
        return false
    }

    private fun normalizeDocumentId(id: String): String =
        id.trimEnd('/', ':')

    fun isMirrorEntry(name: String?, sourceNames: Set<String>, trashFolder: String): Boolean =
        name != null && name !in sourceNames && name != trashFolder
}
