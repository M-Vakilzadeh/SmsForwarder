package cn.ppps.forwarder.utils

import android.location.Criteria
import cn.ppps.forwarder.R
import com.xuexiang.xutil.resource.ResUtils.getString

class SettingUtils private constructor() {
    companion object {

        //是否启动时检查更新
        var autoCheckUpdate: Boolean by SharedPreference(AUTO_CHECK_UPDATE, true)

        //是否加入SmsF预览体验计划
        var joinPreviewProgram: Boolean by SharedPreference(JOIN_PREVIEW_PROGRAM, false)
        var lastNotifiedUpdateTag: String by SharedPreference(LAST_NOTIFIED_UPDATE_TAG, "")

        //是否同意隐私政策
        var isAgreePrivacy: Boolean by SharedPreference(IS_AGREE_PRIVACY_KEY, false)

        //是否转发短信
        var enableSms: Boolean by SharedPreference(SP_ENABLE_SMS, false)

        //是否转发通话
        var enablePhone: Boolean by SharedPreference(SP_ENABLE_PHONE, false)

        //是否转发通话——来电挂机
        var enableCallType1: Boolean by SharedPreference(SP_ENABLE_CALL_TYPE_1, false)

        //是否转发通话——去电挂机
        var enableCallType2: Boolean by SharedPreference(SP_ENABLE_CALL_TYPE_2, false)

        //是否转发通话——未接来电
        var enableCallType3: Boolean by SharedPreference(SP_ENABLE_CALL_TYPE_3, false)

        //是否转发通话——来电提醒
        var enableCallType4: Boolean by SharedPreference(SP_ENABLE_CALL_TYPE_4, false)

        //是否转发通话——来电接通
        var enableCallType5: Boolean by SharedPreference(SP_ENABLE_CALL_TYPE_5, false)

        //是否转发通话——去电拨出
        var enableCallType6: Boolean by SharedPreference(SP_ENABLE_CALL_TYPE_6, false)

        //是否转发应用通知
        var enableAppNotify: Boolean by SharedPreference(SP_ENABLE_APP_NOTIFY, false)

        //是否接受短信指令
        var enableSmsCommand: Boolean by SharedPreference(SP_ENABLE_SMS_COMMAND, false)
        var smsCommandSafePhone: String by SharedPreference(SP_SMS_COMMAND_SAFE_PHONE, "")

        //是否靠近听筒关屏
        var enableCloseToEarpieceTurnOffScreen: Boolean by SharedPreference(SP_ENABLE_CLOSE_TO_EARPIECE_TURN_OFF_SCREEN, false)

        //是否转发应用通知——自动消除通知
        var enableCancelAppNotify: Boolean by SharedPreference(SP_ENABLE_CANCEL_APP_NOTIFY, false)

        //是否转发应用通知——自动消除额外APP通知
        var cancelExtraAppNotify: String by SharedPreference(SP_CANCEL_EXTRA_APP_NOTIFY, "")

        //是否转发应用通知——关键词黑名单（一行一个，支持正则，命中标题或内容则不转发）
        var appNotifyBlacklist: String by SharedPreference(SP_APP_NOTIFY_BLACKLIST, "")

        //是否转发应用通知——仅锁屏状态
        var enableNotUserPresent: Boolean by SharedPreference(SP_ENABLE_NOT_USER_PRESENT, false)

        //是否加载应用列表
        var enableLoadAppList: Boolean by SharedPreference(ENABLE_LOAD_APP_LIST, false)

        //是否加载应用列表——用户应用
        var enableLoadUserAppList: Boolean by SharedPreference(ENABLE_LOAD_USER_APP_LIST, false)

        //是否加载应用列表——系统应用
        var enableLoadSystemAppList: Boolean by SharedPreference(ENABLE_LOAD_SYSTEM_APP_LIST, false)

        //过滤多久内重复消息
        var duplicateMessagesLimits: Int by SharedPreference(SP_DUPLICATE_MESSAGES_LIMITS, 0)

        //免打扰(禁用转发)时间段——开始
        var silentPeriodStart: Int by SharedPreference(SP_SILENT_PERIOD_START, 0)

        //免打扰(禁用转发)时间段——结束
        var silentPeriodEnd: Int by SharedPreference(SP_SILENT_PERIOD_END, 0)

        //免打扰(禁用转发)时间段——记录日志
        var enableSilentPeriodLogs: Boolean by SharedPreference(SP_ENABLE_SILENT_PERIOD_LOGS, false)

        //是否不在最近任务列表中显示
        var enableExcludeFromRecents: Boolean by SharedPreference(SP_ENABLE_EXCLUDE_FROM_RECENTS, false)

        //是否启用Cactus增强保活措施
        var enableCactus: Boolean by SharedPreference(SP_ENABLE_CACTUS, false)

        //是否播放静音音乐
        var enablePlaySilenceMusic: Boolean by SharedPreference(SP_ENABLE_PLAY_SILENCE_MUSIC, false)

        //是否启用1像素
        var enableOnePixelActivity: Boolean by SharedPreference(SP_ENABLE_ONE_PIXEL_ACTIVITY, false)

        //无声音乐唤醒间隔（秒，越大越省电）
        var musicInterval: Int by SharedPreference(SP_MUSIC_INTERVAL, 10)

        //请求接口失败重试次数（默认 3：伊朗移动数据不稳定，0 次意味着一次失败即永久丢失）
        var requestRetryTimes: Int by SharedPreference(SP_REQUEST_RETRY_TIMES, 3)

        //请求接口失败重试间隔（秒）
        var requestDelayTime: Int by SharedPreference(SP_REQUEST_DELAY_TIME, 1)

        //请求接口失败超时时间（秒，默认 30：伊朗移动数据下 10s 过于紧张）
        var requestTimeout: Int by SharedPreference(SP_REQUEST_TIMEOUT, 30)

        //转发时机：0=实时，1=每日汇总（默认实时，保持原行为）
        var forwardTiming: Int by SharedPreference(SP_FORWARD_TIMING, FORWARD_TIMING_REALTIME)
        //每日汇总转发时间（timePeriodOption 下标，126=21:00）——仅「每天定时」间隔下生效
        var dailyForwardTime: Int by SharedPreference(SP_DAILY_FORWARD_TIME, 126)
        //定时汇总周期（分钟），默认 1440=每天定时
        var batchIntervalMinutes: Int by SharedPreference(SP_BATCH_INTERVAL_MINUTES, BATCH_INTERVAL_DAILY)
        //每日汇总包含通话记录（默认开：本项目以通话 KPI 为主）
        var dailyIncludeCall: Boolean by SharedPreference(SP_DAILY_INCLUDE_CALL, true)
        //每日汇总包含短信（默认关）
        var dailyIncludeSms: Boolean by SharedPreference(SP_DAILY_INCLUDE_SMS, false)

        //最近一次转发成功的时间戳（毫秒），供心跳上报
        var lastForwardSuccessTime: Long by SharedPreference(SP_LAST_FORWARD_SUCCESS_TIME, 0L)

        //Simple mode is the default; the full expert UI is opened from the left menu
        var simpleMode: Boolean by SharedPreference(SP_SIMPLE_MODE, SimpleMode.DEFAULT)
        var lastVersionCode: Int by SharedPreference(SP_LAST_VERSION_CODE, 0)

        //Last successful online report and last completed sync, shown on the simple screen
        var lastOnlineTime: Long by SharedPreference(SP_LAST_ONLINE_TIME, 0L)
        var lastSyncTime: Long by SharedPreference(SP_LAST_SYNC_TIME, 0L)
        var lastSyncRequestTime: Long by SharedPreference(SP_LAST_SYNC_REQUEST_TIME, 0L)

        //API key for the read-only sale_call_logs query endpoint
        var saleCallLogsApiKey: String by SharedPreference(SP_SALE_CALL_LOGS_API_KEY, DEFAULT_SALE_CALL_LOGS_API_KEY)

        //Persisted per-month sync status for the full call-log batch sync
        var callSyncMonthStatus: String by SharedPreference(SP_CALL_SYNC_MONTH_STATUS, "")
        var callSyncLastCheckTime: Long by SharedPreference(SP_CALL_SYNC_LAST_CHECK_TIME, 0L)

        //UI language selection: "" = follow system, "en" = English, "fa" = Persian
        var appLanguageTag: String by SharedPreference(SP_APP_LANGUAGE_TAG, "")

        //Vibrate the always-on service notification; off by default
        var enableNotificationVibration: Boolean by SharedPreference(SP_ENABLE_NOTIFICATION_VIBRATION, DEFAULT_NOTIFICATION_VIBRATION)

        //Set after the first sync has queued the whole call log; later syncs use the routine window
        var callHistorySeeded: Boolean by SharedPreference(SP_CALL_HISTORY_SEEDED, false)

        //The person was sent to the OEM autostart screen / restricted-settings screen
        var autostartConfirmed: Boolean by SharedPreference(SP_AUTOSTART_CONFIRMED, false)
        var restrictedConfirmed: Boolean by SharedPreference(SP_RESTRICTED_CONFIRMED, false)

        //应用锁密码哈希（SHA-256），空=未设锁
        var appLockHash: String by SharedPreference(SP_APP_LOCK_HASH, "")

        //网络告警：开关 / webhook 地址 / 周期（分钟，默认 60）
        var netAlertEnabled: Boolean by SharedPreference(SP_NET_ALERT_ENABLED, false)
        var netAlertUrl: String by SharedPreference(SP_NET_ALERT_URL, "")
        var netAlertInterval: Int by SharedPreference(SP_NET_ALERT_INTERVAL, 60)

        //通话备注：开关 / 地址 / 展示方式 / 发送方式 / 批量周期（分钟，默认 60）
        var callNoteEnabled: Boolean by SharedPreference(SP_CALL_NOTE_ENABLED, false)
        var callNoteUrl: String by SharedPreference(SP_CALL_NOTE_URL, "")
        var callNoteDisplayMode: Int by SharedPreference(SP_CALL_NOTE_DISPLAY_MODE, CALL_NOTE_DISPLAY_POPUP)
        var callNoteSendMode: Int by SharedPreference(SP_CALL_NOTE_SEND_MODE, CALL_NOTE_SEND_REALTIME)
        var callNoteBatchInterval: Int by SharedPreference(SP_CALL_NOTE_BATCH_INTERVAL, 60)
        var callNoteBatchTime: Int by SharedPreference(SP_CALL_NOTE_BATCH_TIME, 84)

        //通知内容
        var notifyContent: String by SharedPreference(SP_NOTIFY_CONTENT, getString(R.string.notification_content))

        //设备名称
        var extraDeviceMark: String by SharedPreference(SP_EXTRA_DEVICE_MARK, "")
        //Persian expert name's phone number, used by the server to resolve the official expert name
        var expertPhone: String by SharedPreference(SP_EXPERT_PHONE, "")

        //SIM1主键
        var subidSim1: Int by SharedPreference(SP_SUBID_SIM1, 0)

        //SIM2主键
        var subidSim2: Int by SharedPreference(SP_SUBID_SIM2, 0)

        //SIM1备注
        var extraSim1: String by SharedPreference(SP_EXTRA_SIM1, "")

        //SIM2备注
        var extraSim2: String by SharedPreference(SP_EXTRA_SIM2, "")

        //是否启用自定义模板
        var enableSmsTemplate: Boolean by SharedPreference(SP_ENABLE_SMS_TEMPLATE, false)

        //自定义模板
        var smsTemplate: String by SharedPreference(SP_SMS_TEMPLATE, "")

        //是否纯客户端模式
        var enablePureClientMode: Boolean by SharedPreference(SP_PURE_CLIENT_MODE, false)

        //是否纯任务模式
        var enablePureTaskMode: Boolean by SharedPreference(SP_PURE_TASK_MODE, false)

        //是否调试模式
        var enableDebugMode: Boolean by SharedPreference(SP_DEBUG_MODE, false)

        //是否启用定位功能
        var enableLocation: Boolean by SharedPreference(SP_LOCATION, false)

        //设置位置精度：高精度
        var locationAccuracy: Int by SharedPreference(SP_LOCATION_ACCURACY, Criteria.ACCURACY_FINE)

        //设置电量消耗：低电耗
        var locationPowerRequirement: Int by SharedPreference(SP_LOCATION_POWER_REQUIREMENT, Criteria.POWER_LOW)

        //设置位置更新最小时间间隔（单位：毫秒）； 默认间隔：10000毫秒，最小间隔：1000毫秒
        var locationMinInterval: Long by SharedPreference(SP_LOCATION_MIN_INTERVAL, 10000L)

        //设置位置更新最小距离（单位：米）；默认距离：0米
        var locationMinDistance: Int by SharedPreference(SP_LOCATION_MIN_DISTANCE, 0)

        //是否跟随系统语言
        //var isFlowSystemLanguage: Boolean by SharedPreference(SP_IS_FLOW_SYSTEM_LANGUAGE, false)

        //是否启用发现蓝牙设备服务
        var enableBluetooth: Boolean by SharedPreference(SP_BLUETOOTH, false)

        //扫描蓝牙设备间隔
        var bluetoothScanInterval: Long by SharedPreference(SP_BLUETOOTH_SCAN_INTERVAL, 10000L)

        //是否忽略匿名设备
        var bluetoothIgnoreAnonymous: Boolean by SharedPreference(SP_BLUETOOTH_IGNORE_ANONYMOUS, true)
    }

    init {
        throw UnsupportedOperationException("u can't instantiate me...")
    }
}