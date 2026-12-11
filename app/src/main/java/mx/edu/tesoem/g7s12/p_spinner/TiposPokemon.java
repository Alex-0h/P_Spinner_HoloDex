package mx.edu.tesoem.g7s12.p_spinner;

import android.content.Context;
import android.graphics.Color;

import androidx.annotation.ColorInt;

import java.text.Normalizer;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Colores neon de cada tipo de Pokemon y datos de generacion.
 *
 * WikiDex escribe los tipos en espanol y con acentos ("Electrico", "Psiquico",
 * "Dragon" con tilde). Para no depender de acentos en el codigo fuente, la
 * clave se normaliza: se quitan los acentos y se pasa a minusculas.
 */
public final class TiposPokemon {

    private static final Map<String, Integer> COLORES = new HashMap<>();

    static {
        COLORES.put("normal", Color.parseColor("#C9C2A6"));
        COLORES.put("fuego", Color.parseColor("#FF6B3D"));
        COLORES.put("agua", Color.parseColor("#3DA5FF"));
        COLORES.put("planta", Color.parseColor("#4CE07A"));
        COLORES.put("electrico", Color.parseColor("#FFD53D"));
        COLORES.put("hielo", Color.parseColor("#7FF0FF"));
        COLORES.put("lucha", Color.parseColor("#FF4D5E"));
        COLORES.put("veneno", Color.parseColor("#C25BFF"));
        COLORES.put("tierra", Color.parseColor("#E8B25A"));
        COLORES.put("volador", Color.parseColor("#9DB4FF"));
        COLORES.put("psiquico", Color.parseColor("#FF5FA8"));
        COLORES.put("bicho", Color.parseColor("#B4E03C"));
        COLORES.put("roca", Color.parseColor("#D4BC6A"));
        COLORES.put("fantasma", Color.parseColor("#9A7CFF"));
        COLORES.put("dragon", Color.parseColor("#7A66FF"));
        COLORES.put("siniestro", Color.parseColor("#A08CB8"));
        COLORES.put("acero", Color.parseColor("#9FD2E0"));
        COLORES.put("hada", Color.parseColor("#FF9EE6"));
        COLORES.put("astral", Color.parseColor("#7DFFE0"));
    }

    /** Limites superiores de cada generacion en la Pokedex Nacional. */
    private static final int[] FIN_GENERACION =
            {151, 251, 386, 493, 649, 721, 809, 905, 1025};
    private static final String[] ROMANOS =
            {"I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
    private static final String[] REGIONES =
            {"KANTO", "JOHTO", "HOENN", "SINNOH", "TESELIA", "KALOS", "ALOLA", "GALAR", "PALDEA"};

    private TiposPokemon() {
    }

    /** Color neon del tipo; si no se reconoce, el color primario del tema. */
    @ColorInt
    public static int color(Context contexto, String tipo) {
        Integer color = COLORES.get(clave(tipo));
        return color != null ? color : Paleta.rol(contexto, R.color.holo_primario);
    }

    /** Color del primer tipo de la lista (el que domina la ficha). */
    @ColorInt
    public static int colorPrincipal(Context contexto, List<String> tipos) {
        if (tipos == null || tipos.isEmpty()) {
            return Paleta.rol(contexto, R.color.holo_primario);
        }
        return color(contexto, tipos.get(0));
    }

    /** Color del segundo tipo o, si solo tiene uno, el terciario del tema. */
    @ColorInt
    public static int colorSecundario(Context contexto, List<String> tipos) {
        if (tipos == null || tipos.size() < 2) {
            return Paleta.rol(contexto, R.color.holo_terciario);
        }
        return color(contexto, tipos.get(1));
    }

    /** Indice de generacion (0 = primera) segun el numero nacional. */
    public static int generacion(int numero) {
        for (int i = 0; i < FIN_GENERACION.length; i++) {
            if (numero <= FIN_GENERACION[i]) {
                return i;
            }
        }
        return FIN_GENERACION.length; // decima generacion o posterior
    }

    /** Texto "GEN I | KANTO" para la ficha. */
    public static String etiquetaGeneracion(Context contexto, int numero) {
        int g = generacion(numero);
        String romano = ROMANOS[Math.min(g, ROMANOS.length - 1)];
        if (g < REGIONES.length) {
            return contexto.getString(R.string.formato_generacion_region, romano, REGIONES[g]);
        }
        return contexto.getString(R.string.formato_generacion, romano);
    }

    static String clave(String tipo) {
        if (tipo == null) {
            return "";
        }
        String sinAcentos = Normalizer.normalize(tipo, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        return sinAcentos.trim().toLowerCase(Locale.ROOT);
    }
}
