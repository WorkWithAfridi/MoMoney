package com.workwithafridi.momoney

import androidx.room.Room
import com.workwithafridi.momoney.core.database.MoMoneyDatabase
import com.workwithafridi.momoney.core.database.buildMoMoneyDatabase
import java.io.File
import java.nio.file.Files

/** A file-backed database in a fresh temp dir, so tests can also close and reopen it. */
class TempDatabase {
    val dir: File = Files.createTempDirectory("momoney-db").toFile()
    val file: File = File(dir, MoMoneyDatabase.FILE_NAME)
    fun open(): MoMoneyDatabase = Room.databaseBuilder<MoMoneyDatabase>(name = file.absolutePath).buildMoMoneyDatabase()
}
