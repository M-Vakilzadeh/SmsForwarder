package cn.ppps.forwarder.fragment

import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.text.BidiFormatter
import androidx.core.text.TextDirectionHeuristicsCompat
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
import cn.ppps.forwarder.utils.DateRange
import cn.ppps.forwarder.utils.DateRangePickerDialog
import cn.ppps.forwarder.utils.EVENT_ONLINE_UPDATED
import cn.ppps.forwarder.utils.EVENT_SYNC_FINISHED
import cn.ppps.forwarder.utils.JalaliDate
import cn.ppps.forwarder.utils.LocalCallStatus
import cn.ppps.forwarder.utils.Log
import cn.ppps.forwarder.utils.PhoneUtils
import cn.ppps.forwarder.utils.SaleCallLogsApi
import cn.ppps.forwarder.utils.SaleCallSync
import cn.ppps.forwarder.utils.ServerInfo
import cn.ppps.forwarder.utils.SettingUtils
import cn.ppps.forwarder.utils.SimpleCall
import cn.ppps.forwarder.utils.sender.WebhookSyncUtils
import cn.ppps.forwarder.workers.SyncScheduler
import com.jeremyliao.liveeventbus.LiveEventBus
import com.xuexiang.xpage.annotation.Page
import com.xuexiang.xui.widget.actionbar.TitleBar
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
    private var range: DateRange? = DateRange.today()
    private var allCalls: List<SimpleCall> = emptyList()
    private var loadJob: Job? = null
    private var syncActive = false
    private var syncFailed = false
    private var syncJustFinished = false
    private var serverCheck = ServerCheckState()
    private var serverCheckToken = 0
    private var serverCheckJob: Job? = null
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
        binding!!.btnCheckServer.setOnClickListener { checkServer() }
        binding!!.btnFilter.setOnClickListener { showDateFilter() }

        LiveEventBus.get(EVENT_ONLINE_UPDATED, Long::class.java).observe(viewLifecycleOwner) {
            renderHeader()
        }

        LiveEventBus.get(EVENT_SYNC_FINISHED, Boolean::class.java).observe(viewLifecycleOwner) { ok ->
            if (binding == null) return@observe
            syncFailed = !ok
            syncJustFinished = ok
            if (ok) {
                loadCalls()
                checkServer()
            }
            renderHeader()
        }

        //Standard button state: disabled with a spinner while the worker is queued/running
        SyncScheduler.observe(requireContext()).observe(viewLifecycleOwner) { infos ->
            syncActive = SyncScheduler.isActive(infos)
            renderSyncState()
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
        serverCheckToken++
        serverCheckJob?.cancel()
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
        if (binding == null || syncActive) return
        //Throttled inside SyncScheduler: extra taps within the cooldown are ignored, so one click = one sync
        if (!SyncScheduler.request(App.context)) return
        syncActive = true
        syncFailed = false
        syncJustFinished = false
        binding!!.btnSync.isEnabled = false
        binding!!.progressSync.visibility = View.VISIBLE
        binding!!.tvSyncState.text = getString(R.string.simple_syncing)
    }

    private fun renderSyncState() {
        val binding = binding ?: return
        binding.btnSync.isEnabled = !syncActive
        binding.progressSync.visibility = if (syncActive) View.VISIBLE else View.GONE
        binding.tvSyncState.text = when {
            syncActive -> getString(R.string.simple_syncing)
            syncFailed -> getString(R.string.simple_sync_failed)
            syncJustFinished -> getString(R.string.simple_synced_just_now)
            else -> getString(R.string.simple_last_sync, relativeTime(SettingUtils.lastSyncTime))
        }
    }

    private fun renderHeader() {
        if (binding == null) return
        binding!!.tvUser.text = ServerInfo.deviceName(SettingUtils.extraDeviceMark)
        val baseUrl = ServerInfo.baseUrl(SettingUtils.callNoteUrl, SettingUtils.netAlertUrl)
        val shownUrl = if (baseUrl.isBlank()) {
            getString(R.string.simple_not_configured)
        } else {
            BidiFormatter.getInstance().unicodeWrap(baseUrl, TextDirectionHeuristicsCompat.LTR)
        }
        binding!!.tvBaseUrl.text = getString(R.string.simple_base_url, shownUrl)
        renderSyncState()
        renderServerCheckState()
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
                    CallHistory.merge(calls, local, serverVerification = serverCheck.verification)
                } catch (e: Exception) {
                    emptyList()
                }
            }
            allCalls = loaded
            renderCalls(null)
        }
    }

    private fun renderServerCheckState() {
        val binding = binding ?: return
        binding.btnCheckServer.isEnabled = !serverCheck.running
        binding.tvServerCheck.text = when {
            serverCheck.running -> getString(R.string.simple_checking_server)
            serverCheck.failed -> getString(R.string.simple_server_check_failed)
            serverCheck.checked -> getString(R.string.simple_server_check_result, serverCheck.synced, serverCheck.notSynced)
            else -> ""
        }
    }

    private fun resolveCheckRange(): DateRange {
        val current = range
        if (current != null) return current
        val keys = allCalls.map { JalaliDate.key(it.info.dateLong) }
        if (keys.isEmpty()) return DateRange.today()
        return DateRange(keys.minOrNull()!!, keys.maxOrNull()!!)
    }

    private fun checkServer() {
        if (binding == null || serverCheck.running) return
        val targetRange = resolveCheckRange()
        val token = ++serverCheckToken
        serverCheckJob?.cancel()
        serverCheck = ServerCheckState(running = true)
        renderServerCheckState()
        serverCheckJob = lifecycleScope.launch {
            val outcome = withContext(Dispatchers.IO) {
                try {
                    val setting = WebhookSyncUtils.resolveWebhookSetting()
                        ?: return@withContext SaleCallLogsApi.FetchResult.Failure("No webhook setting", false)
                    val user = SettingUtils.extraDeviceMark.trim()
                    if (user.isEmpty()) {
                        return@withContext SaleCallLogsApi.FetchResult.Failure("Device name is not configured", false)
                    }
                    SaleCallLogsApi.fetchRange(
                        setting,
                        SettingUtils.saleCallLogsApiKey.trim(),
                        user,
                        targetRange.from,
                        targetRange.to,
                    )
                } catch (e: Exception) {
                    SaleCallLogsApi.FetchResult.Failure(e.message ?: "Server check failed", false)
                }
            }
            if (token != serverCheckToken || binding == null) return@launch
            when (outcome) {
                is SaleCallLogsApi.FetchResult.Success -> {
                    val calls = allCalls.map { it.info }
                        .filter { targetRange.contains(JalaliDate.key(it.dateLong)) }
                    val verification = SaleCallSync.reconcile(calls, outcome.rows)
                    serverCheck = ServerCheckState(
                        checked = true,
                        synced = verification.values.count { it },
                        notSynced = verification.values.count { !it },
                        verification = verification,
                    )
                    renderHeader()
                    loadCalls()
                }
                is SaleCallLogsApi.FetchResult.Failure -> {
                    Log.w("SimpleFragment", "Server check failed: ${outcome.reason}")
                    serverCheck = ServerCheckState(failed = true)
                    renderServerCheckState()
                }
            }
        }
    }

    private fun renderCalls(emptyMessage: String?) {
        if (binding == null) return
        val shown = range?.let { picked ->
            allCalls.filter { picked.contains(JalaliDate.key(it.info.dateLong)) }
        } ?: allCalls
        adapter.submit(shown)
        binding!!.tvCount.text = getString(R.string.simple_calls_count, shown.size)
        binding!!.btnFilter.isSelected = range != null
        binding!!.btnFilter.setTypeface(binding!!.btnFilter.typeface, if (range != null) Typeface.BOLD else Typeface.NORMAL)
        binding!!.btnFilter.text = range?.let {
            getString(R.string.simple_filter_range, it.label())
        } ?: getString(R.string.simple_filter_all_dates)
        binding!!.tvEmpty.text = emptyMessage ?: getString(R.string.simple_no_calls)
        binding!!.tvEmpty.visibility = if (shown.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun showDateFilter() {
        DateRangePickerDialog.show(requireActivity(), range) { picked ->
            range = picked
            serverCheckToken++
            serverCheckJob?.cancel()
            serverCheck = ServerCheckState()
            if (binding != null) {
                renderHeader()
                renderCalls(null)
                checkServer()
            }
        }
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

    private data class ServerCheckState(
        val running: Boolean = false,
        val failed: Boolean = false,
        val checked: Boolean = false,
        val synced: Int = 0,
        val notSynced: Int = 0,
        val verification: Map<String, Boolean>? = null,
    )

    private companion object {
        private const val MAX_ROWS = 500
        private const val REFRESH_INTERVAL_MS = 10_000L
    }
}
