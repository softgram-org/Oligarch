package desu.inugram.ui.settings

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
        items.add(mkSubPageButton(CAT_HOME, R.drawable.msg_home, LocaleController.getString(R.string.InuHomeAndChatList)))
        items.add(mkSubPageButton(CAT_ANNOYANCES, R.drawable.msg_customize, LocaleController.getString(R.string.InuAnnoyances)))
        items.add(UItem.asShadow(null))

        items.add(UItem.asHeader(LocaleController.getString(R.string.OlgGroupCommunication)))
        items.add(mkSubPageButton(CAT_CHATS, R.drawable.msg_msgbubble, LocaleController.getString(R.string.InuChatsAndMessages)))
        items.add(mkSubPageButton(CAT_MEDIA, R.drawable.msg_calls, LocaleController.getString(R.string.InuMediaAndCalls)))
        items.add(mkSubPageButton(CAT_NETWORK, R.drawable.msg_notifications, LocaleController.getString(R.string.InuNetworkAndNotifications)))
        items.add(UItem.asShadow(null))

        items.add(UItem.asHeader(LocaleController.getString(R.string.OlgGroupAccount)))
        items.add(mkSubPageButton(CAT_PROFILE_ACCOUNTS, R.drawable.msg_contacts, LocaleController.getString(R.string.InuProfileAndAccounts)))
        items.add(mkSubPageButton(CAT_PRIVACY, R.drawable.msg_secret, LocaleController.getString(R.string.InuPrivacyAndFreedom)))
        items.add(mkSubPageButton(CAT_RESTRICTED, R.drawable.msg_block, LocaleController.getString(R.string.InuRestrictedFeatures)))
        items.add(UItem.asShadow(null))

        items.add(UItem.asHeader(LocaleController.getString(R.string.OlgGroupIntelligence)))
        items.add(mkSubPageButton(BUTTON_AI, R.drawable.msg_bot, LocaleController.getString(R.string.InuAiAndTranslator)))
        items.add(mkSubPageButton(BUTTON_TRANSLATION, R.drawable.msg_translate, LocaleController.getString(R.string.OlgTranslation)))
        items.add(UItem.asShadow(null))

        items.add(UItem.asHeader(LocaleController.getString(R.string.OlgGroupApplication)))
        items.add(mkSubPageButton(CAT_SYSTEM, R.drawable.msg_settings, LocaleController.getString(R.string.InuRootSystem)))
        items.add(mkSubPageButton(CAT_ABOUT, R.drawable.msg_info, LocaleController.getString(R.string.InuAbout)))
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
