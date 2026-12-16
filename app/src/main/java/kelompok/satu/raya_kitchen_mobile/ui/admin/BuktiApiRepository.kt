package kelompok.satu.raya_kitchen_mobile.ui.admin

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import com.android.volley.Response
import com.android.volley.toolbox.StringRequest
import kelompok.satu.raya_kitchen_mobile.network.api.VolleySingleton
import kelompok.satu.raya_kitchen_mobile.utils.Constant
import kelompok.satu.raya_kitchen_mobile.utils.SessionManager
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File

data class BuktiMySql(
    val slot: String,
    val label: String,
    val fileName: String,
    val url: String
)

class BuktiApiRepository(private val context: Context) {

    fun encodeFileToBase64(file: File): String {
        val bitmap = BitmapFactory.decodeFile(file.absolutePath)
        val scaled = Bitmap.createScaledBitmap(
            bitmap,
            800,
            (bitmap.height * (800.0 / bitmap.width)).toInt(),
            true
        )
        val outStream = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 75, outStream)
        return Base64.encodeToString(outStream.toByteArray(), Base64.NO_WRAP)
    }

    fun uploadFinalKeMySql(
        orderId: String,
        arrivalBase64: String,
        paymentBase64: String,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        val url = "${Constant.BASE_URL}admin/kelola-pengiriman/$orderId/upload-bukti"
        val token = SessionManager(context).getToken() ?: ""

        val request = object : StringRequest(Method.POST, url,
            Response.Listener { response ->
                val msg = try {
                    JSONObject(response).optString("message", "Pengiriman selesai & bukti tersimpan di MySQL!")
                } catch (_: Exception) {
                    "Pengiriman selesai & bukti tersimpan di MySQL!"
                }
                onSuccess(msg)
            },
            Response.ErrorListener { error ->
                val errMsg = try {
                    JSONObject(String(error.networkResponse.data)).optString("message", "Gagal simpan bukti")
                } catch (_: Exception) {
                    "Gagal simpan ke MySQL (HTTP ${error.networkResponse?.statusCode ?: 0})"
                }
                onError(errMsg)
            }
        ) {
            override fun getParams(): MutableMap<String, String> = hashMapOf(
                "arrival_base64" to arrivalBase64,
                "payment_base64" to paymentBase64
            )
            override fun getHeaders(): MutableMap<String, String> = hashMapOf(
                "ngrok-skip-browser-warning" to "69420",
                "Accept" to "application/json",
                "Authorization" to "Bearer $token"
            )
        }
        VolleySingleton.getInstance(context).addToRequestQueue(request)
    }

    fun fetchBuktiDariMySql(
        orderId: String,
        onSuccess: (List<BuktiMySql>) -> Unit,
        onError: () -> Unit
    ) {
        val url = "${Constant.BASE_URL}admin/kelola-pengiriman/$orderId/bukti"
        val token = SessionManager(context).getToken() ?: ""

        val request = object : StringRequest(Method.GET, url,
            Response.Listener { response ->
                val daftarBukti = mutableListOf<BuktiMySql>()
                try {
                    val json = JSONObject(response)
                    val arr = json.optJSONArray("data") ?: JSONArray()
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        daftarBukti.add(
                            BuktiMySql(
                                slot = obj.optString("slot", ""),
                                label = obj.optString("label", "Foto Bukti #${i + 1}"),
                                fileName = obj.optString("file_name", "-"),
                                url = obj.optString("url", "")
                            )
                        )
                    }
                } catch (_: Exception) {}
                onSuccess(daftarBukti)
            },
            Response.ErrorListener { onError() }
        ) {
            override fun getHeaders(): MutableMap<String, String> = hashMapOf(
                "ngrok-skip-browser-warning" to "69420",
                "Accept" to "application/json",
                "Authorization" to "Bearer $token"
            )
        }
        VolleySingleton.getInstance(context).addToRequestQueue(request)
    }
}