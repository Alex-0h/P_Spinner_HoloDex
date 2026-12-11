package mx.edu.tesoem.g7s12.p_spinner;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.TypefaceSpan;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.res.ResourcesCompat;

import java.util.List;

/**
 * Adaptador del Spinner de la Pokedex.
 *
 * Usa dos layouts distintos:
 *  - getView():         item_spinner_seleccion.xml, el elemento elegido con el
 *                       Spinner cerrado ("#0025  Pikachu", numero en monoespaciada).
 *  - getDropDownView(): item_spinner_lista.xml, cada fila de la lista desplegable
 *                       con barra del color del tipo, numero, nombre y tipos.
 * Los colores salen de los roles del tema (Paleta) y de TiposPokemon.
 */
public class PokemonSpinnerAdapter extends ArrayAdapter<Pokemon> {

    private static final String PUNTO = "● ";   // circulo negro (punto de color)

    private final LayoutInflater inflador;
    private final Typeface fuenteMono;
    private final Typeface fuenteFuerte;
    private final int colorPrimario;
    private final int colorTexto;
    private final int colorTenue;
    private final int fondoAlterno;

    public PokemonSpinnerAdapter(@NonNull Context contexto,
                                 @NonNull List<Pokemon> pokemon) {
        super(contexto, R.layout.item_spinner_seleccion, pokemon);
        inflador = LayoutInflater.from(contexto);
        fuenteMono = ResourcesCompat.getFont(contexto, R.font.share_tech_mono);
        fuenteFuerte = ResourcesCompat.getFont(contexto, R.font.chakra_semibold);
        colorPrimario = Paleta.rol(contexto, R.color.holo_primario);
        colorTexto = Paleta.rol(contexto, R.color.holo_texto);
        colorTenue = Paleta.rol(contexto, R.color.holo_texto_tenue);
        fondoAlterno = Paleta.conAlfa(colorPrimario, 0.035f);
    }

    // ------------------------------------------------------------------ vista cerrada

    @NonNull
    @Override
    public View getView(int posicion, View vistaReciclada, @NonNull ViewGroup padre) {
        TextView texto = (TextView) (vistaReciclada != null
                ? vistaReciclada
                : inflador.inflate(R.layout.item_spinner_seleccion, padre, false));

        Pokemon pokemon = getItem(posicion);
        if (pokemon == null || pokemon.esMarcador()) {
            texto.setText(pokemon != null ? pokemon.getNombre() : "");
            texto.setTextColor(colorTenue);
        } else {
            SpannableStringBuilder sb = new SpannableStringBuilder();
            agregar(sb, pokemon.getNumeroFormateado(), colorPrimario, fuenteMono);
            sb.append("   ");
            agregar(sb, pokemon.getNombre(), colorTexto, fuenteFuerte);
            texto.setText(sb);
        }
        return texto;
    }

    // ------------------------------------------------------------------ lista desplegable

    @Override
    public View getDropDownView(int posicion, View vistaReciclada,
                                @NonNull ViewGroup padre) {
        View fila = vistaReciclada;
        FilaHolder holder;
        if (fila == null) {
            fila = inflador.inflate(R.layout.item_spinner_lista, padre, false);
            holder = new FilaHolder(fila);
            fila.setTag(holder); // se guardan las referencias de la fila
        } else {
            holder = (FilaHolder) fila.getTag();
        }

        Pokemon pokemon = getItem(posicion);
        fila.setBackgroundColor(posicion % 2 == 0 ? fondoAlterno : Color.TRANSPARENT);
        if (pokemon == null || pokemon.esMarcador()) {
            holder.numero.setText("");
            holder.nombre.setText(pokemon != null ? pokemon.getNombre() : "");
            holder.nombre.setTextColor(colorTenue);
            holder.tipos.setVisibility(View.GONE);
            holder.barra.setVisibility(View.INVISIBLE);
        } else {
            Context c = getContext();
            holder.numero.setText(pokemon.getNumeroFormateado());
            holder.nombre.setText(pokemon.getNombre());
            holder.nombre.setTextColor(colorTexto);
            holder.barra.setVisibility(View.VISIBLE);
            holder.barra.setBackgroundTintList(ColorStateList.valueOf(
                    TiposPokemon.colorPrincipal(c, pokemon.getTipos())));

            SpannableStringBuilder sb = new SpannableStringBuilder();
            for (String tipo : pokemon.getTipos()) {
                if (sb.length() > 0) {
                    sb.append("    ");
                }
                int inicio = sb.length();
                sb.append(PUNTO);
                sb.setSpan(new ForegroundColorSpan(TiposPokemon.color(c, tipo)),
                        inicio, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                sb.setSpan(new RelativeSizeSpan(0.8f),
                        inicio, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                sb.append(tipo);
            }
            holder.tipos.setText(sb);
            holder.tipos.setVisibility(sb.length() > 0 ? View.VISIBLE : View.GONE);
        }
        fila.setEnabled(isEnabled(posicion));
        return fila;
    }

    /** El marcador (posicion 0) no se puede elegir en la lista. */
    @Override
    public boolean isEnabled(int posicion) {
        return posicion != 0;
    }

    @Override
    public boolean areAllItemsEnabled() {
        return false;
    }

    private static void agregar(SpannableStringBuilder sb, String texto, int color, Typeface fuente) {
        int inicio = sb.length();
        sb.append(texto);
        sb.setSpan(new ForegroundColorSpan(color), inicio, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        if (fuente != null) {
            sb.setSpan(new TypefaceSpan(fuente), inicio, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
    }

    /** Patron ViewHolder: evita llamar a findViewById en cada fila reciclada. */
    private static class FilaHolder {
        final View barra;
        final TextView numero;
        final TextView nombre;
        final TextView tipos;

        FilaHolder(View fila) {
            barra = fila.findViewById(R.id.barraTipoFila);
            numero = fila.findViewById(R.id.textoNumeroFila);
            nombre = fila.findViewById(R.id.textoNombreFila);
            tipos = fila.findViewById(R.id.textoTiposFila);
        }
    }
}
