package com.familycall.launcher.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import com.familycall.launcher.domain.TelegramAction
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "children")
data class Child(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** File name inside the app's private photo folder. */
    val photoFile: String? = null,
    /** Username, phone number or chat ID, exactly as the admin typed it. */
    val telegram: String,
    /** Set when the admin links the child to a Telegram contact. Makes direct calls reliable. */
    val linkedUserId: Long? = null,
    val action: TelegramAction = TelegramAction.VOICE,
    /** Normal phone number for the Call button. */
    val phone: String? = null,
    val position: Int = 0,
)

@Dao
interface ChildDao {
    @Query("SELECT * FROM children ORDER BY position, id")
    fun observeAll(): Flow<List<Child>>

    @Query("SELECT * FROM children ORDER BY position, id")
    suspend fun getAll(): List<Child>

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM children")
    suspend fun nextPosition(): Int

    @Insert
    suspend fun insert(child: Child): Long

    @Update
    suspend fun update(child: Child)

    @Update
    suspend fun updateAll(children: List<Child>)

    @Delete
    suspend fun delete(child: Child)

    /** Moves a child one place earlier (-1) or later (+1) on the home screen. */
    @Transaction
    suspend fun move(childId: Long, by: Int) {
        val order = getAll().toMutableList()
        val from = order.indexOfFirst { it.id == childId }
        val to = from + by
        if (from < 0 || to !in order.indices) return
        order.add(to, order.removeAt(from))
        updateAll(order.mapIndexed { index, child -> child.copy(position = index) })
    }
}

@Database(entities = [Child::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun children(): ChildDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "family.db").build()
    }
}
