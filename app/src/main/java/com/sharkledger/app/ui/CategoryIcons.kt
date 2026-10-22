package com.sharkledger.app.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Chair
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.Checkroom
import androidx.compose.material.icons.outlined.ChildCare
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.DirectionsBus
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Elderly
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Icecream
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.PhoneIphone
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Redeem
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.ShoppingBasket
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.WineBar
import androidx.compose.material.icons.outlined.Work
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material.icons.outlined.Star
import androidx.compose.ui.graphics.vector.ImageVector

object Ico {

    fun category(key: String): ImageVector = when (key) {
        "food" -> Icons.Outlined.Restaurant
        "shopping" -> Icons.Outlined.ShoppingBag
        "daily" -> Icons.Outlined.ShoppingBasket
        "transport" -> Icons.Outlined.DirectionsBus
        "snack" -> Icons.Outlined.Icecream
        "fun" -> Icons.Outlined.Mic
        "phone" -> Icons.Outlined.PhoneIphone
        "clothes" -> Icons.Outlined.Checkroom
        "beauty" -> Icons.Outlined.Face
        "house" -> Icons.Outlined.Home
        "housework" -> Icons.Outlined.Chair
        "child" -> Icons.Outlined.ChildCare
        "elder" -> Icons.Outlined.Elderly
        "social" -> Icons.Outlined.Groups
        "travel" -> Icons.Outlined.Flight
        "smoke" -> Icons.Outlined.WineBar
        "digital" -> Icons.Outlined.Devices
        "car" -> Icons.Outlined.DirectionsCar
        "medical" -> Icons.Outlined.MedicalServices
        "book" -> Icons.Outlined.MenuBook
        "study" -> Icons.Outlined.School
        "pet" -> Icons.Outlined.Pets
        "giftmoney" -> Icons.Outlined.CardGiftcard
        "gift" -> Icons.Outlined.Redeem
        "work" -> Icons.Outlined.Work
        "sport" -> Icons.Outlined.FitnessCenter
        "utility" -> Icons.Outlined.Bolt
        "rent" -> Icons.Outlined.Apartment
        "loan" -> Icons.Outlined.AccountBalance
        "insurance" -> Icons.Outlined.VerifiedUser
        "tax" -> Icons.Outlined.ReceiptLong
        "salary" -> Icons.Outlined.Payments
        "bonus" -> Icons.Outlined.EmojiEvents
        "parttime" -> Icons.Outlined.WorkOutline
        "invest" -> Icons.Outlined.TrendingUp
        "redpacket" -> Icons.Outlined.CardGiftcard
        "reimburse" -> Icons.Outlined.ReceiptLong
        "refund" -> Icons.Outlined.Replay
        "giftin" -> Icons.Outlined.Redeem
        "other" -> Icons.Outlined.MoreHoriz
        "transfer" -> Icons.Outlined.SwapHoriz
        else -> Icons.Outlined.Star
    }

    /** 账户类型：0 现金 1 储蓄卡 2 信用卡 3 支付宝 4 微信 5 其他 */
    fun account(type: Int): ImageVector = when (type) {
        0 -> Icons.Outlined.Payments
        1 -> Icons.Outlined.AccountBalance
        2 -> Icons.Outlined.CreditCard
        3 -> Icons.Outlined.AccountBalanceWallet
        4 -> Icons.Outlined.Chat
        else -> Icons.Outlined.MoreHoriz
    }

    val keys = listOf(
        "food", "shopping", "daily", "transport", "snack", "fun", "phone", "clothes",
        "beauty", "house", "housework", "child", "elder", "social", "travel", "smoke",
        "digital", "car", "medical", "book", "study", "pet", "giftmoney", "gift",
        "work", "sport", "utility", "rent", "loan", "insurance", "tax", "other",
        "salary", "bonus", "parttime", "invest", "redpacket", "reimburse", "refund", "giftin"
    )
}
