package cn.ppps.forwarder.utils

import android.app.Activity
import android.view.LayoutInflater
import android.view.View
import android.widget.TextView
import cn.ppps.forwarder.R
import cn.ppps.forwarder.databinding.DialogAccessSetupBinding
import cn.ppps.forwarder.databinding.ItemAccessRowBinding
import com.hjq.permissions.OnPermissionCallback
import com.hjq.permissions.XXPermissions
import com.hjq.permissions.permission.PermissionLists
import com.hjq.permissions.permission.base.IPermission
import com.xuexiang.xui.widget.dialog.materialdialog.DialogAction
import com.xuexiang.xui.widget.dialog.materialdialog.MaterialDialog

/**
 * Shows every required access item with its current state and a way to fix it.
 *
 * Runtime permissions are requested in one system prompt. Battery optimization uses the system
 * exemption dialog. Autostart and "restricted settings" have no readable state on Android, so the
 * app opens the right settings screen, explains what to allow, and remembers that the person was
 * sent there.
 */
object AccessSetupDialog {

    fun show(activity: Activity, onDismiss: (() -> Unit)? = null) {
        if (activity.isFinishing) return

        val missing = AccessCheck.missing(activity)
        val binding = DialogAccessSetupBinding.inflate(LayoutInflater.from(activity))
        val container = binding.accessContainer
        var dialog: MaterialDialog? = null

        //Simple mode has no other way to the server settings, so an editable row sits above the access list
        addServerRow(activity, container) {
            dialog?.dismiss()
            ServerSetupDialog.show(activity) { onDismiss?.invoke() }
        }
        addVibrationRow(activity, container)
        addText(activity, container, activity.getString(R.string.access_summary), 13f, "#37474F")
        addText(activity, container, BatchSchedule.text(activity), 12f, "#546E7A")

        for (id in AccessRules.ORDER) {
            if (id == AccessId.RESTRICTED && !AccessCheck.hasRestrictedSettingsStep()) continue
            val row = ItemAccessRowBinding.inflate(LayoutInflater.from(activity), container, true)
            bindRow(activity, row, id)
        }

        val builder = MaterialDialog.Builder(activity)
            .title(R.string.access_title)
            .customView(binding.root, false)
            .negativeText(R.string.access_close)
            .onNegative { dialog: MaterialDialog?, _: DialogAction? ->
                dialog?.dismiss()
                onDismiss?.invoke()
            }

        if (missing.any { it in AccessCheck.RUNTIME_IDS }) {
            builder.positiveText(R.string.access_request)
                .onPositive { dialog: MaterialDialog?, _: DialogAction? ->
                    dialog?.dismiss()
                    onDismiss?.invoke()
                    requestRuntime(activity, AccessCheck.RUNTIME_IDS)
                }
        }

        if (missing.contains(AccessId.AUTOSTART) || missing.contains(AccessId.RESTRICTED)) {
            builder.neutralText(R.string.access_mark_fixed)
                .onNeutral { dialog: MaterialDialog?, _: DialogAction? ->
                    SettingUtils.autostartConfirmed = true
                    SettingUtils.restrictedConfirmed = true
                    dialog?.dismiss()
                    onDismiss?.invoke()
                }
        }

        dialog = builder.show()
    }

    private fun addServerRow(activity: Activity, container: android.widget.LinearLayout, onEdit: () -> Unit) {
        val row = ItemAccessRowBinding.inflate(LayoutInflater.from(activity), container, true)
        row.imgAccessStatus.setImageResource(R.drawable.ic_menu_settings)
        row.tvAccessName.setText(R.string.server_setup_row)
        val baseUrl = ServerInfo.baseUrl(SettingUtils.callNoteUrl, SettingUtils.netAlertUrl)
            .ifBlank { activity.getString(R.string.simple_not_configured) }
        row.tvAccessDetail.text = activity.getString(
            R.string.server_setup_detail,
            ServerInfo.deviceName(SettingUtils.extraDeviceMark),
            baseUrl
        )
        row.tvAccessValue.setText(R.string.server_setup_edit)
        row.root.setOnClickListener { onEdit() }
    }

    private fun addVibrationRow(activity: Activity, container: android.widget.LinearLayout) {
        val row = ItemAccessRowBinding.inflate(LayoutInflater.from(activity), container, true)
        row.imgAccessStatus.setImageResource(R.drawable.ic_vibration)
        row.tvAccessName.setText(R.string.notification_vibration)
        row.tvAccessDetail.setText(R.string.notification_vibration_tip)
        fun render() {
            row.tvAccessValue.setText(if (SettingUtils.enableNotificationVibration) R.string.enable else R.string.disable)
        }
        render()
        row.root.setOnClickListener {
            SettingUtils.enableNotificationVibration = !SettingUtils.enableNotificationVibration
            ForegroundNotificationChannel.ensure(activity)
            render()
            XToastUtils.info(R.string.need_to_restart)
        }
    }

    private fun bindRow(activity: Activity, row: ItemAccessRowBinding, id: AccessId) {
        val granted = AccessCheck.isGranted(activity, id)
        row.imgAccessStatus.setImageResource(
            if (granted) R.drawable.ic_round_check else R.drawable.ic_round_cancel
        )
        row.tvAccessName.setText(nameRes(id))
        row.tvAccessDetail.text = detailText(activity, id)
        row.tvAccessValue.setText(if (granted) R.string.access_granted else R.string.access_open)

        row.root.setOnClickListener {
            when (id) {
                AccessId.NOTIFICATIONS, AccessId.PHONE_STATE, AccessId.CALL_LOG, AccessId.CONTACTS -> {
                    if (!granted) {
                        if (id == AccessId.NOTIFICATIONS && android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.TIRAMISU) {
                            openNotificationSettings(activity)
                        } else {
                            requestRuntime(activity, setOf(id))
                        }
                    }
                }
                AccessId.BATTERY -> KeepAliveUtils.ignoreBatteryOptimization(activity)
                AccessId.AUTOSTART -> {
                    SettingUtils.autostartConfirmed = true
                    AutoStartUtils.open(activity)
                }
                AccessId.RESTRICTED -> {
                    SettingUtils.restrictedConfirmed = true
                    AutoStartUtils.openAppDetails(activity)
                }
                AccessId.CACTUS -> {
                    if (!SettingUtils.enableCactus) {
                        SettingUtils.enableCactus = true
                        XToastUtils.info(R.string.access_cactus_restart)
                    }
                }
            }
        }
    }

    private fun nameRes(id: AccessId): Int = when (id) {
        AccessId.NOTIFICATIONS -> R.string.access_notifications
        AccessId.PHONE_STATE -> R.string.access_phone_state
        AccessId.CALL_LOG -> R.string.access_call_log
        AccessId.CONTACTS -> R.string.access_contacts
        AccessId.BATTERY -> R.string.access_battery
        AccessId.AUTOSTART -> R.string.access_autostart
        AccessId.CACTUS -> R.string.access_cactus
        AccessId.RESTRICTED -> R.string.access_restricted
    }

    private fun detailText(activity: Activity, id: AccessId): String = when (id) {
        AccessId.NOTIFICATIONS -> activity.getString(R.string.access_notifications_tip)
        AccessId.PHONE_STATE -> activity.getString(R.string.access_phone_state_tip)
        AccessId.CALL_LOG -> activity.getString(R.string.access_call_log_tip)
        AccessId.CONTACTS -> activity.getString(R.string.access_contacts_tip)
        AccessId.BATTERY -> activity.getString(R.string.access_battery_tip)
        AccessId.AUTOSTART -> activity.getString(R.string.access_autostart_tip, AutoStartUtils.tips(activity))
        AccessId.CACTUS -> activity.getString(R.string.access_cactus_tip)
        AccessId.RESTRICTED -> activity.getString(R.string.access_restricted_tip)
    }

    private fun requestRuntime(activity: Activity, ids: Set<AccessId>) {
        val permissions = mutableListOf<IPermission>()
        if (AccessId.NOTIFICATIONS in ids) permissions.add(PermissionLists.getPostNotificationsPermission())
        if (AccessId.PHONE_STATE in ids) permissions.add(PermissionLists.getReadPhoneStatePermission())
        if (AccessId.CALL_LOG in ids) permissions.add(PermissionLists.getReadCallLogPermission())
        if (AccessId.CONTACTS in ids) permissions.add(PermissionLists.getReadContactsPermission())
        if (permissions.isEmpty()) return

        XXPermissions.with(activity).permissions(permissions).request(object : OnPermissionCallback {
            override fun onResult(grantedList: MutableList<IPermission>, deniedList: MutableList<IPermission>) {
                if (deniedList.isEmpty()) return
                if (XXPermissions.isDoNotAskAgainPermissions(activity, deniedList)) {
                    //Android will not show the prompt again: the system permission screen is the only way
                    XXPermissions.startPermissionActivity(activity, deniedList)
                } else {
                    XToastUtils.error(R.string.access_denied)
                }
            }
        })
    }

    private fun openNotificationSettings(activity: Activity) {
        try {
            val intent = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, activity.packageName)
            } else {
                AutoStartUtils.appDetailsIntent(activity)
            }
            activity.startActivity(intent)
        } catch (e: Exception) {
            AutoStartUtils.openAppDetails(activity)
        }
    }

    private fun addText(activity: Activity, container: android.widget.LinearLayout, text: String, size: Float, color: String) {
        val view = TextView(activity).apply {
            this.text = text
            textSize = size
            setTextColor(android.graphics.Color.parseColor(color))
            setPadding(0, 0, 0, dp(activity, 8))
        }
        container.addView(view)
    }

    private fun dp(activity: Activity, value: Int): Int =
        (value * activity.resources.displayMetrics.density).toInt()
}
