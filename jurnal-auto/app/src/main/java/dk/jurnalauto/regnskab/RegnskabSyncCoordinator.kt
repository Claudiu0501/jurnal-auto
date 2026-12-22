package dk.jurnalauto.regnskab

import android.content.Context
import dk.jurnalauto.JurnalAutoApp
import dk.jurnalauto.domain.RegnskabPayloadBuilder
import dk.jurnalauto.domain.RegnskabTripSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

data class RegnskabActionResult(
    val success: Boolean,
    val message: String,
)

object RegnskabSyncCoordinator {
    suspend fun testConnection(context: Context): RegnskabActionResult = withContext(Dispatchers.IO) {
        val app = context.applicationContext as JurnalAutoApp
        val settings = app.container.settingsStore.settings.first()
        val result = RegnskabClient().testConnection(settings.regnskabUrl, settings.regnskabToken)
        result.fold(
            onSuccess = { status ->
                val km = formatKm(status.currentMonthKm)
                RegnskabActionResult(
                    true,
                    "Conectat la ${status.companyName.ifBlank { "Grok Regnskab" }} · Luna curentă: $km km",
                )
            },
            onFailure = { error ->
                RegnskabActionResult(false, error.message ?: "Conexiunea a eșuat")
            },
        )
    }

    suspend fun syncNow(context: Context, manual: Boolean = false): RegnskabActionResult = withContext(Dispatchers.IO) {
        val app = context.applicationContext as JurnalAutoApp
        val store = app.container.settingsStore
        val settings = store.settings.first()
        if (settings.regnskabToken.isBlank()) {
            return@withContext RegnskabActionResult(false, "Lipsește cheia de sync Grok Regnskab")
        }
        if (!manual && !settings.regnskabAutoSync) {
            return@withContext RegnskabActionResult(true, "Sincronizarea automată este oprită")
        }
        val trips = app.container.tripRepository.getAll().map { trip ->
            RegnskabTripSource(
                id = trip.id,
                startedAtMs = trip.startedAtMs,
                startAddress = trip.startAddress,
                endAddress = trip.endAddress,
                startPlaceName = trip.startPlaceName,
                endPlaceName = trip.endPlaceName,
                distanceMeters = trip.distanceMeters,
                classification = trip.classification,
                purpose = trip.purpose,
                vehicle = trip.vehicle,
                notes = trip.notes,
            )
        }
        val pending = store.pendingDeletes.first()
        val request = RegnskabPayloadBuilder.build(
            trips = trips,
            pendingDeletes = pending,
            defaultPlate = settings.plateNumber.ifBlank { settings.defaultVehicle },
        )
        val body = RegnskabPayloadBuilder.encode(request)
        val result = RegnskabClient().sync(settings.regnskabUrl, settings.regnskabToken, body)
        result.fold(
            onSuccess = { response ->
                store.removePendingDeletes(request.deletedExternalIds.toSet())
                val synced = response.inserted + response.updated
                val km = formatKm(response.currentMonthKm)
                val message = "$synced curse sincronizate · $km km luna aceasta"
                store.update {
                    it.copy(
                        regnskabLastSyncAtMs = System.currentTimeMillis(),
                        regnskabLastSyncMessage = message,
                        regnskabLastSyncError = "",
                        regnskabLastMonthKm = response.currentMonthKm,
                    )
                }
                RegnskabActionResult(true, message)
            },
            onFailure = { error ->
                val message = error.message ?: "Sincronizarea a eșuat"
                store.update { it.copy(regnskabLastSyncError = message) }
                RegnskabActionResult(false, message)
            },
        )
    }

    private fun formatKm(km: Double): String = "%.1f".format(km).replace('.', ',')
}
