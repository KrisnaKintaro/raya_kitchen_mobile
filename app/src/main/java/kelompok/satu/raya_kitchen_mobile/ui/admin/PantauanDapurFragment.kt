package kelompok.satu.raya_kitchen_mobile.ui.admin

import android.annotation.SuppressLint
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.fragment.app.Fragment
import kelompok.satu.raya_kitchen_mobile.databinding.FragmentPantauanDapurBinding
import kelompok.satu.raya_kitchen_mobile.utils.Constant

class PantauanDapurFragment : Fragment() {

    private var _binding: FragmentPantauanDapurBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentPantauanDapurBinding.inflate(inflater, container, false)
        return binding.root
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val webView = binding.webViewDapur
        val headers = mapOf("ngrok-skip-browser-warning" to "69420")

        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true)

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            loadWithOverviewMode = true
            useWideViewPort = true
            mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
            // Bypass halaman peringatan ngrok untuk semua request AJAX/Fetch
            userAgentString = "RayaKitchenAndroidApp/1.0"
        }

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val targetUrl = request?.url?.toString() ?: return false
                view?.loadUrl(targetUrl, headers)
                return true
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                CookieManager.getInstance().flush()
                if (_binding != null) {
                    binding.progressBarWeb.visibility = View.GONE
                }
            }
        }

        val urlDapur = Constant.BASE_URL.replace("api/", "") + "admin/pantauan_dapur"
        webView.loadUrl(urlDapur, headers)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}