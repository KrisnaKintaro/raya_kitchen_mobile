package kelompok.satu.raya_kitchen_mobile.ui.admin

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.webkit.GeolocationPermissions
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import kelompok.satu.raya_kitchen_mobile.databinding.ActivityRouteTrackerBinding

class RouteTrackerActivity : AppCompatActivity() {

    private lateinit var binding: ActivityRouteTrackerBinding
    private lateinit var locationManager: LocationManager
    private lateinit var buktiManager: BuktiPengirimanManager
    private lateinit var aiAssistant: KurirAssistant

    private var orderId: String = "-"
    private var destLat: Double = 0.0
    private var destLng: Double = 0.0
    private var hasCoordinates: Boolean = false
    private var recipientName: String = "-"
    private var addressText: String = "-"
    private var waNumber: String = ""
    private var sedangModeGmapsWebView: Boolean = false

    private val locationListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            if (!sedangModeGmapsWebView) {
                renderMap(location.latitude, location.longitude)
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRouteTrackerBinding.inflate(layoutInflater)
        setContentView(binding.root)

        orderId = intent.getStringExtra("ORDER_ID") ?: "-"
        recipientName = intent.getStringExtra("RECIPIENT") ?: "-"
        waNumber = intent.getStringExtra("WA") ?: ""
        addressText = intent.getStringExtra("ADDRESS") ?: "-"
        hasCoordinates = intent.getBooleanExtra("HAS_COORDS", false)
        destLat = intent.getDoubleExtra("DEST_LAT", 0.0)
        destLng = intent.getDoubleExtra("DEST_LNG", 0.0)
        val remainingAmount = intent.getIntExtra("REMAINING_AMOUNT", 0)
        val isOrderCompleted = intent.getStringExtra("ORDER_STATUS") == "selesai"

        binding.tvHeaderOrder.text = "Rute #$orderId"
        binding.tvInfoPenerima.text = "$recipientName ($waNumber)"
        binding.tvInfoAlamat.text = addressText
        binding.btnBack.setOnClickListener { finish() }



        buktiManager = BuktiPengirimanManager(this, binding, orderId, remainingAmount, isOrderCompleted).apply {
            setup()
        }
        aiAssistant = KurirAssistant(this, orderId, recipientName, addressText, waNumber, remainingAmount)

        binding.btnChatWa.setOnClickListener { aiAssistant.bukaWhatsApp() }
        binding.btnPesanAi.setOnClickListener {
            aiAssistant.generatePesan(binding.btnPesanAi, binding.tvInfoJarak.text.toString())
        }

        binding.btnOpenGmaps.text = "Navigasi"
        binding.btnOpenGmaps.setOnClickListener {
            if (!sedangModeGmapsWebView) {
                sedangModeGmapsWebView = true
                binding.tvInfoJarak.text = "Rute navigasi Google Maps aktif (klik Navigasi lagi untuk kembali ke Peta OSRM)"
                val gmapsWebUrl = if (hasCoordinates) {
                    "https://www.google.com/maps/dir/?api=1&destination=$destLat,$destLng&travelmode=driving"
                } else {
                    "https://www.google.com/maps/dir/?api=1&destination=${Uri.encode(addressText)}&travelmode=driving"
                }
                binding.webViewMap.loadUrl(gmapsWebUrl)
            } else {
                sedangModeGmapsWebView = false
                if (hasCoordinates) cekIzinDanAmbilLokasi() else binding.tvInfoJarak.text = "Koordinat tujuan belum diatur."
            }
        }

        setupWebView()
        locationManager = getSystemService(Context.LOCATION_SERVICE) as LocationManager

        if (!hasCoordinates) {
            binding.tvInfoJarak.text = "Koordinat tujuan belum diatur. Klik Navigasi untuk membuka rute alamat."
            return
        }
        cekIzinDanAmbilLokasi()
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebView() {
        binding.webViewMap.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            setGeolocationEnabled(true)
            userAgentString = "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
        }
        binding.webViewMap.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val url = request?.url?.toString() ?: return false
                if (url.startsWith("http://") || url.startsWith("https://")) view?.loadUrl(url)
                return true
            }
        }
        binding.webViewMap.webChromeClient = object : WebChromeClient() {
            override fun onGeolocationPermissionsShowPrompt(origin: String?, callback: GeolocationPermissions.Callback?) {
                callback?.invoke(origin, true, false)
            }
        }
        binding.webViewMap.addJavascriptInterface(MapBridge(), "AndroidBridge")
    }

    private fun cekIzinDanAmbilLokasi() {
        val fineGranted = ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarseGranted = ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

        if (!fineGranted && !coarseGranted) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION), 101)
            return
        }

        val currentLoc = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER)
            ?: locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)

        if (currentLoc != null) renderMap(currentLoc.latitude, currentLoc.longitude) else renderMap(null, null)

        try {
            locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 5000L, 10f, locationListener)
            locationManager.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 5000L, 10f, locationListener)
        } catch (_: Exception) {}
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 101 && grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            cekIzinDanAmbilLokasi()
        } else if (requestCode == 102 && grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            buktiManager.onCameraPermissionGranted()
        } else {
            Toast.makeText(this, "Izin ditolak perangkat", Toast.LENGTH_SHORT).show()
        }
    }

    private fun renderMap(originLat: Double?, originLng: Double?) {
        val originJs = if (originLat != null && originLng != null) "var origin = [$originLat, $originLng];" else "var origin = null;"
        val html = """
            <!DOCTYPE html>
            <html>
            <head>
                <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
                <link rel="stylesheet" href="https://unpkg.com/leaflet@1.9.4/dist/leaflet.css" />
                <script src="https://unpkg.com/leaflet@1.9.4/dist/leaflet.js"></script>
                <style>html, body, #map { height: 100%; width: 100%; margin: 0; padding: 0; }</style>
            </head>
            <body>
                <div id="map"></div>
                <script>
                    var dest = [$destLat, $destLng];
                    $originJs
                    var map = L.map('map').setView(dest, 15);
                    L.tileLayer('https://server.arcgisonline.com/ArcGIS/rest/services/World_Street_Map/MapServer/tile/{z}/{y}/{x}', {
                        attribution: 'Tiles &copy; Esri', maxZoom: 19
                    }).addTo(map);
                    L.marker(dest).addTo(map).bindPopup("<b>Tujuan:</b> ${recipientName.replace("\"", "")}").openPopup();
                    if (origin) {
                        L.circleMarker(origin, { radius: 8, fillColor: "#2563EB", color: "#FFFFFF", weight: 2, fillOpacity: 1 }).addTo(map).bindPopup("Lokasi Kurir");
                        fetch("https://router.project-osrm.org/route/v1/driving/" + origin[1] + "," + origin[0] + ";" + dest[1] + "," + dest[0] + "?overview=full&geometries=geojson")
                            .then(res => res.json())
                            .then(data => {
                                if (data.routes && data.routes.length > 0) {
                                    var route = data.routes[0];
                                    var line = L.polyline(route.geometry.coordinates.map(c => [c[1], c[0]]), { color: '#7E22CE', weight: 5 }).addTo(map);
                                    map.fitBounds(line.getBounds(), { padding: [40, 40] });
                                    AndroidBridge.updateInfo("Jarak: " + (route.distance / 1000).toFixed(1) + " km • Estimasi: " + Math.round(route.duration / 60) + " menit");
                                }
                            }).catch(() => AndroidBridge.updateInfo("Peta siap (garis rute gagal dimuat)."));
                    } else {
                        AndroidBridge.updateInfo("Menampilkan pin tujuan (GPS kurir belum terkunci).");
                    }
                </script>
            </body>
            </html>
        """.trimIndent()
        binding.webViewMap.loadDataWithBaseURL("https://rayakitchen.local/", html, "text/html", "UTF-8", null)
    }

    inner class MapBridge {
        @JavascriptInterface
        fun updateInfo(text: String) {
            runOnUiThread { binding.tvInfoJarak.text = text }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        try { locationManager.removeUpdates(locationListener) } catch (_: Exception) {}
    }
}