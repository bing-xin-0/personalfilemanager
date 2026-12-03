package com.first.fileexplorer

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class PrivateStorageTest {
    @Test
    fun appPrivateStorageIsWritable() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("com.first.fileexplorer", context.packageName)
        val file = File(context.filesDir, "storage_smoke_test.txt")
        try {
            file.writeText("ok", Charsets.UTF_8)
            assertTrue(file.exists())
            assertEquals("ok", file.readText(Charsets.UTF_8))
        } finally {
            file.delete()
        }
    }
}
