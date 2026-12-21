package pw.grib.skataxi

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ScheduleResponse(
    val date: String,
    val shifts: List<ShiftGroupDto> = emptyList(),
    val drivers: List<PublicDriverDto> = emptyList(),
    @SerialName("yago_requests") val yagoRequests: List<YagoRequestDto> = emptyList()
)

@Serializable
data class YagoRequestDto(
    val id: Int,
    @SerialName("ride_date") val rideDate: String,
    @SerialName("shift_group") val shiftGroup: String,
    @SerialName("requested_by") val requestedBy: String,
    @SerialName("cars_needed") val carsNeeded: Int,
    val note: String? = null,
    @SerialName("created_at_fmt") val createdAtFmt: String = ""
)

@Serializable
data class PublicDriverDto(
    val id: Int,
    val name: String,
    @SerialName("car_model") val carModel: String = "",
    @SerialName("plate_number") val plateNumber: String = ""
)

@Serializable
data class ShiftGroupDto(
    @SerialName("shift_group") val shiftGroup: String,
    val period: String,
    @SerialName("total_passengers") val totalPassengers: Int,
    @SerialName("required_cars") val requiredCars: Int,
    @SerialName("needs_extra_car") val needsExtraCar: Boolean,
    val slots: List<SlotDto> = emptyList()
)

@Serializable
data class SlotDto(
    val id: Int,
    @SerialName("departure_time") val departureTime: String,
    val direction: String,
    val bookings: List<BookingDto> = emptyList(),
    val vehicles: List<VehicleDto> = emptyList()
)

@Serializable
data class BookingDto(
    val id: Int,
    @SerialName("display_text") val displayText: String,
    @SerialName("device_token") val deviceToken: String,
    @SerialName("has_yandex_sms") val hasYandexSms: Boolean = false,
    @SerialName("booked_at") val bookedAt: String = "",
    @SerialName("employee_id") val employeeId: Int? = null
)

@Serializable
data class VehicleDto(
    val id: Int,
    @SerialName("driver_type") val driverType: String,
    val title: String,
    val details: String = "",
    val status: String = "assigned",
    @SerialName("parking_note") val parkingNote: String = ""
)

@Serializable
data class AuthSession(
    val role: String, // "superadmin" | "reception" | "driver"
    @SerialName("staff_id") val staffId: Int? = null,
    val name: String,
    @SerialName("car_info") val carInfo: String = ""
)

@Serializable
data class EmployeeAuthReq(
    @SerialName("full_name") val fullName: String,
    @SerialName("pin_code") val pinCode: String
)

@Serializable
data class EmployeeAuthResp(
    val id: Int,
    @SerialName("full_name") val fullName: String,
    @SerialName("pin_code") val pinCode: String
)

@Serializable
data class CreateBookingReq(
    @SerialName("slot_id") val slotId: Int,
    @SerialName("display_text") val displayText: String,
    @SerialName("device_token") val deviceToken: String,
    @SerialName("employee_id") val employeeId: Int? = null,
    @SerialName("employee_pin") val employeePin: String? = null
)

@Serializable
data class UpdateBookingReq(
    @SerialName("display_text") val displayText: String,
    @SerialName("device_token") val deviceToken: String,
    @SerialName("employee_id") val employeeId: Int? = null,
    @SerialName("employee_pin") val employeePin: String? = null
)

@Serializable
data class DeleteBookingReq(
    @SerialName("device_token") val deviceToken: String,
    @SerialName("employee_id") val employeeId: Int? = null,
    @SerialName("employee_pin") val employeePin: String? = null,
    @SerialName("no_penalty") val noPenalty: Boolean = false
)

@Serializable
data class AssignVehicleReq(
    @SerialName("slot_id") val slotId: Int,
    @SerialName("driver_id") val driverId: Int? = null,
    @SerialName("custom_details") val customDetails: String = "",
    @SerialName("employee_id") val employeeId: Int? = null,
    @SerialName("employee_pin") val employeePin: String? = null,
    @SerialName("device_token") val deviceToken: String? = null
)

@Serializable
data class UpdateVehicleStatusReq(
    val status: String,
    @SerialName("parking_note") val parkingNote: String? = null
)

@Serializable
data class UpdateVehicleDetailsReq(
    val details: String,
    @SerialName("employee_id") val employeeId: Int? = null,
    @SerialName("employee_pin") val employeePin: String? = null,
    @SerialName("device_token") val deviceToken: String? = null
)

@Serializable
data class CreateYagoReq(
    @SerialName("ride_date") val rideDate: String,
    @SerialName("shift_group") val shiftGroup: String,
    @SerialName("cars_needed") val carsNeeded: Int = 1,
    val note: String = ""
)

@Serializable
data class NoShowReq(
    @SerialName("booking_id") val bookingId: Int
)
