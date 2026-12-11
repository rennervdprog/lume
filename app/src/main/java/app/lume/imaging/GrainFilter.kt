package app.lume.imaging

import android.opengl.GLES20
import jp.co.cyberagent.android.gpuimage.filter.GPUImageFilter

/**
 * Grão de filme próprio (11/12): a GPUImage não tem filtro de
 * grão, então o campo [app.lume.core.Recipe.grain] vivia só nos
 * dados (presets guardavam valor e nada aparecia). Este filtro
 * segue o molde do [HslMixerFilter]: mecanismo de extensão da
 * biblioteca, um uniform escalar, sem arrays.
 *
 * O ruído é monocromático, por pixel (grão fino, sem borrar) e
 * determinístico: o hash sai de `gl_FragCoord`, então o mesmo
 * valor rende o mesmo grão em todo render — não cintila ao
 * arrastar outro slider. A amplitude cai nos realces (grão de
 * filme aparece mais nas sombras e meios-tons). Intensidade 0
 * devolve a textura intacta.
 */
internal class GrainFilter : GPUImageFilter(
    GPUImageFilter.NO_FILTER_VERTEX_SHADER,
    FRAGMENT_SHADER
) {

    private var uIntensity = -1
    private var intensity: Float = 0f

    override fun onInit() {
        super.onInit()
        uIntensity = GLES20.glGetUniformLocation(program, "uIntensity")
    }

    override fun onInitialized() {
        super.onInitialized()
        applyIntensity()
    }

    /** Intensidade 0..1 (slider 0..100 dividido por 100). */
    fun setIntensity(value: Float) {
        intensity = value.coerceIn(0f, 1f)
        applyIntensity()
    }

    private fun applyIntensity() {
        setFloat(uIntensity, intensity)
    }

    private companion object {
        private const val FRAGMENT_SHADER: String = """
            precision highp float;
            varying highp vec2 textureCoordinate;
            uniform sampler2D inputImageTexture;
            uniform float uIntensity;

            float hash(vec2 p) {
                return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
            }

            void main() {
                vec4 tex = texture2D(inputImageTexture, textureCoordinate);
                if (uIntensity > 0.001) {
                    float lum = dot(tex.rgb, vec3(0.2126, 0.7152, 0.0722));
                    float noise = hash(gl_FragCoord.xy) - 0.5;
                    float amount = noise * uIntensity * 0.7 * (1.0 - 0.5 * lum);
                    tex.rgb = clamp(tex.rgb + amount, 0.0, 1.0);
                }
                gl_FragColor = tex;
            }
        """
    }
}
