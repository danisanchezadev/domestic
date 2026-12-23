package com.majyd.casa.sync

import com.majyd.casa.data.repository.SettingsRepository
import com.majyd.casa.data.repository.ShoppingRepository
import com.majyd.casa.data.local.dao.AuthorizedDeviceDao
import com.majyd.casa.data.local.entities.AuthorizedDeviceEntity
import com.majyd.casa.sync.transport.LocalWifiTransport
import com.majyd.casa.sync.transport.NsdDeviceDiscovery
import com.majyd.casa.sync.transport.NearbyDevice
import com.majyd.casa.sync.transport.TransportPhase
import com.majyd.casa.sync.transport.WifiNetworkPolicy
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.FlowPreview

@Singleton
@OptIn(FlowPreview::class)
class SyncCoordinator @Inject constructor(
    private val deviceManager: DeviceManager,
    private val discovery: NsdDeviceDiscovery,
    private val transport: LocalWifiTransport,
    private val syncSession: SyncSession,
    private val settingsRepository: SettingsRepository,
    private val shoppingRepository: ShoppingRepository,
    private val authorizedDeviceDao: AuthorizedDeviceDao,
    private val wifiNetworkPolicy: WifiNetworkPolicy,
    private val changeNotifier: SyncChangeNotifier,
    private val attachmentFileSync: TripAttachmentFileSync,
) {
    private val mutex = Mutex()
    private var job: Job? = null
    private val _nearbyDevices = MutableStateFlow<List<NearbyDevice>>(emptyList())
    val nearbyDevices = _nearbyDevices.asStateFlow()

    fun start(scope: CoroutineScope) {
        if (job?.isActive == true) return
        job = scope.launch {
            val device = deviceManager.ensureDevice()
            shoppingRepository.ensureCatalogSyncOperations()
            attachmentFileSync.ensureMetadataOperations(device.householdId)
            launch {
                changeNotifier.changes
                    .debounce(AUTO_SYNC_DEBOUNCE_MS)
                    .collect {
                        synchronizeAutomatically()
                    }
            }
            val now = System.currentTimeMillis()
            authorizedDeviceDao.upsert(
                authorizedDeviceDao.get(device.deviceId)?.copy(
                    householdId = device.householdId,
                    displayName = device.displayName,
                    lastSeenAt = now,
                    revoked = false,
                ) ?: AuthorizedDeviceEntity(device.deviceId, device.householdId, device.displayName, now)
            )
            settingsRepository.getPairingCode()
            launch {
                combine(
                    deviceManager.observeDevice().filterNotNull(),
                    settingsRepository.preferences,
                ) { current, preferences -> current to preferences.domesticWifiSsid }
                    .distinctUntilChangedBy { (current, ssid) -> Triple(current.householdId, current.deviceId, ssid) }
                    .collect { (current, ssid) ->
                        if (wifiNetworkPolicy.isAllowed(ssid)) {
                            discovery.advertise(current.displayName, current.deviceId, PORT, current.householdId)
                        } else {
                            discovery.stopAdvertising()
                        }
                    }
            }
            launch {
                while (currentCoroutineContext().isActive) {
                    try {
                        transport.acceptOnce(
                            port = PORT,
                            authToken = settingsRepository.getSyncAuthToken(),
                            localDeviceId = device.deviceId,
                            operationHandler = { operation ->
                                operation.householdId == deviceManager.ensureDevice().householdId &&
                                    syncSession.applyIncoming(operation)
                            },
                            operationProvider = {
                                val current = deviceManager.ensureDevice()
                                // Send the complete local history so a newly paired device can bootstrap
                                // data already acknowledged by an earlier synchronization.
                                SyncDependencyOrder.sort(syncSession.all(current.householdId))
                            },
                            authorization = { remoteDeviceId ->
                                val current = deviceManager.ensureDevice()
                                val network = settingsRepository.preferences.first().domesticWifiSsid
                                if (!wifiNetworkPolicy.isAllowed(network)) {
                                    false
                                } else {
                                    val now = System.currentTimeMillis()
                                    authorizedDeviceDao.upsert(
                                        authorizedDeviceDao.get(current.deviceId)?.copy(
                                            householdId = current.householdId,
                                            displayName = current.displayName,
                                            lastSeenAt = now,
                                            revoked = false,
                                        ) ?: AuthorizedDeviceEntity(current.deviceId, current.householdId, current.displayName, now)
                                    )
                                    val existing = authorizedDeviceDao.get(remoteDeviceId)
                                    AuthorizedDevicePolicy.canAccept(
                                        existing = existing,
                                        householdId = current.householdId,
                                        activeDeviceCount = authorizedDeviceDao.activeForHousehold(current.householdId).size,
                                        maxDevices = MAX_DEVICES,
                                    )
                                }
                            },
                            onAuthorized = { remoteDeviceId ->
                                val current = deviceManager.ensureDevice()
                                val existing = authorizedDeviceDao.get(remoteDeviceId)
                                val now = System.currentTimeMillis()
                                authorizedDeviceDao.upsert(
                                    existing?.copy(
                                        householdId = current.householdId,
                                        displayName = existing.displayName.ifBlank { remoteDeviceId },
                                        lastSeenAt = now,
                                        revoked = false,
                                    ) ?: AuthorizedDeviceEntity(
                                        deviceId = remoteDeviceId,
                                        householdId = current.householdId,
                                        displayName = remoteDeviceId,
                                        lastSeenAt = now,
                                        revoked = false,
                                    )
                                )
                            },
                            onAuthorizedWithAlias = { remoteDeviceId, remoteAlias ->
                                if (remoteAlias.isNotBlank()) {
                                    val current = deviceManager.ensureDevice()
                                    authorizedDeviceDao.get(remoteDeviceId)?.let { existing ->
                                        authorizedDeviceDao.upsert(existing.copy(displayName = remoteAlias, lastSeenAt = System.currentTimeMillis()))
                                    } ?: authorizedDeviceDao.upsert(
                                        AuthorizedDeviceEntity(remoteDeviceId, current.householdId, remoteAlias, System.currentTimeMillis())
                                    )
                                }
                            },
                            pairingCode = { settingsRepository.getPairingCode() },
                            pairingCodeValid = { settingsRepository.isPairingCodeUsable() },
                            onPairingFailure = { settingsRepository.recordPairingFailure() },
                            authorizedAuthToken = { settingsRepository.getSyncAuthToken() },
                            onPaired = { _, token ->
                                settingsRepository.setSyncAuthToken(token)
                                settingsRepository.resetPairingAttempts()
                            },
                        )
                    } catch (error: CancellationException) {
                        throw error
                    } catch (_: Exception) {
                        // The listener is long-lived; a broken peer must not stop it.
                    }
                    delay(RETRY_DELAY_MS)
                }
            }
            launch {
                while (currentCoroutineContext().isActive) {
                    try {
                        attachmentFileSync.acceptOnce(
                            operationPort = PORT,
                            localDeviceId = device.deviceId,
                            householdId = { deviceManager.ensureDevice().householdId },
                            authorizedAuthToken = { remoteId ->
                                val current = deviceManager.ensureDevice()
                                authorizedDeviceDao.get(remoteId)
                                    ?.takeIf { !it.revoked && it.householdId == current.householdId }
                                    ?.let { settingsRepository.getSyncAuthToken() }
                            },
                            isAuthorized = { remoteId, remoteHouseholdId ->
                                val current = deviceManager.ensureDevice()
                                val allowedWifi = settingsRepository.preferences.first().domesticWifiSsid
                                val peer = authorizedDeviceDao.get(remoteId)
                                remoteHouseholdId == current.householdId && wifiNetworkPolicy.isAllowed(allowedWifi) &&
                                    peer != null && !peer.revoked && peer.householdId == current.householdId
                            },
                        )
                    } catch (error: CancellationException) {
                        throw error
                    } catch (_: Exception) {
                        // The file endpoint is optional; the ordinary operation listener remains independent.
                    }
                    delay(RETRY_DELAY_MS)
                }
            }
            while (currentCoroutineContext().isActive) {
                try {
                    discovery.discover().collectLatest { devices ->
                        val current = deviceManager.ensureDevice()
                        val visiblePeers = devices.filter {
                            it.host.isNotBlank() &&
                                it.deviceId != current.deviceId
                        }
                        _nearbyDevices.value = visiblePeers
                        val peers = visiblePeers.filter {
                            it.householdId == current.householdId &&
                                wifiNetworkPolicy.isAllowed(settingsRepository.preferences.first().domesticWifiSsid) &&
                                it.host.isNotBlank() &&
                                it.deviceId != current.deviceId
                        }
                        peers.forEach { peer ->
                            mutex.withLock {
                                try {
                                    val syncResult = syncSession.synchronize(
                                        peer.host,
                                        peer.port,
                                        current.householdId,
                                        settingsRepository.getSyncAuthToken(),
                                    )
                                    val fileResult = attachmentFileSync.synchronize(
                                        peer.host, peer.port, settingsRepository.getSyncAuthToken(), current.deviceId,
                                        peer.deviceId.orEmpty(), current.householdId,
                                    )
                                    syncResult.copy(attachmentSync = fileResult)
                                    val peerId = peer.deviceId ?: peer.serviceName
                                    authorizedDeviceDao.upsert(
                                        authorizedDeviceDao.get(peerId)?.copy(
                                            lastSeenAt = System.currentTimeMillis(),
                                            displayName = peer.serviceName,
                                        ) ?: AuthorizedDeviceEntity(peerId, current.householdId, peer.serviceName, System.currentTimeMillis())
                                    )
                                } catch (error: CancellationException) {
                                    throw error
                                } catch (_: Exception) {
                                    // Discovery remains active when one peer is unavailable.
                                }
                            }
                        }
                    }
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    delay(RETRY_DELAY_MS)
                }
            }
        }
    }

    fun syncNow(scope: CoroutineScope) {
        scope.launch {
            runCatching { synchronizeManually() }
        }
    }

    suspend fun synchronizeManually(preferredDevice: NearbyDevice? = null, onProgress: (SyncProgress) -> Unit = {}): SyncAttemptResult {
        val startedAt = System.currentTimeMillis()
        val current = deviceManager.ensureDevice()
        shoppingRepository.ensureCatalogSyncOperations()
        if (!wifiNetworkPolicy.isAllowed(settingsRepository.preferences.first().domesticWifiSsid)) {
            throw SyncFailureException(SyncError.NetworkUnavailable)
        }
        return mutex.withLock {
            onProgress(SyncProgress(SyncPhase.DISCOVERING))
            val peer = try {
                preferredDevice ?: withTimeout(DISCOVERY_TIMEOUT_MS) {
                    nearbyDevices.filter { it.isNotEmpty() }.first().first { it.householdId == current.householdId }
                }
            } catch (error: kotlinx.coroutines.TimeoutCancellationException) {
                throw SyncFailureException(SyncError.DeviceNotFound, error)
            } catch (error: Exception) {
                throw SyncFailureException(SyncError.DiscoveryFailed, error)
            }
            onProgress(SyncProgress(SyncPhase.CONNECTING, remoteDevice = peer.serviceName))
            val result = try {
                val ordinary = syncSession.synchronize(
                    peer.host,
                    peer.port,
                    current.householdId,
                    settingsRepository.getSyncAuthToken(),
                    manual = true,
                ) { progress -> onProgress(progress.copy(remoteDevice = peer.serviceName)) }
                val attachments = attachmentFileSync.synchronize(
                    peer.host, peer.port, settingsRepository.getSyncAuthToken(), current.deviceId,
                    peer.deviceId.orEmpty(), current.householdId,
                )
                ordinary.copy(attachmentSync = attachments)
            } catch (error: SyncFailureException) {
                throw error
            } catch (error: java.net.SocketTimeoutException) {
                throw SyncFailureException(SyncError.ReadTimeout, error)
            } catch (error: java.net.ConnectException) {
                throw SyncFailureException(SyncError.ConnectionTimeout, error)
            } catch (error: java.security.GeneralSecurityException) {
                throw SyncFailureException(SyncError.InvalidCredentials, error)
            } catch (error: SecurityException) {
                throw SyncFailureException(SyncError.UnauthorizedDevice, error)
            } catch (error: java.io.IOException) {
                throw SyncFailureException(SyncError.TransportInterrupted, error)
            } catch (error: IllegalArgumentException) {
                throw SyncFailureException(SyncError.ProtocolError, error)
            } catch (error: Exception) {
                throw SyncFailureException(SyncError.Unknown, error)
            }
            val finishedAt = System.currentTimeMillis()
            SyncAttemptResult(result, peer.serviceName, startedAt, finishedAt)
        }
    }

    suspend fun pairDevice(peer: NearbyDevice, pairingCode: String, onProgress: (SyncProgress) -> Unit = {}): SyncResult {
        val code = pairingCode.trim()
        require(code.length == 6 && code.all(Char::isDigit)) { "Código de vinculación incorrecto" }
        if (!wifiNetworkPolicy.isAllowed(settingsRepository.preferences.first().domesticWifiSsid)) {
            throw SyncFailureException(SyncError.NetworkUnavailable)
        }
        return mutex.withLock {
            val current = deviceManager.ensureDevice()
            require(peer.isRemoteFrom(current.deviceId)) { "El dispositivo encontrado no es un peer valido" }
            onProgress(SyncProgress(SyncPhase.CONNECTING, remoteDevice = peer.serviceName))
            var receivedToken: String? = null
            val incoming = transport.exchange(
                peer.host,
                peer.port,
                code,
                emptyList(),
                current.deviceId,
                current.displayName,
                pairing = true,
                onPairingToken = { receivedToken = it },
            ) { phase ->
                onProgress(SyncProgress(phase.toSyncPhaseForPairing(), remoteDevice = peer.serviceName))
            }
            val householdId = peer.householdId ?: incoming.firstOrNull()?.householdId
                ?: throw SyncFailureException(SyncError.HouseholdMismatch)
            onProgress(SyncProgress(SyncPhase.SYNCHRONIZING, remoteDevice = peer.serviceName, received = incoming.size))
            deviceManager.joinHousehold(householdId)
            settingsRepository.setPairingCode(code)
            settingsRepository.setSyncAuthToken(receivedToken ?: throw SyncFailureException(SyncError.InvalidCredentials))
            val now = System.currentTimeMillis()
            authorizedDeviceDao.upsert(
                authorizedDeviceDao.get(current.deviceId)?.copy(householdId = householdId, displayName = current.displayName, lastSeenAt = now, revoked = false)
                    ?: AuthorizedDeviceEntity(current.deviceId, householdId, current.displayName, now),
            )
            val remoteId = peer.deviceId ?: peer.serviceName
            authorizedDeviceDao.upsert(
                authorizedDeviceDao.get(remoteId)?.copy(householdId = householdId, displayName = peer.serviceName, lastSeenAt = now, revoked = false)
                    ?: AuthorizedDeviceEntity(remoteId, householdId, peer.serviceName, now),
            )
            SyncDependencyOrder.sort(incoming.filterNot { it.applied }).forEach { operation ->
                if (!syncSession.applyIncoming(operation)) throw SyncFailureException(SyncError.DatabaseApplyError)
            }
            val attachmentSync = attachmentFileSync.synchronize(
                peer.host, peer.port, settingsRepository.getSyncAuthToken(), current.deviceId,
                remoteId, householdId,
            )
            SyncResult(0, 0, incoming.count { !it.applied }, incoming.count { !it.applied }, attachmentSync)
        }
    }

    suspend fun synchronizeAutomatically(): Boolean {
        return try {
            val current = deviceManager.ensureDevice()
            if (!wifiNetworkPolicy.isAllowed(settingsRepository.preferences.first().domesticWifiSsid)) return false
            val peer = withTimeout(DISCOVERY_TIMEOUT_MS) {
                nearbyDevices.filter { it.isNotEmpty() }.first().first()
            }
            mutex.withLock {
                syncSession.synchronize(
                    peer.host,
                    peer.port,
                    current.householdId,
                    settingsRepository.getSyncAuthToken(),
                )
                attachmentFileSync.synchronize(
                    peer.host, peer.port, settingsRepository.getSyncAuthToken(), current.deviceId,
                    peer.deviceId.orEmpty(), current.householdId,
                )
            }
            true
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            false
        }
    }

    private fun TransportPhase.toSyncPhaseForPairing(): SyncPhase = when (this) {
        TransportPhase.CONNECTING -> SyncPhase.CONNECTING
        TransportPhase.AUTHENTICATING -> SyncPhase.AUTHENTICATING
        TransportPhase.SYNCHRONIZING -> SyncPhase.SYNCHRONIZING
    }

    companion object {
        const val PORT = 45678
        private const val MAX_DEVICES = 2
        private const val RETRY_DELAY_MS = 1_000L
        private const val AUTO_SYNC_DEBOUNCE_MS = 250L
        private const val DISCOVERY_TIMEOUT_MS = 10_000L
    }
}
