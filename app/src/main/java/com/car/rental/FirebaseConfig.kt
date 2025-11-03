package com.car.rental

import com.google.firebase.database.FirebaseDatabase

object FirebaseConfig {
    // Explicit Realtime Database URL provided by user
    const val DB_URL: String = "https://car-rental-73e16-default-rtdb.firebaseio.com/"

    fun db(): FirebaseDatabase = FirebaseDatabase.getInstance(DB_URL)
}


