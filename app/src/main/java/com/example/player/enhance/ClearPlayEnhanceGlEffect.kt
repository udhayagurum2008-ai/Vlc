package com.example.player.enhance

import android.content.Context
import android.opengl.GLES20
import android.util.Log
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram
import com.example.domain.enhance.EnhanceShaderParams
import java.util.concurrent.atomic.AtomicReference

/**
 * ClearPlay Real-Time GPU Super-Resolution & Sharpening Effect (Media3 OpenGL ES pipeline).
 *
 * Implements:
 * - Edge-adaptive directional upscaling (EASU-inspired 9-tap gradient filter)
 * - Contrast-adaptive sharpening (CAS/RCAS-inspired halo-free 5-tap sharpen)
 * - Edge-preserving bilateral denoise & dark-gradient debanding
 * - Anime line-art preservation & cinema color controls
 * - Real-time GPU Compare split view (original left / enhanced right)
 *
 * Shader uniforms are pulled lock-free from [paramsRef] every frame on the GL thread so
 * sliders and the Compare split divider move smoothly with zero pipeline rebuilds.
 *
 * Original shader authored for ClearPlay (MIT/Apache compatible).
 */
@UnstableApi
class ClearPlayEnhanceGlEffect(
    private val targetWidth: Int,
    private val targetHeight: Int,
    private val paramsRef: AtomicReference<EnhanceShaderParams>,
    private val onShaderError: (Throwable) -> Unit,
) : GlEffect {

    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return ClearPlayEnhanceShaderProgram(
            useHdr = useHdr,
            targetWidth = targetWidth,
            targetHeight = targetHeight,
            paramsRef = paramsRef,
            onShaderError = onShaderError,
        )
    }

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean = false
}

@UnstableApi
private class ClearPlayEnhanceShaderProgram(
    useHdr: Boolean,
    private val targetWidth: Int,
    private val targetHeight: Int,
    private val paramsRef: AtomicReference<EnhanceShaderParams>,
    private val onShaderError: (Throwable) -> Unit,
) : BaseGlShaderProgram(/* useHighPrecisionColorComponents = */ useHdr, /* texturePoolCapacity = */ 1) {

    private var glProgram: GlProgram? = null
    private var isPassthroughFallback = false
    private var inputWidth = 1
    private var inputHeight = 1
    private var outputWidth = 1
    private var outputHeight = 1

    init {
        glProgram = try {
            GlProgram(VERTEX_SHADER, ENHANCE_FRAGMENT_SHADER)
        } catch (t: Exception) {
            Log.e(TAG, "Primary Enhance shader failed to compile; trying passthrough fallback", t)
            isPassthroughFallback = true
            onShaderError(t)
            try {
                GlProgram(VERTEX_SHADER, PASSTHROUGH_FRAGMENT_SHADER)
            } catch (fallbackErr: Exception) {
                throw VideoFrameProcessingException.from(fallbackErr)
            }
        }
    }

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        this.inputWidth = inputWidth.coerceAtLeast(1)
        this.inputHeight = inputHeight.coerceAtLeast(1)
        val outW = if (targetWidth > 0) targetWidth.coerceAtLeast(this.inputWidth) else this.inputWidth
        val outH = if (targetHeight > 0) targetHeight.coerceAtLeast(this.inputHeight) else this.inputHeight
        this.outputWidth = outW
        this.outputHeight = outH
        return Size(outW, outH)
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        val program = glProgram ?: return
        try {
            program.use()
            program.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
            program.setBufferAttribute(
                "aFramePosition",
                GlUtil.getNormalizedCoordinateBounds(),
                GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE,
            )

            if (!isPassthroughFallback) {
                val p = paramsRef.get()
                program.setFloatUniform("uTexelWidth", 1.0f / inputWidth.toFloat())
                program.setFloatUniform("uTexelHeight", 1.0f / inputHeight.toFloat())
                program.setFloatUniform("uEnabled", if (p.enabled) 1.0f else 0.0f)
                program.setFloatUniform("uEnhanceActive", if (p.enhanceActive) 1.0f else 0.0f)
                program.setFloatUniform("uSharpness", p.sharpness.coerceIn(0f, 1f))
                program.setFloatUniform("uEdgeBoost", p.edgeBoost.coerceIn(0f, 1f))
                program.setFloatUniform("uDenoise", p.denoise.coerceIn(0f, 1f))
                program.setFloatUniform("uDeband", p.deband.coerceIn(0f, 1f))
                program.setFloatUniform("uContrast", p.contrast.coerceIn(0.6f, 1.5f))
                program.setFloatUniform("uSaturation", p.saturation.coerceIn(0.0f, 1.6f))
                program.setFloatUniform("uBrightness", p.brightness.coerceIn(-0.3f, 0.3f))
                program.setFloatUniform("uWarmth", p.warmth.coerceIn(-1.0f, 1.0f))
                program.setFloatUniform("uGamma", p.gamma.coerceIn(0.7f, 1.4f))
                program.setFloatUniform("uDeinterlace", if (p.deinterlace) 1.0f else 0.0f)
                program.setFloatUniform("uHdrToneMap", p.hdrToneMapStrength.coerceIn(0f, 1f))
                program.setFloatUniform("uAnimeLinePreserve", p.animeLinePreserve.coerceIn(0f, 1f))
                program.setFloatUniform("uCompareEnabled", if (p.compareEnabled) 1.0f else 0.0f)
                program.setFloatUniform("uCompareSplitX", p.compareSplitX.coerceIn(0.05f, 0.95f))
                program.setFloatUniform("uSplitLineHalfWidth", (2.0f / outputWidth.toFloat()).coerceIn(0.0012f, 0.004f))
            }

            program.bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            GlUtil.checkGlError()
        } catch (t: Exception) {
            Log.e(TAG, "Enhance drawFrame error", t)
            onShaderError(t)
            throw VideoFrameProcessingException.from(t)
        }
    }

    override fun release() {
        super.release()
        try {
            glProgram?.delete()
            glProgram = null
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException.from(e)
        }
    }

    companion object {
        private const val TAG = "ClearPlayEnhanceGL"

        private const val VERTEX_SHADER = """
            #version 100
            attribute vec4 aFramePosition;
            varying vec2 vTexSamplingCoord;
            void main() {
              gl_Position = aFramePosition;
              vTexSamplingCoord = vec2(aFramePosition.x * 0.5 + 0.5, aFramePosition.y * 0.5 + 0.5);
            }
        """

        private const val PASSTHROUGH_FRAGMENT_SHADER = """
            #version 100
            precision mediump float;
            uniform sampler2D uTexSampler;
            varying vec2 vTexSamplingCoord;
            void main() {
              gl_FragColor = texture2D(uTexSampler, vTexSamplingCoord);
            }
        """

        private const val ENHANCE_FRAGMENT_SHADER = """
            #version 100
            #ifdef GL_FRAGMENT_PRECISION_HIGH
            precision highp float;
            #else
            precision mediump float;
            #endif

            uniform sampler2D uTexSampler;
            uniform float uTexelWidth;
            uniform float uTexelHeight;
            uniform float uEnabled;
            uniform float uEnhanceActive;
            uniform float uSharpness;
            uniform float uEdgeBoost;
            uniform float uDenoise;
            uniform float uDeband;
            uniform float uContrast;
            uniform float uSaturation;
            uniform float uBrightness;
            uniform float uWarmth;
            uniform float uGamma;
            uniform float uDeinterlace;
            uniform float uHdrToneMap;
            uniform float uAnimeLinePreserve;
            uniform float uCompareEnabled;
            uniform float uCompareSplitX;
            uniform float uSplitLineHalfWidth;

            varying vec2 vTexSamplingCoord;

            float calcLuma(vec3 rgb) {
              return dot(rgb, vec3(0.2126, 0.7152, 0.0722));
            }

            float hash12(vec2 p) {
              vec3 p3 = fract(vec3(p.xyx) * 0.1031);
              p3 += dot(p3, p3.yzx + 33.33);
              return fract((p3.x + p3.y) * p3.z);
            }

            vec3 filmicToneMap(vec3 x) {
              // Smooth ACES-inspired highlight roll-off for HDR->SDR mapping
              vec3 mapped = (x * (2.51 * x + 0.03)) / (x * (2.43 * x + 0.59) + 0.14);
              return clamp(mapped, 0.0, 1.0);
            }

            void main() {
              vec4 rawSample = texture2D(uTexSampler, vTexSamplingCoord);

              if (uEnabled < 0.5) {
                gl_FragColor = rawSample;
                return;
              }

              // Real-time GPU Compare split (original left / enhanced right)
              if (uCompareEnabled > 0.5) {
                if (abs(vTexSamplingCoord.x - uCompareSplitX) < uSplitLineHalfWidth) {
                  gl_FragColor = vec4(0.0, 0.898, 1.0, 1.0);
                  return;
                }
                if (vTexSamplingCoord.x < uCompareSplitX) {
                  gl_FragColor = rawSample;
                  return;
                }
              }

              vec2 dx = vec2(uTexelWidth, 0.0);
              vec2 dy = vec2(0.0, uTexelHeight);

              vec3 cC  = rawSample.rgb;
              vec3 cN  = texture2D(uTexSampler, vTexSamplingCoord - dy).rgb;
              vec3 cS  = texture2D(uTexSampler, vTexSamplingCoord + dy).rgb;

              // Optional Deinterlace (vertical 1-2-1 bob/weave blend for interlaced TV/DVD rips)
              if (uDeinterlace > 0.5) {
                cC = 0.5 * cC + 0.25 * (cN + cS);
              }

              vec3 color = cC;

              if (uEnhanceActive > 0.5) {
                vec3 cW  = texture2D(uTexSampler, vTexSamplingCoord - dx).rgb;
                vec3 cE  = texture2D(uTexSampler, vTexSamplingCoord + dx).rgb;
                vec3 cNW = texture2D(uTexSampler, vTexSamplingCoord - dx - dy).rgb;
                vec3 cNE = texture2D(uTexSampler, vTexSamplingCoord + dx - dy).rgb;
                vec3 cSW = texture2D(uTexSampler, vTexSamplingCoord - dx + dy).rgb;
                vec3 cSE = texture2D(uTexSampler, vTexSamplingCoord + dx + dy).rgb;

                // 1. Edge-Preserving Bilateral Denoise
                vec3 baseColor = cC;
                if (uDenoise > 0.01) {
                  float sigma = 38.0;
                  float wN = exp(-dot(cN - cC, cN - cC) * sigma);
                  float wS = exp(-dot(cS - cC, cS - cC) * sigma);
                  float wW = exp(-dot(cW - cC, cW - cC) * sigma);
                  float wE = exp(-dot(cE - cC, cE - cC) * sigma);
                  vec3 denoised = (cC + cN * wN + cS * wS + cW * wW + cE * wE) / (1.0 + wN + wS + wW + wE);
                  baseColor = mix(cC, denoised, uDenoise * 0.72);
                }

                // 2. EASU-Inspired Directional Edge Refinement
                float lC = calcLuma(baseColor);
                float lN = calcLuma(cN);
                float lS = calcLuma(cS);
                float lW = calcLuma(cW);
                float lE = calcLuma(cE);
                float lNW = calcLuma(cNW);
                float lNE = calcLuma(cNE);
                float lSW = calcLuma(cSW);
                float lSE = calcLuma(cSE);

                float gradH = abs(lE - lW) + 0.5 * (abs(lNE - lNW) + abs(lSE - lSW));
                float gradV = abs(lS - lN) + 0.5 * (abs(lSW - lNW) + abs(lSE - lNE));
                float dirWeight = gradH / (gradH + gradV + 0.0001);

                vec3 alongV = 0.5 * (cN + cS);
                vec3 alongH = 0.5 * (cW + cE);
                vec3 tangentSample = mix(alongH, alongV, dirWeight);
                float edgeEnergy = clamp((gradH + gradV) * 1.4, 0.0, 1.0);
                vec3 easuColor = mix(baseColor, mix(baseColor, tangentSample, 0.22 * edgeEnergy), uEdgeBoost * 0.65);

                // Optional Anime dark-line preservation
                if (uAnimeLinePreserve > 0.01) {
                  float minNeighborhood = min(min(lN, lS), min(lW, lE));
                  float maxNeighborhood = max(max(lN, lS), max(lW, lE));
                  float lineStrength = clamp((maxNeighborhood - lC) * 2.2, 0.0, 1.0);
                  float darkLineMask = step(lC, minNeighborhood + 0.04) * lineStrength;
                  easuColor *= (1.0 - darkLineMask * 0.14 * uAnimeLinePreserve);
                }

                // 3. Contrast-Adaptive Sharpening (CAS / RCAS-inspired, halo-safe)
                vec3 minRgb = min(min(easuColor, min(cN, cS)), min(cW, cE));
                vec3 maxRgb = max(max(easuColor, max(cN, cS)), max(cW, cE));
                vec3 diagMin = min(min(cNW, cNE), min(cSW, cSE));
                vec3 diagMax = max(max(cNW, cNE), max(cSW, cSE));
                minRgb = 0.5 * (minRgb + min(minRgb, diagMin));
                maxRgb = 0.5 * (maxRgb + max(maxRgb, diagMax));

                vec3 amp = clamp(min(minRgb, 1.0 - maxRgb) / max(maxRgb, vec3(0.001)), 0.0, 1.0);
                amp = sqrt(amp);
                float peak = mix(0.03, 0.19, uSharpness);
                vec3 w = -amp * peak;
                vec3 rcpWeight = 1.0 / (1.0 + 4.0 * w);
                vec3 crossSum = cN + cS + cW + cE;
                vec3 sharpColor = clamp((easuColor + crossSum * w) * rcpWeight, 0.0, 1.0);

                // 4. Dark-gradient deband
                color = sharpColor;
                if (uDeband > 0.01) {
                  float flatMask = (1.0 - smoothstep(0.015, 0.08, gradH + gradV)) * (1.0 - smoothstep(0.18, 0.48, lC));
                  vec3 smoothBand = 0.25 * (cN + cS + cW + cE);
                  float dither = (hash12(vTexSamplingCoord * vec2(1920.0, 1080.0)) - 0.5) * (0.012 * uDeband);
                  color = mix(color, smoothBand + vec3(dither), flatMask * uDeband * 0.55);
                }
              }

              // 5. Filmic HDR -> SDR Highlight Tone Mapping
              if (uHdrToneMap > 0.01) {
                vec3 toned = filmicToneMap(color * 1.15);
                color = mix(color, toned, uHdrToneMap);
              }

              // 6. Cinema Picture: Gamma, Brightness, Contrast, Warmth, Saturation
              color = clamp(color, 0.0, 1.0);
              if (abs(uGamma - 1.0) > 0.005) {
                color = pow(max(color, vec3(0.0001)), vec3(1.0 / uGamma));
              }
              color += vec3(uBrightness);
              color = (color - 0.5) * uContrast + 0.5;
              if (abs(uWarmth) > 0.005) {
                color.r += uWarmth * 0.075;
                color.g += uWarmth * 0.015;
                color.b -= uWarmth * 0.095;
              }
              float finalLuma = calcLuma(color);
              color = mix(vec3(finalLuma), color, uSaturation);

              gl_FragColor = vec4(clamp(color, 0.0, 1.0), rawSample.a);
            }
        """
    }
}
