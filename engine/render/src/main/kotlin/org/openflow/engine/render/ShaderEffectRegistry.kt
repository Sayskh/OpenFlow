package org.openflow.engine.render

import org.openflow.core.model.Effect
import org.openflow.core.plugin.ParameterDefinition
import org.openflow.core.plugin.PluginManifest
import org.openflow.core.plugin.PluginRegistry
import org.openflow.core.plugin.PluginType

enum class GlslVersion {
    ES2,
    ES3
}

/**
 * Platform-neutral description of a shader effect that can be compiled by
 * [GlShader] or bridged into Media3's GL pipeline.
 */
data class ShaderDescriptor(
    val id: String,
    val vertexSource: String = ShaderEffectRegistry.DEFAULT_VERTEX_SHADER,
    val fragmentSource: String,
    val version: GlslVersion = GlslVersion.ES2,
    val parameters: List<ParameterDefinition> = emptyList()
)

/**
 * Discovers bundled shaders, normalizes their GLSL dialect, and maps
 * [Effect] parameters onto shader uniforms using plugin manifest metadata.
 */
object ShaderEffectRegistry {
    val DEFAULT_VERTEX_SHADER: String = """
        attribute vec4 aPosition;
        attribute vec2 aTexCoord;
        varying vec2 vTexCoord;
        void main() {
            gl_Position = aPosition;
            vTexCoord = aTexCoord;
        }
    """.trimIndent()

    private val defaultPlugins: PluginRegistry by lazy {
        PluginRegistry().apply { discoverBuiltInPlugins() }
    }

    private val builtInEngineShaders = listOf(
        "color_adjust",
        "composite_blend",
        "radial_blur",
        "shake_warp"
    )

    fun builtInDescriptors(
        pluginRegistry: PluginRegistry = defaultPlugins
    ): List<ShaderDescriptor> {
        val engineDescriptors = builtInEngineShaders.mapNotNull { id ->
            loadResource("/shaders/$id.frag")?.let { fragment ->
                ShaderDescriptor(
                    id = id,
                    fragmentSource = normalizeFragmentSource(fragment)
                )
            }
        }
        val pluginDescriptors = pluginRegistry.plugins.value
            .filter { it.type == PluginType.ShaderEffect }
            .mapNotNull { manifest ->
                val source = pluginRegistry.getShaderSource(manifest.id) ?: return@mapNotNull null
                descriptorFor(manifest, source)
            }
        return engineDescriptors + pluginDescriptors
    }

    fun descriptorFor(manifest: PluginManifest, fragmentSource: String): ShaderDescriptor =
        ShaderDescriptor(
            id = manifest.id,
            fragmentSource = normalizeFragmentSource(fragmentSource),
            parameters = manifest.parameters
        )

    fun normalizeFragmentSource(source: String): String {
        var normalized = source.replace(Regex("""(?m)^\s*#version[^\n]*\n?"""), "")
        val outVariable = Regex("""out\s+vec4\s+(\w+)\s*;""")
            .find(normalized)
            ?.groupValues
            ?.getOrNull(1)
        normalized = normalized.replace(Regex("""(?m)^\s*out\s+vec4\s+\w+\s*;\s*"""), "")
        normalized = normalized.replace(Regex("""(?m)^\s*in\s+"""), "varying ")
        normalized = normalized.replace(Regex("""\btexture\s*\("""), "texture2D(")
        if (outVariable != null) {
            normalized = normalized.replace(Regex("""\b${Regex.escape(outVariable)}\b"""), "gl_FragColor")
        }
        return normalized.trim()
    }

    fun uniformsFor(
        effect: Effect,
        pluginRegistry: PluginRegistry = defaultPlugins
    ): Map<String, Float> {
        val manifest = pluginRegistry.getPlugin(effect.id)
        if (manifest == null || manifest.parameters.isEmpty()) {
            return effect.parameters
        }
        return resolveUniforms(manifest, effect.parameters)
    }

    fun resolveUniforms(
        manifest: PluginManifest,
        parameters: Map<String, Float>
    ): Map<String, Float> {
        val resolved = linkedMapOf<String, Float>()
        for (definition in manifest.parameters) {
            val raw = parameters[definition.key] ?: definition.default ?: continue
            val min = definition.min
            val max = definition.max
            val clamped = when {
                min != null && max != null -> raw.coerceIn(min, max)
                min != null -> raw.coerceAtLeast(min)
                max != null -> raw.coerceAtMost(max)
                else -> raw
            }
            resolved[definition.key] = clamped
        }
        return resolved
    }

    private fun loadResource(path: String): String? =
        ShaderEffectRegistry::class.java.getResourceAsStream(path)
            ?.bufferedReader()
            ?.use { it.readText() }
}
