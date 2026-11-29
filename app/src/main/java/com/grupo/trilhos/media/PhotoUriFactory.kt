package com.grupo.trilhos.media

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

/** Cria um ficheiro vazio e um Uri content:// seguro para a câmara do sistema escrever a foto (Lab 9). */
object PhotoUriFactory {

    fun create(context: Context): Uri {
        val dir = File(context.cacheDir, "photos").apply { mkdirs() }
        val file = File(dir, "photo_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }
}
