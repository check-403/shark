package com.sharkledger.app.data

/** 记录类型。金额一律为「分」，正数存储，方向由类型表达。 */
object RecType {
    const val EXPENSE = 0
    const val INCOME = 1
    const val TRANSFER = 2
}

data class Book(
    val id: Long,
    val name: String,
    val color: Long,
    val sort: Int,
    val isDefault: Boolean
)

data class Category(
    val id: Long,
    val bookId: Long,
    val name: String,
    val icon: String,
    val type: Int,
    val sort: Int,
    val archived: Boolean = false,
    val parentId: Long = 0L,
    /** 选中该分类时默认使用的账户；0 表示不指定。子分类为 0 时沿用父分类的绑定。 */
    val defaultAccountId: Long = 0L
)

data class Account(
    val id: Long,
    val name: String,
    val type: Int,
    val initial: Long,
    val sort: Int,
    val archived: Boolean = false
)

/** 非账户类资产：房、车、数码、收藏等，只记估值，不参与记账流水。 */
data class Asset(
    val id: Long,
    val name: String,
    val icon: String,
    val value: Long,
    val note: String,
    val sort: Int
)

data class RecordItem(
    val id: Long,
    val bookId: Long,
    val type: Int,
    val amount: Long,
    val categoryId: Long,
    val categoryName: String,
    val categoryIcon: String,
    val accountId: Long,
    val accountName: String,
    val toAccountId: Long,
    val note: String,
    val labels: String,
    val occurredAt: Long,
    val excluded: Boolean,
    val toAccountName: String = ""
)

data class Budget(
    val id: Long,
    val bookId: Long,
    val categoryId: Long,
    val month: String,
    val amount: Long
)

data class LabelItem(val id: Long, val name: String, val sort: Int)

data class AutoRecord(
    val id: Long,
    val bookId: Long,
    val type: Int,
    val amount: Long,
    val categoryId: Long,
    val accountId: Long,
    val note: String,
    val cycle: Int,
    val dayOfWeek: Int,
    val dayOfMonth: Int,
    val nextAt: Long,
    val enabled: Boolean,
    val interval: Int = 1,
    val endAt: Long = 0L
)

data class CategoryTotal(
    val categoryId: Long,
    val name: String,
    val icon: String,
    val total: Long
)

/** 某个月度预算的超支情况。 */
data class BudgetOver(val name: String, val budget: Long, val spent: Long) {
    val over: Long get() = (spent - budget).coerceAtLeast(0L)
}

/** 记账模板：一键带出分类、金额、账户、备注、标签。 */
data class RecordTemplate(
    val id: Long,
    val name: String,
    val type: Int,
    val categoryId: Long,
    val categoryName: String,
    val categoryIcon: String,
    val accountId: Long,
    val amount: Long,
    val note: String,
    val labels: String = "",
    val useCount: Int = 0,
    val usedAt: Long = 0L,
    val createdAt: Long = 0L
)

data class DayTotal(val day: Int, val income: Long, val expense: Long)

data class MonthSummary(val income: Long, val expense: Long) {
    val balance: Long get() = income - expense
}
