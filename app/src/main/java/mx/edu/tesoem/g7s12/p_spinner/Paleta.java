package mx.edu.tesoem.g7s12.p_spinner;

import android.content.Context;
import android.graphics.Color;

import androidx.annotation.ColorInt;
import androidx.annotation.ColorRes;

/**
 * Utilidades de color de la HoloDex.
 *
 * Las vistas 3D dibujan con Canvas y necesitan colores como enteros. Para que
 * respeten Material You, no usan colores fijos: leen los roles del tema
 * (colorPrimary, colorTertiary...) a traves de los selectores res/color/holo_*.xml,
 * que el sistema resuelve con el tema de la Activity.
 */
public final class Paleta {

    private Paleta() {
    }

    /** Color por defecto de un selector res/color que apunta a un rol del tema. */
    @ColorInt
    public static int rol(Context contexto, @ColorRes int selector) {
        return contexto.getColorStateList(selector).getDefaultColor();
    }

    /** Mismo color con otra opacidad (0 = transparente, 1 = opaco). */
    @ColorInt
    public static int conAlfa(@ColorInt int color, float alfa) {
        int a = Math.round(Math.max(0f, Math.min(1f, alfa)) * 255f);
        return (color & 0x00FFFFFF) | (a << 24);
    }

    /** Mezcla lineal entre dos colores (t = 0 -> a, t = 1 -> b). */
    @ColorInt
    public static int mezclar(@ColorInt int a, @ColorInt int b, float t) {
        float u = 1f - t;
        return Color.argb(
                Math.round(Color.alpha(a) * u + Color.alpha(b) * t),
                Math.round(Color.red(a) * u + Color.red(b) * t),
                Math.round(Color.green(a) * u + Color.green(b) * t),
                Math.round(Color.blue(a) * u + Color.blue(b) * t));
    }

    /** Aclara un color hacia el blanco (para textos sobre fondos del mismo tono). */
    @ColorInt
    public static int aclarar(@ColorInt int color, float t) {
        return mezclar(color, Color.WHITE, t);
    }
}
