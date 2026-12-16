package kelompok.satu.raya_kitchen_mobile.ui.admin

import android.content.res.ColorStateList
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import kelompok.satu.raya_kitchen_mobile.databinding.ItemPengirimanBinding
import kelompok.satu.raya_kitchen_mobile.model.PengirimanModel
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class PengirimanAdapter(
    private var list: List<PengirimanModel>,
    private val onRuteClick: (PengirimanModel) -> Unit,
    private val onInputResiClick: (PengirimanModel) -> Unit
) : RecyclerView.Adapter<PengirimanAdapter.ViewHolder>() {

    inner class ViewHolder(val binding: ItemPengirimanBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemPengirimanBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ViewHolder(binding)
    }

    override fun getItemCount(): Int = list.size

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = list[position]
        val b = holder.binding

        val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        val isToday = item.deliveryDate.startsWith(todayStr)
        val isCompleted = item.orderStatus == "selesai"

        b.tvOrderId.text = "#${item.id}"

        // 1. Badge Status Prioritas
        when {
            isCompleted -> {
                b.tvStatusBadge.text = "✅ SELESAI DIANTAR"
                b.tvStatusBadge.setBackgroundColor(Color.parseColor("#D1FAE5"))
                b.tvStatusBadge.setTextColor(Color.parseColor("#065F46"))
            }
            isToday -> {
                b.tvStatusBadge.text = "🔥 ANTAR HARI INI"
                b.tvStatusBadge.setBackgroundColor(Color.parseColor("#FEE2E2"))
                b.tvStatusBadge.setTextColor(Color.parseColor("#DC2626"))
            }
            else -> {
                b.tvStatusBadge.text = "📅 JADWAL MENDATANG"
                b.tvStatusBadge.setBackgroundColor(Color.parseColor("#FEF3C7"))
                b.tvStatusBadge.setTextColor(Color.parseColor("#B45309"))
            }
        }

        // 2. Jadwal, Penerima, Alamat & Rincian Muatan Roti
        val jamRingkas = if (item.deliveryTime.length >= 5) item.deliveryTime.substring(0, 5) else item.deliveryTime
        b.tvJadwalDetail.text = "🕒 Jadwal Antar: ${item.deliveryDate} • Pukul $jamRingkas WIB"
        b.tvRecipient.text = "👤 ${item.recipient} (${item.recipientWhatsapp})"
        b.tvAddress.text = "📍 ${item.address}"

        val muatanText = if (item.itemsSummary.isNotEmpty()) {
            "📦 Muatan (${item.itemsCount} Item): ${item.itemsSummary}"
        } else {
            "📦 Total Muatan: ${item.itemsCount} Item Roti/Kue"
        }
        b.tvItemsDetail.text = muatanText

        // 3. Kotak Status Pembayaran / Tagihan COD
        if (item.remainingAmount > 0 && !isCompleted) {
            val rp = NumberFormat.getInstance(Locale("in", "ID")).format(item.remainingAmount)
            b.tvTagihanBox.text = "💰 WAJIB TAGIH COD / PELUNASAN: Rp $rp"
            b.tvTagihanBox.setBackgroundColor(Color.parseColor("#FEF2F2"))
            b.tvTagihanBox.setTextColor(Color.parseColor("#B91C1C"))
        } else {
            b.tvTagihanBox.text = "✅ LUNAS (Tidak ada tagihan di tempat)"
            b.tvTagihanBox.setBackgroundColor(Color.parseColor("#ECFDF5"))
            b.tvTagihanBox.setTextColor(Color.parseColor("#065F46"))
        }

        // 4. Tombol Aksi (Kurir Internal vs Ekspedisi vs Selesai)
        if (item.type == "internal" || isCompleted) {
            b.tvResiInfo.visibility = View.GONE
            if (isCompleted) {
                b.btnPrimaryAction.text = "👁️ Lihat Bukti Foto & Detail Rute"
                b.btnPrimaryAction.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#059669"))
            } else {
                b.btnPrimaryAction.text = "🧭 Mulai Antar & Buka Rute"
                b.btnPrimaryAction.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#7E22CE"))
            }
            b.btnPrimaryAction.setOnClickListener { onRuteClick(item) }
        } else {
            b.tvResiInfo.visibility = View.VISIBLE
            b.tvResiInfo.text = if (item.trackingNumber.isNullOrEmpty()) {
                "📦 Ekspedisi ${item.courier} • Resi: Belum diinput"
            } else {
                "📦 Ekspedisi ${item.courier} • Resi: ${item.trackingNumber}"
            }
            b.btnPrimaryAction.text = if (item.trackingNumber.isNullOrEmpty()) "✍️ Input Nomor Resi" else "🔄 Update Nomor Resi"
            b.btnPrimaryAction.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#2563EB"))
            b.btnPrimaryAction.setOnClickListener { onInputResiClick(item) }
        }
    }

    fun updateData(newList: List<PengirimanModel>) {
        list = newList
        notifyDataSetChanged()
    }
}