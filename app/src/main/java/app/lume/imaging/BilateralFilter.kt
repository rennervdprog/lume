package app.lume.imaging

import android.opengl.GLES20
import jp.co.cyberagent.android.gpuimage.filter.GPUImageFilter

/**
 * Bilateral próprio 5×5 (11/12): substitui o
 * `GPUImageBilateralBlurFilter` da biblioteca, que amostra só na
 * DIAGONAL — o `singleStepOffset` dele é (1/largura, 1/altura)
 * aplicado nos dois eixos ao mesmo tempo, então os 9 vizinhos
 * caem na diagonal e a suavização só acontece numa direção (no
 * xadrez fino do teste de ruído, vizinho diagonal tem a mesma
 * cor e a saída saía idêntica à entrada: 2773 -> 2773 no CI).
 *
 * Segue o molde do [GrainFilter]: mecanismo de extensão da
 * biblioteca, uniforms escalares/vec2, sem arrays. A semântica
 * do fator é a mesma da biblioteca para os sliders não mudarem
 * de comportamento: fator MAIOR = MENOS suavização (8 = quase
 * identidade, 1 = máximo); o peso de cor é
 * `1 - min(distância × fator, 1)`, com peso espacial gaussiano
 * (σ² = 2,25) sobre a vizinhança 5×5 de verdade, nos dois eixos.
 *
 * Como o da biblioteca, não tem estado "desligado": mesmo no
 * fator 8 ele mistura um pouco as bordas, então quem chama tira
 * o filtro da cadeia quando o slider é 0 (ver GpuImagePipeline).
 */
internal class BilateralFilter : GPUImageFilter(
    GPUImageFilter.NO_FILTER_VERTEX_SHADER,
    FRAGMENT_SHADER
) {

    private var uTexel = -1
    private var uFactor = -1
    private var factor: Float = 8f
    private var texelWidth: Float = 0f
    private var texelHeight: Float = 0f

    override fun onInit() {
        super.onInit()
        uTexel = GLES20.glGetUniformLocation(program, "uTexel")
        uFactor = GLES20.glGetUniformLocation(program, "uFactor")
    }

    override fun onInitialized() {
        super.onInitialized()
        applyFactor()
        applyTexel()
    }

    /** Fator invertido, igual ao da biblioteca: 8 = mínimo, 1 = máximo. */
    fun setDistanceNormalizationFactor(value: Float) {
        factor = value
        applyFactor()
    }

    override fun onOutputSizeChanged(width: Int, height: Int) {
        super.onOutputSizeChanged(width, height)
        if (width > 0 && height > 0) {
            texelWidth = 1f / width
            texelHeight = 1f / height
            applyTexel()
        }
    }

    private fun applyFactor() {
        setFloat(uFactor, factor)
    }

    private fun applyTexel() {
        setFloatVec2(uTexel, floatArrayOf(texelWidth, texelHeight))
    }

    private companion object {
        private const val FRAGMENT_SHADER: String = """
            precision highp float;
            varying highp vec2 textureCoordinate;
            uniform sampler2D inputImageTexture;
            uniform vec2 uTexel;
            uniform float uFactor;

            void main() {
                vec4 central = texture2D(inputImageTexture, textureCoordinate);
                vec4 sum = vec4(0.0);
                float total = 0.0;
                for (int dy = -2; dy <= 2; dy++) {
                    for (int dx = -2; dx <= 2; dx++) {
                        vec2 offset = vec2(float(dx), float(dy));
                        vec4 sampleColor = texture2D(
                            inputImageTexture,
                            textureCoordinate + offset * uTexel
                        );
                        float spatial = exp(-dot(offset, offset) / 4.5);
                        float dist = min(
                            distance(central.rgb, sampleColor.rgb) * uFactor,
                            1.0
                        );
                        float weight = spatial * (1.0 - dist);
                        sum += sampleColor * weight;
                        total += weight;
                    }
                }
                gl_FragColor = sum / total;
            }
        """
    }
}
