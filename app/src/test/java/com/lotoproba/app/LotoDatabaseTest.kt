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
}
