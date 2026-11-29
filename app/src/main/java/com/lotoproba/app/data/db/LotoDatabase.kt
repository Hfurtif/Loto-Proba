package com.lotoproba.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.lotoproba.app.data.model.AiEvaluationRecord
import com.lotoproba.app.data.model.LotoDraw
import com.lotoproba.app.data.model.LotoSource
import com.lotoproba.app.data.model.ProposedCombination

@Database(
    entities = [
        LotoDraw::class,
        LotoSource::class,
        ProposedCombination::class,
        AiEvaluationRecord::class
    ],
    version = 3,
    exportSchema = true
)
abstract class LotoDatabase : RoomDatabase() {

    abstract fun lotoDao(): LotoDao

    companion object {
        @Volatile
        private var INSTANCE: LotoDatabase? = null

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ai_evaluations` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `sourceId` TEXT NOT NULL,
                        `dateGenerated` TEXT NOT NULL,
                        `targetDate` TEXT NOT NULL,
                        `bankerN1` INTEGER NOT NULL,
                        `nap2PairsCsv` TEXT NOT NULL,
                        `nap3TriosCsv` TEXT NOT NULL,
                        `perm5Csv` TEXT NOT NULL,
                        `aiReasoning` TEXT NOT NULL,
                        `confidenceScore` INTEGER NOT NULL,
                        `evaluated` INTEGER NOT NULL,
                        `actualDrawDate` TEXT,
                        `actualWinningNumbersCsv` TEXT,
                        `verdictSummary` TEXT,
                        `explanationWhy` TEXT,
                        `actionAdviceNextDraw` TEXT,
                        `matchedCount` INTEGER NOT NULL,
                        `timestamp` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Reconstruction de table sans suppression globale :
                // conserve uniquement la ligne avec le plus petit id (MIN(id)) en cas de doublon (sourceId, dateString)
                // et préserve toutes les autres lignes intactes.
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `loto_draws_new` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `sourceId` TEXT NOT NULL,
                        `dateString` TEXT NOT NULL,
                        `drawName` TEXT NOT NULL,
                        `n1` INTEGER NOT NULL,
                        `n2` INTEGER NOT NULL,
                        `n3` INTEGER NOT NULL,
                        `n4` INTEGER NOT NULL,
                        `n5` INTEGER NOT NULL,
                        `timestamp` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO `loto_draws_new` (`id`, `sourceId`, `dateString`, `drawName`, `n1`, `n2`, `n3`, `n4`, `n5`, `timestamp`)
                    SELECT d.`id`, d.`sourceId`, d.`dateString`, d.`drawName`, d.`n1`, d.`n2`, d.`n3`, d.`n4`, d.`n5`, d.`timestamp`
                    FROM `loto_draws` d
                    INNER JOIN (
                        SELECT MIN(`id`) AS min_id
                        FROM `loto_draws`
                        GROUP BY `sourceId`, `dateString`
                    ) keep ON d.`id` = keep.`min_id`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `loto_draws`")
                db.execSQL("ALTER TABLE `loto_draws_new` RENAME TO `loto_draws`")
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_loto_draws_sourceId_dateString` ON `loto_draws` (`sourceId`, `dateString`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_loto_draws_dateString` ON `loto_draws` (`dateString`)"
                )
            }
        }

        fun getDatabase(context: Context): LotoDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    LotoDatabase::class.java,
                    "loto_proba_database"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
