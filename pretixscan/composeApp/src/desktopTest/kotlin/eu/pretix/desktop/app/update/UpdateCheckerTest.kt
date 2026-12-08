package eu.pretix.desktop.app.update

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import eu.pretix.desktop.cache.DataStoreConfig
import eu.pretix.libpretixsync.api.HttpClientFactory
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import okio.Path.Companion.toPath
import org.json.JSONObject
import java.io.IOException
import java.nio.file.Path
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.createTempDirectory
import kotlin.io.path.deleteRecursively
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class UpdateCheckerTest {

    private lateinit var testTempDir: Path
    private lateinit var config: DataStoreConfig
    private val requests = mutableListOf<Request>()
    private var respond: (Request) -> Response = { okResponse(it, updatable = false) }
    private var clock = 1_000_000_000_000L

    private val httpFactory = HttpClientFactory {
        OkHttpClient.Builder()
            .addInterceptor { chain ->
                requests.add(chain.request())
                respond(chain.request())
            }
            .build()
    }

    @BeforeTest
    fun setup() {
        testTempDir = createTempDirectory("pretixscan-update-test-")
        config = DataStoreConfig(
            PreferenceDataStoreFactory.createWithPath(
                produceFile = { testTempDir.resolve("config.preferences_pb").toString().toPath() }
            )
        )
    }

    @OptIn(ExperimentalPathApi::class)
    @AfterTest
    fun teardown() {
        runCatching { testTempDir.deleteRecursively() }
    }

    private fun checker(version: String = "2.0.1") = UpdateChecker(config, httpFactory, version) { clock }

    private fun response(request: Request, code: Int, body: String) = Response.Builder()
        .request(request)
        .protocol(Protocol.HTTP_1_1)
        .code(code)
        .message("status")
        .body(body.toResponseBody("application/json".toMediaType()))
        .build()

    private fun okResponse(request: Request, updatable: Boolean, latest: String = "2.1.0") = response(
        request,
        200,
        """{"status": "ok", "version": {"latest": "$latest", "yours": "2.0.1", "updatable": $updatable}}"""
    )

    @Test
    fun test_request_posts_version_as_json_to_update_endpoint() = runTest {
        checker("2.0.1").availableUpdate()

        val request = requests.single()
        assertEquals("POST", request.method)
        assertEquals("https://pretix.eu/.update_check/pretixscan-desktop/", request.url.toString())
        val body = request.body!!
        assertTrue(body.contentType().toString().startsWith("application/json"))
        val buffer = Buffer().also { body.writeTo(it) }
        assertEquals("2.0.1", JSONObject(buffer.readUtf8()).getString("version"))
    }

    @Test
    fun test_updatable_response_returns_latest_version_and_persists_it() = runTest {
        respond = { okResponse(it, updatable = true, latest = "2.3.0") }

        assertEquals("2.3.0", checker().availableUpdate().getOrThrow())

        respond = { error("no request expected") }
        assertEquals("2.3.0", checker().availableUpdate().getOrThrow())
        assertEquals(1, requests.size)
    }

    @Test
    fun test_up_to_date_response_returns_null() = runTest {
        assertNull(checker().availableUpdate().getOrThrow())
    }

    @Test
    fun test_second_call_within_a_day_uses_stored_result() = runTest {
        respond = { okResponse(it, updatable = true) }
        checker().availableUpdate()

        clock += 24 * 60 * 60 * 1000L - 1
        assertEquals("2.1.0", checker().availableUpdate().getOrThrow())
        assertEquals(1, requests.size)
    }

    @Test
    fun test_call_a_day_later_checks_again() = runTest {
        respond = { okResponse(it, updatable = true) }
        checker().availableUpdate()

        clock += 24 * 60 * 60 * 1000L
        respond = { okResponse(it, updatable = false) }
        assertNull(checker().availableUpdate().getOrThrow())
        assertEquals(2, requests.size)
    }

    @Test
    fun test_changed_app_version_checks_again_and_clears_stored_update() = runTest {
        respond = { okResponse(it, updatable = true) }
        checker("2.0.1").availableUpdate()

        respond = { okResponse(it, updatable = false) }
        assertNull(checker("2.1.0").availableUpdate().getOrThrow())
        assertEquals(2, requests.size)

        assertNull(checker("2.1.0").availableUpdate().getOrThrow())
        assertEquals(2, requests.size)
    }

    private fun assertFailureKeepsState(failure: (Request) -> Response) = runTest {
        respond = { okResponse(it, updatable = true) }
        checker().availableUpdate()
        clock += 24 * 60 * 60 * 1000L

        respond = failure
        assertTrue(checker().availableUpdate().isFailure)
        assertEquals(2, requests.size)

        clock -= 24 * 60 * 60 * 1000L
        assertEquals("2.1.0", checker().availableUpdate().getOrThrow())
        assertEquals(2, requests.size)

        clock += 24 * 60 * 60 * 1000L
        respond = { okResponse(it, updatable = false) }
        assertNull(checker().availableUpdate().getOrThrow())
        assertEquals(3, requests.size)
    }

    @Test
    fun test_server_error_fails_and_keeps_state() =
        assertFailureKeepsState { response(it, 500, "oops") }

    @Test
    fun test_non_ok_status_fails_and_keeps_state() =
        assertFailureKeepsState { response(it, 200, """{"status": "error"}""") }

    @Test
    fun test_malformed_body_fails_and_keeps_state() =
        assertFailureKeepsState { response(it, 200, "not json") }

    @Test
    fun test_network_error_fails_and_keeps_state() =
        assertFailureKeepsState { throw IOException("offline") }

    @Test
    fun test_failure_without_stored_check_retries_next_time() = runTest {
        respond = { throw IOException("offline") }
        assertTrue(checker().availableUpdate().isFailure)

        respond = { okResponse(it, updatable = true) }
        assertEquals("2.1.0", checker().availableUpdate().getOrThrow())
        assertEquals(2, requests.size)
    }
}
