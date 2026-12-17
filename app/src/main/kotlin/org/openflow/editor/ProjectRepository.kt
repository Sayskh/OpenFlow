package org.openflow.editor

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.openflow.core.model.Project
import java.io.File

/**
 * Persists the active project as JSON at <directory>/active_project.json.
 */
class ProjectRepository(private val directory: File) {

    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

    val projectFile: File
        get() = File(directory, FILE_NAME)

    fun load(): Project? {
        return runCatching {
            val file = projectFile
            if (!file.exists() || !file.isFile) return null
            json.decodeFromString<Project>(file.readText())
        }.getOrNull()
    }

    fun save(project: Project): Boolean {
        return runCatching {
            directory.mkdirs()
            projectFile.writeText(json.encodeToString(project))
            true
        }.getOrDefault(false)
    }

    fun delete(): Boolean {
        return runCatching {
            val file = projectFile
            !file.exists() || file.delete()
        }.getOrDefault(false)
    }

    companion object {
        private const val FILE_NAME = "active_project.json"

        fun forFilesDir(filesDir: File): ProjectRepository {
            return ProjectRepository(File(filesDir, "projects"))
        }
    }
}
