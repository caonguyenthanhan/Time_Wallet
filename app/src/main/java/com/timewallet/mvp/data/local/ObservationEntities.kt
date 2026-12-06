package com.timewallet.mvp.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import com.timewallet.mvp.domain.observation.AppCategoryRule
import com.timewallet.mvp.domain.observation.ClassificationSource
import com.timewallet.mvp.domain.observation.ObservationSyncStatus
import com.timewallet.mvp.domain.observation.ObservationSyncWindow
import com.timewallet.mvp.domain.observation.ObservedAppSession
import com.timewallet.mvp.domain.observation.ObservedGroup
import com.timewallet.mvp.domain.observation.ObservedScreenSession
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "observed_app_sessions",
    indices = [
        Index(value = ["dateLocal"]),
        Index(value = ["startedAtMs"])
    ]
)
data class ObservedAppSessionEntity(
    @PrimaryKey val id: String,
    val packageName: String,
    val appLabel: String,
    val dateLocal: String,
    val startedAtMs: Long,
    val endedAtMs: Long,
    val durationSeconds: Long,
    val screenSessionId: String?
) {
    fun toDomain(): ObservedAppSession = ObservedAppSession(
        id = id,
        packageName = packageName,
        appLabel = appLabel,
        dateLocal = dateLocal,
        startedAtMs = startedAtMs,
        endedAtMs = endedAtMs,
        durationSeconds = durationSeconds,
        screenSessionId = screenSessionId
    )

    companion object {
        fun fromDomain(s: ObservedAppSession): ObservedAppSessionEntity = ObservedAppSessionEntity(
            id = s.id,
            packageName = s.packageName,
            appLabel = s.appLabel,
            dateLocal = s.dateLocal,
            startedAtMs = s.startedAtMs,
            endedAtMs = s.endedAtMs,
            durationSeconds = s.durationSeconds,
            screenSessionId = s.screenSessionId
        )
    }
}

@Entity(
    tableName = "observed_screen_sessions",
    indices = [
        Index(value = ["dateLocal"]),
        Index(value = ["startedAtMs"])
    ]
)
data class ObservedScreenSessionEntity(
    @PrimaryKey val id: String,
    val dateLocal: String,
    val startedAtMs: Long,
    val endedAtMs: Long,
    val durationSeconds: Long,
    val unlocked: Boolean
) {
    fun toDomain(): ObservedScreenSession = ObservedScreenSession(
        id = id,
        dateLocal = dateLocal,
        startedAtMs = startedAtMs,
        endedAtMs = endedAtMs,
        durationSeconds = durationSeconds,
        unlocked = unlocked
    )

    companion object {
        fun fromDomain(s: ObservedScreenSession): ObservedScreenSessionEntity = ObservedScreenSessionEntity(
            id = s.id,
            dateLocal = s.dateLocal,
            startedAtMs = s.startedAtMs,
            endedAtMs = s.endedAtMs,
            durationSeconds = s.durationSeconds,
            unlocked = s.unlocked
        )
    }
}

@Entity(tableName = "app_category_rules")
data class AppCategoryRuleEntity(
    @PrimaryKey val packageName: String,
    val appLabel: String,
    val groupKey: String,
    val source: String,
    val androidCategory: Int,
    val updatedAtMs: Long
) {
    fun toDomain(): AppCategoryRule = AppCategoryRule(
        packageName = packageName,
        appLabel = appLabel,
        group = ObservedGroup.fromStorageKey(groupKey),
        source = ClassificationSource.fromStorageKey(source),
        androidCategory = androidCategory,
        updatedAtMs = updatedAtMs
    )

    companion object {
        fun fromDomain(r: AppCategoryRule): AppCategoryRuleEntity = AppCategoryRuleEntity(
            packageName = r.packageName,
            appLabel = r.appLabel,
            groupKey = r.group.storageKey,
            source = r.source.storageKey,
            androidCategory = r.androidCategory,
            updatedAtMs = r.updatedAtMs
        )
    }
}

@Entity(
    tableName = "observation_sync_windows",
    indices = [Index(value = ["windowEndMs"])]
)
data class ObservationSyncWindowEntity(
    @PrimaryKey val id: String,
    val windowStartMs: Long,
    val windowEndMs: Long,
    val status: String,
    val eventCount: Int,
    val syncedAtMs: Long,
    val note: String
) {
    fun toDomain(): ObservationSyncWindow = ObservationSyncWindow(
        id = id,
        windowStartMs = windowStartMs,
        windowEndMs = windowEndMs,
        status = ObservationSyncStatus.fromStorageKey(status),
        eventCount = eventCount,
        syncedAtMs = syncedAtMs,
        note = note
    )

    companion object {
        fun fromDomain(w: ObservationSyncWindow): ObservationSyncWindowEntity = ObservationSyncWindowEntity(
            id = w.id,
            windowStartMs = w.windowStartMs,
            windowEndMs = w.windowEndMs,
            status = w.status.storageKey,
            eventCount = w.eventCount,
            syncedAtMs = w.syncedAtMs,
            note = w.note
        )
    }
}

@Dao
interface ObservationDao {
    @Query("SELECT * FROM observed_app_sessions WHERE dateLocal >= :minDateLocal ORDER BY startedAtMs ASC")
    fun observeAppSessionsSince(minDateLocal: String): Flow<List<ObservedAppSessionEntity>>

    @Query("SELECT * FROM observed_screen_sessions WHERE dateLocal >= :minDateLocal ORDER BY startedAtMs ASC")
    fun observeScreenSessionsSince(minDateLocal: String): Flow<List<ObservedScreenSessionEntity>>

    @Query("SELECT * FROM app_category_rules ORDER BY appLabel ASC")
    fun observeAllRules(): Flow<List<AppCategoryRuleEntity>>

    @Query("SELECT * FROM observation_sync_windows ORDER BY windowEndMs DESC LIMIT 30")
    fun observeRecentSyncWindows(): Flow<List<ObservationSyncWindowEntity>>

    @Query("SELECT * FROM app_category_rules")
    suspend fun getAllRulesSnapshot(): List<AppCategoryRuleEntity>

    @Query("SELECT * FROM observation_sync_windows WHERE status = 'OK' ORDER BY windowEndMs DESC LIMIT 1")
    suspend fun getLastOkSyncWindow(): ObservationSyncWindowEntity?

    @Query("SELECT * FROM observation_sync_windows ORDER BY syncedAtMs DESC LIMIT 1")
    suspend fun getLatestSyncWindow(): ObservationSyncWindowEntity?

    @Query("SELECT COUNT(DISTINCT dateLocal) FROM observed_app_sessions")
    suspend fun countDistinctObservedDays(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAppSessions(items: List<ObservedAppSessionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertScreenSessions(items: List<ObservedScreenSessionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRule(rule: AppCategoryRuleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRules(rules: List<AppCategoryRuleEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSyncWindow(window: ObservationSyncWindowEntity)

    @Query("SELECT MIN(startedAtMs) FROM observed_app_sessions WHERE startedAtMs < :boundaryMs AND endedAtMs > :boundaryMs")
    suspend fun getMinCrossingAppStartMs(boundaryMs: Long): Long?

    @Query("SELECT MIN(startedAtMs) FROM observed_screen_sessions WHERE startedAtMs < :boundaryMs AND endedAtMs > :boundaryMs")
    suspend fun getMinCrossingScreenStartMs(boundaryMs: Long): Long?

    @Query("DELETE FROM observed_app_sessions WHERE endedAtMs > :startMs AND startedAtMs <= :endMs")
    suspend fun deleteAppSessionsOverlappingRange(startMs: Long, endMs: Long)

    @Query("DELETE FROM observed_screen_sessions WHERE endedAtMs > :startMs AND startedAtMs <= :endMs")
    suspend fun deleteScreenSessionsOverlappingRange(startMs: Long, endMs: Long)

    @Transaction
    suspend fun replaceWindowSlices(
        startMs: Long,
        endMs: Long,
        appSessions: List<ObservedAppSessionEntity>,
        screenSessions: List<ObservedScreenSessionEntity>
    ) {
        deleteAppSessionsOverlappingRange(startMs, endMs)
        deleteScreenSessionsOverlappingRange(startMs, endMs)
        if (appSessions.isNotEmpty()) upsertAppSessions(appSessions)
        if (screenSessions.isNotEmpty()) upsertScreenSessions(screenSessions)
    }

    @Query("DELETE FROM observed_app_sessions WHERE dateLocal < :cutoffDateLocal")
    suspend fun pruneAppSessionsBefore(cutoffDateLocal: String)

    @Query("DELETE FROM observed_screen_sessions WHERE dateLocal < :cutoffDateLocal")
    suspend fun pruneScreenSessionsBefore(cutoffDateLocal: String)

    @Query("DELETE FROM observation_sync_windows WHERE syncedAtMs < :cutoffEpochMs")
    suspend fun pruneSyncWindowsBefore(cutoffEpochMs: Long)

    @Query("DELETE FROM observed_app_sessions")
    suspend fun clearAppSessions()

    @Query("DELETE FROM observed_screen_sessions")
    suspend fun clearScreenSessions()

    @Query("DELETE FROM observation_sync_windows")
    suspend fun clearSyncWindows()

    @Transaction
    suspend fun clearAllObservedHistory() {
        clearAppSessions()
        clearScreenSessions()
        clearSyncWindows()
    }
}
