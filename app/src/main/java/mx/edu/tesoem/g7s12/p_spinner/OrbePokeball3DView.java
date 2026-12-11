package mx.edu.tesoem.g7s12.p_spinner;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.ViewConfiguration;
import android.view.View;
import android.view.animation.OvershootInterpolator;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Poke Ball holografica en 3D real (wireframe).
 *
 * La esfera se modela como una lista de segmentos en coordenadas 3D (paralelos,
 * meridianos, la banda central y el boton frontal). En cada cuadro:
 *  1. se giran los puntos sobre el eje Y (giro) y el eje X (inclinacion),
 *  2. se proyectan en perspectiva: escala = D / (D - z),
 *  3. se agrupan por profundidad para que lo que queda detras se vea tenue.
 * Alrededor gira un anillo orbital de particulas y debajo hay un pedestal
 * holografico con arcos punteados que rotan.
 *
 * Se puede arrastrar con el dedo: la esfera conserva la inercia y vuelve poco a
 * poco a su giro de reposo. El color cambia al del tipo del Pokemon elegido.
 */
public class OrbePokeball3DView extends View {

    // Grupos de color
    private static final int SUPERIOR = 0;
    private static final int INFERIOR = 1;
    private static final int BANDA = 2;
    private static final int GRUPOS = 3;

    // Profundidad: 0 = mas lejos ... PROFUNDIDADES - 1 = mas cerca
    private static final int PROFUNDIDADES = 4;
    private static final float[] ALFA_PROFUNDIDAD = {0.08f, 0.20f, 0.55f, 1f};

    private static final int PARTICULAS_ORBITA = 72;
    private static final float DISTANCIA_CAMARA = 3.4f;
    private static final float DISTANCIA_CAMARA_ORBITA = 5f;
    private static final float GIRO_REPOSO = 0.55f;        // rad/s
    private static final float INCLINACION_REPOSO = 0.42f;  // rad

    // Geometria (x1, y1, z1, x2, y2, z2 por segmento) y su grupo
    private final float[] segmentos;
    private final int[] grupoSegmento;
    private final int totalSegmentos;

    // Bufer de lineas ya proyectadas, por grupo y profundidad
    private final float[][][] lineas;
    private final int[][] cuenta;

    private final Paint pinturaLinea = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pinturaHalo = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pinturaNucleo = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pinturaParticula = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pinturaPedestal = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pinturaArco = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pinturaHaz = new Paint();
    private final RectF ovalo = new RectF();

    private final float densidad;
    private int colorSuperior;
    private int colorInferior;
    private int colorBanda;
    private ValueAnimator animadorColor;
    private boolean shadersSucios = true;

    // Estado de la animacion
    private float angulo = 0f;
    private float anguloOrbita = 0f;
    private float inclinacion = INCLINACION_REPOSO;
    private float velocidad = GIRO_REPOSO;
    private float pulso = 0f;
    private long ultimoCuadro = 0L;
    private boolean animando = false;

    // Arrastre
    private boolean arrastrando = false;
    private boolean decidido = false;
    private final float umbral;
    private float ultimoX;
    private float ultimoY;
    private float inicioX;
    private float inicioY;
    private VelocityTracker rastreador;

    private float radio = 1f;
    private float cx;
    private float cy;

    public OrbePokeball3DView(Context contexto) {
        this(contexto, null);
    }

    public OrbePokeball3DView(Context contexto, @Nullable AttributeSet atributos) {
        super(contexto, atributos);
        densidad = getResources().getDisplayMetrics().density;
        umbral = ViewConfiguration.get(contexto).getScaledTouchSlop();

        colorSuperior = Paleta.rol(contexto, R.color.holo_primario);
        colorInferior = Paleta.rol(contexto, R.color.holo_texto);
        colorBanda = Paleta.rol(contexto, R.color.holo_terciario);

        List<float[]> lista = new ArrayList<>();
        List<Integer> grupos = new ArrayList<>();
        construirGeometria(lista, grupos);
        totalSegmentos = lista.size();
        segmentos = new float[totalSegmentos * 6];
        grupoSegmento = new int[totalSegmentos];
        for (int i = 0; i < totalSegmentos; i++) {
            System.arraycopy(lista.get(i), 0, segmentos, i * 6, 6);
            grupoSegmento[i] = grupos.get(i);
        }
        lineas = new float[GRUPOS][PROFUNDIDADES][totalSegmentos * 4];
        cuenta = new int[GRUPOS][PROFUNDIDADES];

        pinturaLinea.setStyle(Paint.Style.STROKE);
        pinturaLinea.setStrokeCap(Paint.Cap.ROUND);
        pinturaHalo.setStyle(Paint.Style.STROKE);
        pinturaHalo.setStrokeCap(Paint.Cap.ROUND);
        pinturaParticula.setStyle(Paint.Style.FILL);
        pinturaPedestal.setStyle(Paint.Style.STROKE);
        pinturaArco.setStyle(Paint.Style.STROKE);
        pinturaArco.setStrokeCap(Paint.Cap.ROUND);

        setClickable(true);
        setContentDescription(contexto.getString(R.string.descripcion_orbe));
    }

    // ------------------------------------------------------------------ geometria

    private static void construirGeometria(List<float[]> s, List<Integer> g) {
        // Paralelos (se omite el ecuador: ahi va la banda)
        int[] latitudes = {-72, -54, -36, -18, 18, 36, 54, 72};
        for (int lat : latitudes) {
            double phi = Math.toRadians(lat);
            float y = (float) -Math.sin(phi);
            float r = (float) Math.cos(phi);
            anillo(s, g, r, y, 48, lat > 0 ? SUPERIOR : INFERIOR);
        }
        // Meridianos
        int pasos = 28;
        for (int k = 0; k < 12; k++) {
            double theta = Math.toRadians(k * 30);
            for (int i = 0; i < pasos; i++) {
                double p1 = Math.PI * (-0.5 + (double) i / pasos);
                double p2 = Math.PI * (-0.5 + (double) (i + 1) / pasos);
                float[] seg = {
                        (float) (Math.cos(p1) * Math.cos(theta)), (float) -Math.sin(p1), (float) (Math.cos(p1) * Math.sin(theta)),
                        (float) (Math.cos(p2) * Math.cos(theta)), (float) -Math.sin(p2), (float) (Math.cos(p2) * Math.sin(theta))};
                float yMedio = (seg[1] + seg[4]) / 2f;
                if (Math.abs(yMedio) < 0.05f) {
                    continue; // hueco de la banda central
                }
                s.add(seg);
                g.add(yMedio < 0 ? SUPERIOR : INFERIOR);
            }
        }
        // Banda central: tres anillos muy juntos dan sensacion de grosor
        for (float lat : new float[]{-4f, 0f, 4f}) {
            double phi = Math.toRadians(lat);
            anillo(s, g, (float) Math.cos(phi), (float) -Math.sin(phi), 64, BANDA);
        }
        // Boton frontal: dos circulos sobre la superficie, en el lado +Z
        botonFrontal(s, g, 0.17f);
        botonFrontal(s, g, 0.30f);
    }

    private static void anillo(List<float[]> s, List<Integer> g, float r, float y, int n, int grupo) {
        for (int i = 0; i < n; i++) {
            double a1 = 2 * Math.PI * i / n;
            double a2 = 2 * Math.PI * (i + 1) / n;
            s.add(new float[]{
                    (float) (r * Math.cos(a1)), y, (float) (r * Math.sin(a1)),
                    (float) (r * Math.cos(a2)), y, (float) (r * Math.sin(a2))});
            g.add(grupo);
        }
    }

    private static void botonFrontal(List<float[]> s, List<Integer> g, float r) {
        float z = (float) Math.sqrt(1 - r * r) + 0.01f;
        int n = 32;
        for (int i = 0; i < n; i++) {
            double a1 = 2 * Math.PI * i / n;
            double a2 = 2 * Math.PI * (i + 1) / n;
            s.add(new float[]{
                    (float) (r * Math.cos(a1)), (float) (r * Math.sin(a1)), z,
                    (float) (r * Math.cos(a2)), (float) (r * Math.sin(a2)), z});
            g.add(BANDA);
        }
    }

    // ------------------------------------------------------------------ API publica

    /**
     * Cambia el color de la esfera con una transicion suave.
     *
     * @param superior color del hemisferio superior (tipo principal)
     * @param banda    color de la banda y el boton (segundo tipo o terciario)
     */
    public void setAcento(int superior, int banda) {
        if (animadorColor != null) {
            animadorColor.cancel();
        }
        final int desdeSup = colorSuperior;
        final int desdeBanda = colorBanda;
        final ArgbEvaluator evaluador = new ArgbEvaluator();
        animadorColor = ValueAnimator.ofFloat(0f, 1f);
        animadorColor.setDuration(520);
        animadorColor.addUpdateListener(a -> {
            float f = (float) a.getAnimatedValue();
            colorSuperior = (int) evaluador.evaluate(f, desdeSup, superior);
            colorBanda = (int) evaluador.evaluate(f, desdeBanda, banda);
            shadersSucios = true;
        });
        animadorColor.start();
    }

    /** Vuelve a los colores del tema (sin Pokemon elegido). */
    public void restablecerAcento() {
        setAcento(Paleta.rol(getContext(), R.color.holo_primario),
                Paleta.rol(getContext(), R.color.holo_terciario));
    }

    /** Impulso de giro y destello, para celebrar una seleccion. */
    public void impulsar() {
        velocidad += 9f;
        ValueAnimator a = ValueAnimator.ofFloat(1f, 0f);
        a.setDuration(900);
        a.setInterpolator(new OvershootInterpolator(1.4f));
        a.addUpdateListener(v -> pulso = (float) v.getAnimatedValue());
        a.start();
    }

    // ------------------------------------------------------------------ ciclo de vida

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        animando = true;
        ultimoCuadro = 0L;
        postInvalidateOnAnimation();
    }

    @Override
    protected void onDetachedFromWindow() {
        animando = false;
        if (animadorColor != null) {
            animadorColor.cancel();
        }
        super.onDetachedFromWindow();
    }

    @Override
    public void onVisibilityAggregated(boolean visible) {
        super.onVisibilityAggregated(visible);
        boolean antes = animando;
        animando = visible && isAttachedToWindow();
        if (animando && !antes) {
            ultimoCuadro = 0L;
            postInvalidateOnAnimation();
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        radio = Math.min(w, h * 0.78f) * 0.36f;
        cx = w / 2f;
        cy = h * 0.43f;
        shadersSucios = true;
    }

    private void actualizarShaders() {
        pinturaNucleo.setShader(new RadialGradient(cx, cy, radio * 1.45f,
                new int[]{Paleta.conAlfa(colorSuperior, 0.30f), Paleta.conAlfa(colorBanda, 0.10f), Color.TRANSPARENT},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        float base = cy + radio * 1.42f;
        pinturaHaz.setShader(new LinearGradient(0, base, 0, cy - radio * 0.2f,
                Paleta.conAlfa(colorSuperior, 0.22f), Color.TRANSPARENT, Shader.TileMode.CLAMP));
        shadersSucios = false;
    }

    // ------------------------------------------------------------------ dibujo

    @Override
    protected void onDraw(@NonNull Canvas lienzo) {
        if (getWidth() == 0) {
            return;
        }
        long ahora = SystemClock.uptimeMillis();
        float dt = ultimoCuadro == 0L ? 0.016f : Math.min(0.05f, (ahora - ultimoCuadro) / 1000f);
        ultimoCuadro = ahora;
        avanzar(dt);
        if (shadersSucios) {
            actualizarShaders();
        }

        float escala = 1f + pulso * 0.10f;
        float r = radio * escala;

        // Haz de luz del pedestal hacia la esfera
        float base = cy + radio * 1.42f;
        lienzo.drawRect(cx - radio * 0.95f, cy - radio * 0.2f, cx + radio * 0.95f, base, pinturaHaz);

        // Nucleo luminoso
        lienzo.drawCircle(cx, cy, radio * 1.45f, pinturaNucleo);

        dibujarPedestal(lienzo, base, ahora);
        dibujarOrbita(lienzo, r, false);   // mitad trasera de la orbita
        dibujarEsfera(lienzo, r);
        dibujarOrbita(lienzo, r, true);    // mitad delantera de la orbita

        if (animando) {
            postInvalidateOnAnimation();
        }
    }

    private void avanzar(float dt) {
        if (!arrastrando) {
            velocidad += (GIRO_REPOSO - velocidad) * Math.min(1f, dt * 1.4f);
            inclinacion += (INCLINACION_REPOSO - inclinacion) * Math.min(1f, dt * 1.6f);
            angulo += velocidad * dt;
        }
        anguloOrbita += (0.9f + Math.abs(velocidad) * 0.25f) * dt;
    }

    private void dibujarEsfera(Canvas lienzo, float r) {
        for (int g = 0; g < GRUPOS; g++) {
            for (int p = 0; p < PROFUNDIDADES; p++) {
                cuenta[g][p] = 0;
            }
        }
        float senA = (float) Math.sin(angulo);
        float cosA = (float) Math.cos(angulo);
        float senB = (float) Math.sin(inclinacion);
        float cosB = (float) Math.cos(inclinacion);

        for (int i = 0; i < totalSegmentos; i++) {
            int o = i * 6;
            // Punto 1
            float x1 = segmentos[o] * cosA + segmentos[o + 2] * senA;
            float z1 = -segmentos[o] * senA + segmentos[o + 2] * cosA;
            float y1 = segmentos[o + 1] * cosB - z1 * senB;
            z1 = segmentos[o + 1] * senB + z1 * cosB;
            // Punto 2
            float x2 = segmentos[o + 3] * cosA + segmentos[o + 5] * senA;
            float z2 = -segmentos[o + 3] * senA + segmentos[o + 5] * cosA;
            float y2 = segmentos[o + 4] * cosB - z2 * senB;
            z2 = segmentos[o + 4] * senB + z2 * cosB;

            float p1 = DISTANCIA_CAMARA / (DISTANCIA_CAMARA - z1);
            float p2 = DISTANCIA_CAMARA / (DISTANCIA_CAMARA - z2);
            float zMedio = (z1 + z2) / 2f;
            int prof = (int) ((zMedio + 1f) / 2f * PROFUNDIDADES);
            prof = Math.max(0, Math.min(PROFUNDIDADES - 1, prof));
            int g = grupoSegmento[i];
            int c = cuenta[g][prof];
            float[] destino = lineas[g][prof];
            destino[c * 4] = cx + x1 * r * p1;
            destino[c * 4 + 1] = cy + y1 * r * p1;
            destino[c * 4 + 2] = cx + x2 * r * p2;
            destino[c * 4 + 3] = cy + y2 * r * p2;
            cuenta[g][prof] = c + 1;
        }

        for (int p = 0; p < PROFUNDIDADES; p++) {
            for (int g = 0; g < GRUPOS; g++) {
                int n = cuenta[g][p];
                if (n == 0) {
                    continue;
                }
                int color = g == SUPERIOR ? colorSuperior : (g == INFERIOR ? colorInferior : colorBanda);
                float alfa = ALFA_PROFUNDIDAD[p] * (g == INFERIOR ? 0.75f : 1f);
                float grosor = (g == BANDA ? 2.6f : 1.4f) * densidad;
                // Halo (trazo ancho y tenue) solo para la cara frontal
                if (p >= PROFUNDIDADES - 2) {
                    pinturaHalo.setStrokeWidth(grosor * 4.5f);
                    pinturaHalo.setColor(Paleta.conAlfa(color, alfa * 0.16f));
                    lienzo.drawLines(lineas[g][p], 0, n * 4, pinturaHalo);
                }
                pinturaLinea.setStrokeWidth(grosor);
                pinturaLinea.setColor(Paleta.conAlfa(color, alfa));
                lienzo.drawLines(lineas[g][p], 0, n * 4, pinturaLinea);
            }
        }
    }

    private void dibujarOrbita(Canvas lienzo, float r, boolean delante) {
        float radioOrbita = 1.55f;
        float senA = (float) Math.sin(anguloOrbita);
        float cosA = (float) Math.cos(anguloOrbita);
        float inclinacionOrbita = inclinacion + 0.28f;
        float senB = (float) Math.sin(inclinacionOrbita);
        float cosB = (float) Math.cos(inclinacionOrbita);
        float senC = (float) Math.sin(0.38f);
        float cosC = (float) Math.cos(0.38f);

        for (int i = 0; i < PARTICULAS_ORBITA; i++) {
            double a = 2 * Math.PI * i / PARTICULAS_ORBITA;
            float x = (float) (radioOrbita * Math.cos(a));
            float z = (float) (radioOrbita * Math.sin(a));
            // inclinacion fija del plano orbital (eje Z)
            float y = x * senC;
            x = x * cosC;
            // giro orbital (Y) e inclinacion de camara (X)
            float xr = x * cosA + z * senA;
            float zr = -x * senA + z * cosA;
            float yr = y * cosB - zr * senB;
            zr = y * senB + zr * cosB;
            if ((zr >= 0) != delante) {
                continue;
            }
            float p = DISTANCIA_CAMARA_ORBITA / (DISTANCIA_CAMARA_ORBITA - zr);
            float sx = cx + xr * r * p;
            float sy = cy + yr * r * p;
            boolean satelite = i % 18 == 0;
            float profundidad = (zr / radioOrbita + 1f) / 2f;          // 0 lejos, 1 cerca
            float alfa = 0.15f + 0.85f * profundidad;
            float tam = (satelite ? 3.4f : 1.3f) * densidad * (0.6f + 0.6f * profundidad);
            int color = satelite ? colorBanda : colorSuperior;
            if (satelite) {
                pinturaParticula.setColor(Paleta.conAlfa(color, alfa * 0.25f));
                lienzo.drawCircle(sx, sy, tam * 2.8f, pinturaParticula);
            }
            pinturaParticula.setColor(Paleta.conAlfa(color, alfa));
            lienzo.drawCircle(sx, sy, tam, pinturaParticula);
        }
    }

    private void dibujarPedestal(Canvas lienzo, float base, long ahora) {
        float aplastado = 0.26f;
        float[] radios = {1.55f, 1.15f, 0.75f};
        for (int i = 0; i < radios.length; i++) {
            float rx = radio * radios[i];
            float ry = rx * aplastado;
            ovalo.set(cx - rx, base - ry, cx + rx, base + ry);
            pinturaPedestal.setStrokeWidth((i == 0 ? 1.2f : 1.6f) * densidad);
            pinturaPedestal.setColor(Paleta.conAlfa(colorSuperior, i == 0 ? 0.25f : 0.45f));
            lienzo.drawOval(ovalo, pinturaPedestal);

            // Arcos punteados que giran en sentidos alternos
            float paso = (8 + i * 4) * densidad;
            float fase = (ahora / (i % 2 == 0 ? 24f : -32f)) % (paso * 2);
            pinturaArco.setPathEffect(new DashPathEffect(new float[]{paso, paso}, fase));
            pinturaArco.setStrokeWidth(2.4f * densidad);
            pinturaArco.setColor(Paleta.conAlfa(i == 1 ? colorBanda : colorSuperior, 0.75f));
            float rx2 = rx * 0.92f;
            float ry2 = ry * 0.92f;
            ovalo.set(cx - rx2, base - ry2, cx + rx2, base + ry2);
            lienzo.drawArc(ovalo, 10 + i * 40, 150, false, pinturaArco);
        }
    }

    // ------------------------------------------------------------------ tacto

    /**
     * Arrastre horizontal: gira la esfera (con inercia al soltar).
     * Si el gesto es claramente vertical se cede al NestedScrollView para que
     * la pantalla siga desplazandose aunque el dedo empiece sobre la esfera.
     * Un toque corto (sin arrastre) da un impulso y dispara performClick().
     */
    @Override
    public boolean onTouchEvent(MotionEvent evento) {
        switch (evento.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (rastreador == null) {
                    rastreador = VelocityTracker.obtain();
                } else {
                    rastreador.clear();
                }
                rastreador.addMovement(evento);
                arrastrando = false;
                decidido = false;
                ultimoX = inicioX = evento.getX();
                ultimoY = inicioY = evento.getY();
                return true;
            case MotionEvent.ACTION_MOVE:
                if (rastreador != null) {
                    rastreador.addMovement(evento);
                }
                if (!decidido) {
                    float totalX = Math.abs(evento.getX() - inicioX);
                    float totalY = Math.abs(evento.getY() - inicioY);
                    if (totalX > umbral && totalX > totalY) {
                        decidido = true;
                        arrastrando = true;
                        getParent().requestDisallowInterceptTouchEvent(true);
                    } else if (totalY > umbral) {
                        decidido = true; // gesto vertical: el padre tomara el control
                    }
                }
                if (arrastrando) {
                    float dx = evento.getX() - ultimoX;
                    float dy = evento.getY() - ultimoY;
                    angulo += dx / radio;
                    inclinacion = Math.max(-0.3f, Math.min(1.1f, inclinacion + dy / radio * 0.6f));
                }
                ultimoX = evento.getX();
                ultimoY = evento.getY();
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (arrastrando && rastreador != null) {
                    rastreador.addMovement(evento);
                    rastreador.computeCurrentVelocity(1000);
                    velocidad = Math.max(-25f, Math.min(25f, rastreador.getXVelocity() / radio));
                }
                if (rastreador != null) {
                    rastreador.recycle();
                    rastreador = null;
                }
                boolean toque = !decidido && evento.getActionMasked() == MotionEvent.ACTION_UP;
                arrastrando = false;
                decidido = false;
                getParent().requestDisallowInterceptTouchEvent(false);
                if (toque) {
                    impulsar();
                    performClick();
                }
                return true;
            default:
                return super.onTouchEvent(evento);
        }
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }
}
