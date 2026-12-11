package mx.edu.tesoem.g7s12.p_spinner;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Random;

/**
 * Fondo animado de la HoloDex.
 *
 * Dibuja, de atras hacia adelante:
 *  1. un degradado de "espacio profundo" con dos nebulosas de color,
 *  2. un campo de estrellas que parpadea y se desplaza con el scroll (paralaje),
 *  3. un horizonte luminoso con un "sol" del color terciario,
 *  4. un piso de rejilla en perspectiva que avanza hacia la persona (efecto 3D),
 *  5. una trama de lineas de escaneo y una vineta en los bordes.
 *
 * Todos los colores salen de los roles del tema, asi que el fondo tambien cambia
 * cuando se activa Material You.
 */
public class FondoHolograficoView extends View {

    private static final int ESTRELLAS = 110;
    private static final int LINEAS_VERTICALES = 15;   // a cada lado del centro
    private static final int LINEAS_HORIZONTALES = 16;
    private static final float PERIODO_REJILLA_MS = 2600f;

    private final Paint pinturaFondo = new Paint();
    private final Paint pinturaNebulosaA = new Paint();
    private final Paint pinturaNebulosaB = new Paint();
    private final Paint pinturaEstrella = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pinturaSol = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pinturaHorizonte = new Paint();
    private final Paint pinturaPiso = new Paint();
    private final Paint pinturaRejilla = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pinturaTrama = new Paint();
    private final Paint pinturaVineta = new Paint();
    private final Matrix matrizRejilla = new Matrix();
    private final Matrix matrizHorizonte = new Matrix();
    private float radioSol = 1f;

    private final float[] estX = new float[ESTRELLAS];
    private final float[] estY = new float[ESTRELLAS];
    private final float[] estTam = new float[ESTRELLAS];
    private final float[] estFase = new float[ESTRELLAS];
    private final float[] estVel = new float[ESTRELLAS];
    private final float[] estProf = new float[ESTRELLAS];

    private final float densidad;
    private int colorPrimario;
    private int colorTerciario;
    private int colorFondo;
    private int colorProfundo;

    private float desplazamiento = 0f;
    private boolean animando = false;
    private final long inicio = SystemClock.uptimeMillis();

    public FondoHolograficoView(Context contexto) {
        this(contexto, null);
    }

    public FondoHolograficoView(Context contexto, @Nullable AttributeSet atributos) {
        super(contexto, atributos);
        densidad = getResources().getDisplayMetrics().density;
        leerColores();

        pinturaRejilla.setStyle(Paint.Style.STROKE);
        pinturaRejilla.setStrokeWidth(1.1f * densidad);
        pinturaEstrella.setStyle(Paint.Style.FILL);

        Random azar = new Random(25);
        for (int i = 0; i < ESTRELLAS; i++) {
            estX[i] = azar.nextFloat();
            estY[i] = azar.nextFloat();
            estTam[i] = (0.5f + azar.nextFloat() * 1.3f) * densidad;
            estFase[i] = azar.nextFloat() * 6.283f;
            estVel[i] = 0.6f + azar.nextFloat() * 2.2f;
            estProf[i] = 0.05f + azar.nextFloat() * 0.35f;
        }
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    private void leerColores() {
        Context c = getContext();
        colorPrimario = Paleta.rol(c, R.color.holo_primario);
        colorTerciario = Paleta.rol(c, R.color.holo_terciario);
        colorFondo = Paleta.rol(c, R.color.holo_fondo);
        colorProfundo = Paleta.rol(c, R.color.holo_fondo_profundo);
    }

    /** Desplazamiento vertical del contenido (scroll) para el efecto de paralaje. */
    public void setDesplazamiento(float pixeles) {
        desplazamiento = pixeles;
        invalidate();
    }

    // ------------------------------------------------------------------ ciclo de vida

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        animando = true;
        postInvalidateOnAnimation();
    }

    @Override
    protected void onDetachedFromWindow() {
        animando = false;
        super.onDetachedFromWindow();
    }

    @Override
    public void onVisibilityAggregated(boolean visible) {
        super.onVisibilityAggregated(visible);
        boolean antes = animando;
        animando = visible && isAttachedToWindow();
        if (animando && !antes) {
            postInvalidateOnAnimation();
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        if (w == 0 || h == 0) {
            return;
        }
        pinturaFondo.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{colorProfundo, Paleta.mezclar(colorFondo, colorPrimario, 0.05f), colorProfundo},
                new float[]{0f, 0.58f, 1f}, Shader.TileMode.CLAMP));

        pinturaNebulosaA.setShader(new RadialGradient(w * 0.1f, h * 0.12f, w * 0.85f,
                Paleta.conAlfa(colorTerciario, 0.16f), Color.TRANSPARENT, Shader.TileMode.CLAMP));
        pinturaNebulosaB.setShader(new RadialGradient(w * 0.95f, h * 0.3f, w * 0.8f,
                Paleta.conAlfa(colorPrimario, 0.13f), Color.TRANSPARENT, Shader.TileMode.CLAMP));

        // Rejilla: degradado de 0 (en el horizonte) a opaco (abajo). Se mueve con una matriz.
        pinturaRejilla.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{Paleta.conAlfa(colorPrimario, 0f),
                        Paleta.conAlfa(colorPrimario, 0.28f),
                        Paleta.conAlfa(colorPrimario, 0.62f)},
                new float[]{0f, 0.35f, 1f}, Shader.TileMode.CLAMP));

        pinturaPiso.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{Paleta.conAlfa(colorPrimario, 0.10f), Paleta.conAlfa(colorProfundo, 0.0f)},
                new float[]{0f, 0.25f}, Shader.TileMode.CLAMP));

        // Trama de lineas de escaneo: un mosaico de 1 x 3 dp con una fila oscura.
        int alto = Math.max(3, Math.round(3 * densidad));
        Bitmap mosaico = Bitmap.createBitmap(1, alto, Bitmap.Config.ARGB_8888);
        mosaico.setPixel(0, 0, Color.argb(34, 0, 0, 0));
        pinturaTrama.setShader(new BitmapShader(mosaico, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT));

        // Sol y franja del horizonte centrados en y = 0 (se trasladan al dibujar)
        radioSol = w * 0.55f;
        pinturaSol.setShader(new RadialGradient(w / 2f, 0, radioSol,
                new int[]{Paleta.conAlfa(colorTerciario, 0.42f), Paleta.conAlfa(colorTerciario, 0.10f), Color.TRANSPARENT},
                new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
        float banda = 46 * densidad;
        pinturaHorizonte.setShader(new LinearGradient(0, -banda, 0, banda,
                new int[]{Color.TRANSPARENT, Paleta.conAlfa(colorPrimario, 0.38f), Color.TRANSPARENT},
                null, Shader.TileMode.CLAMP));

        float radio = (float) Math.hypot(w, h) * 0.62f;
        pinturaVineta.setShader(new RadialGradient(w / 2f, h * 0.45f, radio,
                new int[]{Color.TRANSPARENT, Color.TRANSPARENT, Color.argb(150, 0, 0, 0)},
                new float[]{0f, 0.6f, 1f}, Shader.TileMode.CLAMP));
    }

    // ------------------------------------------------------------------ dibujo

    @Override
    protected void onDraw(@NonNull Canvas lienzo) {
        float w = getWidth();
        float h = getHeight();
        if (w == 0 || h == 0) {
            return;
        }
        float t = (SystemClock.uptimeMillis() - inicio) / 1000f;

        // 1. Espacio profundo y nebulosas
        lienzo.drawRect(0, 0, w, h, pinturaFondo);
        lienzo.drawRect(0, 0, w, h, pinturaNebulosaA);
        lienzo.drawRect(0, 0, w, h, pinturaNebulosaB);

        float horizonte = Math.max(h * 0.40f, h * 0.60f - desplazamiento * 0.10f);

        // 2. Estrellas con parpadeo y paralaje (las lejanas se mueven menos)
        for (int i = 0; i < ESTRELLAS; i++) {
            float y = estY[i] * h - desplazamiento * estProf[i];
            y = ((y % h) + h) % h;
            if (y > horizonte - 4 * densidad) {
                continue;
            }
            float brillo = 0.25f + 0.75f * Math.abs((float) Math.sin(t * estVel[i] + estFase[i]));
            int base = (i % 7 == 0) ? colorTerciario : (i % 5 == 0 ? colorPrimario : Color.WHITE);
            pinturaEstrella.setColor(Paleta.conAlfa(base, brillo * 0.85f));
            lienzo.drawCircle(estX[i] * w, y, estTam[i], pinturaEstrella);
        }

        // 3. Sol del horizonte (solo la mitad superior) y franja luminosa.
        //    Los degradados se crean una vez en onSizeChanged y aqui solo se trasladan.
        matrizHorizonte.setTranslate(0, horizonte);
        pinturaSol.getShader().setLocalMatrix(matrizHorizonte);
        pinturaHorizonte.getShader().setLocalMatrix(matrizHorizonte);
        lienzo.save();
        lienzo.clipRect(0, 0, w, horizonte);
        lienzo.drawCircle(w / 2f, horizonte, radioSol, pinturaSol);
        lienzo.restore();
        float banda = 46 * densidad;
        lienzo.drawRect(0, horizonte - banda, w, horizonte + banda, pinturaHorizonte);

        // 4. Piso en perspectiva
        lienzo.save();
        lienzo.translate(0, horizonte);
        lienzo.drawRect(0, 0, w, h - horizonte, pinturaPiso);
        lienzo.restore();

        float alto = h - horizonte;
        matrizRejilla.setScale(1f, alto / h);
        matrizRejilla.postTranslate(0, horizonte);
        pinturaRejilla.getShader().setLocalMatrix(matrizRejilla);

        float cx = w / 2f;
        for (int i = -LINEAS_VERTICALES; i <= LINEAS_VERTICALES; i++) {
            float abajo = cx + i * w * 0.17f;
            float arriba = cx + i * w * 0.010f;
            lienzo.drawLine(arriba, horizonte, abajo, h, pinturaRejilla);
        }
        float fase = ((SystemClock.uptimeMillis() - inicio) % (long) PERIODO_REJILLA_MS) / PERIODO_REJILLA_MS;
        for (int k = 0; k < LINEAS_HORIZONTALES; k++) {
            float p = (k + fase) / LINEAS_HORIZONTALES;          // 0 = horizonte, 1 = borde inferior
            float y = horizonte + alto * (float) Math.pow(p, 2.3);
            lienzo.drawLine(0, y, w, y, pinturaRejilla);
        }

        // 5. Trama y vineta
        lienzo.drawRect(0, 0, w, h, pinturaTrama);
        lienzo.drawRect(0, 0, w, h, pinturaVineta);

        if (animando) {
            postInvalidateOnAnimation();
        }
    }
}
