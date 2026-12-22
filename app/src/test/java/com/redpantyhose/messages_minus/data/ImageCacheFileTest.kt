package com.redpantyhose.messages_minus.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.io.InputStream

class ImageCacheFileTest {

    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun aWrittenPictureIsCachedWhole() {
        val file = File(folder.root, "images/part_1")
        assertFalse(MessageImageFetcher.isCached(file))
        MessageImageFetcher.writeCache(file, "picture".byteInputStream())
        assertTrue(MessageImageFetcher.isCached(file))
        assertEquals("picture", file.readText())
        assertEquals("no temporary file may stay", listOf(file.name), file.parentFile!!.list()!!.toList())
    }

    @Test
    fun aBrokenReadLeavesNothingBehind() {
        val file = File(folder.root, "images/part_2")
        val broken = object : InputStream() {
            private var sent = 0
            override fun read(): Int = if (sent++ < 3) 1 else throw IOException("gone")
        }
        try {
            MessageImageFetcher.writeCache(file, broken)
            fail("the failure must reach the caller")
        } catch (_: IOException) {
        }
        assertFalse(MessageImageFetcher.isCached(file))
        assertEquals(0, file.parentFile!!.list()!!.size)
    }

    @Test
    fun aFailedMoveReachesTheCaller() {
        val file = File(folder.root, "images/part_3")
        File(file, "in the way").mkdirs()
        try {
            MessageImageFetcher.writeCache(file, "picture".byteInputStream())
            fail("the failure must reach the caller")
        } catch (_: IOException) {
        }
        assertEquals("no temporary file may stay", listOf(file.name), file.parentFile!!.list()!!.toList())
    }

    @Test
    fun anEmptyFileIsNotCached() {
        assertFalse(MessageImageFetcher.isCached(folder.newFile()))
    }
}
