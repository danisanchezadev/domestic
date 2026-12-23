package com.majyd.casa.sync

import com.majyd.casa.sync.transport.SocketAttachmentFileTransport
import java.io.InputStream
import javax.inject.Inject
import javax.inject.Singleton

enum class AttachmentSyncState { COMPLETE, PARTIAL, UNSUPPORTED, OFFLINE, INTERRUPTED, AUTHENTICATION_FAILED, INTEGRITY_FAILED, FAILED }

data class AttachmentSyncResult(
    val state: AttachmentSyncState,
    val received: Int = 0,
    val sent: Int = 0,
    val unavailable: Int = 0,
    val rejected: Int = 0,
)

@Singleton
class TripAttachmentFileSync @Inject constructor(
    private val transport: SocketAttachmentFileTransport,
    private val data: TripAttachmentSyncData,
) {
    suspend fun ensureMetadataOperations(householdId: String) = data.ensureLegacyMetadataOperations(householdId)

    suspend fun synchronize(
        host: String,
        operationPort: Int,
        token: String,
        localDeviceId: String,
        remoteDeviceId: String,
        householdId: String,
    ): AttachmentSyncResult = try {
        val result = transport.exchange(
            host = host,
            port = operationPort + SocketAttachmentFileTransport.PORT_OFFSET,
            authToken = token,
            localDeviceId = localDeviceId,
            remoteDeviceId = remoteDeviceId,
            householdId = householdId,
            requestedIds = data.missingFileIds(householdId),
            openFile = data::openSource,
            receiveFile = { manifest, input -> data.receive(householdId, manifest, input) },
        )
        AttachmentSyncResult(
            state = if (result.unavailable + result.rejected > 0) AttachmentSyncState.PARTIAL else AttachmentSyncState.COMPLETE,
            received = result.received,
            sent = result.sent,
            unavailable = result.unavailable,
            rejected = result.rejected,
        )
    } catch (cancelled: kotlinx.coroutines.CancellationException) {
        throw cancelled
    } catch (error: com.majyd.casa.sync.transport.AttachmentTransportUnsupportedException) {
        AttachmentSyncResult(AttachmentSyncState.UNSUPPORTED)
    } catch (error: java.net.ConnectException) {
        AttachmentSyncResult(AttachmentSyncState.OFFLINE)
    } catch (error: java.net.SocketTimeoutException) {
        AttachmentSyncResult(AttachmentSyncState.INTERRUPTED)
    } catch (error: javax.crypto.AEADBadTagException) {
        AttachmentSyncResult(AttachmentSyncState.INTEGRITY_FAILED)
    } catch (error: SecurityException) {
        AttachmentSyncResult(AttachmentSyncState.AUTHENTICATION_FAILED)
    } catch (error: Exception) {
        AttachmentSyncResult(AttachmentSyncState.FAILED)
    }

    suspend fun acceptOnce(
        operationPort: Int,
        localDeviceId: String,
        householdId: suspend () -> String,
        authorizedAuthToken: suspend (String) -> String?,
        isAuthorized: suspend (String, String) -> Boolean,
    ): Int = transport.acceptOnce(
        port = operationPort + SocketAttachmentFileTransport.PORT_OFFSET,
        localDeviceId = localDeviceId,
        householdId = householdId,
        authorizedAuthToken = authorizedAuthToken,
        isAuthorized = isAuthorized,
        missingIds = data::missingFileIds,
        openFile = data::openSource,
        receiveFile = { manifest, input -> data.receive(manifest.householdId, manifest, input) },
    )
}
