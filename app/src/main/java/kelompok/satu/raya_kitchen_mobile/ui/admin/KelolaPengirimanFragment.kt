package kelompok.satu.raya_kitchen_mobile.ui.admin

import android.app.AlertDialog
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.android.volley.Response
import com.android.volley.toolbox.StringRequest
import kelompok.satu.raya_kitchen_mobile.databinding.FragmentKelolaPengirimanBinding
import kelompok.satu.raya_kitchen_mobile.model.PengirimanModel
import kelompok.satu.raya_kitchen_mobile.network.api.VolleySingleton
import kelompok.satu.raya_kitchen_mobile.utils.Constant
import kelompok.satu.raya_kitchen_mobile.utils.SessionManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class KelolaPengirimanFragment : Fragment() {

    private var _binding: FragmentKelolaPengirimanBinding? = null
    private val binding get() = _binding!!

    private lateinit var adapter: PengirimanAdapter
    private var listInternal = mutableListOf<PengirimanModel>()
    private var listEkspedisi = mutableListOf<PengirimanModel>()
    private var listSelesai = mutableListOf<PengirimanModel>()

    private var currentMainTab = "internal"
    private var currentInternalFilter = "hari_ini"

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentKelolaPengirimanBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = PengirimanAdapter(
            list = emptyList(),
            onRuteClick = { order ->
                val intent = Intent(requireContext(), RouteTrackerActivity::class.java).apply {
                    putExtra("ORDER_ID", order.id)
                    putExtra("RECIPIENT", order.recipient)
                    putExtra("ADDRESS", order.address)
                    putExtra("WA", order.recipientWhatsapp)
                    putExtra("HAS_COORDS", order.latitude != null && order.longitude != null)
                    putExtra("DEST_LAT", order.latitude ?: 0.0)
                    putExtra("DEST_LNG", order.longitude ?: 0.0)
                    putExtra("REMAINING_AMOUNT", order.remainingAmount)
                    putExtra("ORDER_STATUS", order.orderStatus)
                }
                startActivity(intent)
            },
            onInputResiClick = { order ->
                showDialogInputResi(order)
            }
        )

        binding.rvPengiriman.layoutManager = LinearLayoutManager(requireContext())
        binding.rvPengiriman.adapter = adapter

        binding.btnTabInternal.setOnClickListener {
            currentMainTab = "internal"
            updateTabUI()
        }
        binding.btnTabEkspedisi.setOnClickListener {
            currentMainTab = "ekspedisi"
            updateTabUI()
        }

        binding.btnFilterHariIni.setOnClickListener {
            currentInternalFilter = "hari_ini"
            updateTabUI()
        }
        binding.btnFilterSemuaAktif.setOnClickListener {
            currentInternalFilter = "semua"
            updateTabUI()
        }
        binding.btnFilterSelesai.setOnClickListener {
            currentInternalFilter = "selesai"
            updateTabUI()
        }
    }

    override fun onResume() {
        super.onResume()
        fetchDataPengiriman()
    }

    private fun getTodayString(): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
    }

    private fun updateTabUI() {
        val today = getTodayString()
        val listHariIni = listInternal.filter { it.deliveryDate.startsWith(today) }

        binding.tvCountHariIni.text = listHariIni.size.toString()
        binding.tvCountAktif.text = listInternal.size.toString()
        binding.tvCountSelesai.text = listSelesai.size.toString()

        binding.btnTabInternal.text = "🚚 Kurir Internal (${listInternal.size})"
        binding.btnTabEkspedisi.text = "📦 Ekspedisi (${listEkspedisi.size})"

        binding.btnFilterHariIni.text = "🔥 Hari Ini (${listHariIni.size})"
        binding.btnFilterSemuaAktif.text = "📋 Semua (${listInternal.size})"
        binding.btnFilterSelesai.text = "✅ Selesai (${listSelesai.size})"

        if (currentMainTab == "internal") {
            binding.btnTabInternal.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#7E22CE"))
            binding.btnTabInternal.setTextColor(Color.WHITE)
            binding.btnTabEkspedisi.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#E5E7EB"))
            binding.btnTabEkspedisi.setTextColor(Color.parseColor("#374151"))

            binding.layoutSubFilterInternal.visibility = View.VISIBLE

            setFilterBtnStyle(binding.btnFilterHariIni, currentInternalFilter == "hari_ini", "#DC2626")
            setFilterBtnStyle(binding.btnFilterSemuaAktif, currentInternalFilter == "semua", "#7E22CE")
            setFilterBtnStyle(binding.btnFilterSelesai, currentInternalFilter == "selesai", "#059669")

            when (currentInternalFilter) {
                "hari_ini" -> tampilkanList(listHariIni, "Tidak ada jadwal pengantaran kurir untuk hari ini ($today).")
                "semua" -> tampilkanList(listInternal, "Semua pesanan kurir internal sudah selesai diantar.")
                "selesai" -> tampilkanList(listSelesai, "Belum ada pesanan yang berstatus selesai.")
            }
        } else {
            binding.btnTabEkspedisi.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#7E22CE"))
            binding.btnTabEkspedisi.setTextColor(Color.WHITE)
            binding.btnTabInternal.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#E5E7EB"))
            binding.btnTabInternal.setTextColor(Color.parseColor("#374151"))

            binding.layoutSubFilterInternal.visibility = View.GONE
            tampilkanList(listEkspedisi, "Tidak ada pesanan ekspedisi yang menunggu pengiriman.")
        }
    }

    private fun setFilterBtnStyle(btn: android.widget.Button, isActive: Boolean, activeColorHex: String) {
        if (isActive) {
            btn.backgroundTintList = ColorStateList.valueOf(Color.parseColor(activeColorHex))
            btn.setTextColor(Color.WHITE)
        } else {
            btn.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#E5E7EB"))
            btn.setTextColor(Color.parseColor("#374151"))
        }
    }

    private fun tampilkanList(data: List<PengirimanModel>, emptyMessage: String) {
        adapter.updateData(data)
        binding.tvEmptyState.text = emptyMessage
        binding.tvEmptyState.visibility = if (data.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun fetchDataPengiriman() {
        binding.progressBar.visibility = View.VISIBLE
        binding.tvEmptyState.visibility = View.GONE

        val url = Constant.BASE_URL + "admin/kelola-pengiriman"
        val token = SessionManager(requireContext()).getToken() ?: ""

        val request = object : StringRequest(Method.GET, url,
            Response.Listener { response ->
                if (_binding == null) return@Listener
                viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                    try {
                        val json = JSONObject(response)
                        val dataObj = json.getJSONObject("data")

                        val parsedInternal = parseOrderArray(dataObj.getJSONArray("internal"), "siap_diantar")
                        val parsedEkspedisi = parseOrderArray(dataObj.getJSONArray("ekspedisi"), "siap_dikirim")
                        val parsedSelesai = if (dataObj.has("selesai")) {
                            parseOrderArray(dataObj.getJSONArray("selesai"), "selesai")
                        } else {
                            mutableListOf()
                        }

                        withContext(Dispatchers.Main) {
                            if (_binding == null) return@withContext
                            binding.progressBar.visibility = View.GONE
                            listInternal = parsedInternal
                            listEkspedisi = parsedEkspedisi
                            listSelesai = parsedSelesai

                            val today = getTodayString()
                            if (currentInternalFilter == "hari_ini" &&
                                listInternal.none { it.deliveryDate.startsWith(today) } &&
                                listInternal.isNotEmpty()
                            ) {
                                currentInternalFilter = "semua"
                            }

                            updateTabUI()
                        }
                    } catch (e: Exception) {
                        withContext(Dispatchers.Main) {
                            if (_binding == null) return@withContext
                            binding.progressBar.visibility = View.GONE
                            Toast.makeText(requireContext(), "Gagal parsing data pengiriman", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            },
            Response.ErrorListener { error ->
                if (_binding == null) return@ErrorListener
                binding.progressBar.visibility = View.GONE
                val code = error.networkResponse?.statusCode ?: 0
                Toast.makeText(requireContext(), "Gagal memuat data ($code)", Toast.LENGTH_SHORT).show()
            }
        ) {
            override fun getHeaders(): MutableMap<String, String> = hashMapOf(
                "ngrok-skip-browser-warning" to "69420",
                "Accept" to "application/json",
                "Authorization" to "Bearer $token"
            )
        }
        VolleySingleton.getInstance(requireContext()).addToRequestQueue(request)
    }

    private fun parseOrderArray(arr: JSONArray, defaultOrderStatus: String): MutableList<PengirimanModel> {
        val result = mutableListOf<PengirimanModel>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val addrDetail = o.optJSONObject("address_detail")
            val lat = if (addrDetail != null && !addrDetail.isNull("latitude")) addrDetail.getDouble("latitude") else null
            val lng = if (addrDetail != null && !addrDetail.isNull("longitude")) addrDetail.getDouble("longitude") else null

            val itemsArr = o.optJSONArray("items") ?: JSONArray()
            val itemNames = mutableListOf<String>()
            for (j in 0 until itemsArr.length()) {
                val itObj = itemsArr.getJSONObject(j)
                val name = itObj.optString("name", "Roti")
                val qty = itObj.optInt("qty", 1)
                itemNames.add("$name (${qty}x)")
            }

            result.add(
                PengirimanModel(
                    id = o.optString("id", ""),
                    type = o.optString("type", "internal"),
                    courier = o.optString("courier", "-"),
                    shippingService = o.optString("shipping_service", "-"),
                    trackingNumber = if (o.isNull("tracking_number")) null else o.optString("tracking_number"),
                    courierStatus = o.optString("courier_status", "waiting_resi"),
                    orderStatus = o.optString("order_status", defaultOrderStatus),
                    resiFormatHint = o.optString("resi_format_hint", ""),
                    recipient = o.optString("recipient", "-"),
                    recipientWhatsapp = o.optString("recipient_whatsapp", "-"),
                    address = o.optString("address", "-"),
                    latitude = lat,
                    longitude = lng,
                    deliveryDate = o.optString("delivery_date", "-"),
                    deliveryTime = o.optString("delivery_time", "-"),
                    paymentStatus = o.optString("payment_status", ""),
                    remainingAmount = o.optInt("remaining_amount", 0),
                    totalAmount = o.optInt("total_amount", 0),
                    itemsCount = o.optInt("items_count", 0),
                    itemsSummary = itemNames.joinToString(", ")
                )
            )
        }
        return result
    }

    private fun showDialogInputResi(order: PengirimanModel) {
        val input = EditText(requireContext())
        input.hint = "Masukkan nomor resi..."
        input.setText(order.trackingNumber ?: "")

        AlertDialog.Builder(requireContext())
            .setTitle("Input Resi #${order.id}")
            .setMessage("Kurir: ${order.courier}\nPanduan: ${order.resiFormatHint}")
            .setView(input)
            .setPositiveButton("Simpan") { _, _ ->
                val resi = input.text.toString().trim()
                if (resi.isNotEmpty()) {
                    kirimResiKeServer(order.id, resi)
                }
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun kirimResiKeServer(orderNumber: String, resi: String) {
        val url = "${Constant.BASE_URL}admin/kelola-pengiriman/$orderNumber/resi"
        val token = SessionManager(requireContext()).getToken() ?: ""

        val request = object : StringRequest(Method.POST, url,
            Response.Listener { response ->
                viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                    val json = JSONObject(response)
                    val msg = json.optString("message", "Resi tersimpan")
                    withContext(Dispatchers.Main) {
                        if (_binding == null) return@withContext
                        Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show()
                        fetchDataPengiriman()
                    }
                }
            },
            Response.ErrorListener { error ->
                val msg = try {
                    JSONObject(String(error.networkResponse.data)).optString("message", "Gagal simpan resi")
                } catch (e: Exception) {
                    "Gagal simpan resi"
                }
                Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show()
            }
        ) {
            override fun getParams(): MutableMap<String, String> = hashMapOf("tracking_number" to resi)
            override fun getHeaders(): MutableMap<String, String> = hashMapOf(
                "ngrok-skip-browser-warning" to "69420",
                "Accept" to "application/json",
                "Authorization" to "Bearer $token"
            )
        }
        VolleySingleton.getInstance(requireContext()).addToRequestQueue(request)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}