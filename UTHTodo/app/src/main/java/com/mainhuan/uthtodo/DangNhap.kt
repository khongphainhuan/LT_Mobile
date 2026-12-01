package com.mainhuan.uthtodo

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.launch

@Composable
fun ManHinhDangNhap(onThanhCong: () -> Unit) {
    val context = LocalContext.current
    val phamVi = rememberCoroutineScope()
    val mauChinh = MaterialTheme.colorScheme.primary
    val mauPhu = MaterialTheme.colorScheme.onSurfaceVariant
    val mauDo = Color(0xFFDC2626)

    var email by remember { mutableStateOf("") }
    var matKhau by remember { mutableStateOf("") }
    var nhapLaiMatKhau by remember { mutableStateOf("") }
    var cheDoDangKy by remember { mutableStateOf(false) }
    var dangXuLy by remember { mutableStateOf(false) }
    var loi by remember { mutableStateOf<String?>(null) }

    // Dùng chung cho mọi cách đăng nhập: null = thành công
    fun xuLyKetQua(ketQua: String?) {
        dangXuLy = false
        if (ketQua == null) {
            Toast.makeText(context, "Đăng nhập thành công!", Toast.LENGTH_SHORT).show()
            onThanhCong()
        } else {
            loi = ketQua
            Toast.makeText(context, ketQua, Toast.LENGTH_LONG).show()
        }
    }

    fun dangNhapEmail() {
        loi = when {
            email.isBlank() || matKhau.isBlank() -> "Vui lòng nhập email và mật khẩu."
            cheDoDangKy && matKhau.length < 6 -> "Mật khẩu cần ít nhất 6 ký tự."
            cheDoDangKy && matKhau != nhapLaiMatKhau -> "Mật khẩu nhập lại không khớp."
            else -> null
        }
        if (loi != null) return

        dangXuLy = true
        if (cheDoDangKy) {
            DichVuFirebase.dangKyEmail(email.trim(), matKhau) { xuLyKetQua(it) }
        } else {
            DichVuFirebase.dangNhapEmail(email.trim(), matKhau) { xuLyKetQua(it) }
        }
    }

    fun quenMatKhau() {
        if (email.isBlank()) {
            loi = "Nhập email ở trên rồi bấm lại \"Quên mật khẩu?\"."
            return
        }
        DichVuFirebase.guiEmailDatLaiMatKhau(email.trim()) { ketQua ->
            if (ketQua == null) {
                loi = null
                Toast.makeText(context, "Đã gửi email đặt lại mật khẩu, hãy kiểm tra hộp thư.", Toast.LENGTH_LONG).show()
            } else {
                loi = ketQua
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp)
    ) {
        Spacer(modifier = Modifier.height(24.dp))
        BieuTuongApp(kichThuoc = 64.dp, nen = mauChinh, mau = Color.White)
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            if (cheDoDangKy) "Tạo tài khoản\nUTH Todo" else "Chào mừng đến với\nUTH Todo",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 34.sp
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            "Đăng nhập để lưu công việc và đồng bộ trên mọi thiết bị của bạn.",
            fontSize = 14.sp,
            color = mauPhu
        )

        Spacer(modifier = Modifier.height(24.dp))

        OutlinedButton(
            onClick = {
                loi = null
                dangXuLy = true
                phamVi.launch {
                    val ketQua = layIdTokenGoogle(context)
                    if (ketQua.startsWith("LOI:")) {
                        xuLyKetQua(ketQua.removePrefix("LOI:"))
                    } else {
                        DichVuFirebase.dangNhapGoogle(ketQua) { xuLyKetQua(it) }
                    }
                }
            },
            enabled = !dangXuLy,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .background(Color.White, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text("G", color = Color(0xFF4285F4), fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text("Tiếp tục với Google", fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface)
        }

        Row(
            modifier = Modifier.padding(vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HorizontalDivider(modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.outline)
            Text("hoặc dùng email", fontSize = 12.sp, color = mauPhu, modifier = Modifier.padding(horizontal = 10.dp))
            HorizontalDivider(modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.outline)
        }

        OutlinedTextField(
            value = email,
            onValueChange = { email = it; loi = null },
            label = { Text("Email") },
            leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(
            value = matKhau,
            onValueChange = { matKhau = it; loi = null },
            label = { Text("Mật khẩu") },
            leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )
        if (cheDoDangKy) {
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = nhapLaiMatKhau,
                onValueChange = { nhapLaiMatKhau = it; loi = null },
                label = { Text("Nhập lại mật khẩu") },
                leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            TextButton(onClick = { quenMatKhau() }, modifier = Modifier.align(Alignment.End)) {
                Text("Quên mật khẩu?", color = mauChinh)
            }
        }

        // Thông báo lỗi màu đỏ
        if (loi != null) {
            Text(loi ?: "", color = mauDo, fontSize = 13.sp, modifier = Modifier.padding(vertical = 6.dp))
        }

        Spacer(modifier = Modifier.height(8.dp))
        Button(
            onClick = { dangNhapEmail() },
            enabled = !dangXuLy,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(12.dp)
        ) {
            if (dangXuLy) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
            } else {
                Text(if (cheDoDangKy) "Tạo tài khoản" else "Đăng nhập", fontSize = 16.sp)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(if (cheDoDangKy) "Đã có tài khoản?" else "Chưa có tài khoản?", fontSize = 14.sp, color = mauPhu)
            TextButton(onClick = {
                cheDoDangKy = !cheDoDangKy
                loi = null
            }) {
                Text(if (cheDoDangKy) "Đăng nhập" else "Đăng ký", color = mauChinh, fontWeight = FontWeight.SemiBold)
            }
        }

        TextButton(
            onClick = {
                loi = null
                dangXuLy = true
                DichVuFirebase.dangNhapKhach { xuLyKetQua(it) }
            },
            enabled = !dangXuLy,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Dùng thử không cần tài khoản", color = mauChinh, fontWeight = FontWeight.SemiBold)
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            "Khi tiếp tục, bạn đồng ý với Điều khoản sử dụng và Chính sách quyền riêng tư của UTH Todo.",
            fontSize = 11.sp,
            color = mauPhu,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

// Mở hộp chọn tài khoản Google của điện thoại (Credential Manager).
// Trả về idToken nếu chọn được, hoặc chuỗi bắt đầu bằng "LOI:" nếu có lỗi.
suspend fun layIdTokenGoogle(context: Context): String {
    return try {
        val tuyChonGoogle = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            // default_web_client_id do plugin google-services tự tạo từ file google-services.json
            .setServerClientId(context.getString(R.string.default_web_client_id))
            .build()
        val yeuCau = GetCredentialRequest.Builder()
            .addCredentialOption(tuyChonGoogle)
            .build()

        val ketQua = CredentialManager.create(context).getCredential(context, yeuCau)
        val thongTin = ketQua.credential
        if (thongTin is CustomCredential && thongTin.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            GoogleIdTokenCredential.createFrom(thongTin.data).idToken
        } else {
            "LOI:Không lấy được tài khoản Google."
        }
    } catch (e: GetCredentialCancellationException) {
        "LOI:Bạn đã hủy đăng nhập Google."
    } catch (e: NoCredentialException) {
        "LOI:Máy chưa có tài khoản Google nào. Hãy thêm tài khoản trong Cài đặt của điện thoại."
    } catch (e: Exception) {
        "LOI:Không đăng nhập được Google: ${e.message}"
    }
}
