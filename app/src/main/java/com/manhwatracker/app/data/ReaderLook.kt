package com.manhwatracker.app.data

/**
 * Ajustes de lectura del lector en línea: color de fondo, filtro de color, oscurecer, ajuste de la página,
 * márgenes laterales y botones de volumen. Todo son reglas puras; la pantalla solo las aplica.
 */
object ReaderLook {
    const val BG_THEME = "theme"
    const val BG_BLACK = "black"
    const val BG_GRAY = "gray"
    const val BG_WHITE = "white"
    val backgrounds = listOf(BG_THEME, BG_BLACK, BG_GRAY, BG_WHITE)

    const val FILTER_NONE = "none"
    const val FILTER_SEPIA = "sepia"
    const val FILTER_GRAY = "gray"
    const val FILTER_NIGHT = "night"
    val filters = listOf(FILTER_NONE, FILTER_SEPIA, FILTER_GRAY, FILTER_NIGHT)

    const val FIT_SCREEN = "screen"
    const val FIT_WIDTH = "width"
    val fits = listOf(FIT_SCREEN, FIT_WIDTH)

    const val ORIENT_AUTO = "auto"
    const val ORIENT_PORTRAIT = "portrait"
    const val ORIENT_LANDSCAPE = "landscape"
    val orientations = listOf(ORIENT_AUTO, ORIENT_PORTRAIT, ORIENT_LANDSCAPE)

    const val MAX_DIM = 0.7f
    val sidePaddings = listOf(0, 5, 10, 15)

    fun normalizeBg(s: String?) = if (s in backgrounds) s!! else BG_THEME
    fun normalizeFilter(s: String?) = if (s in filters) s!! else FILTER_NONE
    fun normalizeFit(s: String?) = if (s in fits) s!! else FIT_SCREEN
    fun normalizeOrientation(s: String?) = if (s in orientations) s!! else ORIENT_AUTO

    /** Valor para `requestedOrientation` de Android: -1 = automático, 1 = vertical, 0 = horizontal. */
    fun requestedOrientation(o: String): Int = when (normalizeOrientation(o)) {
        ORIENT_PORTRAIT -> 1
        ORIENT_LANDSCAPE -> 0
        else -> -1
    }

    /** "3/24"; vacío si el capítulo aún no tiene páginas. La página se mantiene entre 1 y el total. */
    fun pageLabel(current: Int, total: Int): String = if (total <= 0) "" else "${current.coerceIn(1, total)}/$total"

    /** Cuánto se oscurece la pantalla (0 a 0,7). Un valor raro (negativo, NaN) vuelve a 0. */
    fun dim(v: Float): Float = if (v.isNaN()) 0f else v.coerceIn(0f, MAX_DIM)

    /** Márgenes laterales en % del ancho; solo 0, 5, 10 o 15. */
    fun side(v: Int): Int = if (v in sidePaddings) v else 0

    /** Color de fondo ARGB, o null para usar el del tema. */
    fun bgColor(bg: String): Long? = when (normalizeBg(bg)) {
        BG_BLACK -> 0xFF000000
        BG_GRAY -> 0xFF2B2B2B
        BG_WHITE -> 0xFFFFFFFF
        else -> null
    }

    /** Matriz de color 4x5 (20 valores) para sepia o grises; null si no hay que tocar los colores de la imagen. */
    fun matrix(filter: String): FloatArray? = when (normalizeFilter(filter)) {
        FILTER_SEPIA -> floatArrayOf(
            0.393f, 0.769f, 0.189f, 0f, 0f,
            0.349f, 0.686f, 0.168f, 0f, 0f,
            0.272f, 0.534f, 0.131f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        )
        FILTER_GRAY -> floatArrayOf(
            0.2126f, 0.7152f, 0.0722f, 0f, 0f,
            0.2126f, 0.7152f, 0.0722f, 0f, 0f,
            0.2126f, 0.7152f, 0.0722f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        )
        else -> null
    }

    /** Velo cálido (ARGB) del modo noche para cansar menos la vista; 0 si no aplica. */
    fun nightTint(filter: String): Int = if (normalizeFilter(filter) == FILTER_NIGHT) 0x33FF8C1A else 0
}

/**
 * Botones de volumen: el volumen abajo pasa a lo siguiente y el volumen arriba a lo anterior (como Mihon).
 * El lector se anota aquí mientras está abierto y la actividad le pasa las teclas.
 */
object ReaderKeys {
    private const val VOLUME_UP = 24
    private const val VOLUME_DOWN = 25

    /** true = siguiente, false = anterior, null = no es una tecla de volumen. */
    fun direction(keyCode: Int): Boolean? = when (keyCode) {
        VOLUME_DOWN -> true
        VOLUME_UP -> false
        else -> null
    }

    /** Lo pone el lector mientras tiene los botones de volumen activados; devuelve true si usó la tecla. */
    @Volatile var handler: ((Boolean) -> Boolean)? = null
}
