package org.openflow.editor

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.openflow.core.model.Project
import java.io.File

/**
 * Persists the active project at <directory>/active_project.json and keeps a
 * project library file per project at <directory>/project_<id>.json.
 */
class ProjectRepository(private val directory: File) {

    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

    val projectFile: File
        get() = File(directory, ACTIVE_FILE_NAME)

    fun load(): Project? {
        return runCatching {
            val file = projectFile
            if (!file.exists() || !file.isFile) return null
            json.decodeFromString<Project>(file.readText())
        }.getOrNull()
    }

    fun load(projectId: String): Project? {
        return runCatching {
            val file = projectFileFor(projectId)
            if (file.exists() && file.isFile) {
                json.decodeFromString<Project>(file.readText())
            } else {
                load()?.takeIf { it.id == projectId }
            }
        }.getOrNull()
    }

    fun list(): List<Project> {
        return runCatching {
            if (!directory.exists()) return emptyList()
            val files = buildList {
                directory.listFiles { file ->
                    file.isFile && (file.name == ACTIVE_FILE_NAME || file.name.startsWith(PROJECT_PREFIX))
                }?.sortedByDescending { it.lastModified() }?.let { addAll(it) }
            }
            files.mapNotNull { file ->
                runCatching { json.decodeFromString<Project>(file.readText()) }.getOrNull()
            }.distinctBy { it.id }
        }.getOrDefault(emptyList())
    }

    fun save(project: Project): Boolean {
        return runCatching {
            directory.mkdirs()
            val encoded = json.encodeToString(project)
            projectFile.writeText(encoded)
            projectFileFor(project.id).writeText(encoded)
            true
        }.getOrDefault(false)
    }

    fun delete(): Boolean {
        return runCatching {
            val file = projectFile
            !file.exists() || file.delete()
        }.getOrDefault(false)
    }

    fun delete(projectId: String): Boolean {
        return runCatching {
            val removedLibraryFile = projectFileFor(projectId).let { file ->
                !file.exists() || file.delete()
            }
            val active = load()
            val removedActive = if (active?.id == projectId) delete() else true
            removedLibraryFile && removedActive
        }.getOrDefault(false)
    }

    fun activate(project: Project): Boolean = save(project)

    private fun projectFileFor(projectId: String): File {
        val safeId = projectId.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return File(directory, "$PROJECT_PREFIX$safeId.json")
    }

    companion object {
        private const val ACTIVE_FILE_NAME = "active_project.json"
        private const val PROJECT_PREFIX = "project_"

        fun forFilesDir(filesDir: File): ProjectRepository {
            return ProjectRepository(File(filesDir, "projects"))
        }
    }
}
