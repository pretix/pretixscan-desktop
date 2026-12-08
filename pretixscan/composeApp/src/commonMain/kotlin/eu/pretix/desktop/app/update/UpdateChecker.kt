package eu.pretix.desktop.app.update

import eu.pretix.desktop.cache.DataStoreConfig
import eu.pretix.libpretixsync.api.HttpClientFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException

class UpdateChecker(
    private val config: DataStoreConfig,
    private val httpFactory: HttpClientFactory,
    private val currentVersion: String,
    private val now: () -> Long
) {

    suspend fun availableUpdate(): Result<String?> {
        val stored = config.getUpdateCheck()
        if (stored != null && !isDue(stored)) {
            return Result.success(stored.availableVersion)
        }
        return try {
            val latest = fetchAvailableUpdate()
            config.setUpdateCheck(UpdateCheck(now(), currentVersion, latest))
            Result.success(latest)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun isDue(stored: UpdateCheck): Boolean =
        stored.checkedVersion != currentVersion || now() - stored.checkedAt >= CHECK_INTERVAL_MS

    private suspend fun fetchAvailableUpdate(): String? = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(UPDATE_CHECK_URL)
            .post(JSONObject().put("version", currentVersion).toString().toRequestBody(JSON))
            .build()
        httpFactory.buildClient(false).newCall(request).execute().use { response ->
            if (response.code != 200) {
                throw IOException("Update check failed with HTTP ${response.code}")
            }
            val body = JSONObject(response.body?.string() ?: "")
            check(body.getString("status") == "ok") { "Update check returned status ${body.getString("status")}" }
            val version = body.getJSONObject("version")
            if (version.getBoolean("updatable")) version.getString("latest") else null
        }
    }

    private companion object {
        const val UPDATE_CHECK_URL = "https://pretix.eu/.update_check/pretixscan-desktop/"
        const val CHECK_INTERVAL_MS = 24 * 60 * 60 * 1000L
        val JSON = "application/json".toMediaType()
    }
}
