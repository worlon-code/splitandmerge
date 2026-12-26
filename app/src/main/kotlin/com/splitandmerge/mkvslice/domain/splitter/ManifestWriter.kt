package com.splitandmerge.mkvslice.domain.splitter

import android.content.Context
import androidx.documentfile.provider.DocumentFile
import com.splitandmerge.mkvslice.domain.model.Manifest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject

class ManifestWriter @Inject constructor(
    @dagger.hilt.android.qualifiers.ApplicationContext private val context: Context
) {
    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
    }

    /**
     * Serializes the [manifest] to JSON and writes it to `<baseName>.split.json` inside [dir].
     * A folder within the output folder can't be found again by its address, so it is passed as it is.
     */
    suspend fun writeManifest(dir: DocumentFile, baseName: String, manifest: Manifest): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val filename = "$baseName.split.json"
            val jsonString = json.encodeToString(manifest)
            
            if (dir.uri.scheme == "file") {
                // Direct file operations for file:// URIs
                java.io.File(dir.uri.path!!, filename).writeText(jsonString, Charsets.UTF_8)
                return@withContext Result.success(Unit)
            }
            
            // Delete if already exists (SAF)
            dir.findFile(filename)?.delete()
            
            val file = dir.createFile("application/json", filename)
                ?: return@withContext Result.failure(Exception("Could not create manifest file $filename"))
                
            context.contentResolver.openOutputStream(file.uri, "wt")?.use { out ->
                out.write(jsonString.toByteArray(Charsets.UTF_8))
            } ?: return@withContext Result.failure(Exception("Could not open output stream for manifest"))
            
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
