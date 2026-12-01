package com.mainhuan.uthtodo

import android.content.Context
import android.os.Bundle
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfigSettings

// Gom mọi thứ liên quan tới Firebase vào một chỗ để các màn hình gọi cho gọn.
// Các hàm đăng nhập trả kết quả qua callback: null = thành công, còn lại là câu báo lỗi.
object DichVuFirebase {
    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()
    private var analytics: FirebaseAnalytics? = null
    private var langNgheCongViec: ListenerRegistration? = null

    fun khoiTao(context: Context) {
        analytics = FirebaseAnalytics.getInstance(context)
    }

    // ---------------- Authentication ----------------

    fun dangNhapEmail(email: String, matKhau: String, xong: (String?) -> Unit) {
        auth.signInWithEmailAndPassword(email, matKhau)
            .addOnSuccessListener {
                sauKhiDangNhap("email")
                xong(null)
            }
            .addOnFailureListener { xong(dichLoi(it)) }
    }

    fun dangKyEmail(email: String, matKhau: String, xong: (String?) -> Unit) {
        auth.createUserWithEmailAndPassword(email, matKhau)
            .addOnSuccessListener {
                sauKhiDangNhap("email")
                xong(null)
            }
            .addOnFailureListener { xong(dichLoi(it)) }
    }

    // idToken lấy từ tài khoản Google người dùng chọn (xem DangNhap.kt)
    fun dangNhapGoogle(idToken: String, xong: (String?) -> Unit) {
        val thongTin = GoogleAuthProvider.getCredential(idToken, null)
        auth.signInWithCredential(thongTin)
            .addOnSuccessListener {
                sauKhiDangNhap("google")
                xong(null)
            }
            .addOnFailureListener { xong(dichLoi(it)) }
    }

    // Nút "Dùng thử không cần tài khoản": Firebase tạo một tài khoản ẩn danh
    fun dangNhapKhach(xong: (String?) -> Unit) {
        auth.signInAnonymously()
            .addOnSuccessListener {
                sauKhiDangNhap("khach")
                xong(null)
            }
            .addOnFailureListener { xong(dichLoi(it)) }
    }

    fun guiEmailDatLaiMatKhau(email: String, xong: (String?) -> Unit) {
        auth.sendPasswordResetEmail(email)
            .addOnSuccessListener { xong(null) }
            .addOnFailureListener { xong(dichLoi(it)) }
    }

    // Mở app lại mà vẫn còn phiên đăng nhập cũ thì vào thẳng trang chủ
    fun khoiPhucPhien(): Boolean {
        val user = auth.currentUser ?: return false
        KhoDuLieu.nguoiDung = chuyenThanhNguoiDung(user)
        batDauDongBo(user.uid)
        return true
    }

    fun dangXuat() {
        langNgheCongViec?.remove()
        langNgheCongViec = null
        NhacViec.huyTatCa(KhoDuLieu.dsCongViec)
        auth.signOut()
        KhoDuLieu.nguoiDung = null
        KhoDuLieu.dsCongViec.clear()
    }

    private fun sauKhiDangNhap(cachDangNhap: String) {
        val user = auth.currentUser ?: return
        KhoDuLieu.nguoiDung = chuyenThanhNguoiDung(user)

        // Analytics: ghi lại sự kiện đăng nhập và cách đăng nhập
        val thamSo = Bundle()
        thamSo.putString(FirebaseAnalytics.Param.METHOD, cachDangNhap)
        analytics?.logEvent(FirebaseAnalytics.Event.LOGIN, thamSo)

        // Crashlytics: gắn mã người dùng để biết lỗi xảy ra với ai
        FirebaseCrashlytics.getInstance().setUserId(user.uid)

        // Firestore: lưu thông tin người dùng
        val thongTin = mapOf(
            "ten" to (KhoDuLieu.nguoiDung?.ten ?: ""),
            "email" to (user.email ?: ""),
            "lanDangNhapCuoi" to System.currentTimeMillis()
        )
        db.collection("users").document(user.uid).set(thongTin, SetOptions.merge())

        // Cloud Messaging: lưu token của máy này để có thể gửi thông báo riêng
        FirebaseMessaging.getInstance().token.addOnSuccessListener { token -> luuTokenThongBao(token) }

        batDauDongBo(user.uid)
    }

    private fun chuyenThanhNguoiDung(user: FirebaseUser): NguoiDung {
        val laGoogle = user.providerData.any { it.providerId == "google.com" }
        val ten = when {
            user.isAnonymous -> "Khách"
            !user.displayName.isNullOrBlank() -> user.displayName!!
            !user.email.isNullOrBlank() -> user.email!!.substringBefore("@")
            else -> "Bạn"
        }
        return NguoiDung(ten, user.email ?: "", laGoogle, user.isAnonymous)
    }

    // Đổi mã lỗi của Firebase sang câu tiếng Việt dễ hiểu
    private fun dichLoi(e: Exception): String {
        if (e is FirebaseNetworkException) return "Không có kết nối mạng, hãy thử lại."
        val maLoi = (e as? FirebaseAuthException)?.errorCode ?: ""
        return when (maLoi) {
            "ERROR_INVALID_EMAIL" -> "Email không đúng định dạng."
            "ERROR_USER_NOT_FOUND", "ERROR_WRONG_PASSWORD", "ERROR_INVALID_CREDENTIAL" -> "Sai email hoặc mật khẩu."
            "ERROR_EMAIL_ALREADY_IN_USE" -> "Email này đã được đăng ký, hãy đăng nhập."
            "ERROR_WEAK_PASSWORD" -> "Mật khẩu quá yếu, cần ít nhất 6 ký tự."
            "ERROR_USER_DISABLED" -> "Tài khoản này đã bị khóa."
            "ERROR_TOO_MANY_REQUESTS" -> "Thử sai quá nhiều lần, hãy đợi một lúc."
            "ERROR_OPERATION_NOT_ALLOWED" -> "Cách đăng nhập này chưa được bật trong Firebase Console."
            else -> e.message ?: "Có lỗi xảy ra, hãy thử lại."
        }
    }

    // ---------------- Firestore: lưu công việc ----------------
    // Mỗi người dùng có danh sách riêng: users/{uid}/tasks/{id}

    private fun bangCongViec() = auth.currentUser?.let {
        db.collection("users").document(it.uid).collection("tasks")
    }

    // Lắng nghe thay đổi: thêm/sửa/xóa ở đâu thì danh sách trong app tự cập nhật
    private fun batDauDongBo(uid: String) {
        langNgheCongViec?.remove()
        var daKiemTraLanDau = false
        langNgheCongViec = db.collection("users").document(uid).collection("tasks")
            .addSnapshotListener { ketQua, loi ->
                if (loi != null || ketQua == null) return@addSnapshotListener

                // Lần đầu đăng nhập, danh sách trống -> tạo vài công việc mẫu
                if (!daKiemTraLanDau && !ketQua.metadata.isFromCache) {
                    daKiemTraLanDau = true
                    if (ketQua.isEmpty) {
                        KhoDuLieu.taoDuLieuMau()
                        return@addSnapshotListener
                    }
                }

                val ds = ketQua.documents.mapNotNull { docThanhCongViec(it) }.sortedBy { it.id }
                KhoDuLieu.dsCongViec.clear()
                KhoDuLieu.dsCongViec.addAll(ds)
                NhacViec.capNhatTatCa(ds)   // mở lại app thì hẹn lại giờ nhắc
            }
    }

    fun luuCongViec(cv: CongViec) {
        bangCongViec()?.document(cv.id.toString())?.set(congViecThanhMap(cv))
    }

    fun xoaCongViec(cv: CongViec) {
        bangCongViec()?.document(cv.id.toString())?.delete()
    }

    private fun congViecThanhMap(cv: CongViec): Map<String, Any?> {
        val dsViecNho = cv.dsViecNho.map { mapOf("ten" to it.ten, "daXong" to it.daXong) }
        return mapOf(
            "id" to cv.id,
            "ten" to cv.ten,
            "ghiChu" to cv.ghiChu,
            "nhom" to cv.nhom.name,
            "ngay" to cv.ngay,
            "gio" to cv.gio,
            "nhacNho" to cv.nhacNho,
            "uuTien" to cv.uuTien.name,
            "daXong" to cv.daXong,
            "ngayXong" to cv.ngayXong,
            "viecNho" to dsViecNho
        )
    }

    private fun docThanhCongViec(doc: DocumentSnapshot): CongViec? {
        val id = doc.getLong("id")?.toInt() ?: return null
        val nhom = NhomViec.entries.find { it.name == doc.getString("nhom") } ?: NhomViec.HOC_TAP
        val uuTien = MucUuTien.entries.find { it.name == doc.getString("uuTien") } ?: MucUuTien.VUA

        val cv = CongViec(
            id = id,
            ten = doc.getString("ten") ?: "",
            ghiChu = doc.getString("ghiChu") ?: "",
            nhom = nhom,
            ngay = doc.getString("ngay")?.takeIf { it.matches(Regex("\\d{2}/\\d{2}/\\d{4}")) } ?: ngayHomNay(),
            gio = doc.getString("gio") ?: "19:00",
            nhacNho = doc.getBoolean("nhacNho") ?: false,
            uuTien = uuTien,
            daXong = doc.getBoolean("daXong") ?: false
        )
        cv.ngayXong = doc.getLong("ngayXong")

        val dsViecNho = doc.get("viecNho") as? List<*> ?: emptyList<Any>()
        for (muc in dsViecNho) {
            val m = muc as? Map<*, *> ?: continue
            cv.dsViecNho.add(ViecNho(m["ten"] as? String ?: "", m["daXong"] as? Boolean ?: false))
        }
        return cv
    }

    // ---------------- Cloud Messaging ----------------

    fun luuTokenThongBao(token: String) {
        val uid = auth.currentUser?.uid ?: return
        db.collection("users").document(uid).set(mapOf("fcmToken" to token), SetOptions.merge())
    }

    // ---------------- Analytics ----------------

    fun ghiSuKien(tenSuKien: String, tenCongViec: String) {
        val thamSo = Bundle()
        thamSo.putString("ten_cong_viec", tenCongViec)
        analytics?.logEvent(tenSuKien, thamSo)
    }

    // ---------------- Remote Config ----------------
    // Câu động viên ở thẻ tiến độ trang chủ đổi được từ Firebase Console mà không cần sửa code

    fun taiCauHinhTuXa() {
        val cauHinh = FirebaseRemoteConfig.getInstance()
        val caiDat = FirebaseRemoteConfigSettings.Builder()
            .setMinimumFetchIntervalInSeconds(60)
            .build()
        cauHinh.setConfigSettingsAsync(caiDat)
        cauHinh.setDefaultsAsync(mapOf("loi_dong_vien" to KhoDuLieu.loiDongVien))
        cauHinh.fetchAndActivate().addOnCompleteListener {
            val chu = cauHinh.getString("loi_dong_vien")
            if (chu.isNotBlank()) KhoDuLieu.loiDongVien = chu
        }
    }
}
