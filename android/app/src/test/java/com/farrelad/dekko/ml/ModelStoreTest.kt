package com.farrelad.dekko.ml

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@RunWith(RobolectricTestRunner::class)
class ModelStoreTest {
    @Test
    fun `resolveModelFile falls back to external models directory and remove cleans it`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = ModelStore(context)
        val model = DermaModel.MOBILENET_V3_SMALL

        val externalModelsDir = File(context.getExternalFilesDir(null), "models").apply { mkdirs() }
        val externalFile = File(externalModelsDir, model.fileName)
        externalFile.writeBytes(byteArrayOf(1, 2, 3, 4))

        assertTrue(store.isInstalled(model))
        assertEquals(externalFile.absolutePath, store.resolveModelFile(model)?.absolutePath)

        assertTrue(store.remove(model))
        assertFalse(store.isInstalled(model))
    }
}
