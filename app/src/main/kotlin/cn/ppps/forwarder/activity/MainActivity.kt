package cn.ppps.forwarder.activity

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.google.android.material.tabs.TabLayout
import com.hjq.permissions.OnPermissionCallback
import com.hjq.permissions.XXPermissions
import com.hjq.permissions.permission.PermissionLists
import com.hjq.permissions.permission.base.IPermission
import cn.ppps.forwarder.App
import cn.ppps.forwarder.R
import cn.ppps.forwarder.adapter.menu.DrawerAdapter
import cn.ppps.forwarder.adapter.menu.DrawerItem
import cn.ppps.forwarder.adapter.menu.SimpleItem
import cn.ppps.forwarder.adapter.menu.SpaceItem
import cn.ppps.forwarder.core.BaseActivity
import cn.ppps.forwarder.core.Core
import cn.ppps.forwarder.core.webview.AgentWebActivity
import cn.ppps.forwarder.databinding.ActivityMainBinding
import cn.ppps.forwarder.fragment.AboutFragment
import cn.ppps.forwarder.fragment.AppListFragment
import cn.ppps.forwarder.fragment.ClientFragment
import cn.ppps.forwarder.fragment.FrpcFragment
import cn.ppps.forwarder.fragment.LogsFragment
import cn.ppps.forwarder.fragment.ReportsFragment
import cn.ppps.forwarder.fragment.RulesFragment
import cn.ppps.forwarder.fragment.SendersFragment
import cn.ppps.forwarder.fragment.ServerFragment
import cn.ppps.forwarder.fragment.SettingsFragment
import cn.ppps.forwarder.fragment.SimpleFragment
import cn.ppps.forwarder.fragment.TasksFragment
import cn.ppps.forwarder.service.ForegroundService
import cn.ppps.forwarder.utils.ACTION_START
import cn.ppps.forwarder.utils.AppLocale
import cn.ppps.forwarder.utils.AccessCheck
import cn.ppps.forwarder.utils.AccessSetupDialog
import cn.ppps.forwarder.utils.CommonUtils.Companion.restartApplication
import cn.ppps.forwarder.utils.EVENT_LOAD_APP_LIST
import cn.ppps.forwarder.utils.FRPC_LIB_DOWNLOAD_URL
import cn.ppps.forwarder.utils.FRPC_LIB_VERSION
import cn.ppps.forwarder.utils.Log
import cn.ppps.forwarder.utils.DefaultConfig
import cn.ppps.forwarder.utils.CALL_NOTE_DISPLAY_POPUP
import cn.ppps.forwarder.utils.CallPermissionPolicy
import cn.ppps.forwarder.utils.DrawerMenu
import cn.ppps.forwarder.utils.ServerSetup
import cn.ppps.forwarder.utils.SettingUtils
import cn.ppps.forwarder.utils.XToastUtils
import cn.ppps.forwarder.utils.sdkinit.XUpdateInit
import cn.ppps.forwarder.workers.LoadAppListWorker
import cn.ppps.forwarder.workers.SyncScheduler
import com.jeremyliao.liveeventbus.LiveEventBus
import com.xuexiang.xhttp2.XHttp
import com.xuexiang.xhttp2.callback.DownloadProgressCallBack
import com.xuexiang.xhttp2.exception.ApiException
import com.xuexiang.xui.XUI.getContext
import com.xuexiang.xui.utils.ResUtils
import com.xuexiang.xui.utils.ThemeUtils
import com.xuexiang.xui.utils.ViewUtils
import com.xuexiang.xui.utils.WidgetUtils
import com.xuexiang.xui.widget.dialog.materialdialog.DialogAction
import com.xuexiang.xui.widget.dialog.materialdialog.GravityEnum
import com.xuexiang.xui.widget.dialog.materialdialog.MaterialDialog
import com.xuexiang.xutil.file.FileUtils
import com.xuexiang.xutil.net.NetworkUtils
import com.yarolegovich.slidingrootnav.SlideGravity
import com.yarolegovich.slidingrootnav.SlidingRootNav
import com.yarolegovich.slidingrootnav.SlidingRootNavBuilder
import com.yarolegovich.slidingrootnav.callback.DragStateListener
import java.io.File

@Suppress("PrivatePropertyName", "unused", "DEPRECATION")
class MainActivity : BaseActivity<ActivityMainBinding?>(), DrawerAdapter.OnItemSelectedListener {

    private val TAG: String = MainActivity::class.java.simpleName

    companion object {
        //Minimum gap between on-open update checks (per process), so switching back to the app does not re-download
        private const val AUTO_UPDATE_CHECK_INTERVAL_MS = 10 * 60 * 1000L
        //Minimum gap between open-triggered full syncs (returning from a system screen should not re-run it)
        private const val OPEN_SYNC_INTERVAL_MS = 20 * 1000L
        private var lastAutoUpdateCheck = 0L
        private var lastOpenSync = 0L

        //Set when the UI mode is switched in place, so the fresh screen does not ask for access again
        private var skipAccessPrompt = false
    }
    private val POS_LOG = DrawerMenu.LOGS
    private val POS_RULE = DrawerMenu.RULES
    private val POS_SENDER = DrawerMenu.SENDERS
    private val POS_SETTING = DrawerMenu.SETTINGS
    private val POS_REPORTS = 4
    private val POS_TASK = DrawerMenu.TASKS
    private val POS_SERVER = DrawerMenu.SERVER
    private val POS_CLIENT = DrawerMenu.CLIENT
    private val POS_FRPC = DrawerMenu.FRPC
    private val POS_APPS = DrawerMenu.APPS
    private val POS_HELP = DrawerMenu.HELP
    private val POS_ABOUT = DrawerMenu.ABOUT
    private val POS_MODE = DrawerMenu.MODE
    private val POS_LANGUAGE = DrawerMenu.LANGUAGE
    private var needToAppListFragment = false
    private var accessPromptShown = false

    private lateinit var mTabLayout: TabLayout
    private lateinit var mSlidingRootNav: SlidingRootNav
    private lateinit var mLLMenu: LinearLayout
    private lateinit var mMenuTitles: Array<String>
    private lateinit var mMenuIcons: Array<Drawable>
    private lateinit var mAdapter: DrawerAdapter

    override fun viewBindingInflate(inflater: LayoutInflater?): ActivityMainBinding {
        return ActivityMainBinding.inflate(inflater!!)
    }

    /**
     * Call forwarding / call notes may have been turned on by a config import (including the bundled
     * first-run config) rather than the Settings switches, so request their permissions here.
     *
     * Only the permissions forwarding cannot work without are treated as failures. The optional
     * ones (SIM number, call-note overlay) are requested silently: some phones refuse the SIM
     * number while calls forward fine, and the old code showed "Forward Calls Log: failed to obtain
     * permissions" on every open for that. Whatever is still missing is listed by the required
     * access dialog, which has a fix action per item.
     */
    private fun requestCallPermissionsIfNeeded(onDone: (() -> Unit)? = null) {
        //The call list, contact names and call recognition are always needed in the personnel build
        val essential = listOf(
            PermissionLists.getReadPhoneStatePermission(),
            PermissionLists.getReadCallLogPermission(),
            PermissionLists.getReadContactsPermission(),
        )
        val optional = mutableListOf<IPermission>()
        if (SettingUtils.enablePhone) {
            optional.add(PermissionLists.getReadPhoneNumbersPermission())
        }
        if (SettingUtils.callNoteEnabled && SettingUtils.callNoteDisplayMode == CALL_NOTE_DISPLAY_POPUP) {
            optional.add(PermissionLists.getSystemAlertWindowPermission())
        }

        val missing = essential.filterNot { XXPermissions.isGrantedPermission(this, it) }
        if (missing.isEmpty()) {
            requestOptionalPermissions(optional)
            onDone?.invoke()
            return
        }
        XXPermissions.with(this)
            .permissions(missing)
            .request(object : OnPermissionCallback {
                override fun onResult(grantedList: MutableList<IPermission>, deniedList: MutableList<IPermission>) {
                    val deniedNames = deniedList.map { it.permissionName }
                    if (CallPermissionPolicy.deniedEssential(deniedNames).isNotEmpty()) {
                        //No toast: the access dialog right after this lists and fixes the missing items
                        Log.w(TAG, "Required call permissions denied: $deniedNames")
                    }
                    requestOptionalPermissions(optional)
                    onDone?.invoke()
                }
            })
    }

    /** Optional permissions never block forwarding, so their result is only logged. */
    private fun requestOptionalPermissions(permissions: List<IPermission>) {
        val missing = permissions.filterNot { XXPermissions.isGrantedPermission(this, it) }
        if (missing.isEmpty()) return
        XXPermissions.with(this)
            .permissions(missing)
            .request(object : OnPermissionCallback {
                override fun onResult(grantedList: MutableList<IPermission>, deniedList: MutableList<IPermission>) {
                    if (deniedList.isNotEmpty()) {
                        Log.w(TAG, "Optional call permissions denied: ${deniedList.map { it.permissionName }}")
                    }
                }
            })
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        initData()
        initViews()
        initSlidingMenu(savedInstanceState)

        //不在最近任务列表中显示
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP && SettingUtils.enableExcludeFromRecents) {
            val am = App.context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            am.let {
                val tasks = it.appTasks
                if (!tasks.isNullOrEmpty()) {
                    tasks[0].setExcludeFromRecents(true)
                }
            }
        }

        //检查通知权限是否获取
        XXPermissions.with(this)
            .permission(PermissionLists.getNotificationServicePermission())
            .permission(PermissionLists.getPostNotificationsPermission())
            .request(object : OnPermissionCallback {
                override fun onResult(grantedList: MutableList<IPermission>, deniedList: MutableList<IPermission>) {
                    //Vision/notification denial must not prevent the keep-alive service from starting while the app is in foreground
                    if (!ForegroundService.isRunning) ForegroundService.start(this@MainActivity)
                    //Ask for call forwarding / call note permissions after the notification prompt (XXPermissions cannot run two requests at once)
                    requestCallPermissionsIfNeeded {
                        binding?.root?.postDelayed({ maybeShowAccessSetup() }, 500L)
                    }
                    val allGranted = deniedList.isEmpty()
                    if (!allGranted) {
                        XToastUtils.error(R.string.tips_notification)
                    }
                }
            })

        //监听已安装App信息列表加载完成事件
        LiveEventBus.get(EVENT_LOAD_APP_LIST, String::class.java).observe(this) {
            if (needToAppListFragment) {
                openNewPage(AppListFragment::class.java)
            }
        }

        //First launch on a new device: ask for the base URL and device name, then import the bundled default config
        maybeShowDefaultConfigSetup()
    }

    override fun onStart() {
        super.onStart()
        //The keep-alive service may not have started if the process was created in the background (Android 12+ restriction)
        if (!ForegroundService.isRunning) ForegroundService.start(this)
        //Check for the latest version every time the app is opened; a newer one is downloaded and the installer opened.
        //The app stays resident and hidden from recents, so onCreate rarely re-runs: use onStart, throttled.
        val now = System.currentTimeMillis()
        if (SettingUtils.autoCheckUpdate && NetworkUtils.isHaveInternet() && now - lastAutoUpdateCheck > AUTO_UPDATE_CHECK_INTERVAL_MS) {
            lastAutoUpdateCheck = now
            XUpdateInit.checkUpdateAuto(this)
        }
        //Every open: full sync (online report + pending logs + calls missed since the last open)
        if (DefaultConfig.isApplied(this) && now - lastOpenSync > OPEN_SYNC_INTERVAL_MS) {
            lastOpenSync = now
            SyncScheduler.request(this)
        }
    }

    private fun maybeShowAccessSetup() {
        if (skipAccessPrompt) {
            skipAccessPrompt = false
            return
        }
        if (accessPromptShown || isFinishing) return
        if (!DefaultConfig.isApplied(this)) return
        if (AccessCheck.missing(this).isEmpty()) return
        accessPromptShown = true
        AccessSetupDialog.show(this) {
            //The simple screen refreshes itself in onResume; nothing else to do here
        }
    }

    /**
     * First launch on a new device: ask for the base URL (not pre-filled, the user types it) and the device name,
     * then import the bundled default config. Not cancelable; marked done only after a successful import, so
     * leaving halfway asks again next time. Devices that already have senders (upgrades) are skipped.
     */
    private fun maybeShowDefaultConfigSetup() {
        try {
            if (DefaultConfig.isApplied(this)) return
            if (Core.sender.getAllNonCache().isNotEmpty()) {
                DefaultConfig.markApplied(this)
                return
            }
            askBaseUrl("")
        } catch (e: Exception) {
            Log.e(TAG, "maybeShowDefaultConfigSetup: ${e.message}")
        }
    }

    private fun askBaseUrl(prefill: String) {
        MaterialDialog.Builder(this)
            .title(R.string.default_config_title)
            .content(R.string.default_config_base_url_content)
            .inputType(InputType.TYPE_TEXT_VARIATION_URI)
            .input(getString(R.string.default_config_base_url_hint), prefill, false) { _: MaterialDialog?, input: CharSequence? ->
                val raw = input?.toString() ?: ""
                val baseUrl = DefaultConfig.normalizeBaseUrl(raw)
                if (baseUrl == null) {
                    XToastUtils.error(R.string.default_config_invalid_url)
                    askBaseUrl(raw)
                } else {
                    askDeviceName(baseUrl)
                }
            }
            .positiveText(R.string.default_config_next)
            .cancelable(false)
            .show()
    }

    private fun askDeviceName(baseUrl: String) {
        MaterialDialog.Builder(this)
            .title(R.string.default_config_title)
            .content(R.string.default_config_device_name_content)
            .inputType(InputType.TYPE_CLASS_TEXT)
            .input(getString(R.string.default_config_device_name_hint), SettingUtils.extraDeviceMark, false) { _: MaterialDialog?, input: CharSequence? ->
                val name = ServerSetup.validName(input?.toString() ?: "")
                if (name == null) {
                    XToastUtils.error(R.string.name_must_be_persian)
                    askDeviceName(baseUrl)
                } else {
                    askPhone(baseUrl, name)
                }
            }
            .positiveText(R.string.default_config_next)
            .cancelable(false)
            .show()
    }

    private fun askPhone(baseUrl: String, deviceName: String) {
        MaterialDialog.Builder(this)
            .title(R.string.default_config_title)
            .content(R.string.default_config_phone_content)
            .inputType(InputType.TYPE_CLASS_PHONE)
            .input(getString(R.string.default_config_phone_hint), SettingUtils.expertPhone, false) { _: MaterialDialog?, input: CharSequence? ->
                val phone = ServerSetup.validPhone(input?.toString() ?: "")
                if (phone == null) {
                    XToastUtils.error(R.string.invalid_phone_number)
                    askPhone(baseUrl, deviceName)
                } else {
                    applyDefaultConfig(baseUrl, deviceName, phone)
                }
            }
            .positiveText(R.string.default_config_next)
            .cancelable(false)
            .show()
    }

    private fun applyDefaultConfig(baseUrl: String, deviceName: String, expertPhone: String) {
        XToastUtils.toast(getString(R.string.default_config_applying))
        DefaultConfig.apply(this, baseUrl, deviceName, expertPhone) { ok: Boolean, msg: String? ->
            if (ok) {
                MaterialDialog.Builder(this)
                    .title(R.string.default_config_title)
                    .content(R.string.default_config_done)
                    .cancelable(false)
                    .positiveText(R.string.confirm)
                    .onPositive { _: MaterialDialog?, _: DialogAction? ->
                        //Most imported settings (foreground service, scheduled jobs, call listeners) are read at process start, so restart the app
                        restartApplication()
                    }
                    .show()
            } else {
                XToastUtils.error(getString(R.string.default_config_failed) + (msg ?: ""))
                askBaseUrl(baseUrl)
            }
        }
    }

    override val isSupportSlideBack: Boolean
        get() = false

    private fun initViews() {
        WidgetUtils.clearActivityBackground(this)
        initTab()
    }

    private fun initTab() {
        mTabLayout = binding!!.tabs
        val simple = SettingUtils.simpleMode
        if (simple) {
            WidgetUtils.addTabWithoutRipple(mTabLayout, getString(R.string.simple_title), R.drawable.selector_icon_tabbar_calls)
            WidgetUtils.addTabWithoutRipple(mTabLayout, getString(R.string.reports_title), R.drawable.selector_icon_tabbar_reports)
        } else {
            WidgetUtils.addTabWithoutRipple(mTabLayout, getString(R.string.menu_logs), R.drawable.selector_icon_tabbar_logs)
            WidgetUtils.addTabWithoutRipple(mTabLayout, getString(R.string.menu_rules), R.drawable.selector_icon_tabbar_rules)
            WidgetUtils.addTabWithoutRipple(mTabLayout, getString(R.string.menu_senders), R.drawable.selector_icon_tabbar_senders)
            WidgetUtils.addTabWithoutRipple(mTabLayout, getString(R.string.menu_settings), R.drawable.selector_icon_tabbar_settings)
            WidgetUtils.addTabWithoutRipple(mTabLayout, getString(R.string.reports_title), R.drawable.selector_icon_tabbar_reports)
        }
        WidgetUtils.setTabLayoutTextFont(mTabLayout)
        mTabLayout.visibility = View.VISIBLE
        switchPage(if (simple) SimpleFragment::class.java else LogsFragment::class.java)
        mTabLayout.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) {
                needToAppListFragment = false
                if (simple) {
                    when (tab.position) {
                        0 -> switchPage(SimpleFragment::class.java)
                        1 -> switchPage(ReportsFragment::class.java)
                    }
                    return
                }
                if (tab.position <= POS_SETTING) mAdapter.setSelected(tab.position)
                when (tab.position) {
                    POS_LOG -> switchPage(LogsFragment::class.java)
                    POS_RULE -> switchPage(RulesFragment::class.java)
                    POS_SENDER -> switchPage(SendersFragment::class.java)
                    POS_SETTING -> switchPage(SettingsFragment::class.java)
                    POS_REPORTS -> switchPage(ReportsFragment::class.java)
                }
            }

            override fun onTabUnselected(tab: TabLayout.Tab) {}
            override fun onTabReselected(tab: TabLayout.Tab) {}
        })
    }

    private fun initData() {
        mMenuTitles = ResUtils.getStringArray(this, R.array.menu_titles)
        mMenuIcons = ResUtils.getDrawableArray(this, R.array.menu_icons)
        //Upstream SmsForwarder's usage-tips popup is no longer shown on startup (still available from Settings)
    }

    //按返回键不退出回到桌面
    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        val intent = Intent(Intent.ACTION_MAIN)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
        intent.addCategory(Intent.CATEGORY_HOME)
        startActivity(intent)
    }

    fun openMenu() {
        mSlidingRootNav.openMenu()
    }

    fun closeMenu() {
        mSlidingRootNav.closeMenu()
    }

    fun isMenuOpen(): Boolean {
        return mSlidingRootNav.isMenuOpened
    }

    private fun initSlidingMenu(savedInstanceState: Bundle?) {
        mSlidingRootNav = SlidingRootNavBuilder(this).withGravity(if (ResUtils.isRtl(this)) SlideGravity.RIGHT else SlideGravity.LEFT).withMenuOpened(false).withContentClickableWhenMenuOpened(false).withSavedState(savedInstanceState).withMenuLayout(R.layout.menu_left_drawer).inject()
        mLLMenu = mSlidingRootNav.layout.findViewById(R.id.ll_menu)
        ViewUtils.setVisibility(mLLMenu, false)

        val items = mutableListOf<DrawerItem<*>>()
        //One slot per row: spaces keep their place so a row's position matches its action
        DrawerMenu.layout(SettingUtils.simpleMode).forEach { id ->
            if (id == DrawerMenu.NONE) {
                items.add(SpaceItem(15))
            } else {
                items.add(createItemFor(id))
            }
        }

        mAdapter = DrawerAdapter(items)
        mAdapter.setListener(this)
        val list: RecyclerView = findViewById(R.id.list)
        list.isNestedScrollingEnabled = false
        list.layoutManager = LinearLayoutManager(this)
        list.adapter = mAdapter
        if (!SettingUtils.simpleMode) mAdapter.setSelected(0)
        mSlidingRootNav.isMenuLocked = false
        mSlidingRootNav.layout.addDragStateListener(object : DragStateListener {
            override fun onDragStart() {
                ViewUtils.setVisibility(mLLMenu, true)
            }

            override fun onDragEnd(isMenuOpened: Boolean) {
                ViewUtils.setVisibility(mLLMenu, isMenuOpened)
            }
        })
    }

    override fun onItemSelected(position: Int) {
        needToAppListFragment = false
        val action = DrawerMenu.actionAt(SettingUtils.simpleMode, position)
        when (action) {
            POS_MODE -> switchUiMode()

            POS_LOG, POS_RULE, POS_SENDER, POS_SETTING -> {
                if (SettingUtils.simpleMode) {
                    SettingUtils.simpleMode = false
                    mSlidingRootNav.closeMenu()
                    restartApplication()
                    return
                }
                val tab = mTabLayout.getTabAt(action)
                tab?.select()
                mSlidingRootNav.closeMenu()
            }

            POS_TASK -> openNewPage(TasksFragment::class.java)
            POS_SERVER -> openNewPage(ServerFragment::class.java)
            POS_CLIENT -> openNewPage(ClientFragment::class.java)
            POS_FRPC -> {
                if (App.FrpclibInited) {
                    openNewPage(FrpcFragment::class.java)
                    return
                }

                val title = if (!FileUtils.isFileExists(filesDir.absolutePath + "/libs/libgojni.so")) {
                    String.format(getString(R.string.frpclib_download_title), FRPC_LIB_VERSION)
                } else {
                    getString(R.string.frpclib_version_mismatch)
                }

                MaterialDialog.Builder(this)
                    .title(title)
                    .content(R.string.download_frpc_tips)
                    .positiveText(R.string.lab_yes)
                    .negativeText(R.string.lab_no)
                    .onPositive { _: MaterialDialog?, _: DialogAction? ->
                        downloadFrpcLib()
                    }
                    .show()
            }

            POS_APPS -> {
                //检查读取应用列表权限是否获取
                XXPermissions.with(this)
                    .permission(PermissionLists.getGetInstalledAppsPermission())
                    .request(object : OnPermissionCallback {
                        override fun onResult(grantedList: MutableList<IPermission>, deniedList: MutableList<IPermission>) {
                            val allGranted = deniedList.isEmpty()
                            if (!allGranted) {
                                // 判断请求失败的权限是否被用户勾选了不再询问的选项
                                val doNotAskAgain = XXPermissions.isDoNotAskAgainPermissions(getTopActivity(), deniedList)
                                if (doNotAskAgain) {
                                    XXPermissions.startPermissionActivity(getContext(), deniedList)
                                }
                                // 处理权限请求失败的逻辑
                                XToastUtils.error(R.string.tips_get_installed_apps)
                                return
                            }
                            // 处理权限请求成功的逻辑
                            if (App.UserAppList.isEmpty() && App.SystemAppList.isEmpty()) {
                                XToastUtils.info(getString(R.string.loading_app_list))
                                val request = OneTimeWorkRequestBuilder<LoadAppListWorker>().build()
                                WorkManager.getInstance(getContext()).enqueue(request)
                                needToAppListFragment = true
                                return
                            }
                            openNewPage(AppListFragment::class.java)
                        }
                    })
            }

            POS_HELP -> AgentWebActivity.goWeb(this, getString(R.string.url_help))
            POS_ABOUT -> openNewPage(AboutFragment::class.java)
            POS_LANGUAGE -> showLanguageDialog()
        }
    }

    private fun showLanguageDialog() {
        val tags = listOf(AppLocale.TAG_SYSTEM, AppLocale.TAG_ENGLISH, AppLocale.TAG_PERSIAN)
        val labels = arrayOf(
            getString(R.string.follow_system),
            getString(R.string.english),
            getString(R.string.persian),
        )
        val current = AppLocale.normalizeTag(SettingUtils.appLanguageTag)
        val checked = tags.indexOf(current).coerceAtLeast(0)
        MaterialDialog.Builder(this)
            .title(R.string.language)
            .items(*labels)
            .itemsCallbackSingleChoice(checked) { dialog: MaterialDialog?, _: View?, which: Int, _: CharSequence? ->
                dialog?.dismiss()
                mSlidingRootNav.closeMenu()
                if (tags[which] != AppLocale.normalizeTag(SettingUtils.appLanguageTag)) {
                    AppLocale.apply(this, tags[which])
                }
                true
            }
            .negativeText(R.string.cancel)
            .show()
    }

    /**
     * Switches between the simple and expert UI in place.
     *
     * The old code killed the process right after writing the mode flag. The flag is written
     * asynchronously (SharedPreferences.apply), so the write could be lost and the app reopened in
     * the same mode, which looked like "Expert mode does nothing". Recreating the activity rebuilds
     * the drawer, tabs and start screen without touching the process.
     */
    private fun switchUiMode() {
        SettingUtils.simpleMode = !SettingUtils.simpleMode
        skipAccessPrompt = true
        mSlidingRootNav.closeMenu()
        recreate()
    }

    private fun createItemFor(position: Int): DrawerItem<*> {
        val (icon, title) = when (position) {
            POS_MODE -> {
                val text = getString(if (SettingUtils.simpleMode) R.string.menu_expert_mode else R.string.menu_simple_mode)
                mMenuIcons[POS_SETTING] to text
            }
            POS_LANGUAGE -> (androidx.core.content.ContextCompat.getDrawable(this, R.drawable.ic_language)
                ?: mMenuIcons[POS_HELP]) to getString(R.string.language)
            else -> mMenuIcons[position] to mMenuTitles[position]
        }
        return SimpleItem(icon, title)
            .withIconTint(ThemeUtils.resolveColor(this, R.attr.xui_config_color_content_text))
            .withTextTint(ThemeUtils.resolveColor(this, R.attr.xui_config_color_content_text))
            .withSelectedIconTint(ThemeUtils.getMainThemeColor(this))
            .withSelectedTextTint(ThemeUtils.getMainThemeColor(this))
    }

    //动态加载FrpcLib
    private fun downloadFrpcLib() {
        val cpuAbi = when (Build.CPU_ABI) {
            "x86" -> "x86"
            "x86_64" -> "x86_64"
            "arm64-v8a" -> "arm64-v8a"
            else -> "armeabi-v7a"
        }

        val libPath = filesDir.absolutePath + "/libs"
        val soFile = File(libPath)
        if (!soFile.exists()) soFile.mkdirs()
        val downloadUrl = String.format(FRPC_LIB_DOWNLOAD_URL, FRPC_LIB_VERSION, cpuAbi)
        val mContext = this
        val dialog: MaterialDialog = MaterialDialog.Builder(mContext)
            .title(String.format(getString(R.string.frpclib_download_title), FRPC_LIB_VERSION))
            .content(getString(R.string.frpclib_download_content))
            .contentGravity(GravityEnum.CENTER)
            .progress(false, 0, true)
            .progressNumberFormat("%2dMB/%1dMB")
            .build()

        XHttp.downLoad(downloadUrl)
            .ignoreHttpsCert()
            .savePath(cacheDir.absolutePath)
            .execute(object : DownloadProgressCallBack<String?>() {
                override fun onStart() {
                    dialog.show()
                }

                override fun onError(e: ApiException) {
                    dialog.dismiss()
                    XToastUtils.error(e.message.toString())
                }

                override fun update(bytesRead: Long, contentLength: Long, done: Boolean) {
                    Log.d(TAG, "onProgress: bytesRead=$bytesRead, contentLength=$contentLength")
                    dialog.maxProgress = (contentLength / 1048576L).toInt()
                    dialog.setProgress((bytesRead / 1048576L).toInt())
                }

                override fun onComplete(srcPath: String) {
                    dialog.dismiss()
                    Log.d(TAG, "srcPath = $srcPath")

                    val srcFile = File(srcPath)
                    val destFile = File("$libPath/libgojni.so")
                    FileUtils.moveFile(srcFile, destFile, null)

                    MaterialDialog.Builder(this@MainActivity)
                        .iconRes(R.drawable.ic_menu_frpc)
                        .title(R.string.menu_frpc)
                        .content(R.string.download_frpc_tips2)
                        .cancelable(false)
                        .positiveText(R.string.confirm)
                        .onPositive { _: MaterialDialog?, _: DialogAction? ->
                            restartApplication()
                        }
                        .show()
                }
            })

    }

}
