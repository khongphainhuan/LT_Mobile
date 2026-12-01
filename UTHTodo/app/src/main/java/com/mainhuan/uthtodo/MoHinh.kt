package com.mainhuan.uthtodo

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import java.util.Calendar

// Nhóm công việc: mỗi nhóm có tên và màu riêng
enum class NhomViec(val ten: String, val mauNen: Color, val mauChu: Color) {
    HOC_TAP("Học tập", Color(0xFFE0E7FF), Color(0xFF2F5BEA)),
    CUOC_SONG("Cuộc sống", Color(0xFFFFEDD5), Color(0xFFC2410C))
}

// Mức ưu tiên của công việc
enum class MucUuTien(val ten: String) {
    THAP("Thấp"),
    VUA("Vừa"),
    CAO("Cao")
}

// Kiểu giao diện trong phần Cài đặt
enum class GiaoDien(val ten: String) {
    SANG("Sáng"),
    TOI("Tối"),
    TU_DONG("Tự động")
}

// Một việc nhỏ bên trong công việc (checklist)
class ViecNho(val ten: String, daXong: Boolean = false) {
    var daXong by mutableStateOf(daXong)
}

// Một công việc. Các thuộc tính dùng mutableStateOf để giao diện tự cập nhật khi sửa.
class CongViec(
    val id: Int,
    ten: String,
    ghiChu: String,
    nhom: NhomViec,
    ngay: String,
    gio: String,
    nhacNho: Boolean,
    uuTien: MucUuTien,
    daXong: Boolean = false
) {
    var ten by mutableStateOf(ten)
    var ghiChu by mutableStateOf(ghiChu)
    var nhom by mutableStateOf(nhom)
    var ngay by mutableStateOf(ngay)       // lưu dạng "dd/MM/yyyy", ví dụ "23/11/2026"
    var gio by mutableStateOf(gio)
    var nhacNho by mutableStateOf(nhacNho)
    var uuTien by mutableStateOf(uuTien)
    var daXong by mutableStateOf(daXong)
    var ngayXong by mutableStateOf<Long?>(null)   // thời điểm bấm hoàn thành, dùng cho biểu đồ tuần
    val dsViecNho = mutableStateListOf<ViecNho>()

    fun thoiGian(): String = "${nhanNgay(ngay)}, $gio"

    fun laHomNay(): Boolean = ngay == ngayHomNay()

    // Đổi ngày + giờ thành mốc thời gian (mili giây) để hẹn giờ nhắc
    fun hanChot(): Long? {
        val phanNgay = ngay.split("/")
        val phanGio = gio.split(":")
        if (phanNgay.size != 3 || phanGio.size != 2) return null
        val lich = Calendar.getInstance()
        lich.set(phanNgay[2].toInt(), phanNgay[1].toInt() - 1, phanNgay[0].toInt(), phanGio[0].toInt(), phanGio[1].toInt(), 0)
        lich.set(Calendar.MILLISECOND, 0)
        return lich.timeInMillis
    }

    fun laGap(): Boolean = uuTien == MucUuTien.CAO && !daXong

    fun soViecNhoXong(): Int = dsViecNho.count { it.daXong }

    fun doiTrangThai() {
        daXong = !daXong
        ngayXong = if (daXong) System.currentTimeMillis() else null
    }

    fun themViecNho(tenViec: String) {
        if (tenViec.isNotBlank()) dsViecNho.add(ViecNho(tenViec.trim()))
    }
}

// Người dùng đang đăng nhập (lấy từ Firebase Authentication)
class NguoiDung(
    val ten: String,
    val email: String,
    val lienKetGoogle: Boolean,
    val laKhach: Boolean = false
) {
    // "Minh Anh" -> "MA"
    fun chuVietTat(): String {
        val cacTu = ten.trim().split(" ").filter { it.isNotEmpty() }
        return if (cacTu.size >= 2) "${cacTu[0][0]}${cacTu[1][0]}".uppercase()
        else ten.take(2).uppercase()
    }
}

// Các lựa chọn trong màn Cài đặt
class CaiDatApp {
    var giaoDien by mutableStateOf(GiaoDien.SANG)
    var mauChuDao by mutableStateOf(Color(0xFF2F5BEA))
    var coChu by mutableStateOf(1f)
    var nhacViec by mutableStateOf(true)
    var amThanh by mutableStateOf(true)
    var tongKetCuoiNgay by mutableStateOf(false)
}

// Kho dữ liệu dùng chung cho cả app (object = chỉ có một bản duy nhất)
object KhoDuLieu {
    var nguoiDung by mutableStateOf<NguoiDung?>(null)
    var loiDongVien by mutableStateOf("Bắt đầu từ việc nhỏ nhất nhé.")   // lấy từ Remote Config
    val caiDat = CaiDatApp()
    val dsCongViec = mutableStateListOf<CongViec>()
    val dsMauChuDao = listOf(
        Color(0xFF2F5BEA),
        Color(0xFF16A34A),
        Color(0xFFC2410C),
        Color(0xFF7C3AED)
    )

    // Mọi thay đổi đều đi qua các hàm dưới đây để lưu lên Firestore

    fun themCongViec(
        ten: String, ghiChu: String, nhom: NhomViec, ngay: String,
        gio: String, nhacNho: Boolean, uuTien: MucUuTien, daXong: Boolean = false
    ): CongViec {
        val idMoi = (dsCongViec.maxOfOrNull { it.id } ?: 0) + 1
        val cv = CongViec(idMoi, ten, ghiChu, nhom, ngay, gio, nhacNho, uuTien, daXong)
        if (daXong) cv.ngayXong = System.currentTimeMillis()
        dsCongViec.add(cv)
        DichVuFirebase.luuCongViec(cv)
        NhacViec.capNhat(cv)
        DichVuFirebase.ghiSuKien("them_cong_viec", ten)
        return cv
    }

    fun capNhat(cv: CongViec) {
        DichVuFirebase.luuCongViec(cv)
        NhacViec.capNhat(cv)
    }

    fun doiTrangThai(cv: CongViec) {
        cv.doiTrangThai()
        capNhat(cv)
        if (cv.daXong) DichVuFirebase.ghiSuKien("hoan_thanh_cong_viec", cv.ten)
    }

    fun timTheoId(id: Int): CongViec? = dsCongViec.find { it.id == id }

    fun xoa(cv: CongViec) {
        cv.nhacNho = false
        NhacViec.capNhat(cv)   // hủy lời nhắc của việc này
        dsCongViec.remove(cv)
        DichVuFirebase.xoaCongViec(cv)
    }

    fun soViecXong(): Int = dsCongViec.count { it.daXong }

    fun soViecConLai(nhom: NhomViec): Int = dsCongViec.count { it.nhom == nhom && !it.daXong }

    // Số việc hoàn thành trong từng ngày của tuần này (T2..CN) để vẽ biểu đồ
    fun viecXongTrongTuan(): List<Int> {
        val ketQua = MutableList(7) { 0 }
        val dauTuan = Calendar.getInstance()
        dauTuan.firstDayOfWeek = Calendar.MONDAY
        dauTuan.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
        dauTuan.set(Calendar.HOUR_OF_DAY, 0)
        dauTuan.set(Calendar.MINUTE, 0)
        dauTuan.set(Calendar.SECOND, 0)
        dauTuan.set(Calendar.MILLISECOND, 0)
        val motTuan = 7L * 24 * 60 * 60 * 1000

        for (cv in dsCongViec) {
            val luc = cv.ngayXong ?: continue
            if (!cv.daXong || luc < dauTuan.timeInMillis || luc >= dauTuan.timeInMillis + motTuan) continue
            val lich = Calendar.getInstance()
            lich.timeInMillis = luc
            val thu = lich.get(Calendar.DAY_OF_WEEK)
            val viTri = if (thu == Calendar.SUNDAY) 6 else thu - 2
            ketQua[viTri]++
        }
        return ketQua
    }

    // Gọi khi người dùng mới đăng nhập lần đầu và chưa có công việc nào
    fun taoDuLieuMau() {
        val homNay = ngayHomNay()
        val baiTap = themCongViec(
            "Nộp bài tập Lập trình di động",
            "Nộp file .zip lên hệ thống của trường. Nhớ kèm ảnh chụp màn hình app chạy trên máy ảo.",
            NhomViec.HOC_TAP, homNay, "09:00", true, MucUuTien.CAO
        )
        baiTap.dsViecNho.add(ViecNho("Hoàn thiện màn hình đăng nhập", true))
        baiTap.dsViecNho.add(ViecNho("Chụp ảnh màn hình app", true))
        baiTap.dsViecNho.add(ViecNho("Nén file và nộp bài"))
        capNhat(baiTap)

        themCongViec("Ôn chương 3 – Cấu trúc dữ liệu", "", NhomViec.HOC_TAP, homNay, "14:00", true, MucUuTien.VUA)
        themCongViec("Đi chợ mua đồ cho tuần", "", NhomViec.CUOC_SONG, homNay, "17:30", false, MucUuTien.VUA)
        themCongViec("Họp nhóm đồ án", "", NhomViec.HOC_TAP, "Thứ Năm", "20:00", true, MucUuTien.VUA)
        themCongViec("Tập thể dục 30 phút", "", NhomViec.CUOC_SONG, homNay, "06:30", false, MucUuTien.THAP, daXong = true)
        themCongViec("Đọc 20 trang sách", "", NhomViec.CUOC_SONG, homNay, "21:00", false, MucUuTien.THAP, daXong = true)
        themCongViec("Xem lại bài giảng tuần 4", "", NhomViec.HOC_TAP, homNay, "08:00", false, MucUuTien.VUA, daXong = true)
    }
}

// Dùng Calendar thay vì java.time để chạy được trên Android 7 (minSdk 24)

fun tenThu(lich: Calendar): String {
    return when (lich.get(Calendar.DAY_OF_WEEK)) {
        Calendar.MONDAY -> "Thứ Hai"
        Calendar.TUESDAY -> "Thứ Ba"
        Calendar.WEDNESDAY -> "Thứ Tư"
        Calendar.THURSDAY -> "Thứ Năm"
        Calendar.FRIDAY -> "Thứ Sáu"
        Calendar.SATURDAY -> "Thứ Bảy"
        else -> "Chủ Nhật"
    }
}

// Ví dụ: "Thứ Ba, 20 tháng 10"
fun homNayDayDu(): String {
    val lich = Calendar.getInstance()
    return "${tenThu(lich)}, ${lich.get(Calendar.DAY_OF_MONTH)} tháng ${lich.get(Calendar.MONTH) + 1}"
}

// Ngày được lưu dạng "dd/MM/yyyy" để hôm sau mở app vẫn đúng ngày
fun ngayThanhChu(lich: Calendar): String {
    val ngay = lich.get(Calendar.DAY_OF_MONTH)
    val thang = lich.get(Calendar.MONTH) + 1
    val nam = lich.get(Calendar.YEAR)
    return String.format("%02d/%02d/%d", ngay, thang, nam)
}

fun ngayHomNay(): String = ngayThanhChu(Calendar.getInstance())

// Đổi "23/11/2026" thành chữ dễ đọc: "Hôm nay", "Ngày mai", "Thứ Năm, 26/11"...
fun nhanNgay(ngay: String): String {
    for (i in -1..6) {
        val lich = Calendar.getInstance()
        lich.add(Calendar.DAY_OF_MONTH, i)
        if (ngayThanhChu(lich) == ngay) {
            return when (i) {
                -1 -> "Hôm qua"
                0 -> "Hôm nay"
                1 -> "Ngày mai"
                else -> "${tenThu(lich)}, ${lich.get(Calendar.DAY_OF_MONTH)}/${lich.get(Calendar.MONTH) + 1}"
            }
        }
    }
    return ngay
}

// 7 ngày tới để chọn khi thêm việc (hiển thị bằng nhanNgay)
fun dsNgayChon(): List<String> {
    val ketQua = mutableListOf<String>()
    for (i in 0..6) {
        val lich = Calendar.getInstance()
        lich.add(Calendar.DAY_OF_MONTH, i)
        ketQua.add(ngayThanhChu(lich))
    }
    return ketQua
}

val dsGioChon = listOf("06:30", "08:00", "09:00", "14:00", "17:30", "19:00", "20:00", "21:00")
