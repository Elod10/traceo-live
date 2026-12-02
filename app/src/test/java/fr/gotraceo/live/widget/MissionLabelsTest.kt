package fr.gotraceo.live.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MissionLabelsTest {

    /** Chasses de Barlow Semi Condensed SemiBold, la police des étiquettes, en millièmes de la taille du texte. */
    private val advances = mapOf(
        'A' to 552, 'B' to 542, 'C' to 533, 'D' to 545, 'E' to 513, 'F' to 489, 'G' to 537, 'H' to 557, 'I' to 243,
        'J' to 512, 'K' to 549, 'L' to 493, 'M' to 627, 'N' to 588, 'O' to 544, 'P' to 526, 'Q' to 521, 'R' to 537,
        'S' to 513, 'T' to 516, 'U' to 557, 'V' to 540, 'W' to 771, 'X' to 538, 'Y' to 528, 'Z' to 480,
        '0' to 509, '1' to 313, '2' to 488, '3' to 478, '4' to 522, '5' to 478, '6' to 479, '7' to 440, '8' to 484, '9' to 480,
    )

    private val measure = { label: String, style: MissionStyle ->
        label.sumOf { advances.getValue(it) } * style.size / 1000f + label.length * style.spacing * style.size
    }

    /** Codes servis pour le RER A, puis les combinaisons les plus larges. */
    private val sixLetters = listOf("QIKI24", "ZCAR49", "QBZZ04", "ZBRI18", "XANA62", "QMWM00", "WMWM88", "WWWWWW")

    /** Largeur utile de la liste à sa taille de base, puis à sa plus petite largeur. */
    private val baseWidth = 316f
    private val smallestWidth = 208f

    private fun column(missions: List<String>, contentWidth: Float = baseWidth) =
        checkNotNull(MissionLabels.column(missions, contentWidth, measure))

    private fun MissionColumn.holds(mission: String) = measure(mission, style) <= textWidth

    @Test
    fun sixLetterCodesFitWhole() {
        for (contentWidth in listOf(baseWidth, smallestWidth)) {
            sixLetters.forEach { mission ->
                val column = column(listOf(mission), contentWidth)
                assertTrue("$mission dans $contentWidth dp : $column", column.holds(mission))
            }
        }
    }

    @Test
    fun columnFollowsTheWidestCode() {
        val missions = listOf("QIKI24", "XANA62", "ZCAR49")
        val column = column(missions)
        assertEquals(column(listOf("XANA62")), column)
        assertTrue(missions.all { column.holds(it) })
        // Aux codes réels, la taille du texte ne change pas.
        assertEquals(13f, column.style.size, 0f)
        assertEquals(measure("XANA62", column.style) + 2f * column.style.padding, column.width, 0.01f)
    }

    @Test
    fun shortCodesKeepTheColumnOfTheDesign() {
        assertEquals(42f, column(listOf("EMMA", "VICK")).width, 0f)
        assertEquals(13f, column(listOf("EMMA", "VICK")).style.size, 0f)
    }

    @Test
    fun narrowListShrinksTheTextBeforeTakingFromTheDestination() {
        val column = column(listOf("XANA62", "ZCAR49"), smallestWidth)
        assertEquals(42f, column.width, 0f)
        assertTrue(column.style.size < 13f)
        assertTrue(column.holds("XANA62"))
    }

    @Test
    fun abnormallyLongCodeIsBounded() {
        val column = column(listOf("QIKI24", "W".repeat(20)))
        assertEquals(62f, column.width, 0f)
        assertTrue(column.style.size < 13f)
        assertTrue(column.holds("QIKI24"))
        assertEquals(62f, column(listOf("W".repeat(20)), smallestWidth).width, 0f)
    }

    @Test
    fun noColumnWithoutCode() {
        assertNull(MissionLabels.column(emptyList(), baseWidth, measure))
    }

    @Test
    fun chipTightensBeforeDisappearing() {
        fun size(mission: String, room: Float) = MissionLabels.chip(mission, room, measure)?.size

        assertEquals(12f, size("ZCAR49", 60f))
        // « 13 min », puis « puis 29 » à droite : la place qui reste sur un widget 2×1.
        val tight = MissionLabels.chip("ZCAR49", 42f, measure)
        assertTrue("$tight", tight != null && tight.size < 12f && measure("ZCAR49", tight) + 2f * tight.padding <= 42f)
        assertNull(size("ZCAR49", 30f))
    }
}
