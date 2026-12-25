package com.vinted.salescan.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.vinted.salescan.R
import com.vinted.salescan.data.BusinessDays
import com.vinted.salescan.data.CountdownUrgency
import com.vinted.salescan.data.ItemStatus
import com.vinted.salescan.data.PriceFormat
import com.vinted.salescan.data.SaleItem
import com.vinted.salescan.data.ShippingCountdown
import com.vinted.salescan.databinding.ItemSaleBinding

class SaleItemAdapter(
    private val onOpen: (SaleItem) -> Unit,
    private val onToggleStatus: (SaleItem) -> Unit,
    private val onTrack: (SaleItem) -> Unit
) : RecyclerView.Adapter<SaleItemAdapter.Holder>() {

    private val items = mutableListOf<SaleItem>()

    fun submit(next: List<SaleItem>) {
        items.clear()
        items.addAll(next)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val binding = ItemSaleBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return Holder(binding)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        holder.bind(items[position])
    }

    override fun getItemCount(): Int = items.size

    inner class Holder(private val binding: ItemSaleBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: SaleItem) {
            val context = binding.root.context
            binding.itemName.text = item.productName
            binding.itemBarcode.text = item.barcode
            binding.itemPrice.text = PriceFormat.centsToEuro(item.priceCents)
            binding.itemMoney.text = context.getString(R.string.sale_label) + " " +
                PriceFormat.centsToEuro(item.priceCents) + " · " +
                context.getString(R.string.cost_label) + " " +
                PriceFormat.centsToEuro(item.purchasePriceCents) + " · " +
                context.getString(R.string.net_label) + " " +
                PriceFormat.centsToEuro(item.netProfitCents)
            val sent = item.itemStatus == ItemStatus.SENT
            binding.itemStatus.text = context.getString(
                if (sent) R.string.status_sent else R.string.status_not_sent
            )
            binding.itemStatus.setBackgroundResource(
                if (sent) R.drawable.bg_status_sent else R.drawable.bg_status_not_sent
            )
            binding.itemStatus.setTextColor(
                ContextCompat.getColor(context, if (sent) R.color.sent_text else R.color.not_sent_text)
            )
            val countdown = ShippingCountdown.from(item, BusinessDays.epochDay(System.currentTimeMillis()))
            if (countdown == null) {
                binding.itemCountdown.visibility = View.GONE
            } else {
                binding.itemCountdown.visibility = View.VISIBLE
                binding.itemCountdown.text = countdown.label
                when (countdown.urgency) {
                    CountdownUrgency.OK -> {
                        binding.itemCountdown.setBackgroundResource(R.drawable.bg_countdown_ok)
                        binding.itemCountdown.setTextColor(ContextCompat.getColor(context, R.color.sent_text))
                    }
                    CountdownUrgency.SOON -> {
                        binding.itemCountdown.setBackgroundResource(R.drawable.bg_countdown_soon)
                        binding.itemCountdown.setTextColor(ContextCompat.getColor(context, R.color.soon_text))
                    }
                    CountdownUrgency.OVERDUE -> {
                        binding.itemCountdown.setBackgroundResource(R.drawable.bg_countdown_overdue)
                        binding.itemCountdown.setTextColor(ContextCompat.getColor(context, R.color.overdue_text))
                    }
                }
            }
            binding.toggleStatusButton.text = context.getString(
                if (sent) R.string.mark_not_sent else R.string.mark_sent
            )
            binding.itemTracking.text = if (item.trackingNumber.isNullOrBlank()) {
                context.getString(R.string.no_shipping_label)
            } else {
                val carrier = item.carrierType?.label ?: item.carrier.orEmpty()
                context.getString(R.string.shipping_label) + ": " + item.trackingNumber +
                    if (carrier.isBlank()) "" else " · $carrier"
            }
            binding.root.setOnClickListener { onOpen(item) }
            binding.toggleStatusButton.setOnClickListener { onToggleStatus(item) }
            binding.itemTrackButton.setOnClickListener { onTrack(item) }
        }
    }
}
