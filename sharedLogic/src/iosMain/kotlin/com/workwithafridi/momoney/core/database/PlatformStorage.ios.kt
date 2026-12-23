package com.workwithafridi.momoney.core.database

import androidx.room.Room
import androidx.room.RoomDatabase
import com.workwithafridi.momoney.data.preferences.APP_DATASTORE_FILE
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSUserDomainMask

/** Room builder for the app database in the iOS Documents directory. */
fun iosDatabaseBuilder(): RoomDatabase.Builder<MoMoneyDatabase> =
    Room.databaseBuilder<MoMoneyDatabase>(name = documentsPath() + "/" + MoMoneyDatabase.FILE_NAME)

fun iosDataStorePath(): String = documentsPath() + "/" + APP_DATASTORE_FILE

@OptIn(ExperimentalForeignApi::class)
private fun documentsPath(): String {
    val url = NSFileManager.defaultManager.URLForDirectory(NSDocumentDirectory, NSUserDomainMask, null, true, null)
    return requireNotNull(url?.path) { "Documents directory unavailable" }
}
