package com.skarif.kairos.online

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.ByteArrayDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSourceUtil
import androidx.media3.datasource.DataSpec
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PiecesDataSourceTest {
    private val file = ByteArray(2500) { (it * 7).toByte() }
    private val asked = mutableListOf<Pair<Long, Long>>()
    private val source = PiecesDataSource(object : DataSource by ByteArrayDataSource(file) {
        private val real = ByteArrayDataSource(file)
        override fun open(dataSpec: DataSpec): Long { asked += dataSpec.position to dataSpec.length; return real.open(dataSpec) }
        override fun read(buffer: ByteArray, offset: Int, length: Int) = real.read(buffer, offset, length)
        override fun close() = real.close()
    }, 1000)

    private fun read(url: String, from: Long, length: Long = C.LENGTH_UNSET.toLong()): Pair<Long, ByteArray> {
        val size = source.open(DataSpec(Uri.parse(url), from, length))
        return (size to DataSourceUtil.readToEnd(source)).also { source.close() }
    }

    @Test fun aSongComesInPieces() {
        val (size, bytes) = read("https://x.test/v?clen=2500&c=1", 0)
        assertEquals(2500L, size)
        assertArrayEquals(file, bytes)
        assertEquals(listOf(0L to 1000L, 1000L to 1000L, 2000L to 500L), asked)
    }

    @Test fun afterASeekItStartsWhereItWasAsked() {
        assertArrayEquals(file.copyOfRange(1300, 2500), read("https://x.test/v?clen=2500", 1300).second)
        assertEquals(listOf(1300L to 1000L, 2300L to 200L), asked)
    }

    @Test fun onlyWhatWasAskedFor() {
        assertArrayEquals(file.copyOfRange(100, 1300), read("https://x.test/v?clen=2500", 100, 1200).second)
        assertEquals(listOf(100L to 1000L, 1100L to 200L), asked)
    }

    @Test fun anUnknownSizeIsOneRequest() {
        assertArrayEquals(file, read("https://x.test/v", 0).second)
        assertEquals(1, asked.size)
    }
}
