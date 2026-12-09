package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.opengl.GLES11Ext
import android.opengl.GLES30
import android.opengl.GLUtils
import android.util.Log
import com.example.shader.ShaderLibrary
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.random.Random

class GlShaderEngine(private val context: Context) {

  private val quadVertices =
    floatArrayOf(
      -1f, -1f, 0f, 0f,
      1f, -1f, 1f, 0f,
      -1f, 1f, 0f, 1f,
      1f, 1f, 1f, 1f,
    )

  private val vertexBuffer: FloatBuffer =
    ByteBuffer.allocateDirect(quadVertices.size * 4)
      .order(ByteOrder.nativeOrder())
      .asFloatBuffer()
      .put(quadVertices)
      .apply { position(0) }

  private val compiledPrograms = mutableMapOf<String, Int>()
  private var passthroughProgram = 0
  private var oesBlitProgram = 0
  private var pipCompositeProgram = 0
  private var alphaBlendProgram = 0
  private var textGlowGodraysProgram = 0
  private var noiseTextureId = 0

  private var fboWidth = 0
  private var fboHeight = 0
  private val fboIds = IntArray(3)
  private val fboTextures = IntArray(3)

  fun init() {
    passthroughProgram = compileProgram(BASE_VERTEX_SHADER, PASSTHROUGH_FRAGMENT_SHADER)
    oesBlitProgram = compileProgram(OES_VERTEX_SHADER, OES_FRAGMENT_SHADER)
    pipCompositeProgram = compileProgram(BASE_VERTEX_SHADER, PIP_COMPOSITE_FRAGMENT_SHADER)
    alphaBlendProgram = compileProgram(BASE_VERTEX_SHADER, ALPHA_BLEND_FRAGMENT_SHADER)
    textGlowGodraysProgram = compileProgram(BASE_VERTEX_SHADER, TEXT_GLOW_GODRAYS_FRAGMENT_SHADER)
    noiseTextureId = createNoiseTexture()
  }

  fun ensureFbos(width: Int, height: Int) {
    val w = width.coerceAtLeast(2)
    val h = height.coerceAtLeast(2)
    if (fboWidth == w && fboHeight == h && fboIds[0] != 0) return

    deleteFbos()
    fboWidth = w
    fboHeight = h
    GLES30.glGenFramebuffers(3, fboIds, 0)
    GLES30.glGenTextures(3, fboTextures, 0)

    for (i in 0..2) {
      GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, fboTextures[i])
      GLES30.glTexImage2D(
        GLES30.GL_TEXTURE_2D,
        0,
        GLES30.GL_RGBA,
        w,
        h,
        0,
        GLES30.GL_RGBA,
        GLES30.GL_UNSIGNED_BYTE,
        null,
      )
      GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
      GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
      GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
      GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)

      GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fboIds[i])
      GLES30.glFramebufferTexture2D(
        GLES30.GL_FRAMEBUFFER,
        GLES30.GL_COLOR_ATTACHMENT0,
        GLES30.GL_TEXTURE_2D,
        fboTextures[i],
        0,
      )
    }
    GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
  }

  fun bindFbo(index: Int) {
    GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fboIds[index])
    GLES30.glViewport(0, 0, fboWidth, fboHeight)
  }

  fun getFboTexture(index: Int): Int = fboTextures[index]

  fun drawPassthrough(
    textureId: Int,
    flipY: Boolean = false,
    alpha: Float = 1f,
    scale: Float = 1f,
    offsetX: Float = 0f,
    offsetY: Float = 0f,
    texAspect: Float = 1f,
    canvasAspect: Float = 1f,
    discardZeroAlpha: Boolean = false,
  ) {
    GLES30.glUseProgram(passthroughProgram)
    GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
    GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textureId)
    GLES30.glUniform1i(GLES30.glGetUniformLocation(passthroughProgram, "bitmap"), 0)
    GLES30.glUniform1f(GLES30.glGetUniformLocation(passthroughProgram, "uFlipY"), if (flipY) 1f else 0f)
    GLES30.glUniform1f(GLES30.glGetUniformLocation(passthroughProgram, "uAlpha"), alpha)
    GLES30.glUniform1f(GLES30.glGetUniformLocation(passthroughProgram, "uScale"), scale)
    GLES30.glUniform2f(GLES30.glGetUniformLocation(passthroughProgram, "uOffset"), offsetX, offsetY)
    GLES30.glUniform1f(GLES30.glGetUniformLocation(passthroughProgram, "uTexAspect"), texAspect)
    GLES30.glUniform1f(GLES30.glGetUniformLocation(passthroughProgram, "uCanvasAspect"), canvasAspect)
    GLES30.glUniform1f(
      GLES30.glGetUniformLocation(passthroughProgram, "uDiscardZeroAlpha"),
      if (discardZeroAlpha) 1f else 0f,
    )
    drawQuad(passthroughProgram)
  }

  fun drawOes(
    oesTextureId: Int,
    stMatrix: FloatArray,
    alpha: Float = 1f,
    scale: Float = 1f,
    offsetX: Float = 0f,
    offsetY: Float = 0f,
    texAspect: Float = 1f,
    canvasAspect: Float = 1f,
  ) {
    GLES30.glUseProgram(oesBlitProgram)
    GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
    GLES30.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTextureId)
    GLES30.glUniform1i(GLES30.glGetUniformLocation(oesBlitProgram, "sTexture"), 0)
    GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(oesBlitProgram, "uSTMatrix"), 1, false, stMatrix, 0)
    GLES30.glUniform1f(GLES30.glGetUniformLocation(oesBlitProgram, "uAlpha"), alpha)
    GLES30.glUniform1f(GLES30.glGetUniformLocation(oesBlitProgram, "uScale"), scale)
    GLES30.glUniform2f(GLES30.glGetUniformLocation(oesBlitProgram, "uOffset"), offsetX, offsetY)
    GLES30.glUniform1f(GLES30.glGetUniformLocation(oesBlitProgram, "uTexAspect"), texAspect)
    GLES30.glUniform1f(GLES30.glGetUniformLocation(oesBlitProgram, "uCanvasAspect"), canvasAspect)
    drawQuad(oesBlitProgram)
  }

  fun drawPipOverlay(
    pipTextureId: Int,
    flipY: Boolean,
    posX: Float,
    posY: Float,
    scale: Float,
    rotationDeg: Float,
    opacity: Float,
    cornerRadius: Float,
    borderWidth: Float,
    borderR: Float,
    borderG: Float,
    borderB: Float,
    pipAspect: Float,
    canvasAspect: Float,
    bgRemoveEnabled: Boolean = false,
    bgRemoveMode: Float = 0f,
    bgRemoveThreshold: Float = 0.28f,
    bgRemoveFeather: Float = 0.10f,
  ) {
    GLES30.glEnable(GLES30.GL_BLEND)
    GLES30.glBlendFuncSeparate(
      GLES30.GL_SRC_ALPHA,
      GLES30.GL_ONE_MINUS_SRC_ALPHA,
      GLES30.GL_ONE,
      GLES30.GL_ONE_MINUS_SRC_ALPHA,
    )
    GLES30.glUseProgram(pipCompositeProgram)
    GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
    GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, pipTextureId)
    GLES30.glUniform1i(GLES30.glGetUniformLocation(pipCompositeProgram, "bitmap"), 0)
    GLES30.glUniform1f(GLES30.glGetUniformLocation(pipCompositeProgram, "uFlipY"), if (flipY) 1f else 0f)
    GLES30.glUniform2f(GLES30.glGetUniformLocation(pipCompositeProgram, "uPos"), posX, posY)
    GLES30.glUniform1f(GLES30.glGetUniformLocation(pipCompositeProgram, "uScale"), scale)
    GLES30.glUniform1f(GLES30.glGetUniformLocation(pipCompositeProgram, "uRotRad"), Math.toRadians(rotationDeg.toDouble()).toFloat())
    GLES30.glUniform1f(GLES30.glGetUniformLocation(pipCompositeProgram, "uOpacity"), opacity)
    GLES30.glUniform1f(GLES30.glGetUniformLocation(pipCompositeProgram, "uCornerRadius"), cornerRadius)
    GLES30.glUniform1f(GLES30.glGetUniformLocation(pipCompositeProgram, "uBorderWidth"), borderWidth * 0.002f)
    GLES30.glUniform3f(GLES30.glGetUniformLocation(pipCompositeProgram, "uBorderColor"), borderR, borderG, borderB)
    GLES30.glUniform1f(GLES30.glGetUniformLocation(pipCompositeProgram, "uPipAspect"), pipAspect)
    GLES30.glUniform1f(GLES30.glGetUniformLocation(pipCompositeProgram, "uCanvasAspect"), canvasAspect)
    GLES30.glUniform1f(GLES30.glGetUniformLocation(pipCompositeProgram, "uBgRemoveEnabled"), if (bgRemoveEnabled) 1f else 0f)
    GLES30.glUniform1f(GLES30.glGetUniformLocation(pipCompositeProgram, "uBgRemoveMode"), bgRemoveMode)
    GLES30.glUniform1f(GLES30.glGetUniformLocation(pipCompositeProgram, "uBgRemoveThreshold"), bgRemoveThreshold)
    GLES30.glUniform1f(GLES30.glGetUniformLocation(pipCompositeProgram, "uBgRemoveFeather"), bgRemoveFeather)
    drawQuad(pipCompositeProgram)
    GLES30.glDisable(GLES30.GL_BLEND)
  }

  fun drawAlphaOverlay(textureId: Int, flipY: Boolean = true) {
    GLES30.glEnable(GLES30.GL_BLEND)
    GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
    GLES30.glUseProgram(alphaBlendProgram)
    GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
    GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textureId)
    GLES30.glUniform1i(GLES30.glGetUniformLocation(alphaBlendProgram, "bitmap"), 0)
    GLES30.glUniform1f(GLES30.glGetUniformLocation(alphaBlendProgram, "uFlipY"), if (flipY) 1f else 0f)
    drawQuad(alphaBlendProgram)
    GLES30.glDisable(GLES30.GL_BLEND)
  }

  fun drawTextGlowGodrays(
    textureId: Int,
    width: Int,
    height: Int,
    centerX: Float,
    centerY: Float,
    glowEnabled: Boolean,
    glowIntensity: Float,
    glowR: Float,
    glowG: Float,
    glowB: Float,
    godraysEnabled: Boolean,
    godraysIntensity: Float,
    godraysLength: Float,
    godraysDecay: Float,
  ) {
    if (textGlowGodraysProgram == 0) {
      drawAlphaOverlay(textureId, flipY = true)
      return
    }
    GLES30.glEnable(GLES30.GL_BLEND)
    GLES30.glBlendFunc(GLES30.GL_ONE, GLES30.GL_ONE_MINUS_SRC_ALPHA)
    GLES30.glUseProgram(textGlowGodraysProgram)
    GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
    GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textureId)
    GLES30.glUniform1i(GLES30.glGetUniformLocation(textGlowGodraysProgram, "bitmap"), 0)
    GLES30.glUniform2f(GLES30.glGetUniformLocation(textGlowGodraysProgram, "openfl_TextureSize"), width.toFloat(), height.toFloat())
    GLES30.glUniform2f(GLES30.glGetUniformLocation(textGlowGodraysProgram, "uCenter"), centerX, 1f - centerY)
    GLES30.glUniform1f(GLES30.glGetUniformLocation(textGlowGodraysProgram, "uGlowEnabled"), if (glowEnabled) 1f else 0f)
    GLES30.glUniform1f(GLES30.glGetUniformLocation(textGlowGodraysProgram, "uGlowIntensity"), glowIntensity)
    GLES30.glUniform3f(GLES30.glGetUniformLocation(textGlowGodraysProgram, "uGlowColor"), glowR, glowG, glowB)
    GLES30.glUniform1f(GLES30.glGetUniformLocation(textGlowGodraysProgram, "uGodraysEnabled"), if (godraysEnabled) 1f else 0f)
    GLES30.glUniform1f(GLES30.glGetUniformLocation(textGlowGodraysProgram, "uGodraysIntensity"), godraysIntensity)
    GLES30.glUniform1f(GLES30.glGetUniformLocation(textGlowGodraysProgram, "uGodraysLength"), godraysLength)
    GLES30.glUniform1f(GLES30.glGetUniformLocation(textGlowGodraysProgram, "uGodraysDecay"), godraysDecay)
    drawQuad(textGlowGodraysProgram)
    GLES30.glDisable(GLES30.GL_BLEND)
  }

  private fun getOrCompileShaderProgram(shaderId: String): Int {
    compiledPrograms[shaderId]?.let { return it }
    val spec = ShaderLibrary.get(shaderId)
    val prog =
      try {
        val fragSrc = context.assets.open(spec.assetFile).bufferedReader().use { it.readText() }
        compileProgram(BASE_VERTEX_SHADER, fragSrc)
      } catch (e: Exception) {
        Log.e("GlShaderEngine", "Failed to load/compile shader: $shaderId", e)
        0
      }
    if (prog == 0) {
      Log.e("GlShaderEngine", "Failed to compile shader: $shaderId")
    }
    compiledPrograms[shaderId] = prog
    return prog
  }

  fun applyShaderPass(
    shaderId: String,
    inputTextureId: Int,
    width: Int,
    height: Int,
    iTimeSec: Float,
    effectMix: Float,
    params: Map<String, Float>,
  ) {
    val program = getOrCompileShaderProgram(shaderId)
    if (program == 0) {
      drawPassthrough(inputTextureId)
      return
    }
    GLES30.glUseProgram(program)

    GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
    GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, inputTextureId)
    GLES30.glUniform1i(GLES30.glGetUniformLocation(program, "bitmap"), 0)

    val iChannel1Loc = GLES30.glGetUniformLocation(program, "iChannel1")
    if (iChannel1Loc >= 0) {
      GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
      GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, noiseTextureId)
      GLES30.glUniform1i(iChannel1Loc, 1)
    }

    val texSizeLoc = GLES30.glGetUniformLocation(program, "openfl_TextureSize")
    if (texSizeLoc >= 0) GLES30.glUniform2f(texSizeLoc, width.toFloat(), height.toFloat())

    val timeLoc = GLES30.glGetUniformLocation(program, "iTime")
    if (timeLoc >= 0) GLES30.glUniform1f(timeLoc, iTimeSec)

    val mixLoc = GLES30.glGetUniformLocation(program, "uEffectMix")
    if (mixLoc >= 0) GLES30.glUniform1f(mixLoc, effectMix)

    val spec = ShaderLibrary.get(shaderId)
    for (p in spec.params) {
      val loc = GLES30.glGetUniformLocation(program, p.key)
      if (loc >= 0) {
        GLES30.glUniform1f(loc, params[p.key] ?: p.defaultValue)
      }
    }

    drawQuad(program)
  }

  private fun drawQuad(program: Int) {
    val posLoc = GLES30.glGetAttribLocation(program, "aPosition")
    val texLoc = GLES30.glGetAttribLocation(program, "aTexCoord")

    vertexBuffer.position(0)
    if (posLoc >= 0) {
      GLES30.glEnableVertexAttribArray(posLoc)
      GLES30.glVertexAttribPointer(posLoc, 2, GLES30.GL_FLOAT, false, 16, vertexBuffer)
    }
    vertexBuffer.position(2)
    if (texLoc >= 0) {
      GLES30.glEnableVertexAttribArray(texLoc)
      GLES30.glVertexAttribPointer(texLoc, 2, GLES30.GL_FLOAT, false, 16, vertexBuffer)
    }

    GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)

    if (posLoc >= 0) GLES30.glDisableVertexAttribArray(posLoc)
    if (texLoc >= 0) GLES30.glDisableVertexAttribArray(texLoc)
  }

  fun uploadBitmapTexture(bitmap: Bitmap, existingTexId: Int = 0): Int {
    val texId =
      if (existingTexId != 0) existingTexId
      else {
        val ids = IntArray(1)
        GLES30.glGenTextures(1, ids, 0)
        ids[0]
      }
    GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texId)
    GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
    GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
    GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
    GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
    GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bitmap, 0)
    return texId
  }

  private fun createNoiseTexture(): Int {
    val size = 256
    val buf = ByteBuffer.allocateDirect(size * size * 4)
    val rng = Random(1337)
    for (i in 0 until size * size * 4) {
      buf.put(rng.nextInt(256).toByte())
    }
    buf.position(0)
    val ids = IntArray(1)
    GLES30.glGenTextures(1, ids, 0)
    GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, ids[0])
    GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
    GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
    GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_REPEAT)
    GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_REPEAT)
    GLES30.glTexImage2D(
      GLES30.GL_TEXTURE_2D,
      0,
      GLES30.GL_RGBA,
      size,
      size,
      0,
      GLES30.GL_RGBA,
      GLES30.GL_UNSIGNED_BYTE,
      buf,
    )
    return ids[0]
  }

  private fun compileProgram(vertexSrc: String, fragmentSrc: String): Int {
    val vs = compileShader(GLES30.GL_VERTEX_SHADER, vertexSrc)
    val fs = compileShader(GLES30.GL_FRAGMENT_SHADER, fragmentSrc)
    if (vs == 0 || fs == 0) return 0
    val prog = GLES30.glCreateProgram()
    GLES30.glAttachShader(prog, vs)
    GLES30.glAttachShader(prog, fs)
    GLES30.glLinkProgram(prog)
    val linked = IntArray(1)
    GLES30.glGetProgramiv(prog, GLES30.GL_LINK_STATUS, linked, 0)
    GLES30.glDeleteShader(vs)
    GLES30.glDeleteShader(fs)
    if (linked[0] == 0) {
      Log.e("GlShaderEngine", "Link failed: ${GLES30.glGetProgramInfoLog(prog)}")
      GLES30.glDeleteProgram(prog)
      return 0
    }
    return prog
  }

  private fun compileShader(type: Int, src: String): Int {
    val shader = GLES30.glCreateShader(type)
    GLES30.glShaderSource(shader, src)
    GLES30.glCompileShader(shader)
    val compiled = IntArray(1)
    GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, compiled, 0)
    if (compiled[0] == 0) {
      Log.e("GlShaderEngine", "Compile failed: ${GLES30.glGetShaderInfoLog(shader)}")
      GLES30.glDeleteShader(shader)
      return 0
    }
    return shader
  }

  private fun deleteFbos() {
    if (fboIds[0] != 0) GLES30.glDeleteFramebuffers(3, fboIds, 0)
    if (fboTextures[0] != 0) GLES30.glDeleteTextures(3, fboTextures, 0)
    fboIds[0] = 0; fboIds[1] = 0; fboIds[2] = 0
    fboTextures[0] = 0; fboTextures[1] = 0; fboTextures[2] = 0
  }

  fun release() {
    deleteFbos()
    compiledPrograms.values.forEach { if (it != 0) GLES30.glDeleteProgram(it) }
    compiledPrograms.clear()
    if (passthroughProgram != 0) GLES30.glDeleteProgram(passthroughProgram)
    if (oesBlitProgram != 0) GLES30.glDeleteProgram(oesBlitProgram)
    if (pipCompositeProgram != 0) GLES30.glDeleteProgram(pipCompositeProgram)
    if (alphaBlendProgram != 0) GLES30.glDeleteProgram(alphaBlendProgram)
    if (textGlowGodraysProgram != 0) GLES30.glDeleteProgram(textGlowGodraysProgram)
    if (noiseTextureId != 0) GLES30.glDeleteTextures(1, intArrayOf(noiseTextureId), 0)
  }

  companion object {
    private const val BASE_VERTEX_SHADER = """#version 300 es
      in vec2 aPosition;
      in vec2 aTexCoord;
      out vec2 vTexCoord;
      void main() {
          gl_Position = vec4(aPosition, 0.0, 1.0);
          vTexCoord = aTexCoord;
      }
    """

    private const val OES_VERTEX_SHADER = """#version 300 es
      in vec2 aPosition;
      in vec2 aTexCoord;
      uniform mat4 uSTMatrix;
      out vec2 vTexCoord;
      void main() {
          gl_Position = vec4(aPosition, 0.0, 1.0);
          vTexCoord = (uSTMatrix * vec4(aTexCoord, 0.0, 1.0)).xy;
      }
    """

    private const val PASSTHROUGH_FRAGMENT_SHADER = """#version 300 es
      precision highp float;
      in vec2 vTexCoord;
      uniform sampler2D bitmap;
      uniform float uFlipY;
      uniform float uAlpha;
      uniform float uScale;
      uniform vec2 uOffset;
      uniform float uTexAspect;
      uniform float uCanvasAspect;
      uniform float uDiscardZeroAlpha;
      out vec4 fragColor;
      void main() {
          vec2 uv = vTexCoord;
          if (uFlipY > 0.5) uv.y = 1.0 - uv.y;
          vec2 p = uv - 0.5 - uOffset;
          if (uTexAspect > uCanvasAspect) {
              p.x *= uCanvasAspect / max(uTexAspect, 0.001);
          } else {
              p.y *= uTexAspect / max(uCanvasAspect, 0.001);
          }
          p /= max(uScale, 0.01);
          vec2 sampleUV = p + 0.5;
          if (sampleUV.x < 0.0 || sampleUV.x > 1.0 || sampleUV.y < 0.0 || sampleUV.y > 1.0) {
              fragColor = vec4(0.0);
              return;
          }
          vec4 c = texture(bitmap, sampleUV);
          float outA = c.a * uAlpha;
          if (uDiscardZeroAlpha > 0.5 && outA <= 0.002) {
              discard;
          }
          fragColor = vec4(c.rgb, outA);
      }
    """

    private const val OES_FRAGMENT_SHADER = """#version 300 es
      #extension GL_OES_EGL_image_external_essl3 : require
      precision highp float;
      in vec2 vTexCoord;
      uniform samplerExternalOES sTexture;
      uniform float uAlpha;
      uniform float uScale;
      uniform vec2 uOffset;
      uniform float uTexAspect;
      uniform float uCanvasAspect;
      out vec4 fragColor;
      void main() {
          vec2 p = vTexCoord - 0.5 - uOffset;
          if (uTexAspect > uCanvasAspect) {
              p.x *= uCanvasAspect / max(uTexAspect, 0.001);
          } else {
              p.y *= uTexAspect / max(uCanvasAspect, 0.001);
          }
          p /= max(uScale, 0.01);
          vec2 sampleUV = p + 0.5;
          if (sampleUV.x < 0.0 || sampleUV.x > 1.0 || sampleUV.y < 0.0 || sampleUV.y > 1.0) {
              fragColor = vec4(0.0);
              return;
          }
          vec4 c = texture(sTexture, sampleUV);
          fragColor = vec4(c.rgb, c.a * uAlpha);
      }
    """

    private const val PIP_COMPOSITE_FRAGMENT_SHADER = """#version 300 es
      precision highp float;
      in vec2 vTexCoord;
      uniform sampler2D bitmap;
      uniform float uFlipY;
      uniform vec2 uPos;
      uniform float uScale;
      uniform float uRotRad;
      uniform float uOpacity;
      uniform float uCornerRadius;
      uniform float uBorderWidth;
      uniform vec3 uBorderColor;
      uniform float uPipAspect;
      uniform float uCanvasAspect;
      uniform float uBgRemoveEnabled;
      uniform float uBgRemoveMode;
      uniform float uBgRemoveThreshold;
      uniform float uBgRemoveFeather;
      out vec4 fragColor;

      float roundedBoxSDF(vec2 p, vec2 b, float r) {
          vec2 q = abs(p) - b + r;
          return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
      }

      void main() {
          vec2 center = vec2(uPos.x, 1.0 - uPos.y);
          vec2 d = vTexCoord - center;
          d.x *= uCanvasAspect;

          float c = cos(uRotRad);
          float s = sin(uRotRad);
          d = vec2(d.x * c - d.y * s, d.x * s + d.y * c);

          float halfW = 0.5 * uScale * min(uCanvasAspect, 1.0) * max(uPipAspect, 0.25);
          float halfH = 0.5 * uScale * min(uCanvasAspect, 1.0);
          if (uPipAspect > 1.0) {
              halfW = 0.5 * uScale * uCanvasAspect;
              halfH = halfW / uPipAspect;
          } else {
              halfH = 0.5 * uScale;
              halfW = halfH * uPipAspect;
          }

          vec2 halfSize = vec2(halfW, halfH);
          float r = clamp(uCornerRadius, 0.0, 0.5) * min(halfSize.x, halfSize.y) * 2.0;
          float dist = roundedBoxSDF(d, halfSize, r);

          if (dist > uBorderWidth) {
              discard;
          }
          if (dist > 0.0) {
              fragColor = vec4(uBorderColor, uOpacity);
              return;
          }
          vec2 pipUV = (d / (halfSize * 2.0)) + 0.5;
          if (uFlipY > 0.5) pipUV.y = 1.0 - pipUV.y;
          vec4 tex = texture(bitmap, clamp(pipUV, 0.0, 1.0));
          vec3 outRgb = tex.rgb;
          float keyAlpha = 1.0;

          if (uBgRemoveEnabled > 0.5) {
              float thr = clamp(uBgRemoveThreshold, 0.03, 0.90);
              float fth = clamp(uBgRemoveFeather, 0.01, 0.40);
              if (uBgRemoveMode < 0.5) {
                  vec3 c0 = texture(bitmap, vec2(0.02, 0.02)).rgb;
                  vec3 c1 = texture(bitmap, vec2(0.98, 0.02)).rgb;
                  vec3 c2 = texture(bitmap, vec2(0.02, 0.98)).rgb;
                  vec3 c3 = texture(bitmap, vec2(0.98, 0.98)).rgb;
                  vec3 c4 = texture(bitmap, vec2(0.50, 0.02)).rgb;
                  vec3 c5 = texture(bitmap, vec2(0.50, 0.98)).rgb;
                  float minD = min(
                      min(distance(tex.rgb, c0), distance(tex.rgb, c1)),
                      min(min(distance(tex.rgb, c2), distance(tex.rgb, c3)),
                          min(distance(tex.rgb, c4), distance(tex.rgb, c5)))
                  );
                  float normD = minD / 1.73205;
                  keyAlpha = smoothstep(thr * 0.55, thr * 0.55 + fth, normD);
              } else if (uBgRemoveMode < 1.5) {
                  float lum = max(dot(tex.rgb, vec3(0.299, 0.587, 0.114)), max(tex.r, max(tex.g, tex.b)) * 0.85);
                  keyAlpha = smoothstep(thr * 0.45, thr * 0.45 + fth, lum);
              } else if (uBgRemoveMode < 2.5) {
                  float minCh = min(tex.r, min(tex.g, tex.b));
                  float maxCh = max(tex.r, max(tex.g, tex.b));
                  float score = max(1.0 - minCh, (maxCh - minCh) * 1.4);
                  keyAlpha = smoothstep(thr * 0.45, thr * 0.45 + fth, score);
              } else {
                  float greenExcess = tex.g - max(tex.r, tex.b);
                  keyAlpha = 1.0 - smoothstep(thr * 0.35 - fth * 0.4, thr * 0.35 + fth * 0.6, greenExcess);
                  float maxRB = max(tex.r, tex.b);
                  if (outRgb.g > maxRB) {
                      outRgb.g = mix(outRgb.g, maxRB, clamp(1.0 - keyAlpha + 0.35, 0.0, 1.0));
                  }
              }
          }

          float finalA = tex.a * uOpacity * keyAlpha;
          if (finalA <= 0.002) {
              discard;
          }
          fragColor = vec4(outRgb, finalA);
      }
    """

    private const val ALPHA_BLEND_FRAGMENT_SHADER = """#version 300 es
      precision highp float;
      in vec2 vTexCoord;
      uniform sampler2D bitmap;
      uniform float uFlipY;
      out vec4 fragColor;
      void main() {
          vec2 uv = vTexCoord;
          if (uFlipY > 0.5) uv.y = 1.0 - uv.y;
          fragColor = texture(bitmap, uv);
      }
    """

    private const val TEXT_GLOW_GODRAYS_FRAGMENT_SHADER = """#version 300 es
      precision highp float;
      in vec2 vTexCoord;
      uniform sampler2D bitmap;
      uniform vec2 openfl_TextureSize;
      uniform vec2 uCenter;
      uniform float uGlowEnabled;
      uniform float uGlowIntensity;
      uniform vec3 uGlowColor;
      uniform float uGodraysEnabled;
      uniform float uGodraysIntensity;
      uniform float uGodraysLength;
      uniform float uGodraysDecay;
      out vec4 fragColor;

      void main() {
          vec2 uv = vTexCoord;
          vec2 sampleUV = vec2(uv.x, 1.0 - uv.y);
          vec4 base = texture(bitmap, sampleUV);

          vec3 totalGlow = vec3(0.0);
          float glowAlphaAccum = 0.0;

          if (uGlowEnabled > 0.5) {
              vec2 px = 1.0 / max(openfl_TextureSize, vec2(1.0));
              vec4 sum = vec4(0.0);
              for (int r = 1; r <= 3; r++) {
                  float rad = float(r) * (4.5 + uGlowIntensity * 3.5);
                  float w = 1.0 / float(r);
                  for (int a = 0; a < 12; a++) {
                      float ang = float(a) * 0.52359877;
                      vec2 off = vec2(cos(ang), sin(ang)) * px * rad;
                      vec4 s = texture(bitmap, clamp(sampleUV + off, 0.0, 1.0));
                      sum += vec4(s.rgb * s.a, s.a) * w;
                  }
              }
              sum /= 22.0;
              vec3 bloomTint = mix(sum.rgb, uGlowColor * sum.a, 0.55);
              totalGlow += bloomTint * (uGlowIntensity * 1.45);
              glowAlphaAccum = clamp(sum.a * (0.45 + uGlowIntensity * 0.55), 0.0, 1.0);
          }

          vec3 raysRgb = vec3(0.0);
          float raysAlpha = 0.0;
          if (uGodraysEnabled > 0.5) {
              const int NSAMPLES = 36;
              vec2 tc = uv;
              vec2 delta = (tc - uCenter) * (uGodraysLength / float(NSAMPLES));
              float illum = 1.0;
              vec3 accRgb = vec3(0.0);
              float accA = 0.0;
              float decayClamped = clamp(uGodraysDecay, 0.80, 0.985);
              for (int i = 0; i < NSAMPLES; i++) {
                  tc -= delta;
                  if (tc.x >= 0.0 && tc.x <= 1.0 && tc.y >= 0.0 && tc.y <= 1.0) {
                      vec4 s = texture(bitmap, vec2(tc.x, 1.0 - tc.y));
                      float w = illum * (uGodraysIntensity * 0.16);
                      accRgb += s.rgb * s.a * w;
                      accA += s.a * w;
                  }
                  illum *= decayClamped;
              }
              raysRgb = mix(accRgb, uGlowColor * accA, 0.45);
              raysAlpha = clamp(accA, 0.0, 1.0);
          }

          vec3 coreRgb = base.rgb * base.a;
          if (uGlowEnabled > 0.5 && base.a > 0.05) {
              coreRgb += uGlowColor * base.a * clamp((uGlowIntensity - 0.3) * 0.40, 0.0, 0.85);
          }
          vec3 finalRgb = clamp(coreRgb + totalGlow + raysRgb, 0.0, 1.0);
          float finalA = clamp(max(base.a, max(glowAlphaAccum, raysAlpha)), 0.0, 1.0);
          fragColor = vec4(finalRgb, finalA);
      }
    """
  }
}
