# HoloDex - Practica 7 (Spinner + Material Design 3 + Material You + WikiDex)

Version visual futurista de la practica `P_Spinner_pokedex`. Conserva el mismo
paquete (`mx.edu.tesoem.g7s12.p_spinner`), la misma API de WikiDex, el Spinner
con adaptador propio, el buscador y la ficha en `PopupWindow` que se cierra al
tocar fuera.

## Que hay de nuevo

| Pieza | Archivo | Efecto |
|---|---|---|
| Fondo animado | `FondoHolograficoView.java` | Rejilla en perspectiva que avanza (3D), estrellas con paralaje, horizonte luminoso, lineas de escaneo |
| Poke Ball 3D | `OrbePokeball3DView.java` | Esfera wireframe proyectada en 3D real, anillo orbital y pedestal. Se arrastra para girar; un toque elige un Pokemon al azar; toma el color del tipo |
| Tarjetas | `TarjetaHolografica.java` (extiende `MaterialCardView`) | Esquinas biseladas, detalles HUD, inclinacion 3D y reflejo al tocar |
| Ficha flotante | `popup_pokemon.xml` + `ProyectorHolograficoView.java` | Entra girando en 3D, fondo desenfocado, proyector holografico, imagen que flota y se "materializa", paralaje con el sensor de gravedad, texto tipo terminal |
| Colores por tipo | `TiposPokemon.java` | 19 tipos con color neon, generacion y region |
| Efectos de texto | `EfectosTexto.java` | Texto que se descifra, maquina de escribir y contadores |
| Telemetria | `activity_main.xml` seccion 5 | Total, tipos, % de doble tipo y generaciones, calculados de la lista |
| Material You | `PokedexApp.java` + menu | Modo Neon por defecto; el menu "Color dinamico (Material You)" cambia a la paleta del fondo de pantalla (todo, incluso las vistas 3D) |

## Como usarlo

Opcion A: abre esta carpeta directamente en Android Studio.

Opcion B: copia `app/src/main` sobre tu proyecto. Ademas:
- Borra `res/values-night/themes.xml` si lo tienes (el tema ya es oscuro siempre).
- Los archivos viejos `bg_ficha_flotante.xml`, `bg_spinner_outlined.xml` e
  `ic_arrow_drop_down.xml` ya no se usan; puedes borrarlos.

No se agregaron dependencias: todo usa `material`, `appcompat` y el SDK.

## Fuentes

Orbitron, Chakra Petch y Share Tech Mono (Google Fonts, licencia SIL OFL 1.1,
ver `licencias_fuentes/`). Van incluidas en `app/src/main/res/font`.
