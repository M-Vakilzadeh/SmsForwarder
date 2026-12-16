package cn.ppps.forwarder.utils

import android.app.Activity
import android.view.LayoutInflater
import cn.ppps.forwarder.R
import cn.ppps.forwarder.databinding.DialogDeviceNameBinding
import com.xuexiang.xui.widget.dialog.materialdialog.DialogAction
import com.xuexiang.xui.widget.dialog.materialdialog.MaterialDialog

/**
 * Dedicated editor for the device name shown in the simple header.
 * It changes only the name and leaves the server address untouched.
 */
object DeviceNameDialog {

    fun show(activity: Activity, onSaved: (() -> Unit)? = null) {
        if (activity.isFinishing) return

        val binding = DialogDeviceNameBinding.inflate(LayoutInflater.from(activity))
        binding.etDeviceName.setText(SettingUtils.extraDeviceMark)

        MaterialDialog.Builder(activity)
            .title(R.string.device_name)
            .customView(binding.root, false)
            .positiveText(R.string.save)
            .negativeText(R.string.cancel)
            .autoDismiss(false)
            .onPositive { dialog: MaterialDialog?, _: DialogAction? ->
                val name = ServerSetup.validName(binding.etDeviceName.text.toString())
                if (name == null) {
                    XToastUtils.error(R.string.server_setup_empty_name)
                    return@onPositive
                }
                ServerSetup.rename(name)
                dialog?.dismiss()
                XToastUtils.success(R.string.device_name_saved)
                onSaved?.invoke()
            }
            .onNegative { dialog: MaterialDialog?, _: DialogAction? -> dialog?.dismiss() }
            .show()
    }
}
