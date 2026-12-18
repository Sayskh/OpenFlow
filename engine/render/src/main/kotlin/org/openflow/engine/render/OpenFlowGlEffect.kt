package org.openflow.engine.render

import android.content.Context
import android.opengl.GLES20
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram

/**
 * Media3 GL effect that applies a normalized OpenFlow shader descriptor.
 */
class OpenFlowGlEffect(
    val descriptor: ShaderDescriptor,
    val uniforms: Map<String, Float> = emptyMap()
) : GlEffect {
    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram =
        OpenFlowGlShaderProgram(context, descriptor, uniforms, useHdr)
}

private class OpenFlowGlShaderProgram(
    private val context: Context,
    private val descriptor: ShaderDescriptor,
    private val uniforms: Map<String, Float>,
    useHdr: Boolean
) : BaseGlShaderProgram(useHdr, 1 /* texturePoolCapacity */) {

    private var glProgram: GlProgram? = null

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        ensureProgram()
        return Size(inputWidth, inputHeight)
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        try {
            val program = ensureProgram()
            program.use()
            GLES20.glDisable(GLES20.GL_BLEND)
            applyUniforms(program, inputTexId)
            program.setBufferAttribute("aPosition", POSITIONS, 4)
            program.setBufferAttribute("aTexCoord", TEX_COORDS, 2)
            program.bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        } catch (error: Exception) {
            throw VideoFrameProcessingException.from(error)
        }
    }

    override fun release() {
        try {
            glProgram?.delete()
        } catch (_: Exception) {
            // Best-effort cleanup during GL teardown.
        }
        glProgram = null
        super.release()
    }

    private fun applyUniforms(program: GlProgram, inputTexId: Int) {
        if (program.getUniformLocation("uTexture") != -1) {
            program.setSamplerTexIdUniform("uTexture", inputTexId, 0)
        }
        for ((name, value) in uniforms) {
            if (program.getUniformLocation(name) != -1) {
                program.setFloatUniform(name, value)
            }
        }
    }

    private fun ensureProgram(): GlProgram {
        glProgram?.let { return it }
        val created = try {
            GlProgram(context, descriptor.vertexSource, descriptor.fragmentSource)
        } catch (error: GlUtil.GlException) {
            throw VideoFrameProcessingException.from(error)
        } catch (error: java.io.IOException) {
            throw VideoFrameProcessingException.from(error)
        }
        glProgram = created
        return created
    }

    private companion object {
        val POSITIONS = floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)
        val TEX_COORDS = floatArrayOf(0f, 0f, 1f, 0f, 0f, 1f, 1f, 1f)
    }
}
