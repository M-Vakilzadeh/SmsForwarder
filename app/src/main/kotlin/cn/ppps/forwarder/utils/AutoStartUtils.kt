package cn.ppps.forwarder.utils

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import cn.ppps.forwarder.R
import java.util.Locale

/**
 * Opens the manufacturer's autostart/permission screen. Android has no API to read or change the
 * autostart permission, so the app can only take the person to the right screen and explain what to
 * allow there.
 */
object AutoStartUtils {

    //Best-effort list of OEM autostart screens; the last entries only open the vendor's security app.
    private val screens: Map<String, List<String>> = mapOf(
        "Xiaomi" to listOf(
            "com.miui.securitycenter/com.miui.permcenter.autostart.AutoStartManagementActivity",
            "com.miui.securitycenter"
        ),
        "samsung" to listOf(
            "com.samsung.android.sm_cn/com.samsung.android.sm.ui.ram.AutoRunActivity",
            "com.samsung.android.sm_cn/com.samsung.android.sm.ui.appmanagement.AppManagementActivity",
            "com.samsung.android.sm_cn/com.samsung.android.sm.ui.cstyleboard.SmartManagerDashBoardActivity",
            "com.samsung.android.sm_cn/.ui.ram.RamActivity",
            "com.samsung.android.sm_cn/.app.dashboard.SmartManagerDashBoardActivity",
            "com.samsung.android.sm/com.samsung.android.sm.ui.ram.AutoRunActivity",
            "com.samsung.android.sm/com.samsung.android.sm.ui.appmanagement.AppManagementActivity",
            "com.samsung.android.sm/com.samsung.android.sm.ui.cstyleboard.SmartManagerDashBoardActivity",
            "com.samsung.android.sm/.ui.ram.RamActivity",
            "com.samsung.android.sm/.app.dashboard.SmartManagerDashBoardActivity",
            "com.samsung.android.lool/com.samsung.android.sm.ui.battery.BatteryActivity",
            "com.samsung.android.sm_cn",
            "com.samsung.android.sm"
        ),
        "HUAWEI" to listOf(
            "com.huawei.systemmanager/.startupmgr.ui.StartupNormalAppListActivity",
            "com.huawei.systemmanager/.appcontrol.activity.StartupAppControlActivity",
            "com.huawei.systemmanager/.optimize.process.ProtectActivity",
            "com.huawei.systemmanager/.optimize.bootstart.BootStartActivity",
            "com.huawei.systemmanager"
        ),
        "vivo" to listOf(
            "com.iqoo.secure/.ui.phoneoptimize.BgStartUpManager",
            "com.iqoo.secure/.safeguard.PurviewTabActivity",
            "com.vivo.permissionmanager/.activity.BgStartUpManagerActivity",
            "com.iqoo.secure",
            "com.vivo.permissionmanager"
        ),
        "Meizu" to listOf(
            "com.meizu.safe/.permission.SmartBGActivity",
            "com.meizu.safe/.permission.PermissionMainActivity",
            "com.meizu.safe"
        ),
        "OPPO" to listOf(
            "com.coloros.safecenter/.startupapp.StartupAppListActivity",
            "com.coloros.safecenter/.permission.startup.StartupAppListActivity",
            "com.oppo.safe/.permission.startup.StartupAppListActivity",
            "com.coloros.oppoguardelf/com.coloros.powermanager.fuelgaue.PowerUsageModelActivity",
            "com.coloros.safecenter/com.coloros.privacypermissionsentry.PermissionTopActivity",
            "com.coloros.safecenter",
            "com.oppo.safe",
            "com.coloros.oppoguardelf"
        ),
        "oneplus" to listOf(
            "com.oneplus.security/.chainlaunch.view.ChainLaunchAppListActivity",
            "com.oneplus.security"
        ),
        "letv" to listOf(
            "com.letv.android.letvsafe/.AutobootManageActivity",
            "com.letv.android.letvsafe/.BackgroundAppManageActivity",
            "com.letv.android.letvsafe"
        ),
        "zte" to listOf("com.zte.heartyservice/.autorun.AppAutoRunManager", "com.zte.heartyservice"),
        "F" to listOf("com.gionee.softmanager/.MainActivity", "com.gionee.softmanager"),
        "smartisanos" to listOf("com.smartisanos.security/.invokeHistory.InvokeHistoryActivity", "com.smartisanos.security"),
        "360" to listOf("com.yulong.android.coolsafe/.ui.activity.autorun.AutoRunListActivity", "com.yulong.android.coolsafe"),
        "ulong" to listOf("com.yulong.android.coolsafe/.ui.activity.autorun.AutoRunListActivity", "com.yulong.android.coolsafe"),
        "coolpad" to listOf("com.yulong.android.security/com.yulong.android.seccenter.tabbarmain", "com.yulong.android.security"),
        "lenovo" to listOf("com.lenovo.security/.purebackground.PureBackgroundActivity", "com.lenovo.security"),
        "htc" to listOf("com.htc.pitroad/.landingpage.activity.LandingPageActivity", "com.htc.pitroad"),
        "asus" to listOf("com.asus.mobilemanager/.MainActivity", "com.asus.mobilemanager"),
    )

    fun tips(context: Context): String = context.getString(
        when (Build.BRAND.lowercase(Locale.ROOT)) {
            "huawei" -> R.string.auto_start_huawei
            "honor" -> R.string.auto_start_honor
            "xiaomi" -> R.string.auto_start_xiaomi
            "redmi" -> R.string.auto_start_redmi
            "oppo" -> R.string.auto_start_oppo
            "vivo" -> R.string.auto_start_vivo
            "meizu" -> R.string.auto_start_meizu
            "samsung" -> R.string.auto_start_samsung
            "letv" -> R.string.auto_start_letv
            "smartisan" -> R.string.auto_start_smartisan
            else -> R.string.auto_start_unknown
        }
    )

    /** Opens the OEM autostart screen, or the app details page when no known screen exists. */
    fun open(context: Context) {
        val list = screens.entries.firstOrNull {
            Build.MANUFACTURER.equals(it.key, ignoreCase = true)
        }?.value.orEmpty()
        for (candidate in list) {
            try {
                val intent = if (candidate.contains("/")) {
                    Intent().apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        component = ComponentName.unflattenFromString(candidate)
                    }
                } else {
                    context.packageManager.getLaunchIntentForPackage(candidate)
                } ?: continue
                context.startActivity(intent)
                return
            } catch (e: Exception) {
                Log.e("AutoStartUtils", "Could not open $candidate: ${e.message}")
            }
        }
        openAppDetails(context)
    }

    fun appDetailsIntent(context: Context): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            data = Uri.fromParts("package", context.packageName, null)
        }

    fun openAppDetails(context: Context) {
        try {
            context.startActivity(appDetailsIntent(context))
        } catch (e: Exception) {
            Log.e("AutoStartUtils", "Could not open app details: ${e.message}")
            try {
                context.startActivity(Intent(Settings.ACTION_SETTINGS).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) })
            } catch (ignored: Exception) {
                XToastUtils.info(R.string.unsupport)
            }
        }
    }
}
