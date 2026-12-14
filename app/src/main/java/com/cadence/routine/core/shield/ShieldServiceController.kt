package com.cadence.routine.core.shield

import android.content.Context
import androidx.core.content.ContextCompat
import com.cadence.routine.data.local.ShieldRuleDao
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Coordinates lifecycle discipline for [FocusShieldService]:
 * starts monitoring ONLY when at least one [ShieldRuleEntity] is active AND Usage Access is granted,
 * and stops the service automatically whenever all shields are turned OFF or permission is revoked.
 */
class ShieldServiceController(
    context: Context,
    private val shieldDao: ShieldRuleDao,
) {

    private val appContext = context.applicationContext

    suspend fun reconcile() {
        val activeRules = shieldDao.getActiveRules()
        val hasUsageAccess = AppUsageTracker.hasUsageStatsPermission(appContext)
        if (activeRules.isNotEmpty() && hasUsageAccess) {
            runCatching {
                ContextCompat.startForegroundService(
                    appContext,
                    FocusShieldService.startIntent(appContext, activeRules.size),
                )
            }
        } else {
            FocusShieldService.stop(appContext)
        }
    }

    fun reconcileAsync(scope: CoroutineScope) {
        scope.launch { reconcile() }
    }
}
