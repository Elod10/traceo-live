package fr.gotraceo.live.widget

import android.net.ConnectivityManager
import fr.gotraceo.live.data.ProximityState
import fr.gotraceo.live.data.WidgetState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackgroundDataTest {

    @Test
    fun `restriction active bloque les widgets`() {
        assertTrue(WidgetUpdater.blocksBackgroundData(ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED))
    }

    @Test
    fun `sans restriction ou appli exemptee, rien n'est bloque`() {
        assertFalse(WidgetUpdater.blocksBackgroundData(ConnectivityManager.RESTRICT_BACKGROUND_STATUS_DISABLED))
        assertFalse(WidgetUpdater.blocksBackgroundData(ConnectivityManager.RESTRICT_BACKGROUND_STATUS_WHITELISTED))
    }

    @Test
    fun `un widget est bloque si son propre etat est en echec reseau et qu'Android restreint`() {
        val failed = WidgetState(0L, 1L, emptyList(), "Panne", networkError = true)
        val fine = WidgetState(1L, 1L, emptyList(), null)
        val nearFailed = ProximityState(0L, 1L, emptyList(), "Panne", networkError = true)
        val nearFine = ProximityState(1L, 1L, emptyList())
        assertTrue(BackgroundData.isBlocked(WidgetFormat.PASTILLE, failed, nearFine) { true })
        assertTrue(BackgroundData.isBlocked(null, failed, null) { true })
        assertFalse(BackgroundData.isBlocked(WidgetFormat.PASTILLE, failed, null) { false })
        assertFalse(BackgroundData.isBlocked(WidgetFormat.PASTILLE, fine, nearFailed) { true })
        assertTrue(BackgroundData.isBlocked(WidgetFormat.PROXIMITE, fine, nearFailed) { true })
        assertFalse(BackgroundData.isBlocked(WidgetFormat.PROXIMITE, failed, nearFine) { true })
        assertFalse(BackgroundData.isBlocked(WidgetFormat.PASTILLE, null, null) { true })
    }

    @Test
    fun `le toucher d'un widget a arret fixe ouvre la feuille des qu'il est bloque`() {
        assertTrue(BackgroundData.opensSheet(followsPosition = false, blocked = true, noticeShown = true))
        assertTrue(BackgroundData.opensSheet(followsPosition = false, blocked = true, noticeShown = false))
        assertFalse(BackgroundData.opensSheet(followsPosition = false, blocked = false, noticeShown = false))
        assertFalse(BackgroundData.opensSheet(followsPosition = false, blocked = false, noticeShown = true))
    }

    @Test
    fun `un widget qui suit la position garde son toucher tant qu'il a des passages`() {
        assertTrue(BackgroundData.opensSheet(followsPosition = true, blocked = true, noticeShown = true))
        assertFalse(BackgroundData.opensSheet(followsPosition = true, blocked = true, noticeShown = false))
        assertFalse(BackgroundData.opensSheet(followsPosition = true, blocked = false, noticeShown = false))
        assertFalse(BackgroundData.opensSheet(followsPosition = true, blocked = false, noticeShown = true))
    }

    @Test
    fun `la feuille n'accuse le reglage que si la connexion passe appli ouverte`() {
        assertEquals(BackgroundData.Outcome.BLOCKED, BackgroundData.outcome(restricted = true, error = null))
        assertEquals(BackgroundData.Outcome.LIFTED, BackgroundData.outcome(restricted = false, error = null))
        assertEquals(BackgroundData.Outcome.OTHER_FAILURE, BackgroundData.outcome(restricted = true, error = "Panne"))
        assertEquals(BackgroundData.Outcome.OTHER_FAILURE, BackgroundData.outcome(restricted = false, error = "Panne"))
    }
}
