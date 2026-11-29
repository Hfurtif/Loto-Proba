package com.lotoproba.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.lotoproba.app.data.db.LotoDao
import com.lotoproba.app.data.db.LotoDatabase
import com.lotoproba.app.data.model.LotoDraw
import com.lotoproba.app.data.repository.LotoRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LotoDatabaseTest {

    private lateinit var database: LotoDatabase
    private lateinit var dao: LotoDao
    private lateinit var repository: LotoRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, LotoDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = database.lotoDao()
        repository = LotoRepository(lotoDao = dao, appContext = context)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `insert and retrieve LotoDraw with numbers date and metadata`() = runBlocking {
        val draw = LotoDraw(
            sourceId = "niger_loto",
            dateString = "2026-11-28",
            drawName = "Tirage Spécial",
            n1 = 4,
            n2 = 19,
            n3 = 42,
            n4 = 67,
            n5 = 88,
            timestamp = 1_764_300_000_000L
        )

        val insertedId = repository.insertDraw(draw)
        assertTrue(insertedId > 0)

        val stored = repository.getStoredDraws("niger_loto")
        assertEquals(1, stored.size)
        val retrieved = stored.first()
        assertEquals(listOf(4, 19, 42, 67, 88), retrieved.getNumbersList())
        assertEquals("2026-11-28", retrieved.dateString)
        assertEquals("Tirage Spécial", retrieved.drawName)
        assertEquals("niger_loto", retrieved.sourceId)
        assertEquals(1_764_300_000_000L, retrieved.timestamp)
        assertTrue(retrieved.isValid())
    }

    @Test
    fun `unique index prevents duplicate date per source while allowing different sources`() = runBlocking {
        val draw1 = LotoDraw(
            sourceId = "niger_loto",
            dateString = "2026-11-25",
            drawName = "Tirage Principal",
            n1 = 1, n2 = 12, n3 = 23, n4 = 34, n5 = 45
        )
        val duplicateSameSource = LotoDraw(
            sourceId = "niger_loto",
            dateString = "2026-11-25",
            drawName = "Doublon",
            n1 = 2, n2 = 13, n3 = 24, n4 = 35, n5 = 46
        )
        val sameDateOtherSource = LotoDraw(
            sourceId = "autre_source",
            dateString = "2026-11-25",
            drawName = "Autre Loto",
            n1 = 5, n2 = 15, n3 = 25, n4 = 35, n5 = 55
        )

        val firstId = dao.insertDraw(draw1)
        val dupId = dao.insertDraw(duplicateSameSource)
        val otherId = dao.insertDraw(sameDateOtherSource)

        assertTrue(firstId > 0)
        assertEquals(-1L, dupId)
        assertTrue(otherId > 0)

        val nigerDraws = dao.getDrawsBySourceFlow("niger_loto").first()
        assertEquals(1, nigerDraws.size)
        assertEquals("Tirage Principal", nigerDraws.first().drawName)
        assertEquals(1, dao.countDrawsFlow("niger_loto").first())
    }

    @Test
    fun `draws are ordered descending by date and deletion removes record`() = runBlocking {
        val older = LotoDraw(
            sourceId = "niger_loto",
            dateString = "2026-11-20",
            n1 = 3, n2 = 11, n3 = 22, n4 = 50, n5 = 71
        )
        val newer = LotoDraw(
            sourceId = "niger_loto",
            dateString = "2026-11-27",
            n1 = 8, n2 = 14, n3 = 31, n4 = 62, n5 = 90
        )

        dao.insertDraws(listOf(older, newer))

        val ordered = repository.getDrawsFlow("niger_loto").first()
        assertEquals(listOf("2026-11-27", "2026-11-20"), ordered.map { it.dateString })

        val byDate = dao.getDrawByDate("niger_loto", "2026-11-27")
        assertNotNull(byDate)

        repository.deleteDraw(ordered.first())
        assertNull(dao.getDrawByDate("niger_loto", "2026-11-27"))
        assertEquals(1, dao.countDrawsFlow("niger_loto").first())
    }

    @Test
    fun `migration 1 to 2 to 3 preserves distinct rows and keeps smallest id on duplicates`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_test_loto_db"
        context.deleteDatabase(dbName)

        val helperFactory = androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory()
        val callback = object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(1) {
            override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `loto_draws` (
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
                    CREATE TABLE IF NOT EXISTS `loto_sources` (
                        `id` TEXT NOT NULL PRIMARY KEY,
                        `name` TEXT NOT NULL,
                        `country` TEXT NOT NULL,
                        `url` TEXT NOT NULL,
                        `parserPreset` TEXT NOT NULL,
                        `lastUpdateTimestamp` INTEGER,
                        `lastUpdateStatus` TEXT NOT NULL,
                        `isActive` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `proposed_combinations` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `sourceId` TEXT NOT NULL,
                        `targetDateString` TEXT NOT NULL,
                        `rank` INTEGER NOT NULL,
                        `numbersCsv` TEXT NOT NULL,
                        `scorePercent` REAL NOT NULL,
                        `weightsSummary` TEXT NOT NULL,
                        `createdTimestamp` INTEGER NOT NULL,
                        `evaluated` INTEGER NOT NULL,
                        `matchedCount` INTEGER NOT NULL,
                        `matchedNumbersCsv` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
            }

            override fun onUpgrade(
                db: androidx.sqlite.db.SupportSQLiteDatabase,
                oldVersion: Int,
                newVersion: Int
            ) = Unit
        }

        val config = androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(callback)
            .build()

        val rawOpenHelper = helperFactory.create(config)
        val rawDb = rawOpenHelper.writableDatabase
        // Insérer 3 lignes : 2 avec le même (sourceId, dateString) + 1 date distincte
        rawDb.execSQL(
            "INSERT INTO loto_draws (id, sourceId, dateString, drawName, n1, n2, n3, n4, n5, timestamp) " +
                "VALUES (10, 'niger_loto', '2026-11-01', 'Premier', 1, 2, 3, 4, 5, 1000)"
        )
        rawDb.execSQL(
            "INSERT INTO loto_draws (id, sourceId, dateString, drawName, n1, n2, n3, n4, n5, timestamp) " +
                "VALUES (25, 'niger_loto', '2026-11-01', 'DoublonPlusRecent', 6, 7, 8, 9, 10, 2000)"
        )
        rawDb.execSQL(
            "INSERT INTO loto_draws (id, sourceId, dateString, drawName, n1, n2, n3, n4, n5, timestamp) " +
                "VALUES (30, 'niger_loto', '2026-11-02', 'Distinct', 11, 22, 33, 44, 55, 3000)"
        )

        // Exécuter MIGRATION_1_2 puis MIGRATION_2_3
        LotoDatabase.MIGRATION_1_2.migrate(rawDb)
        LotoDatabase.MIGRATION_2_3.migrate(rawDb)

        rawDb.query("SELECT id, dateString, drawName FROM loto_draws ORDER BY id ASC").use { cursor ->
            assertEquals(2, cursor.count)
            assertTrue(cursor.moveToFirst())
            assertEquals(10L, cursor.getLong(0))
            assertEquals("2026-11-01", cursor.getString(1))
            assertEquals("Premier", cursor.getString(2))

            assertTrue(cursor.moveToNext())
            assertEquals(30L, cursor.getLong(0))
            assertEquals("2026-11-02", cursor.getString(1))
            assertEquals("Distinct", cursor.getString(2))
        }
        rawOpenHelper.close()

        // Vérifier l'ouverture par Room à la version 3 sans fallback destructif
        val migratedRoomDb = Room.databaseBuilder(context, LotoDatabase::class.java, dbName)
            .addMigrations(LotoDatabase.MIGRATION_1_2, LotoDatabase.MIGRATION_2_3)
            .allowMainThreadQueries()
            .build()
        try {
            runBlocking {
                val allDraws = migratedRoomDb.lotoDao().getDrawsBySource("niger_loto")
                assertEquals(2, allDraws.size)
                assertEquals(listOf("2026-11-02", "2026-11-01"), allDraws.map { it.dateString })
            }
        } finally {
            migratedRoomDb.close()
            context.deleteDatabase(dbName)
        }
    }
}
