package com.anshuman.tagstash.data.database

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class VideoPositionRecord(
    val filePath: String,
    val positionMs: Long,
    val lastModified: Long,
    val updatedAt: Long
)

/**
 * Persists video playback positions across rotations, player exits, and full app kills.
 * Mirrors recent rows in an in-memory map so lookups and writes during navigation/teardown
 * never block the main thread or lose state when a composable scope is cancelled.
 */
class VideoPositionDatabaseHelper(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    DATABASE_NAME,
    null,
    DATABASE_VERSION
) {

    private val lock = Any()
    private val cache = HashMap<String, VideoPositionRecord>()
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    companion object {
        const val DATABASE_NAME = "tagstash_video_positions.db"
        const val DATABASE_VERSION = 1

        const val TABLE_VIDEO_POSITIONS = "video_positions"
        const val COLUMN_FILE_PATH = "file_path"
        const val COLUMN_POSITION_MS = "position_ms"
        const val COLUMN_LAST_MODIFIED = "last_modified"
        const val COLUMN_UPDATED_AT = "updated_at"

        const val END_THRESHOLD_MS = 1000L
        const val MAX_ENTRIES = 200
        const val PERIODIC_SAVE_INTERVAL_MS = 2000L

        @Volatile
        private var instance: VideoPositionDatabaseHelper? = null

        fun getInstance(context: Context): VideoPositionDatabaseHelper {
            return instance ?: synchronized(this) {
                instance ?: VideoPositionDatabaseHelper(context.applicationContext).also { instance = it }
            }
        }

        fun shouldSavePosition(positionMs: Long, durationMs: Long): Boolean {
            if (positionMs <= 0L) return false
            if (durationMs <= 0L) return true
            return (durationMs - positionMs) > END_THRESHOLD_MS
        }
    }

    override fun onCreate(db: SQLiteDatabase) {
        val createTableQuery = """
            CREATE TABLE IF NOT EXISTS $TABLE_VIDEO_POSITIONS (
                $COLUMN_FILE_PATH TEXT PRIMARY KEY,
                $COLUMN_POSITION_MS INTEGER NOT NULL,
                $COLUMN_LAST_MODIFIED INTEGER NOT NULL,
                $COLUMN_UPDATED_AT INTEGER NOT NULL
            )
        """.trimIndent()
        db.execSQL(createTableQuery)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE_VIDEO_POSITIONS")
        onCreate(db)
    }

    suspend fun getPosition(file: File): Long = withContext(Dispatchers.IO) {
        getPositionBlocking(file)
    }

    internal fun getPositionBlocking(file: File): Long {
        val path = file.absolutePath
        val currentLastModified = file.lastModified()

        val cached = synchronized(lock) { cache[path] }
        if (cached != null) {
            return if (cached.lastModified == currentLastModified) {
                cached.positionMs
            } else {
                clearPositionBlocking(file)
                0L
            }
        }

        val db = readableDatabase
        db.query(
            TABLE_VIDEO_POSITIONS,
            arrayOf(COLUMN_POSITION_MS, COLUMN_LAST_MODIFIED, COLUMN_UPDATED_AT),
            "$COLUMN_FILE_PATH = ?",
            arrayOf(path),
            null,
            null,
            null
        ).use { cursor ->
            if (!cursor.moveToFirst()) return 0L
            val positionMs = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_POSITION_MS))
            val lastModified = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_LAST_MODIFIED))
            val updatedAt = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_UPDATED_AT))

            if (lastModified != currentLastModified) {
                clearPositionBlocking(file)
                return 0L
            }

            synchronized(lock) {
                cache[path] = VideoPositionRecord(path, positionMs, lastModified, updatedAt)
            }
            return positionMs
        }
    }

    fun savePositionAsync(
        file: File,
        positionMs: Long,
        durationMs: Long,
        nowMs: Long = System.currentTimeMillis()
    ) {
        if (!shouldSavePosition(positionMs, durationMs)) {
            clearPositionAsync(file)
            return
        }
        val record = VideoPositionRecord(
            filePath = file.absolutePath,
            positionMs = positionMs,
            lastModified = file.lastModified(),
            updatedAt = nowMs
        )
        synchronized(lock) { cache[record.filePath] = record }
        ioScope.launch { upsertRecordBlocking(record) }
    }

    internal fun savePositionBlocking(
        file: File,
        positionMs: Long,
        durationMs: Long,
        nowMs: Long = System.currentTimeMillis()
    ) {
        if (!shouldSavePosition(positionMs, durationMs)) {
            clearPositionBlocking(file)
            return
        }
        val record = VideoPositionRecord(
            filePath = file.absolutePath,
            positionMs = positionMs,
            lastModified = file.lastModified(),
            updatedAt = nowMs
        )
        synchronized(lock) { cache[record.filePath] = record }
        upsertRecordBlocking(record)
    }

    fun clearPositionAsync(file: File) {
        val path = file.absolutePath
        synchronized(lock) { cache.remove(path) }
        ioScope.launch { deleteRowBlocking(path) }
    }

    internal fun clearPositionBlocking(file: File) {
        val path = file.absolutePath
        synchronized(lock) { cache.remove(path) }
        deleteRowBlocking(path)
    }

    fun onFileRenamedAsync(oldFile: File, newFile: File) {
        val oldPath = oldFile.absolutePath
        val existing = synchronized(lock) { cache.remove(oldPath) }
        ioScope.launch {
            migrateRenameBlocking(oldPath, newFile, existing)
        }
    }

    internal fun onFileRenamedBlocking(oldFile: File, newFile: File) {
        val oldPath = oldFile.absolutePath
        val existing = synchronized(lock) { cache.remove(oldPath) }
        migrateRenameBlocking(oldPath, newFile, existing)
    }

    private fun migrateRenameBlocking(oldPath: String, newFile: File, cached: VideoPositionRecord?) {
        val positionMs = cached?.positionMs ?: queryRawPosition(oldPath)
        deleteRowBlocking(oldPath)
        if (positionMs != null && positionMs > 0L) {
            val migrated = VideoPositionRecord(
                filePath = newFile.absolutePath,
                positionMs = positionMs,
                lastModified = newFile.lastModified(),
                updatedAt = System.currentTimeMillis()
            )
            synchronized(lock) { cache[migrated.filePath] = migrated }
            upsertRecordBlocking(migrated)
        }
    }

    private fun queryRawPosition(path: String): Long? {
        readableDatabase.query(
            TABLE_VIDEO_POSITIONS,
            arrayOf(COLUMN_POSITION_MS),
            "$COLUMN_FILE_PATH = ?",
            arrayOf(path),
            null,
            null,
            null
        ).use { cursor ->
            return if (cursor.moveToFirst()) cursor.getLong(0) else null
        }
    }

    private fun upsertRecordBlocking(record: VideoPositionRecord) {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COLUMN_FILE_PATH, record.filePath)
            put(COLUMN_POSITION_MS, record.positionMs)
            put(COLUMN_LAST_MODIFIED, record.lastModified)
            put(COLUMN_UPDATED_AT, record.updatedAt)
        }
        db.insertWithOnConflict(TABLE_VIDEO_POSITIONS, null, values, SQLiteDatabase.CONFLICT_REPLACE)
        pruneOldEntriesBlocking(db)
    }

    private fun deleteRowBlocking(path: String) {
        writableDatabase.delete(TABLE_VIDEO_POSITIONS, "$COLUMN_FILE_PATH = ?", arrayOf(path))
    }

    private fun pruneOldEntriesBlocking(db: SQLiteDatabase) {
        val pathsToRemove = mutableListOf<String>()
        db.rawQuery(
            """
            SELECT $COLUMN_FILE_PATH FROM $TABLE_VIDEO_POSITIONS
            ORDER BY $COLUMN_UPDATED_AT DESC
            LIMIT -1 OFFSET $MAX_ENTRIES
            """.trimIndent(),
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                pathsToRemove.add(cursor.getString(0))
            }
        }
        if (pathsToRemove.isNotEmpty()) {
            synchronized(lock) {
                pathsToRemove.forEach { cache.remove(it) }
            }
            pathsToRemove.forEach { path ->
                db.delete(TABLE_VIDEO_POSITIONS, "$COLUMN_FILE_PATH = ?", arrayOf(path))
            }
        }
    }

    internal fun clearMemoryCacheForTesting() {
        synchronized(lock) { cache.clear() }
    }
}
