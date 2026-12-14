package cn.ppps.forwarder.fragment

import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import cn.ppps.forwarder.App
import cn.ppps.forwarder.R
import cn.ppps.forwarder.activity.MainActivity
import cn.ppps.forwarder.adapter.SimpleCallAdapter
import cn.ppps.forwarder.core.BaseFragment
import cn.ppps.forwarder.core.Core
import cn.ppps.forwarder.databinding.FragmentSimpleBinding
import cn.ppps.forwarder.utils.AccessCheck
import cn.ppps.forwarder.utils.AccessId
import cn.ppps.forwarder.utils.AccessSetupDialog
import cn.ppps.forwarder.utils.BatchSchedule
import cn.ppps.forwarder.utils.CallHistory
import cn.ppps.forwarder.utils.EVENT_SYNC_FINISHED
import cn.ppps.forwarder.utils.JalaliDate
import cn.ppps.forwarder.utils.LocalCallStatus
import cn.ppps.forwarder.utils.PhoneUtils
import cn.ppps.forwarder.utils.ServerInfo
import cn.ppps.forwarder.utils.SettingUtils
import cn.ppps.forwarder.utils.SimpleCall
import cn.ppps.forwarder.workers.SyncScheduler
import com.jeremyliao.liveeventbus.LiveEventBus
import com.xuexiang.xpage.annotation.Page
import com.xuexiang.xui.widget.actionbar.TitleBar
import com.xuexiang.xui.widget.dialog.materialdialog.MaterialDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/**
 * Default screen for personnel: a plain list of the phone's calls, newest first, with Persian date
 * filtering and the delivery state of every call. Opening the app or pressing "Sync now" reports
 * online, sends pending logs and queues calls that were missed.
 */
@Page(name = "Calls")
class SimpleFragment : BaseFragment<FragmentSimpleBinding?>() {

    private val adapter = SimpleCallAdapter()
    private var selectedDateKey: Int? = null
    private var allCalls: List<SimpleCall> = emptyList()
    private var dateKeys: List<Int> = emptyList()
    private var loadJob: Job? = null
    private val refreshHandler = Handler(Looper.getMainLooper())
    private val refreshRunnable = object : Runnable {
        override fun run() {
            renderHeader()
            loadCalls()
            refreshHandler.postDelayed(this, REFRESH_INTERVAL_MS)
        }
    }

    override fun viewBindingInflate(inflater: LayoutInflater, container: ViewGroup): FragmentSimpleBinding =
        FragmentSimpleBinding.inflate(inflater, container, false)

    //The simple screen draws its own compact header, no second title bar
    override fun initTitle(): TitleBar? = null

    override fun initViews() {
        binding!!.recyclerCalls.layoutManager = LinearLayoutManager(requireContext())
        binding!!.recyclerCalls.adapter = adapter
    }

    override fun initListeners() {
        binding!!.btnMenu.setOnClickListener { (activity as? MainActivity)?.openMenu() }
        binding!!.btnAccess.setOnClickListener { showAccessDialog() }
        binding!!.layoutAccess.setOnClickListener { showAccessDialog() }
        binding!!.btnSync.setOnClickListener { syncNow() }
        binding!!.btnFilter.setOnClickListener { showDateFilter() }

        LiveEventBus.get(EVENT_SYNC_FINISHED, Boolean::class.java).observe(viewLifecycleOwner) { ok ->
            if (binding == null) return@observe
            binding!!.progressSync.visibility = View.GONE
            binding!!.btnSync.isEnabled = true
            if (ok) {
                binding!!.tvSyncState.text = getString(R.string.simple_synced_just_now)
                loadCalls()
            } else {
                binding!!.tvSyncState.text = getString(R.string.simple_sync_failed)
            }
            renderHeader()
        }
    }

    override fun onResume() {
        super.onResume()
        if (binding == null) return
        renderHeader()
        loadCalls()
        //Delivery state changes in background workers; keep the list status fresh while visible
        refreshHandler.removeCallbacks(refreshRunnable)
        refreshHandler.postDelayed(refreshRunnable, REFRESH_INTERVAL_MS)
    }

    override fun onPause() {
        refreshHandler.removeCallbacks(refreshRunnable)
        super.onPause()
    }

    override fun onDestroyView() {
        refreshHandler.removeCallbacks(refreshRunnable)
        super.onDestroyView()
    }

    private fun showAccessDialog() {
        AccessSetupDialog.show(requireActivity()) {
            if (binding != null) {
                renderHeader()
                loadCalls()
            }
        }
    }

    private fun syncNow() {
        if (binding == null) return
        binding!!.tvSyncState.text = getString(R.string.simple_syncing)
        binding!!.progressSync.visibility = View.VISIBLE
        binding!!.btnSync.isEnabled = false
        SyncScheduler.request(App.context)
        binding!!.root.postDelayed({
            if (binding != null && binding!!.progressSync.visibility == View.VISIBLE) {
                binding!!.progressSync.visibility = View.GONE
                binding!!.btnSync.isEnabled = true
                binding!!.tvSyncState.text = getString(R.string.simple_sync_waiting)
            }
        }, TimeUnit.SECONDS.toMillis(20))
    }

    private fun renderHeader() {
        if (binding == null) return
        binding!!.tvUser.text = ServerInfo.deviceName(SettingUtils.extraDeviceMark)
        val baseUrl = ServerInfo.baseUrl(SettingUtils.callNoteUrl, SettingUtils.netAlertUrl)
        binding!!.tvBaseUrl.text = getString(
            R.string.simple_base_url,
            baseUrl.ifBlank { getString(R.string.simple_not_configured) }
        )
        binding!!.tvSyncState.text = getString(R.string.simple_last_sync, relativeTime(SettingUtils.lastSyncTime))
        binding!!.tvOnlineState.text = getString(R.string.simple_last_online, relativeTime(SettingUtils.lastOnlineTime))
        binding!!.tvBatch.text = BatchSchedule.text(requireContext())

        val missing = AccessCheck.missing(requireContext())
        if (missing.isEmpty()) {
            binding!!.tvAccessState.text = getString(R.string.simple_access_ok)
            binding!!.tvAccessState.setTextColor(android.graphics.Color.parseColor("#2E7D32"))
            binding!!.imgAccess.setImageResource(R.drawable.ic_round_check)
        } else {
            binding!!.tvAccessState.text = getString(R.string.simple_access_missing, missing.size)
            binding!!.tvAccessState.setTextColor(android.graphics.Color.parseColor("#C62828"))
            binding!!.imgAccess.setImageResource(R.drawable.ic_round_cancel)
        }
    }

    private fun loadCalls() {
        loadJob?.cancel()
        loadJob = lifecycleScope.launch {
            val hasCallLog = AccessCheck.isRuntimeGranted(App.context, AccessId.CALL_LOG)
            if (!hasCallLog) {
                allCalls = emptyList()
                dateKeys = emptyList()
                renderCalls(getString(R.string.simple_permission_needed))
                return@launch
            }
            val loaded = withContext(Dispatchers.IO) {
                try {
                    val calls = PhoneUtils.getCallInfoList(0, MAX_ROWS, 0, null)
                    val local = Core.msg.getCallMessagesSince(0L).map {
                        LocalCallStatus(
                            it.msg.from,
                            it.msg.callDateLong,
                            CallHistory.statusOf(it.logsList.map { log -> log.forwardStatus })
                        )
                    }
                    CallHistory.merge(calls, local)
                } catch (e: Exception) {
                    emptyList()
                }
            }
            allCalls = loaded
            dateKeys = loaded.map { JalaliDate.key(it.info.dateLong) }.distinct()
            renderCalls(null)
        }
    }

    private fun renderCalls(emptyMessage: String?) {
        if (binding == null) return
        val shown = selectedDateKey?.let { key ->
            allCalls.filter { JalaliDate.key(it.info.dateLong) == key }
        } ?: allCalls
        adapter.submit(shown)
        binding!!.tvCount.text = getString(R.string.simple_calls_count, shown.size)
        binding!!.btnFilter.text = selectedDateKey?.let {
            getString(R.string.simple_filter_date, JalaliDate.formatKey(it))
        } ?: getString(R.string.simple_filter_all_dates)
        binding!!.tvEmpty.text = emptyMessage ?: getString(R.string.simple_no_calls)
        binding!!.tvEmpty.visibility = if (shown.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun showDateFilter() {
        val keys = dateKeys
        val labels = mutableListOf(getString(R.string.simple_filter_all_dates))
        labels.addAll(keys.map { JalaliDate.formatKey(it) })
        val selectedIndex = selectedDateKey?.let { keys.indexOf(it) + 1 } ?: 0
        MaterialDialog.Builder(requireContext())
            .title(R.string.simple_filter_title)
            .items(labels)
            .itemsCallbackSingleChoice(selectedIndex) { _: MaterialDialog?, _: View?, which: Int, _: CharSequence? ->
                selectedDateKey = if (which <= 0) null else keys[which - 1]
                renderCalls(null)
                true
            }
            .negativeText(R.string.access_close)
            .show()
    }

    private fun relativeTime(millis: Long): String {
        if (millis <= 0L) return getString(R.string.simple_never)
        val diff = System.currentTimeMillis() - millis
        if (diff < TimeUnit.MINUTES.toMillis(1)) return getString(R.string.simple_just_now)
        if (diff < TimeUnit.HOURS.toMillis(1)) {
            return getString(R.string.simple_minutes_ago, (diff / TimeUnit.MINUTES.toMillis(1)).toInt())
        }
        return JalaliDate.formatDateTime(millis)
    }

    private companion object {
        private const val MAX_ROWS = 500
        private const val REFRESH_INTERVAL_MS = 10_000L
    }
}
