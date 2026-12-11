package mx.edu.tesoem.g7s12.p_spinner;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;
import android.widget.TextView;

import java.util.Locale;
import java.util.Random;

/**
 * Efectos de texto futuristas, sin dependencias externas.
 *
 *  - decodificar(): el texto aparece "descifrandose": cada letra muestra
 *    simbolos al azar hasta fijarse en la correcta, de izquierda a derecha.
 *  - escribir(): efecto de terminal (maquina de escribir) con cursor.
 *  - contar(): un numero sube desde 0 hasta su valor.
 *
 * Cada efecto guarda su animador en una etiqueta de la vista, asi que llamar
 * otra vez cancela el anterior.
 */
public final class EfectosTexto {

    private static final String SIMBOLOS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789#$%&*+=<>/";
    private static final Random AZAR = new Random();

    private EfectosTexto() {
    }

    public static void decodificar(TextView vista, String destino, long duracion) {
        cancelar(vista);
        final int n = destino.length();
        ValueAnimator animador = ValueAnimator.ofFloat(0f, 1f);
        animador.setDuration(duracion);
        animador.setInterpolator(new LinearInterpolator());
        animador.addUpdateListener(a -> {
            float f = (float) a.getAnimatedValue();
            int fijas = (int) (f * n);
            StringBuilder sb = new StringBuilder(n);
            sb.append(destino, 0, Math.min(fijas, n));
            for (int i = fijas; i < n; i++) {
                char c = destino.charAt(i);
                sb.append(c == ' ' ? ' ' : SIMBOLOS.charAt(AZAR.nextInt(SIMBOLOS.length())));
            }
            vista.setText(sb);
        });
        animador.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                vista.setText(destino);
            }
        });
        iniciar(vista, animador);
    }

    public static void escribir(TextView vista, String destino, long duracion) {
        cancelar(vista);
        final int n = destino.length();
        ValueAnimator animador = ValueAnimator.ofInt(0, n);
        animador.setDuration(duracion);
        animador.setInterpolator(new LinearInterpolator());
        animador.addUpdateListener(a -> {
            int visibles = (int) a.getAnimatedValue();
            boolean cursor = (a.getCurrentPlayTime() / 120) % 2 == 0;
            vista.setText(destino.substring(0, visibles) + (visibles < n && cursor ? "_" : ""));
        });
        animador.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                vista.setText(destino);
            }
        });
        iniciar(vista, animador);
    }

    public static void contar(TextView vista, int valor, String formato, long duracion) {
        cancelar(vista);
        ValueAnimator animador = ValueAnimator.ofInt(0, valor);
        animador.setDuration(duracion);
        animador.setInterpolator(new DecelerateInterpolator(2f));
        animador.addUpdateListener(a ->
                vista.setText(String.format(Locale.ROOT, formato, (int) a.getAnimatedValue())));
        iniciar(vista, animador);
    }

    public static void cancelar(TextView vista) {
        Object anterior = vista.getTag(R.id.etiqueta_animador_texto);
        if (anterior instanceof ValueAnimator) {
            ((ValueAnimator) anterior).cancel();
        }
        vista.setTag(R.id.etiqueta_animador_texto, null);
    }

    private static void iniciar(TextView vista, ValueAnimator animador) {
        vista.setTag(R.id.etiqueta_animador_texto, animador);
        animador.start();
    }
}
