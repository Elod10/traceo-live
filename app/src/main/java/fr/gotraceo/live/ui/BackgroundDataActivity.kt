package fr.gotraceo.live.ui

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import fr.gotraceo.live.R
import fr.gotraceo.live.data.DataSources
import fr.gotraceo.live.data.PassageRoute
import fr.gotraceo.live.data.Prefs
import fr.gotraceo.live.widget.BackgroundData
import fr.gotraceo.live.widget.WidgetProviders
import fr.gotraceo.live.widget.WidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Feuille ouverte en touchant un widget qu'Android empêche de s'actualiser en arrière-plan : elle
 * explique le blocage et mène au réglage.
 *
 * Elle met l'appli au premier plan, où la restriction ne s'applique pas, et refait l'actualisation :
 * si elle échoue quand même, c'est l'erreur réelle qui s'affiche, et non le réglage qui est accusé.
 */
class BackgroundDataActivity : Activity() {

    private val scope = MainScope()
    private lateinit var prefs: Prefs
    private lateinit var title: TextView
    private lateinit var status: TextView
    private lateinit var steps: View
    private lateinit var settings: View
    private lateinit var retry: View
    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    private var check: Job? = null

    /** Vrai si la feuille est revenue au premier plan pendant une vérification : il faut la refaire. */
    private var recheck = false
    private var outcome: BackgroundData.Outcome? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        widgetId = intent?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        if (!canRefresh()) {
            finish()
            return
        }
        setContentView(R.layout.activity_background_data)
        window.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT)
        window.setGravity(Gravity.BOTTOM)
        title = findViewById(R.id.background_title)
        status = findViewById(R.id.background_status)
        steps = findViewById(R.id.background_steps)
        settings = findViewById(R.id.background_open_settings)
        retry = findViewById(R.id.background_retry)
        settings.setOnClickListener { BackgroundDataAccess.openSettings(this) }
        retry.setOnClickListener { startCheck() }
        findViewById<View>(R.id.background_close).setOnClickListener { finish() }
    }

    /**
     * À l'ouverture et au retour du réglage. Une fois le blocage levé, plus rien à vérifier. Une
     * vérification déjà en cours a pu commencer avant le changement de réglage : elle sera refaite.
     */
    override fun onResume() {
        super.onResume()
        if (isFinishing || outcome == BackgroundData.Outcome.LIFTED) return
        if (check?.isActive == true) recheck = true else startCheck()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    /** Faux si le widget a été retiré, ou s'il est à reconfigurer : il ne ferait alors aucun appel. */
    private fun canRefresh(): Boolean {
        val config = prefs.config(widgetId) ?: return false
        return WidgetProviders.isProximity(this, widgetId) ||
            DataSources.route(config.stop.stopIds, prefs.hasApiKey) != PassageRoute.RECONFIGURE
    }

    private fun startCheck() {
        if (check?.isActive == true) return
        check = scope.launch {
            showChecking()
            var result: Result?
            do {
                recheck = false
                result = refreshOnce()
                if (result?.networkError == true) {
                    // L'appli vient de passer au premier plan : Android peut lever la restriction un peu après.
                    delay(RETRY_DELAY_MS)
                    result = refreshOnce()
                }
            } while (recheck && result != null)
            if (result == null) {
                finish()
                return@launch
            }
            val found = BackgroundData.outcome(WidgetUpdater.needsBackgroundDataAccess(this@BackgroundDataActivity), result.error)
            outcome = found
            show(found, result)
            if (found == BackgroundData.Outcome.LIFTED) refreshOthers()
        }
    }

    private class Result(val error: String?, val networkError: Boolean, val viaTraceo: Boolean)

    /**
     * Refait l'actualisation du widget touché ; null s'il ne peut plus en faire. Elle va au bout même si
     * la feuille se ferme : interrompue, elle laisserait le widget sur « … ».
     */
    private suspend fun refreshOnce(): Result? {
        if (!canRefresh()) return null
        val startedAt = System.currentTimeMillis()
        withContext(NonCancellable + Dispatchers.Default) {
            WidgetUpdater.refresh(applicationContext, intArrayOf(widgetId), force = true)
        }
        // Le widget a pu être retiré, ou sa clé effacée, pendant la requête.
        if (!canRefresh()) return null
        // Le format À proximité a son propre état.
        val proximity = WidgetProviders.isProximity(this, widgetId)
        val near = if (proximity) prefs.proximity(widgetId) else null
        val state = if (proximity) null else prefs.state(widgetId)
        val attemptedAt = near?.attemptedAt ?: state?.attemptedAt ?: 0L
        // Aucune tentative enregistrée : ne pas prendre l'absence d'erreur pour un succès.
        if (attemptedAt < startedAt) return Result(getString(R.string.background_sheet_unchecked), networkError = false, viaTraceo = false)
        return Result(
            error = near?.error ?: state?.error,
            networkError = near?.networkError ?: state?.networkError ?: false,
            viaTraceo = near?.isSnapshot ?: state?.isSnapshot ?: false,
        )
    }

    /** Les autres widgets en échec attendraient leur prochaine échéance, ou un toucher. */
    private suspend fun refreshOthers() {
        val others = WidgetUpdater.widgetIds(this).filter { id ->
            id != widgetId && (prefs.state(id)?.networkError == true || prefs.proximity(id)?.networkError == true)
        }
        if (others.isEmpty()) return
        withContext(NonCancellable + Dispatchers.Default) {
            WidgetUpdater.refresh(applicationContext, others.toIntArray(), force = true)
        }
    }

    /** Rien du résultat précédent ne reste affiché pendant la vérification. */
    private fun showChecking() {
        title.setText(R.string.background_data_title)
        status.setText(R.string.background_sheet_checking)
        steps.visibility = View.GONE
        settings.visibility = View.GONE
        retry.isEnabled = false
    }

    private fun show(found: BackgroundData.Outcome, result: Result) {
        retry.isEnabled = true
        val restricted = WidgetUpdater.needsBackgroundDataAccess(this)
        title.setText(
            when (found) {
                BackgroundData.Outcome.BLOCKED -> R.string.background_data_title
                BackgroundData.Outcome.LIFTED -> R.string.background_sheet_lifted_title
                BackgroundData.Outcome.OTHER_FAILURE -> R.string.background_sheet_failure_title
            },
        )
        status.text = when (found) {
            BackgroundData.Outcome.BLOCKED ->
                getString(if (result.viaTraceo) R.string.background_sheet_blocked_traceo else R.string.background_sheet_blocked)
            BackgroundData.Outcome.LIFTED -> getString(R.string.background_sheet_lifted)
            BackgroundData.Outcome.OTHER_FAILURE -> getString(
                if (result.networkError) R.string.background_sheet_failure_network else R.string.background_sheet_failure,
                result.error.orEmpty(),
            )
        }
        steps.visibility = if (found == BackgroundData.Outcome.BLOCKED) View.VISIBLE else View.GONE
        settings.visibility = if (restricted) View.VISIBLE else View.GONE
        retry.visibility = if (found == BackgroundData.Outcome.LIFTED) View.GONE else View.VISIBLE
    }

    private companion object {
        const val RETRY_DELAY_MS = 1_500L
    }
}
