package com.jagica.cellar.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [Wine::class, Rack::class, Bottle::class, Drink::class],
    version = 1,
    exportSchema = true,
)
abstract class CellarDatabase : RoomDatabase() {
    abstract fun dao(): CellarDao

    companion object {
        fun create(context: Context): CellarDatabase =
            Room.databaseBuilder(context, CellarDatabase::class.java, "cellar.db").build()
    }
}
