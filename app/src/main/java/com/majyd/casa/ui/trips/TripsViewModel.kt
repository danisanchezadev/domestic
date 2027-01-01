package com.majyd.casa.ui.trips

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.majyd.casa.data.model.HouseholdState
import com.majyd.casa.data.model.TripActivityItem
import com.majyd.casa.data.model.TripInProgressPresentationSettings
import com.majyd.casa.data.model.TripActivityRules
import com.majyd.casa.data.model.TripItem
import com.majyd.casa.data.model.TripLuggageItem
import com.majyd.casa.data.model.TripPackingCatalog
import com.majyd.casa.data.model.TripPreparationItem
import com.majyd.casa.data.model.TripPreparationSaveResult
import com.majyd.casa.data.model.TripLuggageSaveResult
import com.majyd.casa.data.model.TripPreparationRules
import com.majyd.casa.data.model.TripCatalogDecisionItem
import com.majyd.casa.data.model.TripServiceItem
import com.majyd.casa.data.model.TripServiceSaveResult
import com.majyd.casa.data.model.TripServiceDocumentItem
import com.majyd.casa.data.model.TripActivitySaveResult
import com.majyd.casa.data.model.TripAdditionalExpenseItem
import com.majyd.casa.data.model.TripAdditionalExpenseSaveResult
import com.majyd.casa.data.model.TripInformationItem
import com.majyd.casa.data.model.TripInformationSaveResult
import com.majyd.casa.data.repository.HouseholdRepository
import com.majyd.casa.data.repository.TripRepository
import com.majyd.casa.data.repository.SettingsRepository
import com.majyd.casa.data.model.AppPreferences
import com.majyd.casa.data.model.EconomyCategory
import com.majyd.casa.data.model.EconomyMovement
import com.majyd.casa.data.repository.EconomyRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex

@HiltViewModel
class TripsViewModel @Inject constructor(
    private val repository: TripRepository,
    householdRepository: HouseholdRepository,
    private val settingsRepository: SettingsRepository,
    private val economyRepository: EconomyRepository,
) : ViewModel(), TripCoverImageSource {
    enum class TripsLoadState { LOADING, LOADED, FAILED }
    private val _tripsLoadState = MutableStateFlow(TripsLoadState.LOADING)
    val tripsLoadState: StateFlow<TripsLoadState> = _tripsLoadState
    val trips: StateFlow<List<TripItem>> = repository.observeTrips()
        .onEach { _tripsLoadState.value = TripsLoadState.LOADED }
        .recoverObservation()
        .onCompletion { cause ->
            if (cause == null && _tripsLoadState.value == TripsLoadState.LOADING) {
                _tripsLoadState.value = TripsLoadState.FAILED
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val household: StateFlow<HouseholdState> = householdRepository.observeState()
        .recoverObservation()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HouseholdState())
    private val _operationError = MutableStateFlow<String?>(null)
    val operationError: StateFlow<String?> = _operationError
    private val _savingCost = MutableStateFlow(false)
    val savingCost: StateFlow<Boolean> = _savingCost
    private val _savingTrip = MutableStateFlow(false)
    val savingTrip: StateFlow<Boolean> = _savingTrip
    private val saveTripMutex = Mutex()
    private val _savingPreparation = MutableStateFlow(false)
    val savingPreparation: StateFlow<Boolean> = _savingPreparation
    private val savePreparationMutex = Mutex()
    private val saveLuggageMutex = Mutex()
    private val saveActivityMutex = Mutex()
    private val informationMutex = Mutex()
    private val _savingInformation = MutableStateFlow(false)
    val savingInformation: StateFlow<Boolean> = _savingInformation
    private val costOperationMutex = Mutex()
    private val _savingActivity = MutableStateFlow(false)
    val savingActivity: StateFlow<Boolean> = _savingActivity

    fun preparation(id: String): Flow<List<TripPreparationItem>> = repository.observePreparation(id).recoverObservation()
    fun luggage(id: String): Flow<List<TripLuggageItem>> = repository.observeLuggage(id).recoverObservation()
    fun activities(id: String): Flow<List<TripActivityItem>> = repository.observeActivities(id).recoverObservation()
    fun catalogDecisions(id: String): Flow<List<TripCatalogDecisionItem>> = repository.observeCatalogDecisions(id).recoverObservation()
    fun services(id: String): Flow<List<TripServiceItem>> = repository.observeServices(id).recoverObservation()
    fun information(id: String): Flow<List<TripInformationItem>> = repository.observeInformation(id).recoverObservation()
    fun additionalExpenses(id: String): Flow<List<TripAdditionalExpenseItem>> = repository.observeAdditionalExpenses(id).recoverObservation()
    fun travelMovements(id: String): Flow<List<EconomyMovement>> = economyRepository.observeTravelMovements(id).recoverObservation()
    fun economyCategories(): Flow<List<EconomyCategory>> = economyRepository.observeCategories().recoverObservation()
    fun unlinkedEconomyMovements(): Flow<List<EconomyMovement>> = economyRepository.observeUnlinkedTravelCandidates().recoverObservation()

    fun saveTravelMovement(
        id: String?, tripId: String, serviceId: String?, amountCents: Long, categoryId: String?,
        dateEpochDay: Long, concept: String, originalAmountMinor: Long, originalCurrencyCode: String,
        legacyTripExpenseId: String? = null, reconcileLegacyPaidMinor: Long? = null, onSaved: () -> Unit = {},
    ) = costOperation {
        if (economyRepository.saveTravelMovement(id, tripId, serviceId, amountCents, categoryId, dateEpochDay, concept, originalAmountMinor, originalCurrencyCode, legacyTripExpenseId, reconcileLegacyPaidMinor) == null) {
            fail("No se pudo guardar el movimiento. Revisa el importe, la categoría y que el viaje y el servicio sigan disponibles.")
        }
        onSaved()
    }

    fun saveTripExpense(
        existing: EconomyMovement?,
        tripId: String,
        amountCents: Long,
        dateEpochDay: Long,
        concept: String,
        onSaved: () -> Unit,
    ) = costOperation {
        if (amountCents <= 0L || concept.isBlank() ||
            !com.majyd.casa.data.model.TripDateRules.isValidEpochDay(dateEpochDay) ||
            dateEpochDay > java.time.LocalDate.now().toEpochDay()
        ) fail("Revisa el concepto, el importe y la fecha del gasto.")

        val saved = if (existing == null) {
            economyRepository.saveTravelMovement(
                id = null,
                tripId = tripId,
                serviceId = null,
                amountCents = amountCents,
                categoryId = null,
                dateEpochDay = dateEpochDay,
                concept = concept,
                originalAmountMinor = amountCents,
                originalCurrencyCode = "EUR",
            )
        } else {
            val originalCurrency = existing.tripOriginalCurrencyCode ?: "EUR"
            economyRepository.saveMovement(
                id = existing.id,
                type = com.majyd.casa.data.model.EconomyMovementType.EXPENSE,
                amountCents = amountCents,
                categoryId = existing.categoryId,
                dateEpochDay = dateEpochDay,
                origin = com.majyd.casa.data.model.EconomyMovementOrigin.EXTRAORDINARY,
                refundOfMovementId = existing.refundOfMovementId,
                concept = concept,
                travelOriginalAmountMinor = if (originalCurrency == "EUR") amountCents else existing.tripOriginalAmountMinor,
                travelOriginalCurrencyCode = originalCurrency,
            )
        }
        if (saved == null) fail("No se pudo guardar el gasto. Comprueba si el movimiento tiene devoluciones activas o datos históricos que requieran revisión.")
        onSaved()
    }

    fun linkExistingTravelMovement(
        movementId: String, tripId: String, serviceId: String?, effectiveDateEpochDay: Long?,
        originalAmountMinor: Long, originalCurrencyCode: String, legacyTripExpenseId: String? = null,
        reconcileLegacyPaidMinor: Long? = null, confirmOrdinaryReclassification: Boolean = false, onSaved: () -> Unit = {},
    ) = costOperation {
        if (economyRepository.linkExistingTravelMovement(movementId, tripId, serviceId, effectiveDateEpochDay, originalAmountMinor, originalCurrencyCode, legacyTripExpenseId, reconcileLegacyPaidMinor, confirmOrdinaryReclassification) == null) {
            fail("No se pudo vincular el movimiento. Comprueba su hogar, fecha, servicio y que no esté asociado a otro viaje.")
        }
        onSaved()
    }

    fun deleteTravelMovement(movement: EconomyMovement, onDeleted: () -> Unit = {}) = costOperation {
        if (economyRepository.deleteMovement(movement.id) == null) fail("No se pudo eliminar el gasto. Comprueba si tiene devoluciones activas.")
        onDeleted()
    }
    fun saveAdditionalExpense(item: TripAdditionalExpenseItem, tripId: String, concept: String, amountMinor: Long, currencyCode: String, dateEpochDay: Long, notes: String, onSaved: () -> Unit) = costOperation {
        when (repository.saveAdditionalExpense(item.id, tripId, concept, amountMinor, currencyCode, dateEpochDay, notes, item.version)) {
            TripAdditionalExpenseSaveResult.SAVED -> onSaved()
            TripAdditionalExpenseSaveResult.INVALID -> fail("Revisa el concepto, el importe, la moneda y la fecha.")
            TripAdditionalExpenseSaveResult.STALE -> fail("El gasto cambió o se eliminó en otro dispositivo. Recarga sus datos antes de guardar.")
        }
    }
    fun deleteAdditionalExpense(id: String) = operation { if (!repository.deleteAdditionalExpense(id)) fail("No se pudo eliminar el gasto adicional.") }

    fun saveInformation(existing: TripInformationItem?, tripId: String, name: String, information: String, onSaved: () -> Unit) = viewModelScope.launch {
        if (!informationMutex.tryLock()) return@launch
        _savingInformation.value = true
        try {
            when (repository.saveInformation(existing, tripId, name, information)) {
                TripInformationSaveResult.SAVED -> onSaved()
                TripInformationSaveResult.INVALID -> fail("Escribe un nombre y una información para guardar la entrada.")
                TripInformationSaveResult.STALE -> fail("La entrada cambió o el viaje ya no está disponible. Vuelve a abrirla antes de guardar.")
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: OperationRejectedException) {
            // The validation message has already been published.
        } catch (error: Exception) {
            _operationError.value = error.message?.takeIf { it.isNotBlank() } ?: "No se pudo guardar la información."
        } finally {
            _savingInformation.value = false
            informationMutex.unlock()
        }
    }

    fun deleteInformation(item: TripInformationItem, onDeleted: () -> Unit) = operation {
        when (repository.deleteInformation(item)) {
            TripInformationSaveResult.SAVED -> onDeleted()
            TripInformationSaveResult.INVALID -> fail("No se pudo eliminar la entrada.")
            TripInformationSaveResult.STALE -> fail("La entrada cambió o ya no existe. Actualiza la pantalla antes de eliminarla.")
        }
    }

    fun reorderInformation(tripId: String, items: List<TripInformationItem>, onComplete: (Boolean) -> Unit = {}) = viewModelScope.launch {
        var saved = false
        try {
            saved = repository.reorderInformation(tripId, items)
            if (!saved) _operationError.value = "La lista cambió en otro dispositivo. Se ha actualizado; vuelve a ordenar las entradas."
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            _operationError.value = error.message?.takeIf { it.isNotBlank() } ?: "No se pudo guardar el nuevo orden."
        } finally {
            onComplete(saved)
        }
    }
    fun serviceDocuments(serviceId: String): Flow<List<TripServiceDocumentItem>> = repository.observeServiceDocuments(serviceId).recoverObservation()
    fun addServiceDocument(serviceId: String, uri: Uri, displayName: String, mimeType: String, onAdded: () -> Unit) = operation {
        if (repository.addServiceDocument(serviceId, uri, displayName, mimeType) == null) fail("No se pudo asociar el documento al servicio activo.")
        onAdded()
    }
    fun deleteServiceDocument(id: String) = operation { if (!repository.deleteServiceDocument(id)) fail("No se pudo quitar el documento.") }
    override fun localAttachmentUri(id: String): Uri? = repository.localAttachmentUri(id)
    override suspend fun verifyLocalAttachment(id: String): Boolean = repository.verifyLocalAttachment(id)
    suspend fun persistTripCoverDraft(bytes: ByteArray): String = repository.persistTripCoverDraft(bytes)
    override fun localTripCoverDraftUri(id: String): Uri? = repository.localTripCoverDraftUri(id)
    fun localActivityPhotoUri(id: String): Uri? = repository.localAttachmentUri(id)
    suspend fun importActivityPhoto(bytes: ByteArray): String = repository.importActivityPhoto(bytes)
    suspend fun importActivityPhotoDraft(id: String): String = repository.importActivityPhotoDraft(id)
    fun discardActivityPhoto(id: String) {
        viewModelScope.launch { runCatching { repository.discardActivityPhoto(id) } }
    }
    override fun retainTripCoverDraft(id: String) = repository.retainTripCoverDraft(id)
    suspend fun discardTripCoverDraftNow(id: String) = repository.discardTripCoverDraft(id)
    fun discardTripCoverDraft(id: String) {
        viewModelScope.launch { runCatching { repository.discardTripCoverDraft(id) } }
    }
    suspend fun importTripCoverDraft(id: String): String = repository.importTripCoverDraft(id)
    fun openServiceDocument(document: TripServiceDocumentItem, onVerified: (Uri) -> Unit) = operation {
        when (val result = repository.openServiceDocument(document.id)) {
            is TripRepository.ServiceDocumentOpenResult.Ready -> onVerified(result.uri)
            is TripRepository.ServiceDocumentOpenResult.Failed -> fail(
                when (result.reason) {
                    TripRepository.ServiceDocumentOpenResult.Reason.NOT_FOUND -> "El documento ya no está asociado a un servicio activo."
                    TripRepository.ServiceDocumentOpenResult.Reason.NOT_AUTHORIZED -> "No tienes acceso a este documento en el hogar actual."
                    TripRepository.ServiceDocumentOpenResult.Reason.MISSING -> "El archivo ya no está disponible en este dispositivo. Puedes adjuntarlo de nuevo."
                    TripRepository.ServiceDocumentOpenResult.Reason.DAMAGED -> "El archivo está dañado y no se puede abrir. Puedes adjuntarlo de nuevo."
                    TripRepository.ServiceDocumentOpenResult.Reason.INVALID_REFERENCE -> "La referencia local del archivo no es válida."
                    TripRepository.ServiceDocumentOpenResult.Reason.READ_ERROR -> "No se pudo leer el archivo local. Inténtalo de nuevo."
                },
            )
        }
    }
    fun saveService(existing: TripServiceItem?, draft: TripServiceItem, onSaved: () -> Unit, onStale: () -> Unit) = operation {
        when (repository.saveService(existing, draft)) {
            TripServiceSaveResult.SAVED -> onSaved()
            TripServiceSaveResult.STALE -> { onStale(); fail("El servicio cambió en otro dispositivo. Recarga sus datos antes de guardar.") }
            TripServiceSaveResult.INVALID -> fail("Revisa el título, las fechas, los importes y las relaciones del servicio.")
        }
    }
    fun deleteService(id: String) = operation { if (!repository.deleteService(id)) fail("No se pudo eliminar el servicio.") }

    fun clearOperationError() { _operationError.value = null }

    fun updateTripDashboard(block: (AppPreferences) -> AppPreferences) = viewModelScope.launch {
        try {
            settingsRepository.update { current ->
                block(current).let { updated -> updated.copy(tripDashboard = updated.tripDashboard.normalized()) }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            _operationError.value = error.message?.takeIf { it.isNotBlank() } ?: "No se pudieron guardar los ajustes de viajes."
        }
    }

    fun updateTripInProgressPresentation(option: String) = viewModelScope.launch {
        try {
            settingsRepository.update { current ->
                val presentation = if (option == "reset") TripInProgressPresentationSettings()
                    else current.tripInProgressPresentation.toggled(option)
                current.copy(tripInProgressPresentation = presentation)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            _operationError.value = error.message?.takeIf { it.isNotBlank() }
                ?: "No se pudieron guardar los ajustes de presentación del viaje."
        }
    }

    fun saveTrip(id: String?, expectedVersion: Long?, name: String, destination: String, startDate: Long?, endDate: Long?, participants: Set<String>, notes: String, selectedCoverId: String?, pendingCoverDraftId: String?, cropScale: Float, cropOffsetX: Float, cropOffsetY: Float, onSaved: () -> Unit, onStale: (TripItem) -> Unit) = viewModelScope.launch {
        if (!saveTripMutex.tryLock()) return@launch
        _savingTrip.value = true
        var importedCoverId: String? = null
        var committed = false
        try {
            importedCoverId = pendingCoverDraftId?.let { repository.importTripCoverDraft(it) }
            val result = repository.saveTripWithCover(id, expectedVersion, name, destination, startDate, endDate, participants, notes, importedCoverId ?: selectedCoverId, cropScale, cropOffsetX, cropOffsetY)
            if (result != null) {
                committed = true
                onSaved()
                pendingCoverDraftId?.let { runCatching { repository.discardTripCoverDraft(it) } }
            }
            else {
                val latest = id?.let { repository.getTripForEdit(it) }
                if (latest != null && latest.version != expectedVersion) {
                    onStale(latest)
                    fail("El viaje cambió en otro dispositivo. Puedes recargar los datos conservando el borrador de fotografía.")
                }
                fail("No se pudo guardar el viaje. El borrador de fotografía se conserva; revisa los datos e inténtalo de nuevo.")
            }
        } catch (cancelled: CancellationException) {
            if (!committed) withContext(kotlinx.coroutines.NonCancellable) {
                importedCoverId?.let { runCatching { repository.discardTripCover(it) } }
            }
            throw cancelled
        } catch (_: OperationRejectedException) {
            // The operation already published a user-facing validation message.
        } catch (error: Exception) {
            _operationError.value = error.message?.takeIf { it.isNotBlank() } ?: "No se pudo guardar el viaje."
        } finally {
            if (!committed) importedCoverId?.let { runCatching { repository.discardTripCover(it) } }
            _savingTrip.value = false
            if (saveTripMutex.isLocked) saveTripMutex.unlock()
        }
    }
    fun deleteTrip(id: String) = operation { repository.deleteTrip(id) }
    fun addPreparation(tripId: String, name: String, category: String, catalogId: String? = null) = operation {
        if (repository.savePreparation(null, tripId = tripId, name = name, category = category, catalogId = catalogId) != TripPreparationSaveResult.SAVED) fail("No se pudo añadir el preparativo.")
    }
    fun addPreparationIfMissing(tripId: String, existing: List<TripPreparationItem>, name: String, category: String, catalogId: String? = null) { if (catalogId == null && TripPreparationRules.canAdd(existing, name) || catalogId != null && TripPreparationRules.canAddCatalog(existing, catalogId)) addPreparation(tripId, name, category, catalogId) }
    fun addLuggage(tripId: String, name: String, quantity: Int, sourceKey: String? = null, category: String = "Otros") = operation {
        when (repository.saveLuggage(null, tripId, name, quantity, sourceKey = sourceKey, category = category)) {
            TripLuggageSaveResult.SAVED, TripLuggageSaveResult.ALREADY_EXISTS -> Unit
            TripLuggageSaveResult.INVALID -> fail("Revisa el nombre, la categoría y la cantidad del artículo.")
            TripLuggageSaveResult.STALE -> fail("El equipaje cambió en otro dispositivo. Actualiza la lista antes de continuar.")
        }
    }
    fun saveLuggage(item: TripLuggageItem?, tripId: String, name: String, quantity: Int, category: String, onSaved: () -> Unit, onStale: () -> Unit) = viewModelScope.launch {
        if (!saveLuggageMutex.tryLock()) return@launch
        try {
            when (repository.saveLuggage(item?.id, tripId, name, quantity, item?.prepared ?: false, item?.sourceKey, category, item?.version)) {
                TripLuggageSaveResult.SAVED -> onSaved()
                TripLuggageSaveResult.ALREADY_EXISTS -> fail("Ese elemento del catálogo ya está incluido.")
                TripLuggageSaveResult.INVALID -> fail("Revisa el nombre, la categoría y la cantidad del artículo.")
                TripLuggageSaveResult.STALE -> {
                    onStale()
                    fail("El artículo cambió o se eliminó en otro dispositivo. Tus datos siguen en pantalla; vuelve a cargarlo antes de guardar.")
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: OperationRejectedException) {
            // Preserve editor values after validation or stale-write errors.
        } catch (error: Exception) {
            _operationError.value = error.message?.takeIf { it.isNotBlank() } ?: "No se pudo guardar el artículo."
        } finally {
            saveLuggageMutex.unlock()
        }
    }
    fun addLuggageIfMissing(tripId: String, existing: List<TripLuggageItem>, name: String, sourceKey: String? = null, category: String = "Otros") {
        val preset = sourceKey?.let(TripPackingCatalog.entryBySourceKey::get)
        val exists = existing.any { current ->
            if (preset == null) current.name.trim().equals(name.trim(), ignoreCase = true)
            else TripPackingCatalog.matchesExistingItem(preset, current.name, current.sourceKey)
        }
        if (!exists) addLuggage(tripId, name, 1, sourceKey, category)
    }
    fun addActivity(tripId: String, dayIndex: Int, time: String, title: String, type: String, location: String, dateEpochDay: Long? = null, endTime: String = "", notes: String = "", durationMinutes: Int? = null, endsNextDay: Boolean = false, durationIsManual: Boolean = durationMinutes != null) = operation {
        val start = time.toMinutesOrNull()
        val end = endTime.toMinutesOrNull()
        val duration = if (durationIsManual) durationMinutes else TripActivityRules.calculatedDuration(start, end, endsNextDay)
        if (repository.saveActivity(null, tripId, dayIndex, start, title, type, location, dateEpochDay, end, duration, notes, endsNextDay = endsNextDay, durationIsManual = durationIsManual) != TripActivitySaveResult.SAVED) fail("No se pudo guardar la actividad. Revisa fecha, horarios y duración.")
    }
    fun editActivity(item: TripActivityItem, time: String, endTime: String, title: String, type: String, location: String, notes: String, dateEpochDay: Long? = item.dateEpochDay, dayIndex: Int = item.dayIndex, durationMinutes: Int? = null, endsNextDay: Boolean = item.endsNextDay, durationIsManual: Boolean = item.durationIsManual) = operation {
        val start = time.toMinutesOrNull()
        val end = endTime.toMinutesOrNull()
        val duration = if (durationIsManual) durationMinutes else TripActivityRules.calculatedDuration(start, end, endsNextDay)
        if (repository.saveActivity(item.id, item.tripId, dayIndex, start, title, type, location, dateEpochDay, end, duration, notes, item.version, endsNextDay, durationIsManual, item.photoAttachmentId, true, item.locationLatitude, item.locationLongitude) != TripActivitySaveResult.SAVED) fail("La actividad no se guardó porque cambió o sus datos no son válidos.")
    }
    fun saveActivity(existing: TripActivityItem?, tripId: String, dayIndex: Int, dateEpochDay: Long, time: String, endTime: String, title: String, type: String, location: String, notes: String, durationMinutes: Int?, endsNextDay: Boolean, durationIsManual: Boolean, photoAttachmentId: String?, locationLatitude: Double?, locationLongitude: Double?, photoDraftId: String? = null, linkedServiceId: String? = null, onSaved: () -> Unit, onStale: () -> Unit) = viewModelScope.launch {
        if (!saveActivityMutex.tryLock()) return@launch
        _savingActivity.value = true
        var importedPhotoId: String? = null
        var committed = false
        try {
            val start = time.toMinutesOrNull()
            val end = endTime.toMinutesOrNull()
            val duration = if (durationIsManual) durationMinutes else TripActivityRules.calculatedDuration(start, end, endsNextDay)
            val resolvedPhotoId = photoDraftId?.let { repository.importActivityPhotoDraft(it).also { id -> importedPhotoId = id } } ?: photoAttachmentId
            when (repository.saveActivity(existing?.id, tripId, dayIndex, start, title, type, location, dateEpochDay, end, duration, notes, existing?.version, endsNextDay, durationIsManual, resolvedPhotoId, true, locationLatitude, locationLongitude, linkedServiceId)) {
                TripActivitySaveResult.SAVED -> {
                    committed = true
                    photoDraftId?.let { id -> withContext(NonCancellable) { runCatching { repository.discardTripCoverDraft(id) } } }
                    onSaved()
                }
                TripActivitySaveResult.STALE -> { onStale(); fail("La actividad cambió o se eliminó en otro dispositivo. Tus datos siguen en pantalla; vuelve a cargarla antes de guardar.") }
                TripActivitySaveResult.INVALID -> fail("Revisa el nombre, fecha, horarios y duración de la actividad.")
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: OperationRejectedException) {
            // Keep the draft open after validation/conflict errors.
        } catch (error: Exception) {
            _operationError.value = error.message?.takeIf { it.isNotBlank() } ?: "No se pudo guardar la actividad."
        } finally {
            if (!committed) importedPhotoId?.let { id -> withContext(NonCancellable) { runCatching { repository.discardActivityPhoto(id) } } }
            _savingActivity.value = false
            saveActivityMutex.unlock()
        }
    }
    fun setActivityCompleted(item: TripActivityItem, completed: Boolean) = operation {
        if (!repository.setActivityCompleted(item.id, completed)) fail("No se pudo actualizar el estado de la actividad. Actualiza el itinerario e inténtalo de nuevo.")
    }
    fun togglePreparation(item: TripPreparationItem) = operation { repository.setPreparationCompleted(item.id, !item.completed) }
    fun deletePreparation(item: TripPreparationItem) = operation { repository.deletePreparation(item.id) }
    fun savePreparation(
        existing: TripPreparationItem?,
        tripId: String,
        name: String,
        category: String,
        dueDate: Long?,
        assignedPersonId: String?,
        notes: String,
        onSaved: () -> Unit,
        onStale: () -> Unit,
    ) = viewModelScope.launch {
        if (!savePreparationMutex.tryLock()) return@launch
        _savingPreparation.value = true
        try {
            val saved = repository.savePreparation(
                id = existing?.id,
                expectedVersion = existing?.version,
                expectedCatalogDecisionVersion = existing?.catalogDecisionVersion,
                tripId = tripId,
                name = name,
                category = category,
                completed = existing?.completed ?: false,
                catalogId = existing?.catalogId,
                dueDate = dueDate,
                assignedPersonId = assignedPersonId,
                notes = notes,
            )
            when (saved) {
                TripPreparationSaveResult.SAVED -> onSaved()
                TripPreparationSaveResult.STALE -> {
                    onStale()
                    fail("El preparativo cambió o se retiró desde otro dispositivo. Tus cambios siguen en pantalla; salir requerirá confirmar que quieres descartarlos.")
                }
                TripPreparationSaveResult.INVALID -> fail("No se pudo guardar. Revisa el nombre, la categoría, el viaje y la persona asignada.")
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: OperationRejectedException) {
            // Keep the form open so its current values can be retried.
        } catch (error: Exception) {
            _operationError.value = error.message?.takeIf { it.isNotBlank() } ?: "No se pudo guardar el preparativo."
        } finally {
            _savingPreparation.value = false
            if (savePreparationMutex.isLocked) savePreparationMutex.unlock()
        }
    }
    fun toggleLuggage(item: TripLuggageItem) = operation { repository.setLuggagePrepared(item.id, !item.prepared) }
    fun deleteLuggage(item: TripLuggageItem) = operation { repository.deleteLuggage(item.id) }
    fun setCatalogDecision(tripId: String, catalogId: String, state: String) = operation { if (!repository.setCatalogDecision(tripId, catalogId, state)) fail("No se pudo actualizar el preparativo.") }
    fun setCatalogDecisions(tripId: String, catalogIds: List<String>, state: String) = operation {
        if (!repository.setCatalogDecisions(tripId, catalogIds, state)) fail("No se pudo actualizar el grupo de comprobaciones.")
    }
    fun deleteActivity(item: TripActivityItem) = operation { if (!repository.deleteActivity(item.id, item.version)) fail("La actividad cambió o ya no existe; no se ha eliminado con datos obsoletos.") }

    private fun operation(block: suspend () -> Unit) = viewModelScope.launch {
        try {
            block()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: OperationRejectedException) {
            // The operation already published a user-facing validation message.
        } catch (error: Exception) {
            _operationError.value = error.message?.takeIf { it.isNotBlank() } ?: "No se pudo completar la operación."
        }
    }

    private fun costOperation(block: suspend () -> Unit) = viewModelScope.launch {
        if (!costOperationMutex.tryLock()) return@launch
        _savingCost.value = true
        try {
            block()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: OperationRejectedException) {
            // Validation errors are already exposed to the user.
        } catch (error: Exception) {
            _operationError.value = error.message?.takeIf { it.isNotBlank() } ?: "No se pudo guardar el coste del viaje."
        } finally {
            _savingCost.value = false
            costOperationMutex.unlock()
        }
    }

    private fun fail(message: String): Nothing {
        _operationError.value = message
        throw OperationRejectedException
    }

    private object OperationRejectedException : RuntimeException()

    private suspend fun observationFailed(error: Throwable) {
        if (error is CancellationException) throw error
        _operationError.value = "No se pudieron actualizar los datos de viajes."
    }

    private fun <T> kotlinx.coroutines.flow.Flow<T>.recoverObservation() =
        ObservationRecovery.run { recover(::observationFailed) }

    private fun String.toMinutesOrNull(): Int? = split(":").takeIf { it.size == 2 }?.let { (h, m) -> h.toIntOrNull()?.times(60)?.plus(m.toIntOrNull() ?: return@let null) }?.takeIf { it in 0..1439 }
}
