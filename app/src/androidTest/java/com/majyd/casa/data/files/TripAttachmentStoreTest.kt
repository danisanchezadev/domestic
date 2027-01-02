package com.majyd.casa.data.files

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import java.io.FileOutputStream
import java.io.ByteArrayInputStream
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import org.junit.Assert.assertFalse
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TripAttachmentStoreTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val store = TripAttachmentStore(context)

    @Test
    fun deletionWaitsUntilAnOpenedVerifiedTransferStreamIsClosed() = runBlocking {
        val source = createPng()
        val stored = store.importUri(Uri.fromFile(source), "Lease.png", "image/png")
        val stream = store.openVerified(stored.localPath, stored.byteSize, stored.sha256)
        try {
            val deletion = async { store.delete(stored.localPath) }
            delay(50)
            assertFalse(deletion.isCompleted)
            stream.close()
            deletion.await()
            assertFalse(store.exists(stored.localPath))
        } finally {
            runCatching { stream.close() }
            runCatching { store.delete(stored.localPath) }
            source.delete()
        }
    }

    @Test
    fun coverDraftSurvivesTemporarySweepWhileRetainedAndCanBeImportedThenRemoved() = runBlocking {
        val source = createJpeg()
        val bytes = source.readBytes()
        val id = store.writeCoverDraft(bytes)
        try {
            assertArrayEquals(bytes, store.readCoverDraft(id))
            assertNotNull(store.coverDraftUri(id))
            store.retainCoverDraft(id)
            store.removeStaleTemporaryFiles(minimumAgeMs = 60_000)
            assertTrue(store.readCoverDraft(id).isNotEmpty())
        } finally {
            store.deleteCoverDraft(id)
            source.delete()
        }
    }

    @Test
    fun retainedDraftLeaseRefreshesAgeButDoesNotProtectAnExpiredOrphanForever() = runBlocking {
        val source = createJpeg()
        val id = store.writeCoverDraft(source.readBytes())
        val file = File(File(context.filesDir, "trip-attachments"), "$id.draft")
        try {
            assertTrue(file.setLastModified(System.currentTimeMillis() - 48L * 60L * 60L * 1000L))
            store.retainCoverDraft(id)
            store.removeStaleTemporaryFiles(minimumAgeMs = 60_000)
            assertTrue(store.readCoverDraft(id).isNotEmpty())

            assertTrue(file.setLastModified(System.currentTimeMillis() - 48L * 60L * 60L * 1000L))
            store.removeStaleTemporaryFiles(minimumAgeMs = 60_000)
            assertFalse(runCatching { store.readCoverDraft(id) }.isSuccess)
        } finally {
            store.deleteCoverDraft(id)
            source.delete()
        }
    }

    @Test
    fun coverDraftCanBeDeletedAfterEditorCancel() = runBlocking {
        val source = createJpeg()
        val id = store.writeCoverDraft(source.readBytes())
        try {
            assertTrue(store.readCoverDraft(id).isNotEmpty())
            store.deleteCoverDraft(id)
            assertFalse(runCatching { store.readCoverDraft(id) }.isSuccess)
        } finally {
            source.delete()
        }
    }

    @Test
    fun coverDraftIsRecoverableFromANewStoreInstanceAfterScreenRecreation() = runBlocking {
        val source = createJpeg()
        val id = store.writeCoverDraft(source.readBytes())
        try {
            val recreatedStore = TripAttachmentStore(context)
            assertArrayEquals(source.readBytes(), recreatedStore.readCoverDraft(id))
            assertNotNull(recreatedStore.coverDraftUri(id))
        } finally {
            store.deleteCoverDraft(id)
            source.delete()
        }
    }

    @Test
    fun validImageIsPublishedAsStablePrivateIdentityAndPassesSha256() = runBlocking {
        val source = createPng()
        try {
            val stored = store.importUri(Uri.fromFile(source), "Foto.png", "image/png")
            assertTrue(stored.localPath.matches(Regex("[0-9a-f-]{36}")))
            assertTrue(store.isAvailable(stored.localPath, stored.byteSize))
            assertTrue(store.verifyIntegrity(stored.localPath, stored.byteSize, stored.sha256))
            store.delete(stored.localPath)
            assertFalse(store.isAvailable(stored.localPath, stored.byteSize))
        } finally {
            source.delete()
        }
    }

    @Test
    fun captureImportPreservesOriginalPngBytesAndStoresSeparateThumbnail() = runBlocking {
        val source = createPng()
        try {
            val originalBytes = source.readBytes()
            val original = store.importUri(Uri.fromFile(source), "Entrada.png", "image/png")
            val thumbnail = store.createCaptureThumbnail(original)
            try {
                assertEquals("image/png", original.mimeType)
                assertArrayEquals(originalBytes, store.openVerified(original.localPath, original.byteSize, original.sha256).use { it.readBytes() })
                assertTrue(thumbnail.id != original.id)
                assertEquals("image/png", thumbnail.mimeType)
                assertTrue(store.verifyIntegrity(thumbnail.localPath, thumbnail.byteSize, thumbnail.sha256))
            } finally {
                store.delete(thumbnail.localPath)
                store.delete(original.localPath)
            }
        } finally {
            source.delete()
        }
    }

    @Test
    fun imageMimeDoesNotAcceptNonImageContent() = runBlocking {
        val source = File(context.cacheDir, "not-an-image-${System.nanoTime()}.png")
        source.writeText("contenido de texto")
        try {
            val rejected = runCatching { store.importUri(Uri.fromFile(source), "Foto.png", "image/png") }.isFailure
            assertTrue(rejected)
        } finally {
            source.delete()
        }
    }

    @Test
    fun sameSizeContentMutationFailsIntegrityVerification() = runBlocking {
        val source = createPng()
        try {
            val stored = store.importUri(Uri.fromFile(source), "Foto.png", "image/png")
            val destination = File(File(context.filesDir, "trip-attachments"), stored.localPath)
            val changed = destination.readBytes().also { it[it.lastIndex] = (it.last().toInt() xor 1).toByte() }
            FileOutputStream(destination).use { it.write(changed); it.fd.sync() }
            destination.setLastModified(System.currentTimeMillis() + 5_000)
            assertFalse(store.verifyIntegrity(stored.localPath, stored.byteSize, stored.sha256))
        } finally {
            source.delete()
        }
    }

    @Test
    fun receivedAttachmentIsPublishedOnlyAfterSizeHashAndContentVerification() = runBlocking {
        val source = createPng()
        val receivedId = "6089bf45-7c83-4d34-a976-3df01674ac36"
        val damagedId = "60c14b62-37d1-457f-8bf5-09cb2d61d192"
        try {
            val stored = store.importUri(Uri.fromFile(source), "Foto.png", "image/png")
            val bytes = source.readBytes()
            try {
                assertTrue(store.receiveVerified(receivedId, stored.byteSize, stored.mimeType, stored.sha256, ByteArrayInputStream(bytes)))
                assertTrue(store.verifyIntegrity(receivedId, stored.byteSize, stored.sha256))
                assertFalse(runCatching {
                    store.receiveVerified(damagedId, stored.byteSize, stored.mimeType, "0".repeat(64), ByteArrayInputStream(bytes))
                }.isSuccess)
                assertFalse(store.exists(damagedId))
            } finally {
                store.delete(stored.localPath)
                if (store.exists(receivedId)) store.delete(receivedId)
            }
        } finally {
            source.delete()
        }
    }

    private fun createPng(): File {
        val file = File(context.cacheDir, "attachment-${System.nanoTime()}.png")
        val bitmap = Bitmap.createBitmap(32, 24, Bitmap.Config.ARGB_8888)
        try { FileOutputStream(file).use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) } }
        finally { bitmap.recycle() }
        return file
    }

    private fun createJpeg(): File {
        val file = File(context.cacheDir, "cover-draft-${System.nanoTime()}.jpg")
        val bitmap = Bitmap.createBitmap(64, 32, Bitmap.Config.ARGB_8888)
        try { FileOutputStream(file).use { check(bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it)) } }
        finally { bitmap.recycle() }
        return file
    }
}
