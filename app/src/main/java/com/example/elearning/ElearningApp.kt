package com.example.elearning

import com.example.elearning.data.download.DownloadedFilesInspector
import com.example.elearning.data.download.DownloadPreferences
import com.example.elearning.ui.viewmodel.DownloadsViewModel
import com.example.elearning.notifications.MessagingTopics
import com.example.elearning.notifications.syncMaterialTopic
import com.example.elearning.notifications.NotificationChannels
import com.example.elearning.data.network.ConnectivityNetworkMonitor
import com.example.elearning.data.repository.CatalogSyncResult
import com.example.elearning.data.repository.CatalogSyncer
import com.example.elearning.data.repository.PreferenceCatalogVersion
import com.example.elearning.data.remote.FirestoreCatalogDataSource
import com.example.elearning.data.local.CatalogApplier
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import com.example.elearning.data.sync.WorkManagerCatalogSyncScheduler
import com.example.elearning.data.sync.observeCatalogSchedule
import com.example.elearning.notifications.NotificationHelper
import com.example.elearning.worker.CatalogSyncTask
import kotlinx.coroutines.CoroutineStart
import com.example.elearning.data.remote.FirestoreAdminCatalogDataSource
import com.example.elearning.data.repository.AdminCatalogRepository
import android.app.Application
import android.util.Log
import androidx.work.WorkManager
import com.example.elearning.data.download.HttpUrlConnectionFetcher
import com.example.elearning.data.download.MaterialDownloadRepository
import com.example.elearning.data.download.MaterialDownloader
import com.example.elearning.data.download.RoomDownloadStore
import com.example.elearning.data.download.WorkManagerMaterialDownloadRepository
import java.io.File
import kotlinx.coroutines.CancellationException
import com.example.elearning.data.remote.FirestoreResultsDataSource
import com.example.elearning.data.repository.QuizResultSyncer
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import com.example.elearning.data.remote.FirebaseAuthRepository
import com.example.elearning.data.repository.MaterialRepository
import com.example.elearning.data.repository.QuizRepository
import com.example.elearning.data.repository.RoomMaterialRepository
import com.example.elearning.data.repository.RoomQuizRepository
import com.example.elearning.data.repository.AdminRepository
import com.example.elearning.data.repository.FirestoreAdminRepository
import com.example.elearning.data.repository.AuthRepository
import com.example.elearning.data.repository.CourseRepository
import com.example.elearning.data.repository.RoomCourseRepository
import com.example.elearning.data.local.AppDatabase
import com.example.elearning.data.local.seedIfEmpty
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import com.example.elearning.data.repository.QuizResultRepository
import com.example.elearning.data.repository.RoomQuizResultRepository
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(application: Application) {
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val networkMonitor = ConnectivityNetworkMonitor(application, applicationScope)
    val database = AppDatabase.getInstance(application)
    val seedReady = applicationScope.async { seedIfEmpty(database) }
    val materialDownloader = MaterialDownloader(
        HttpUrlConnectionFetcher(), File(application.filesDir, "materials"), RoomDownloadStore(database.materialDao())
    )
    val downloadSettings = DownloadPreferences(
        application.getSharedPreferences("downloads", Application.MODE_PRIVATE))
    private val inspector = DownloadedFilesInspector(materialDownloader::verifyDownloads)
    val downloadsFactory by lazy {
        DownloadsViewModel.Factory(
            { database.materialDao().observeDownloaded().map(inspector::inspect) },
            courseRepository, materialDownloadRepository, downloadSettings)
    }
    val materialDownloadRepository: MaterialDownloadRepository by lazy {
        WorkManagerMaterialDownloadRepository(WorkManager.getInstance(application), database.materialDao(), downloadSettings, materialDownloader)
    }
    val courseRepository: CourseRepository = RoomCourseRepository(database.courseDao())
    val materialRepository: MaterialRepository = RoomMaterialRepository(database.materialDao(), database.completedMaterialDao())
    val quizRepository: QuizRepository = RoomQuizRepository(database.quizDao())
    val quizResultRepository: QuizResultRepository = RoomQuizResultRepository(
        database.quizResultDao(), applicationScope
    )
    private val remoteCatalog by lazy { FirestoreCatalogDataSource() }
    private val localCatalog by lazy { CatalogApplier(database, materialDownloader) }
    val catalogSyncer by lazy {
        CatalogSyncer(remoteCatalog, localCatalog,
            PreferenceCatalogVersion(application.getSharedPreferences("catalog_version", Application.MODE_PRIVATE)),
            networkMonitor, { authRepository.currentUser.first()?.uid }, { seedReady.await() })
    }
    private val remoteResults = FirestoreResultsDataSource()
    val quizResultSyncer = QuizResultSyncer(quizResultRepository, remoteResults)
    val authRepository: AuthRepository by lazy { FirebaseAuthRepository() }
    val adminRepository: AdminRepository = FirestoreAdminRepository(
        authRepository.currentUser.map { it?.uid }, applicationScope
    )
    val adminCatalog by lazy {
        AdminCatalogRepository(adminRepository, FirestoreAdminCatalogDataSource(), catalogSyncer,
            { id -> database.materialDao().observeByCourse(id).first().map { it.id } }, networkMonitor::onlineNow,
            { seedReady.await(); localCatalog.readLocal() }, remoteCatalog::fetchMeta)
    }
    val catalogSyncScheduler by lazy { WorkManagerCatalogSyncScheduler(WorkManager.getInstance(application)) }
    val notificationHelper = NotificationHelper(application)
    internal val catalogSyncTask by lazy {
        CatalogSyncTask(catalogSyncer) { notificationHelper.showNewMaterial(it.courseId, it.title, it.body) }
    }

    // Proces uruchomiony wyłącznie przez WorkManager pozostawia odczyt katalogu workerowi.
    val foregroundCatalogSync = applicationScope.launch(start = CoroutineStart.LAZY) {
        authRepository.currentUser.map { it?.uid }.distinctUntilChanged().collectLatest { uid ->
            if (uid != null) {
                when (val result = catalogSyncer.sync()) {
                    is CatalogSyncResult.Error -> Log.w("Catalog", result.reason)
                    is CatalogSyncResult.Skipped -> Log.w("Catalog", result.reason)
                    else -> Unit
                }
            }
        }
    }
}

class ElearningApp : Application() {
    val container by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        NotificationChannels.create(this)
        container.applicationScope.launch {
            syncMaterialTopic(container.authRepository.currentUser.map { it?.uid }, MessagingTopics)
        }
        container.applicationScope.launch {
            container.authRepository.currentUser.map { it?.uid }.distinctUntilChanged().collectLatest { uid ->
                if (uid != null) container.quizResultSyncer.syncAll(uid)
            }
        }
        container.applicationScope.launch {
            observeCatalogSchedule(container.authRepository.currentUser.map { it?.uid }, container.catalogSyncScheduler)
        }
        container.applicationScope.launch {
            container.seedReady.await()
            try {
                container.materialDownloader.verifyDownloads()
                container.materialDownloader.cleanupOrphans()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.w("ElearningApp", "Błąd porządkowania pobranych materiałów", error)
            }
        }
    }
}
