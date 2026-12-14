package fr.daniel.mahjong.data

import android.util.AtomicFile
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Un fichier JSON dans le stockage privé de l'appli. L'écriture est atomique :
 * un arrêt brutal pendant l'écriture laisse l'ancienne version intacte.
 */
class JsonFile<T>(file: File, private val serializer: KSerializer<T>) {
    private val atomic = AtomicFile(file)

    /** Contenu du fichier, ou null s'il est absent ou illisible (version incompatible…). */
    fun read(): T? = runCatching {
        json.decodeFromString(serializer, atomic.readFully().decodeToString())
    }.getOrNull()

    fun write(value: T) {
        val out = atomic.startWrite()
        try {
            out.write(json.encodeToString(serializer, value).encodeToByteArray())
            atomic.finishWrite(out)
        } catch (e: Exception) {
            atomic.failWrite(out)
            throw e
        }
    }

    fun delete() = atomic.delete()

    companion object {
        val json = Json { ignoreUnknownKeys = true }
    }
}
