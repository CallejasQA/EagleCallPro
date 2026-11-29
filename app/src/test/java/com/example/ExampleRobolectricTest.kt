package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CallVaultDatabase
import com.example.data.repository.RecordingRepositoryImpl
import com.example.domain.model.CallRecording
import com.example.domain.model.RecordingStatus
import com.example.util.FileNamingHelper
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private lateinit var context: Context
    private lateinit var database: CallVaultDatabase
    private lateinit var repository: RecordingRepositoryImpl

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, CallVaultDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = RecordingRepositoryImpl(
            recordingDao = database.callRecordingDao(),
            diagnosticLogDao = database.diagnosticLogDao()
        )
    }

    @After
    fun tearDown() {
        database.close()
        org.koin.core.context.stopKoin()
    }

    @Test
    fun `app name matches EagleCall Pro`() {
        val appName = context.getString(R.string.app_name)
        assertEquals("EagleCall Pro", appName)
    }

    @Test
    fun `file naming helper formats incoming number and unknown numbers strictly`() {
        val ts = 1764435126000L
        val knownFile = FileNamingHelper.createRecordingFile(context, "+34 612-345-678", ts)
        assertTrue(knownFile.name.startsWith("INCOMING_+34612345678_"))
        assertTrue(knownFile.name.endsWith(".mp3"))

        val unknownFile = FileNamingHelper.createRecordingFile(context, "private", ts)
        assertTrue(unknownFile.name.startsWith("INCOMING_UNKNOWN_"))
        assertTrue(unknownFile.name.endsWith(".mp3"))
    }

    @Test
    fun `room repository inserts searches and deletes call recordings`() = runTest {
        val item = CallRecording(
            phoneNumber = "+525512345678",
            contactName = "Soporte Técnico",
            timestampStart = 1764435126000L,
            formattedDate = "2026-11-29T08:52:06",
            durationSeconds = 95L,
            filePath = "/tmp/nonexistent_test.mp3",
            fileSizeBytes = 2280000L,
            audioSourceUsed = "VOICE_CALL",
            status = RecordingStatus.COMPLETED
        )

        val insertedId = repository.insertRecording(item)
        val all = repository.observeRecordings("").first()
        assertEquals(1, all.size)
        assertEquals(insertedId, all.first().id)

        val byDate = repository.observeRecordings("2026-11-29").first()
        assertEquals(1, byDate.size)

        val byMissing = repository.observeRecordings("999999").first()
        assertEquals(0, byMissing.size)

        repository.deleteRecording(all.first())
        assertEquals(0, repository.observeRecordings("").first().size)
    }

    @Test
    fun `pcm dsp processor detects zero buffer silence and clamps digital gain`() {
        val silent = ShortArray(1024) { 0 }
        val silentAnalysis = com.example.audio.PcmDspProcessor.analyze(silent, silent.size)
        assertTrue(silentAnalysis.isEffectivelySilent)
        assertEquals(0, silentAnalysis.maxAmplitude)

        val voice = shortArrayOf(100, -200, 15000, -15000, 500)
        val voiceAnalysis = com.example.audio.PcmDspProcessor.analyze(voice, voice.size)
        assertTrue(!voiceAnalysis.isEffectivelySilent)
        assertTrue(com.example.audio.PcmDspProcessor.hasConfirmedSignal(voiceAnalysis))

        com.example.audio.PcmDspProcessor.applyDigitalGain(voice, voice.size, 3.0f)
        assertEquals(300.toShort(), voice[0])
        assertEquals((-600).toShort(), voice[1])
        assertEquals(Short.MAX_VALUE, voice[2])
        assertEquals(Short.MIN_VALUE, voice[3])
        assertEquals(1500.toShort(), voice[4])
    }
}
