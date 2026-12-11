package mx.edu.tesoem.g7s12.p_spinner;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.util.LruCache;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.view.inputmethod.EditorInfo;
import android.widget.AdapterView;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.PopupWindow;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.res.ResourcesCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.widget.NestedScrollView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.color.DynamicColors;
import com.google.android.material.imageview.ShapeableImageView;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.shape.CornerFamily;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;

/**
 * Pantalla unica de la HoloDex.
 *
 * Flujo (igual que la practica original, con capa visual futurista):
 *  1. Al abrir descarga de WikiDex la lista de la Pokedex Nacional y llena el Spinner.
 *  2. Elegir un Pokemon en el Spinner (o buscarlo por nombre / numero) actualiza
 *     la tarjeta del objetivo y el escenario 3D, y abre su ficha flotante.
 *  3. La ficha es un PopupWindow que se cierra al tocar fuera de ella; descarga
 *     la descripcion y la imagen del articulo de WikiDex en hilos de fondo.
 */
public class MainActivity extends AppCompatActivity
        implements AdapterView.OnItemSelectedListener {

    private static final String TAG = "HoloDex"; // etiqueta de los mensajes en Logcat

    // Vistas de la pantalla
    private View raiz;
    private View contenido;
    private FondoHolograficoView fondo;
    private MaterialToolbar barraSuperior;
    private NestedScrollView desplazamiento;
    private OrbePokeball3DView orbe;
    private TextView textoHeroNumero;
    private TextView textoHeroNombre;
    private TextView textoHeroDetalle;
    private TarjetaHolografica[] tarjetas;
    private TarjetaHolografica tarjetaPokedex;
    private TextInputLayout campoBusqueda;
    private TextInputEditText textoBusqueda;
    private Button botonBuscar;
    private Spinner spinnerPokemon;
    private ShapeableImageView miniaturaObjetivo;
    private TextView textoObjetivoNumero;
    private TextView textoObjetivoNombre;
    private ChipGroup grupoTiposObjetivo;
    private Button botonVerFicha;
    private LinearProgressIndicator indicadorCarga;
    private TextView textoEstado;
    private TextView textoIndicadorEnlace;
    private Button botonReintentar;
    private TextView statTotal;
    private TextView statTipos;
    private TextView statDobleTipo;
    private TextView statGeneraciones;

    // Datos
    private final List<Pokemon> pokedex = new ArrayList<>();
    private PokemonSpinnerAdapter adaptador;
    private WikiDexCliente wikidex;
    private final LruCache<String, Bitmap> imagenes = new LruCache<>(30);
    private final Random azar = new Random();
    private Typeface fuenteChip;
    private float dp;

    // Ficha flotante
    private PopupWindow fichaFlotante;
    private int solicitudActual = 0;
    private SensorInclinacion sensorFicha;
    private final List<ValueAnimator> animacionesFicha = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_main);

        dp = getResources().getDisplayMetrics().density;
        fuenteChip = ResourcesCompat.getFont(this, R.font.chakra_semibold);
        wikidex = new WikiDexCliente();
        enlazarVistas();

        // El fondo ocupa toda la pantalla; el contenido respeta barras del sistema y teclado.
        int separacionLista =
                getResources().getDimensionPixelSize(R.dimen.separacion_lista_spinner);
        ViewCompat.setOnApplyWindowInsetsListener(contenido, (v, insets) -> {
            int tipos = WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.ime();
            Insets barras = insets.getInsets(tipos);
            v.setPadding(barras.left, barras.top, barras.right, barras.bottom);

            int barraNavegacion =
                    insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom;
            spinnerPokemon.setDropDownVerticalOffset(separacionLista + barraNavegacion);
            return insets;
        });

        configurarBarraSuperior();
        configurarEscenario();
        configurarBuscador();
        configurarSpinner();
        configurarCarga();
        animarEntrada();
        cargarPokedex();
    }

    @Override
    protected void onDestroy() {
        cerrarFicha();      // evita "window leaked" si la ficha sigue abierta
        wikidex.cerrar();   // detiene hilos y descarta respuestas pendientes
        super.onDestroy();
    }

    // ================================================================== enlace

    private void enlazarVistas() {
        raiz = findViewById(R.id.main);
        contenido = findViewById(R.id.contenido);
        fondo = findViewById(R.id.fondoHolografico);
        barraSuperior = findViewById(R.id.barraSuperior);
        desplazamiento = findViewById(R.id.desplazamiento);
        orbe = findViewById(R.id.orbe);
        textoHeroNumero = findViewById(R.id.textoHeroNumero);
        textoHeroNombre = findViewById(R.id.textoHeroNombre);
        textoHeroDetalle = findViewById(R.id.textoHeroDetalle);
        tarjetaPokedex = findViewById(R.id.tarjetaPokedex);
        tarjetas = new TarjetaHolografica[]{
                findViewById(R.id.tarjetaBusqueda),
                tarjetaPokedex,
                findViewById(R.id.tarjetaEstado),
                findViewById(R.id.tarjetaTelemetria)};
        campoBusqueda = findViewById(R.id.campoBusqueda);
        textoBusqueda = findViewById(R.id.textoBusqueda);
        botonBuscar = findViewById(R.id.botonBuscar);
        spinnerPokemon = findViewById(R.id.spinnerPokemon);
        miniaturaObjetivo = findViewById(R.id.miniaturaObjetivo);
        textoObjetivoNumero = findViewById(R.id.textoObjetivoNumero);
        textoObjetivoNombre = findViewById(R.id.textoObjetivoNombre);
        grupoTiposObjetivo = findViewById(R.id.grupoTiposObjetivo);
        botonVerFicha = findViewById(R.id.botonVerFicha);
        indicadorCarga = findViewById(R.id.indicadorCarga);
        textoEstado = findViewById(R.id.textoEstado);
        textoIndicadorEnlace = findViewById(R.id.textoIndicadorEnlace);
        botonReintentar = findViewById(R.id.botonReintentar);
        statTotal = findViewById(R.id.statTotal);
        statTipos = findViewById(R.id.statTipos);
        statDobleTipo = findViewById(R.id.statDobleTipo);
        statGeneraciones = findViewById(R.id.statGeneraciones);
    }

    // ================================================================== 1. barra superior

    private void configurarBarraSuperior() {
        MenuItem materialYou = barraSuperior.getMenu().findItem(R.id.accion_material_you);
        materialYou.setChecked(PokedexApp.usaMaterialYou(this));
        materialYou.setEnabled(DynamicColors.isDynamicColorAvailable());

        barraSuperior.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.accion_recargar) {
                cargarPokedex();
                return true;
            }
            if (item.getItemId() == R.id.accion_material_you) {
                boolean activar = !item.isChecked();
                PokedexApp.guardarMaterialYou(this, activar);
                cerrarFicha();
                recreate(); // la Activity se crea de nuevo con la otra paleta
                return true;
            }
            return false;
        });
    }

    // ================================================================== escenario 3D

    private void configurarEscenario() {
        int primario = Paleta.rol(this, R.color.holo_primario);
        textoHeroNombre.setShadowLayer(16 * dp, 0, 0, Paleta.conAlfa(primario, 0.75f));

        // Paralaje: al desplazar, el fondo y la esfera se mueven a distinta velocidad.
        desplazamiento.setOnScrollChangeListener(
                (View.OnScrollChangeListener) (v, x, y, viejoX, viejoY) -> {
                    fondo.setDesplazamiento(y);
                    orbe.setTranslationY(y * 0.35f);
                    orbe.setAlpha(Math.max(0.2f, 1f - y / (420f * dp)));
                });

        // Tocar la esfera elige un Pokemon al azar ("escaneo aleatorio").
        orbe.setOnClickListener(v -> {
            if (spinnerPokemon.isEnabled() && pokedex.size() > 1) {
                seleccionarYMostrar(1 + azar.nextInt(pokedex.size() - 1));
            }
        });
    }

    private void animarEntrada() {
        orbe.setAlpha(0f);
        orbe.setScaleX(0.6f);
        orbe.setScaleY(0.6f);
        orbe.animate().alpha(1f).scaleX(1f).scaleY(1f)
                .setDuration(900).setInterpolator(new OvershootInterpolator(1.2f)).start();
        for (int i = 0; i < tarjetas.length; i++) {
            tarjetas[i].entrar(250 + i * 120L);
        }
        EfectosTexto.decodificar(textoHeroNombre, getString(R.string.hero_sin_seleccion), 900);
    }

    // ================================================================== 2. buscador

    private void configurarBuscador() {
        botonBuscar.setOnClickListener(v -> buscarPokemon());

        textoBusqueda.setOnEditorActionListener((v, accion, evento) -> {
            if (accion == EditorInfo.IME_ACTION_SEARCH) {
                buscarPokemon();
                return true;
            }
            return false;
        });

        textoBusqueda.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int i, int c, int d) {
            }

            @Override
            public void onTextChanged(CharSequence s, int i, int a, int c) {
                campoBusqueda.setError(null);
                campoBusqueda.setHelperText(getString(R.string.ayuda_busqueda));
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
    }

    /**
     * Busca por nombre completo, parte del nombre o numero. Si hay varias
     * coincidencias, cada pulsacion de Buscar salta a la siguiente.
     */
    private void buscarPokemon() {
        Editable editable = textoBusqueda.getText();
        String escrito = editable != null ? editable.toString().trim() : "";
        String consulta = normalizar(escrito);
        if (consulta.isEmpty()) {
            campoBusqueda.setError(getString(R.string.error_busqueda_vacia));
            return;
        }

        List<Integer> coincidencias = new ArrayList<>();
        for (int i = 1; i < pokedex.size(); i++) {
            if (coincide(pokedex.get(i), consulta)) {
                coincidencias.add(i);
            }
        }
        if (coincidencias.isEmpty()) {
            campoBusqueda.setError(
                    getString(R.string.error_sin_coincidencias, escrito));
            campoBusqueda.performHapticFeedback(HapticFeedbackConstants.REJECT);
            return;
        }

        int actual = spinnerPokemon.getSelectedItemPosition();
        int indice = 0;
        for (int k = 0; k < coincidencias.size(); k++) {
            if (coincidencias.get(k) > actual) {
                indice = k;
                break;
            }
        }

        campoBusqueda.setError(null);
        campoBusqueda.setHelperText(getString(R.string.ayuda_coincidencia,
                indice + 1, coincidencias.size()));
        ocultarTeclado();
        seleccionarYMostrar(coincidencias.get(indice));
    }

    private static boolean coincide(Pokemon pokemon, String consulta) {
        if (consulta.matches("\\d+")) {
            String sinCeros = consulta.replaceFirst("^0+(?!$)", ""); // "025" -> "25"
            return String.valueOf(pokemon.getNumero()).equals(sinCeros);
        }
        return normalizar(pokemon.getNombre()).contains(consulta);
    }

    // ================================================================== 3. spinner

    private void configurarSpinner() {
        pokedex.add(Pokemon.marcador(getString(R.string.spinner_marcador)));
        adaptador = new PokemonSpinnerAdapter(this, pokedex);
        spinnerPokemon.setAdapter(adaptador);
        spinnerPokemon.setOnItemSelectedListener(this);

        botonVerFicha.setOnClickListener(v -> {
            Pokemon elegido = (Pokemon) spinnerPokemon.getSelectedItem();
            if (elegido != null && !elegido.esMarcador()) {
                mostrarFicha(elegido);
            }
        });
    }

    @Override
    public void onItemSelected(AdapterView<?> padre, View vista,
                               int posicion, long id) {
        Pokemon pokemon = adaptador.getItem(posicion);
        boolean esPokemon = pokemon != null && !pokemon.esMarcador();
        botonVerFicha.setEnabled(esPokemon);
        if (esPokemon) {
            spinnerPokemon.performHapticFeedback(HapticFeedbackConstants.CONFIRM);
            actualizarObjetivo(pokemon);
            mostrarFicha(pokemon);
        } else {
            limpiarObjetivo();
        }
    }

    @Override
    public void onNothingSelected(AdapterView<?> padre) {
        botonVerFicha.setEnabled(false);
    }

    /** Selecciona una posicion; si ya estaba elegida, vuelve a abrir su ficha. */
    private void seleccionarYMostrar(int posicion) {
        if (spinnerPokemon.getSelectedItemPosition() == posicion) {
            mostrarFicha(pokedex.get(posicion));
        } else {
            spinnerPokemon.setSelection(posicion); // -> onItemSelected -> mostrarFicha
        }
    }

    /** Lleva el Pokemon elegido al escenario 3D y a la tarjeta del Spinner. */
    private void actualizarObjetivo(Pokemon pokemon) {
        int c1 = TiposPokemon.colorPrincipal(this, pokemon.getTipos());
        int c2 = TiposPokemon.colorSecundario(this, pokemon.getTipos());

        orbe.setAcento(c1, c2);
        orbe.impulsar();
        textoHeroNumero.setText(pokemon.getNumeroFormateado());
        textoHeroNombre.setShadowLayer(16 * dp, 0, 0, Paleta.conAlfa(c1, 0.8f));
        EfectosTexto.decodificar(textoHeroNombre,
                pokemon.getNombre().toUpperCase(Locale.ROOT), 650);
        String tipos = pokemon.getTipos().isEmpty()
                ? getString(R.string.sin_tipo)
                : String.join(" / ", pokemon.getTipos());
        textoHeroDetalle.setText(TiposPokemon.etiquetaGeneracion(this, pokemon.getNumero())
                + "  //  " + tipos.toUpperCase(Locale.ROOT));
        textoHeroDetalle.setTextColor(c1);

        tarjetaPokedex.setAcento(c1);
        textoObjetivoNumero.setText(pokemon.getNumeroFormateado());
        textoObjetivoNumero.setTextColor(c1);
        textoObjetivoNombre.setText(pokemon.getNombre());
        grupoTiposObjetivo.removeAllViews();
        for (String tipo : pokemon.getTipos()) {
            grupoTiposObjetivo.addView(crearChipTipo(tipo, true));
        }
        miniaturaObjetivo.setStrokeColor(ColorStateList.valueOf(Paleta.conAlfa(c1, 0.8f)));
        Bitmap guardada = imagenes.get(pokemon.getNombre());
        if (guardada != null) {
            ponerMiniatura(guardada);
        } else {
            miniaturaObjetivo.setImageResource(R.drawable.ic_image);
            int relleno = Math.round(18 * dp);
            miniaturaObjetivo.setPadding(relleno, relleno, relleno, relleno);
        }
    }

    private void limpiarObjetivo() {
        int primario = Paleta.rol(this, R.color.holo_primario);
        orbe.restablecerAcento();
        textoHeroNumero.setText(R.string.hero_numero_vacio);
        textoHeroNombre.setShadowLayer(16 * dp, 0, 0, Paleta.conAlfa(primario, 0.75f));
        textoHeroNombre.setText(R.string.hero_sin_seleccion);
        textoHeroDetalle.setText(R.string.descripcion_spinner);
        textoHeroDetalle.setTextColor(Paleta.rol(this, R.color.holo_texto_tenue));
        tarjetaPokedex.setAcento(primario);
        textoObjetivoNumero.setText(R.string.seleccion_vacia_titulo);
        textoObjetivoNumero.setTextColor(primario);
        textoObjetivoNombre.setText(R.string.seleccion_vacia_detalle);
        grupoTiposObjetivo.removeAllViews();
        miniaturaObjetivo.setStrokeColor(ColorStateList.valueOf(Paleta.conAlfa(primario, 0.55f)));
        miniaturaObjetivo.setImageResource(R.drawable.ic_image);
        int relleno = Math.round(18 * dp);
        miniaturaObjetivo.setPadding(relleno, relleno, relleno, relleno);
    }

    private void ponerMiniatura(Bitmap bitmap) {
        int relleno = Math.round(4 * dp);
        miniaturaObjetivo.setPadding(relleno, relleno, relleno, relleno);
        miniaturaObjetivo.setImageBitmap(bitmap);
        miniaturaObjetivo.setAlpha(0f);
        miniaturaObjetivo.animate().alpha(1f).setDuration(400).start();
    }

    /** Chip de tipo con el color neon del tipo y esquinas biseladas. */
    private Chip crearChipTipo(String tipo, boolean pequeno) {
        int color = TiposPokemon.color(this, tipo);
        Chip chip = new Chip(this);
        chip.setText(tipo.toUpperCase(Locale.ROOT));
        chip.setTypeface(fuenteChip);
        chip.setLetterSpacing(0.08f);
        chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, pequeno ? 10.5f : 12f);
        chip.setTextColor(Paleta.aclarar(color, 0.35f));
        chip.setChipBackgroundColor(ColorStateList.valueOf(Paleta.conAlfa(color, 0.16f)));
        chip.setChipStrokeColor(ColorStateList.valueOf(Paleta.conAlfa(color, 0.85f)));
        chip.setChipStrokeWidth(1f * dp);
        chip.setShapeAppearanceModel(chip.getShapeAppearanceModel().toBuilder()
                .setAllCorners(CornerFamily.CUT, 6 * dp)
                .build());

        GradientDrawable punto = new GradientDrawable();
        punto.setShape(GradientDrawable.OVAL);
        punto.setColor(color);
        chip.setChipIcon(punto);
        chip.setChipIconSize(7 * dp);
        chip.setChipIconVisible(true);
        chip.setIconStartPadding(4 * dp);

        chip.setEnsureMinTouchTargetSize(false);
        chip.setChipMinHeight((pequeno ? 24 : 30) * dp);
        chip.setClickable(false);
        chip.setFocusable(false);
        return chip;
    }

    // ================================================================== 4. estado de la carga

    private void configurarCarga() {
        botonReintentar.setOnClickListener(v -> cargarPokedex());
    }

    private void cargarPokedex() {
        cerrarFicha();
        if (!hayConexion()) {
            mostrarError(getString(R.string.error_sin_conexion));
            return;
        }
        indicadorCarga.show();
        textoEstado.setText(R.string.estado_cargando);
        ponerEnlace(R.string.estado_sincronizando, Paleta.rol(this, R.color.holo_primario));
        botonReintentar.setVisibility(View.GONE);
        spinnerPokemon.setEnabled(false);
        botonBuscar.setEnabled(false);
        barraSuperior.setSubtitle(R.string.subtitulo_cargando);

        wikidex.obtenerPokedex(new WikiDexCliente.Respuesta<List<Pokemon>>() {
            @Override
            public void exito(List<Pokemon> lista) {
                Pokemon marcador = pokedex.get(0);
                pokedex.clear();
                pokedex.add(marcador);
                pokedex.addAll(lista);
                adaptador.notifyDataSetChanged();
                spinnerPokemon.setSelection(0);

                spinnerPokemon.setEnabled(true);
                botonBuscar.setEnabled(true);
                indicadorCarga.hide();
                EfectosTexto.escribir(textoEstado,
                        getString(R.string.estado_listo, lista.size()), 900);
                ponerEnlace(R.string.estado_en_linea, Paleta.rol(MainActivity.this, R.color.holo_primario));
                barraSuperior.setSubtitle(getResources().getQuantityString(
                        R.plurals.subtitulo_total, lista.size(), lista.size()));
                calcularTelemetria(lista);
            }

            @Override
            public void error(Exception causa) {
                mostrarError(getString(R.string.error_carga, causa.getMessage()));
            }
        });
    }

    private void mostrarError(String mensaje) {
        indicadorCarga.hide();
        textoEstado.setText(mensaje);
        ponerEnlace(R.string.estado_fuera_linea, Paleta.rol(this, R.color.holo_error));
        botonReintentar.setVisibility(View.VISIBLE);
    }

    private void ponerEnlace(int texto, int color) {
        textoIndicadorEnlace.setText(texto);
        textoIndicadorEnlace.setTextColor(color);
    }

    // ================================================================== 5. telemetria

    private void calcularTelemetria(List<Pokemon> lista) {
        Set<String> tipos = new HashSet<>();
        Set<Integer> generaciones = new HashSet<>();
        int dobles = 0;
        for (Pokemon p : lista) {
            for (String t : p.getTipos()) {
                tipos.add(TiposPokemon.clave(t));
            }
            if (p.getTipos().size() >= 2) {
                dobles++;
            }
            generaciones.add(p.getGeneracion());
        }
        int porcentaje = lista.isEmpty() ? 0 : Math.round(dobles * 100f / lista.size());
        EfectosTexto.contar(statTotal, lista.size(), "%d", 1600);
        EfectosTexto.contar(statTipos, tipos.size(), "%d", 1300);
        EfectosTexto.contar(statDobleTipo, porcentaje, "%d%%", 1400);
        EfectosTexto.contar(statGeneraciones, generaciones.size(), "%d", 1100);
    }

    // ================================================================== ficha flotante

    /**
     * Abre la ficha del Pokemon en un PopupWindow centrado.
     * focusable = true + setOutsideTouchable(true): un toque fuera la cierra.
     */
    private void mostrarFicha(Pokemon pokemon) {
        cerrarFicha();

        View vista = getLayoutInflater().inflate(R.layout.popup_pokemon, null);
        TarjetaHolografica tarjeta = vista.findViewById(R.id.fichaTarjeta);
        TextView textoNumero = vista.findViewById(R.id.textoNumero);
        TextView textoGeneracion = vista.findViewById(R.id.textoGeneracion);
        TextView textoNombre = vista.findViewById(R.id.textoNombre);
        ChipGroup grupoTipos = vista.findViewById(R.id.grupoTipos);
        View escenario = vista.findViewById(R.id.escenarioFicha);
        ProyectorHolograficoView proyector = vista.findViewById(R.id.proyector);
        ImageView imagen = vista.findViewById(R.id.imagenPokemon);
        TextView textoEscaneo = vista.findViewById(R.id.textoEscaneo);
        LinearProgressIndicator progreso = vista.findViewById(R.id.progresoDetalle);

        int c1 = TiposPokemon.colorPrincipal(this, pokemon.getTipos());
        int c2 = TiposPokemon.colorSecundario(this, pokemon.getTipos());

        // Colores del tipo
        tarjeta.setAcento(c1);
        tarjeta.setStrokeColor(ColorStateList.valueOf(Paleta.conAlfa(c1, 0.6f)));
        tarjeta.setCardElevation(getResources().getDimension(R.dimen.elevacion_ficha));
        tarjeta.setOutlineSpotShadowColor(c1);
        tarjeta.setOutlineAmbientShadowColor(c1);
        proyector.setColores(c1, c2);
        textoNumero.setTextColor(c1);
        textoGeneracion.setTextColor(c1);
        textoEscaneo.setTextColor(c1);
        progreso.setIndicatorColor(c1);
        progreso.setTrackColor(Paleta.conAlfa(c1, 0.16f));
        textoNombre.setShadowLayer(14 * dp, 0, 0, Paleta.conAlfa(c1, 0.7f));

        // Datos que ya se conocen
        textoNumero.setText(pokemon.getNumeroFormateado());
        textoGeneracion.setText(TiposPokemon.etiquetaGeneracion(this, pokemon.getNumero()));
        EfectosTexto.decodificar(textoNombre, pokemon.getNombre(), 600);
        for (String tipo : pokemon.getTipos()) {
            grupoTipos.addView(crearChipTipo(tipo, false));
        }

        // Tamano: ancho de la pantalla menos margenes, con un maximo; el halo va aparte.
        int margen = getResources().getDimensionPixelSize(R.dimen.margen_ficha);
        int halo = getResources().getDimensionPixelSize(R.dimen.halo_ficha);
        int anchoPantalla = getResources().getDisplayMetrics().widthPixels;
        int anchoTarjeta = Math.min(anchoPantalla - 2 * margen,
                getResources().getDimensionPixelSize(R.dimen.ancho_maximo_ficha));
        int ancho = Math.min(anchoPantalla, anchoTarjeta + 2 * halo);

        PopupWindow ficha = new PopupWindow(vista, ancho,
                ViewGroup.LayoutParams.WRAP_CONTENT, true);
        ficha.setOutsideTouchable(true);
        ficha.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        ficha.setAnimationStyle(R.style.Animacion_HoloDex_Ficha);
        ficha.setOnDismissListener(() -> {
            if (fichaFlotante == ficha) {
                fichaFlotante = null;
                solicitudActual++; // las respuestas que lleguen tarde ya no se aplican
                detenerEfectosFicha();
            }
        });
        fichaFlotante = ficha;
        ficha.showAtLocation(raiz, Gravity.CENTER, 0, 0);
        atenuarFondo(ficha);
        animarFicha(tarjeta, escenario, proyector, imagen);

        cargarDescripcion(pokemon, vista);
    }

    /** Oscurece y, si el equipo lo permite, desenfoca la pantalla detras de la ficha. */
    private void atenuarFondo(PopupWindow ficha) {
        View decoracion = ficha.getContentView().getRootView();
        ViewGroup.LayoutParams parametros = decoracion.getLayoutParams();
        if (!(parametros instanceof WindowManager.LayoutParams)) {
            return;
        }
        WindowManager.LayoutParams lp = (WindowManager.LayoutParams) parametros;
        lp.flags |= WindowManager.LayoutParams.FLAG_DIM_BEHIND;
        lp.dimAmount = 0.62f;
        WindowManager gestor = getSystemService(WindowManager.class);
        if (gestor.isCrossWindowBlurEnabled()) {
            lp.flags |= WindowManager.LayoutParams.FLAG_BLUR_BEHIND;
            lp.setBlurBehindRadius(getResources().getDimensionPixelSize(R.dimen.desenfoque_ficha));
        }
        gestor.updateViewLayout(decoracion, lp);
    }

    /**
     * Entrada 3D de la ficha y animaciones continuas del holograma:
     *  - la tarjeta gira sobre el eje Y desde -75 grados y se escala,
     *  - la imagen flota (traslacion Y) y oscila como una plataforma giratoria (rotacion Y),
     *  - el sensor de gravedad inclina el escenario (paralaje 3D).
     */
    private void animarFicha(TarjetaHolografica tarjeta, View escenario,
                             ProyectorHolograficoView proyector, ImageView imagen) {
        tarjeta.setRotationY(-75f);
        tarjeta.setScaleX(0.85f);
        tarjeta.setScaleY(0.85f);
        tarjeta.setAlpha(0f);
        tarjeta.animate().rotationY(0f).scaleX(1f).scaleY(1f).alpha(1f)
                .setDuration(700)
                .setInterpolator(new OvershootInterpolator(0.9f))
                .start();

        imagen.setCameraDistance(9000 * dp);
        escenario.setCameraDistance(12000 * dp);

        ObjectAnimator flotar = ObjectAnimator.ofFloat(imagen, View.TRANSLATION_Y, -7 * dp, 7 * dp);
        flotar.setDuration(2300);
        flotar.setRepeatMode(ValueAnimator.REVERSE);
        flotar.setRepeatCount(ValueAnimator.INFINITE);
        flotar.setInterpolator(new AccelerateDecelerateInterpolator());
        flotar.start();

        ObjectAnimator oscilar = ObjectAnimator.ofFloat(imagen, View.ROTATION_Y, -18f, 18f);
        oscilar.setDuration(3400);
        oscilar.setRepeatMode(ValueAnimator.REVERSE);
        oscilar.setRepeatCount(ValueAnimator.INFINITE);
        oscilar.setInterpolator(new AccelerateDecelerateInterpolator());
        oscilar.start();

        animacionesFicha.add(flotar);
        animacionesFicha.add(oscilar);

        sensorFicha = new SensorInclinacion(this, (x, y) -> {
            escenario.setRotationY(x * 12f);
            escenario.setRotationX(-y * 8f);
            proyector.setTranslationX(-x * 6 * dp);
            imagen.setTranslationX(x * 14 * dp);
        });
        sensorFicha.iniciar();
    }

    private void detenerEfectosFicha() {
        for (ValueAnimator a : animacionesFicha) {
            a.cancel();
        }
        animacionesFicha.clear();
        if (sensorFicha != null) {
            sensorFicha.detener();
            sensorFicha = null;
        }
    }

    private void cargarDescripcion(Pokemon pokemon, View vista) {
        final int solicitud = ++solicitudActual;
        LinearProgressIndicator progreso = vista.findViewById(R.id.progresoDetalle);
        TextView descripcion = vista.findViewById(R.id.textoDescripcion);
        ImageView imagen = vista.findViewById(R.id.imagenPokemon);
        TextView textoEscaneo = vista.findViewById(R.id.textoEscaneo);
        ProyectorHolograficoView proyector = vista.findViewById(R.id.proyector);
        Button botonWikidex = vista.findViewById(R.id.botonAbrirWikidex);

        // Si la imagen ya se descargo antes, se proyecta de inmediato.
        Bitmap guardada = imagenes.get(pokemon.getNombre());
        if (guardada != null) {
            materializar(imagen, guardada, textoEscaneo, proyector);
        }

        wikidex.obtenerDetalle(pokemon.getNombre(),
                new WikiDexCliente.Respuesta<DetallePokemon>() {
            @Override
            public void exito(DetallePokemon detalle) {
                if (solicitud != solicitudActual) {
                    return; // la ficha se cerro o ya se abrio otra
                }
                progreso.setVisibility(View.GONE); // GONE: no deja hueco en la ficha
                String texto = detalle.getDescripcion().isEmpty()
                        ? getString(R.string.ficha_sin_descripcion)
                        : detalle.getDescripcion();
                EfectosTexto.escribir(descripcion, texto, Math.min(2400, 12L * texto.length()));
                configurarAcciones(botonWikidex, detalle.getUrlPagina());
                if (guardada == null) {
                    if (detalle.getUrlImagen() != null) {
                        cargarImagen(pokemon, detalle.getUrlImagen(), vista, solicitud);
                    } else {
                        textoEscaneo.setText(R.string.ficha_sin_imagen);
                        proyector.setEscaneando(false);
                    }
                }
            }

            @Override
            public void error(Exception causa) {
                if (solicitud == solicitudActual) {
                    progreso.setVisibility(View.GONE);
                    descripcion.setText(
                            getString(R.string.ficha_error, causa.getMessage()));
                    proyector.setEscaneando(false);
                }
            }
        });
    }

    private void cargarImagen(Pokemon pokemon, String url, View vista, int solicitud) {
        ImageView imagen = vista.findViewById(R.id.imagenPokemon);
        TextView textoEscaneo = vista.findViewById(R.id.textoEscaneo);
        ProyectorHolograficoView proyector = vista.findViewById(R.id.proyector);

        wikidex.descargarImagen(url, new WikiDexCliente.Respuesta<Bitmap>() {
            @Override
            public void exito(Bitmap bitmap) {
                imagenes.put(pokemon.getNombre(), bitmap);
                Pokemon elegido = (Pokemon) spinnerPokemon.getSelectedItem();
                if (elegido != null && elegido.getNombre().equals(pokemon.getNombre())) {
                    ponerMiniatura(bitmap);
                }
                if (solicitud == solicitudActual) {
                    materializar(imagen, bitmap, textoEscaneo, proyector);
                }
            }

            @Override
            public void error(Exception causa) {
                Log.w(TAG, "Sin imagen para " + pokemon.getNombre(), causa);
                if (solicitud == solicitudActual) {
                    textoEscaneo.setText(R.string.ficha_sin_imagen);
                    proyector.setEscaneando(false);
                }
            }
        });
    }

    /** La imagen "se materializa": crece desde una linea, como un holograma. */
    private void materializar(ImageView imagen, Bitmap bitmap, TextView textoEscaneo,
                              ProyectorHolograficoView proyector) {
        imagen.setPadding(0, 0, 0, 0);
        imagen.setImageBitmap(bitmap);
        // Pivote en la base: la imagen crece hacia arriba desde el proyector
        imagen.setPivotY(getResources().getDimension(R.dimen.tamano_imagen_ficha));
        imagen.setScaleY(0.02f);
        imagen.setAlpha(0f);
        imagen.animate().scaleY(1f).alpha(1f)
                .setDuration(650)
                .setInterpolator(new DecelerateInterpolator(2f))
                .start();
        proyector.setEscaneando(false);
        textoEscaneo.animate().alpha(0f).setDuration(400).start();
    }

    private void configurarAcciones(Button botonWikidex, String urlPagina) {
        botonWikidex.setEnabled(true);
        botonWikidex.setOnClickListener(v -> {
            cerrarFicha();
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(urlPagina)));
            } catch (ActivityNotFoundException sinNavegador) {
                Snackbar.make(raiz, R.string.error_sin_navegador,
                        Snackbar.LENGTH_LONG).show();
            }
        });
    }

    private void cerrarFicha() {
        if (fichaFlotante != null) {
            fichaFlotante.dismiss(); // dispara el OnDismissListener
        }
    }

    // ================================================================== utilidades

    /** Minusculas, sin acentos ni signos: "Farfetch'd" -> "farfetchd". */
    private static String normalizar(String texto) {
        String sinAcentos = Normalizer.normalize(texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        return sinAcentos.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]", "");
    }

    private boolean hayConexion() {
        ConnectivityManager red = getSystemService(ConnectivityManager.class);
        NetworkCapabilities capacidades =
                red.getNetworkCapabilities(red.getActiveNetwork());
        return capacidades != null && capacidades.hasCapability(
                NetworkCapabilities.NET_CAPABILITY_INTERNET);
    }

    private void ocultarTeclado() {
        WindowCompat.getInsetsController(getWindow(), textoBusqueda)
                .hide(WindowInsetsCompat.Type.ime());
        textoBusqueda.clearFocus();
    }
}
