package mx.edu.tesoem.g7s12.p_spinner;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.shape.CornerFamily;

/**
 * MaterialCardView con aspecto holografico.
 *
 * - Forma de "placa tecnica": esquinas superior izquierda e inferior derecha
 *   cortadas en bisel (CornerFamily.CUT) y las otras dos casi rectas.
 * - Al tocarla se inclina en 3D hacia el dedo (rotationX / rotationY con una
 *   distancia de camara grande) y aparece un reflejo que sigue al dedo.
 *   Los toques NO se interceptan: el Spinner, los botones y el campo de texto
 *   que contiene siguen funcionando igual.
 * - Encima del contenido dibuja detalles de HUD: los biseles iluminados,
 *   escuadras en las esquinas rectas y marcas en el borde superior.
 */
public class TarjetaHolografica extends MaterialCardView {

    private static final float INCLINACION_MAXIMA = 6f; // grados

    private final float densidad;
    private final float corte;
    private final float radio;
    private final Path contorno = new Path();
    private final RectF arco = new RectF();
    private final Paint pinturaBisel = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pinturaHaloBisel = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pinturaMarca = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pinturaReflejo = new Paint(Paint.ANTI_ALIAS_FLAG);

    private int colorAcento;
    private boolean inclinable = true;
    private float reflejoX = 0.5f;
    private float reflejoY = 0.5f;
    private float intensidadReflejo = 0f;
    private ValueAnimator animadorReflejo;

    public TarjetaHolografica(Context contexto) {
        this(contexto, null);
    }

    public TarjetaHolografica(Context contexto, @Nullable AttributeSet atributos) {
        this(contexto, atributos, com.google.android.material.R.attr.materialCardViewStyle);
    }

    public TarjetaHolografica(Context contexto, @Nullable AttributeSet atributos, int estiloPorDefecto) {
        super(contexto, atributos, estiloPorDefecto);
        densidad = getResources().getDisplayMetrics().density;
        corte = getResources().getDimension(R.dimen.corte_tarjeta);
        radio = getResources().getDimension(R.dimen.radio_tarjeta);
        colorAcento = Paleta.rol(contexto, R.color.holo_primario);

        setShapeAppearanceModel(getShapeAppearanceModel().toBuilder()
                .setTopLeftCorner(CornerFamily.CUT, corte)
                .setBottomRightCorner(CornerFamily.CUT, corte)
                .setTopRightCorner(CornerFamily.ROUNDED, radio)
                .setBottomLeftCorner(CornerFamily.ROUNDED, radio)
                .build());
        setCameraDistance(14000 * densidad);
        setWillNotDraw(false);

        pinturaBisel.setStyle(Paint.Style.STROKE);
        pinturaBisel.setStrokeCap(Paint.Cap.ROUND);
        pinturaBisel.setStrokeWidth(2f * densidad);
        pinturaHaloBisel.setStyle(Paint.Style.STROKE);
        pinturaHaloBisel.setStrokeCap(Paint.Cap.ROUND);
        pinturaHaloBisel.setStrokeWidth(7f * densidad);
        pinturaMarca.setStyle(Paint.Style.STROKE);
        pinturaMarca.setStrokeCap(Paint.Cap.SQUARE);
        pinturaMarca.setStrokeWidth(1.5f * densidad);
    }

    /** Color de los detalles HUD (biseles, escuadras, reflejo). */
    public void setAcento(int color) {
        colorAcento = color;
        invalidate();
    }

    /** Activa o desactiva la inclinacion 3D al tocar. */
    public void setInclinable(boolean inclinable) {
        this.inclinable = inclinable;
    }

    /**
     * Animacion de entrada: la tarjeta sube, gira desde atras sobre el eje X y
     * se enciende. Se usa escalonada para que las tarjetas aparezcan en cascada.
     */
    public void entrar(long retraso) {
        setAlpha(0f);
        setTranslationY(48 * densidad);
        setRotationX(28f);
        setPivotY(0f);
        animate().alpha(1f).translationY(0f).rotationX(0f)
                .setStartDelay(retraso)
                .setDuration(720)
                .setInterpolator(new DecelerateInterpolator(2.2f))
                .withEndAction(this::resetPivot)
                .start();
    }

    // ------------------------------------------------------------------ geometria

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        contorno.reset();
        contorno.moveTo(corte, 0);
        contorno.lineTo(w - radio, 0);
        arco.set(w - 2 * radio, 0, w, 2 * radio);
        contorno.arcTo(arco, -90, 90, false);
        contorno.lineTo(w, h - corte);
        contorno.lineTo(w - corte, h);
        contorno.lineTo(radio, h);
        arco.set(0, h - 2 * radio, 2 * radio, h);
        contorno.arcTo(arco, 90, 90, false);
        contorno.lineTo(0, corte);
        contorno.close();
    }

    // ------------------------------------------------------------------ dibujo HUD

    @Override
    public void onDrawForeground(@NonNull Canvas lienzo) {
        super.onDrawForeground(lienzo);
        float w = getWidth();
        float h = getHeight();
        if (w == 0 || h == 0) {
            return;
        }
        float m = 1.2f * densidad; // separacion respecto al contorno

        // Biseles iluminados (con halo)
        pinturaHaloBisel.setColor(Paleta.conAlfa(colorAcento, 0.22f));
        pinturaBisel.setColor(Paleta.conAlfa(colorAcento, 0.95f));
        lienzo.drawLine(m, corte + m * 0.4f, corte + m * 0.4f, m, pinturaHaloBisel);
        lienzo.drawLine(w - corte - m * 0.4f, h - m, w - m, h - corte - m * 0.4f, pinturaHaloBisel);
        lienzo.drawLine(m, corte + m * 0.4f, corte + m * 0.4f, m, pinturaBisel);
        lienzo.drawLine(w - corte - m * 0.4f, h - m, w - m, h - corte - m * 0.4f, pinturaBisel);

        // Escuadras en las esquinas rectas
        float largo = 14 * densidad;
        float in = 7 * densidad;
        pinturaMarca.setColor(Paleta.conAlfa(colorAcento, 0.7f));
        lienzo.drawLine(w - in - largo, in, w - in, in, pinturaMarca);
        lienzo.drawLine(w - in, in, w - in, in + largo, pinturaMarca);
        lienzo.drawLine(in, h - in - largo, in, h - in, pinturaMarca);
        lienzo.drawLine(in, h - in, in + largo, h - in, pinturaMarca);

        // Marcas en el borde superior, junto al bisel
        pinturaMarca.setColor(Paleta.conAlfa(colorAcento, 0.45f));
        float x = corte + 10 * densidad;
        for (int i = 0; i < 4; i++) {
            float largoMarca = (i == 0 ? 16 : 5) * densidad;
            lienzo.drawLine(x, m * 1.6f, x + largoMarca, m * 1.6f, pinturaMarca);
            x += largoMarca + 4 * densidad;
        }

        // Reflejo que sigue al dedo
        if (intensidadReflejo > 0.01f) {
            float px = reflejoX * w;
            float py = reflejoY * h;
            float d = Math.max(w, h) * 0.55f;
            pinturaReflejo.setShader(new LinearGradient(px - d, py - d * 0.6f, px + d, py + d * 0.6f,
                    new int[]{Color.TRANSPARENT,
                            Paleta.conAlfa(Color.WHITE, 0.10f * intensidadReflejo),
                            Paleta.conAlfa(colorAcento, 0.16f * intensidadReflejo),
                            Color.TRANSPARENT},
                    new float[]{0.25f, 0.47f, 0.53f, 0.75f}, Shader.TileMode.CLAMP));
            lienzo.save();
            lienzo.clipPath(contorno);
            lienzo.drawRect(0, 0, w, h, pinturaReflejo);
            lienzo.restore();
        }
    }

    // ------------------------------------------------------------------ inclinacion 3D

    @Override
    public boolean dispatchTouchEvent(MotionEvent evento) {
        if (inclinable && isEnabled() && getWidth() > 0) {
            switch (evento.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    animarReflejo(1f);
                    inclinarHacia(evento.getX(), evento.getY(), 160);
                    break;
                case MotionEvent.ACTION_MOVE:
                    inclinarHacia(evento.getX(), evento.getY(), 70);
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    animarReflejo(0f);
                    animate().rotationX(0f).rotationY(0f).scaleX(1f).scaleY(1f)
                            .setStartDelay(0)
                            .setDuration(620)
                            .setInterpolator(new OvershootInterpolator(2.4f))
                            .start();
                    break;
                default:
                    break;
            }
        }
        return super.dispatchTouchEvent(evento);
    }

    private void inclinarHacia(float x, float y, long duracion) {
        float nx = Math.max(-1f, Math.min(1f, (x / getWidth()) * 2f - 1f));
        float ny = Math.max(-1f, Math.min(1f, (y / getHeight()) * 2f - 1f));
        reflejoX = x / getWidth();
        reflejoY = y / getHeight();
        // Para tarjetas altas se reduce la inclinacion vertical
        float factorAlto = Math.min(1f, getWidth() / (float) Math.max(1, getHeight()));
        animate().rotationY(nx * INCLINACION_MAXIMA)
                .rotationX(-ny * INCLINACION_MAXIMA * factorAlto)
                .scaleX(0.985f).scaleY(0.985f)
                .setStartDelay(0)
                .setDuration(duracion)
                .setInterpolator(new DecelerateInterpolator())
                .start();
        invalidate();
    }

    private void animarReflejo(float destino) {
        if (animadorReflejo != null) {
            animadorReflejo.cancel();
        }
        animadorReflejo = ValueAnimator.ofFloat(intensidadReflejo, destino);
        animadorReflejo.setDuration(destino > 0 ? 180 : 520);
        animadorReflejo.addUpdateListener(a -> {
            intensidadReflejo = (float) a.getAnimatedValue();
            invalidate();
        });
        animadorReflejo.start();
    }
}
