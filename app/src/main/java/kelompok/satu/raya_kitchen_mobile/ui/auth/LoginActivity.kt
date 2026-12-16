package kelompok.satu.raya_kitchen_mobile.ui.auth

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.android.volley.Response
import com.android.volley.toolbox.StringRequest
import kelompok.satu.raya_kitchen_mobile.databinding.ActivityLoginBinding
import kelompok.satu.raya_kitchen_mobile.network.api.VolleySingleton
import kelompok.satu.raya_kitchen_mobile.ui.admin.AdminMasterActivity
import kelompok.satu.raya_kitchen_mobile.ui.pembeli.MasterActivity
import kelompok.satu.raya_kitchen_mobile.utils.Constant
import kelompok.satu.raya_kitchen_mobile.utils.SessionManager
import org.json.JSONObject

class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding
    private var isPasswordVisible = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val sessionManager = SessionManager(this)
        if (sessionManager.isLoggedIn()) {
            val targetActivity = if (sessionManager.getRole().equals("admin", ignoreCase = true)) {
                AdminMasterActivity::class.java
            } else {
                MasterActivity::class.java
            }
            startActivity(Intent(this, targetActivity))
            finish()
            return
        }

        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Tampilkan kembali tombol daftar untuk pelanggan
        binding.tvToRegister.visibility = View.VISIBLE

        // Pancing Cookie CSRF ke Laravel (karena pakai middleware web)
        pancingCsrfCookie()

        binding.ivTogglePasswordLogin.setOnClickListener {
            isPasswordVisible = !isPasswordVisible
            togglePasswordVisibility(binding.etPasswordLogin, binding.ivTogglePasswordLogin, isPasswordVisible)
        }

        binding.btnLogin.setOnClickListener {
            mulaiLogin()
        }
    }

    private fun pancingCsrfCookie() {
        val url = Constant.BASE_URL.replace("api/", "")
        val request = object : StringRequest(Method.GET, url, {}, {}) {
            override fun getHeaders(): MutableMap<String, String> {
                return hashMapOf("ngrok-skip-browser-warning" to "69420")
            }
        }
        VolleySingleton.getInstance(this).addToRequestQueue(request)
    }

    private fun togglePasswordVisibility(
        editText: android.widget.EditText,
        icon: android.widget.ImageView,
        isVisible: Boolean
    ) {
        if (isVisible) {
            editText.inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            icon.alpha = 1.0f
        } else {
            editText.inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            icon.alpha = 0.5f
        }
        editText.setSelection(editText.text.length)
    }

    private fun mulaiLogin() {
        var loginInput = binding.etWhatsappLogin.text.toString().trim()
        val pass = binding.etPasswordLogin.text.toString()

        if (loginInput.isEmpty() || pass.isEmpty()) {
            Toast.makeText(this, "Nomor WA dan Password wajib diisi!", Toast.LENGTH_SHORT).show()
            return
        }

        // Ubah otomatis awalan 08 menjadi 628 agar cocok dengan format database
        if (loginInput.startsWith("08")) {
            loginInput = "62" + loginInput.substring(1)
        }

        binding.btnLogin.isEnabled = false
        binding.btnLogin.text = "Mengecek..."

        // Coba endpoint login pelanggan terlebih dahulu; jika ditolak (bukan pelanggan), coba endpoint admin
        kirimRequestLogin(
            url = Constant.BASE_URL + "auth/login",
            loginInput = loginInput,
            pass = pass,
            fallbackToAdmin = true
        )
    }

    private fun kirimRequestLogin(
        url: String,
        loginInput: String,
        pass: String,
        fallbackToAdmin: Boolean
    ) {
        val stringRequest = object : StringRequest(Method.POST, url,
            Response.Listener { response ->
                binding.btnLogin.isEnabled = true
                binding.btnLogin.text = "Masuk"
                try {
                    val jsonObject = JSONObject(response)
                    val isSuccess = jsonObject.optString("status") == "success" || jsonObject.optBoolean("success", false)

                    if (isSuccess) {
                        val token = jsonObject.optString("token", jsonObject.optString("access_token", ""))
                        val dataUser = jsonObject.optJSONObject("data") ?: jsonObject.optJSONObject("user")
                        val nama = dataUser?.optString("name", "User") ?: "User"
                        val kontak = dataUser?.optString("whatsapp_number", loginInput) ?: loginInput
                        val defaultRole = if (fallbackToAdmin) "pelanggan" else "admin"
                        val role = dataUser?.optString("role", defaultRole) ?: defaultRole

                        SessionManager(this).createLoginSession(token, nama, kontak, role)
                        Toast.makeText(this, "Berhasil login sebagai $nama ($role)!", Toast.LENGTH_SHORT).show()

                        val targetActivity = if (role.equals("admin", ignoreCase = true)) {
                            AdminMasterActivity::class.java
                        } else {
                            MasterActivity::class.java
                        }
                        startActivity(Intent(this, targetActivity))
                        finish()
                    } else if (fallbackToAdmin) {
                        kirimRequestLogin(Constant.BASE_URL + "auth/admin/login", loginInput, pass, false)
                    } else {
                        Toast.makeText(this, jsonObject.optString("message", "Login gagal"), Toast.LENGTH_SHORT).show()
                    }
                } catch (e: Exception) {
                    Toast.makeText(this, "Error memproses data server", Toast.LENGTH_SHORT).show()
                }
            },
            Response.ErrorListener { error ->
                val networkResponse = error.networkResponse
                // Jika endpoint pelanggan gagal (401/403/404), otomatis coba endpoint admin
                if (fallbackToAdmin && networkResponse != null && networkResponse.statusCode in listOf(401, 403, 404)) {
                    kirimRequestLogin(Constant.BASE_URL + "auth/admin/login", loginInput, pass, false)
                    return@ErrorListener
                }

                binding.btnLogin.isEnabled = true
                binding.btnLogin.text = "Masuk"

                if (networkResponse != null && networkResponse.data != null) {
                    try {
                        val errorJson = JSONObject(String(networkResponse.data))
                        Toast.makeText(this, errorJson.optString("message", "Gagal Login"), Toast.LENGTH_SHORT).show()
                    } catch (e: Exception) {
                        Toast.makeText(this, "Gagal Login (${networkResponse.statusCode})", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    Toast.makeText(this, "Gagal konek ke server", Toast.LENGTH_SHORT).show()
                }
            }
        ) {
            override fun getParams(): MutableMap<String, String> {
                return hashMapOf(
                    "whatsapp_number" to loginInput,
                    "password" to pass
                )
            }

            override fun getHeaders(): MutableMap<String, String> {
                val headers = HashMap<String, String>()
                headers["ngrok-skip-browser-warning"] = "69420"
                headers["Accept"] = "application/json"
                val csrfToken = VolleySingleton.getInstance(applicationContext).getCsrfToken()
                if (csrfToken.isNotEmpty()) headers["X-XSRF-TOKEN"] = csrfToken
                return headers
            }
        }
        VolleySingleton.getInstance(this).addToRequestQueue(stringRequest)
    }
}