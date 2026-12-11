package mx.edu.tesoem.g7s12.p_spinner;

import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;

import com.google.android.material.color.DynamicColors;
import com.google.android.material.color.DynamicColorsOptions;

/**
 * Clase Application de la practica.
 *
 * Android crea una sola instancia de esta clase antes que cualquier Activity;
 * por eso es el lugar indicado para activar Material You (color dinamico).
 * Se registra en el manifiesto con android:name=".PokedexApp".
 *
 * La HoloDex tiene dos modos de color:
 *  - Neon (por defecto): la paleta cian/magenta definida en themes.xml.
 *  - Material You: DynamicColors reemplaza los roles por los del fondo de
 *    pantalla. Se activa desde el menu de la barra superior.
 * La condicion (precondition) se evalua antes de crear cada Activity, asi que
 * basta con recrear la Activity para cambiar de modo sin reiniciar la app.
 */
public class PokedexApp extends Application {

    private static final String PREFERENCIAS = "holodex";
    private static final String CLAVE_MATERIAL_YOU = "material_you";

    @Override
    public void onCreate() {
        super.onCreate();
        DynamicColorsOptions opciones = new DynamicColorsOptions.Builder()
                .setPrecondition((actividad, tema) -> usaMaterialYou(actividad))
                .build();
        // En dispositivos sin soporte de color dinamico no hace nada.
        DynamicColors.applyToActivitiesIfAvailable(this, opciones);
    }

    public static boolean usaMaterialYou(Context contexto) {
        return preferencias(contexto).getBoolean(CLAVE_MATERIAL_YOU, false);
    }

    public static void guardarMaterialYou(Context contexto, boolean activo) {
        preferencias(contexto).edit().putBoolean(CLAVE_MATERIAL_YOU, activo).apply();
    }

    private static SharedPreferences preferencias(Context contexto) {
        return contexto.getApplicationContext()
                .getSharedPreferences(PREFERENCIAS, Context.MODE_PRIVATE);
    }
}
