package com.sharkledger.app.data

import android.content.Context

/**
 * 图表页的显示偏好：打开时默认看什么、排行显示多少条。
 * 只影响展示，和账本数据无关，所以放 SharedPreferences 而不是 SQLite。
 */
object ChartPrefs {

    private const val PREF = "chart"
    private const val KEY_TYPE = "type"
    private const val KEY_RANGE = "range"
    private const val KEY_DIM = "dim"
    private const val KEY_RANK = "rank"

    const val RANGE_WEEK = 0
    const val RANGE_MONTH = 1
    const val RANGE_YEAR = 2

    const val DIM_CATEGORY = 0
    const val DIM_LABEL = 1

    /** 排行榜条数；0 表示不限。 */
    val RANK_CHOICES = listOf("5 条" to 5, "10 条" to 10, "20 条" to 20, "全部" to 0)

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    fun type(context: Context): Int = prefs(context).getInt(KEY_TYPE, RecType.EXPENSE)

    fun range(context: Context): Int = prefs(context).getInt(KEY_RANGE, RANGE_MONTH)

    fun dim(context: Context): Int = prefs(context).getInt(KEY_DIM, DIM_CATEGORY)

    fun rankSize(context: Context): Int = prefs(context).getInt(KEY_RANK, 10)

    fun save(context: Context, type: Int, range: Int, dim: Int, rankSize: Int) {
        prefs(context).edit()
            .putInt(KEY_TYPE, type)
            .putInt(KEY_RANGE, range)
            .putInt(KEY_DIM, dim)
            .putInt(KEY_RANK, rankSize)
            .apply()
    }
}
