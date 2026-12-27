package com.example.data.local

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.withContext

data class ProjectEntity(
    val id: String,
    val ownerUid: String,
    val projectTitle: String,
    val platform: String,
    val inputLanguage: String,
    val outputLanguage: String,
    val aiEngine: String,
    val scriptText: String,
    val titlesJson: String,
    val favoriteTitleIndex: Int = -1,
    val descriptionText: String,
    val hashtagsJson: String,
    val keywordsJson: String,
    val thumbnailPath: String? = null,
    val thumbnailPrompt: String = "",
    val aspectRatio: String = "16:9",
    val driveFileId: String = "",
    val driveWebViewLink: String = "",
    val driveSyncedAtMillis: Long = 0L,
    val qualityScore: Int = 0,
    val qualityNote: String = "",
    val favorite: Boolean = false,
    val downloaded: Boolean = false,
    val versionNumber: Int = 1,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

data class ProjectVersionEntity(
    val versionId: Long = 0L,
    val projectId: String,
    val ownerUid: String,
    val versionNumber: Int,
    val changeSummary: String,
    val titlesJson: String,
    val descriptionText: String,
    val hashtagsJson: String,
    val keywordsJson: String,
    val thumbnailPath: String? = null,
    val createdAtMillis: Long = System.currentTimeMillis()
)

data class BrandKitEntity(
    val ownerUid: String,
    val brandName: String = "",
    val niche: String = "",
    val primaryHex: String = "#7C3AED",
    val accentHex: String = "#059669",
    val defaultPlatform: String = "YouTube Long",
    val defaultOutputLanguage: String = "English",
    val toneStyle: String = "Energetic, authentic, high-retention",
    val updatedAtMillis: Long = System.currentTimeMillis()
)

data class CustomChannelLink(
    val label: String = "",
    val url: String = ""
)

data class CreatorChannelEntity(
    val id: String,
    val ownerUid: String,
    val name: String,
    val youtubeUrl: String = "",
    val facebookUrl: String = "",
    val instagramUrl: String = "",
    val xUrl: String = "",
    val telegramUrl: String = "",
    val customLinksJson: String = "[]",
    val nicheKeywords: String = "",
    val commonHashtags: String = "",
    val defaultDescriptionSnippet: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    fun parseCustomLinks(): List<CustomChannelLink> {
        if (customLinksJson.isBlank()) return emptyList()
        return runCatching {
            val arr = org.json.JSONArray(customLinksJson)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val label = obj.optString("label").trim()
                    val url = obj.optString("url").trim()
                    if (url.isNotBlank() || label.isNotBlank()) {
                        add(CustomChannelLink(label = label, url = url))
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    companion object {
        fun encodeCustomLinks(links: List<CustomChannelLink>): String {
            val arr = org.json.JSONArray()
            for (link in links) {
                val url = link.url.trim()
                val label = link.label.trim()
                if (url.isBlank() && label.isBlank()) continue
                val obj = org.json.JSONObject()
                obj.put("label", label)
                obj.put("url", url)
                arr.put(obj)
            }
            return arr.toString()
        }
    }
}

data class ExtractionLogEntity(
    val id: Long = 0L,
    val ownerUid: String,
    val url: String,
    val platform: String,
    val errorCategory: String,
    val errorReason: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)

enum class ScriptNoteTag(
    val label: String,
    val colorHex: String
) {
    IDEA("Idea", "#10B981"),
    HOOK("Hook", "#F59E0B"),
    SCRIPT("Script", "#0EA5E9"),
    SHORTS("Shorts", "#EC4899"),
    SPONSOR("Sponsor", "#6366F1");

    companion object {
        fun fromLabel(label: String): ScriptNoteTag =
            entries.firstOrNull { it.label.equals(label.trim(), ignoreCase = true) } ?: SCRIPT
    }
}

data class ScriptNoteEntity(
    val id: String,
    val ownerUid: String,
    val title: String,
    val body: String,
    val tagLabel: String = ScriptNoteTag.SCRIPT.label,
    val colorHex: String = ScriptNoteTag.SCRIPT.colorHex,
    val pinned: Boolean = false,
    val archived: Boolean = false,
    val audioMemoPath: String = "",
    val audioDurationMs: Long = 0L,
    val wordCount: Int = 0,
    val charCount: Int = 0,
    val estimatedSeconds: Int = 0,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    companion object {
        fun computeMetrics(body: String): Triple<Int, Int, Int> {
            val trimmed = body.trim()
            if (trimmed.isEmpty()) return Triple(0, 0, 0)
            val words = trimmed.split(Regex("""\s+""")).count { it.isNotBlank() }
            val chars = body.length
            val estSec = ((words * 60) / 138).coerceAtLeast(if (words > 0) 1 else 0)
            return Triple(words, chars, estSec)
        }

        fun formatDurationLabel(seconds: Int): String {
            if (seconds <= 0) return "0s"
            val mins = seconds / 60
            val secs = seconds % 60
            return if (mins > 0) "${mins}m ${secs.toString().padStart(2, '0')}s" else "${secs}s"
        }
    }
}

interface ProjectDao {
    fun observeProjects(uid: String): Flow<List<ProjectEntity>>
    suspend fun getProjectsOnce(uid: String): List<ProjectEntity>
    suspend fun getById(id: String): ProjectEntity?
    suspend fun upsertProject(project: ProjectEntity)
    suspend fun setFavorite(id: String, favorite: Boolean, updatedAt: Long = System.currentTimeMillis())
    suspend fun markDownloaded(id: String, updatedAt: Long = System.currentTimeMillis())
    suspend fun updateDriveSyncInfo(id: String, driveFileId: String, driveWebViewLink: String, syncedAt: Long = System.currentTimeMillis())
    suspend fun deleteProjectById(id: String)
    suspend fun deleteAllForUser(uid: String)
    fun observeAllVersions(uid: String): Flow<List<ProjectVersionEntity>>
    suspend fun getVersionsForProject(projectId: String): List<ProjectVersionEntity>
    suspend fun insertVersion(version: ProjectVersionEntity)
    suspend fun deleteVersionsForProject(projectId: String)
}

interface BrandKitDao {
    fun observeBrandKit(uid: String): Flow<BrandKitEntity?>
    suspend fun upsertBrandKit(kit: BrandKitEntity)
}

interface CreatorChannelDao {
    fun observeChannels(uid: String): Flow<List<CreatorChannelEntity>>
    suspend fun getChannelsOnce(uid: String): List<CreatorChannelEntity>
    suspend fun upsertChannel(channel: CreatorChannelEntity)
    suspend fun deleteChannelById(id: String)
}

interface ExtractionLogDao {
    fun observeLogs(uid: String): Flow<List<ExtractionLogEntity>>
    suspend fun insertLog(log: ExtractionLogEntity)
    suspend fun deleteLogById(id: Long)
    suspend fun clearLogsForUser(uid: String)
}

interface ScriptNoteDao {
    fun observeNotes(uid: String): Flow<List<ScriptNoteEntity>>
    suspend fun getNotesOnce(uid: String): List<ScriptNoteEntity>
    suspend fun getById(id: String): ScriptNoteEntity?
    suspend fun upsertNote(note: ScriptNoteEntity)
    suspend fun togglePin(id: String, pinned: Boolean)
    suspend fun setArchived(id: String, archived: Boolean)
    suspend fun duplicateNote(id: String, newId: String): ScriptNoteEntity?
    suspend fun deleteNotePermanently(id: String)
}

class MinesafDatabase private constructor(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    DB_NAME,
    null,
    DB_VERSION
) {
    private val projectsChangeSignal = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private val versionsChangeSignal = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private val brandKitChangeSignal = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private val extractionLogsChangeSignal = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private val scriptNotesChangeSignal = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private val creatorChannelsChangeSignal = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    private val projectDaoImpl = SqliteProjectDao()
    private val brandKitDaoImpl = SqliteBrandKitDao()
    private val extractionLogDaoImpl = SqliteExtractionLogDao()
    private val scriptNoteDaoImpl = SqliteScriptNoteDao()
    private val creatorChannelDaoImpl = SqliteCreatorChannelDao()

    fun projectDao(): ProjectDao = projectDaoImpl
    fun brandKitDao(): BrandKitDao = brandKitDaoImpl
    fun extractionLogDao(): ExtractionLogDao = extractionLogDaoImpl
    fun scriptNoteDao(): ScriptNoteDao = scriptNoteDaoImpl
    fun creatorChannelDao(): CreatorChannelDao = creatorChannelDaoImpl

    override fun onCreate(db: SQLiteDatabase) {
        ensureAllTables(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        ensureAllTables(db)
        if (oldVersion < 2) {
            runCatching { db.execSQL("ALTER TABLE projects ADD COLUMN driveFileId TEXT NOT NULL DEFAULT ''") }
            runCatching { db.execSQL("ALTER TABLE projects ADD COLUMN driveWebViewLink TEXT NOT NULL DEFAULT ''") }
            runCatching { db.execSQL("ALTER TABLE projects ADD COLUMN driveSyncedAtMillis INTEGER NOT NULL DEFAULT 0") }
        }
    }

    override fun onDowngrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Safely ensure tables without throwing SQLiteException on downgrade
        ensureAllTables(db)
    }

    private fun ensureAllTables(db: SQLiteDatabase) {
        runCatching {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS projects (
                    id TEXT PRIMARY KEY NOT NULL,
                    ownerUid TEXT NOT NULL,
                    projectTitle TEXT NOT NULL,
                    platform TEXT NOT NULL,
                    inputLanguage TEXT NOT NULL,
                    outputLanguage TEXT NOT NULL,
                    aiEngine TEXT NOT NULL,
                    scriptText TEXT NOT NULL,
                    titlesJson TEXT NOT NULL,
                    favoriteTitleIndex INTEGER NOT NULL,
                    descriptionText TEXT NOT NULL,
                    hashtagsJson TEXT NOT NULL,
                    keywordsJson TEXT NOT NULL,
                    thumbnailPath TEXT,
                    thumbnailPrompt TEXT NOT NULL,
                    aspectRatio TEXT NOT NULL,
                    driveFileId TEXT NOT NULL DEFAULT '',
                    driveWebViewLink TEXT NOT NULL DEFAULT '',
                    driveSyncedAtMillis INTEGER NOT NULL DEFAULT 0,
                    qualityScore INTEGER NOT NULL,
                    qualityNote TEXT NOT NULL,
                    favorite INTEGER NOT NULL,
                    downloaded INTEGER NOT NULL,
                    versionNumber INTEGER NOT NULL,
                    createdAtMillis INTEGER NOT NULL,
                    updatedAtMillis INTEGER NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS project_versions (
                    versionId INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    projectId TEXT NOT NULL,
                    ownerUid TEXT NOT NULL,
                    versionNumber INTEGER NOT NULL,
                    changeSummary TEXT NOT NULL,
                    titlesJson TEXT NOT NULL,
                    descriptionText TEXT NOT NULL,
                    hashtagsJson TEXT NOT NULL,
                    keywordsJson TEXT NOT NULL,
                    thumbnailPath TEXT,
                    createdAtMillis INTEGER NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS brand_kit (
                    ownerUid TEXT PRIMARY KEY NOT NULL,
                    brandName TEXT NOT NULL,
                    niche TEXT NOT NULL,
                    primaryHex TEXT NOT NULL,
                    accentHex TEXT NOT NULL,
                    defaultPlatform TEXT NOT NULL,
                    defaultOutputLanguage TEXT NOT NULL,
                    toneStyle TEXT NOT NULL,
                    updatedAtMillis INTEGER NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS extraction_logs (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    ownerUid TEXT NOT NULL,
                    url TEXT NOT NULL,
                    platform TEXT NOT NULL,
                    errorCategory TEXT NOT NULL,
                    errorReason TEXT NOT NULL,
                    createdAtMillis INTEGER NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS script_notes (
                    id TEXT PRIMARY KEY NOT NULL,
                    ownerUid TEXT NOT NULL,
                    title TEXT NOT NULL,
                    body TEXT NOT NULL,
                    tagLabel TEXT NOT NULL,
                    colorHex TEXT NOT NULL,
                    pinned INTEGER NOT NULL DEFAULT 0,
                    archived INTEGER NOT NULL DEFAULT 0,
                    audioMemoPath TEXT NOT NULL DEFAULT '',
                    audioDurationMs INTEGER NOT NULL DEFAULT 0,
                    wordCount INTEGER NOT NULL DEFAULT 0,
                    charCount INTEGER NOT NULL DEFAULT 0,
                    estimatedSeconds INTEGER NOT NULL DEFAULT 0,
                    createdAtMillis INTEGER NOT NULL,
                    updatedAtMillis INTEGER NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS creator_channels (
                    id TEXT PRIMARY KEY NOT NULL,
                    ownerUid TEXT NOT NULL,
                    name TEXT NOT NULL,
                    youtubeUrl TEXT NOT NULL DEFAULT '',
                    facebookUrl TEXT NOT NULL DEFAULT '',
                    instagramUrl TEXT NOT NULL DEFAULT '',
                    xUrl TEXT NOT NULL DEFAULT '',
                    telegramUrl TEXT NOT NULL DEFAULT '',
                    customLinksJson TEXT NOT NULL DEFAULT '[]',
                    nicheKeywords TEXT NOT NULL DEFAULT '',
                    commonHashtags TEXT NOT NULL DEFAULT '',
                    defaultDescriptionSnippet TEXT NOT NULL DEFAULT '',
                    createdAtMillis INTEGER NOT NULL,
                    updatedAtMillis INTEGER NOT NULL
                )
                """.trimIndent()
            )
            // Safe idempotent migration for existing installs missing youtubeUrl
            val hasYoutubeUrlCol = runCatching {
                db.rawQuery("PRAGMA table_info(creator_channels)", null).use { c ->
                    val nameIdx = c.getColumnIndex("name")
                    var found = false
                    while (c.moveToNext()) {
                        if (nameIdx >= 0 && c.getString(nameIdx).equals("youtubeUrl", ignoreCase = true)) {
                            found = true
                            break
                        }
                    }
                    found
                }
            }.getOrDefault(false)
            if (!hasYoutubeUrlCol) {
                runCatching {
                    db.execSQL("ALTER TABLE creator_channels ADD COLUMN youtubeUrl TEXT NOT NULL DEFAULT ''")
                }
            }
        }
    }

    private inner class SqliteProjectDao : ProjectDao {
        override fun observeProjects(uid: String): Flow<List<ProjectEntity>> =
            projectsChangeSignal
                .onStart { emit(Unit) }
                .map { queryProjects(uid) }
                .catch { emit(emptyList()) }
                .flowOn(Dispatchers.IO)

        override suspend fun getProjectsOnce(uid: String): List<ProjectEntity> =
            withContext(Dispatchers.IO) { queryProjects(uid) }

        override suspend fun getById(id: String): ProjectEntity? =
            withContext(Dispatchers.IO) {
                runCatching {
                    readableDatabase.query(
                        "projects",
                        null,
                        "id = ?",
                        arrayOf(id),
                        null,
                        null,
                        null,
                        "1"
                    ).use { cursor ->
                        if (cursor.moveToFirst()) cursor.toProjectEntity() else null
                    }
                }.getOrNull()
            }

        override suspend fun upsertProject(project: ProjectEntity) {
            withContext(Dispatchers.IO) {
                runCatching {
                    val cv = ContentValues().apply {
                        put("id", project.id)
                        put("ownerUid", project.ownerUid)
                        put("projectTitle", project.projectTitle)
                        put("platform", project.platform)
                        put("inputLanguage", project.inputLanguage)
                        put("outputLanguage", project.outputLanguage)
                        put("aiEngine", project.aiEngine)
                        put("scriptText", project.scriptText)
                        put("titlesJson", project.titlesJson)
                        put("favoriteTitleIndex", project.favoriteTitleIndex)
                        put("descriptionText", project.descriptionText)
                        put("hashtagsJson", project.hashtagsJson)
                        put("keywordsJson", project.keywordsJson)
                        put("thumbnailPath", project.thumbnailPath)
                        put("thumbnailPrompt", project.thumbnailPrompt)
                        put("aspectRatio", project.aspectRatio)
                        put("driveFileId", project.driveFileId)
                        put("driveWebViewLink", project.driveWebViewLink)
                        put("driveSyncedAtMillis", project.driveSyncedAtMillis)
                        put("qualityScore", project.qualityScore)
                        put("qualityNote", project.qualityNote)
                        put("favorite", if (project.favorite) 1 else 0)
                        put("downloaded", if (project.downloaded) 1 else 0)
                        put("versionNumber", project.versionNumber)
                        put("createdAtMillis", project.createdAtMillis)
                        put("updatedAtMillis", project.updatedAtMillis)
                    }
                    writableDatabase.insertWithOnConflict("projects", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
                }
            }
            projectsChangeSignal.tryEmit(Unit)
        }

        override suspend fun setFavorite(id: String, favorite: Boolean, updatedAt: Long) {
            withContext(Dispatchers.IO) {
                runCatching {
                    val cv = ContentValues().apply {
                        put("favorite", if (favorite) 1 else 0)
                        put("updatedAtMillis", updatedAt)
                    }
                    writableDatabase.update("projects", cv, "id = ?", arrayOf(id))
                }
            }
            projectsChangeSignal.tryEmit(Unit)
        }

        override suspend fun markDownloaded(id: String, updatedAt: Long) {
            withContext(Dispatchers.IO) {
                runCatching {
                    val cv = ContentValues().apply {
                        put("downloaded", 1)
                        put("updatedAtMillis", updatedAt)
                    }
                    writableDatabase.update("projects", cv, "id = ?", arrayOf(id))
                }
            }
            projectsChangeSignal.tryEmit(Unit)
        }

        override suspend fun updateDriveSyncInfo(
            id: String,
            driveFileId: String,
            driveWebViewLink: String,
            syncedAt: Long
        ) {
            withContext(Dispatchers.IO) {
                runCatching {
                    val cv = ContentValues().apply {
                        put("driveFileId", driveFileId)
                        put("driveWebViewLink", driveWebViewLink)
                        put("driveSyncedAtMillis", syncedAt)
                        put("updatedAtMillis", syncedAt)
                    }
                    writableDatabase.update("projects", cv, "id = ?", arrayOf(id))
                }
            }
            projectsChangeSignal.tryEmit(Unit)
        }

        override suspend fun deleteProjectById(id: String) {
            withContext(Dispatchers.IO) {
                runCatching {
                    writableDatabase.delete("projects", "id = ?", arrayOf(id))
                }
            }
            projectsChangeSignal.tryEmit(Unit)
        }

        override suspend fun deleteAllForUser(uid: String) {
            withContext(Dispatchers.IO) {
                runCatching {
                    writableDatabase.delete("projects", "ownerUid = ?", arrayOf(uid))
                    writableDatabase.delete("project_versions", "ownerUid = ?", arrayOf(uid))
                }
            }
            projectsChangeSignal.tryEmit(Unit)
            versionsChangeSignal.tryEmit(Unit)
        }

        override fun observeAllVersions(uid: String): Flow<List<ProjectVersionEntity>> =
            versionsChangeSignal
                .onStart { emit(Unit) }
                .map { queryVersionsByOwner(uid) }
                .catch { emit(emptyList()) }
                .flowOn(Dispatchers.IO)

        override suspend fun getVersionsForProject(projectId: String): List<ProjectVersionEntity> =
            withContext(Dispatchers.IO) {
                runCatching {
                    val list = mutableListOf<ProjectVersionEntity>()
                    readableDatabase.query(
                        "project_versions",
                        null,
                        "projectId = ?",
                        arrayOf(projectId),
                        null,
                        null,
                        "versionNumber DESC"
                    ).use { cursor ->
                        while (cursor.moveToNext()) {
                            list.add(cursor.toProjectVersionEntity())
                        }
                    }
                    list
                }.getOrDefault(emptyList())
            }

        override suspend fun insertVersion(version: ProjectVersionEntity) {
            withContext(Dispatchers.IO) {
                runCatching {
                    val cv = ContentValues().apply {
                        if (version.versionId > 0L) {
                            put("versionId", version.versionId)
                        }
                        put("projectId", version.projectId)
                        put("ownerUid", version.ownerUid)
                        put("versionNumber", version.versionNumber)
                        put("changeSummary", version.changeSummary)
                        put("titlesJson", version.titlesJson)
                        put("descriptionText", version.descriptionText)
                        put("hashtagsJson", version.hashtagsJson)
                        put("keywordsJson", version.keywordsJson)
                        put("thumbnailPath", version.thumbnailPath)
                        put("createdAtMillis", version.createdAtMillis)
                    }
                    writableDatabase.insertWithOnConflict("project_versions", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
                }
            }
            versionsChangeSignal.tryEmit(Unit)
        }

        override suspend fun deleteVersionsForProject(projectId: String) {
            withContext(Dispatchers.IO) {
                runCatching {
                    writableDatabase.delete("project_versions", "projectId = ?", arrayOf(projectId))
                }
            }
            versionsChangeSignal.tryEmit(Unit)
        }

        private fun queryProjects(uid: String): List<ProjectEntity> {
            return runCatching {
                val list = mutableListOf<ProjectEntity>()
                readableDatabase.query(
                    "projects",
                    null,
                    "ownerUid = ?",
                    arrayOf(uid),
                    null,
                    null,
                    "updatedAtMillis DESC"
                ).use { cursor ->
                    while (cursor.moveToNext()) {
                        list.add(cursor.toProjectEntity())
                    }
                }
                list
            }.getOrDefault(emptyList())
        }

        private fun queryVersionsByOwner(uid: String): List<ProjectVersionEntity> {
            return runCatching {
                val list = mutableListOf<ProjectVersionEntity>()
                readableDatabase.query(
                    "project_versions",
                    null,
                    "ownerUid = ?",
                    arrayOf(uid),
                    null,
                    null,
                    "createdAtMillis DESC"
                ).use { cursor ->
                    while (cursor.moveToNext()) {
                        list.add(cursor.toProjectVersionEntity())
                    }
                }
                list
            }.getOrDefault(emptyList())
        }
    }

    private inner class SqliteBrandKitDao : BrandKitDao {
        override fun observeBrandKit(uid: String): Flow<BrandKitEntity?> =
            brandKitChangeSignal
                .onStart { emit(Unit) }
                .map { queryBrandKit(uid) }
                .catch { emit(null) }
                .flowOn(Dispatchers.IO)

        override suspend fun upsertBrandKit(kit: BrandKitEntity) {
            withContext(Dispatchers.IO) {
                runCatching {
                    val cv = ContentValues().apply {
                        put("ownerUid", kit.ownerUid)
                        put("brandName", kit.brandName)
                        put("niche", kit.niche)
                        put("primaryHex", kit.primaryHex)
                        put("accentHex", kit.accentHex)
                        put("defaultPlatform", kit.defaultPlatform)
                        put("defaultOutputLanguage", kit.defaultOutputLanguage)
                        put("toneStyle", kit.toneStyle)
                        put("updatedAtMillis", kit.updatedAtMillis)
                    }
                    writableDatabase.insertWithOnConflict("brand_kit", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
                }
            }
            brandKitChangeSignal.tryEmit(Unit)
        }

        private fun queryBrandKit(uid: String): BrandKitEntity? {
            return runCatching {
                readableDatabase.query(
                    "brand_kit",
                    null,
                    "ownerUid = ?",
                    arrayOf(uid),
                    null,
                    null,
                    null,
                    "1"
                ).use { cursor ->
                    if (cursor.moveToFirst()) cursor.toBrandKitEntity() else null
                }
            }.getOrNull()
        }
    }

    private inner class SqliteExtractionLogDao : ExtractionLogDao {
        override fun observeLogs(uid: String): Flow<List<ExtractionLogEntity>> =
            extractionLogsChangeSignal
                .onStart { emit(Unit) }
                .map { queryLogsByOwner(uid) }
                .catch { emit(emptyList()) }
                .flowOn(Dispatchers.IO)

        override suspend fun insertLog(log: ExtractionLogEntity) {
            withContext(Dispatchers.IO) {
                runCatching {
                    ensureAllTables(writableDatabase)
                    val cv = ContentValues().apply {
                        put("ownerUid", log.ownerUid)
                        put("url", log.url.take(1000))
                        put("platform", log.platform.take(80))
                        put("errorCategory", log.errorCategory.take(120))
                        put("errorReason", log.errorReason.take(600))
                        put("createdAtMillis", log.createdAtMillis)
                    }
                    writableDatabase.insertWithOnConflict("extraction_logs", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
                }
            }
            extractionLogsChangeSignal.tryEmit(Unit)
        }

        override suspend fun deleteLogById(id: Long) {
            withContext(Dispatchers.IO) {
                runCatching {
                    ensureAllTables(writableDatabase)
                    writableDatabase.delete("extraction_logs", "id = ?", arrayOf(id.toString()))
                }
            }
            extractionLogsChangeSignal.tryEmit(Unit)
        }

        override suspend fun clearLogsForUser(uid: String) {
            withContext(Dispatchers.IO) {
                runCatching {
                    ensureAllTables(writableDatabase)
                    writableDatabase.delete("extraction_logs", "ownerUid = ?", arrayOf(uid))
                }
            }
            extractionLogsChangeSignal.tryEmit(Unit)
        }

        private fun queryLogsByOwner(uid: String): List<ExtractionLogEntity> {
            return runCatching {
                ensureAllTables(readableDatabase)
                val list = mutableListOf<ExtractionLogEntity>()
                readableDatabase.query(
                    "extraction_logs",
                    null,
                    "ownerUid = ?",
                    arrayOf(uid),
                    null,
                    null,
                    "createdAtMillis DESC",
                    "100"
                ).use { cursor ->
                    while (cursor.moveToNext()) {
                        list.add(cursor.toExtractionLogEntity())
                    }
                }
                list
            }.getOrDefault(emptyList())
        }
    }

    private inner class SqliteScriptNoteDao : ScriptNoteDao {
        override fun observeNotes(uid: String): Flow<List<ScriptNoteEntity>> =
            scriptNotesChangeSignal
                .onStart { emit(Unit) }
                .map { queryNotesByOwner(uid) }
                .catch { emit(emptyList()) }
                .flowOn(Dispatchers.IO)

        override suspend fun getNotesOnce(uid: String): List<ScriptNoteEntity> =
            withContext(Dispatchers.IO) { queryNotesByOwner(uid) }

        override suspend fun getById(id: String): ScriptNoteEntity? =
            withContext(Dispatchers.IO) { queryNoteById(id) }

        override suspend fun upsertNote(note: ScriptNoteEntity) {
            withContext(Dispatchers.IO) {
                runCatching {
                    ensureAllTables(writableDatabase)
                    val (words, chars, estSec) = ScriptNoteEntity.computeMetrics(note.body)
                    val cv = ContentValues().apply {
                        put("id", note.id)
                        put("ownerUid", note.ownerUid)
                        put("title", note.title)
                        put("body", note.body)
                        put("tagLabel", note.tagLabel)
                        put("colorHex", note.colorHex)
                        put("pinned", if (note.pinned) 1 else 0)
                        put("archived", if (note.archived) 1 else 0)
                        put("audioMemoPath", note.audioMemoPath)
                        put("audioDurationMs", note.audioDurationMs)
                        put("wordCount", words)
                        put("charCount", chars)
                        put("estimatedSeconds", estSec)
                        put("createdAtMillis", note.createdAtMillis)
                        put("updatedAtMillis", note.updatedAtMillis)
                    }
                    writableDatabase.insertWithOnConflict("script_notes", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
                }
            }
            scriptNotesChangeSignal.tryEmit(Unit)
        }

        override suspend fun togglePin(id: String, pinned: Boolean) {
            withContext(Dispatchers.IO) {
                runCatching {
                    ensureAllTables(writableDatabase)
                    val cv = ContentValues().apply {
                        put("pinned", if (pinned) 1 else 0)
                        put("updatedAtMillis", System.currentTimeMillis())
                    }
                    writableDatabase.update("script_notes", cv, "id = ?", arrayOf(id))
                }
            }
            scriptNotesChangeSignal.tryEmit(Unit)
        }

        override suspend fun setArchived(id: String, archived: Boolean) {
            withContext(Dispatchers.IO) {
                runCatching {
                    ensureAllTables(writableDatabase)
                    val cv = ContentValues().apply {
                        put("archived", if (archived) 1 else 0)
                        if (archived) put("pinned", 0)
                        put("updatedAtMillis", System.currentTimeMillis())
                    }
                    writableDatabase.update("script_notes", cv, "id = ?", arrayOf(id))
                }
            }
            scriptNotesChangeSignal.tryEmit(Unit)
        }

        override suspend fun duplicateNote(id: String, newId: String): ScriptNoteEntity? {
            val original = getById(id) ?: return null
            val now = System.currentTimeMillis()
            val copy = original.copy(
                id = newId,
                title = if (original.title.isBlank()) "Untitled Note (Copy)" else "${original.title} (Copy)",
                pinned = false,
                archived = false,
                audioMemoPath = "",
                audioDurationMs = 0L,
                createdAtMillis = now,
                updatedAtMillis = now
            )
            upsertNote(copy)
            return copy
        }

        override suspend fun deleteNotePermanently(id: String) {
            withContext(Dispatchers.IO) {
                runCatching {
                    ensureAllTables(writableDatabase)
                    writableDatabase.delete("script_notes", "id = ?", arrayOf(id))
                }
            }
            scriptNotesChangeSignal.tryEmit(Unit)
        }

        private fun queryNoteById(id: String): ScriptNoteEntity? {
            return runCatching {
                ensureAllTables(readableDatabase)
                readableDatabase.query(
                    "script_notes",
                    null,
                    "id = ?",
                    arrayOf(id),
                    null,
                    null,
                    null,
                    "1"
                ).use { cursor ->
                    if (cursor.moveToFirst()) cursor.toScriptNoteEntity() else null
                }
            }.getOrNull()
        }

        private fun queryNotesByOwner(uid: String): List<ScriptNoteEntity> {
            return runCatching {
                ensureAllTables(readableDatabase)
                val list = mutableListOf<ScriptNoteEntity>()
                readableDatabase.query(
                    "script_notes",
                    null,
                    "ownerUid = ?",
                    arrayOf(uid),
                    null,
                    null,
                    "pinned DESC, updatedAtMillis DESC"
                ).use { cursor ->
                    while (cursor.moveToNext()) {
                        list.add(cursor.toScriptNoteEntity())
                    }
                }
                list
            }.getOrDefault(emptyList())
        }
    }

    private inner class SqliteCreatorChannelDao : CreatorChannelDao {
        override fun observeChannels(uid: String): Flow<List<CreatorChannelEntity>> =
            creatorChannelsChangeSignal
                .onStart { emit(Unit) }
                .map { queryChannelsByOwner(uid) }
                .catch { emit(emptyList()) }
                .flowOn(Dispatchers.IO)

        override suspend fun getChannelsOnce(uid: String): List<CreatorChannelEntity> =
            withContext(Dispatchers.IO) { queryChannelsByOwner(uid) }

        override suspend fun upsertChannel(channel: CreatorChannelEntity) {
            withContext(Dispatchers.IO) {
                runCatching {
                    ensureAllTables(writableDatabase)
                    val cv = ContentValues().apply {
                        put("id", channel.id)
                        put("ownerUid", channel.ownerUid)
                        put("name", channel.name.trim())
                        put("youtubeUrl", channel.youtubeUrl.trim())
                        put("facebookUrl", channel.facebookUrl.trim())
                        put("instagramUrl", channel.instagramUrl.trim())
                        put("xUrl", channel.xUrl.trim())
                        put("telegramUrl", channel.telegramUrl.trim())
                        put("customLinksJson", channel.customLinksJson)
                        put("nicheKeywords", channel.nicheKeywords.trim())
                        put("commonHashtags", channel.commonHashtags.trim())
                        put("defaultDescriptionSnippet", channel.defaultDescriptionSnippet.trim())
                        put("createdAtMillis", channel.createdAtMillis)
                        put("updatedAtMillis", channel.updatedAtMillis)
                    }
                    writableDatabase.insertWithOnConflict("creator_channels", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
                }
            }
            creatorChannelsChangeSignal.tryEmit(Unit)
        }

        override suspend fun deleteChannelById(id: String) {
            withContext(Dispatchers.IO) {
                runCatching {
                    ensureAllTables(writableDatabase)
                    writableDatabase.delete("creator_channels", "id = ?", arrayOf(id))
                }
            }
            creatorChannelsChangeSignal.tryEmit(Unit)
        }

        private fun queryChannelsByOwner(uid: String): List<CreatorChannelEntity> {
            return runCatching {
                ensureAllTables(readableDatabase)
                val list = mutableListOf<CreatorChannelEntity>()
                readableDatabase.query(
                    "creator_channels",
                    null,
                    "ownerUid = ?",
                    arrayOf(uid),
                    null,
                    null,
                    "updatedAtMillis DESC"
                ).use { cursor ->
                    while (cursor.moveToNext()) {
                        list.add(cursor.toCreatorChannelEntity())
                    }
                }
                list
            }.getOrDefault(emptyList())
        }
    }

    private fun Cursor.toCreatorChannelEntity(): CreatorChannelEntity {
        return CreatorChannelEntity(
            id = getString(getColumnIndexOrThrow("id")),
            ownerUid = getString(getColumnIndexOrThrow("ownerUid")),
            name = getString(getColumnIndexOrThrow("name")),
            youtubeUrl = getColumnIndex("youtubeUrl").takeIf { it >= 0 }?.let { getString(it) }.orEmpty(),
            facebookUrl = getString(getColumnIndexOrThrow("facebookUrl")),
            instagramUrl = getString(getColumnIndexOrThrow("instagramUrl")),
            xUrl = getString(getColumnIndexOrThrow("xUrl")),
            telegramUrl = getString(getColumnIndexOrThrow("telegramUrl")),
            customLinksJson = getString(getColumnIndexOrThrow("customLinksJson")),
            nicheKeywords = getString(getColumnIndexOrThrow("nicheKeywords")),
            commonHashtags = getString(getColumnIndexOrThrow("commonHashtags")),
            defaultDescriptionSnippet = getString(getColumnIndexOrThrow("defaultDescriptionSnippet")),
            createdAtMillis = getLong(getColumnIndexOrThrow("createdAtMillis")),
            updatedAtMillis = getLong(getColumnIndexOrThrow("updatedAtMillis"))
        )
    }

    private fun Cursor.toScriptNoteEntity(): ScriptNoteEntity {
        return ScriptNoteEntity(
            id = getString(getColumnIndexOrThrow("id")),
            ownerUid = getString(getColumnIndexOrThrow("ownerUid")),
            title = getString(getColumnIndexOrThrow("title")),
            body = getString(getColumnIndexOrThrow("body")),
            tagLabel = getString(getColumnIndexOrThrow("tagLabel")),
            colorHex = getString(getColumnIndexOrThrow("colorHex")),
            pinned = getInt(getColumnIndexOrThrow("pinned")) != 0,
            archived = getInt(getColumnIndexOrThrow("archived")) != 0,
            audioMemoPath = getString(getColumnIndexOrThrow("audioMemoPath")),
            audioDurationMs = getLong(getColumnIndexOrThrow("audioDurationMs")),
            wordCount = getInt(getColumnIndexOrThrow("wordCount")),
            charCount = getInt(getColumnIndexOrThrow("charCount")),
            estimatedSeconds = getInt(getColumnIndexOrThrow("estimatedSeconds")),
            createdAtMillis = getLong(getColumnIndexOrThrow("createdAtMillis")),
            updatedAtMillis = getLong(getColumnIndexOrThrow("updatedAtMillis"))
        )
    }

    private fun Cursor.toProjectEntity(): ProjectEntity {
        val thumbIdx = getColumnIndexOrThrow("thumbnailPath")
        val driveIdIdx = getColumnIndex("driveFileId")
        val driveLinkIdx = getColumnIndex("driveWebViewLink")
        val driveTimeIdx = getColumnIndex("driveSyncedAtMillis")
        return ProjectEntity(
            id = getString(getColumnIndexOrThrow("id")),
            ownerUid = getString(getColumnIndexOrThrow("ownerUid")),
            projectTitle = getString(getColumnIndexOrThrow("projectTitle")),
            platform = getString(getColumnIndexOrThrow("platform")),
            inputLanguage = getString(getColumnIndexOrThrow("inputLanguage")),
            outputLanguage = getString(getColumnIndexOrThrow("outputLanguage")),
            aiEngine = getString(getColumnIndexOrThrow("aiEngine")),
            scriptText = getString(getColumnIndexOrThrow("scriptText")),
            titlesJson = getString(getColumnIndexOrThrow("titlesJson")),
            favoriteTitleIndex = getInt(getColumnIndexOrThrow("favoriteTitleIndex")),
            descriptionText = getString(getColumnIndexOrThrow("descriptionText")),
            hashtagsJson = getString(getColumnIndexOrThrow("hashtagsJson")),
            keywordsJson = getString(getColumnIndexOrThrow("keywordsJson")),
            thumbnailPath = if (isNull(thumbIdx)) null else getString(thumbIdx),
            thumbnailPrompt = getString(getColumnIndexOrThrow("thumbnailPrompt")),
            aspectRatio = getString(getColumnIndexOrThrow("aspectRatio")),
            driveFileId = if (driveIdIdx >= 0 && !isNull(driveIdIdx)) getString(driveIdIdx) else "",
            driveWebViewLink = if (driveLinkIdx >= 0 && !isNull(driveLinkIdx)) getString(driveLinkIdx) else "",
            driveSyncedAtMillis = if (driveTimeIdx >= 0 && !isNull(driveTimeIdx)) getLong(driveTimeIdx) else 0L,
            qualityScore = getInt(getColumnIndexOrThrow("qualityScore")),
            qualityNote = getString(getColumnIndexOrThrow("qualityNote")),
            favorite = getInt(getColumnIndexOrThrow("favorite")) != 0,
            downloaded = getInt(getColumnIndexOrThrow("downloaded")) != 0,
            versionNumber = getInt(getColumnIndexOrThrow("versionNumber")),
            createdAtMillis = getLong(getColumnIndexOrThrow("createdAtMillis")),
            updatedAtMillis = getLong(getColumnIndexOrThrow("updatedAtMillis"))
        )
    }

    private fun Cursor.toProjectVersionEntity(): ProjectVersionEntity {
        val thumbIdx = getColumnIndexOrThrow("thumbnailPath")
        return ProjectVersionEntity(
            versionId = getLong(getColumnIndexOrThrow("versionId")),
            projectId = getString(getColumnIndexOrThrow("projectId")),
            ownerUid = getString(getColumnIndexOrThrow("ownerUid")),
            versionNumber = getInt(getColumnIndexOrThrow("versionNumber")),
            changeSummary = getString(getColumnIndexOrThrow("changeSummary")),
            titlesJson = getString(getColumnIndexOrThrow("titlesJson")),
            descriptionText = getString(getColumnIndexOrThrow("descriptionText")),
            hashtagsJson = getString(getColumnIndexOrThrow("hashtagsJson")),
            keywordsJson = getString(getColumnIndexOrThrow("keywordsJson")),
            thumbnailPath = if (isNull(thumbIdx)) null else getString(thumbIdx),
            createdAtMillis = getLong(getColumnIndexOrThrow("createdAtMillis"))
        )
    }

    private fun Cursor.toBrandKitEntity(): BrandKitEntity {
        return BrandKitEntity(
            ownerUid = getString(getColumnIndexOrThrow("ownerUid")),
            brandName = getString(getColumnIndexOrThrow("brandName")),
            niche = getString(getColumnIndexOrThrow("niche")),
            primaryHex = getString(getColumnIndexOrThrow("primaryHex")),
            accentHex = getString(getColumnIndexOrThrow("accentHex")),
            defaultPlatform = getString(getColumnIndexOrThrow("defaultPlatform")),
            defaultOutputLanguage = getString(getColumnIndexOrThrow("defaultOutputLanguage")),
            toneStyle = getString(getColumnIndexOrThrow("toneStyle")),
            updatedAtMillis = getLong(getColumnIndexOrThrow("updatedAtMillis"))
        )
    }

    private fun Cursor.toExtractionLogEntity(): ExtractionLogEntity {
        return ExtractionLogEntity(
            id = getLong(getColumnIndexOrThrow("id")),
            ownerUid = getString(getColumnIndexOrThrow("ownerUid")),
            url = getString(getColumnIndexOrThrow("url")),
            platform = getString(getColumnIndexOrThrow("platform")),
            errorCategory = getString(getColumnIndexOrThrow("errorCategory")),
            errorReason = getString(getColumnIndexOrThrow("errorReason")),
            createdAtMillis = getLong(getColumnIndexOrThrow("createdAtMillis"))
        )
    }

    companion object {
        private const val DB_NAME = "minesaf_ai_local.db"
        private const val DB_VERSION = 4

        @Volatile
        private var INSTANCE: MinesafDatabase? = null

        fun getInstance(context: Context): MinesafDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: MinesafDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
