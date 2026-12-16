package kelompok.satu.raya_kitchen_mobile.ui.admin

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import com.android.volley.toolbox.StringRequest
import kelompok.satu.raya_kitchen_mobile.R
import kelompok.satu.raya_kitchen_mobile.databinding.ActivityAdminMasterBinding
import kelompok.satu.raya_kitchen_mobile.network.api.VolleySingleton
import kelompok.satu.raya_kitchen_mobile.ui.auth.LoginActivity
import kelompok.satu.raya_kitchen_mobile.utils.Constant
import kelompok.satu.raya_kitchen_mobile.utils.SessionManager

class AdminMasterActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAdminMasterBinding
    private lateinit var sessionManager: SessionManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAdminMasterBinding.inflate(layoutInflater)
        setContentView(binding.root)

        sessionManager = SessionManager(this)

        // Navigasi Bottom Menu (Hanya Kelola Pengiriman & Pantauan Dapur)
        binding.bottomNavAdmin.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_pengiriman -> {
                    binding.tvAdminTitle.text = "Operasional Kurir & Pengiriman"
                    binding.tvPlaceholder.visibility = View.GONE
                    loadFragment(KelolaPengirimanFragment())
                    true
                }
                R.id.nav_dapur -> {
                    binding.tvAdminTitle.text = "Pantauan Dapur"
                    binding.tvPlaceholder.visibility = View.GONE
                    loadFragment(PantauanDapurFragment())
                    true
                }
                else -> false
            }
        }

        // Default langsung membuka tab Kelola Pengiriman
        binding.bottomNavAdmin.selectedItemId = R.id.nav_pengiriman

        // Aksi Logout Admin
        binding.btnLogoutAdmin.setOnClickListener {
            logoutAdmin()
        }
    }

    private fun loadFragment(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.adminFragmentContainer, fragment)
            .commit()
    }

    private fun logoutAdmin() {
        val url = Constant.BASE_URL + "auth/admin/logout"
        val token = sessionManager.getToken() ?: ""

        val request = object : StringRequest(Method.POST, url,
            { selesaiLogout() },
            { selesaiLogout() }
        ) {
            override fun getHeaders(): MutableMap<String, String> {
                val headers = HashMap<String, String>()
                headers["ngrok-skip-browser-warning"] = "69420"
                headers["Accept"] = "application/json"
                headers["Authorization"] = "Bearer $token"
                return headers
            }
        }
        VolleySingleton.getInstance(this).addToRequestQueue(request)
    }

    private fun selesaiLogout() {
        sessionManager.clearSession()
        Toast.makeText(this, "Berhasil logout", Toast.LENGTH_SHORT).show()
        val intent = Intent(this, LoginActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }
}