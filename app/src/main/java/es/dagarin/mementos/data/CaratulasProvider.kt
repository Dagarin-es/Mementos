package es.dagarin.mementos.data

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.File
import java.io.FileNotFoundException

/**
 * Las carátulas de la música del móvil, para que las pueda pintar también Android Auto y la notificación.
 * Solo lectura y solo los JPEG de esa carpeta.
 */
class CaratulasProvider : ContentProvider() {
    override fun onCreate() = true

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val nombre = uri.lastPathSegment.orEmpty()
        // /m/…: miniaturas de portadas de internet que la app ha apuntado
        if (mode == "r" && uri.pathSegments.firstOrNull() == "m") {
            if (!Regex("[0-9a-f]{40}\\.jpg").matches(nombre)) throw FileNotFoundException()
            val m = Miniaturas.archivo(context!!, nombre.removeSuffix(".jpg")) ?: throw FileNotFoundException()
            return ParcelFileDescriptor.open(m, ParcelFileDescriptor.MODE_READ_ONLY)
        }
        if (mode != "r" || !Regex("[0-9a-f]{8,64}\\.jpg").matches(nombre)) throw FileNotFoundException()
        val f = File(File(context!!.filesDir, "caratulas"), nombre)
        if (!f.isFile) throw FileNotFoundException()
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun getType(uri: Uri) = "image/jpeg"
    override fun query(uri: Uri, projection: Array<String>?, selection: String?, selectionArgs: Array<String>?, sortOrder: String?): Cursor? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<String>?) = 0
}
