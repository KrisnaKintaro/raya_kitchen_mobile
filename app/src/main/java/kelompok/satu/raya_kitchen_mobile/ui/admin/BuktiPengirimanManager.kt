package kelompok.satu.raya_kitchen_mobile.ui.admin

import android.Manifest
import android.app.AlertDialog
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.bumptech.glide.load.model.GlideUrl
import com.bumptech.glide.load.model.LazyHeaders
import com.google.android.material.button.MaterialButton
import kelompok.satu.raya_kitchen_mobile.databinding.ActivityRouteTrackerBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.NumberFormat
import java.util.Locale

class BuktiPengirimanManager(
    private val activity: AppCompatActivity,
    private val binding: ActivityRouteTrackerBinding,
    private val orderId: String,
    private var remainingAmount: Int,
    private var isOrderCompleted: Boolean
) {
    private val repo = BuktiApiRepository(activity)
    private var imageCapture: ImageCapture? = null
    private var currentCaptureType: String = "arrival"
    private var confirmedArrivalFile: File? = null
    private var confirmedPaymentFile: File? = null

    private lateinit var btnFotoBayar: MaterialButton
    private lateinit var btnSimpanSelesai: MaterialButton

    fun setup() {
        val parentRow = binding.btnFotoBukti.parent as? LinearLayout
        val rootCardContainer = parentRow?.parent as? ViewGroup

        val tinggiTombol = binding.btnFotoBukti.layoutParams.height.takeIf { it > 0 }
            ?: TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                44f,
                activity.resources.displayMetrics
            ).toInt()
        val radiusKapsul = tinggiTombol / 2

        btnFotoBayar = MaterialButton(activity).apply {
            layoutParams = LinearLayout.LayoutParams(
                0,
                tinggiTombol,
                1f
            ).apply {
                marginStart = 8
            }
            text = "💰 Foto Bayar"
            textSize = 11f
            maxLines = 1
            isAllCaps = false
            insetTop = 0
            insetBottom = 0
            setPadding(16, 0, 16, 0)
            cornerRadius = radiusKapsul
            setTextColor(Color.WHITE)
            backgroundTintList = ColorStateList.valueOf(Color.parseColor("#D97706"))
            setOnClickListener {
                if (isOrderCompleted) return@setOnClickListener
                currentCaptureType = "payment"
                cekIzinDanBukaKamera()
            }
        }
        parentRow?.addView(btnFotoBayar, parentRow.indexOfChild(binding.btnFotoBukti) + 1)

        binding.btnFotoBukti.apply {
            layoutParams.height = tinggiTombol
            textSize = 11f
            maxLines = 1
            setPadding(16, 0, 16, 0)
            if (this is MaterialButton) {
                insetTop = 0
                insetBottom = 0
                cornerRadius = radiusKapsul
            }
            requestLayout()
        }

        binding.btnLihatBukti.apply {
            layoutParams.height = tinggiTombol
            textSize = 11f
            maxLines = 1
            setPadding(16, 0, 16, 0)
            if (this is MaterialButton) {
                insetTop = 0
                insetBottom = 0
                cornerRadius = radiusKapsul
            }
            requestLayout()
        }

        btnSimpanSelesai = MaterialButton(activity).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                tinggiTombol
            ).apply { topMargin = 10 }
            text = "✅ Simpan & Selesaikan Pengiriman"
            textSize = 12f
            maxLines = 1
            isAllCaps = false
            insetTop = 0
            insetBottom = 0
            cornerRadius = radiusKapsul
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            backgroundTintList = ColorStateList.valueOf(Color.parseColor("#059669"))
            visibility = View.GONE
            setOnClickListener { prosesSimpanFinal() }
        }
        if (rootCardContainer != null && parentRow != null) {
            rootCardContainer.addView(btnSimpanSelesai, rootCardContainer.indexOfChild(parentRow) + 1)
        }

        binding.btnFotoBukti.setOnClickListener {
            if (isOrderCompleted) return@setOnClickListener
            currentCaptureType = "arrival"
            cekIzinDanBukaKamera()
        }
        binding.btnLihatBukti.setOnClickListener { muatBukti(bukaGaleri = true) }
        binding.btnBatalKamera.setOnClickListener { binding.layoutCameraOverlay.visibility = View.GONE }
        binding.btnJepretFoto.setOnClickListener { jepretFotoKePreview() }

        perbaruiStatusTombol()
        muatBukti(bukaGaleri = false)
    }

    fun onCameraPermissionGranted() = bukaCameraX()

    private fun perbaruiStatusTombol() {
        val butuhPelunasan = remainingAmount > 0
        if (isOrderCompleted) {
            binding.btnFotoBukti.text = "✅ Bukti Sampai OK"
            binding.btnFotoBukti.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#6B7280"))
            binding.btnFotoBukti.isEnabled = false
            btnFotoBayar.visibility = View.GONE
            btnSimpanSelesai.visibility = View.GONE
            return
        }

        binding.btnFotoBukti.text = if (confirmedArrivalFile != null) "✅ Foto Sampai Siap" else "📷 Foto Sampai"
        binding.btnFotoBukti.backgroundTintList = ColorStateList.valueOf(
            Color.parseColor(if (confirmedArrivalFile != null) "#059669" else "#2563EB")
        )

        if (butuhPelunasan) {
            btnFotoBayar.visibility = View.VISIBLE
            val rp = NumberFormat.getInstance(Locale("in", "ID")).format(remainingAmount)
            btnFotoBayar.text = if (confirmedPaymentFile != null) "✅ Foto Bayar Siap" else "💰 Foto Bayar Rp $rp"
            btnFotoBayar.backgroundTintList = ColorStateList.valueOf(
                Color.parseColor(if (confirmedPaymentFile != null) "#059669" else "#D97706")
            )
        } else {
            btnFotoBayar.visibility = View.GONE
        }

        val siap = if (butuhPelunasan) confirmedArrivalFile != null && confirmedPaymentFile != null else confirmedArrivalFile != null
        btnSimpanSelesai.visibility = if (siap) View.VISIBLE else View.GONE
    }

    private fun cekIzinDanBukaKamera() {
        if (ContextCompat.checkSelfPermission(activity, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(activity, arrayOf(Manifest.permission.CAMERA), 102)
            return
        }
        bukaCameraX()
    }

    private fun bukaCameraX() {
        binding.layoutCameraOverlay.visibility = View.VISIBLE
        binding.btnJepretFoto.isEnabled = true
        val rp = NumberFormat.getInstance(Locale("in", "ID")).format(remainingAmount)
        binding.btnJepretFoto.text = if (currentCaptureType == "arrival") "📸 Jepret Bukti Sampai" else "📸 Jepret Bukti Bayar Rp $rp"

        val cameraProviderFuture = ProcessCameraProvider.getInstance(activity)
        cameraProviderFuture.addListener({
            val cameraProvider = cameraProviderFuture.get()
            val preview = Preview.Builder().build().also { it.setSurfaceProvider(binding.previewViewCamera.surfaceProvider) }
            imageCapture = ImageCapture.Builder().build()
            try {
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(activity, CameraSelector.DEFAULT_BACK_CAMERA, preview, imageCapture)
            } catch (e: Exception) {
                Toast.makeText(activity, "Gagal membuka kamera: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }, ContextCompat.getMainExecutor(activity))
    }

    private fun jepretFotoKePreview() {
        val capture = imageCapture ?: return
        binding.btnJepretFoto.isEnabled = false
        binding.btnJepretFoto.text = "Memuat pratinjau..."

        val photoFile = File(activity.cacheDir, "temp_${currentCaptureType}_${orderId}_${System.currentTimeMillis()}.jpg")
        capture.takePicture(
            ImageCapture.OutputFileOptions.Builder(photoFile).build(),
            ContextCompat.getMainExecutor(activity),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(res: ImageCapture.OutputFileResults) {
                    binding.layoutCameraOverlay.visibility = View.GONE
                    tampilkanDialogPreview(photoFile)
                }
                override fun onError(e: ImageCaptureException) {
                    binding.btnJepretFoto.isEnabled = true
                    Toast.makeText(activity, "Gagal memotret: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        )
    }

    private fun tampilkanDialogPreview(fileFoto: File) {
        val isArrival = (currentCaptureType == "arrival")
        val rp = NumberFormat.getInstance(Locale("in", "ID")).format(remainingAmount)
        val judul = if (isArrival) "Pratinjau: Bukti Barang Sampai" else "Pratinjau: Bukti Bayar Cash (Rp $rp)"

        val container = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 20, 36, 12)
        }
        val tvDesc = TextView(activity).apply {
            text = "Klik 'Foto Ulang' jika foto buram/kurang pas, atau 'Gunakan Foto Ini' untuk mengunci."
            textSize = 12f
            setTextColor(Color.parseColor("#374151"))
            setPadding(0, 0, 0, 14)
        }
        val ivPreview = ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 720)
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        Glide.with(activity).load(fileFoto).into(ivPreview)
        container.addView(tvDesc)
        container.addView(ivPreview)

        AlertDialog.Builder(activity)
            .setTitle(judul)
            .setView(container)
            .setCancelable(false)
            .setPositiveButton("✅ Gunakan Foto Ini") { _, _ ->
                if (isArrival) {
                    confirmedArrivalFile?.delete()
                    confirmedArrivalFile = fileFoto
                } else {
                    confirmedPaymentFile?.delete()
                    confirmedPaymentFile = fileFoto
                }
                perbaruiStatusTombol()
            }
            .setNegativeButton("🔄 Foto Ulang") { _, _ ->
                fileFoto.delete()
                bukaCameraX()
            }
            .show()
    }

    private fun prosesSimpanFinal() {
        val arrivalFile = confirmedArrivalFile ?: return
        val paymentFile = confirmedPaymentFile

        btnSimpanSelesai.isEnabled = false
        btnSimpanSelesai.text = "Menyimpan permanen ke MySQL..."

        activity.lifecycleScope.launch(Dispatchers.IO) {
            try {
                val arrivalBase64 = repo.encodeFileToBase64(arrivalFile)
                val paymentBase64 = if (paymentFile != null) repo.encodeFileToBase64(paymentFile) else ""

                withContext(Dispatchers.Main) {
                    repo.uploadFinalKeMySql(
                        orderId = orderId,
                        arrivalBase64 = arrivalBase64,
                        paymentBase64 = paymentBase64,
                        onSuccess = { msg ->
                            isOrderCompleted = true
                            remainingAmount = 0
                            perbaruiStatusTombol()
                            Toast.makeText(activity, msg, Toast.LENGTH_LONG).show()
                            muatBukti(bukaGaleri = true)
                        },
                        onError = { err ->
                            btnSimpanSelesai.isEnabled = true
                            btnSimpanSelesai.text = "✅ Simpan & Selesaikan Pengiriman"
                            Toast.makeText(activity, err, Toast.LENGTH_LONG).show()
                        }
                    )
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    btnSimpanSelesai.isEnabled = true
                    btnSimpanSelesai.text = "✅ Simpan & Selesaikan Pengiriman"
                    Toast.makeText(activity, "Gagal memproses foto: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun muatBukti(bukaGaleri: Boolean) {
        if (bukaGaleri) {
            binding.btnLihatBukti.isEnabled = false
            binding.btnLihatBukti.text = "Memuat..."
        }
        repo.fetchBuktiDariMySql(
            orderId = orderId,
            onSuccess = { daftarBukti ->
                binding.btnLihatBukti.isEnabled = true
                val totalWajib = if (remainingAmount > 0 || daftarBukti.size > 1) 2 else 1
                binding.btnLihatBukti.text = "👁️ Bukti (${daftarBukti.size}/$totalWajib)"

                if (daftarBukti.isNotEmpty()) {
                    isOrderCompleted = true
                    perbaruiStatusTombol()
                }
                if (bukaGaleri) {
                    if (daftarBukti.isEmpty()) {
                        Toast.makeText(activity, "Belum ada bukti foto di MySQL untuk #$orderId.", Toast.LENGTH_SHORT).show()
                    } else {
                        showDialogGaleriReadOnly(daftarBukti)
                    }
                }
            },
            onError = {
                binding.btnLihatBukti.isEnabled = true
                binding.btnLihatBukti.text = "👁️ Bukti"
                if (bukaGaleri) Toast.makeText(activity, "Gagal memuat data bukti dari MySQL", Toast.LENGTH_SHORT).show()
            }
        )
    }

    private fun showDialogGaleriReadOnly(daftarBukti: List<BuktiMySql>) {
        val scrollView = ScrollView(activity)
        val rootLayout = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 24, 36, 24)
        }
        scrollView.addView(rootLayout)

        daftarBukti.forEach { bukti ->
            val card = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundColor(Color.parseColor("#F3F4F6"))
                setPadding(24, 24, 24, 24)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = 24 }
            }
            val tvLabel = TextView(activity).apply {
                text = "${bukti.label}\n(${bukti.fileName})"
                textSize = 12f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor("#1F2937"))
                setPadding(0, 0, 0, 12)
            }
            val imageView = ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 620)
                scaleType = ImageView.ScaleType.CENTER_CROP
            }
            val glideUrl = GlideUrl(
                bukti.url,
                LazyHeaders.Builder().addHeader("ngrok-skip-browser-warning", "69420").build()
            )
            Glide.with(activity).load(glideUrl).into(imageView)

            card.addView(tvLabel)
            card.addView(imageView)
            rootLayout.addView(card)
        }

        AlertDialog.Builder(activity)
            .setTitle("🔒 Arsip Bukti Pengiriman MySQL (Terkunci)")
            .setView(scrollView)
            .setPositiveButton("Tutup", null)
            .show()
    }
}