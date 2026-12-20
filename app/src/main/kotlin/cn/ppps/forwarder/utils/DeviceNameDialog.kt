package cn.ppps.forwarder.utils

import android.app.Activity
import android.view.LayoutInflater
import cn.ppps.forwarder.R
import cn.ppps.forwarder.databinding.DialogDeviceNameBinding
import com.xuexiang.xui.widget.dialog.materialdialog.DialogAction
import com.xuexiang.xui.widget.dialog.materialdialog.MaterialDialog

/**
 * Dedicated editor for the Persian name and phone number shown in the simple header.
 * It changes only the name/phone and leaves the server address untouched.
 * When [required] is true the dialog cannot be cancelled, so a user with a non-Persian
 * saved name or a missing phone must fix it before using the app.
 */
object DeviceNameDialog {

    fun show(activity: Activity, required: Boolean = false, onSaved: (() -> Unit)? = null) {
        if (activity.isFinishing) return

        val binding = DialogDeviceNameBinding.inflate(LayoutInflater.from(activity))
        binding.etDeviceName.setText(SettingUtils.extraDeviceMark)
        binding.etExpertPhone.setText(SettingUtils.expertPhone)

        val builder = MaterialDialog.Builder(activity)
            .title(R.string.device_name)
            .customView(binding.root, false)
            .positiveText(R.string.save)
            .autoDismiss(false)
            .cancelable(!required)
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
                if (!ServerSetup.rename(name, phone)) return@onPositive
                dialog?.dismiss()
                XToastUtils.success(R.string.device_name_saved)
                onSaved?.invoke()
            }
        if (!required) {
            builder.negativeText(R.string.cancel)
                .onNegative { dialog: MaterialDialog?, _: DialogAction? -> dialog?.dismiss() }
        }
        builder.show()
    }
}
