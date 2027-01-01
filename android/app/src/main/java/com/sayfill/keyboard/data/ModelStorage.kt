package com.sayfill.keyboard.data

import android.content.Context
import java.io.File

class ModelStorage(context: Context) {
    private val appContext = context.applicationContext
    private val modelsDir: File
        get() = File(appContext.filesDir, "models").also { if (!it.exists()) it.mkdirs() }

    fun pathForFile(fileName: String): File = File(modelsDir, fileName)

    fun packPath(pack: PackSpec): File = pathForFile(pack.file)

    fun vadPath(): File = pathForFile(HELPER_VAD_FILE)

    fun paraPath(): File = pathForFile(HELPER_PARA_FILE)

    fun isPackInstalled(pack: PackSpec): Boolean = packPath(pack).let { it.isFile && it.length() > 0L }

    fun isVadInstalled(): Boolean = vadPath().let { it.isFile && it.length() > 0L }

    fun isParaInstalled(): Boolean = paraPath().let { it.isFile && it.length() > 0L }

    fun isPackReady(pack: PackSpec): Boolean = isPackInstalled(pack) && isVadInstalled()

    fun installedPacks(catalog: ModelCatalog): List<PackSpec> = catalog.packs.values.filter { isPackInstalled(it) }

    fun installedBytes(catalog: ModelCatalog): Long = installedPacks(catalog).sumOf { packPath(it).length() }

    fun deletePack(pack: PackSpec) {
        packPath(pack).delete()
        pathForFile(pack.file + ".part").delete()
        pathForFile(pack.file + ".gz.part").delete()
    }

    fun deleteAllPacks(catalog: ModelCatalog) {
        catalog.packs.values.forEach { deletePack(it) }
    }

    companion object {
        const val HELPER_VAD_FILE = "silero_vad.onnx"
        const val HELPER_PARA_FILE = "tinypar.tpar"
        const val HELPER_LID_FILE = "tinylid.bin"
    }
}
