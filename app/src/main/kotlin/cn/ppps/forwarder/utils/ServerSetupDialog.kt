package cn.ppps.forwarder.utils

import android.app.Activity
import android.view.LayoutInflater
import cn.ppps.forwarder.R
import cn.ppps.forwarder.databinding.DialogServerSetupBinding
import com.xuexiang.xui.widget.dialog.materialdialog.DialogAction
import com.xuexiang.xui.widget.dialog.materialdialog.MaterialDialog

/**
 * Simple-mode editor for the device name and the server base URL, opened from the settings icon.
 * The current values are pre-filled; a blank name or an invalid URL keeps the dialog open with an error.
 */
object ServerSetupDialog {

    fun show(activity: Activity, onSaved: (() -> Unit)? = null) {
        if (activity.isFinishing) return

        val binding = DialogServerSetupBinding.inflate(LayoutInflater.from(activity))
        binding.etDeviceName.setText(SettingUtils.extraDeviceMark)
        binding.etExpertPhone.setText(SettingUtils.expertPhone)
        binding.etBaseUrl.setText(ServerInfo.baseUrl(SettingUtils.callNoteUrl, SettingUtils.netAlertUrl))

        MaterialDialog.Builder(activity)
            .title(R.string.server_setup_title)
            .customView(binding.root, false)
            .positiveText(R.string.save)
            .negativeText(R.string.cancel)
            .autoDismiss(false)
            .onPositive { dialog: MaterialDialog?, _: DialogAction? ->
                val name = ServerSetup.validName(binding.etDeviceName.text.toString())
                if (name == null) {
                    binding.etDeviceName.error = activity.getString(R.string.name_must_be_persian)
                    XToastUtils.error(R.string.name_must_be_persian)
                    return@onPositive
                }
                val phone = ServerSetup.validPhone(binding.etExpertPhone.text.toString())
                if (phone == null) {
                    binding.etExpertPhone.error = activity.getString(R.string.invalid_phone_number)
                    XToastUtils.error(R.string.invalid_phone_number)
                    return@onPositive
                }
                val baseUrl = DefaultConfig.normalizeBaseUrl(binding.etBaseUrl.text.toString())
                if (baseUrl == null) {
                    XToastUtils.error(R.string.default_config_invalid_url)
                    return@onPositive
                }
                val oldBase = ServerInfo.baseUrl(SettingUtils.callNoteUrl, SettingUtils.netAlertUrl)
                ServerSetup.save(name, phone, oldBase, baseUrl)
                dialog?.dismiss()
                XToastUtils.success(R.string.server_setup_saved)
                onSaved?.invoke()
            }
            .onNegative { dialog: MaterialDialog?, _: DialogAction? -> dialog?.dismiss() }
            .show()
    }
}
