package com.redpantyhose.messages_minus.voice

import com.redpantyhose.messages_minus.i18n.LocaleCatalog
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** L5: decoded envelopes must not accumulate without bound. */
class Lane5VoiceWaveformCacheTest {

    @Test
    fun theEnvelopeCacheIsBounded() {
        assertEquals(256, VoiceWaveform.MAX_CACHE_ENTRIES)
        assertTrue(VoiceWaveform.MAX_CACHE_ENTRIES in 1..2048)
        assertEquals(0, VoiceWaveform.cacheSize())
    }

    @Test
    fun noUnboundedMapRemains() {
        val src = File(
            LocaleCatalog.repoRoot(),
            "app/src/main/java/com/redpantyhose/messages_minus/voice/VoiceWaveform.kt"
        ).readText()
        assertTrue(src.contains("BoundedCache<String, FloatArray>(MAX_CACHE_ENTRIES)"))
        assertTrue(!src.contains("ConcurrentHashMap"))
    }
}
