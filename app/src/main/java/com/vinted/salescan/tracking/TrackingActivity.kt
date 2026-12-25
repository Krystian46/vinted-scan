package com.vinted.salescan.tracking

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.vinted.salescan.AppExecutors
import com.vinted.salescan.R
import com.vinted.salescan.SalescanApp
import com.vinted.salescan.data.SaleItem
import com.vinted.salescan.databinding.ActivityTrackingBinding

class TrackingActivity : AppCompatActivity() {

    private lateinit var binding: ActivityTrackingBinding
    private lateinit var trackingNumber: String
    private lateinit var detectedCarrier: Carrier
    private var selectedTracker: Carrier = Carrier.PARCELS_APP
    private var currentUrl: String = ""
    private var allowLink: Boolean = false

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityTrackingBinding.inflate(layoutInflater)
        setContentView(binding.root)

        trackingNumber = intent.getStringExtra(EXTRA_NUMBER).orEmpty()
        detectedCarrier = Carrier.fromStorage(intent.getStringExtra(EXTRA_CARRIER))
        selectedTracker = if (detectedCarrier == Carrier.UNKNOWN) {
            Carrier.PARCELS_APP
        } else {
            detectedCarrier
        }
        allowLink = intent.getBooleanExtra(EXTRA_ALLOW_LINK, false)

        binding.trackingNumberLabel.text = getString(R.string.tracking_number) + ": " + trackingNumber
        binding.detectedCarrierLabel.text = getString(R.string.detected_carrier) + ": " +
            if (detectedCarrier == Carrier.UNKNOWN) "ParcelsApp" else detectedCarrier.label
        binding.linkItemButton.visibility = if (allowLink) View.VISIBLE else View.GONE

        binding.trackingWebView.settings.javaScriptEnabled = true
        binding.trackingWebView.settings.domStorageEnabled = true
        binding.trackingWebView.settings.useWideViewPort = true
        binding.trackingWebView.settings.loadWithOverviewMode = true
        binding.trackingWebView.settings.builtInZoomControls = true
        binding.trackingWebView.settings.displayZoomControls = false
        binding.trackingWebView.webViewClient = WebViewClient()
        binding.trackingWebView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                binding.trackingProgress.progress = newProgress
                binding.trackingProgress.visibility =
                    if (newProgress in 1..99) View.VISIBLE else View.GONE
            }
        }

        buildChips()
        binding.trackingBackButton.setOnClickListener {
            if (binding.trackingWebView.canGoBack()) {
                binding.trackingWebView.goBack()
            } else {
                finish()
            }
        }
        binding.trackingRefreshButton.setOnClickListener { loadSelectedTracker() }
        binding.openBrowserButton.setOnClickListener { openInBrowser() }
        binding.linkItemButton.setOnClickListener { linkToItem() }

        loadSelectedTracker()
    }

    override fun onBackPressed() {
        if (binding.trackingWebView.canGoBack()) {
            binding.trackingWebView.goBack()
        } else {
            super.onBackPressed()
        }
    }

    private fun buildChips() {
        binding.carrierChips.removeAllViews()
        for (carrier in Carrier.trackerChoices()) {
            val button = Button(this).apply {
                text = carrier.label
                isAllCaps = false
                textSize = 16f
                minHeight = (48 * resources.displayMetrics.density).toInt()
                setOnClickListener {
                    selectedTracker = carrier
                    highlightChips()
                    loadSelectedTracker()
                }
            }
            button.tag = carrier
            binding.carrierChips.addView(button)
        }
        highlightChips()
    }

    private fun highlightChips() {
        for (index in 0 until binding.carrierChips.childCount) {
            val child = binding.carrierChips.getChildAt(index)
            child.alpha = if (child.tag == selectedTracker) 1f else 0.65f
        }
    }

    private fun loadSelectedTracker() {
        currentUrl = TrackingUrls.url(selectedTracker, trackingNumber)
        if (!NetworkStatus.isOnline(this)) {
            binding.offlineLabel.visibility = View.VISIBLE
            binding.trackingWebView.visibility = View.GONE
            binding.trackingProgress.visibility = View.GONE
            return
        }
        binding.offlineLabel.visibility = View.GONE
        binding.trackingWebView.visibility = View.VISIBLE
        binding.trackingWebView.loadUrl(currentUrl)
    }

    private fun openInBrowser() {
        if (currentUrl.isBlank()) {
            currentUrl = TrackingUrls.url(selectedTracker, trackingNumber)
        }
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(currentUrl)))
    }

    private fun linkToItem() {
        val repository = (application as SalescanApp).repository
        AppExecutors.io {
            val items = repository.getAll()
            AppExecutors.main {
                if (items.isEmpty()) {
                    Toast.makeText(this, R.string.no_items_to_link, Toast.LENGTH_SHORT).show()
                    return@main
                }
                val labels = items.map { "${it.productName} (${it.barcode})" }.toTypedArray()
                AlertDialog.Builder(this)
                    .setTitle(R.string.link_to_item)
                    .setItems(labels) { _, which ->
                        attach(items[which])
                    }
                    .setNegativeButton(R.string.cancel, null)
                    .show()
            }
        }
    }

    private fun attach(item: SaleItem) {
        val repository = (application as SalescanApp).repository
        AppExecutors.io {
            val updated = repository.attachTracking(
                item.barcode,
                trackingNumber,
                detectedCarrier.storageValue
            )
            AppExecutors.main {
                if (updated != null) {
                    Toast.makeText(this, R.string.label_attached, Toast.LENGTH_SHORT).show()
                    binding.linkItemButton.visibility = View.GONE
                }
            }
        }
    }

    companion object {
        const val EXTRA_NUMBER = "tracking_number"
        const val EXTRA_CARRIER = "carrier"
        const val EXTRA_ALLOW_LINK = "allow_link"

        fun intent(
            activity: AppCompatActivity,
            lookup: TrackingLookup,
            allowLink: Boolean
        ): Intent {
            return Intent(activity, TrackingActivity::class.java).apply {
                putExtra(EXTRA_NUMBER, lookup.trackingNumber)
                putExtra(EXTRA_CARRIER, lookup.carrier.storageValue)
                putExtra(EXTRA_ALLOW_LINK, allowLink)
            }
        }
    }
}
