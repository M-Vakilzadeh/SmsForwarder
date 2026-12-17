package cn.ppps.forwarder

import android.annotation.SuppressLint
import android.app.Application
import android.app.job.JobScheduler
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.location.Geocoder
import android.os.Bundle
import android.net.ConnectivityManager
import android.net.wifi.WifiManager
import android.content.res.Configuration as AndroidConfiguration
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.os.ConfigurationCompat
import androidx.lifecycle.MutableLiveData
import androidx.multidex.MultiDex
import androidx.work.Configuration
import androidx.work.WorkManager
import cn.ppps.forwarder.core.Core
import cn.ppps.forwarder.database.AppDatabase
import cn.ppps.forwarder.database.repository.FrpcRepository
import cn.ppps.forwarder.database.repository.LogsRepository
import cn.ppps.forwarder.database.repository.MsgRepository
import cn.ppps.forwarder.database.repository.RuleRepository
import cn.ppps.forwarder.database.repository.SenderRepository
import cn.ppps.forwarder.database.repository.TaskRepository
import cn.ppps.forwarder.entity.SimInfo
import cn.ppps.forwarder.receiver.BatteryReceiver
import cn.ppps.forwarder.receiver.BluetoothReceiver
import cn.ppps.forwarder.receiver.LockScreenReceiver
import cn.ppps.forwarder.receiver.NetworkChangeReceiver
import cn.ppps.forwarder.workers.DailyForwardWorker
import cn.ppps.forwarder.workers.HeartbeatWorker
import cn.ppps.forwarder.workers.NetAlertWorker
import cn.ppps.forwarder.workers.CallNoteWorker
import cn.ppps.forwarder.workers.UpdateCheckWorker
import cn.ppps.forwarder.workers.ReconcileWorker
import cn.ppps.forwarder.workers.SweepWorker
import cn.ppps.forwarder.service.BluetoothScanService
import cn.ppps.forwarder.service.ForegroundService
import cn.ppps.forwarder.service.HttpServerService
import cn.ppps.forwarder.service.LocationService
import cn.ppps.forwarder.utils.ACTION_START
import cn.ppps.forwarder.utils.AppInfo
import cn.ppps.forwarder.utils.CrashReport
import cn.ppps.forwarder.utils.ForegroundNotificationChannel
import cn.ppps.forwarder.utils.FRPC_LIB_VERSION
import cn.ppps.forwarder.utils.HistoryUtils
import cn.ppps.forwarder.utils.HttpServerUtils
import cn.ppps.forwarder.utils.Log
import cn.ppps.forwarder.utils.ProximitySensorScreenHelper
import cn.ppps.forwarder.utils.AppLocale
import cn.ppps.forwarder.utils.AppLockUtils
import cn.ppps.forwarder.utils.SettingUtils
import cn.ppps.forwarder.utils.SharedPreference
import cn.ppps.forwarder.utils.SimpleMode
import cn.ppps.forwarder.utils.sdkinit.XBasicLibInit
import cn.ppps.forwarder.utils.sdkinit.XUpdateInit
import cn.ppps.forwarder.utils.tinker.TinkerLoadLibrary
import com.king.location.LocationClient
import com.xuexiang.xutil.file.FileUtils
import frpclib.Frpclib
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import java.io.BufferedWriter
import java.io.File
import java.io.FileWriter
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Suppress("DEPRECATION")
class App : Application(), Configuration.Provider by Core {

    val applicationScope = CoroutineScope(SupervisorJob())
    val database by lazy { AppDatabase.getInstance(this) }
    val frpcRepository by lazy { FrpcRepository(database.frpcDao()) }
    val msgRepository by lazy { MsgRepository(database.msgDao()) }
    val logsRepository by lazy { LogsRepository(database.logsDao()) }
    val ruleRepository by lazy { RuleRepository(database.ruleDao()) }
    val senderRepository by lazy { SenderRepository(database.senderDao()) }
    val taskRepository by lazy { TaskRepository(database.taskDao()) }

    companion object {
        const val TAG: String = "SmsForwarder"

        @SuppressLint("StaticFieldLeak")
        lateinit var context: Context

        //应用锁：本次会话是否已解锁（进程存活期间有效；退到后台会重置为 false 要求重新解锁）
        @Volatile
        var appUnlocked: Boolean = false

        //自定义模板可用变量标签
        var COMMON_TAG_MAP: MutableMap<String, String> = mutableMapOf()
        var SMS_TAG_MAP: MutableMap<String, String> = mutableMapOf()
        var CALL_TAG_MAP: MutableMap<String, String> = mutableMapOf()
        var APP_TAG_MAP: MutableMap<String, String> = mutableMapOf()
        var LOCATION_TAG_MAP: MutableMap<String, String> = mutableMapOf()
        var BATTERY_TAG_MAP: MutableMap<String, String> = mutableMapOf()
        var NETWORK_TAG_MAP: MutableMap<String, String> = mutableMapOf()

        //通话类型：1.来电挂机 2.去电挂机 3.未接来电 4.来电提醒 5.来电接通 6.去电拨出
        var CALL_TYPE_MAP: MutableMap<String, String> = mutableMapOf()
        //English call type labels for payload templates (independent of UI language)
        var PAYLOAD_CALL_TYPE_MAP: MutableMap<String, String> = mutableMapOf()
        var FILED_MAP: MutableMap<String, String> = mutableMapOf()
        var CHECK_MAP: MutableMap<String, String> = mutableMapOf()
        var SIM_SLOT_MAP: MutableMap<String, String> = mutableMapOf()
        var FORWARD_STATUS_MAP: MutableMap<Int, String> = mutableMapOf()
        var BARK_LEVEL_MAP: MutableMap<String, String> = mutableMapOf()
        var BARK_ENCRYPTION_ALGORITHM_MAP: MutableMap<String, String> = mutableMapOf()

        //已插入SIM卡信息
        var SimInfoList: MutableMap<Int, SimInfo> = mutableMapOf()

        //已安装App信息
        var LoadingAppList = false
        var UserAppList: MutableList<AppInfo> = mutableListOf()
        var SystemAppList: MutableList<AppInfo> = mutableListOf()

        /**
         * @return 当前app是否是调试开发模式
         */
        var isDebug: Boolean = BuildConfig.DEBUG

        //Old keep-alive state fields kept for setting compatibility; ForegroundService runs the keep-alive now
        val mEndDate = MutableLiveData<String>() //结束时间
        val mLastTimer = MutableLiveData<String>() //上次存活时间
        val mTimer = MutableLiveData<String>() //存活时间
        val mStatus = MutableLiveData<Boolean>().apply { value = true } //运行状态

        //Location相关
        val LocationClient by lazy { LocationClient(context) }
        val Geocoder by lazy { Geocoder(context) }
        val DateFormat by lazy { SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()) }

        //Frpclib是否已经初始化
        var FrpclibInited = false

        //是否需要在拼接字符串时添加空格
        var isNeedSpaceBetweenWords = false
    }

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base)
        //解决4.x运行崩溃的问题
        MultiDex.install(this)
    }

    override fun onCreate() {
        super.onCreate()
        context = applicationContext
        //Non-main processes (for example WorkManager multiprocess) must not initialize the whole app
        if (!isMainProcess()) return

        // Set up the global uncaught exception handler
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            throwable.printStackTrace()
            try {
                val report = CrashReport.format(
                    throwable, thread.name,
                    "${BuildConfig.VERSION_NAME}(${BuildConfig.VERSION_CODE})",
                    "${Build.MANUFACTURER} ${Build.MODEL}", Build.VERSION.SDK_INT
                )
                val currentDateTime = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                //Private cache plus Android/data/<package>/files/logs, which can be copied off over USB
                listOfNotNull(File(cacheDir, "logs"), getExternalFilesDir("logs")).forEach { logDir ->
                    try {
                        if (!logDir.exists()) logDir.mkdirs()
                        BufferedWriter(FileWriter(File(logDir, "crash_$currentDateTime.txt"), true)).use { it.append(report) }
                    } catch (ex: IOException) {
                        ex.printStackTrace()
                    }
                }
            } catch (ex: Throwable) {
                ex.printStackTrace()
            }
            //使用默认的处理方式让APP停止运行
            defaultHandler?.uncaughtException(thread, throwable)
        }

        try {
            context = applicationContext
            initLibs()

            //No app-lock password: this build is for personnel and must open without a code
            AppLockUtils.clear()

            //纯客户端模式
            if (SettingUtils.enablePureClientMode) return

            //Initialize WorkManager and remove any legacy Cactus jobs left in WorkManager/JobScheduler
            WorkManager.initialize(this, Configuration.Builder().build())
            cancelLegacyCactusKeepAlive()

            //Load the optional native frpc library
            val libPath = filesDir.absolutePath + "/libs"
            val soFile = File(libPath)
            if (soFile.exists()) {
                try {
                    TinkerLoadLibrary.installNativeLibraryPath(classLoader, soFile)
                    FrpclibInited = FileUtils.isFileExists(filesDir.absolutePath + "/libs/libgojni.so") && FRPC_LIB_VERSION == Frpclib.getVersion()
                } catch (throwable: Throwable) {
                    Log.e("APP", throwable.message.toString())
                }
            }

            //Start our own foreground keep-alive service; Android 12+ may reject background starts, which must not abort the rest
            runSafely("start foreground service") { ForegroundService.start(this) }

            //Start the local HTTP server when enabled
            if (HttpServerUtils.enableServerAutorun) {
                runSafely("start http server") {
                    Intent(this, HttpServerService::class.java).also {
                        startService(it)
                    }
                }
            }

            //Start the location service when enabled
            if (SettingUtils.enableLocation) {
                runSafely("start location service") {
                    val locationServiceIntent = Intent(this, LocationService::class.java)
                    locationServiceIntent.action = ACTION_START
                    startService(locationServiceIntent)
                }
            }

            //Listen for battery and charging changes
            val batteryReceiver = BatteryReceiver()
            val batteryFilter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
            ContextCompat.registerReceiver(this, batteryReceiver, batteryFilter, ContextCompat.RECEIVER_NOT_EXPORTED)

            //Listen for Bluetooth state changes
            val bluetoothReceiver = BluetoothReceiver()
            val filter = IntentFilter().apply {
                addAction(BluetoothDevice.ACTION_FOUND)
                addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
                addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
                addAction(BluetoothAdapter.ACTION_SCAN_MODE_CHANGED)
                addAction(BluetoothAdapter.ACTION_LOCAL_NAME_CHANGED)
                addAction(BluetoothAdapter.ACTION_CONNECTION_STATE_CHANGED)
                addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
                addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
                addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            }
            ContextCompat.registerReceiver(this, bluetoothReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
            if (SettingUtils.enableBluetooth) {
                runSafely("start bluetooth scan") {
                    val bluetoothScanServiceIntent = Intent(this, BluetoothScanService::class.java)
                    bluetoothScanServiceIntent.action = ACTION_START
                    startService(bluetoothScanServiceIntent)
                }
            }

            //Listen for network changes
            val networkReceiver = NetworkChangeReceiver()
            val networkFilter = IntentFilter().apply {
                addAction(ConnectivityManager.CONNECTIVITY_ACTION)
                addAction(WifiManager.WIFI_STATE_CHANGED_ACTION)
                addAction(WifiManager.NETWORK_STATE_CHANGED_ACTION)
            }
            ContextCompat.registerReceiver(this, networkReceiver, networkFilter, ContextCompat.RECEIVER_NOT_EXPORTED)

            //补投兜底（Sweep）：每 15 分钟重投一次待发送/失败的日志，人人都有、不需配置、关不掉
            SweepWorker.enqueuePeriodic(this)
            //启动即补投一次：App 曾被强杀多日后再次打开时（网络本就在，不会触发联网事件），立即把积压日志补出去
            SweepWorker.enqueueOnce(this)
            //每日汇总转发：按当前设置安排/取消定时任务（非每日模式会自动取消）
            //reanchor=false: a process restart must not re-anchor the daily jobs (a run that missed its slot still runs)
            DailyForwardWorker.schedule(this, reanchor = false)
            //通话记录对账（通道 C）：每 6 小时直接读通话记录批量补账，不依赖广播接收器
            ReconcileWorker.enqueuePeriodic(this)
            //心跳（通道 D）：每 30 分钟上报设备状态，把静默失败变成当天可发现
            HeartbeatWorker.enqueuePeriodic(this)
            //网络状态告警：按用户设置定时检查网络并调用其 webhook（未开启会自动取消）
            NetAlertWorker.schedule(this)
            //通话备注：批量模式安排周期发送；立即模式补发积压
            CallNoteWorker.schedule(this, reanchor = false)
            //每天检查一次 GitHub Releases 是否有新版本
            UpdateCheckWorker.enqueuePeriodic(this)

            //Listen for screen lock/unlock
            val lockScreenReceiver = LockScreenReceiver()
            val lockScreenFilter = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_USER_PRESENT)
            }
            ContextCompat.registerReceiver(this, lockScreenReceiver, lockScreenFilter, ContextCompat.RECEIVER_NOT_EXPORTED)
            //Proximity sensor screen off helper
            runSafely("refresh proximity helper") { ProximitySensorScreenHelper.refresh(this) }
            //Keep the legacy flag on so the access checklist stays complete; ForegroundService is the keep-alive now
            SettingUtils.enableCactus = true

        } catch (e: Exception) {
            e.printStackTrace()
            Log.e(TAG, "onCreate: $e")
        }
    }

    private fun runSafely(label: String, block: () -> Unit) {
        try {
            block()
        } catch (e: Exception) {
            Log.e(TAG, "$label failed: ${e.message}", e)
        }
    }

    //Older builds scheduled Cactus receivers/jobs that throw SecurityException on Android 13+; cancel them before they run
    private fun cancelLegacyCactusKeepAlive() {
        try {
            WorkManager.getInstance(this).cancelUniqueWork("com.gyf.cactus.workmanager.CactusWorker")
        } catch (e: Exception) {
            Log.w(TAG, "Cancelling legacy Cactus worker failed: ${e.message}")
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                val scheduler = getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
                for (job in scheduler.allPendingJobs) {
                    if (job.service.flattenToString().contains("com.gyf.cactus.service.CactusJobService")) {
                        scheduler.cancel(job.id)
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Cancelling legacy Cactus jobs failed: ${e.message}")
        }
    }

    /**
     * Initializes base libraries
     */
    private fun initLibs() {
        Core.init(this)
        // 配置文件初始化
        SharedPreference.init(applicationContext)
        // X library init must run before SettingUtils, whose defaults read resources via XUtil
        XBasicLibInit.init(this)
        //Simple mode is the default; every update puts the device back on simple mode
        if (SimpleMode.shouldResetOnUpdate(SettingUtils.lastVersionCode, BuildConfig.VERSION_CODE)) {
            SettingUtils.simpleMode = SimpleMode.DEFAULT
        }
        SettingUtils.lastVersionCode = BuildConfig.VERSION_CODE
        // Initialize logging
        isDebug = SettingUtils.enableDebugMode
        Log.init(applicationContext)
        // 转发历史工具类初始化
        HistoryUtils.init(applicationContext)
        // 版本更新初始化
        XUpdateInit.init(this)
        //Keep Java formatting/parsing in English so payloads, dates and numbers sent to the server never change
        Locale.setDefault(AppLocale.PAYLOAD_LOCALE)
        //Restore the standard per-app language selection (system / English / Persian)
        AppLocale.restoreSaved()
        switchLanguage(AppLocale.effectiveLocale(this))
        //Create the silent and vibrate notification channels according to the user's choice
        ForegroundNotificationChannel.ensure(this)
        //No app-lock password in this build
        AppLockUtils.clear()
    }

    private fun isMainProcess(): Boolean {
        val name = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            getProcessName()
        } else {
            try {
                File("/proc/self/cmdline").readText().trimEnd('\u0000')
            } catch (e: Exception) {
                packageName
            }
        }
        return name == packageName
    }

    override fun onConfigurationChanged(newConfig: AndroidConfiguration) {
        super.onConfigurationChanged(newConfig)
        val locale = ConfigurationCompat.getLocales(newConfig).get(0) ?: Locale.getDefault()
        switchLanguage(locale)
    }

    //Switch the localized tag maps when the app language changes
    private fun switchLanguage(newLocale: Locale) {
        isNeedSpaceBetweenWords = !newLocale.language.contains("zh")

        //Build tag labels with the selected UI locale even outside AppCompat activity contexts
        val localized = AppLocale.localizedContext(this)
        fun label(id: Int): String = localized.getString(id)

        //自定义模板可用变量标签
        COMMON_TAG_MAP.clear()
        COMMON_TAG_MAP.putAll(
            mapOf(
                label(R.string.tag_receive_time) to label(R.string.insert_tag_receive_time),
                label(R.string.tag_current_time) to label(R.string.insert_tag_current_time),
                label(R.string.tag_device_name) to label(R.string.insert_tag_device_name),
                label(R.string.tag_app_version) to label(R.string.insert_tag_app_version),
            )
        )
        SMS_TAG_MAP.clear()
        SMS_TAG_MAP.putAll(
            mapOf(
                label(R.string.tag_from) to label(R.string.insert_tag_from),
                label(R.string.tag_sms) to label(R.string.insert_tag_sms),
                label(R.string.tag_card_slot) to label(R.string.insert_tag_card_slot),
                label(R.string.tag_card_subid) to label(R.string.insert_tag_card_subid),
                label(R.string.tag_contact_name) to label(R.string.insert_tag_contact_name),
                label(R.string.tag_phone_area) to label(R.string.insert_tag_phone_area),
                label(R.string.tag_rule_title) to label(R.string.insert_tag_rule_title),
            )
        )
        CALL_TAG_MAP.clear()
        CALL_TAG_MAP.putAll(
            mapOf(
                label(R.string.tag_from) to label(R.string.insert_tag_from),
                label(R.string.tag_sms) to label(R.string.insert_tag_msg),
                label(R.string.tag_card_slot) to label(R.string.insert_tag_card_slot),
                label(R.string.tag_card_subid) to label(R.string.insert_tag_card_subid),
                label(R.string.tag_call_type) to label(R.string.insert_tag_call_type),
                label(R.string.tag_call_duration) to label(R.string.insert_tag_call_duration),
                label(R.string.tag_ring_seconds) to label(R.string.insert_tag_ring_seconds),
                label(R.string.tag_call_type_code) to label(R.string.insert_tag_call_type_code),
                label(R.string.tag_call_date) to label(R.string.insert_tag_call_date),
                label(R.string.tag_call_uuid) to label(R.string.insert_tag_call_uuid),
                label(R.string.tag_contact_name) to label(R.string.insert_tag_contact_name),
                label(R.string.tag_phone_area) to label(R.string.insert_tag_phone_area),
                label(R.string.tag_rule_title) to label(R.string.insert_tag_rule_title),
            )
        )
        APP_TAG_MAP.clear()
        APP_TAG_MAP.putAll(
            mapOf(
                label(R.string.tag_uid) to label(R.string.insert_tag_uid),
                label(R.string.tag_package_name) to label(R.string.insert_tag_package_name),
                label(R.string.tag_app_name) to label(R.string.insert_tag_app_name),
                label(R.string.tag_title) to label(R.string.insert_tag_title),
                label(R.string.tag_msg) to label(R.string.insert_tag_msg),
                label(R.string.tag_rule_title) to label(R.string.insert_tag_rule_title),
            )
        )
        LOCATION_TAG_MAP.clear()
        LOCATION_TAG_MAP.putAll(
            mapOf(
                label(R.string.tag_location) to label(R.string.insert_tag_location),
                label(R.string.tag_location_longitude) to label(R.string.insert_tag_location_longitude),
                label(R.string.tag_location_latitude) to label(R.string.insert_tag_location_latitude),
                label(R.string.tag_location_address) to label(R.string.insert_tag_location_address),
            )
        )
        BATTERY_TAG_MAP.clear()
        BATTERY_TAG_MAP.putAll(
            mapOf(
                label(R.string.tag_battery_pct) to label(R.string.insert_tag_battery_pct),
                label(R.string.tag_battery_status) to label(R.string.insert_tag_battery_status),
                label(R.string.tag_battery_plugged) to label(R.string.insert_tag_battery_plugged),
                label(R.string.tag_battery_info) to label(R.string.insert_tag_battery_info),
                label(R.string.tag_battery_info_simple) to label(R.string.insert_tag_battery_info_simple),
            )
        )
        NETWORK_TAG_MAP.clear()
        NETWORK_TAG_MAP.putAll(
            mapOf(
                label(R.string.tag_ipv4) to label(R.string.insert_tag_ipv4),
                label(R.string.tag_ipv6) to label(R.string.insert_tag_ipv6),
                label(R.string.tag_ip_list) to label(R.string.insert_tag_ip_list),
                label(R.string.tag_net_type) to label(R.string.insert_tag_net_type),
            )
        )

        CALL_TYPE_MAP.clear()
        CALL_TYPE_MAP.putAll(
            mapOf(
                //"0" to label(R.string.unknown_call),
                "1" to label(R.string.incoming_call_ended),
                "2" to label(R.string.outgoing_call_ended),
                "3" to label(R.string.missed_call),
                "4" to label(R.string.incoming_call_received),
                "5" to label(R.string.incoming_call_answered),
                "6" to label(R.string.outgoing_call_started),
            )
        )
        PAYLOAD_CALL_TYPE_MAP.clear()
        val payload = AppLocale.englishContext(this)
        PAYLOAD_CALL_TYPE_MAP.putAll(
            mapOf(
                "1" to payload.getString(R.string.incoming_call_ended),
                "2" to payload.getString(R.string.outgoing_call_ended),
                "3" to payload.getString(R.string.missed_call),
                "4" to payload.getString(R.string.incoming_call_received),
                "5" to payload.getString(R.string.incoming_call_answered),
                "6" to payload.getString(R.string.outgoing_call_started),
            )
        )

        FILED_MAP.clear()
        FILED_MAP.putAll(
            mapOf(
                "transpond_all" to label(R.string.rule_transpond_all),
                "phone_num" to label(R.string.rule_phone_num),
                "msg_content" to label(R.string.rule_msg_content),
                "multi_match" to label(R.string.rule_multi_match),
                "package_name" to label(R.string.rule_package_name),
                "inform_content" to label(R.string.rule_inform_content),
                "call_type" to label(R.string.rule_call_type),
                "uid" to label(R.string.rule_uid),
            )
        )

        CHECK_MAP.clear()
        CHECK_MAP.putAll(
            mapOf(
                "is" to label(R.string.rule_is),
                "notis" to label(R.string.rule_notis),
                "contain" to label(R.string.rule_contain),
                "startwith" to label(R.string.rule_startwith),
                "endwith" to label(R.string.rule_endwith),
                "notcontain" to label(R.string.rule_notcontain),
                "regex" to label(R.string.rule_regex),
            )
        )

        SIM_SLOT_MAP.clear()
        SIM_SLOT_MAP.putAll(
            mapOf(
                "ALL" to label(R.string.rule_any),
                "SIM1" to "SIM1",
                "SIM2" to "SIM2",
            )
        )

        FORWARD_STATUS_MAP.clear()
        FORWARD_STATUS_MAP.putAll(
            mapOf(
                0 to label(R.string.failed),
                1 to label(R.string.processing),
                2 to label(R.string.success),
            )
        )

        BARK_LEVEL_MAP.clear()
        BARK_LEVEL_MAP.putAll(
            mapOf(
                "critical" to label(R.string.bark_level_critical),
                "active" to label(R.string.bark_level_active),
                "timeSensitive" to label(R.string.bark_level_timeSensitive),
                "passive" to label(R.string.bark_level_passive)
            )
        )

        BARK_ENCRYPTION_ALGORITHM_MAP.clear()
        BARK_ENCRYPTION_ALGORITHM_MAP.putAll(
            mapOf(
                "none" to label(R.string.bark_encryption_algorithm_none),
                "AES128/CBC/PKCS7Padding" to "AES128/CBC/PKCS7Padding",
                "AES128/ECB/PKCS7Padding" to "AES128/ECB/PKCS7Padding",
                "AES192/CBC/PKCS7Padding" to "AES192/CBC/PKCS7Padding",
                "AES192/ECB/PKCS7Padding" to "AES192/ECB/PKCS7Padding",
                "AES256/CBC/PKCS7Padding" to "AES256/CBC/PKCS7Padding",
                "AES256/ECB/PKCS7Padding" to "AES256/ECB/PKCS7Padding",
                "AES256/GCM/NoPadding" to "AES256/GCM/NoPadding",
            )
        )
    }

}
