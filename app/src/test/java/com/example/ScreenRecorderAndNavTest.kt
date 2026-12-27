package com.example

import android.content.Context
import android.view.Surface
import androidx.test.core.app.ApplicationProvider
import com.example.core.OrientationAndStorageUtils
import com.example.core.SkripzoTtsManager
import com.example.data.ai.StudioUtilitiesEngine
import com.example.data.ai.ToneShiftMode
import com.example.data.local.MinesafDatabase
import com.example.data.local.ProjectEntity
import com.example.data.local.ProjectVersionEntity
import com.example.data.local.ScriptNoteEntity
import com.example.data.local.ScriptNoteTag
import com.example.data.model.ScanIqVerdict
import com.example.teleprompter.TeleprompterPrefsStore
import com.example.teleprompter.TeleprompterSettings
import com.example.teleprompter.TeleprompterTextAlign
import com.example.ui.notes.toggleChecklistOrBullets
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ScreenRecorderAndNavTest {

    private lateinit var context: Context
    private lateinit var db: MinesafDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = MinesafDatabase.getInstance(context)
        SkripzoTtsManager.setMuted(false)
    }

    @Test
    fun `script notes DAO supports CRUD, pinning, archiving, and checklist-bullet toggling`() = runBlocking {
        val dao = db.scriptNoteDao()
        val uid = "notes_test_user"

        val note1 = ScriptNoteEntity(
            id = "note_test_1",
            ownerUid = uid,
            title = "Hook Idea for UPI Video",
            body = "Intro line one\nSecret charge reveal",
            tagLabel = ScriptNoteTag.HOOK.label,
            colorHex = ScriptNoteTag.HOOK.colorHex,
            wordCount = 7,
            charCount = 36,
            estimatedSeconds = 4,
            createdAtMillis = 1000L,
            updatedAtMillis = 1000L
        )
        val note2 = ScriptNoteEntity(
            id = "note_test_2",
            ownerUid = uid,
            title = "Pinned Script Outline",
            body = "Opening problem\nSolution walkthrough",
            tagLabel = ScriptNoteTag.SCRIPT.label,
            colorHex = ScriptNoteTag.SCRIPT.colorHex,
            pinned = true,
            createdAtMillis = 900L,
            updatedAtMillis = 900L
        )
        dao.upsertNote(note1)
        dao.upsertNote(note2)

        val fetched = dao.getById("note_test_1")
        assertNotNull(fetched)
        assertEquals("Hook Idea for UPI Video", fetched?.title)

        // Pin note1 and verify pinned update
        dao.togglePin("note_test_1", true)
        assertTrue(dao.getById("note_test_1")?.pinned == true)

        // Archive & restore
        dao.setArchived("note_test_2", true)
        assertTrue(dao.getById("note_test_2")?.archived == true)
        dao.setArchived("note_test_2", false)
        assertFalse(dao.getById("note_test_2")?.archived == true)

        // Duplicate note
        val dup = dao.duplicateNote("note_test_1", "note_test_copy")
        assertNotNull(dup)
        assertTrue(dup?.title?.contains("(Copy)") == true)

        // Checklist -> Bullet -> Plain toggle cycle
        val asChecklist = toggleChecklistOrBullets("Hook 1\nHook 2")
        assertEquals("☐ Hook 1\n☐ Hook 2", asChecklist)
        val asBullets = toggleChecklistOrBullets(asChecklist)
        assertEquals("• Hook 1\n• Hook 2", asBullets)
        val asPlain = toggleChecklistOrBullets(asBullets)
        assertEquals("Hook 1\nHook 2", asPlain)

        // Permanent delete cleanup
        dao.deleteNotePermanently("note_test_1")
        dao.deleteNotePermanently("note_test_2")
        dao.deleteNotePermanently("note_test_copy")
        assertNull(dao.getById("note_test_1"))
        assertNull(dao.getById("note_test_2"))
        assertNull(dao.getById("note_test_copy"))
    }

    @Test
    fun `teleprompter prefs store clamps speed and persists settings plus scroll offset per script id`() {
        val store = TeleprompterPrefsStore(context)
        val extreme = TeleprompterSettings(
            speedMultiplier = 9.0f,
            fontSizeSp = 120,
            lineSpacingMult = 4.0f,
            horizontalMarginDp = 2,
            textAlign = TeleprompterTextAlign.CENTER,
            showFocusBand = false,
            mirrorHorizontal = true,
            mirrorVertical = true,
            highContrastDark = false,
            countdownSeconds = 99,
            overlayWidthDp = 999,
            overlayHeightDp = 50,
            overlayOpacity = 0.05f
        )
        store.saveSettings(extreme)
        val loaded = store.loadSettings()
        assertEquals(5.0f, loaded.speedMultiplier, 0.001f)
        assertEquals(60, loaded.fontSizeSp)
        assertEquals(2.0f, loaded.lineSpacingMult, 0.001f)
        assertEquals(8, loaded.horizontalMarginDp)
        assertEquals(TeleprompterTextAlign.CENTER, loaded.textAlign)
        assertFalse(loaded.showFocusBand)
        assertTrue(loaded.mirrorHorizontal)
        assertTrue(loaded.mirrorVertical)
        assertFalse(loaded.highContrastDark)
        assertEquals(5, loaded.countdownSeconds)
        assertEquals(520, loaded.overlayWidthDp)
        assertEquals(130, loaded.overlayHeightDp)
        assertEquals(0.35f, loaded.overlayOpacity, 0.001f)

        store.saveScrollOffset("script_alpha", 420)
        store.saveScrollOffset("script_beta", 95)
        assertEquals(420, store.getScrollOffset("script_alpha"))
        assertEquals(95, store.getScrollOffset("script_beta"))
    }

    @Test
    fun `tts manager enforces scaniq safety rules, locale mapping, mute, and speed cycle`() {
        // Hard block on guaranteed profit / insider scam phrase for public SEO field
        val blockedFinancial = SkripzoTtsManager.evaluateTtsSafety(
            text = "Guaranteed 10x profit with insider jackpot stock tips",
            isPublicSeoField = true,
            selfVerified = false
        )
        assertFalse(blockedFinancial.allowed)
        assertTrue(blockedFinancial.hardBlocked)

        // Clean creator script passes cleanly
        val cleanVerdict = SkripzoTtsManager.evaluateTtsSafety(
            text = "How to save monthly fees on UPI transfers step by step.",
            isPublicSeoField = true,
            selfVerified = false
        )
        assertTrue(cleanVerdict.allowed)

        // Locale mapping
        assertEquals(Locale("hi", "IN").language, SkripzoTtsManager.resolveTtsLocale("Hindi").language)
        assertEquals("IN", SkripzoTtsManager.resolveTtsLocale("Hinglish").country)
        assertEquals(Locale.US, SkripzoTtsManager.resolveTtsLocale("English (US)"))

        // Mute & speed toggle
        assertFalse(SkripzoTtsManager.isMuted.value)
        assertTrue(SkripzoTtsManager.toggleMute())
        assertFalse(SkripzoTtsManager.toggleMute())

        val nextRate = SkripzoTtsManager.cycleSpeechRate()
        assertTrue(nextRate in SkripzoTtsManager.SPEECH_RATES)
    }

    @Test
    fun `orientation display manager and storage guard return safe structured estimates`() {
        val rot = OrientationAndStorageUtils.getDisplayRotation(context)
        assertTrue(rot in listOf(Surface.ROTATION_0, Surface.ROTATION_90, Surface.ROTATION_180, Surface.ROTATION_270))

        val guard = OrientationAndStorageUtils.inspectStorageGuard(context, 8_000_000)
        assertTrue(guard.availableMb >= 0L)
        assertTrue(guard.summaryLabel.isNotBlank())
    }

    @Test
    fun `studio utilities engine generates chapters tone shifts title lab srt clean sponsor safe and export summary`() {
        val sampleScript = """
            [00:00] Aaj UPI aur savings app ke 3 hidden charges dekhte hain.
            [00:45] Step 2 mein monthly budget rule set karna zaroori hai.
            [01:30] Final wrap up: fee breakdown check karke hi link click karo.
        """.trimIndent()

        val chapters = StudioUtilitiesEngine.generateChapters(sampleScript)
        assertTrue(chapters.contains("00:00"))
        assertTrue(chapters.lines().size >= 3)

        val funnyTone = StudioUtilitiesEngine.shiftTone(sampleScript, ToneShiftMode.FUNNY, "Hinglish")
        assertTrue(funnyTone.isNotBlank())
        assertTrue(funnyTone.contains("UPI", ignoreCase = true))

        val titleLab = StudioUtilitiesEngine.analyzeTitleLab(
            titleA = "UPI App Ke 3 Hidden Charges: Ye Galti Mat Karna",
            titleB = "ok",
            scriptHint = sampleScript
        )
        assertTrue(titleLab.scoreA > titleLab.scoreB)
        assertTrue(titleLab.upgradedVariants.isNotEmpty())

        val rawSrt = """
            1
            00:00:00,000 --> 00:00:03,000
            Welcome &amp; let's check UPI fees!

            2
            00:00:03,000 --> 00:00:06,000
            Welcome &amp; let's check UPI fees!
            [Music]
            Second line stays intact.
        """.trimIndent()
        val cleanedSrt = StudioUtilitiesEngine.cleanSrtOrCaptions(rawSrt, stripTimestamps = true)
        assertFalse(cleanedSrt.contains("00:00:00"))
        assertTrue(cleanedSrt.contains("Welcome & let's check UPI fees!"))
        assertTrue(cleanedSrt.contains("Second line stays intact."))

        val sponsorAudit = StudioUtilitiesEngine.runSponsorSafeAudit(
            scriptText = sampleScript,
            title = "UPI Budget Breakdown for Indian Creators"
        )
        assertFalse(sponsorAudit.hardBlocked)
        assertTrue(
            sponsorAudit.verdict == ScanIqVerdict.PASSED ||
                sponsorAudit.verdict == ScanIqVerdict.REVIEW_REQUIRED
        )

        val jsonSummary = StudioUtilitiesEngine.buildQuickExportSummary(sampleScript, "UPI Budget")
        assertTrue(jsonSummary.contains("\"app\": \"SKRIPZO\""))
        assertTrue(jsonSummary.contains("Core Engine Update 1.0"))
    }

    @Test
    fun `project versions DAO supports immutable snapshots and rollback trail`() = runBlocking {
        val dao = db.projectDao()
        dao.deleteAllForUser("test_user_rollback")

        val proj = ProjectEntity(
            id = "proj_rb_1",
            ownerUid = "test_user_rollback",
            projectTitle = "Budget Guide v1",
            platform = "YouTube Long",
            inputLanguage = "Hinglish",
            outputLanguage = "Hinglish",
            aiEngine = "msr_seo",
            scriptText = "Original script v1",
            titlesJson = "[\"Title v1\"]",
            descriptionText = "Desc v1",
            hashtagsJson = "[\"#budget\"]",
            keywordsJson = "[\"budget\"]",
            versionNumber = 1
        )
        dao.upsertProject(proj)
        dao.insertVersion(
            ProjectVersionEntity(
                projectId = proj.id,
                ownerUid = proj.ownerUid,
                versionNumber = 1,
                changeSummary = "Initial v1",
                titlesJson = proj.titlesJson,
                descriptionText = proj.descriptionText,
                hashtagsJson = proj.hashtagsJson,
                keywordsJson = proj.keywordsJson
            )
        )

        val updated = proj.copy(
            projectTitle = "Budget Guide v2",
            descriptionText = "Edited desc v2",
            versionNumber = 2
        )
        dao.upsertProject(updated)

        val versions = dao.getVersionsForProject("proj_rb_1")
        assertEquals(1, versions.size)
        val rollbackTarget = versions.first()
        val rolledBack = updated.copy(
            projectTitle = "Budget Guide v1",
            descriptionText = rollbackTarget.descriptionText,
            titlesJson = rollbackTarget.titlesJson,
            hashtagsJson = rollbackTarget.hashtagsJson,
            keywordsJson = rollbackTarget.keywordsJson,
            versionNumber = updated.versionNumber + 1
        )
        dao.upsertProject(rolledBack)
        dao.insertVersion(
            ProjectVersionEntity(
                projectId = rolledBack.id,
                ownerUid = rolledBack.ownerUid,
                versionNumber = rolledBack.versionNumber,
                changeSummary = "Rolled back to v${rollbackTarget.versionNumber}",
                titlesJson = rolledBack.titlesJson,
                descriptionText = rolledBack.descriptionText,
                hashtagsJson = rolledBack.hashtagsJson,
                keywordsJson = rolledBack.keywordsJson
            )
        )

        val latestProject = dao.getProjectsOnce("test_user_rollback").firstOrNull()
        assertNotNull(latestProject)
        assertEquals(3, latestProject?.versionNumber)
        assertEquals("Desc v1", latestProject?.descriptionText)
        assertEquals(2, dao.getVersionsForProject("proj_rb_1").size)
    }
}
