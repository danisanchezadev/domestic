package com.majyd.casa.sync

import com.majyd.casa.sync.transport.SocketAttachmentFileTransport
import java.io.InputStream
import javax.inject.Inject
import javax.inject.Singleton

enum class AttachmentSyncState { NEGOTIATED, UNSUPPORTED_OR_OFFLINE, FAILED }

data class AttachmentSyncResult(val state: AttachmentSyncState, val received: Int = 0, val sent: Int = 0)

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
        householdId: String,
    ): AttachmentSyncResult = try {
        val result = transport.exchange(
            host = host,
            port = operationPort + SocketAttachmentFileTransport.PORT_OFFSET,
            authToken = token,
            localDeviceId = localDeviceId,
            householdId = householdId,
            requestedIds = data.missingFileIds(householdId),
            openFile = data::openSource,
            receiveFile = { manifest, input -> data.receive(householdId, manifest, input) },
        )
        AttachmentSyncResult(AttachmentSyncState.NEGOTIATED, result.received, result.sent)
    } catch (cancelled: kotlinx.coroutines.CancellationException) {
        throw cancelled
    } catch (error: java.net.ConnectException) {
        AttachmentSyncResult(AttachmentSyncState.UNSUPPORTED_OR_OFFLINE)
    } catch (error: java.net.SocketTimeoutException) {
        AttachmentSyncResult(AttachmentSyncState.UNSUPPORTED_OR_OFFLINE)
    } catch (error: Exception) {
        AttachmentSyncResult(AttachmentSyncState.FAILED)
    }

    suspend fun acceptOnce(
        operationPort: Int,
        token: String,
        localDeviceId: String,
        householdId: suspend () -> String,
        authorizedAuthToken: suspend (String) -> String?,
        isAuthorized: suspend (String, String) -> Boolean,
    ): Int = transport.acceptOnce(
        port = operationPort + SocketAttachmentFileTransport.PORT_OFFSET,
        authToken = token,
        localDeviceId = localDeviceId,
        householdId = householdId,
        authorizedAuthToken = authorizedAuthToken,
        isAuthorized = isAuthorized,
        missingIds = data::missingFileIds,
        openFile = data::openSource,
        receiveFile = { manifest, input -> data.receive(manifest.householdId, manifest, input) },
    )
}
