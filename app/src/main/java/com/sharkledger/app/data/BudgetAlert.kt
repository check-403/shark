package com.sharkledger.app.data

import android.content.Context
import java.time.LocalDate

/** 预算超支提醒条的「今天不再提示」状态。 */
object BudgetAlertPrefs {

    private const val PREF = "budget_alert"
    private const val KEY_HIDDEN_DATE = "hidden_date"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    fun isHiddenToday(context: Context): Boolean =
        prefs(context).getString(KEY_HIDDEN_DATE, null) == LocalDate.now().toString()

    fun hideToday(context: Context) {
        prefs(context).edit().putString(KEY_HIDDEN_DATE, LocalDate.now().toString()).apply()
    }

    fun clear(context: Context) {
        prefs(context).edit().remove(KEY_HIDDEN_DATE).apply()
    }
}
