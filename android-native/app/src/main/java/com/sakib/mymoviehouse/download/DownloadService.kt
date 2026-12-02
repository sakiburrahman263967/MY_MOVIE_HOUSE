package com.sakib.mymoviehouse.download

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.sakib.mymoviehouse.MainActivity
import com.sakib.mymoviehouse.data.local.PrefsStore
import com.sakib.mymoviehouse.download.db.DownloadDatabase
import com.sakib.mymoviehouse.download.db.DownloadItemEntity
import com.sakib.mymoviehouse.download.db.DownloadStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.ConcurrentHashMap

class DownloadService : Service() {

    private val serviceScope = CoroutineScope(Dispatchers.IO + Job())
    private var wakeLock: PowerManager.WakeLock? = null
    private val activeDownloaders = ConcurrentHashMap<String, SegmentDownloader>()
    private var isQueueProcessing = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        acquireWakeLock()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        val downloadId = intent?.getStringExtra(EXTRA_DOWNLOAD_ID)
        val deleteFiles = intent?.getBooleanExtra(EXTRA_DELETE_FILES, false) ?: false

        when (action) {
            ACTION_PAUSE -> {
                downloadId?.let {
                    activeDownloaders[it]?.pause()
                    activeDownloaders.remove(it)
                    DownloadManager.clearProgress(it)
                }
            }
            ACTION_CANCEL -> {
                downloadId?.let {
                    activeDownloaders[it]?.cancel()
                    activeDownloaders.remove(it)
                    DownloadManager.clearProgress(it)
                }
            }
            ACTION_PAUSE_ALL -> {
                activeDownloaders.forEach { (id, downloader) ->
                    downloader.pause()
                    DownloadManager.clearProgress(id)
                }
                activeDownloaders.clear()
                serviceScope.launch {
                    val dao = DownloadDatabase.getInstance(applicationContext).downloadDao()
                    val active = dao.getActiveDownloads().firstOrNull() ?: emptyList()
                    active.forEach { dao.updateStatus(it.id, DownloadStatus.PAUSED) }
                    stopForeground(STOP_FOREGROUND_REMOVE)
                }
            }
            ACTION_RESUME_ALL -> {
                serviceScope.launch {
                    val dao = DownloadDatabase.getInstance(applicationContext).downloadDao()
                    val active = dao.getActiveDownloads().firstOrNull() ?: emptyList()
                    active.forEach {
                        if (it.status == DownloadStatus.PAUSED) {
                            dao.updateStatus(it.id, DownloadStatus.QUEUED)
                        }
                    }
                    startForegroundCompat(
                        NOTIFICATION_ID,
                        createProgressNotification("Resuming downloads...", 0, 0, 0)
                    )
                    triggerQueue()
                }
            }
            ACTION_RETRY_FAILED -> {
                serviceScope.launch {
                    val dao = DownloadDatabase.getInstance(applicationContext).downloadDao()
                    val all = dao.getAllDownloads().firstOrNull() ?: emptyList()
                    all.filter { it.status == DownloadStatus.FAILED }.forEach {
                        dao.updateStatus(it.id, DownloadStatus.QUEUED)
                    }
                    startForegroundCompat(
                        NOTIFICATION_ID,
                        createProgressNotification("Retrying failed downloads...", 0, 0, 0)
                    )
                    triggerQueue()
                }
            }
            ACTION_CLEAR_COMPLETED -> {
                serviceScope.launch {
                    val dao = DownloadDatabase.getInstance(applicationContext).downloadDao()
                    val completed = dao.getCompletedDownloads().firstOrNull() ?: emptyList()
                    completed.forEach { item ->
                        if (deleteFiles) {
                            runCatching { File(item.targetFilePath).delete() }
                            runCatching { File(item.partFilePath).delete() }
                        }
                        dao.deleteDownload(item.id)
                    }
                }
            }
            ACTION_START, ACTION_RESUME -> {
                startForegroundCompat(
                    NOTIFICATION_ID,
                    createProgressNotification("Starting download...", 0, 0, 0)
                )
                triggerQueue()
            }
        }
        return START_NOT_STICKY
    }

    private fun triggerQueue() {
        if (isQueueProcessing) return
        serviceScope.launch {
            processDownloadQueue()
        }
    }

    private suspend fun processDownloadQueue() {
        isQueueProcessing = true
        val database = DownloadDatabase.getInstance(applicationContext)
        val dao = database.downloadDao()

        try {
            while (true) {
                val nextItem = dao.getNextQueuedDownload() ?: break
                val downloader = SegmentDownloader(dao)
                activeDownloaders[nextItem.id] = downloader

                val connections = if (nextItem.connectionCount in 1..32) nextItem.connectionCount else PrefsStore.downloadConnections.value
                val success = downloader.download(
                    item = nextItem,
                    maxConnections = connections,
                    onProgress = { downloaded, total, speedBps ->
                        DownloadManager.updateProgress(nextItem.id, speedBps, connections)
                        val progressPct = if (total > 0) ((downloaded * 100) / total).toInt() else 0
                        updateProgressNotification(nextItem.title, progressPct, downloaded, speedBps)
                    }
                )

                DownloadManager.clearProgress(nextItem.id)
                activeDownloaders.remove(nextItem.id)
            }
        } finally {
            isQueueProcessing = false
            if (activeDownloaders.isEmpty()) {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
    }

    private fun updateProgressNotification(title: String, progressPct: Int, downloadedBytes: Long, speedBps: Long) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val speedMb = speedBps / (1024f * 1024f)
        val contentText = "$progressPct% • %.2f MB/s".format(speedMb)

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Downloading $title")
            .setContentText(contentText)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setProgress(100, progressPct, false)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()

        manager.notify(NOTIFICATION_ID, notification)
    }

    private fun createProgressNotification(title: String, progress: Int, downloaded: Long, speed: Long): Notification {
        val intent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText("Initializing download...")
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()
    }

    private fun startForegroundCompat(id: Int, notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(id, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(id, notification)
        }
    }

    /**
     * Android 15 (API 35) Timeout Callback for dataSync foreground services:
     * When the cumulative timeout is reached, pause active downloads, flush segment progress
     * to Room, post a "Tap to resume" notification, and cleanly stop foreground service.
     */
    override fun onTimeout(startId: Int, fgsType: Int) {
        super.onTimeout(startId, fgsType)
        activeDownloaders.forEach { (id, d) ->
            d.pause()
            DownloadManager.clearProgress(id)
        }

        val resumeIntent = Intent(this, DownloadService::class.java).apply {
            action = ACTION_RESUME
        }
        val resumePending = PendingIntent.getService(
            this,
            101,
            resumeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val timeoutNotification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Download Paused (System Budget)")
            .setContentText("Tap to resume download")
            .setSmallIcon(android.R.drawable.stat_sys_warning)
            .setContentIntent(resumePending)
            .setAutoCancel(true)
            .build()

        manager.notify(TIMEOUT_NOTIFICATION_ID, timeoutNotification)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf(startId)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Media Downloads",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Foreground segmented download progress and notifications"
            }
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    private fun acquireWakeLock() {
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
        wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "MyMovieHouse:DownloadWakeLock")?.apply {
            setReferenceCounted(false)
            acquire(6 * 60 * 60 * 1000L) // 6 hours safety max
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
    }

    companion object {
        const val CHANNEL_ID = "mmh_downloads_channel"
        const val NOTIFICATION_ID = 2001
        const val TIMEOUT_NOTIFICATION_ID = 2002

        const val ACTION_START = "com.sakib.mymoviehouse.download.START"
        const val ACTION_PAUSE = "com.sakib.mymoviehouse.download.PAUSE"
        const val ACTION_RESUME = "com.sakib.mymoviehouse.download.RESUME"
        const val ACTION_CANCEL = "com.sakib.mymoviehouse.download.CANCEL"
        const val ACTION_PAUSE_ALL = "com.sakib.mymoviehouse.download.PAUSE_ALL"
        const val ACTION_RESUME_ALL = "com.sakib.mymoviehouse.download.RESUME_ALL"
        const val ACTION_RETRY_FAILED = "com.sakib.mymoviehouse.download.RETRY_FAILED"
        const val ACTION_CLEAR_COMPLETED = "com.sakib.mymoviehouse.download.CLEAR_COMPLETED"

        const val EXTRA_DOWNLOAD_ID = "download_id"
        const val EXTRA_DELETE_FILES = "delete_files"

        fun startDownload(context: Context, downloadId: String) {
            sendAction(context, ACTION_START, downloadId)
        }

        fun pauseDownload(context: Context, downloadId: String) {
            sendAction(context, ACTION_PAUSE, downloadId)
        }

        fun resumeDownload(context: Context, downloadId: String) {
            sendAction(context, ACTION_RESUME, downloadId)
        }

        fun cancelDownload(context: Context, downloadId: String) {
            sendAction(context, ACTION_CANCEL, downloadId)
        }

        fun pauseAll(context: Context) {
            sendAction(context, ACTION_PAUSE_ALL)
        }

        fun resumeAll(context: Context) {
            sendAction(context, ACTION_RESUME_ALL)
        }

        fun retryFailed(context: Context) {
            sendAction(context, ACTION_RETRY_FAILED)
        }

        fun clearCompleted(context: Context, deleteFiles: Boolean) {
            val intent = Intent(context, DownloadService::class.java).apply {
                action = ACTION_CLEAR_COMPLETED
                putExtra(EXTRA_DELETE_FILES, deleteFiles)
            }
            context.startService(intent)
        }

        private fun sendAction(context: Context, action: String, downloadId: String? = null) {
            val intent = Intent(context, DownloadService::class.java).apply {
                this.action = action
                if (downloadId != null) putExtra(EXTRA_DOWNLOAD_ID, downloadId)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }
}
