package com.example.costflow.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** 与 iOS 版 TransactionType.rawValue 完全一致，便于 CSV 直接互通 */
object TxType {
    const val EXPENSE = "支出"
    const val INCOME = "收入"
    val all = listOf(EXPENSE, INCOME)
}

/**
 * 分类：二级树。子分类沿用父级图标与颜色。
 * 删除父分类时级联删除子分类，对应 iOS .cascade。
 */
@Entity(
    tableName = "categories",
    foreignKeys = [
        ForeignKey(
            entity = Category::class,
            parentColumns = ["id"],
            childColumns = ["parentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("parentId"), Index("type")]
)
data class Category(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val icon: String,
    val color: String,
    val type: String,
    val sortOrder: Int = 0,
    @ColumnInfo(name = "parentId") val parentId: Long? = null
) {
    val isRoot: Boolean get() = parentId == null
}

@Entity(
    tableName = "accounts",
    indices = [Index(value = ["name"], unique = true)]
)
data class Account(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val icon: String,
    val color: String,
    val sortOrder: Int = 0
)

/**
 * 账目。金额以「分」存储（amountMinor），避免 Double 误差。
 * 删除分类/账户时置空对应外键，对应 iOS .nullify。
 */
@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = Category::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.SET_NULL
        ),
        ForeignKey(
            entity = Account::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("categoryId"), Index("accountId"), Index("date")]
)
data class Transaction(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amountMinor: Long,
    val type: String,
    val date: Long,
    val note: String = "",
    val payee: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "categoryId") val categoryId: Long? = null,
    @ColumnInfo(name = "accountId") val accountId: Long? = null
)

/** 预算按年月独立存：categoryId == null 为总预算，month == 0 为年度总预算 */
@Entity(
    tableName = "category_budgets",
    foreignKeys = [
        ForeignKey(
            entity = Category::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["budgetKey"], unique = true), Index("categoryId")]
)
data class CategoryBudget(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val year: Int,
    val month: Int,
    val amountMinor: Long,
    @ColumnInfo(name = "categoryId") val categoryId: Long? = null,
    val budgetKey: String
) {
    companion object {
        fun key(year: Int, month: Int, categoryId: Long?) = "$year-$month-${categoryId ?: 0}"
    }
}

/**
 * 借还往来专用类型。与 TxType 完全隔离，借还流水不进入 transactions，
 * 因此不参与首页收支、图表、预算与账户余额的任何统计。
 */
object LoanType {
    const val LEND = "借出"      // 我把钱借给别人 → 对方欠我增加
    const val COLLECT = "收回"   // 别人还我钱   → 对方欠我减少
    const val BORROW = "借入"    // 我向别人借钱 → 我欠对方增加
    const val REPAY = "偿还"     // 我还别人钱   → 我欠对方减少
    val all = listOf(LEND, COLLECT, BORROW, REPAY)
    val outgoing = listOf(LEND, COLLECT)   // 对方欠我（应收）
    val incoming = listOf(BORROW, REPAY)   // 我欠对方（应付）
}

/** 借款人/出借人。删除时级联删除其全部往来流水。 */
@Entity(
    tableName = "persons",
    indices = [Index(value = ["name"], unique = true)]
)
data class Person(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * 一条借还流水。不做逐笔配对/结清状态机，按人聚合净额即可。
 * date 与 transactions 一致存 epoch millis，dueDate 存 "yyyy-MM-dd" 字符串（空串=无约定）。
 */
@Entity(
    tableName = "loan_records",
    foreignKeys = [
        ForeignKey(
            entity = Person::class,
            parentColumns = ["id"],
            childColumns = ["personId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("personId"), Index("date")]
)
data class LoanRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "personId") val personId: Long,
    val type: String,
    val amountMinor: Long,
    val date: Long,
    val note: String = "",
    val dueDate: String = "",
    val createdAt: Long = System.currentTimeMillis()
)
