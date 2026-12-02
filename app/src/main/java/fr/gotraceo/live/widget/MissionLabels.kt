package fr.gotraceo.live.widget

/** Façon d'écrire un code mission : taille du texte, espacement des lettres et marge de chaque côté. */
data class MissionStyle(val size: Float, val spacing: Float, val padding: Float)

/**
 * Colonne des étiquettes d'une liste : même largeur et même texte sur toutes les lignes. [textWidth] est
 * la largeur mesurée, sans calcul de marge entre les deux : un arrondi couperait le code le plus large.
 */
data class MissionColumn(val textWidth: Float, val style: MissionStyle) {
    val width: Float get() = textWidth + 2f * style.padding
}

/**
 * Dimensions des étiquettes de code mission. Un code coupé ne permet plus de reconnaître son train :
 * l'étiquette s'élargit donc, et le texte se resserre un peu, avant qu'on en perde une lettre.
 */
object MissionLabels {

    /** Largeur de la maquette, suffisante pour un code de 4 lettres. */
    private const val MIN_COLUMN = 42f

    /** Borne de la colonne, pour un code anormalement long : 6 lettres parmi les plus larges y tiennent. */
    private const val MAX_COLUMN = 62f

    /** Part de la liste que la colonne peut prendre avant que le texte se resserre. */
    private const val COLUMN_SHARE = 0.2f

    /** Du plus confortable au plus serré. */
    private val columnStyles = listOf(MissionStyle(13f, 0.05f, 4f), MissionStyle(12f, 0.03f, 3f), MissionStyle(11f, 0f, 3f))
    private val chipStyles = listOf(MissionStyle(12f, 0.06f, 5f), MissionStyle(11f, 0.03f, 4f), MissionStyle(10.5f, 0f, 3f))

    /**
     * La colonne qui contient le plus large des codes affichés.
     *
     * @param contentWidth largeur de la liste, marges exclues
     * @return null si aucun passage affiché n'a de code
     */
    fun column(missions: List<String>, contentWidth: Float, measure: (String, MissionStyle) -> Float): MissionColumn? {
        if (missions.isEmpty()) return null
        fun widest(style: MissionStyle) = missions.maxOf { measure(it, style) }
        val comfortable = (contentWidth * COLUMN_SHARE).coerceIn(MIN_COLUMN, MAX_COLUMN)
        val style = columnStyles.firstOrNull { widest(it) + 2f * it.padding <= comfortable } ?: columnStyles.last()
        val margins = 2f * style.padding
        return MissionColumn(widest(style).coerceIn(MIN_COLUMN - margins, MAX_COLUMN - margins), style)
    }

    /** L'étiquette isolée la plus confortable qui tient dans [room], ou null si même la plus serrée déborde. */
    fun chip(mission: String, room: Float, measure: (String, MissionStyle) -> Float): MissionStyle? =
        chipStyles.firstOrNull { measure(mission, it) + 2f * it.padding <= room }
}
