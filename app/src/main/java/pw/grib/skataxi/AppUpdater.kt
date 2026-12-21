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
    private val GITHUB_TOKEN = BuildConfig.GITHUB_TOKEN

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
                    if (GITHUB_TOKEN.isNotBlank()) {
                        setRequestProperty("Authorization", "Bearer $GITHUB_TOKEN")
                    }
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
                            apkAssetUrl = asset.optString("url", "")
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

    suspend fun downloadAndInstallApk(
        context: Context,
        apkAssetUrl: String,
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

            val url = URL(apkAssetUrl)
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                setRequestProperty("Accept", "application/octet-stream")
                if (GITHUB_TOKEN.isNotBlank()) {
                    setRequestProperty("Authorization", "Bearer $GITHUB_TOKEN")
                }
                instanceFollowRedirects = true
                connectTimeout = 8000
                readTimeout = 30000
            }

            if (conn.responseCode != 200) {
                return@withContext Result.failure(Exception("Ошибка скачивания APK (код ${conn.responseCode})"))
            }

            val totalBytes = conn.contentLength
            val apkFile = File(context.cacheDir, "github_update.apk")
            conn.inputStream.use { input ->
                apkFile.outputStream().use { output ->
                    val buf = ByteArray(8192)
                    var downloaded = 0L
                    var read: Int
                    while (input.read(buf).also { read = it } != -1) {
                        output.write(buf, 0, read)
                        downloaded += read
                        if (totalBytes > 0) {
                            onProgress(((downloaded * 100) / totalBytes).toInt())
                        }
                    }
                }
            }

            val apkUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )

            withContext(Dispatchers.Main) {
                val installIntent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(apkUri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(installIntent)
            }

            Result.success("Запуск установки...")
        } catch (e: Exception) {
            Result.failure(Exception("Ошибка установки APK: ${e.message}"))
        }
    }
}
