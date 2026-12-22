package pw.grib.skataxi

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import android.graphics.Color as AndroidColor
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import kotlinx.coroutines.launch



private val SHIFT_TITLES = mapOf(
    "morning_1" to "Утро · Выезд (09:10 / 09:20)",
    "morning_2" to "Утро · Выезд (10:20 / 10:30)",
    "evening_1830" to "Вечер · Выезд 18:30",
    "evening_2210" to "Вечер · Выезд 22:10",
    "evening_2300" to "Вечер · Выезд 23:00"
)

data class SkaPalette(
    val bg: Color,
    val card: Color,
    val slotBg: Color,
    val border: Color,
    val text: Color,
    val muted: Color,
    val accent: Color,
    val accentSoft: Color,
    val green: Color,
    val greenSoft: Color,
    val amber: Color,
    val amberSoft: Color,
    val red: Color,
    val onAccent: Color

    )

private val DarkSkaPalette = SkaPalette(
    bg = Color(0xFF0B1120),
    card = Color(0xFF111827),
    slotBg = Color(0xFF080D18),
    border = Color(0xFF1E293B),
    text = Color(0xFFF1F5F9),
    muted = Color(0xFF94A3B8),
    accent = Color(0xFF38BDF8),
    accentSoft = Color(0x2238BDF8),
    green = Color(0xFF22C55E),
    greenSoft = Color(0x2222C55E),
    amber = Color(0xFFF59E0B),
    amberSoft = Color(0x26F59E0B),
    red = Color(0xFFEF4444),
    onAccent = Color(0xFF0B1120),

    )

private val LightSkaPalette = SkaPalette(
    bg = Color(0xFFF1F5F9),
    card = Color(0xFFFFFFFF),
    slotBg = Color(0xFFF8FAFC),
    border = Color(0xFFE2E8F0),
    text = Color(0xFF0F172A),
    muted = Color(0xFF64748B),
    accent = Color(0xFF0284C7),
    accentSoft = Color(0x1A0284C7),
    green = Color(0xFF16A34A),
    greenSoft = Color(0x1A16A34A),
    amber = Color(0xFFD97706),
    amberSoft = Color(0x1FD97706),
    red = Color(0xFFDC2626),
    onAccent = Color.White,

    )

val LocalSkaPalette = staticCompositionLocalOf { DarkSkaPalette }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val vm: TaxiViewModel = viewModel()
            val state = vm.uiState
            val isDark = when (state.prefs.themeMode) {
                "dark" -> true
                "light" -> false
                else -> isSystemInDarkTheme()
            }

            LaunchedEffect(isDark) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDark) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    }
                )
            }

            val palette = if (isDark) DarkSkaPalette else LightSkaPalette

            CompositionLocalProvider(LocalSkaPalette provides palette) {
                MaterialTheme(
                    colorScheme = if (isDark) {
                        darkColorScheme(
                            primary = palette.accent,
                            background = palette.bg,
                            surface = palette.card,
                            onBackground = palette.text,
                            onSurface = palette.text
                        )
                    } else {
                        lightColorScheme(
                            primary = palette.accent,
                            background = palette.bg,
                            surface = palette.card,
                            onBackground = palette.text,
                            onSurface = palette.text
                        )
                    }
                ) {
                    Surface(modifier = Modifier.fillMaxSize(), color = palette.bg) {
                        TaxiAppScreen(vm)
                    }
                }
            }
        }
    }
}

@Composable
fun SkaPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    accentColor: Color? = null
) {
    val p = LocalSkaPalette.current
    val bgColor = when {
        active -> p.accentSoft
        accentColor != null -> accentColor.copy(alpha = 0.16f)
        else -> p.card
    }
    val borderColor = when {
        active -> p.accent
        accentColor != null -> accentColor.copy(alpha = 0.55f)
        else -> p.border
    }
    val textColor = when {
        active -> p.accent
        accentColor != null -> accentColor
        else -> p.text
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Text(
            text = text,
            color = textColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun SkaPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val brush = Brush.horizontalGradient(listOf(Color(0xFF0284C7), Color(0xFF2563EB)))
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(brush)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
fun TaxiAppScreen(vm: TaxiViewModel) {
    val state = vm.uiState
    val p = LocalSkaPalette.current
    val context = LocalContext.current

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(state.toastMessage) {
        state.toastMessage?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            vm.clearToast()
        }
    }

    var bookSlotTarget by remember { mutableStateOf<Int?>(null) }
    var editBookingTarget by remember { mutableStateOf<Pair<Int, String>?>(null) }
    var deleteBookingTarget by remember { mutableStateOf<Int?>(null) }
    var yandexInputTarget by remember { mutableStateOf<Pair<Int?, Int?>?>(null) }
    var arrivedTarget by remember { mutableStateOf<Int?>(null) }
    var yagoReqShift by remember { mutableStateOf<String?>(null) }

    val role = state.session?.role ?: ""
    val isStaff = state.session != null
    val isRecOrAdmin = role == "reception" || role == "superadmin"

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val drawerScope = rememberCoroutineScope()

    val hasMorningBooking = remember(state.schedule, state.prefs) {
        state.schedule?.shifts?.filter { it.period == "morning" }?.any { sh ->
            sh.slots.any { sl ->
                sl.bookings.any { b ->
                    (state.prefs.employeeId != null && b.employeeId == state.prefs.employeeId) ||
                            b.deviceToken == state.prefs.deviceToken
                }
            }
        } == true
    }

    val hasEveningBooking = remember(state.schedule, state.prefs) {
        state.schedule?.shifts?.filter { it.period == "evening" }?.any { sh ->
            sh.slots.any { sl ->
                sl.bookings.any { b ->
                    (state.prefs.employeeId != null && b.employeeId == state.prefs.employeeId) ||
                            b.deviceToken == state.prefs.deviceToken
                }
            }
        } == true
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = isRecOrAdmin,
        drawerContent = {
            if (isRecOrAdmin) {
                AdminDrawerContent(
                    vm = vm,
                    onCloseDrawer = { drawerScope.launch { drawerState.close() } }
                )
            }
        }
    ) {
        Column(modifier = Modifier.fillMaxSize().systemBarsPadding()) {
            // 1. Шапка как на сайте
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isRecOrAdmin) {
                        SkaPillButton(
                            text = "☰",
                            accentColor = p.amber,
                            onClick = { drawerScope.launch { drawerState.open() } }
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        "🚐 SKA Taxi",
                        color = p.text,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 19.sp
                    )
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (state.wsOnline) p.green else p.red)
                    )
                }

                state.updateInfo?.let { upd ->
                    val pillText = if (state.downloadProgress != null) {
                        "⏳ ${state.downloadProgress}%"
                    } else {
                        "🚀 v${upd.versionName}"
                    }
                    SkaPillButton(
                        text = pillText,
                        accentColor = p.green,
                        onClick = { vm.openUpdateDialog() }
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SkaPillButton(text = "📖 Правила", onClick = { vm.openRulesDialog() })
                    SkaPillButton(
                        text = if (state.prefs.themeMode == "light") "🌙" else "☀️",
                        onClick = { vm.toggleTheme() }
                    )
                }
            }
            // 2. Панель входа сотрудника и персонала
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SkaPillButton(
                    text = "👤 " + state.prefs.userName.ifBlank { "Указать фамилию ✎" },
                    onClick = { vm.openNameDialog() },
                    active = state.prefs.userName.isNotBlank(),
                    modifier = Modifier.weight(1f)
                )
                SkaPillButton(
                    text = if (isStaff) "🔑 ${state.session.name} (Выйти)" else "🔑 Вход по PIN",
                    onClick = { if (isStaff) vm.logoutStaff() else vm.openPinDialog() },
                    active = isStaff,
                    accentColor = if (isStaff) p.amber else null
                )
            }
            Spacer(Modifier.height(10.dp))
            // 3. Лента дат
            val dateItems = remember {
                val today = LocalDate.now()
                val ru = Locale.forLanguageTag("ru")
                (0..5).map { offset ->
                    val d = today.plusDays(offset.toLong())
                    val ddmm = "%02d.%02d".format(d.dayOfMonth, d.monthValue)
                    val label = when (offset) {
                        0 -> "Сегодня $ddmm"
                        1 -> "Завтра $ddmm"
                        else -> "${d.dayOfWeek.getDisplayName(TextStyle.SHORT, ru)} $ddmm"
                    }
                    d.toString() to label
                }
            }
            LazyRow(
                contentPadding = PaddingValues(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(dateItems) { (iso, label) ->
                    val selected = state.selectedDate == iso
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (selected) p.accent else p.card)
                            .border(
                                1.dp,
                                if (selected) p.accent else p.border,
                                RoundedCornerShape(999.dp)
                            )
                            .clickable { vm.selectDate(iso) }
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = label,
                            color = if (selected) p.onAccent else p.text,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 12.5.sp
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            // 4. Сегментный переключатель Утро / Вечер (как в мобильном вебе)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(p.card)
                    .border(1.dp, p.border, RoundedCornerShape(12.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val isMorn = state.mobileTab == "morning"
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (isMorn) p.accent else Color.Transparent)
                        .clickable { vm.selectTab("morning") }
                        .padding(vertical = 8.dp)
                ) {
                    Text(
                        "☀ Утро (На работу)",
                        color = if (isMorn) p.onAccent else p.muted,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp
                    )
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (!isMorn) p.accent else Color.Transparent)
                        .clickable { vm.selectTab("evening") }
                        .padding(vertical = 8.dp)
                ) {
                    Text(
                        "🌙 Вечер (С работы)",
                        color = if (!isMorn) p.onAccent else p.muted,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp
                    )
                }
            }
            if (state.errorMessage != null) {
                Text(
                    text = state.errorMessage,
                    color = p.red,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    fontSize = 12.5.sp
                )
            }
            // 5. Карточки рейсов
            val filteredShifts =
                state.schedule?.shifts?.filter { it.period == state.mobileTab }.orEmpty()
            if (state.isLoading && filteredShifts.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = p.accent)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filteredShifts, key = { it.shiftGroup }) { shift ->
                        ShiftCard(
                            shift = shift,
                            state = state,
                            alreadyBookedPeriod = if (shift.period == "morning") hasMorningBooking else hasEveningBooking,
                            lockReason = vm.getLockReason(shift.shiftGroup),
                            onBookClick = { slotId ->
                                if (isRecOrAdmin) bookSlotTarget = slotId else vm.bookSlot(slotId)
                            },
                            onEditBooking = { id, txt -> editBookingTarget = id to txt.removeSuffix(" [R]") },
                            onDeleteBooking = { id -> deleteBookingTarget = id },
                            onToggleSms = { id -> vm.toggleYandexSms(id) },
                            onReportNoShow = { id -> vm.reportNoShow(id) },
                            onAssignDriver = { slotId, drvId -> vm.assignVehicle(slotId, drvId) },
                            onAssignBoth = { slots, drvId -> vm.assignBothSlots(slots, drvId) },
                            onOpenYandexNew = { slotId -> yandexInputTarget = slotId to null },
                            onOpenYandexEdit = { vehId -> yandexInputTarget = null to vehId },
                            onMarkArrived = { vehId -> arrivedTarget = vehId },
                            onMarkDeparted = { vehId -> vm.markDeparted(vehId) },
                            onRemoveVehicle = { vehId -> vm.removeVehicle(vehId) },
                            onRequestYago = { sg -> yagoReqShift = sg },
                            onResolveYago = { reqId -> vm.resolveYagoRequest(reqId) },
                            onDeleteCustomSlot = { slotId -> vm.adminDeleteCustomSlot(slotId) }

                        )
                    }
                }
            }
        }
    }

// ===== ДИАЛОГИ =====
    if (state.showUpdateDialog && state.updateInfo != null) {
        val upd = state.updateInfo
        AlertDialog(
            containerColor = p.card,
            onDismissRequest = { if (state.downloadProgress == null) vm.closeUpdateDialog() },
            title = { Text("🚀 Доступна версия ${upd.versionName}", color = p.text, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(upd.changelog, color = p.muted, fontSize = 13.sp)
                    if (state.downloadProgress != null) {
                        LinearProgressIndicator(
                            progress = { state.downloadProgress / 100f },
                            modifier = Modifier.fillMaxWidth(),
                            color = p.green
                        )
                        Text("Скачивание: ${state.downloadProgress}%", color = p.green, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                if (state.downloadProgress == null) {
                    SkaPrimaryButton(text = "Обновить", onClick = { vm.installUpdate() })
                }
            },
            dismissButton = {
                if (state.downloadProgress == null) {
                    TextButton(onClick = { vm.closeUpdateDialog() }) { Text("Позже", color = p.muted) }
                }
            }
        )
    }

    if (state.showNameDialog) {
        var nameVal by remember { mutableStateOf(state.prefs.userName) }
        var pinVal by remember { mutableStateOf(state.prefs.employeePin) }
        AlertDialog(
            containerColor = p.card,
            onDismissRequest = { if (state.prefs.userName.isNotBlank()) vm.closeNameDialog() },
            title = { Text("Вход для сотрудника", color = p.text, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Укажите вашу Фамилию и персональный PIN-код:", color = p.muted, fontSize = 13.sp)
                    OutlinedTextField(
                        value = nameVal,
                        onValueChange = { nameVal = it },
                        label = { Text("Фамилия") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words)
                    )
                    OutlinedTextField(
                        value = pinVal,
                        onValueChange = { pinVal = it.filter { ch -> ch.isDigit() } },
                        label = { Text("PIN-код (от 4 цифр)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
            },
            confirmButton = {
                SkaPrimaryButton(
                    text = "Войти",
                    onClick = { if (nameVal.isNotBlank() && pinVal.isNotBlank()) vm.saveEmployeeProfile(nameVal, pinVal) }
                )
            },
            dismissButton = {
                if (state.prefs.userName.isNotBlank()) {
                    TextButton(onClick = { vm.closeNameDialog() }) { Text("Закрыть", color = p.muted) }
                }
            }
        )
    }

    if (state.showPinDialog) {
        var staffPin by remember { mutableStateOf("") }
        AlertDialog(
            containerColor = p.card,
            onDismissRequest = { vm.closePinDialog() },
            title = { Text("Вход для водителей и ресепшена", color = p.text, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = staffPin,
                    onValueChange = { staffPin = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Рабочий PIN") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
            },
            confirmButton = {
                SkaPrimaryButton(text = "Войти", onClick = { if (staffPin.isNotBlank()) vm.loginStaff(staffPin) })
            },
            dismissButton = {
                TextButton(onClick = { vm.closePinDialog() }) { Text("Отмена", color = p.muted) }
            }
        )
    }
    if (state.showRulesDialog) {
        AlertDialog(
            containerColor = p.card,
            onDismissRequest = { vm.closeRulesDialog() },
            title = { Text("📖 Правила развозки", color = p.text, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "• Запись на вечерние рейсы закрывается в 17:00, на утренние — в 21:00 накануне.\n\n" +
                            "• До 4 чел. едет 1 штатная машина, 5–8 чел. — подключается 2-я штатная машина, 9+ чел. — Яндекс Такси.\n\n" +
                            "• Машина ждёт пассажиров ровно 3 минуты после времени выезда. При отмене < 1 ч или неявке фиксируется нарушение.",
                    color = p.muted,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                SkaPrimaryButton(text = "Понятно", onClick = { vm.closeRulesDialog() })
            }
        )
    }
    bookSlotTarget?.let { sId ->
        var empName by remember { mutableStateOf("") }
        AlertDialog(
            containerColor = p.card,
            onDismissRequest = { bookSlotTarget = null },
            title = { Text("Вписать сотрудника", color = p.text, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = empName,
                    onValueChange = { empName = it },
                    label = { Text("Фамилия сотрудника") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words)
                )
            },
            confirmButton = {
                SkaPrimaryButton(
                    text = "Добавить",
                    onClick = {
                        if (empName.isNotBlank()) vm.bookSlot(sId, empName)
                        bookSlotTarget = null
                    }
                )
            },
            dismissButton = { TextButton(onClick = { bookSlotTarget = null }) { Text("Отмена", color = p.muted) } }
        )
    }
    editBookingTarget?.let { (bId, curTxt) ->
        var nextTxt by remember { mutableStateOf(curTxt) }
        AlertDialog(
            containerColor = p.card,
            onDismissRequest = { editBookingTarget = null },
            title = { Text("Уточнить запись", color = p.text, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(value = nextTxt, onValueChange = { nextTxt = it }, label = { Text("Например: до Горской") }, singleLine = true)
            },
            confirmButton = {
                SkaPrimaryButton(
                    text = "Сохранить",
                    onClick = {
                        vm.editBooking(bId, nextTxt)
                        editBookingTarget = null
                    }
                )
            },
            dismissButton = { TextButton(onClick = { editBookingTarget = null }) { Text("Отмена", color = p.muted) } }
        )
    }
    deleteBookingTarget?.let { bId ->
        AlertDialog(
            containerColor = p.card,
            onDismissRequest = { deleteBookingTarget = null },
            title = { Text("Снять запись с рейса?", color = p.text, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    if (isRecOrAdmin) "Если до выезда осталось менее 1 часа, выберите тип отмены:"
                    else "Вы уверены, что хотите отменить свою поездку?",
                    color = p.muted
                )
            },
            confirmButton = {
                SkaPrimaryButton(
                    text = if (isRecOrAdmin) "Удалить (штраф если <1ч)" else "Да, отменить",
                    onClick = {
                        vm.deleteBooking(bId, noPenalty = false)
                        deleteBookingTarget = null
                    }
                )
            },
            dismissButton = {
                if (isRecOrAdmin) {
                    TextButton(onClick = {
                        vm.deleteBooking(bId, noPenalty = true)
                        deleteBookingTarget = null
                    }) { Text("Без штрафа", color = p.green) }
                } else {
                    TextButton(onClick = { deleteBookingTarget = null }) { Text("Нет", color = p.muted) }
                }
            }
        )
    }
    yandexInputTarget?.let { (slotId, vehId) ->
        var details by remember { mutableStateOf("") }
        AlertDialog(
            containerColor = p.card,
            onDismissRequest = { yandexInputTarget = null },
            title = { Text("Данные Яндекс Такси", color = p.text, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(value = details, onValueChange = { details = it }, label = { Text("Марка и госномер авто") }, singleLine = true)
            },
            confirmButton = {
                SkaPrimaryButton(
                    text = "Сохранить",
                    onClick = {
                        if (slotId != null) vm.assignVehicle(slotId, null, details)
                        if (vehId != null) vm.updateVehicleDetails(vehId, details)
                        yandexInputTarget = null
                    }
                )
            },
            dismissButton = { TextButton(onClick = { yandexInputTarget = null }) { Text("Отмена", color = p.muted) } }
        )
    }
    arrivedTarget?.let { vId ->
        var parkNote by remember { mutableStateOf("На остановке") }
        AlertDialog(
            containerColor = p.card,
            onDismissRequest = { arrivedTarget = null },
            title = { Text("Подтвердить прибытие", color = p.text, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(value = parkNote, onValueChange = { parkNote = it }, label = { Text("Где стоит машина") }, singleLine = true)
            },
            confirmButton = {
                SkaPrimaryButton(
                    text = "📍 На месте",
                    onClick = {
                        vm.markArrived(vId, parkNote)
                        arrivedTarget = null
                    }
                )
            },
            dismissButton = { TextButton(onClick = { arrivedTarget = null }) { Text("Отмена", color = p.muted) } }
        )
    }
    yagoReqShift?.let { sg ->
        var reqNote by remember { mutableStateOf("") }
        AlertDialog(
            containerColor = p.card,
            onDismissRequest = { yagoReqShift = null },
            title = { Text("Запросить 2-ю машину Ya.Go", color = p.text, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(value = reqNote, onValueChange = { reqNote = it }, label = { Text("Комментарий для ресепшена") }, singleLine = true)
            },
            confirmButton = {
                SkaPrimaryButton(
                    text = "Отправить",
                    onClick = {
                        vm.requestYagoCar(sg, reqNote)
                        yagoReqShift = null
                    }
                )
            },
            dismissButton = { TextButton(onClick = { yagoReqShift = null }) { Text("Отмена", color = p.muted) } }
        )
    }
    AdminSheetsHost(vm)
}
@Composable
fun ShiftCard(
    shift: ShiftGroupDto,
    state: TaxiUiState,
    alreadyBookedPeriod: Boolean,
    lockReason: String?,
    onBookClick: (Int) -> Unit,
    onEditBooking: (Int, String) -> Unit,
    onDeleteBooking: (Int) -> Unit,
    onToggleSms: (Int) -> Unit,
    onReportNoShow: (Int) -> Unit,
    onAssignDriver: (Int, Int) -> Unit,
    onAssignBoth: (List<SlotDto>, Int) -> Unit,
    onOpenYandexNew: (Int) -> Unit,
    onOpenYandexEdit: (Int) -> Unit,
    onMarkArrived: (Int) -> Unit,
    onMarkDeparted: (Int) -> Unit,
    onRemoveVehicle: (Int) -> Unit,
    onRequestYago: (String) -> Unit,
    onResolveYago: (Int) -> Unit,
    onDeleteCustomSlot: (Int) -> Unit
) {
    val p = LocalSkaPalette.current
    val role = state.session?.role ?: ""
    val isStaff = state.session != null
    val isRecOrAdmin = role == "reception" || role == "superadmin"
    val isClosed = lockReason != null
    val badgeText = when {
        shift.totalPassengers >= 9 -> "${shift.totalPassengers} чел · Такси (${shift.requiredCars} маш.)"
        shift.needsExtraCar -> "${shift.totalPassengers} чел · Нужно 2 маш."
        else -> "${shift.totalPassengers}/4 чел · 1 машина"
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = p.card,
        border = BorderStroke(1.dp, p.border)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val isCustom = shift.shiftGroup.startsWith("custom_")
            val titleText = if (isCustom && shift.slots.isNotEmpty()) {
                "⭐ Доп. рейс · Выезд ${shift.slots[0].departureTime}"
            } else {
                SHIFT_TITLES[shift.shiftGroup] ?: shift.shiftGroup
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = titleText,
                    color = p.text,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.5.sp,
                    modifier = Modifier.weight(1f)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (shift.needsExtraCar) p.amberSoft else p.slotBg)
                            .border(1.dp, if (shift.needsExtraCar) p.amber.copy(alpha = 0.5f) else p.border, RoundedCornerShape(999.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = badgeText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (shift.needsExtraCar) p.amber else p.muted
                        )
                    }
                    if (isCustom && isRecOrAdmin && shift.slots.isNotEmpty()) {
                        SkaPillButton(
                            text = "🗑",
                            accentColor = p.red,
                            onClick = { onDeleteCustomSlot(shift.slots[0].id) }
                        )
                    }
                }
            }

// Активные запросы 2-й машины Ya.Go
            val reqs = state.schedule?.yagoRequests?.filter { it.shiftGroup == shift.shiftGroup }.orEmpty()
            reqs.forEach { req ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(p.amberSoft)
                        .border(1.dp, p.amber.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "🚕 ${req.requestedBy} (${req.createdAtFmt}) запросил 2-ю маш. Ya.Go",
                        color = p.text,
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f)
                    )
                    if (isRecOrAdmin) {
                        SkaPillButton(text = "✓ Заказано", accentColor = p.green, onClick = { onResolveYago(req.id) })
                    }
                }
            }
            if (role == "driver") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SkaPillButton(
                        text = "🚕 Нужна 2-я маш. (Ya.Go)",
                        accentColor = p.amber,
                        onClick = { onRequestYago(shift.shiftGroup) }
                    )
                    val drvId = state.session?.staffId
                    if (drvId != null && !shift.needsExtraCar && shift.slots.size > 1) {
                        SkaPillButton(
                            text = "⚡ Заберу оба",
                            accentColor = p.green,
                            onClick = { onAssignBoth(shift.slots, drvId) }
                        )
                    }
                }
            }
            shift.slots.forEach { slot ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(p.slotBg)
                        .border(1.dp, p.border, RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${slot.departureTime} ${slot.direction}",
                            color = p.accent,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp
                        )
                        if ((!alreadyBookedPeriod && !isClosed) || isRecOrAdmin) {
                            SkaPrimaryButton(text = "+ Записаться", onClick = { onBookClick(slot.id) })
                        } else if (isClosed) {
                            Text(lockReason, fontSize = 11.sp, color = p.muted)
                        }
                    }
                    if (slot.bookings.isEmpty()) {
                        Text("Пока никого", fontSize = 12.sp, color = p.muted)
                    } else {
                        val hasYandexCar = slot.vehicles.any { it.driverType == "yandex" }
                        slot.bookings.forEachIndexed { idx, b ->
                            val isMine = (state.prefs.employeeId != null && b.employeeId == state.prefs.employeeId) ||
                                    b.deviceToken == state.prefs.deviceToken
                            val canEdit = isStaff || (isMine && !isClosed)
                            val rowBg = when {
                                isMine -> p.accentSoft
                                p.bg == Color(0xFF0B1120) -> Color(0xFF1A2538)
                                else -> Color(0xFFE2E8F0).copy(alpha = 0.5f)
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(rowBg)
                                    .border(
                                        1.dp,
                                        if (isMine) p.accent.copy(alpha = 0.55f) else p.border.copy(alpha = 0.7f),
                                        RoundedCornerShape(9.dp)
                                    )
                                    .clickable(enabled = canEdit) { onEditBooking(b.id, b.displayText) }
                                    .padding(horizontal = 10.dp, vertical = 7.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        val isRecAdded = b.displayText.endsWith(" [R]")
                                        val cleanName = if (isRecAdded) b.displayText.dropLast(4) else b.displayText

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Text(
                                                text = "${idx + 1}. $cleanName",
                                                color = p.text,
                                                fontSize = 13.sp,
                                                fontWeight = if (isMine) FontWeight.Bold else FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (isRecAdded) {
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(4.dp))
                                                        .background(p.accentSoft)
                                                        .border(1.dp, p.accent.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
                                                        .padding(horizontal = 5.dp, vertical = 1.dp)
                                                ) {
                                                    Text(
                                                        text = "R",
                                                        color = p.accent,
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.ExtraBold
                                                    )
                                                }
                                            }
                                            if (b.bookedAt.isNotBlank()) {
                                                Text(
                                                    text = "· ${b.bookedAt}",
                                                    color = p.muted,
                                                    fontSize = 11.sp,
                                                    maxLines = 1
                                                )
                                            }
                                        }

                                        if (canEdit || b.hasYandexSms) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                modifier = Modifier.padding(top = 2.dp)
                                            ) {
                                                if (b.hasYandexSms) {
                                                    Text(
                                                        text = "🚕 Ya.Go СМС",
                                                        color = p.amber,
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                                if (canEdit) {
                                                    Text(
                                                        text = "✎ нажми для правки",
                                                        color = p.muted,
                                                        fontSize = 10.5.sp
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (isRecOrAdmin) {
                                            SkaPillButton(
                                                text = "Ya.Go",
                                                accentColor = if (b.hasYandexSms) p.amber else null,
                                                onClick = { onToggleSms(b.id) }
                                            )
                                        }
                                        if (role == "driver") {
                                            SkaPillButton(
                                                text = "Не пришёл",
                                                accentColor = p.red,
                                                onClick = { onReportNoShow(b.id) }
                                            )
                                        }
                                        if (canEdit) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .size(26.dp)
                                                    .clip(CircleShape)
                                                    .background(p.red.copy(alpha = 0.14f))
                                                    .clickable { onDeleteBooking(b.id) }
                                            ) {
                                                Text("✕", color = p.red, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                                if (b.hasYandexSms && !hasYandexCar && isMine && !isStaff) {
                                    Spacer(Modifier.height(6.dp))
                                    SkaPillButton(
                                        text = "+ Вписать номер такси из СМС",
                                        accentColor = p.amber,
                                        onClick = { onOpenYandexNew(slot.id) }
                                    )
                                }
                            }
                        }

                    }
// Назначенные машины
                    slot.vehicles.forEach { v ->
                        val arrived = v.status == "arrived"
                        val departed = v.status == "departed"
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    when {
                                        arrived -> p.greenSoft
                                        departed -> p.slotBg
                                        else -> p.card
                                    }
                                )
                                .border(
                                    1.dp,
                                    when {
                                        arrived -> p.green.copy(alpha = 0.6f)
                                        departed -> p.accent.copy(alpha = 0.45f)
                                        else -> p.border
                                    },
                                    RoundedCornerShape(10.dp)
                                )
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("🚗 ${v.title}", color = p.text, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                if (v.details.isNotBlank()) {
                                    Text(v.details, fontSize = 12.sp, color = p.muted)
                                }
                                if (v.parkingNote.isNotBlank()) {
                                    Text(
                                        "📍 ${v.parkingNote}",
                                        fontSize = 12.sp,
                                        color = if (departed) p.muted else p.green,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(
                                            when {
                                                arrived -> p.greenSoft
                                                departed -> p.accentSoft
                                                else -> p.slotBg
                                            }
                                        )
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = when {
                                            departed -> "🏁 УЕХАЛ"
                                            arrived -> "📍 НА МЕСТЕ"
                                            else -> "Назначен"
                                        },
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = when {
                                            departed -> p.accent
                                            arrived -> p.green
                                            else -> p.muted
                                        }
                                    )
                                }
                                val canManage = isStaff && (
                                        role != "driver" ||
                                                (v.driverType == "driver" && v.title.startsWith("${state.session.name} ·"))
                                        )
                                if (canManage) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        if (!arrived && !departed) {
                                            SkaPillButton(text = "На месте", accentColor = p.green, onClick = { onMarkArrived(v.id) })
                                        }
                                        if (arrived) {
                                            SkaPillButton(text = "🏁 Уехал", accentColor = p.accent, onClick = { onMarkDeparted(v.id) })
                                        }
                                        if (v.driverType == "yandex") {
                                            SkaPillButton(text = "✎", onClick = { onOpenYandexEdit(v.id) })
                                        }
                                        SkaPillButton(text = "✕", accentColor = p.red, onClick = { onRemoveVehicle(v.id) })
                                    }
                                }
                            }
                        }
                    }
// Кнопки назначения машины
                    if (isStaff) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (role == "driver") {
                                val drvId = state.session.staffId
                                val alreadyMe = slot.vehicles.any { it.title.startsWith("${state.session.name} ·") }
                                if (drvId != null && !alreadyMe) {
                                    SkaPillButton(
                                        text = "+ Заберу сам",
                                        accentColor = p.green,
                                        onClick = { onAssignDriver(slot.id, drvId) }
                                    )
                                }
                            } else {
                                state.schedule?.drivers?.forEach { drv ->
                                    val already = slot.vehicles.any { it.title.startsWith("${drv.name} ·") }
                                    if (!already) {
                                        SkaPillButton(
                                            text = "+ ${drv.name}",
                                            onClick = { onAssignDriver(slot.id, drv.id) }
                                        )
                                    }
                                }
                                SkaPillButton(text = "+ Такси", accentColor = p.amber, onClick = { onOpenYandexNew(slot.id) })
                            }
                        }
                    }
                }
            }
        }
    }
}
