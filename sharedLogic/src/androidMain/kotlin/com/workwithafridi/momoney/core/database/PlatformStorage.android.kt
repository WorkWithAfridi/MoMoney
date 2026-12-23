package com.workwithafridi.momoney.core.database

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import com.workwithafridi.momoney.data.preferences.APP_DATASTORE_FILE

/** Room builder for the app database in the standard Android databases directory. */
fun androidDatabaseBuilder(context: Context): RoomDatabase.Builder<MoMoneyDatabase> {
    val app = context.applicationContext
    return Room.databaseBuilder<MoMoneyDatabase>(app, app.getDatabasePath(MoMoneyDatabase.FILE_NAME).absolutePath)
}

/** DataStore file in the app's private files directory. */
fun androidDataStorePath(context: Context): String =
    context.applicationContext.filesDir.resolve(APP_DATASTORE_FILE).absolutePath
