package mx.edu.tesoem.g7s12.p_spinner;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Random;

/**
 * Proyector holografico de la ficha flotante.
 *
 * Se coloca detras de la imagen del Pokemon y dibuja:
 *  - un pedestal con anillos en perspectiva y arcos punteados que giran,
 *  - un cono de luz que sube desde el pedestal,
 *  - particulas que ascienden dentro del cono,
 *  - una linea de escaneo que recorre el cono (mas rapida mientras se carga).
 * El color se ajusta al tipo del Pokemon.
 */
public class ProyectorHolograficoView extends View {

    private static final int PARTICULAS = 30;

    private final Paint pinturaCono = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pinturaAnillo = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pinturaArco = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pinturaParticula = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pinturaEscaneo = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pinturaBrillo = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path cono = new Path();
    private final RectF ovalo = new RectF();

    private final float[] partX = new float[PARTICULAS];
    private final float[] partFase = new float[PARTICULAS];
    private final float[] partVel = new float[PARTICULAS];
    private final float[] partTam = new float[PARTICULAS];

    private final float densidad;
    private int colorPrincipal;
    private int colorSecundario;
    private boolean escaneando = true;
    private boolean animando = false;
    private final long inicio = SystemClock.uptimeMillis();

    private float base;
    private float radioBase;

    public ProyectorHolograficoView(Context contexto) {
        this(contexto, null);
    }

    public ProyectorHolograficoView(Context contexto, @Nullable AttributeSet atributos) {
        super(contexto, atributos);
        densidad = getResources().getDisplayMetrics().density;
        colorPrincipal = Paleta.rol(contexto, R.color.holo_primario);
        colorSecundario = Paleta.rol(contexto, R.color.holo_terciario);

        pinturaAnillo.setStyle(Paint.Style.STROKE);
        pinturaArco.setStyle(Paint.Style.STROKE);
        pinturaArco.setStrokeCap(Paint.Cap.ROUND);
        pinturaParticula.setStyle(Paint.Style.FILL);
        pinturaEscaneo.setStyle(Paint.Style.STROKE);

        Random azar = new Random(7);
        for (int i = 0; i < PARTICULAS; i++) {
            partX[i] = azar.nextFloat() * 2f - 1f;
            partFase[i] = azar.nextFloat();
            partVel[i] = 0.18f + azar.nextFloat() * 0.35f;
            partTam[i] = (0.8f + azar.nextFloat() * 1.6f) * densidad;
        }
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    /** Colores del proyector: tipo principal y tipo secundario (o terciario del tema). */
    public void setColores(int principal, int secundario) {
        colorPrincipal = principal;
        colorSecundario = secundario;
        construirCono();
        invalidate();
    }

    /** Mientras escanea, la linea es mas intensa y rapida. */
    public void setEscaneando(boolean escaneando) {
        this.escaneando = escaneando;
    }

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
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        construirCono();
    }

    private void construirCono() {
        float w = getWidth();
        float h = getHeight();
        if (w == 0 || h == 0) {
            return;
        }
        base = h - 24 * densidad;
        radioBase = Math.min(w * 0.36f, 150 * densidad);
        float arriba = h * 0.02f;
        cono.reset();
        cono.moveTo(w / 2f - radioBase * 0.78f, base);
        cono.lineTo(w / 2f - radioBase * 1.12f, arriba);
        cono.lineTo(w / 2f + radioBase * 1.12f, arriba);
        cono.lineTo(w / 2f + radioBase * 0.78f, base);
        cono.close();
        pinturaCono.setShader(new LinearGradient(0, base, 0, arriba,
                new int[]{Paleta.conAlfa(colorPrincipal, 0.34f), Paleta.conAlfa(colorSecundario, 0.08f), Color.TRANSPARENT},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        pinturaBrillo.setShader(new LinearGradient(0, base - 30 * densidad, 0, base + 10 * densidad,
                Color.TRANSPARENT, Paleta.conAlfa(colorPrincipal, 0.5f), Shader.TileMode.CLAMP));
    }

    @Override
    protected void onDraw(@NonNull Canvas lienzo) {
        float w = getWidth();
        if (w == 0) {
            return;
        }
        long ahora = SystemClock.uptimeMillis();
        float t = (ahora - inicio) / 1000f;
        float cx = w / 2f;

        // Cono de luz
        lienzo.drawPath(cono, pinturaCono);

        // Particulas ascendentes
        float alturaCono = base - getHeight() * 0.05f;
        for (int i = 0; i < PARTICULAS; i++) {
            float progreso = (partFase[i] + t * partVel[i]) % 1f;      // 0 base, 1 arriba
            float y = base - progreso * alturaCono;
            float ancho = radioBase * (0.78f + 0.34f * progreso);
            float x = cx + partX[i] * ancho * 0.9f + (float) Math.sin(t * 2 + i) * 3 * densidad;
            float alfa = (float) Math.sin(progreso * Math.PI) * 0.9f;
            pinturaParticula.setColor(Paleta.conAlfa(i % 3 == 0 ? colorSecundario : colorPrincipal, alfa));
            lienzo.drawCircle(x, y, partTam[i], pinturaParticula);
        }

        // Linea de escaneo
        float periodo = escaneando ? 1.1f : 3.2f;
        float pe = (t % periodo) / periodo;
        float yEsc = base - pe * alturaCono;
        float anchoEsc = radioBase * (0.78f + 0.34f * pe);
        pinturaEscaneo.setStrokeWidth((escaneando ? 2.2f : 1.4f) * densidad);
        pinturaEscaneo.setColor(Paleta.conAlfa(colorPrincipal, (escaneando ? 0.9f : 0.45f) * (1f - pe * 0.7f)));
        lienzo.drawLine(cx - anchoEsc, yEsc, cx + anchoEsc, yEsc, pinturaEscaneo);

        // Pedestal: brillo, anillos y arcos que giran
        lienzo.drawRect(cx - radioBase * 1.3f, base - 30 * densidad, cx + radioBase * 1.3f, base + 10 * densidad, pinturaBrillo);
        float[] factores = {1.25f, 0.95f, 0.62f};
        for (int i = 0; i < factores.length; i++) {
            float rx = radioBase * factores[i];
            float ry = rx * 0.24f;
            ovalo.set(cx - rx, base - ry, cx + rx, base + ry);
            pinturaAnillo.setStrokeWidth(1.3f * densidad);
            pinturaAnillo.setColor(Paleta.conAlfa(colorPrincipal, i == 0 ? 0.3f : 0.6f));
            lienzo.drawOval(ovalo, pinturaAnillo);

            float paso = (6 + i * 5) * densidad;
            float fase = (ahora / (i % 2 == 0 ? 20f : -28f)) % (paso * 2);
            pinturaArco.setPathEffect(new DashPathEffect(new float[]{paso, paso * 0.8f}, fase));
            pinturaArco.setStrokeWidth(2.6f * densidad);
            pinturaArco.setColor(Paleta.conAlfa(i == 1 ? colorSecundario : colorPrincipal, 0.85f));
            lienzo.drawArc(ovalo, (t * (i % 2 == 0 ? 40 : -55)) % 360, 120, false, pinturaArco);
        }

        if (animando) {
            postInvalidateOnAnimation();
        }
    }
}
