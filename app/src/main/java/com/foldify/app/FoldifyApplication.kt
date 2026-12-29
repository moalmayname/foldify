package com.foldify.app

import android.app.Application
import com.foldify.app.data.FolderRepository
import com.foldify.app.data.InstalledAppScanner

class FoldifyApplication : Application() {
    lateinit var scanner: InstalledAppScanner
        private set

    lateinit var repository: FolderRepository
        private set

    override fun onCreate() {
        super.onCreate()
        scanner = InstalledAppScanner(this)
        repository = FolderRepository(this, scanner)
    }
}
