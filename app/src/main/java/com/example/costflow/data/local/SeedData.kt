package com.example.costflow.data.local

/** 直接照搬 iOS 版 Resource/PresetCategories.swift */
object PresetCategories {

    data class Node(
        val name: String,
        val icon: String,
        val color: String,
        val type: String,
        val sortOrder: Int,
        val children: List<String>
    )

    val hierarchy: List<Node> = listOf(
        Node("餐饮", "fork.knife", "#FF6B6B", TxType.EXPENSE, 1,
            listOf("吃饭", "聚餐", "外卖", "零食", "奶茶")),
        Node("交通", "bus.fill", "#4ECDC4", TxType.EXPENSE, 2,
            listOf("地铁", "公交", "共享单车", "打车", "高铁", "机票")),
        Node("购物", "bag.fill", "#FFB347", TxType.EXPENSE, 3,
            listOf("衣物", "日用品", "数码", "美妆")),
        Node("住房", "house.fill", "#A37BF0", TxType.EXPENSE, 4,
            listOf("房租", "水费", "电费", "燃气", "物业")),
        Node("娱乐", "gamecontroller.fill", "#FF6FCF", TxType.EXPENSE, 5,
            listOf("电影", "游戏", "旅行", "运动")),
        Node("通讯", "phone.fill", "#5B9BD5", TxType.EXPENSE, 6,
            listOf("话费", "网费")),
        Node("医疗", "cross.fill", "#FF4444", TxType.EXPENSE, 7,
            listOf("门诊", "药品", "体检")),
        Node("教育", "book.fill", "#45B7D1", TxType.EXPENSE, 8,
            listOf("书籍", "课程")),
        Node("人情", "heart.fill", "#FF8A80", TxType.EXPENSE, 9,
            listOf("礼物", "红包支出")),
        Node("其他支出", "ellipsis.circle.fill", "#B0BEC5", TxType.EXPENSE, 99,
            listOf("其他")),

        Node("工资", "dollarsign.circle.fill", "#4CAF50", TxType.INCOME, 1,
            listOf("月薪", "奖金")),
        Node("兼职", "briefcase.fill", "#66BB6A", TxType.INCOME, 2,
            listOf("兼职收入")),
        Node("理财", "chart.line.uptrend.xyaxis", "#FFB300", TxType.INCOME, 3,
            listOf("利息", "基金", "股票")),
        Node("红包", "gift.fill", "#EF5350", TxType.INCOME, 4,
            listOf("收红包")),
        Node("其他收入", "ellipsis.circle.fill", "#B0BEC5", TxType.INCOME, 99,
            listOf("其他杂项"))
    )
}

/** 直接照搬 iOS 版 Resource/PresetAccounts.swift */
object PresetAccounts {

    data class Preset(
        val name: String,
        val icon: String,
        val color: String,
        val sortOrder: Int
    )

    val all: List<Preset> = listOf(
        Preset("现金", "banknote.fill", "#4CAF50", 1),
        Preset("微信", "message.fill", "#07C160", 2),
        Preset("支付宝", "creditcard.fill", "#1677FF", 3),
        Preset("银行卡", "building.columns.fill", "#FF6B35", 4)
    )
}

/** 直接照搬 iOS 版 ColorPalette：hex 值平台无关 */
object ColorPalette {
    val colors: List<String> = listOf(
        "#FF6B6B", "#FF8A80", "#FF4444", "#FF6FCF", "#FFB347",
        "#FFB300", "#FFD54F", "#4CAF50", "#66BB6A", "#07C160",
        "#4ECDC4", "#45B7D1", "#5B9BD5", "#1677FF", "#A37BF0",
        "#9575CD", "#FF6B35", "#8D6E63", "#B0BEC5", "#607D8B"
    )
}

/** 直接照搬 iOS 版 IconPalette 的 SF Symbol 名单，安卓侧由 IconMapping 转换 */
object IconPalette {
    val sfs: List<String> = listOf(
        "fork.knife", "cup.and.saucer.fill", "bus.fill", "car.fill", "fuelpump.fill",
        "bag.fill", "cart.fill", "house.fill", "bolt.fill", "drop.fill",
        "gamecontroller.fill", "film.fill", "music.note", "airplane", "tram.fill",
        "phone.fill", "wifi", "cross.fill", "pills.fill", "book.fill",
        "graduationcap.fill", "heart.fill", "gift.fill", "pawprint.fill", "scissors",
        "tshirt.fill", "shoe.fill", "figure.run", "dumbbell.fill", "camera.fill",
        "dollarsign.circle.fill", "briefcase.fill", "chart.line.uptrend.xyaxis",
        "banknote.fill", "creditcard.fill", "building.columns.fill", "message.fill",
        "hands.clap.fill", "star.fill", "ellipsis.circle.fill"
    )
}
