package pw.grib.skataxi

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

data class TaxiUiState(
    val selectedDate: String = LocalDate.now().toString(),
    val mobileTab: String = "morning", // "morning" | "evening"
    val isLoading: Boolean = false,
    val wsOnline: Boolean = false,
    val errorMessage: String? = null,
    val toastMessage: String? = null,
    val schedule: ScheduleResponse? = null,
    val prefs: UserPrefs = UserPrefs("", null, "", "", "", "system"),
    val session: AuthSession? = null,
    val showNameDialog: Boolean = false,
    val showPinDialog: Boolean = false,
    val showRulesDialog: Boolean = false,

    val updateInfo: AppUpdateInfo? = null,
    val showUpdateDialog: Boolean = false,
    val downloadProgress: Int? = null,

    val activeAdminSheet: String? = null, // "logs" | "employees" | "staff" | "quick_book"
    val logsData: LogsResponse? = null,
    val employeesList: List<EmployeeDto> = emptyList(),
    val staffList: List<StaffFullDto> = emptyList()


)

class TaxiViewModel(app: Application) : AndroidViewModel(app) {
    private val prefsStore = PrefsStore(app)
    private val notifier = NotificationHelper(app)
    private val api = ApiClient()

    var uiState by mutableStateOf(TaxiUiState())
        private set

    // Запоминаем уже увиденные машины и их статусы, чтобы не дублировать пуш-уведомления
    private val knownVehicleStates = mutableMapOf<Int, String>()
    private var initialLoadDone = false

    init {
        viewModelScope.launch {
            val token = prefsStore.ensureDeviceToken()
            val saved = prefsStore.prefsFlow.first().copy(deviceToken = token)
            uiState = uiState.copy(
                prefs = saved,
                showNameDialog = saved.userName.isBlank() || saved.employeePin.isBlank()
            )
            if (saved.adminPin.isNotBlank()) {
                api.verifyPin(saved.adminPin).onSuccess { sess ->
                    uiState = uiState.copy(session = sess)
                }.onFailure {
                    prefsStore.saveAdminPin("")
                    uiState = uiState.copy(prefs = uiState.prefs.copy(adminPin = ""))
                }
            }
            loadSchedule()
            com.google.firebase.messaging.FirebaseMessaging.getInstance().token.addOnSuccessListener { fcmToken ->
                viewModelScope.launch {
                    api.registerFcmToken(fcmToken, uiState.prefs.deviceToken, uiState.prefs.employeeId)
                }
            }

            AppUpdater.checkUpdate(app).onSuccess { info ->
                if (info.hasUpdate) {
                    uiState = uiState.copy(updateInfo = info)
                }
            }
            startWebSocket()
        }
    }

    private fun startWebSocket() {
        api.connectWebSocket(
            onStatusChanged = { online ->
                uiState = uiState.copy(wsOnline = online)
                if (!online) {
                    viewModelScope.launch {
                        delay(3000)
                        startWebSocket()
                    }
                }
            },
            onMessageReceived = {
                viewModelScope.launch { loadSchedule(silent = true) }
            }
        )
    }

    override fun onCleared() {
        api.disconnectWebSocket()
        super.onCleared()
    }

    fun selectDate(isoDate: String) {
        uiState = uiState.copy(selectedDate = isoDate)
        viewModelScope.launch { loadSchedule() }
    }

    fun selectTab(tab: String) {
        uiState = uiState.copy(mobileTab = tab)
    }

    fun clearToast() {
        uiState = uiState.copy(toastMessage = null)
    }

    fun openNameDialog() { uiState = uiState.copy(showNameDialog = true) }
    fun closeNameDialog() { uiState = uiState.copy(showNameDialog = false) }
    fun openPinDialog() { uiState = uiState.copy(showPinDialog = true) }
    fun closePinDialog() { uiState = uiState.copy(showPinDialog = false) }
    fun openRulesDialog() { uiState = uiState.copy(showRulesDialog = true) }
    fun closeRulesDialog() { uiState = uiState.copy(showRulesDialog = false) }

    fun toggleTheme() {
        val next = if (uiState.prefs.themeMode == "light") "dark" else "light"
        viewModelScope.launch {
            prefsStore.saveTheme(next)
            uiState = uiState.copy(prefs = uiState.prefs.copy(themeMode = next))
        }
    }

    suspend fun loadSchedule(silent: Boolean = false) {
        if (!silent) uiState = uiState.copy(isLoading = true, errorMessage = null)
        api.getSchedule(uiState.selectedDate).onSuccess { resp ->

            uiState = uiState.copy(
                isLoading = false,
                schedule = resp,
                errorMessage = null
            )
        }.onFailure { err ->
            uiState = uiState.copy(
                isLoading = false,
                errorMessage = "Ошибка загрузки: ${err.message}"
            )
        }
    }

    fun getLockReason(shiftGroup: String): String? {
        val nowDate = LocalDate.now()
        val selDate = runCatching { LocalDate.parse(uiState.selectedDate) }.getOrNull() ?: return null
        val nowTime = LocalTime.now()

        if (selDate.isBefore(nowDate)) return "🔒 Рейс прошёл"
        if (selDate == nowDate) {
            if (shiftGroup.startsWith("evening_") && !nowTime.isBefore(LocalTime.of(17, 0))) {
                return "🔒 Закрыто с 17:00"
            }
            if (shiftGroup.startsWith("morning_")) {
                return "🔒 Закрыто с 21:00 накануне"
            }
            if (shiftGroup.startsWith("custom_")) return "🔒 Запись через ресепшен"

        }
        if (selDate == nowDate.plusDays(1) && shiftGroup.startsWith("morning_") && !nowTime.isBefore(LocalTime.of(21, 0))) {
            return "🔒 Закрыто с 21:00"
        }
        return null
    }

    fun saveEmployeeProfile(fullName: String, pin: String) {
        viewModelScope.launch {
            api.employeeAuth(fullName.trim(), pin.trim()).onSuccess { resp ->
                prefsStore.saveEmployee(resp.id, resp.fullName, resp.pinCode)
                uiState = uiState.copy(
                    prefs = uiState.prefs.copy(
                        employeeId = resp.id,
                        userName = resp.fullName,
                        employeePin = resp.pinCode
                    ),
                    showNameDialog = false,
                    toastMessage = "Профиль сохранён: ${resp.fullName}"
                )
                loadSchedule(silent = true)
                com.google.firebase.messaging.FirebaseMessaging.getInstance().token.addOnSuccessListener { fcmToken ->
                    viewModelScope.launch {
                        api.registerFcmToken(fcmToken, uiState.prefs.deviceToken, uiState.prefs.employeeId)
                    }
                }

            }.onFailure { err ->
                val msg = if (err.message == "WRONG_PIN") {
                    "Эта фамилия уже занята другим PIN-кодом"
                } else {
                    "Ошибка входа: ${err.message}"
                }
                uiState = uiState.copy(toastMessage = msg)
            }
        }
    }

    fun loginStaff(pin: String) {
        viewModelScope.launch {
            api.verifyPin(pin.trim()).onSuccess { sess ->
                prefsStore.saveAdminPin(pin.trim())
                uiState = uiState.copy(
                    prefs = uiState.prefs.copy(adminPin = pin.trim()),
                    session = sess,
                    showPinDialog = false,
                    toastMessage = "Вход выполнен: ${sess.name}"
                )
                loadSchedule(silent = true)
            }.onFailure {
                uiState = uiState.copy(toastMessage = "Неверный PIN-код")
            }
        }
    }

    fun logoutStaff() {
        viewModelScope.launch {
            prefsStore.saveAdminPin("")
            uiState = uiState.copy(
                prefs = uiState.prefs.copy(adminPin = ""),
                session = null,
                toastMessage = "Вышли из режима персонала"
            )
            loadSchedule(silent = true)
        }
    }

    fun bookSlot(slotId: Int, customName: String? = null) {
        val isRecOrAdmin = uiState.session?.role in listOf("reception", "superadmin")
        val nameToUse = (customName ?: uiState.prefs.userName).trim()
        if (nameToUse.isBlank()) {
            openNameDialog()
            return
        }
        viewModelScope.launch {
            val code = api.createBooking(
                CreateBookingReq(
                    slotId = slotId,
                    displayText = nameToUse,
                    deviceToken = uiState.prefs.deviceToken,
                    employeeId = uiState.prefs.employeeId,
                    employeePin = uiState.prefs.employeePin.ifBlank { null }
                ),
                adminPin = if (isRecOrAdmin) uiState.prefs.adminPin else ""
            )
            when (code) {
                201 -> uiState = uiState.copy(toastMessage = "Вы записаны!")
                423 -> uiState = uiState.copy(toastMessage = "Запись на этот рейс уже закрыта (17:00 / 21:00)")
                409 -> uiState = uiState.copy(toastMessage = "Вы уже записаны на другой рейс в это время")
                else -> uiState = uiState.copy(toastMessage = "Ошибка записи: HTTP $code")
            }
            loadSchedule(silent = true)
        }
    }

    fun editBooking(id: Int, newText: String) {
        if (newText.isBlank()) return
        viewModelScope.launch {
            val code = api.updateBooking(
                id,
                UpdateBookingReq(
                    displayText = newText.trim(),
                    deviceToken = uiState.prefs.deviceToken,
                    employeeId = uiState.prefs.employeeId,
                    employeePin = uiState.prefs.employeePin.ifBlank { null }
                ),
                adminPin = uiState.prefs.adminPin
            )
            if (code == 423) uiState = uiState.copy(toastMessage = "Правка закрыта после дедлайна")
            loadSchedule(silent = true)
        }
    }

    fun deleteBooking(id: Int, noPenalty: Boolean = false) {
        viewModelScope.launch {
            val code = api.deleteBooking(
                id,
                DeleteBookingReq(
                    deviceToken = uiState.prefs.deviceToken,
                    employeeId = uiState.prefs.employeeId,
                    employeePin = uiState.prefs.employeePin.ifBlank { null },
                    noPenalty = noPenalty
                ),
                adminPin = uiState.prefs.adminPin
            )
            if (code == 423) uiState = uiState.copy(toastMessage = "Отмена закрыта после дедлайна")
            loadSchedule(silent = true)
        }
    }

    fun assignVehicle(slotId: Int, driverId: Int?, customDetails: String = "") {
        viewModelScope.launch {
            api.assignVehicle(
                AssignVehicleReq(
                    slotId = slotId,
                    driverId = driverId,
                    customDetails = customDetails,
                    employeeId = uiState.prefs.employeeId,
                    employeePin = uiState.prefs.employeePin.ifBlank { null },
                    deviceToken = uiState.prefs.deviceToken
                ),
                adminPin = uiState.prefs.adminPin
            )
            loadSchedule(silent = true)
        }
    }

    fun assignBothSlots(slots: List<SlotDto>, driverId: Int?, customDetails: String = "") {
        viewModelScope.launch {
            for (s in slots) {
                api.assignVehicle(
                    AssignVehicleReq(
                        slotId = s.id,
                        driverId = driverId,
                        customDetails = customDetails
                    ),
                    adminPin = uiState.prefs.adminPin
                )
            }
            loadSchedule(silent = true)
        }
    }

    fun updateVehicleDetails(vehicleId: Int, details: String) {
        viewModelScope.launch {
            api.updateVehicleDetails(
                vehicleId,
                UpdateVehicleDetailsReq(
                    details = details.trim(),
                    employeeId = uiState.prefs.employeeId,
                    employeePin = uiState.prefs.employeePin.ifBlank { null },
                    deviceToken = uiState.prefs.deviceToken
                ),
                adminPin = uiState.prefs.adminPin
            )
            loadSchedule(silent = true)
        }
    }

    fun markArrived(vehicleId: Int, note: String) {
        viewModelScope.launch {
            api.markArrived(vehicleId, note.trim(), uiState.prefs.adminPin)
            loadSchedule(silent = true)
        }
    }

    fun markDeparted(vehicleId: Int) {
        viewModelScope.launch {
            api.markDeparted(vehicleId, uiState.prefs.adminPin)
            loadSchedule(silent = true)
        }
    }

    fun removeVehicle(vehicleId: Int) {
        viewModelScope.launch {
            api.removeVehicle(vehicleId, uiState.prefs.adminPin)
            loadSchedule(silent = true)
        }
    }

    fun toggleYandexSms(bookingId: Int) {
        viewModelScope.launch {
            api.toggleYandexSms(bookingId, uiState.prefs.adminPin)
            loadSchedule(silent = true)
        }
    }

    fun requestYagoCar(shiftGroup: String, note: String) {
        viewModelScope.launch {
            val code = api.requestYagoCar(
                CreateYagoReq(
                    rideDate = uiState.selectedDate,
                    shiftGroup = shiftGroup,
                    carsNeeded = 1,
                    note = note.trim()
                ),
                adminPin = uiState.prefs.adminPin
            )
            if (code == 201) uiState = uiState.copy(toastMessage = "Запрос на 2-ю машину отправлен на ресепшен")
            loadSchedule(silent = true)
        }
    }

    fun resolveYagoRequest(id: Int) {
        viewModelScope.launch {
            api.resolveYagoRequest(id, uiState.prefs.adminPin)
            loadSchedule(silent = true)
        }
    }

    fun reportNoShow(bookingId: Int) {
        viewModelScope.launch {
            val code = api.reportNoShow(bookingId, uiState.prefs.adminPin)
            if (code == 201) uiState = uiState.copy(toastMessage = "Неявка зафиксирована в журнале")
        }
    }

    fun openUpdateDialog() {
        uiState = uiState.copy(showUpdateDialog = true)
    }

    fun closeUpdateDialog() {
        uiState = uiState.copy(showUpdateDialog = false)
    }

    fun installUpdate() {
        val info = uiState.updateInfo ?: return
        viewModelScope.launch {
            uiState = uiState.copy(downloadProgress = 0)
            val res = AppUpdater.downloadAndInstallApk(
                context = getApplication(),
                apkDownloadUrl = info.apkDownloadUrl,
                versionName = info.versionName
            ) { pct ->
                uiState = uiState.copy(downloadProgress = pct)
            }
            res.onSuccess { msg ->
                uiState = uiState.copy(
                    downloadProgress = null,
                    showUpdateDialog = false,
                    toastMessage = msg
                )
            }.onFailure { err ->
                uiState = uiState.copy(
                    downloadProgress = null,
                    toastMessage = err.message
                )
            }
        }
    }

    fun openAdminSheet(sheet: String) {
        uiState = uiState.copy(activeAdminSheet = sheet)
        when (sheet) {
            "logs" -> refreshLogs()
            "employees" -> refreshEmployees()
            "staff" -> refreshStaff()
        }
    }

    fun closeAdminSheet() {
        uiState = uiState.copy(activeAdminSheet = null)
    }

    fun refreshLogs(query: String = "") {
        viewModelScope.launch {
            api.getLogs(uiState.prefs.adminPin, query).onSuccess {
                uiState = uiState.copy(logsData = it)
            }
        }
    }

    fun refreshEmployees() {
        viewModelScope.launch {
            api.getEmployees(uiState.prefs.adminPin).onSuccess {
                uiState = uiState.copy(employeesList = it)
            }
        }
    }

    fun adminAddEmployee(name: String, pin: String) {
        viewModelScope.launch {
            val code = api.createEmployee(name.trim(), pin.trim(), uiState.prefs.adminPin)
            if (code == 201) {
                uiState = uiState.copy(toastMessage = "Сотрудник добавлен")
                refreshEmployees()
            } else {
                uiState = uiState.copy(toastMessage = "Ошибка: такая фамилия уже есть")
            }
        }
    }

    fun adminRemoveEmployee(id: Int) {
        viewModelScope.launch {
            api.deleteEmployee(id, uiState.prefs.adminPin)
            refreshEmployees()
        }
    }

    fun refreshStaff() {
        viewModelScope.launch {
            api.getStaff(uiState.prefs.adminPin).onSuccess {
                uiState = uiState.copy(staffList = it)
            }
        }
    }

    fun adminAddStaff(role: String, name: String, car: String, plate: String, pin: String) {
        viewModelScope.launch {
            val code = api.createStaff(
                CreateStaffReq(role, name.trim(), car.trim(), plate.trim(), pin.trim()),
                uiState.prefs.adminPin
            )
            if (code == 201) {
                uiState = uiState.copy(toastMessage = "Добавлено")
                refreshStaff()
                loadSchedule(silent = true)
            } else {
                uiState = uiState.copy(toastMessage = "Ошибка: PIN занят")
            }
        }
    }

    fun adminRemoveStaff(id: Int) {
        viewModelScope.launch {
            api.deleteStaff(id, uiState.prefs.adminPin)
            refreshStaff()
            loadSchedule(silent = true)
        }
    }

    fun adminCreateCustomSlot(date: String, time: String, direction: String, passenger: String) {
        viewModelScope.launch {
            val code = api.createCustomSlot(
                CreateCustomSlotReq(
                    rideDate = date,
                    departureTime = time.trim(),
                    direction = direction.trim(),
                    passengerName = passenger.trim().ifBlank { null },
                    deviceToken = uiState.prefs.deviceToken
                ),
                adminPin = uiState.prefs.adminPin
            )
            if (code == 201) {
                uiState = uiState.copy(selectedDate = date, activeAdminSheet = null, toastMessage = "Доп. рейс создан")
                loadSchedule()
            } else {
                uiState = uiState.copy(toastMessage = "Ошибка создания рейса: HTTP $code")
            }
        }
    }

    fun adminDeleteCustomSlot(slotId: Int) {
        viewModelScope.launch {
            val code = api.deleteCustomSlot(slotId, uiState.prefs.adminPin)
            if (code == 204) {
                uiState = uiState.copy(toastMessage = "Доп. рейс удалён")
                loadSchedule(silent = true)
            }
        }
    }



}