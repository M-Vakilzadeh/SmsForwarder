package cn.ppps.forwarder.fragment

import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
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
import cn.ppps.forwarder.utils.DeviceNameDialog
import cn.ppps.forwarder.utils.EVENT_CALL_SYNC_PROGRESS
import cn.ppps.forwarder.utils.EVENT_ONLINE_UPDATED
import cn.ppps.forwarder.utils.EVENT_SYNC_FINISHED
import cn.ppps.forwarder.utils.JalaliDate
import cn.ppps.forwarder.utils.LocalCallStatus
import cn.ppps.forwarder.utils.Log
import cn.ppps.forwarder.utils.PhoneUtils
import cn.ppps.forwarder.utils.SaleCallLogsApi
import cn.ppps.forwarder.utils.SaleCallMonths
import cn.ppps.forwarder.utils.SaleCallSync
import cn.ppps.forwarder.utils.SaleCallSyncProgressStore
import cn.ppps.forwarder.utils.ServerInfo
import cn.ppps.forwarder.utils.ServerSetup
import cn.ppps.forwarder.utils.SettingUtils
import cn.ppps.forwarder.utils.SimpleCall
import cn.ppps.forwarder.utils.SyncThrottle
import cn.ppps.forwarder.utils.XToastUtils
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
    private var profilePromptVisible = false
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
        binding!!.btnEditDeviceName.setOnClickListener { showDeviceNameDialog() }
        binding!!.btnSync.setOnClickListener { syncNow() }
        binding!!.btnCheckServer.setOnClickListener { checkServer() }
        binding!!.btnFilter.setOnClickListener { showDateFilter() }

        LiveEventBus.get(EVENT_ONLINE_UPDATED, Long::class.java).observe(viewLifecycleOwner) {
            renderHeader()
        }

        LiveEventBus.get(EVENT_CALL_SYNC_PROGRESS, Long::class.java).observe(viewLifecycleOwner) {
            if (binding == null) return@observe
            renderSyncProgress()
            renderMonths()
        }

        LiveEventBus.get(EVENT_SYNC_FINISHED, Boolean::class.java).observe(viewLifecycleOwner) { ok ->
            if (binding == null) return@observe
            syncFailed = !ok
            syncJustFinished = ok
            if (ok) loadCalls()
            renderHeader()
            renderMonths()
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
        renderMonths()
        loadCalls()
        ensureValidProfile()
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

    private fun showDeviceNameDialog() {
        DeviceNameDialog.show(requireActivity()) {
            if (binding != null) renderHeader()
        }
    }

    //An updated or fresh install must not keep a Latin/blank name or a missing phone number
    private fun ensureValidProfile() {
        if (profilePromptVisible || binding == null) return
        val nameInvalid = ServerSetup.validName(SettingUtils.extraDeviceMark) == null
        val phoneInvalid = ServerSetup.validPhone(SettingUtils.expertPhone) == null
        if (!nameInvalid && !phoneInvalid) return
        profilePromptVisible = true
        XToastUtils.error(if (nameInvalid) R.string.name_must_be_persian else R.string.invalid_phone_number)
        DeviceNameDialog.show(requireActivity(), required = true) {
            profilePromptVisible = false
            if (binding != null) {
                renderHeader()
                loadCalls()
                syncNow()
            }
        }
    }

    private fun syncNow() {
        if (binding == null) return
        if (syncActive) {
            showSyncWaitMessage()
            return
        }
        //Throttled inside SyncScheduler: extra taps within the cooldown never start a second sync
        if (!SyncScheduler.request(App.context)) {
            showSyncWaitMessage()
            return
        }
        syncActive = true
        syncFailed = false
        syncJustFinished = false
        binding!!.progressSync.visibility = View.VISIBLE
        binding!!.tvSyncState.text = getString(R.string.simple_syncing)
    }

    private fun showSyncWaitMessage() {
        val seconds = SyncThrottle.remainingSeconds(SettingUtils.lastSyncRequestTime, System.currentTimeMillis())
        val message = if (seconds > 0L) {
            getString(R.string.simple_sync_wait_seconds, seconds)
        } else {
            getString(R.string.simple_syncing)
        }
        XToastUtils.toast(message)
    }

    private fun renderSyncState() {
        val binding = binding ?: return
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
        val phone = SettingUtils.expertPhone.trim()
        binding!!.tvPhone.text = getString(R.string.simple_phone, phone)
        binding!!.tvPhone.visibility = if (phone.isEmpty()) View.GONE else View.VISIBLE
        val baseUrl = ServerInfo.baseUrl(SettingUtils.callNoteUrl, SettingUtils.netAlertUrl)
        val shownUrl = if (baseUrl.isBlank()) {
            getString(R.string.simple_not_configured)
        } else {
            BidiFormatter.getInstance().unicodeWrap(baseUrl, TextDirectionHeuristicsCompat.LTR)
        }
        binding!!.tvBaseUrl.text = getString(R.string.simple_base_url, shownUrl)
        renderSyncState()
        renderServerCheckState()
        renderSyncProgress()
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
                            CallHistory.statusOf(
                                it.logsList.map { log -> log.forwardStatus },
                                it.msg.callSynced,
                            )
                        )
                    }
                    val completeMonths = SaleCallMonths.verifiedMonths(
                        calls,
                        SaleCallMonths.parse(SettingUtils.callSyncMonthStatus),
                    )
                    CallHistory.merge(
                        calls,
                        local,
                        serverVerification = serverCheck.verification,
                        completeMonths = completeMonths,
                    )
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

    private fun renderSyncProgress() {
        val binding = binding ?: return
        val progress = SaleCallSyncProgressStore.progress
        binding.tvSyncProgress.text = when (progress.phase) {
            SaleCallSync.PHASE_CHECKING -> getString(
                R.string.simple_sync_checking_month,
                SaleCallSync.monthLabel(progress.currentMonth),
                progress.monthIndex,
                progress.monthsTotal,
            )
            SaleCallSync.PHASE_SENDING -> getString(
                R.string.simple_sync_batch_progress,
                progress.batchIndex,
                progress.batchTotal,
                progress.batchSize,
                progress.sentCalls,
                progress.totalMissing,
            )
            SaleCallSync.PHASE_DONE -> if (progress.totalMissing > 0) {
                getString(R.string.simple_sync_done, progress.sentCalls)
            } else {
                getString(R.string.simple_sync_nothing_missing)
            }
            SaleCallSync.PHASE_FAILED -> getString(R.string.simple_sync_failed)
            else -> ""
        }
    }

    private fun renderMonths() {
        val binding = binding ?: return
        val records = SaleCallMonths.parse(SettingUtils.callSyncMonthStatus)
        val progress = SaleCallSyncProgressStore.progress
        val activeMonth = if (progress.phase == SaleCallSync.PHASE_CHECKING) progress.currentMonth else 0
        val sorted = records.values.sortedByDescending { it.month }
        binding.layoutMonths.removeAllViews()
        binding.scrollMonths.visibility = if (sorted.isEmpty() && activeMonth == 0) View.GONE else View.VISIBLE
        var activeAdded = false
        for (record in sorted) {
            val label = SaleCallSync.monthLabel(record.month)
            val (text, bg, fg) = when {
                record.month == activeMonth -> Triple(
                    getString(R.string.simple_month_checking, label), MONTH_CHECK_BG, MONTH_CHECK_FG
                )
                record.status == SaleCallMonths.STATUS_COMPLETE -> Triple(
                    getString(R.string.simple_month_complete, label), MONTH_OK_BG, MONTH_OK_FG
                )
                record.status == SaleCallMonths.STATUS_FAILED -> Triple(
                    getString(R.string.simple_month_failed, label), MONTH_FAIL_BG, MONTH_FAIL_FG
                )
                else -> Triple(
                    getString(R.string.simple_month_incomplete, label, record.missingCount), MONTH_WARN_BG, MONTH_WARN_FG
                )
            }
            if (record.month == activeMonth) activeAdded = true
            binding.layoutMonths.addView(monthChip(text, bg, fg))
        }
        if (activeMonth != 0 && !activeAdded) {
            binding.layoutMonths.addView(
                monthChip(
                    getString(R.string.simple_month_checking, SaleCallSync.monthLabel(activeMonth)),
                    MONTH_CHECK_BG,
                    MONTH_CHECK_FG,
                )
            )
        }
    }

    private fun monthChip(text: String, background: Int, foreground: Int): TextView {
        val context = requireContext()
        val chip = TextView(context)
        chip.text = text
        chip.setTextColor(foreground)
        chip.textSize = 11f
        chip.setPadding(dp(8), dp(4), dp(8), dp(4))
        val drawable = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(8).toFloat()
            setColor(background)
        }
        chip.background = drawable
        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        )
        params.marginEnd = dp(6)
        chip.layoutParams = params
        return chip
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics).toInt()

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
        private const val MONTH_OK_BG = 0xFFE8F5E9.toInt()
        private const val MONTH_OK_FG = 0xFF2E7D32.toInt()
        private const val MONTH_WARN_BG = 0xFFFFF3E0.toInt()
        private const val MONTH_WARN_FG = 0xFFE65100.toInt()
        private const val MONTH_FAIL_BG = 0xFFFFEBEE.toInt()
        private const val MONTH_FAIL_FG = 0xFFC62828.toInt()
        private const val MONTH_CHECK_BG = 0xFFE3F2FD.toInt()
        private const val MONTH_CHECK_FG = 0xFF1565C0.toInt()
    }
}
