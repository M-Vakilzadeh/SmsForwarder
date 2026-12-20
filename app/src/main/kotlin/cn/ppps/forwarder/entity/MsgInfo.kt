package cn.ppps.forwarder.entity

import android.annotation.SuppressLint
import android.text.TextUtils
import cn.ppps.forwarder.App
import cn.ppps.forwarder.App.Companion.PAYLOAD_CALL_TYPE_MAP
import cn.ppps.forwarder.R
import cn.ppps.forwarder.utils.AppUtils
import cn.ppps.forwarder.utils.BatteryUtils
import cn.ppps.forwarder.utils.CallIdentity
import cn.ppps.forwarder.utils.CallTiming
import cn.ppps.forwarder.utils.HttpServerUtils
import cn.ppps.forwarder.utils.Log
import cn.ppps.forwarder.utils.PhoneUtils
import cn.ppps.forwarder.utils.SettingUtils
import cn.ppps.forwarder.utils.SettingUtils.Companion.enableSmsTemplate
import cn.ppps.forwarder.utils.SettingUtils.Companion.expertPhone
import cn.ppps.forwarder.utils.SettingUtils.Companion.extraDeviceMark
import cn.ppps.forwarder.utils.SettingUtils.Companion.smsTemplate
import cn.ppps.forwarder.utils.task.TaskUtils
import com.google.gson.Gson
import com.xuexiang.xutil.net.NetworkUtils
import cn.ppps.forwarder.utils.AppLocale
import java.io.Serializable
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date

@Suppress("unused")
data class MsgInfo(
    var type: String = "sms",
    var from: String,
    var content: String,
    var date: Date,
    var simInfo: String,
    var simSlot: Int = -1, //卡槽id：-1=获取失败、0=卡槽1、1=卡槽2
    var subId: Int = 0, //卡槽主键
    var callType: Int = 0, //通话类型：1.来电挂机 2.去电挂机 3.未接来电 4.来电提醒 5.来电接通 6.去电拨出
    var uid: Int = 0, //APP通知的UID
    //通话记录在超时时间内没有落库：本条记录没有真实通话时长，服务端据此区分「查不到记录」和「真实时长为0」
    var callLogMissing: Boolean = false,
    //通话时长（秒），无则 0 —— 对应不本地化的 {{CALL_DURATION}}
    var callDuration: Int = 0,
    //通话发生时间（运营商记录里的 date，毫秒），非转发时间 —— 对应不本地化的 {{CALL_DATE}}
    var callDateLong: Long = 0L,
    //等待接听秒数（响铃/拨号等待，不含通话时长），无则 0 —— 对应不本地化的 {{RING_SECONDS}}
    var ringSeconds: Int = 0,
) : Serializable {

    private fun payloadString(id: Int): String = AppLocale.englishContext(App.context).getString(id)

    val titleForSend = getTitleForSend()

    val smsVoForSend = getContentForSend()

    fun getTitleForSend(titleTemplate: String = "", regexReplace: String = "", ruleTitle: String = ""): String {
        var template = titleTemplate.replace("null", "")
        if (TextUtils.isEmpty(template)) template = payloadString(R.string.tag_from)
        return replaceTemplate(template, regexReplace, "", ruleTitle)
    }

    fun getContentForSend(ruleSmsTemplate: String = "", regexReplace: String = "", ruleTitle: String = ""): String {
        var customSmsTemplate: String = payloadString(R.string.tag_from).toString() + "\n" +
                payloadString(R.string.tag_sms) + "\n" +
                payloadString(R.string.tag_card_slot) + "\n" +
                when (type) {
                    "sms", "call" -> "SubId：${payloadString(R.string.tag_card_subid)}\n"
                    "app" -> "UID：${payloadString(R.string.tag_uid)}\n"
                    else -> ""
                } +
                //通话：默认模板里带上等待接听的秒数
                (if (type == "call" && CallTiming.showRingWait(callType, ringSeconds))
                    payloadString(R.string.ring_wait_label) + payloadString(R.string.tag_ring_seconds) + "s\n" else "") +
                payloadString(R.string.tag_receive_time) + "\n" +
                (if (type == "call" && expertPhone.trim().isNotEmpty())
                    payloadString(R.string.expert_phone_label) + payloadString(R.string.tag_phone_number) + "\n" else "") +
                payloadString(R.string.tag_device_name)

        //优先取转发规则的自定义模板，留空则取全局设置
        if (ruleSmsTemplate.isNotEmpty()) {
            customSmsTemplate = ruleSmsTemplate.replace("null", "")
        } else {
            val switchSmsTemplate = enableSmsTemplate
            val smsTemplate = smsTemplate.trim()
            if (switchSmsTemplate && smsTemplate.isNotEmpty()) {
                customSmsTemplate = smsTemplate.replace("null", "")
            }
        }

        return replaceTemplate(customSmsTemplate, regexReplace, "", ruleTitle)
    }

    fun getContentFromJson(jsonTemplate: String, ruleTitle: String = ""): String {
        var template = jsonTemplate.replace("null", "")
        if (TextUtils.isEmpty(template)) template = payloadString(R.string.tag_from)
        return replaceTemplate(template, "", "Gson", ruleTitle)
    }

    @SuppressLint("SimpleDateFormat")
    fun replaceTemplate(template: String, regexReplace: String = "", encoderName: String = "", ruleTitle: String = ""): String {
        return template.replaceTag(payloadString(R.string.tag_from), from, encoderName)
            .replaceTag(payloadString(R.string.tag_package_name), from, encoderName)
            .replaceTag(payloadString(R.string.tag_sms), content, encoderName)
            .replaceTag(payloadString(R.string.tag_msg), content, encoderName)
            .replaceTag(payloadString(R.string.tag_card_slot), simInfo, encoderName)
            .replaceTag(payloadString(R.string.tag_card_subid), subId.toString(), encoderName)
            .replaceTag(payloadString(R.string.tag_title), simInfo, encoderName)
            .replaceTag(payloadString(R.string.tag_uid), uid.toString(), encoderName)
            .replaceTag(payloadString(R.string.tag_rule_title), ruleTitle.replace("null", ""), encoderName)
            .replaceTag(
                payloadString(R.string.tag_receive_time),
                SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(date),
                encoderName
            )
            .replaceTag(
                payloadString(R.string.tag_current_time),
                SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(Date()),
                encoderName
            )
            .replaceTag(payloadString(R.string.tag_device_name), extraDeviceMark.trim(), encoderName)
            .replaceTag(payloadString(R.string.tag_phone_number), expertPhone.trim(), encoderName)
            .replaceTag(payloadString(R.string.tag_app_version), AppUtils.getAppVersionName(), encoderName)
            .replaceTag(
                payloadString(R.string.tag_call_type),
                PAYLOAD_CALL_TYPE_MAP[callType.toString()] ?: payloadString(R.string.unknown_call), encoderName
            )
            //以下均不做本地化：服务端需要稳定可解析的值
            .replaceTag(payloadString(R.string.tag_call_log_missing), callLogMissing.toString(), encoderName)
            .replaceTag(payloadString(R.string.tag_call_duration), callDuration.toString(), encoderName)
            .replaceTag(payloadString(R.string.tag_ring_seconds), ringSeconds.toString(), encoderName)
            .replaceTag(payloadString(R.string.tag_call_type_code), callType.toString(), encoderName)
            .replaceTag(
                payloadString(R.string.tag_call_date),
                if (callDateLong > 0L) SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(Date(callDateLong)) else "",
                encoderName
            )
            //通话稳定标识：与通话备注、对账使用同一公式，服务端按它合并
            .replaceTag(payloadString(R.string.tag_call_uuid), CallIdentity.callUuid(extraDeviceMark, callDateLong), encoderName)
            .replaceTag(payloadString(R.string.tag_ipv4), TaskUtils.ipv4, encoderName)
            .replaceTag(payloadString(R.string.tag_ipv6), TaskUtils.ipv6, encoderName)
            .replaceTag(payloadString(R.string.tag_ip_list), TaskUtils.ipList, encoderName)
            .replaceTag(payloadString(R.string.tag_battery_pct), "%.0f%%".format(TaskUtils.batteryPct), encoderName)
            .replaceTag(payloadString(R.string.tag_battery_status), BatteryUtils.getStatus(TaskUtils.batteryStatus), encoderName)
            .replaceTag(payloadString(R.string.tag_battery_plugged), BatteryUtils.getPlugged(TaskUtils.batteryPlugged), encoderName)
            .replaceTag(payloadString(R.string.tag_battery_info), TaskUtils.batteryInfo, encoderName)
            .replaceTag(
                payloadString(R.string.tag_battery_info_simple),
                "%.0f%%".format(TaskUtils.batteryPct)
                        + with(BatteryUtils.getPlugged(TaskUtils.batteryPlugged)) {
                    if (this == payloadString(R.string.battery_unknown)) "" else " - $this"
                },
                encoderName
            )
            .replaceTag(
                payloadString(R.string.tag_net_type), with(NetworkUtils.getNetStateType()) {
                    if (this == NetworkUtils.NetState.NET_NO || this == NetworkUtils.NetState.NET_UNKNOWN)
                        this.name
                    this.name.removePrefix("NET_")
                },
                encoderName
            )
            .replaceAppNameTag(from, encoderName)
            .replaceLocationTag(encoderName)
            .replaceContactNameTag(encoderName)
            .replacePhoneAreaTag(encoderName)
            .regexReplace(regexReplace)
            .trim()
    }

    //正则替换内容
    private fun String.regexReplace(regexReplace: String): String {
        return if (TextUtils.isEmpty(regexReplace)) this else try {
            var newContent = this
            val lineArray = regexReplace.split("\\n".toRegex()).toTypedArray()
            for (line in lineArray) {
                val lineSplit = line.split("===".toRegex()).toTypedArray()
                if (lineSplit.isNotEmpty()) {
                    val regex = lineSplit[0]
                    val replacement =
                        if (lineSplit.size >= 2)
                            lineSplit[1].replace("\\\\n".toRegex(), "\n") else ""
                    newContent = newContent.replace(regex.toRegex(), replacement)
                }
            }
            newContent
        } catch (e: Exception) {
            Log.e("RegexReplace", "Failed to get the receiving phone number:" + e.message)
            this
        }
    }

    //替换标签（支持正则替换）
    private fun String.replaceTag(tag: String, info: String, encoderName: String = "", ignoreCase: Boolean = true): String {
        var result = when (encoderName) {
            "Gson" -> this.replace(tag, toJsonStr(info), ignoreCase)
            "URLEncoder" -> this.replace(tag, URLEncoder.encode(info, "UTF-8"), ignoreCase)
            else -> this.replace(tag, info, ignoreCase)
        }

        val tagName = tag.removePrefix("{{").removeSuffix("}}")
        val tagRegex = "\\{\\{${tagName}###([^=]+)===(.*?)\\}\\}".toRegex()
        tagRegex.findAll(result).forEach {
            try {
                Log.d("MsgInfo", "tagRegex: ${it.value}, ${it.groupValues}")
                val regex = it.groupValues[1]
                val replacement = it.groupValues[2]
                val temp = info.replace(regex.toRegex(), replacement)
                Log.d("MsgInfo", "tagRegex: regex=$regex, replacement=$replacement, temp=$temp")
                result = when (encoderName) {
                    "Gson" -> this.replace(it.value, toJsonStr(temp), ignoreCase)
                    "URLEncoder" -> this.replace(it.value, URLEncoder.encode(temp, "UTF-8"), ignoreCase)
                    else -> this.replace(it.value, temp, ignoreCase)
                }
            } catch (e: Exception) {
                Log.e("MsgInfo", "Failed to replace tagRegex: ${e.message}")
            }
        }

        return result
    }

    //替换{{CONTACT_NAME}}标签
    private fun String.replaceContactNameTag(encoderName: String = ""): String {
        if (TextUtils.isEmpty(this)) return this
        if (this.indexOf(payloadString(R.string.tag_contact_name)) == -1) return this

        val contacts = PhoneUtils.getContactByNumber(from)
        var contactName = if (contacts.isNotEmpty()) contacts[0].name else payloadString(R.string.unknown_number)
        when (encoderName) {
            "Gson" -> contactName = toJsonStr(contactName)
            "URLEncoder" -> contactName = URLEncoder.encode(contactName, "UTF-8")
        }
        return this.replaceTag(payloadString(R.string.tag_contact_name), contactName)
    }

    //替换{{PHONE_AREA}}标签
    private fun String.replacePhoneAreaTag(encoderName: String = ""): String {
        if (TextUtils.isEmpty(this)) return this
        if (this.indexOf(payloadString(R.string.tag_phone_area)) == -1) return this

        var phoneArea = PhoneUtils.getPhoneArea(from)
        when (encoderName) {
            "Gson" -> phoneArea = toJsonStr(phoneArea)
            "URLEncoder" -> phoneArea = URLEncoder.encode(phoneArea, "UTF-8")
        }
        return this.replaceTag(payloadString(R.string.tag_phone_area), phoneArea)
    }

    //替换{{APP_NAME}}标签
    private fun String.replaceAppNameTag(packageName: String, encoderName: String = ""): String {
        if (TextUtils.isEmpty(this)) return this
        if (this.indexOf(payloadString(R.string.tag_app_name)) == -1) return this

        var appName = ""
        if (SettingUtils.enableLoadUserAppList && App.UserAppList.isNotEmpty()) {
            for (appInfo in App.UserAppList) {
                if (appInfo.packageName == packageName) {
                    appName = appInfo.name
                    break
                }
            }
        }
        if (TextUtils.isEmpty(appName) && SettingUtils.enableLoadSystemAppList && App.SystemAppList.isNotEmpty()) {
            for (appInfo in App.SystemAppList) {
                if (appInfo.packageName == packageName) {
                    appName = appInfo.name
                    break
                }
            }
        }

        when (encoderName) {
            "Gson" -> appName = toJsonStr(appName)
            "URLEncoder" -> appName = URLEncoder.encode(appName, "UTF-8")
        }

        return this.replaceTag(payloadString(R.string.tag_app_name), appName)
    }

    //替换{{LOCATION}}标签
    private fun String.replaceLocationTag(encoderName: String = ""): String {
        if (TextUtils.isEmpty(this)) return this

        val location = HttpServerUtils.apiLocationCache
        var locationStr = location.toString()
        var address = location.address
        when (encoderName) {
            "Gson" -> {
                locationStr = toJsonStr(locationStr)
                address = toJsonStr(address)
            }

            "URLEncoder" -> {
                locationStr = URLEncoder.encode(locationStr, "UTF-8")
                address = URLEncoder.encode(address, "UTF-8")
            }
        }
        return this.replaceTag(payloadString(R.string.tag_location), locationStr)
            .replaceTag(payloadString(R.string.tag_location_longitude), location.longitude.toString())
            .replaceTag(payloadString(R.string.tag_location_latitude), location.latitude.toString())
            .replaceTag(payloadString(R.string.tag_location_address), address)
    }

    //直接插入json字符串需要转义
    private fun toJsonStr(string: String?): String {
        if (string == null) return "null"

        val jsonStr: String = Gson().toJson(string)
        return if (jsonStr.length >= 2) jsonStr.substring(1, jsonStr.length - 1) else jsonStr
    }

    override fun toString(): String {
        return "MsgInfo{" +
                "mobile='" + from + '\'' +
                ", content='" + content + '\'' +
                ", date=" + date +
                ", simInfo=" + simInfo +
                '}'
    }
}
