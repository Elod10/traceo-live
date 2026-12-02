package fr.gotraceo.live.widget

import fr.gotraceo.live.data.ProximityState
import fr.gotraceo.live.data.WidgetState

/**
 * Règles du message « Données coupées » et de sa feuille d'explication.
 *
 * Un widget est dit bloqué quand sa dernière actualisation a échoué faute de réseau et qu'Android
 * restreint les données en arrière-plan de l'appli. Le statut d'Android seul ne suffit pas (les
 * requêtes peuvent passer quand même, selon le réseau), ni l'échec seul (mode avion, panne de réseau).
 * Un Wi-Fi ne met pas à l'abri : sur un téléphone d'essai, avec un VPN actif, elles échouaient aussi.
 */
object BackgroundData {

    /** Ce que montre la feuille, une fois l'actualisation refaite avec l'appli au premier plan. */
    enum class Outcome {
        /** La connexion passe appli ouverte, et Android restreint toujours l'arrière-plan. */
        BLOCKED,

        /** La connexion passe, et Android ne restreint plus rien. */
        LIFTED,

        /** La connexion échoue aussi appli ouverte : le réglage n'est pas seul en cause. */
        OTHER_FAILURE,
    }

    /** @param restricted statut d'Android, lu seulement après un échec réseau */
    fun isBlocked(
        format: WidgetFormat?,
        state: WidgetState?,
        proximity: ProximityState?,
        restricted: () -> Boolean,
    ): Boolean {
        // Le format À proximité a son propre état.
        val failed = if (format == WidgetFormat.PROXIMITE) proximity?.networkError else state?.networkError
        return failed == true && restricted()
    }

    fun outcome(restricted: Boolean, error: String?): Outcome = when {
        error != null -> Outcome.OTHER_FAILURE
        restricted -> Outcome.BLOCKED
        else -> Outcome.LIFTED
    }

    /**
     * Vrai si le toucher du widget ouvre la feuille. Un widget à arrêt fixe ne peut pas s'actualiser
     * tant qu'il est bloqué : le toucher n'aurait servi à rien. Celui qui suit la position garde son
     * toucher, qui la relit, tant qu'il a des passages à montrer.
     */
    fun opensSheet(followsPosition: Boolean, blocked: Boolean, noticeShown: Boolean): Boolean =
        blocked && (!followsPosition || noticeShown)
}
