package org.openflow.engine.render

import org.openflow.core.model.Effect
import org.openflow.core.model.EffectType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ShaderEffectRegistryTest {

    @Test
    fun builtInShadersNormalizeToCompatibleDescriptors() {
        val descriptors = ShaderEffectRegistry.builtInDescriptors()

        assertTrue(descriptors.isNotEmpty(), "Expected built-in shader descriptors")
        assertTrue(descriptors.any { it.id == "vignette" }, "Expected vignette descriptor")
        assertTrue(descriptors.any { it.id == "chromatic_aberration" }, "Expected chromatic descriptor")
        assertTrue(descriptors.any { it.id == "color_adjust" }, "Expected engine color_adjust descriptor")
        val phaseOneEffects = listOf(
            "glow",
            "gaussian_blur",
            "directional_blur",
            "chroma_key",
            "color_balance",
            "color_curves",
            "drop_shadow",
            "bevel",
            "sharpen"
        )
        phaseOneEffects.forEach { id ->
            assertTrue(descriptors.any { it.id == id }, "Expected $id descriptor")
        }

        for (descriptor in descriptors) {
            val fragment = descriptor.fragmentSource
            assertTrue(fragment.isNotBlank(), "${descriptor.id} fragment is blank")
            assertTrue(descriptor.vertexSource.contains("vTexCoord"), "${descriptor.id} vertex lacks vTexCoord")
            assertTrue(descriptor.vertexSource.contains("aTexCoord"), "${descriptor.id} vertex lacks aTexCoord")
            assertTrue(fragment.contains("vTexCoord"), "${descriptor.id} fragment lacks vTexCoord")
            assertTrue(
                Regex("""uniform\s+sampler2D\s+\w+""").containsMatchIn(fragment),
                "${descriptor.id} fragment lacks sampler2D uniform"
            )
            assertTrue(fragment.contains("gl_FragColor"), "${descriptor.id} fragment not normalized to gl_FragColor")
            assertFalse(fragment.contains("#version 300 es"), "${descriptor.id} retains ES3 version directive")
            assertFalse(
                Regex("""\btexture\s*\(""").containsMatchIn(fragment),
                "${descriptor.id} retains ES3 texture() call"
            )
            assertEquals(GlslVersion.ES2, descriptor.version, "${descriptor.id} should normalize to ES2")
        }
    }

    @Test
    fun effectUniformsPreserveDefaultsAndClampRanges() {
        val effect = Effect(
            id = "vignette",
            name = "Vignette",
            type = EffectType.Shader,
            parameters = mapOf("radius" to 2.5f, "softness" to -1.0f)
        )

        val uniforms = ShaderEffectRegistry.uniformsFor(effect)

        assertEquals(1.0f, uniforms["radius"], "Radius should clamp to manifest max")
        assertEquals(0.0f, uniforms["softness"], "Softness should clamp to manifest min")
        assertFalse(uniforms.containsKey("unknown"), "Unknown parameters must not be emitted")
    }

    @Test
    fun effectUniformsUseManifestDefaultsWhenMissing() {
        val effect = Effect(
            id = "vignette",
            name = "Vignette",
            type = EffectType.Shader
        )

        val uniforms = ShaderEffectRegistry.uniformsFor(effect)

        assertEquals(0.75f, uniforms["radius"])
        assertEquals(0.45f, uniforms["softness"])
    }

    @Test
    fun unknownEffectReturnsRawParameters() {
        val effect = Effect(
            id = "custom_effect",
            name = "Custom",
            type = EffectType.Shader,
            parameters = mapOf("gain" to 1.2f)
        )

        assertEquals(mapOf("gain" to 1.2f), ShaderEffectRegistry.uniformsFor(effect))
    }
}
