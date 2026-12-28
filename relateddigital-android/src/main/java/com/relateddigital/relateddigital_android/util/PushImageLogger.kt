package com.relateddigital.relateddigital_android.util

import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.SharedPreferences
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.PowerManager
import android.util.Log
import com.relateddigital.relateddigital_android.api.ApiMethods
import com.relateddigital.relateddigital_android.api.GraylogApiClient
import org.json.JSONArray
import org.json.JSONObject
import java.io.FileNotFoundException
import java.io.IOException
import java.net.MalformedURLException
import java.net.UnknownServiceException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import java.util.concurrent.Executors
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLPeerUnverifiedException

/**
 * Reports push images that could not be shown on the device.
 *
 * Every failure is persisted before it is sent and removed only after Graylog accepts it,
 * so failures caused by a dead network are delivered on a later push or app start.
 *
 * Messages are single-line `key=value` pairs so they can be split with a Graylog extractor:
 * `[PUSH_IMAGE] category=NETWORK pushId=... reason="..." url=... error=java.net.SocketTimeoutException ...`
 */
object PushImageLogger {

    /** The image or its URL is the problem (invalid URL, 4xx, unsupported or corrupt file). */
    const val CONTENT = "CONTENT"
    /** The image host answered with an error (5xx, certificate). */
    const val SERVER = "SERVER"
    /** The device could not reach the image host (offline, timeout, DNS). */
    const val NETWORK = "NETWORK"
    /** The image was downloaded but the SDK or the device could not use it. */
    const val SDK_DEVICE = "SDK_DEVICE"
    const val UNKNOWN = "UNKNOWN"

    private const val LOG_TAG = "PushImageLogger"
    private const val PREFIX = "[PUSH_IMAGE]"
    private const val PREFS_NAME = "rd_push_image_logs"
    private const val PENDING_KEY = "pending"
    private const val MAX_PENDING = 50
    private const val MAX_PENDING_AGE_MS = 7L * 24 * 60 * 60 * 1000

    private val lock = Any()
    // A single thread keeps flushes ordered and keeps a log from being sent twice in parallel.
    private val executor = Executors.newSingleThreadExecutor()

    @JvmStatic
    fun report(
        context: Context, category: String, reason: String, url: String?,
        pushId: String?, details: Map<String, String> = emptyMap()
    ) {
        try {
            val appContext = context.applicationContext ?: context
            val logId = UUID.randomUUID().toString()

            val fields = LinkedHashMap<String, String>()
            fields["category"] = category
            fields["pushId"] = pushId ?: "nil"
            fields["reason"] = reason
            fields["url"] = url ?: "nil"
            fields.putAll(details)
            fields.putAll(deviceState(appContext))
            fields["occurredAt"] = isoNow()
            fields["logId"] = logId

            val message = PREFIX + fields.entries.joinToString(separator = "") { " " + format(it.key, it.value) }
            Log.e(LOG_TAG, message)

            val element = Throwable().stackTrace.firstOrNull { !it.className.startsWith(PushImageLogger::class.java.name) }
            val entry = JSONObject()
                .put("id", logId)
                .put("message", message)
                .put("place", element?.let { "${it.className}/${it.methodName}/${it.lineNumber}" } ?: "")
                .put("createdAt", System.currentTimeMillis())

            synchronized(lock) {
                val pending = loadPending(appContext)
                pending.put(entry)
                while (pending.length() > MAX_PENDING) {
                    pending.remove(0)
                }
                savePending(appContext, pending)
            }

            flushPending(appContext)
        } catch (e: Exception) {
            Log.e(LOG_TAG, "Push image failure could not be reported: ${e.message}")
        }
    }

    /**
     * Sends failures that could not be delivered before. Safe to call often:
     * it does nothing when there is nothing pending.
     */
    @JvmStatic
    fun flushPending(context: Context?) {
        val appContext = context?.applicationContext ?: context ?: return
        executor.execute {
            try {
                flush(appContext)
            } catch (e: Exception) {
                Log.e(LOG_TAG, "Pending push image logs could not be sent: ${e.message}")
            }
        }
    }

    private fun flush(context: Context) {
        val pending = synchronized(lock) { loadPending(context) }
        if (pending.length() == 0) return

        if (!LogUtils.shouldSendLog(context)) {
            synchronized(lock) { savePending(context, JSONArray()) }
            return
        }

        val apiService = GraylogApiClient.client?.create(ApiMethods::class.java) ?: return
        val now = System.currentTimeMillis()
        for (i in 0 until pending.length()) {
            val entry = pending.getJSONObject(i)
            val id = entry.getString("id")
            val createdAt = entry.optLong("createdAt", 0)
            val done = if (now - createdAt > MAX_PENDING_AGE_MS) {
                true
            } else {
                var message = entry.getString("message")
                val delaySec = (now - createdAt) / 1000
                if (delaySec > 60) {
                    message += " deliveredLateSec=$delaySec"
                }
                val model = LogUtils.buildGraylogModel(context, "e", message, entry.optString("place"))
                try {
                    apiService.sendLogToGraylog(model).execute().isSuccessful
                } catch (e: IOException) {
                    false
                }
            }
            if (done) {
                synchronized(lock) {
                    val current = loadPending(context)
                    val remaining = JSONArray()
                    for (j in 0 until current.length()) {
                        val item = current.getJSONObject(j)
                        if (item.optString("id") != id) {
                            remaining.put(item)
                        }
                    }
                    savePending(context, remaining)
                }
            }
        }
    }

    private fun loadPending(context: Context): JSONArray {
        return try {
            JSONArray(prefs(context).getString(PENDING_KEY, "[]"))
        } catch (e: Exception) {
            JSONArray()
        }
    }

    private fun savePending(context: Context, pending: JSONArray) {
        prefs(context).edit().putString(PENDING_KEY, pending.toString()).commit()
    }

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun format(key: String, value: String): String {
        if (value.isEmpty() || value.any { it.isWhitespace() || it == '"' }) {
            return "$key=\"${value.replace('"', '\'')}\""
        }
        return "$key=$value"
    }

    private fun isoNow(): String {
        val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        format.timeZone = TimeZone.getTimeZone("UTC")
        return format.format(Date())
    }

    /**
     * Network type and the power states that block background network access
     * (Doze, Data Saver, restricted standby bucket).
     */
    @Suppress("DEPRECATION")
    private fun deviceState(context: Context): Map<String, String> {
        val state = LinkedHashMap<String, String>()
        try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            if (cm != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val capabilities = cm.activeNetwork?.let { cm.getNetworkCapabilities(it) }
                if (capabilities != null) {
                    state["network"] = when {
                        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "wifi"
                        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "cellular"
                        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "ethernet"
                        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "vpn"
                        else -> "other"
                    }
                    state["networkValidated"] =
                        capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED).toString()
                    state["metered"] = cm.isActiveNetworkMetered.toString()
                } else {
                    state["network"] = "none"
                }
            } else if (cm != null) {
                val info = cm.activeNetworkInfo
                state["network"] = if (info?.isConnected == true) info.typeName.lowercase(Locale.US) else "none"
            } else {
                state["network"] = "unknown"
            }
            if (cm != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                state["dataSaver"] =
                    (cm.restrictBackgroundStatus == ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED).toString()
            }
        } catch (e: Exception) {
            state["network"] = "unknown"
        }
        try {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            if (pm != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    state["deviceIdle"] = pm.isDeviceIdleMode.toString()
                }
                state["powerSave"] = pm.isPowerSaveMode.toString()
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
                if (usm != null) {
                    state["standbyBucket"] = usm.appStandbyBucket.toString()
                }
            }
        } catch (ignored: Exception) {
        }
        return state
    }

    @JvmStatic
    fun categoryForHttpStatus(statusCode: Int): String = if (statusCode >= 500) SERVER else CONTENT

    @JvmStatic
    fun categoryFor(t: Throwable): String = when (t) {
        // UnknownServiceException: cleartext http blocked by the network security config.
        is MalformedURLException, is FileNotFoundException, is UnknownServiceException -> CONTENT
        is SSLHandshakeException, is SSLPeerUnverifiedException -> SERVER
        is OutOfMemoryError -> SDK_DEVICE
        is IOException -> NETWORK
        else -> UNKNOWN
    }

    @JvmStatic
    fun errorDetails(t: Throwable): Map<String, String> = linkedMapOf(
        "error" to t.javaClass.name,
        "errorDescription" to t.message.toString()
    )
}
