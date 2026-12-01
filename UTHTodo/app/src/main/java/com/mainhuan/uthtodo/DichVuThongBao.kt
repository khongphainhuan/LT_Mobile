package com.mainhuan.uthtodo

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

// Nhận thông báo đẩy từ Firebase Cloud Messaging.
// Khi app đang tắt hoặc chạy nền, Android tự hiện thông báo.
// Khi app đang mở, hàm onMessageReceived được gọi nên phải tự hiện.
class DichVuThongBao : FirebaseMessagingService() {

    // Firebase cấp token mới cho máy -> lưu lên Firestore
    override fun onNewToken(token: String) {
        DichVuFirebase.luuTokenThongBao(token)
    }

    override fun onMessageReceived(tinNhan: RemoteMessage) {
        val tieuDe = tinNhan.notification?.title ?: tinNhan.data["title"] ?: "UTH Todo"
        val noiDung = tinNhan.notification?.body ?: tinNhan.data["body"] ?: "Bạn có thông báo mới."
        hienThongBao(this, tieuDe, noiDung)
    }
}

const val KENH_THONG_BAO = "uthtodo_thong_bao"

fun hienThongBao(context: Context, tieuDe: String, noiDung: String) {
    // Android 13 trở lên phải được người dùng cho phép mới hiện thông báo
    if (Build.VERSION.SDK_INT >= 33 &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    ) return

    val quanLy = context.getSystemService(NotificationManager::class.java)

    // Android 8 trở lên cần tạo "kênh" thông báo trước
    if (Build.VERSION.SDK_INT >= 26) {
        val kenh = NotificationChannel(KENH_THONG_BAO, "Thông báo UTH Todo", NotificationManager.IMPORTANCE_DEFAULT)
        quanLy.createNotificationChannel(kenh)
    }

    // Bấm vào thông báo thì mở app
    val moApp = PendingIntent.getActivity(
        context,
        0,
        Intent(context, MainActivity::class.java),
        PendingIntent.FLAG_IMMUTABLE
    )

    val thongBao = NotificationCompat.Builder(context, KENH_THONG_BAO)
        .setSmallIcon(R.drawable.ic_launcher_foreground)
        .setContentTitle(tieuDe)
        .setContentText(noiDung)
        .setContentIntent(moApp)
        .setAutoCancel(true)
        .build()

    quanLy.notify(System.currentTimeMillis().toInt(), thongBao)
}
