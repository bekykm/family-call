package com.familycall.launcher

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.familycall.launcher.data.AppDatabase
import com.familycall.launcher.data.Child
import com.familycall.launcher.domain.TelegramAction
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ChildDaoTest {
    private val database =
        Room.inMemoryDatabaseBuilder(InstrumentationRegistry.getInstrumentation().targetContext, AppDatabase::class.java).build()
    private val dao = database.children()

    @After fun close() = database.close()

    private suspend fun add(name: String): Child {
        val child = Child(name = name, telegram = "@$name", position = dao.nextPosition())
        return child.copy(id = dao.insert(child))
    }

    private suspend fun names() = dao.getAll().map { it.name }

    @Test fun addEditRemove() = runBlocking {
        val sara = add("sara")
        add("daniel")
        dao.update(sara.copy(name = "Sara", action = TelegramAction.VIDEO, linkedUserId = 42))
        assertEquals(listOf("Sara", "daniel"), names())
        assertEquals(TelegramAction.VIDEO, dao.getAll().first().action)
        assertEquals(42L, dao.getAll().first().linkedUserId)
        dao.delete(dao.getAll().first())
        assertEquals(listOf("daniel"), names())
    }

    @Test fun moveChangesOrderAndStopsAtTheEnds() = runBlocking {
        val a = add("a")
        add("b")
        val c = add("c")
        dao.move(c.id, -1)
        assertEquals(listOf("a", "c", "b"), names())
        dao.move(a.id, -1)
        assertEquals(listOf("a", "c", "b"), names())
    }

    @Test fun holdsAHundredChildren() = runBlocking {
        repeat(100) { add("child$it") }
        assertEquals(100, names().size)
        assertEquals("child99", names().last())
    }
}
