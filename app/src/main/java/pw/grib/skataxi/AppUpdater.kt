package pw.grib.skataxi

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.IntentFilter
import android.database.Cursor
import android.os.Environment
import kotlinx.coroutines.delay


data class AppUpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val changelog: String,
    val apkDownloadUrl: String,
    val hasUpdate: Boolean
)

object AppUpdater {
    private const val GITHUB_OWNER = "Xaakkeep"
    private const val GITHUB_REPO = "skataxi-mobile" // <-- укажи точное имя приватного Android-репозитория

    fun getCurrentVersionName(context: Context): String {
        return try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "0.4"
        } catch (_: Exception) {
            "0.1.0"
        }
    }

    fun getCurrentVersionCode(context: Context): Int {
        return try {
            val pInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pInfo.longVersionCode.toInt()
            } else {
                @Suppress("DEPRECATION")
                pInfo.versionCode
            }
        } catch (_: Exception) {
            10000
        }
    }

    private fun parseVersionToCode(verName: String): Int {
        val clean = verName.removePrefix("v").removePrefix("V").trim()
        val parts = clean.split(".").map { it.toIntOrNull() ?: 0 }
        val major = parts.getOrElse(0) { 0 }
        val minor = parts.getOrElse(1) { 0 }
        val patch = parts.getOrElse(2) { 0 }
        return major * 10000 + minor * 100 + patch
    }

    suspend fun checkUpdate(context: Context): Result<AppUpdateInfo> =
        withContext(Dispatchers.IO) {
            try {
                val url = URL("https://api.github.com/repos/${GITHUB_OWNER}/${GITHUB_REPO}/releases/latest")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "SKATaxi-Mobile-Updater")

                    connectTimeout = 5000
                    readTimeout = 8000
                }

                if (conn.responseCode != 200) {
                    return@withContext Result.failure(Exception("GitHub API код ${conn.responseCode}"))
                }

                val text = conn.inputStream.bufferedReader(Charsets.UTF_8).readText()
                val json = JSONObject(text)

                val tagName = json.optString("tag_name", "0.1.0")
                    .removePrefix("v").removePrefix("V")
                val body = json.optString("body", "Доступна новая версия приложения.")
                val assets = json.optJSONArray("assets")

                var apkAssetUrl = ""
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.getJSONObject(i)
                        val name = asset.optString("name", "")
                        if (name.endsWith(".apk", ignoreCase = true)) {
                            apkAssetUrl = asset.optString("browser_download_url", "")
                                .ifBlank { asset.optString("url", "") }
                            break
                        }
                    }
                }

                if (apkAssetUrl.isEmpty()) {
                    return@withContext Result.failure(Exception("В релизе не прикреплён .apk файл"))
                }

                val remoteCode = parseVersionToCode(tagName)
                val localCode = getCurrentVersionCode(context)

                Result.success(
                    AppUpdateInfo(
                        versionCode = remoteCode,
                        versionName = tagName,
                        changelog = body,
                        apkDownloadUrl = apkAssetUrl,
                        hasUpdate = remoteCode > localCode
                    )
                )
            } catch (e: Exception) {
                Result.failure(Exception("Ошибка проверки: ${e.message}"))
            }
        }

    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    suspend fun downloadAndInstallApk(
        context: Context,
        apkDownloadUrl: String,
        versionName: String = "update",
        onProgress: (Int) -> Unit
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
                withContext(Dispatchers.Main) {
                    val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                        data = Uri.parse("package:${context.packageName}")
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                }
                return@withContext Result.failure(
                    Exception("Разрешите установку из этого источника и нажмите Обновить снова")
                )
            }

            val appCtx = context.applicationContext
            val fileName = "skataxi_${versionName}.apk"
            val destFile = File(appCtx.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), fileName)
            if (destFile.exists()) destFile.delete()

            val dm = appCtx.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val request = DownloadManager.Request(Uri.parse(apkDownloadUrl))
                .setTitle("Обновление SKA Taxi v$versionName")
                .setDescription("Загрузка новой версии...")
                .setMimeType("application/vnd.android.package-archive")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
                .setDestinationInExternalFilesDir(appCtx, Environment.DIRECTORY_DOWNLOADS, fileName)
                .setAllowedOverMetered(true)
                .setAllowedOverRoaming(true)

            val downloadId = dm.enqueue(request)

            // Системный ресивер сработает сам, даже если экран выключен
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(ctx: Context?, intent: Intent?) {
                    val id = intent?.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L) ?: -1L
                    if (id == downloadId) {
                        runCatching { appCtx.unregisterReceiver(this) }
                        val uri = dm.getUriForDownloadedFile(downloadId)
                        if (uri != null) {
                            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                                setDataAndType(uri, "application/vnd.android.package-archive")
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            appCtx.startActivity(installIntent)
                        }
                    }
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                appCtx.registerReceiver(
                    receiver,
                    IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE),
                    Context.RECEIVER_EXPORTED
                )
            } else {
                appCtx.registerReceiver(
                    receiver,
                    IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE)
                )
            }

            // Опрос прогресса для UI, пока экран включён
            var finished = false
            while (!finished) {
                val query = DownloadManager.Query().setFilterById(downloadId)
                val cursor: Cursor? = dm.query(query)
                if (cursor != null && cursor.moveToFirst()) {
                    val statusIdx = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS)
                    val downloadedIdx = cursor.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
                    val totalIdx = cursor.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)

                    val status = if (statusIdx >= 0) cursor.getInt(statusIdx) else DownloadManager.STATUS_FAILED
                    val downloaded = if (downloadedIdx >= 0) cursor.getLong(downloadedIdx) else 0L
                    val total = if (totalIdx >= 0) cursor.getLong(totalIdx) else -1L
                    cursor.close()

                    if (total > 0) {
                        onProgress(((downloaded * 100) / total).toInt().coerceIn(0, 100))
                    }

                    when (status) {
                        DownloadManager.STATUS_SUCCESSFUL -> {
                            onProgress(100)
                            finished = true
                        }
                        DownloadManager.STATUS_FAILED -> {
                            runCatching { appCtx.unregisterReceiver(receiver) }
                            return@withContext Result.failure(Exception("Ошибка загрузки файла"))
                        }
                    }
                } else {
                    cursor?.close()
                    finished = true
                }
                if (!finished) delay(400)
            }

            Result.success("Запуск установки...")
        } catch (e: Exception) {
            Result.failure(Exception("Ошибка установки APK: ${e.message}"))
        }
    }

}
