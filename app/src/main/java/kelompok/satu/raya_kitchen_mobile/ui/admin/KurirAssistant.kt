package kelompok.satu.raya_kitchen_mobile.ui.admin

import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kelompok.satu.raya_kitchen_mobile.utils.Constant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.NumberFormat
import java.util.Locale

class KurirAssistant(
    private val activity: AppCompatActivity,
    private val orderId: String,
    private val recipientName: String,
    private val addressText: String,
    private val waNumber: String,
    private val remainingAmount: Int
) {

    fun bukaWhatsApp(pesan: String = "") {
        var cleanWa = waNumber.replace(Regex("[^0-9]"), "")
        if (cleanWa.startsWith("0")) cleanWa = "62" + cleanWa.substring(1)
        if (cleanWa.isEmpty()) {
            Toast.makeText(activity, "Nomor WA tidak tersedia", Toast.LENGTH_SHORT).show()
            return
        }
        val uriString = if (pesan.isNotEmpty()) {
            "https://wa.me/$cleanWa?text=${Uri.encode(pesan)}"
        } else {
            "https://wa.me/$cleanWa"
        }
        activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uriString)))
    }

    fun generatePesan(btnPesanAi: Button, infoJarakSaatIni: String) {
        val apiKey = Constant.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey.contains("TEMPEL_API_KEY")) {
            Toast.makeText(activity, "Isi GEMINI_API_KEY di Constant.kt terlebih dahulu!", Toast.LENGTH_LONG).show()
            return
        }

        btnPesanAi.isEnabled = false
        btnPesanAi.text = "Berpikir..."

        activity.lifecycleScope.launch(Dispatchers.IO) {
            try {
                val infoTagihan = if (remainingAmount > 0) {
                    val rp = NumberFormat.getInstance(Locale("in", "ID")).format(remainingAmount)
                    "Sisa pelunasan COD/Cash sebesar Rp $rp"
                } else {
                    "Pembayaran sudah Lunas"
                }

                val prompt = """
                    Kamu adalah asisten kurir internal toko roti & kue 'Raya Kitchen'.
                    Buatkan 1 pesan WhatsApp singkat, sopan, ramah, dan natural dalam Bahasa Indonesia untuk mengabari pelanggan bahwa pesanan mereka sedang diantar.
                    Data Pengiriman:
                    - Nama Penerima: $recipientName
                    - Nomor Pesanan: #$orderId
                    - Alamat Tujuan: $addressText
                    - Status Pembayaran: $infoTagihan
                    - Info Rute GPS: $infoJarakSaatIni
                    
                    Aturan:
                    - Langsung tulis isi pesan WhatsApp-nya saja tanpa kata pengantar atau tanda kutip.
                    - Sertakan salam pembuka, info nomor pesanan, estimasi pengantaran, dan informasi pembayaran di atas.
                """.trimIndent()

                val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=$apiKey"
                val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    doOutput = true
                    connectTimeout = 15000
                    readTimeout = 15000
                }

                val bodyJson = JSONObject().apply {
                    put("contents", JSONArray().put(
                        JSONObject().put("parts", JSONArray().put(
                            JSONObject().put("text", prompt)
                        ))
                    ))
                }

                conn.outputStream.use { os -> os.write(bodyJson.toString().toByteArray(Charsets.UTF_8)) }

                val responseCode = conn.responseCode
                val responseStream = if (responseCode in 200..299) conn.inputStream else conn.errorStream
                val responseText = responseStream.bufferedReader().use { it.readText() }

                if (responseCode !in 200..299) {
                    throw Exception("HTTP $responseCode: $responseText")
                }

                val generatedText = JSONObject(responseText)
                    .getJSONArray("candidates")
                    .getJSONObject(0)
                    .getJSONObject("content")
                    .getJSONArray("parts")
                    .getJSONObject(0)
                    .getString("text")
                    .trim()

                withContext(Dispatchers.Main) {
                    btnPesanAi.isEnabled = true
                    btnPesanAi.text = "✨ Pesan AI"
                    tampilkanDialogHasilAi(generatedText, btnPesanAi, infoJarakSaatIni)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    btnPesanAi.isEnabled = true
                    btnPesanAi.text = "✨ Pesan AI"
                    Toast.makeText(activity, "Gemini AI gagal: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun tampilkanDialogHasilAi(pesanAi: String, btnPesanAi: Button, infoJarak: String) {
        val container = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 24, 40, 16)
        }

        val tvSub = TextView(activity).apply {
            text = "Draf pesan dibuat otomatis oleh Gemini AI (dapat diedit sebelum dikirim):"
            textSize = 12f
            setTextColor(Color.parseColor("#4B5563"))
            setPadding(0, 0, 0, 12)
        }

        val etPesan = EditText(activity).apply {
            setText(pesanAi)
            textSize = 14f
            setBackgroundColor(Color.parseColor("#F3F4F6"))
            setPadding(24, 24, 24, 24)
        }

        container.addView(tvSub)
        container.addView(etPesan)

        AlertDialog.Builder(activity)
            .setTitle("✨ Pesan Konfirmasi Gemini AI")
            .setView(container)
            .setPositiveButton("Kirim ke WhatsApp") { _, _ -> bukaWhatsApp(etPesan.text.toString().trim()) }
            .setNeutralButton("Buat Ulang") { _, _ -> generatePesan(btnPesanAi, infoJarak) }
            .setNegativeButton("Tutup", null)
            .show()
    }
}