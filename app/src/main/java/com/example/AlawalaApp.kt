package com.example

import android.app.Application
import com.example.data.backup.BackupManager
import com.example.data.local.AlawalaDatabase
import com.example.data.local.PreferencesManager
import com.example.data.repository.BusinessRepository
import com.example.data.repository.BusinessManagementRepository
import com.example.data.sync.CloudflareSyncGateway
import com.example.data.sync.CloudSyncSessionStore
import com.example.documents.DocumentImageGenerator
import com.example.documents.PdfDocumentGenerator
import com.example.documents.ReportExportGenerator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(application: Application) {
    val applicationContext: Application = application

    val database: AlawalaDatabase by lazy { AlawalaDatabase.create(application) }
    val preferencesManager: PreferencesManager by lazy { PreferencesManager(application) }
    val repository: BusinessRepository by lazy { BusinessRepository(application, database, preferencesManager) }
    val businessManagementRepository: BusinessManagementRepository by lazy { BusinessManagementRepository(database, preferencesManager) }
    val pdfGenerator: PdfDocumentGenerator by lazy { PdfDocumentGenerator(application) }
    val reportExportGenerator: ReportExportGenerator by lazy { ReportExportGenerator(application) }
    val imageGenerator: DocumentImageGenerator by lazy { DocumentImageGenerator(application) }
    val backupManager: BackupManager by lazy { BackupManager(application, database, preferencesManager) }
    val syncGateway: CloudflareSyncGateway by lazy { CloudflareSyncGateway() }
    val cloudSessionStore: CloudSyncSessionStore by lazy { CloudSyncSessionStore(application) }
}

class AlawalaApp : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        appScope.launch {
            container.repository.ensureBusinessProfileSeeded()
        }
    }
}
