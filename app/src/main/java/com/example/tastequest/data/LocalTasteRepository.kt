package com.example.tastequest.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.example.tastequest.model.FoodEntry
import java.security.MessageDigest
import java.util.UUID

class LocalTasteRepository(context: Context) :
    SQLiteOpenHelper(context.applicationContext, "tastequest.db", null, 1), TasteRepository {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE accounts(email TEXT PRIMARY KEY, name TEXT NOT NULL, salt TEXT NOT NULL, password_hash TEXT NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE foods(id INTEGER PRIMARY KEY AUTOINCREMENT, user_id TEXT NOT NULL, food_name TEXT NOT NULL, category TEXT NOT NULL, price INTEGER NOT NULL, place TEXT NOT NULL, rating INTEGER NOT NULL, notes TEXT NOT NULL, photo_url TEXT NOT NULL, date_tried TEXT NOT NULL, created_at INTEGER NOT NULL)"
        )
        db.execSQL("CREATE INDEX foods_user_date ON foods(user_id, date_tried)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    override fun register(email: String, name: String, password: String): Boolean {
        val salt = UUID.randomUUID().toString()
        val values = ContentValues().apply {
            put("email", email)
            put("name", name)
            put("salt", salt)
            put("password_hash", hash(salt, password))
        }
        return try {
            writableDatabase.insertOrThrow("accounts", null, values) > 0
        } catch (_: Exception) {
            false
        }
    }

    override fun authenticate(email: String, password: String): Boolean {
        readableDatabase.rawQuery(
            "SELECT salt, password_hash FROM accounts WHERE email=?",
            arrayOf(email)
        ).use { cursor ->
            return cursor.moveToFirst() && cursor.getString(1) == hash(cursor.getString(0), password)
        }
    }

    override fun getAccountName(email: String): String {
        readableDatabase.rawQuery(
            "SELECT name FROM accounts WHERE email=?",
            arrayOf(email)
        ).use { cursor ->
            return if (cursor.moveToFirst()) cursor.getString(0) else email.substringBefore("@")
        }
    }

    override fun updateAccountName(email: String, name: String): Boolean {
        val rows = writableDatabase.update(
            "accounts",
            ContentValues().apply { put("name", name) },
            "email=?",
            arrayOf(email)
        )
        return rows > 0
    }

    override fun getAllEntries(userId: String): List<FoodEntry> {
        val result = mutableListOf<FoodEntry>()
        readableDatabase.rawQuery(
            "SELECT id, user_id, food_name, category, price, place, rating, notes, photo_url, date_tried, created_at FROM foods WHERE user_id=? ORDER BY date_tried DESC, created_at DESC",
            arrayOf(userId)
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result += cursor.toFoodEntry()
            }
        }
        return result
    }

    override fun getEntryById(id: Long, userId: String): FoodEntry? {
        readableDatabase.rawQuery(
            "SELECT id, user_id, food_name, category, price, place, rating, notes, photo_url, date_tried, created_at FROM foods WHERE id=? AND user_id=?",
            arrayOf(id.toString(), userId)
        ).use { cursor ->
            return if (cursor.moveToFirst()) cursor.toFoodEntry() else null
        }
    }

    override fun saveEntry(entry: FoodEntry): Long {
        val values = ContentValues().apply {
            put("user_id", entry.userId)
            put("food_name", entry.foodName)
            put("category", entry.category)
            put("price", entry.price)
            put("place", entry.place)
            put("rating", entry.rating)
            put("notes", entry.notes)
            put("photo_url", entry.photoUrl)
            put("date_tried", entry.dateTried)
            put("created_at", entry.createdAt)
        }
        return if (entry.id == 0L) {
            writableDatabase.insert("foods", null, values)
        } else {
            writableDatabase.update(
                "foods",
                values,
                "id=? AND user_id=?",
                arrayOf(entry.id.toString(), entry.userId)
            )
            entry.id
        }
    }

    override fun deleteEntry(id: Long, userId: String): Boolean {
        return writableDatabase.delete(
            "foods",
            "id=? AND user_id=?",
            arrayOf(id.toString(), userId)
        ) > 0
    }

    private fun android.database.Cursor.toFoodEntry() = FoodEntry(
        id = getLong(0),
        userId = getString(1),
        foodName = getString(2),
        category = getString(3),
        price = getLong(4),
        place = getString(5),
        rating = getInt(6),
        notes = getString(7),
        photoUrl = getString(8),
        dateTried = getString(9),
        createdAt = getLong(10)
    )

    private fun hash(salt: String, password: String): String {
        return MessageDigest.getInstance("SHA-256")
            .digest("$salt:$password".toByteArray())
            .joinToString("") { "%02x".format(it) }
    }
}

object TasteServiceLocator {
    @Volatile
    private var repository: TasteRepository? = null

    fun getRepository(context: Context): TasteRepository {
        return repository ?: synchronized(this) {
            repository ?: FirebaseTasteRepository(context.applicationContext).also {
                repository = it
            }
        }
    }

    fun getSessionManager(context: Context): SessionManager = SessionManager(context)
}
