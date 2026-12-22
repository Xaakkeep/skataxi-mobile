package pw.grib.skataxi

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit

class ApiClient {
    companion object {
        const val BASE_URL = "https://skataxi.skandinavia.ru"
        const val WS_URL = "wss://skataxi.skandinavia.ru/ws"
    }

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val mediaJson = "application/json; charset=utf-8".toMediaType()

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .pingInterval(25, TimeUnit.SECONDS) // держит WebSocket живым
        .build()

    private var webSocket: WebSocket? = null

    fun connectWebSocket(
        onStatusChanged: (Boolean) -> Unit,
        onMessageReceived: (String) -> Unit
    ) {
        webSocket?.cancel()
        val req = Request.Builder().url(WS_URL).build()
        webSocket = client.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                onStatusChanged(true)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                onMessageReceived(text)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                onStatusChanged(false)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                onStatusChanged(false)
            }
        })
    }

    fun disconnectWebSocket() {
        webSocket?.cancel()
        webSocket = null
    }

    suspend fun getSchedule(date: String): Result<ScheduleResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("$BASE_URL/api/schedule?date=$date")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val body = resp.body?.string() ?: error("Empty body")
                json.decodeFromString<ScheduleResponse>(body)
            }
        }
    }

    suspend fun verifyPin(pin: String): Result<AuthSession> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("$BASE_URL/api/auth/verify-pin")
                .post("{}".toRequestBody(mediaJson))
                .header("X-Admin-Pin", pin)
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val body = resp.body?.string() ?: error("Empty body")
                json.decodeFromString<AuthSession>(body)
            }
        }
    }

    suspend fun employeeAuth(fullName: String, pinCode: String): Result<EmployeeAuthResp> =
        withContext(Dispatchers.IO) {
            runCatching {
                val payload = json.encodeToString(EmployeeAuthReq(fullName, pinCode))
                val req = Request.Builder()
                    .url("$BASE_URL/api/employee/auth")
                    .post(payload.toRequestBody(mediaJson))
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (resp.code == 401) error("WRONG_PIN")
                    if (!resp.isSuccessful) error("HTTP ${resp.code}")
                    val body = resp.body?.string() ?: error("Empty body")
                    json.decodeFromString<EmployeeAuthResp>(body)
                }
            }
        }

    suspend fun createBooking(bodyObj: CreateBookingReq, adminPin: String): Int =
        withContext(Dispatchers.IO) {
            val payload = json.encodeToString(bodyObj)
            val req = Request.Builder()
                .url("$BASE_URL/api/bookings")
                .post(payload.toRequestBody(mediaJson))
                .apply { if (adminPin.isNotBlank()) header("X-Admin-Pin", adminPin) }
                .build()
            client.newCall(req).execute().use { it.code }
        }

    suspend fun updateBooking(id: Int, bodyObj: UpdateBookingReq, adminPin: String): Int =
        withContext(Dispatchers.IO) {
            val payload = json.encodeToString(bodyObj)
            val req = Request.Builder()
                .url("$BASE_URL/api/bookings/$id")
                .patch(payload.toRequestBody(mediaJson))
                .apply { if (adminPin.isNotBlank()) header("X-Admin-Pin", adminPin) }
                .build()
            client.newCall(req).execute().use { it.code }
        }

    suspend fun deleteBooking(id: Int, bodyObj: DeleteBookingReq, adminPin: String): Int =
        withContext(Dispatchers.IO) {
            val payload = json.encodeToString(bodyObj)
            val req = Request.Builder()
                .url("$BASE_URL/api/bookings/$id")
                .delete(payload.toRequestBody(mediaJson))
                .apply { if (adminPin.isNotBlank()) header("X-Admin-Pin", adminPin) }
                .build()
            client.newCall(req).execute().use { it.code }
        }

    suspend fun assignVehicle(bodyObj: AssignVehicleReq, adminPin: String): Int =
        withContext(Dispatchers.IO) {
            val payload = json.encodeToString(bodyObj)
            val req = Request.Builder()
                .url("$BASE_URL/api/admin/vehicles")
                .post(payload.toRequestBody(mediaJson))
                .apply { if (adminPin.isNotBlank()) header("X-Admin-Pin", adminPin) }
                .build()
            client.newCall(req).execute().use { it.code }
        }

    suspend fun updateVehicleDetails(id: Int, bodyObj: UpdateVehicleDetailsReq, adminPin: String): Int =
        withContext(Dispatchers.IO) {
            val payload = json.encodeToString(bodyObj)
            val req = Request.Builder()
                .url("$BASE_URL/api/admin/vehicles/$id/details")
                .patch(payload.toRequestBody(mediaJson))
                .apply { if (adminPin.isNotBlank()) header("X-Admin-Pin", adminPin) }
                .build()
            client.newCall(req).execute().use { it.code }
        }

    suspend fun markArrived(vehicleId: Int, parkingNote: String, adminPin: String): Int =
        withContext(Dispatchers.IO) {
            val payload = json.encodeToString(UpdateVehicleStatusReq("arrived", parkingNote))
            val req = Request.Builder()
                .url("$BASE_URL/api/admin/vehicles/$vehicleId")
                .patch(payload.toRequestBody(mediaJson))
                .header("X-Admin-Pin", adminPin)
                .build()
            client.newCall(req).execute().use { it.code }
        }

    suspend fun markDeparted(vehicleId: Int, adminPin: String): Int =
        withContext(Dispatchers.IO) {
            val payload = json.encodeToString(UpdateVehicleStatusReq("departed", null))
            val req = Request.Builder()
                .url("$BASE_URL/api/admin/vehicles/$vehicleId")
                .patch(payload.toRequestBody(mediaJson))
                .header("X-Admin-Pin", adminPin)
                .build()
            client.newCall(req).execute().use { it.code }
        }

    suspend fun removeVehicle(vehicleId: Int, adminPin: String): Int =
        withContext(Dispatchers.IO) {
            val req = Request.Builder()
                .url("$BASE_URL/api/admin/vehicles/$vehicleId")
                .delete()
                .header("X-Admin-Pin", adminPin)
                .build()
            client.newCall(req).execute().use { it.code }
        }

    suspend fun toggleYandexSms(bookingId: Int, adminPin: String): Int =
        withContext(Dispatchers.IO) {
            val req = Request.Builder()
                .url("$BASE_URL/api/admin/bookings/$bookingId/yandex-sms")
                .post("{}".toRequestBody(mediaJson))
                .header("X-Admin-Pin", adminPin)
                .build()
            client.newCall(req).execute().use { it.code }
        }

    suspend fun requestYagoCar(bodyObj: CreateYagoReq, adminPin: String): Int =
        withContext(Dispatchers.IO) {
            val payload = json.encodeToString(bodyObj)
            val req = Request.Builder()
                .url("$BASE_URL/api/driver/yago-request")
                .post(payload.toRequestBody(mediaJson))
                .header("X-Admin-Pin", adminPin)
                .build()
            client.newCall(req).execute().use { it.code }
        }

    suspend fun resolveYagoRequest(id: Int, adminPin: String): Int =
        withContext(Dispatchers.IO) {
            val req = Request.Builder()
                .url("$BASE_URL/api/driver/yago-request/$id/resolve")
                .post("{}".toRequestBody(mediaJson))
                .header("X-Admin-Pin", adminPin)
                .build()
            client.newCall(req).execute().use { it.code }
        }

    suspend fun reportNoShow(bookingId: Int, adminPin: String): Int =
        withContext(Dispatchers.IO) {
            val payload = json.encodeToString(NoShowReq(bookingId))
            val req = Request.Builder()
                .url("$BASE_URL/api/driver/no-show")
                .post(payload.toRequestBody(mediaJson))
                .header("X-Admin-Pin", adminPin)
                .build()
            client.newCall(req).execute().use { it.code }
        }

    suspend fun registerFcmToken(fcmToken: String, deviceToken: String, employeeId: Int?) =
        withContext(Dispatchers.IO) {
            runCatching {
                val empJson = employeeId?.toString() ?: "null"
                val payload = """{"fcm_token":"$fcmToken","device_token":"$deviceToken","employee_id":$empJson}"""
                val req = Request.Builder()
                    .url("$BASE_URL/api/fcm/register")
                    .post(payload.toRequestBody(mediaJson))
                    .build()
                client.newCall(req).execute().close()
            }
        }

    suspend fun getLogs(adminPin: String, query: String = ""): Result<LogsResponse> =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = if (query.isBlank()) "$BASE_URL/api/admin/logs"
                else "$BASE_URL/api/admin/logs?driver_name=$query"
                val req = Request.Builder()
                    .url(url)
                    .get()
                    .header("X-Admin-Pin", adminPin)
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("HTTP ${resp.code}")
                    json.decodeFromString<LogsResponse>(resp.body?.string() ?: error("Empty"))
                }
            }
        }

    suspend fun getEmployees(adminPin: String): Result<List<EmployeeDto>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url("$BASE_URL/api/superadmin/employees")
                    .get()
                    .header("X-Admin-Pin", adminPin)
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("HTTP ${resp.code}")
                    json.decodeFromString<List<EmployeeDto>>(resp.body?.string() ?: error("Empty"))
                }
            }
        }

    suspend fun createEmployee(fullName: String, pinCode: String, adminPin: String): Int =
        withContext(Dispatchers.IO) {
            val payload = json.encodeToString(EmployeeAuthReq(fullName, pinCode))
            val req = Request.Builder()
                .url("$BASE_URL/api/superadmin/employees")
                .post(payload.toRequestBody(mediaJson))
                .header("X-Admin-Pin", adminPin)
                .build()
            client.newCall(req).execute().use { it.code }
        }

    suspend fun deleteEmployee(id: Int, adminPin: String): Int =
        withContext(Dispatchers.IO) {
            val req = Request.Builder()
                .url("$BASE_URL/api/superadmin/employees/$id")
                .delete()
                .header("X-Admin-Pin", adminPin)
                .build()
            client.newCall(req).execute().use { it.code }
        }

    suspend fun getStaff(adminPin: String): Result<List<StaffFullDto>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url("$BASE_URL/api/superadmin/staff")
                    .get()
                    .header("X-Admin-Pin", adminPin)
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("HTTP ${resp.code}")
                    json.decodeFromString<List<StaffFullDto>>(resp.body?.string() ?: error("Empty"))
                }
            }
        }

    suspend fun createStaff(bodyObj: CreateStaffReq, adminPin: String): Int =
        withContext(Dispatchers.IO) {
            val payload = json.encodeToString(bodyObj)
            val req = Request.Builder()
                .url("$BASE_URL/api/superadmin/staff")
                .post(payload.toRequestBody(mediaJson))
                .header("X-Admin-Pin", adminPin)
                .build()
            client.newCall(req).execute().use { it.code }
        }

    suspend fun deleteStaff(id: Int, adminPin: String): Int =
        withContext(Dispatchers.IO) {
            val req = Request.Builder()
                .url("$BASE_URL/api/superadmin/staff/$id")
                .delete()
                .header("X-Admin-Pin", adminPin)
                .build()
            client.newCall(req).execute().use { it.code }
        }

    suspend fun createCustomSlot(bodyObj: CreateCustomSlotReq, adminPin: String): Int =
        withContext(Dispatchers.IO) {
            val payload = json.encodeToString(bodyObj)
            val req = Request.Builder()
                .url("$BASE_URL/api/admin/slots")
                .post(payload.toRequestBody(mediaJson))
                .header("X-Admin-Pin", adminPin)
                .build()
            client.newCall(req).execute().use { it.code }
        }

    suspend fun deleteCustomSlot(slotId: Int, adminPin: String): Int =
        withContext(Dispatchers.IO) {
            val req = Request.Builder()
                .url("$BASE_URL/api/admin/slots/$slotId")
                .delete()
                .header("X-Admin-Pin", adminPin)
                .build()
            client.newCall(req).execute().use { it.code }
        }


}
