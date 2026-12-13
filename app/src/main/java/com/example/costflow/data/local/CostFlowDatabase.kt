package com.example.costflow.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * v1 → v2：新增借还往来两张表。必须显式迁移，
 * 绝不 fallbackToDestructiveMigration，否则用户已有账单会全部丢失。
 */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `persons` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL," +
                "`name` TEXT NOT NULL," +
                "`sortOrder` INTEGER NOT NULL," +
                "`createdAt` INTEGER NOT NULL)"
        )
        db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_persons_name` " +
                "ON `persons` (`name`)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `loan_records` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL," +
                "`personId` INTEGER NOT NULL," +
                "`type` TEXT NOT NULL," +
                "`amountMinor` INTEGER NOT NULL," +
                "`date` INTEGER NOT NULL," +
                "`note` TEXT NOT NULL," +
                "`dueDate` TEXT NOT NULL," +
                "`createdAt` INTEGER NOT NULL," +
                "FOREIGN KEY(`personId`) REFERENCES `persons`(`id`) " +
                "ON UPDATE NO ACTION ON DELETE CASCADE)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_loan_records_personId` " +
                "ON `loan_records` (`personId`)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_loan_records_date` " +
                "ON `loan_records` (`date`)"
        )
    }
}

@Database(
    entities = [
        Transaction::class,
        Category::class,
        Account::class,
        CategoryBudget::class,
        Person::class,
        LoanRecord::class
    ],
    version = 2,
    exportSchema = false
)
abstract class CostFlowDatabase : RoomDatabase() {
    abstract fun dao(): CostFlowDao
}

/** 自用项目不引入 Hilt，用一个轻量单例持有数据库 */
object DatabaseProvider {

    @Volatile
    private var db: CostFlowDatabase? = null
    private lateinit var appContext: Context

    fun init(context: Context) {
        appContext = context.applicationContext
        if (db == null) {
            synchronized(this) {
                if (db == null) {
                    db = Room.databaseBuilder(
                        appContext,
                        CostFlowDatabase::class.java,
                        "costflow.db"
                    ).addMigrations(MIGRATION_1_2).build()
                }
            }
        }
    }

    fun get(): CostFlowDatabase =
        db ?: error("DatabaseProvider.init() 必须先于任何 ViewModel 创建")

    private fun prefs(): SharedPreferences =
        appContext.getSharedPreferences("costflow_prefs", Context.MODE_PRIVATE)

    /** 对应 iOS @AppStorage("lastAccountName") */
    fun lastAccountName(): String = prefs().getString("lastAccountName", "") ?: ""

    fun setLastAccountName(name: String) {
        prefs().edit().putString("lastAccountName", name).apply()
    }

    /** 对应 iOS App.init 中的种子逻辑：分类带版本号 v2，账户仅首次写入 */
    suspend fun seed() = withContext(Dispatchers.IO) {
        val dao = get().dao()
        val version = prefs().getInt("presetCategoriesVersion", 0)

        if (version < 2) {
            val existing = dao.allCategoriesOnce()
            val byName = existing.associateBy { it.name }.toMutableMap()

            for (node in PresetCategories.hierarchy) {
                val parent = byName[node.name] ?: run {
                    val id = dao.insertCategory(
                        Category(
                            name = node.name,
                            icon = node.icon,
                            color = node.color,
                            type = node.type,
                            sortOrder = node.sortOrder
                        )
                    )
                    Category(
                        id = id,
                        name = node.name,
                        icon = node.icon,
                        color = node.color,
                        type = node.type,
                        sortOrder = node.sortOrder
                    ).also { byName[it.name] = it }
                }

                node.children.forEachIndexed { index, childName ->
                    if (!byName.containsKey(childName)) {
                        val id = dao.insertCategory(
                            Category(
                                name = childName,
                                icon = node.icon,
                                color = node.color,
                                type = node.type,
                                sortOrder = index + 1,
                                parentId = parent.id
                            )
                        )
                        byName[childName] = Category(
                            id = id,
                            name = childName,
                            icon = node.icon,
                            color = node.color,
                            type = node.type,
                            sortOrder = index + 1,
                            parentId = parent.id
                        )
                    }
                }
            }
            prefs().edit().putInt("presetCategoriesVersion", 2).apply()
        }

        if (dao.accountCount() == 0) {
            for (preset in PresetAccounts.all) {
                dao.insertAccount(
                    Account(
                        name = preset.name,
                        icon = preset.icon,
                        color = preset.color,
                        sortOrder = preset.sortOrder
                    )
                )
            }
        }
    }
}
