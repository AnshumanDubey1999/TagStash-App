package com.anshuman.tagstash

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.anshuman.tagstash.data.database.VideoPositionDatabaseHelper
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class VideoPositionDatabaseHelperTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var context: Context
    private lateinit var dbHelper: VideoPositionDatabaseHelper

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(VideoPositionDatabaseHelper.DATABASE_NAME)
        dbHelper = VideoPositionDatabaseHelper(context)
    }

    @After
    fun tearDown() {
        dbHelper.close()
        context.deleteDatabase(VideoPositionDatabaseHelper.DATABASE_NAME)
    }

    @Test
    fun testShouldSavePositionBoundaries() {
        assertFalse(VideoPositionDatabaseHelper.shouldSavePosition(0L, 10_000L))
        assertFalse(VideoPositionDatabaseHelper.shouldSavePosition(-5L, 10_000L))
        assertTrue(VideoPositionDatabaseHelper.shouldSavePosition(5_000L, 10_000L))
        assertTrue(VideoPositionDatabaseHelper.shouldSavePosition(8_999L, 10_000L))
        assertFalse(VideoPositionDatabaseHelper.shouldSavePosition(9_000L, 10_000L))
        assertFalse(VideoPositionDatabaseHelper.shouldSavePosition(9_800L, 10_000L))
        assertFalse(VideoPositionDatabaseHelper.shouldSavePosition(10_000L, 10_000L))
        // Unknown duration still saves valid positive positions
        assertTrue(VideoPositionDatabaseHelper.shouldSavePosition(3_000L, 0L))
        assertTrue(VideoPositionDatabaseHelper.shouldSavePosition(3_000L, -1L))
    }

    @Test
    fun testSaveAndReadSurvivesColdCache() {
        val video = tempFolder.newFile("clip.mp4")
        dbHelper.savePositionBlocking(video, positionMs = 12_500L, durationMs = 60_000L, nowMs = 100L)

        // Simulate full app kill by clearing in-memory mirror
        dbHelper.clearMemoryCacheForTesting()
        assertEquals(12_500L, dbHelper.getPositionBlocking(video))
    }

    @Test
    fun testSavingNearEndClearsPosition() {
        val video = tempFolder.newFile("ending.mp4")
        dbHelper.savePositionBlocking(video, positionMs = 15_000L, durationMs = 60_000L, nowMs = 100L)
        assertEquals(15_000L, dbHelper.getPositionBlocking(video))

        // Within 1000ms of end should clear saved row
        dbHelper.savePositionBlocking(video, positionMs = 59_500L, durationMs = 60_000L, nowMs = 200L)
        dbHelper.clearMemoryCacheForTesting()
        assertEquals(0L, dbHelper.getPositionBlocking(video))
    }

    @Test
    fun testLastModifiedMismatchInvalidatesStaleRow() {
        val video = tempFolder.newFile("replaced.mp4")
        video.setLastModified(1_000_000L)
        dbHelper.savePositionBlocking(video, positionMs = 22_000L, durationMs = 90_000L, nowMs = 100L)

        // Replace/modify file at same path
        video.setLastModified(2_000_000L)
        dbHelper.clearMemoryCacheForTesting()
        assertEquals(0L, dbHelper.getPositionBlocking(video))
    }

    @Test
    fun testOnFileRenamedMigratesPosition() {
        val oldVideo = tempFolder.newFile("old_name.mp4")
        dbHelper.savePositionBlocking(oldVideo, positionMs = 34_000L, durationMs = 120_000L, nowMs = 100L)

        val newVideo = File(tempFolder.root, "new_name.mp4")
        assertTrue(oldVideo.renameTo(newVideo))

        dbHelper.onFileRenamedBlocking(oldVideo, newVideo)
        dbHelper.clearMemoryCacheForTesting()

        assertEquals(0L, dbHelper.getPositionBlocking(oldVideo))
        assertEquals(34_000L, dbHelper.getPositionBlocking(newVideo))
    }

    @Test
    fun testPrunesOldestEntriesBeyondMaxEntries() {
        val total = VideoPositionDatabaseHelper.MAX_ENTRIES + 5
        val files = (0 until total).map { idx ->
            tempFolder.newFile("vid_$idx.mp4").also { file ->
                dbHelper.savePositionBlocking(
                    file = file,
                    positionMs = 5_000L + idx,
                    durationMs = 60_000L,
                    nowMs = 1_000L + idx
                )
            }
        }

        dbHelper.clearMemoryCacheForTesting()
        // Oldest 5 entries should be evicted
        for (i in 0 until 5) {
            assertEquals("Expected vid_$i to be evicted", 0L, dbHelper.getPositionBlocking(files[i]))
        }
        // Newest entry should remain
        assertEquals(5_000L + total - 1, dbHelper.getPositionBlocking(files.last()))
    }
}
