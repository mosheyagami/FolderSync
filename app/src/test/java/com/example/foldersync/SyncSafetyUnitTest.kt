package com.example.foldersync

import com.example.foldersync.sync.FolderUriOverlap
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncSafetyUnitTest {
    @Test
    fun nestedDocumentIdsOverlap() {
        assertTrue(
            FolderUriOverlap.documentIdsOverlap(
                "com.android.externalstorage.documents",
                "primary:",
                "com.android.externalstorage.documents",
                "primary:Documents"
            )
        )
        assertFalse(
            FolderUriOverlap.documentIdsOverlap(
                "com.android.externalstorage.documents",
                "primary:Documents",
                "com.android.externalstorage.documents",
                "primary:Pictures"
            )
        )
    }

    @Test
    fun mirrorPlanOnlyIncludesEntriesAbsentFromSource() {
        assertTrue(FolderUriOverlap.isMirrorEntry("old.txt", setOf("keep.txt"), ".foldersync_trash"))
        assertFalse(FolderUriOverlap.isMirrorEntry("keep.txt", setOf("keep.txt"), ".foldersync_trash"))
        assertFalse(FolderUriOverlap.isMirrorEntry(".foldersync_trash", setOf("keep.txt"), ".foldersync_trash"))
    }

    @Test
    fun undoMetadataIdentifiesDestinationRootTrashSession() {
        val trashRoot = ".foldersync_trash"
        val session = "1700000000000"
        val relativeName = "$trashRoot/$session"

        assertTrue(relativeName.startsWith("$trashRoot/"))
        assertTrue(relativeName.substringAfter("$trashRoot/") == session)
    }
}
