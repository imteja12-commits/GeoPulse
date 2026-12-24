package dev.geopulse.app.data.repository

import dev.geopulse.app.data.db.DiagnosticLogDao
import dev.geopulse.app.data.db.DiagnosticLogEntity
import dev.geopulse.app.data.db.toDomain
import dev.geopulse.app.data.network.SecretRedactor
import dev.geopulse.app.domain.model.DiagnosticEntry
import dev.geopulse.app.domain.model.DiagnosticLevel
import dev.geopulse.app.domain.repository.DiagnosticsRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Singleton
class DefaultDiagnosticsRepository @Inject constructor(
    private val diagnosticLogDao: DiagnosticLogDao,
) : DiagnosticsRepository {

    override val entries: Flow<List<DiagnosticEntry>> =
        diagnosticLogDao.observeAll().map { rows ->
            rows.map { it.toDomain() }
        }

    override suspend fun log(level: DiagnosticLevel, source: String, message: String) {
        diagnosticLogDao.insert(
            DiagnosticLogEntity(
                level = level.name,
                source = source,
                message = SecretRedactor.redact(message),
                timestampMillis = System.currentTimeMillis(),
            ),
        )
    }

    override suspend fun clearLogs() {
        diagnosticLogDao.clearAll()
    }
}
