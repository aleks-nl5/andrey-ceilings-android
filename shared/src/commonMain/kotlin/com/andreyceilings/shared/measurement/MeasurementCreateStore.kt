package com.andreyceilings.shared.measurement

import com.andreyceilings.shared.db.MeasurementRepository
import com.andreyceilings.shared.db.ProjectRepository
import com.andreyceilings.shared.db.PrototypeDatabase
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

sealed interface MeasurementCreateParent {
    data object Loading : MeasurementCreateParent
    data object Missing : MeasurementCreateParent
    data object Unavailable : MeasurementCreateParent
    data class Active(val title: String) : MeasurementCreateParent
}

class MeasurementCreateParentMissing : IllegalStateException("Об'єкт не знайдено або його видалено. Замір не збережено.")
class MeasurementCreateAlreadySaved : IllegalStateException("Цю чернетку вже збережено з іншими даними. Поверніться до об'єкта й відкрийте збережений замір.")

/** Only this boundary writes. Parent check and returning-ID insert share one transaction. */
class MeasurementCreateStore(private val database: PrototypeDatabase, private val nowMillis: () -> Long) {
    private val projects = ProjectRepository(database)
    private val measurements = MeasurementRepository(database)

    fun observeParent(projectId: Long): Flow<MeasurementCreateParent> = projects.observeById(projectId)
        .map { row -> if (row == null) MeasurementCreateParent.Missing
            else MeasurementCreateParent.Active(row.address.ifBlank { row.title }) }
        .onStart<MeasurementCreateParent> { emit(MeasurementCreateParent.Loading) }
        .catch { emit(MeasurementCreateParent.Unavailable) }
        .flowOn(Dispatchers.Default)

    fun create(draft: MeasurementCreateDraft): Long = createAt(draft, nowMillis())

    internal fun createAt(draft: MeasurementCreateDraft, timestamp: Long): Long {
        val validation = validateMeasurementCreate(draft)
        require(validation.canSave) { validation.nameError ?: validation.fieldErrors.values.firstOrNull() ?: validation.geometryError ?: "Некоректна форма." }
        val geometry = requireNotNull(validation.geometry)
        val drawing = MeasurementGeometryCodec.write(geometry)
        return database.transactionWithResult {
            if (projects.find(draft.projectId) == null) throw MeasurementCreateParentMissing()
            // A configuration/process restore can race a committed write. Reuse this
            // draft's UUID, never create a second row or overwrite the first one.
            measurements.findByUuid(draft.recordUuid)?.let { existing ->
                if (existing.deletedAt != null || existing.projectId != draft.projectId ||
                    existing.name != draft.name.trim() || existing.notes != draft.notes.trim() ||
                    existing.drawingJson != drawing) throw MeasurementCreateAlreadySaved()
                return@transactionWithResult existing.id
            }
            val lengthMm = geometry.vertices.maxOf { it.xMm } - geometry.vertices.minOf { it.xMm }
            val widthMm = geometry.vertices.maxOf { it.yMm } - geometry.vertices.minOf { it.yMm }
            measurements.createReturningId(draft.projectId, draft.name.trim(), geometry.shapeType,
                lengthMm / 1000.0, widthMm / 1000.0, geometry.areaSquareMeters, geometry.perimeterMeters,
                drawing, draft.notes.trim(), timestamp, recordUuid = draft.recordUuid)
        }
    }
}
