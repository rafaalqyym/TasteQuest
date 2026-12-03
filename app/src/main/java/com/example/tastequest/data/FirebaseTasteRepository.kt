package com.example.tastequest.data

import android.content.Context
import com.example.tastequest.model.FoodEntry
import com.google.android.gms.tasks.Tasks
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import java.util.concurrent.TimeUnit

class FirebaseTasteRepository(context: Context) : TasteRepository {

    private val localRepo = LocalTasteRepository(context)
    private val firestore by lazy { FirebaseFirestore.getInstance() }

    override fun register(email: String, name: String, password: String): Boolean {
        return localRepo.register(email, name, password)
    }

    override fun authenticate(email: String, password: String): Boolean {
        return localRepo.authenticate(email, password)
    }

    override fun getAccountName(email: String): String {
        return localRepo.getAccountName(email)
    }

    override fun updateAccountName(email: String, name: String): Boolean {
        return localRepo.updateAccountName(email, name)
    }

    override fun getAllEntries(userId: String): List<FoodEntry> {
        return localRepo.getAllEntries(userId)
    }

    override fun getEntryById(id: Long, userId: String): FoodEntry? {
        return localRepo.getEntryById(id, userId)
    }

    override fun saveEntry(entry: FoodEntry): Long {
        val savedId = localRepo.saveEntry(entry)
        val finalEntry = if (entry.id == 0L) entry.copy(id = savedId) else entry

        if (finalEntry.userId.isNotBlank()) {
            val sanitizedUserId = sanitizeUserId(finalEntry.userId)
            val docData = hashMapOf(
                "id" to finalEntry.id,
                "userId" to finalEntry.userId,
                "foodName" to finalEntry.foodName,
                "category" to finalEntry.category,
                "price" to finalEntry.price,
                "place" to finalEntry.place,
                "rating" to finalEntry.rating,
                "notes" to finalEntry.notes,
                "photoUrl" to finalEntry.photoUrl,
                "dateTried" to finalEntry.dateTried,
                "createdAt" to finalEntry.createdAt
            )
            try {
                firestore.collection("users")
                    .document(sanitizedUserId)
                    .collection("foods")
                    .document(finalEntry.id.toString())
                    .set(docData, SetOptions.merge())
            } catch (_: Exception) {
            }
        }
        return savedId
    }

    override fun deleteEntry(id: Long, userId: String): Boolean {
        val deletedLocally = localRepo.deleteEntry(id, userId)
        if (userId.isNotBlank()) {
            val sanitizedUserId = sanitizeUserId(userId)
            try {
                firestore.collection("users")
                    .document(sanitizedUserId)
                    .collection("foods")
                    .document(id.toString())
                    .delete()
            } catch (_: Exception) {
            }
        }
        return deletedLocally
    }

    override fun syncWithCloud(userId: String) {
        if (userId.isBlank()) return
        val sanitizedUserId = sanitizeUserId(userId)
        try {
            val task = firestore.collection("users")
                .document(sanitizedUserId)
                .collection("foods")
                .get()
            val querySnapshot = Tasks.await(task, 10, TimeUnit.SECONDS)
            if (querySnapshot != null && !querySnapshot.isEmpty) {
                for (doc in querySnapshot.documents) {
                    val id = doc.getLong("id") ?: continue
                    val foodName = doc.getString("foodName") ?: ""
                    val category = doc.getString("category") ?: ""
                    val price = doc.getLong("price") ?: 0L
                    val place = doc.getString("place") ?: ""
                    val rating = (doc.getLong("rating") ?: 5L).toInt()
                    val notes = doc.getString("notes") ?: ""
                    val photoUrl = doc.getString("photoUrl") ?: ""
                    val dateTried = doc.getString("dateTried") ?: ""
                    val createdAt = doc.getLong("createdAt") ?: System.currentTimeMillis()

                    val entry = FoodEntry(
                        id = id,
                        userId = userId,
                        foodName = foodName,
                        category = category,
                        price = price,
                        place = place,
                        rating = rating,
                        notes = notes,
                        photoUrl = photoUrl,
                        dateTried = dateTried,
                        createdAt = createdAt
                    )
                    localRepo.saveEntry(entry)
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun sanitizeUserId(userId: String): String {
        return userId.replace("@", "_at_").replace(".", "_dot_")
    }
}
