package com.example.data.local

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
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

class MinesafDatabase private constructor(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    DB_NAME,
    null,
    DB_VERSION
) {
    private val projectsChangeSignal = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private val versionsChangeSignal = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private val brandKitChangeSignal = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    private val projectDaoImpl = SqliteProjectDao()
    private val brandKitDaoImpl = SqliteBrandKitDao()

    fun projectDao(): ProjectDao = projectDaoImpl
    fun brandKitDao(): BrandKitDao = brandKitDaoImpl

    override fun onCreate(db: SQLiteDatabase) {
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
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            runCatching { db.execSQL("ALTER TABLE projects ADD COLUMN driveFileId TEXT NOT NULL DEFAULT ''") }
            runCatching { db.execSQL("ALTER TABLE projects ADD COLUMN driveWebViewLink TEXT NOT NULL DEFAULT ''") }
            runCatching { db.execSQL("ALTER TABLE projects ADD COLUMN driveSyncedAtMillis INTEGER NOT NULL DEFAULT 0") }
        }
    }

    private inner class SqliteProjectDao : ProjectDao {
        override fun observeProjects(uid: String): Flow<List<ProjectEntity>> =
            projectsChangeSignal
                .onStart { emit(Unit) }
                .map { queryProjects(uid) }
                .flowOn(Dispatchers.IO)

        override suspend fun getProjectsOnce(uid: String): List<ProjectEntity> =
            withContext(Dispatchers.IO) { queryProjects(uid) }

        override suspend fun getById(id: String): ProjectEntity? =
            withContext(Dispatchers.IO) {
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
            }

        override suspend fun upsertProject(project: ProjectEntity) {
            withContext(Dispatchers.IO) {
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
            projectsChangeSignal.tryEmit(Unit)
        }

        override suspend fun setFavorite(id: String, favorite: Boolean, updatedAt: Long) {
            withContext(Dispatchers.IO) {
                val cv = ContentValues().apply {
                    put("favorite", if (favorite) 1 else 0)
                    put("updatedAtMillis", updatedAt)
                }
                writableDatabase.update("projects", cv, "id = ?", arrayOf(id))
            }
            projectsChangeSignal.tryEmit(Unit)
        }

        override suspend fun markDownloaded(id: String, updatedAt: Long) {
            withContext(Dispatchers.IO) {
                val cv = ContentValues().apply {
                    put("downloaded", 1)
                    put("updatedAtMillis", updatedAt)
                }
                writableDatabase.update("projects", cv, "id = ?", arrayOf(id))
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
                val cv = ContentValues().apply {
                    put("driveFileId", driveFileId)
                    put("driveWebViewLink", driveWebViewLink)
                    put("driveSyncedAtMillis", syncedAt)
                    put("updatedAtMillis", syncedAt)
                }
                writableDatabase.update("projects", cv, "id = ?", arrayOf(id))
            }
            projectsChangeSignal.tryEmit(Unit)
        }

        override suspend fun deleteProjectById(id: String) {
            withContext(Dispatchers.IO) {
                writableDatabase.delete("projects", "id = ?", arrayOf(id))
            }
            projectsChangeSignal.tryEmit(Unit)
        }

        override suspend fun deleteAllForUser(uid: String) {
            withContext(Dispatchers.IO) {
                writableDatabase.delete("projects", "ownerUid = ?", arrayOf(uid))
                writableDatabase.delete("project_versions", "ownerUid = ?", arrayOf(uid))
            }
            projectsChangeSignal.tryEmit(Unit)
            versionsChangeSignal.tryEmit(Unit)
        }

        override fun observeAllVersions(uid: String): Flow<List<ProjectVersionEntity>> =
            versionsChangeSignal
                .onStart { emit(Unit) }
                .map { queryVersionsByOwner(uid) }
                .flowOn(Dispatchers.IO)

        override suspend fun getVersionsForProject(projectId: String): List<ProjectVersionEntity> =
            withContext(Dispatchers.IO) {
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
            }

        override suspend fun insertVersion(version: ProjectVersionEntity) {
            withContext(Dispatchers.IO) {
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
            versionsChangeSignal.tryEmit(Unit)
        }

        override suspend fun deleteVersionsForProject(projectId: String) {
            withContext(Dispatchers.IO) {
                writableDatabase.delete("project_versions", "projectId = ?", arrayOf(projectId))
            }
            versionsChangeSignal.tryEmit(Unit)
        }

        private fun queryProjects(uid: String): List<ProjectEntity> {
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
            return list
        }

        private fun queryVersionsByOwner(uid: String): List<ProjectVersionEntity> {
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
            return list
        }
    }

    private inner class SqliteBrandKitDao : BrandKitDao {
        override fun observeBrandKit(uid: String): Flow<BrandKitEntity?> =
            brandKitChangeSignal
                .onStart { emit(Unit) }
                .map { queryBrandKit(uid) }
                .flowOn(Dispatchers.IO)

        override suspend fun upsertBrandKit(kit: BrandKitEntity) {
            withContext(Dispatchers.IO) {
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
            brandKitChangeSignal.tryEmit(Unit)
        }

        private fun queryBrandKit(uid: String): BrandKitEntity? {
            return readableDatabase.query(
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
        }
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

    companion object {
        private const val DB_NAME = "minesaf_ai_local.db"
        private const val DB_VERSION = 2

        @Volatile
        private var INSTANCE: MinesafDatabase? = null

        fun getInstance(context: Context): MinesafDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: MinesafDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
