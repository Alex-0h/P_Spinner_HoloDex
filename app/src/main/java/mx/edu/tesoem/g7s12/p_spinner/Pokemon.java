package mx.edu.tesoem.g7s12.p_spinner;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Un elemento del Spinner: un Pokemon de la Pokedex Nacional.
 *
 * El elemento 0 de la lista es un "marcador" (numero 0) con el texto
 * "Selecciona un Pokemon"; no es seleccionable y sirve como estado inicial.
 */
public class Pokemon {

    private final int numero;          // numero en la Pokedex Nacional (1, 2, 3...)
    private final String nombre;       // nombre en espanol = titulo del articulo
    private final List<String> tipos;  // uno o dos tipos, p. ej. [Planta, Veneno]

    public Pokemon(int numero, String nombre, List<String> tipos) {
        this.numero = numero;
        this.nombre = nombre;
        this.tipos = Collections.unmodifiableList(new ArrayList<>(tipos));
    }

    public static Pokemon marcador(String texto) {
        return new Pokemon(0, texto, Collections.emptyList());
    }

    public boolean esMarcador() {
        return numero == 0;
    }

    public int getNumero() {
        return numero;
    }

    public String getNombre() {
        return nombre;
    }

    public List<String> getTipos() {
        return tipos;
    }

    /** "#0025" */
    public String getNumeroFormateado() {
        return String.format(Locale.ROOT, "#%04d", numero);
    }

    /** Indice de generacion (0 = primera generacion). */
    public int getGeneracion() {
        return TiposPokemon.generacion(numero);
    }

    @Override
    public String toString() {
        return nombre;
    }
}
