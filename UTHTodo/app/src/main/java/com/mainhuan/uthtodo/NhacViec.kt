package com.mainhuan.uthtodo

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

// Hẹn giờ nhắc việc trước hạn chót 15 phút bằng AlarmManager.
// Tới giờ, Android gọi BoNhanNhacViec để hiện thông báo (dùng chung hàm hienThongBao).
object NhacViec {
    private const val NHAC_TRUOC = 15L * 60 * 1000   // 15 phút
    private var appContext: Context? = null

    fun khoiTao(context: Context) {
        appContext = context.applicationContext
    }

    // Gọi mỗi khi công việc thay đổi: cần nhắc thì hẹn giờ, không thì hủy
    fun capNhat(cv: CongViec) {
        val context = appContext ?: return
        huy(context, cv)

        val hanChot = cv.hanChot() ?: return
        val lucNhac = hanChot - NHAC_TRUOC
        if (!cv.nhacNho || cv.daXong || !KhoDuLieu.caiDat.nhacViec) return
        if (lucNhac <= System.currentTimeMillis()) return

        val boHenGio = context.getSystemService(AlarmManager::class.java)
        boHenGio.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, lucNhac, taoLenhNhac(context, cv))
    }

    fun capNhatTatCa(ds: List<CongViec>) {
        for (cv in ds) capNhat(cv)
    }

    fun huyTatCa(ds: List<CongViec>) {
        val context = appContext ?: return
        for (cv in ds) huy(context, cv)
    }

    private fun huy(context: Context, cv: CongViec) {
        val boHenGio = context.getSystemService(AlarmManager::class.java)
        boHenGio.cancel(taoLenhNhac(context, cv))
    }

    // Mỗi công việc dùng id của nó làm mã riêng để hủy/hẹn lại đúng việc đó
    private fun taoLenhNhac(context: Context, cv: CongViec): PendingIntent {
        val intent = Intent(context, BoNhanNhacViec::class.java)
        intent.putExtra("ten", cv.ten)
        intent.putExtra("gio", cv.gio)
        return PendingIntent.getBroadcast(
            context,
            cv.id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

class BoNhanNhacViec : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val ten = intent.getStringExtra("ten") ?: "Công việc"
        val gio = intent.getStringExtra("gio") ?: ""
        hienThongBao(context, "Sắp tới hạn: $ten", "Hạn chót lúc $gio, còn 15 phút nữa.")
    }
}
