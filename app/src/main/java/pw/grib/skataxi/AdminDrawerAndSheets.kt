package pw.grib.skataxi

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun AdminDrawerContent(
    vm: TaxiViewModel,
    onCloseDrawer: () -> Unit
) {
    val state = vm.uiState
    val p = LocalSkaPalette.current
    val role = state.session?.role ?: ""

    ModalDrawerSheet(
        drawerContainerColor = p.card,
        modifier = Modifier.width(290.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "🛡 Панель управления",
                color = p.text,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 18.sp
            )
            Text(
                text = "${state.session?.name ?: ""} (${if (role == "superadmin") "Суперадмин" else "Ресепшен"})",
                color = p.amber,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold
            )

            HorizontalDivider(color = p.border, modifier = Modifier.padding(vertical = 6.dp))

            DrawerMenuItem(
                icon = "📊",
                title = "Журнал поездок",
                subtitle = "Рейсы, Ya.Go и поздние отмены",
                onClick = {
                    onCloseDrawer()
                    vm.openAdminSheet("logs")
                }
            )

            DrawerMenuItem(
                icon = "👥",
                title = "Сотрудники (PIN)",
                subtitle = "Список и сброс PIN-кодов",
                onClick = {
                    onCloseDrawer()
                    vm.openAdminSheet("employees")
                }
            )

            DrawerMenuItem(
                icon = "➕",
                title = "Вписать сотрудника",
                subtitle = "Быстрая запись на любой слот",
                onClick = {
                    onCloseDrawer()
                    vm.openAdminSheet("quick_book")
                }
            )

            DrawerMenuItem(
                icon = "⭐",
                title = "Доп. рейс",
                subtitle = "Создать разовый выезд / такси",
                onClick = {
                    onCloseDrawer()
                    vm.openAdminSheet("custom_slot")
                }
            )

            if (role == "superadmin") {
                DrawerMenuItem(
                    icon = "⚙",
                    title = "Водители и ресепшен",
                    subtitle = "Управление персоналом и авто",
                    onClick = {
                        onCloseDrawer()
                        vm.openAdminSheet("staff")
                    }
                )
            }

            Spacer(Modifier.weight(1f))

            SkaPillButton(
                text = "🚪 Выйти из режима персонала",
                accentColor = p.red,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    onCloseDrawer()
                    vm.logoutStaff()
                }
            )
        }
    }
}

@Composable
private fun DrawerMenuItem(
    icon: String,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val p = LocalSkaPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(p.slotBg)
            .border(1.dp, p.border, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(icon, fontSize = 20.sp)
        Column {
            Text(title, color = p.text, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(subtitle, color = p.muted, fontSize = 11.5.sp)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminSheetsHost(vm: TaxiViewModel) {
    val state = vm.uiState
    val p = LocalSkaPalette.current
    val sheet = state.activeAdminSheet ?: return

    ModalBottomSheet(
        onDismissRequest = { vm.closeAdminSheet() },
        containerColor = p.card
    ) {
        when (sheet) {
            "logs" -> LogsSheetContent(vm)
            "employees" -> EmployeesSheetContent(vm)
            "staff" -> StaffSheetContent(vm)
            "custom_slot" -> CustomSlotSheetContent(vm)
            "quick_book" -> QuickBookSheetContent(vm)
        }
    }
}

@Composable
private fun LogsSheetContent(vm: TaxiViewModel) {
    val state = vm.uiState
    val p = LocalSkaPalette.current
    var search by remember { mutableStateOf("") }
    val logsResp = state.logsData

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.85f)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("📊 Журнал поездок и отмен", color = p.text, fontWeight = FontWeight.Bold, fontSize = 17.sp)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                label = { Text("Поиск по фамилии / водителю") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            SkaPrimaryButton(text = "Найти", onClick = { vm.refreshLogs(search) })
        }

        if (logsResp != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SkaPillButton(text = "🚕 Ya.Go: ${logsResp.yagoCount}", accentColor = p.amber, onClick = {})
                SkaPillButton(text = "⚠️ Нарушений: ${logsResp.penaltyCount}", accentColor = p.red, onClick = {})
            }
        }

        val labels = mapOf(
            "driver_trip" to "🚗 Рейс водителя",
            "yago_taxi" to "🚕 Яндекс Такси",
            "yago_request" to "📢 Запрос 2-й Ya.Go",
            "late_cancel" to "⏱ Поздняя отмена (<1ч)",
            "no_show" to "❌ Неявка на посадку"
        )

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(logsResp?.logs.orEmpty()) { r ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = p.slotBg,
                    border = BorderStroke(1.dp, if (r.isPenalty) p.red.copy(alpha = 0.5f) else p.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = (if (r.isPenalty) "[ШТРАФ] " else "") +
                                    "${labels[r.eventType] ?: r.eventType} · ${r.rideDate} (${r.slotTime} ${r.direction})",
                            color = if (r.isPenalty) p.red else p.text,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp
                        )
                        val who = r.employeeName ?: r.driverName ?: ""
                        if (who.isNotBlank()) {
                            Text("Участник: $who", color = p.text, fontSize = 12.sp)
                        }
                        if (r.passengersCount > 0) {
                            Text("Пассажиры (${r.passengersCount}): ${r.passengersList ?: ""}", color = p.muted, fontSize = 11.5.sp)
                        }
                        if (!r.notes.isNullOrBlank()) {
                            Text(r.notes, color = p.muted, fontSize = 11.5.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmployeesSheetContent(vm: TaxiViewModel) {
    val state = vm.uiState
    val p = LocalSkaPalette.current
    var newName by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.85f)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("👥 Сотрудники и PIN-коды", color = p.text, fontWeight = FontWeight.Bold, fontSize = 17.sp)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = newName,
                onValueChange = { newName = it },
                label = { Text("Фамилия") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = newPin,
                onValueChange = { newPin = it.filter { ch -> ch.isDigit() } },
                label = { Text("PIN") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.width(95.dp)
            )
            SkaPrimaryButton(
                text = "+",
                onClick = {
                    if (newName.isNotBlank() && newPin.isNotBlank()) {
                        vm.adminAddEmployee(newName, newPin)
                        newName = ""
                        newPin = ""
                    }
                }
            )
        }
        OutlinedTextField(
            value = filter,
            onValueChange = { filter = it },
            label = { Text("Фильтр по фамилии...") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        val shown = state.employeesList.filter {
            filter.isBlank() || it.fullName.contains(filter.trim(), ignoreCase = true)
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(shown) { emp ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(p.slotBg)
                        .border(1.dp, p.border, RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(emp.fullName, color = p.text, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                        Text("PIN: ${emp.pinCode}", color = p.accent, fontSize = 12.sp)
                    }
                    SkaPillButton(
                        text = "Удалить",
                        accentColor = p.red,
                        onClick = { vm.adminRemoveEmployee(emp.id) }
                    )
                }
            }
        }
    }
}
@Composable
private fun StaffSheetContent(vm: TaxiViewModel) {
    val state = vm.uiState
    val p = LocalSkaPalette.current
    var roleVal by remember { mutableStateOf("driver") }
    var name by remember { mutableStateOf("") }
    var car by remember { mutableStateOf("") }
    var plate by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.85f)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("⚙ Водители и ресепшен", color = p.text, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SkaPillButton(text = "🚗 Водитель", active = roleVal == "driver", onClick = { roleVal = "driver" })
            SkaPillButton(text = "🖥 Ресепшен", active = roleVal == "reception", onClick = { roleVal = "reception" })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Имя") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = pin,
                onValueChange = { pin = it.filter { ch -> ch.isDigit() } },
                label = { Text("PIN") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.width(100.dp)
            )
        }
        if (roleVal == "driver") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = car, onValueChange = { car = it }, label = { Text("Автомобиль") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = plate, onValueChange = { plate = it }, label = { Text("Госномер") }, singleLine = true, modifier = Modifier.weight(1f))
            }
        }
        SkaPrimaryButton(
            text = "+ Добавить",
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                if (name.isNotBlank() && pin.isNotBlank()) {
                    vm.adminAddStaff(roleVal, name, car, plate, pin)
                    name = ""; car = ""; plate = ""; pin = ""
                }
            }
        )
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(state.staffList) { st ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(p.slotBg)
                        .border(1.dp, p.border, RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = (if (st.role == "driver") "🚗 " else "🖥 ") + st.name,
                            color = p.text,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp
                        )
                        val info = listOfNotNull(
                            "${st.carModel} ${st.plateNumber}".trim().takeIf { it.isNotBlank() },
                            "PIN: ${st.pinCode}"
                        ).joinToString(" · ")
                        Text(info, color = p.muted, fontSize = 12.sp)
                    }
                    SkaPillButton(text = "✕", accentColor = p.red, onClick = { vm.adminRemoveStaff(st.id) })
                }
            }
        }
    }
}
@Composable
private fun QuickBookSheetContent(vm: TaxiViewModel) {
    val state = vm.uiState
    val p = LocalSkaPalette.current
    var empName by remember { mutableStateOf("") }
    val allSlots = state.schedule?.shifts?.flatMap { it.slots }.orEmpty()
    var selectedSlotId by remember { mutableStateOf(allSlots.firstOrNull()?.id) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("➕ Вписать сотрудника на ${state.selectedDate}", color = p.text, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        OutlinedTextField(
            value = empName,
            onValueChange = { empName = it },
            label = { Text("Фамилия (можно с уточнением)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            modifier = Modifier.fillMaxWidth()
        )
        LazyColumn(modifier = Modifier.heightIn(max = 260.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(allSlots) { sl ->
                val active = sl.id == selectedSlotId
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) p.accentSoft else p.slotBg)
                        .border(1.dp, if (active) p.accent else p.border, RoundedCornerShape(10.dp))
                        .clickable { selectedSlotId = sl.id }
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("${sl.departureTime} ${sl.direction}", color = p.text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Text("${sl.bookings.size} чел.", color = p.muted, fontSize = 12.sp)
                }
            }
        }
        SkaPrimaryButton(
            text = "Записать сотрудника",
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                val sId = selectedSlotId
                if (sId != null && empName.isNotBlank()) {
                    vm.bookSlot(sId, empName)
                    vm.closeAdminSheet()
                }
            }
        )
    }
}

@Composable
private fun CustomSlotSheetContent(vm: TaxiViewModel) {
    val state = vm.uiState
    val p = LocalSkaPalette.current
    var dateStr by remember { mutableStateOf(state.selectedDate) }
    var timeStr by remember { mutableStateOf("08:30") }
    var direction by remember { mutableStateOf("") }
    var passenger by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("⭐ Добавить доп. рейс", color = p.text, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        Text(
            "Для разовых поездок (например: 08:30 из Лисьего носа или 10:15 от Работы до Беговой).",
            color = p.muted,
            fontSize = 12.sp
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = dateStr,
                onValueChange = { dateStr = it },
                label = { Text("Дата (ГГГГ-ММ-ДД)") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = timeStr,
                onValueChange = { timeStr = it },
                label = { Text("Время (ЧЧ:ММ)") },
                singleLine = true,
                modifier = Modifier.width(130.dp)
            )
        }

        OutlinedTextField(
            value = direction,
            onValueChange = { direction = it },
            label = { Text("Маршрут / направление") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = passenger,
            onValueChange = { passenger = it },
            label = { Text("Сразу записать сотрудника (необязательно)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            modifier = Modifier.fillMaxWidth()
        )

        SkaPrimaryButton(
            text = "Создать рейс",
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                if (dateStr.isNotBlank() && timeStr.isNotBlank() && direction.isNotBlank()) {
                    vm.adminCreateCustomSlot(dateStr, timeStr, direction, passenger)
                }
            }
        )
    }
}