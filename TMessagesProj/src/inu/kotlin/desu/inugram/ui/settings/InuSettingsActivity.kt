package desu.inugram.ui.settings

import org.telegram.ui.Components.IconBackgroundColors
import org.telegram.ui.SettingsActivity
import android.content.Context
import android.view.View
import android.widget.EditText
import desu.inugram.SearchRegistry
import desu.inugram.helpers.InuUtils
import desu.inugram.helpers.SafeModeHelper
import org.telegram.messenger.ApplicationLoader
import org.telegram.messenger.LocaleController
import org.telegram.messenger.R
import org.telegram.ui.ActionBar.ActionBarMenuItem
import org.telegram.ui.Components.UItem
import org.telegram.ui.Components.UniversalAdapter
import org.telegram.ui.ProfileActivity
import java.util.Locale

class InuSettingsActivity : SettingsPageActivity() {
    override fun getTitle(): CharSequence = LocaleController.getString(R.string.InuSettings)

    private var searchAdapter: ProfileActivity.SearchAdapter? = null
    private var isSearchOpen = false
    private var safeModeBanner: WarningBanner? = null

    override fun createView(context: Context): View {
        safeModeBanner = null
        return super.createView(context).also {
            listView.overScrollMode = View.OVER_SCROLL_NEVER
            listView.isVerticalScrollBarEnabled = false

            val sAdapter = object : ProfileActivity.SearchAdapter(this, context) {
                override fun notifyDataSetChanged() {
                    if (isSearchOpen) {
                        listView.adapter.update(true)
                    }
                }
            }
            searchAdapter = sAdapter
            val menu = simpleActionBar.createMenu()
            val searchItem = menu.addItem(0, R.drawable.outline_header_search)
                .setIsSearchField(true)
            searchItem.setSearchFieldHint(LocaleController.getString(R.string.Search))
            searchItem.setActionBarMenuItemSearchListener(object : ActionBarMenuItem.ActionBarMenuItemSearchListener() {
                override fun onSearchExpand() {
                    isSearchOpen = true
                    sAdapter.search("")
                    listView.adapter.update(false)
                }

                override fun onSearchCollapse() {
                    isSearchOpen = false
                    sAdapter.search(null)
                    listView.adapter.update(false)
                }

                override fun onTextChanged(searchField: EditText) {
                    // entiny: lowercase query to match SearchAdapter lowercased entry titles
                    sAdapter.search(searchField.text.toString().lowercase(Locale.getDefault()))
                }
            })
        }
    }

    private fun createHeaderView(): View {
        val context = context ?: return View(org.telegram.messenger.ApplicationLoader.applicationContext)
        return InuSettingsHeader(context)
    }

    override fun fillItems(items: ArrayList<UItem>, adapter: UniversalAdapter) {
        if (isSearchOpen) {
            searchAdapter?.fillItems(items)
            return
        }

        SafeModeHelper.getNotice()?.let { notice ->
            val banner = safeModeBanner ?: SafeModeHelper.createBanner(this).also { safeModeBanner = it }
            banner.setText(notice)
            items.add(UItem.asCustomShadow(SAFE_MODE_BANNER, banner))
        }
        items.add(UItem.asCustomShadow(createHeaderView()))
        items.add(UItem.asShadow(null))

        items.add(UItem.asHeader(LocaleController.getString(R.string.OlgGroupAppearance)))
        items.add(SettingsActivity.SettingCell.Factory.of(CAT_HOME, IconBackgroundColors.BLUE_DEEP.top, IconBackgroundColors.BLUE_DEEP.bottom, R.drawable.settings_folders, LocaleController.getString(R.string.InuHomeAndChatList), LocaleController.getString(R.string.OlgSubHome)))
        items.add(SettingsActivity.SettingCell.Factory.of(CAT_ANNOYANCES, IconBackgroundColors.PURPLE.top, IconBackgroundColors.PURPLE.bottom, R.drawable.settings_features, LocaleController.getString(R.string.InuAnnoyances), LocaleController.getString(R.string.OlgSubInterface)))
        items.add(UItem.asShadow(null))

        items.add(UItem.asHeader(LocaleController.getString(R.string.OlgGroupCommunication)))
        items.add(SettingsActivity.SettingCell.Factory.of(CAT_CHATS, IconBackgroundColors.ORANGE.top, IconBackgroundColors.ORANGE.bottom, R.drawable.settings_chat, LocaleController.getString(R.string.InuChatsAndMessages), LocaleController.getString(R.string.OlgSubChats)))
        items.add(SettingsActivity.SettingCell.Factory.of(CAT_MEDIA, IconBackgroundColors.GREEN.top, IconBackgroundColors.GREEN.bottom, R.drawable.settings_calls, LocaleController.getString(R.string.InuMediaAndCalls), LocaleController.getString(R.string.OlgSubMedia)))
        items.add(SettingsActivity.SettingCell.Factory.of(CAT_NETWORK, IconBackgroundColors.RED.top, IconBackgroundColors.RED.bottom, R.drawable.settings_sounds, LocaleController.getString(R.string.InuNetworkAndNotifications), LocaleController.getString(R.string.OlgSubNetwork)))
        items.add(UItem.asShadow(null))

        items.add(UItem.asHeader(LocaleController.getString(R.string.OlgGroupAccount)))
        items.add(SettingsActivity.SettingCell.Factory.of(CAT_PROFILE_ACCOUNTS, IconBackgroundColors.BLUE.top, IconBackgroundColors.BLUE.bottom, R.drawable.settings_account, LocaleController.getString(R.string.InuProfileAndAccounts), LocaleController.getString(R.string.OlgSubProfile)))
        items.add(SettingsActivity.SettingCell.Factory.of(CAT_PRIVACY, IconBackgroundColors.GREEN.top, IconBackgroundColors.GREEN.bottom, R.drawable.settings_privacy, LocaleController.getString(R.string.InuPrivacyAndFreedom), LocaleController.getString(R.string.OlgSubPrivacy)))
        items.add(SettingsActivity.SettingCell.Factory.of(CAT_RESTRICTED, IconBackgroundColors.ORANGE_DEEP.top, IconBackgroundColors.ORANGE_DEEP.bottom, R.drawable.settings_policy, LocaleController.getString(R.string.InuRestrictedFeatures), LocaleController.getString(R.string.OlgSubRestricted)))
        items.add(UItem.asShadow(null))

        items.add(UItem.asHeader(LocaleController.getString(R.string.OlgGroupIntelligence)))
        items.add(SettingsActivity.SettingCell.Factory.of(BUTTON_AI, IconBackgroundColors.CYAN.top, IconBackgroundColors.CYAN.bottom, R.drawable.settings_ask, LocaleController.getString(R.string.InuAiAndTranslator), LocaleController.getString(R.string.OlgSubAi)))
        items.add(SettingsActivity.SettingCell.Factory.of(BUTTON_TRANSLATION, IconBackgroundColors.PURPLE.top, IconBackgroundColors.PURPLE.bottom, R.drawable.settings_language, LocaleController.getString(R.string.OlgTranslation), LocaleController.getString(R.string.OlgSubTranslation)))
        items.add(UItem.asShadow(null))

        items.add(UItem.asHeader(LocaleController.getString(R.string.OlgGroupApplication)))
        items.add(SettingsActivity.SettingCell.Factory.of(CAT_SYSTEM, IconBackgroundColors.BLUE_DEEP.top, IconBackgroundColors.BLUE_DEEP.bottom, R.drawable.settings_data, LocaleController.getString(R.string.InuRootSystem), LocaleController.getString(R.string.OlgSubSystem)))
        items.add(SettingsActivity.SettingCell.Factory.of(CAT_ABOUT, IconBackgroundColors.GRAY.top, IconBackgroundColors.GRAY.bottom, R.drawable.settings_faq, LocaleController.getString(R.string.InuAbout), LocaleController.getString(R.string.OlgSubAbout)))
        items.add(UItem.asShadow(null))
    }

    override fun onClick(item: UItem, view: View, position: Int, x: Float, y: Float) {
        if (item.instanceOf(org.telegram.ui.Cells.SettingsSearchCell.Factory::class.java)) {
            val result = item.`object` as? ProfileActivity.SearchAdapter.SearchResult
            if (result != null) {
                result.open(parentLayout)
                searchAdapter?.addRecent(result)
            }
            return
        }
        val ctx = context ?: return
        when (item.id) {
            CAT_APPEARANCE -> presentFragment(SchemaPageActivity(Schemas.APPEARANCE))
            CAT_HOME -> presentFragment(SchemaPageActivity(Schemas.HOME))
            CAT_CHATS -> presentFragment(SchemaPageActivity(Schemas.CHATS))
            CAT_MEDIA -> presentFragment(SchemaPageActivity(Schemas.MEDIA))
            BUTTON_AI -> presentFragment(AiSettingsActivity())
            CAT_PROFILE_ACCOUNTS -> presentFragment(SchemaPageActivity(Schemas.PROFILE))
            CAT_PRIVACY -> presentFragment(SchemaPageActivity(Schemas.PRIVACY))
            CAT_RESTRICTED -> presentFragment(SchemaPageActivity(Schemas.RESTRICTED))
            CAT_NETWORK -> presentFragment(SchemaPageActivity(Schemas.NETWORK))
            CAT_SLOP -> presentFragment(SchemaPageActivity(Schemas.SLOP))
            CAT_ANNOYANCES -> presentFragment(SchemaPageActivity(Schemas.ANNOYANCES))
            CAT_SYSTEM -> presentFragment(SchemaPageActivity(Schemas.SYSTEM))
            BUTTON_WHATS_NEW -> presentFragment(WhatsNewActivity())
            CAT_ABOUT -> presentFragment(OligarchAboutActivity())
            BUTTON_TRANSLATION -> presentFragment(TranslatorSettingsActivity())
            // #if PLUGINS
            BUTTON_PLUGINS -> presentFragment(PluginsActivity())
            // #endif
        }
    }

    companion object {
        private val SAFE_MODE_BANNER = InuUtils.generateId()
        private val CAT_APPEARANCE = InuUtils.generateId()
        private val CAT_CHATS = InuUtils.generateId()
        private val CAT_MEDIA = InuUtils.generateId()
        private val BUTTON_AI = InuUtils.generateId()
        private val CAT_PROFILE_ACCOUNTS = InuUtils.generateId()
        private val CAT_PRIVACY = InuUtils.generateId()
        private val CAT_SLOP = InuUtils.generateId()
        private val CAT_ANNOYANCES = InuUtils.generateId()
        private val CAT_RESTRICTED = InuUtils.generateId()
        private val CAT_NETWORK = InuUtils.generateId()
        private val CAT_HOME = InuUtils.generateId()
        private val CAT_SYSTEM = InuUtils.generateId()
        private val BUTTON_PLUGINS = InuUtils.generateId()
        private val CAT_ABOUT = InuUtils.generateId()
        private val BUTTON_WHATS_NEW = InuUtils.generateId()
        private val BUTTON_TRANSLATION = InuUtils.generateId()

        @JvmField
        val PAGE = SearchRegistry.Page(
            slug = "root",
            titleRes = R.string.InuSettings,
            iconRes = R.drawable.icon_settings_inu,
            factory = ::InuSettingsActivity,
            entries = listOf(
                SearchRegistry.Entry("ai-settings-open", R.string.InuAiAndTranslator, BUTTON_AI),
                SearchRegistry.Entry("plugins-open", R.string.InuPlugins, BUTTON_PLUGINS),
            ),
        )
    }
}
