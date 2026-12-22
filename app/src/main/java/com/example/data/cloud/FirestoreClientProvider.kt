package com.example.data.cloud

import android.content.Context
import com.example.R
import com.google.firebase.firestore.FirebaseFirestore

object FirestoreClientProvider {
    @Volatile
    private var instance: FirebaseFirestore? = null

    fun get(context: Context): FirebaseFirestore {
        return instance ?: synchronized(this) {
            instance ?: FirebaseFirestore.getInstance(
                context.applicationContext.getString(R.string.firestore_database_id)
            ).also { instance = it }
        }
    }
}
