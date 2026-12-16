package cn.ppps.forwarder.adapter

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import cn.ppps.forwarder.App
import cn.ppps.forwarder.R
import cn.ppps.forwarder.databinding.ItemSimpleCallBinding
import cn.ppps.forwarder.utils.CallHistory
import cn.ppps.forwarder.utils.JalaliDate
import cn.ppps.forwarder.utils.SimpleCall

/** One row of the simple call list: contact, Persian date and delivery state. */
class SimpleCallAdapter : RecyclerView.Adapter<SimpleCallAdapter.ViewHolder>() {

    private var items: List<SimpleCall> = emptyList()

    fun submit(list: List<SimpleCall>) {
        items = list
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemSimpleCallBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = items[position]
        val call = item.info
        val context = holder.binding.root.context

        holder.binding.imgType.setImageResource(call.typeImageId)

        val name = call.name.ifBlank { call.number.ifBlank { context.getString(R.string.unknown_number) } }
        holder.binding.tvName.text = name
        holder.binding.tvNumber.text = if (call.name.isNotBlank() && call.number.isNotBlank()) call.number else ""
        holder.binding.tvNumber.visibility = if (holder.binding.tvNumber.text.isNullOrEmpty()) View.GONE else View.VISIBLE
        holder.binding.tvTime.text = buildString {
            append(callTypeLabel(call.type))
            append(" · ")
            append(JalaliDate.formatDateTime(call.dateLong))
        }

        holder.binding.tvDuration.text = when {
            call.duration <= 0 -> ""
            call.type == 3 -> context.getString(R.string.simple_ring_duration, call.duration)
            else -> context.getString(R.string.simple_duration, call.duration)
        }

        val (statusText, statusColor) = when {
            item.serverVerified == true -> context.getString(R.string.simple_status_synced) to Color.parseColor("#2E7D32")
            item.serverVerified == false -> context.getString(R.string.simple_status_not_synced) to Color.parseColor("#C62828")
            item.status == CallHistory.SENT -> context.getString(R.string.simple_status_sent) to Color.parseColor("#2E7D32")
            item.status == CallHistory.PENDING -> context.getString(R.string.simple_status_pending) to Color.parseColor("#EF6C00")
            else -> context.getString(R.string.simple_status_failed) to Color.parseColor("#C62828")
        }
        holder.binding.tvStatus.text = statusText
        holder.binding.tvStatus.setTextColor(statusColor)
    }

    override fun getItemCount(): Int = items.size

    private fun callTypeLabel(type: Int): String = App.CALL_TYPE_MAP[type.toString()] ?: ""

    class ViewHolder(val binding: ItemSimpleCallBinding) : RecyclerView.ViewHolder(binding.root)
}
