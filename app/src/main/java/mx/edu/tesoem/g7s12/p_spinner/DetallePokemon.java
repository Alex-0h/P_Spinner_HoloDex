package mx.edu.tesoem.g7s12.p_spinner;

/**
 * Datos del articulo de WikiDex que se muestran en la ficha flotante.
 */
public class DetallePokemon {

    private final String titulo;       // titulo del articulo (tras redirecciones)
    private final String descripcion;  // introduccion en texto plano (TextExtracts)
    private final String urlImagen;    // miniatura (PageImages); puede ser null
    private final String urlPagina;    // direccion del articulo en el navegador

    public DetallePokemon(String titulo, String descripcion,
                          String urlImagen, String urlPagina) {
        this.titulo = titulo;
        this.descripcion = descripcion;
        this.urlImagen = urlImagen;
        this.urlPagina = urlPagina;
    }

    public String getTitulo() {
        return titulo;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public String getUrlImagen() {
        return urlImagen;
    }

    public String getUrlPagina() {
        return urlPagina;
    }
}
