package com.sharkledger.app.data

/** 预设分类：名称 + 图标 key（UI 层映射为矢量图标）+ 类型。 */
object Defaults {

    val expense: List<Pair<String, String>> = listOf(
        "餐饮" to "food",
        "购物" to "shopping",
        "日用" to "daily",
        "交通" to "transport",
        "零食" to "snack",
        "娱乐" to "fun",
        "通讯" to "phone",
        "服饰" to "clothes",
        "美容" to "beauty",
        "住房" to "house",
        "居家" to "housework",
        "孩子" to "child",
        "长辈" to "elder",
        "社交" to "social",
        "旅行" to "travel",
        "烟酒" to "smoke",
        "数码" to "digital",
        "汽车" to "car",
        "医疗" to "medical",
        "书籍" to "book",
        "学习" to "study",
        "宠物" to "pet",
        "礼金" to "giftmoney",
        "礼物" to "gift",
        "办公" to "work",
        "运动" to "sport",
        "水电" to "utility",
        "房租" to "rent",
        "贷款" to "loan",
        "保险" to "insurance",
        "税费" to "tax",
        "其他" to "other"
    )

    val income: List<Pair<String, String>> = listOf(
        "工资" to "salary",
        "奖金" to "bonus",
        "兼职" to "parttime",
        "投资" to "invest",
        "红包" to "redpacket",
        "报销" to "reimburse",
        "退款" to "refund",
        "礼金" to "giftin",
        "其他" to "other"
    )

    /** 账户类型：0 现金 1 储蓄卡 2 信用卡 3 支付宝 4 微信 5 其他 */
    val accounts: List<Pair<String, Int>> = listOf(
        "现金" to 0,
        "支付宝" to 3,
        "微信" to 4,
        "储蓄卡" to 1,
        "信用卡" to 2
    )

    /** 预置标签：让标签选择器开箱可用，用户可在「标签管理」里删改。 */
    val labels: List<String> = listOf(
        "报销",
        "家庭",
        "可省"
    )
}
