package desu.inugram.ui.settings

import android.content.Context
import android.view.Gravity
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import org.telegram.messenger.AndroidUtilities
import desu.inugram.helpers.update.UpdateHelper
import org.telegram.messenger.BuildConfig
import org.telegram.messenger.LocaleController
import org.telegram.messenger.R
import org.telegram.messenger.browser.Browser
import org.telegram.ui.ActionBar.AlertDialog
import org.telegram.ui.ActionBar.Theme
import org.telegram.ui.Components.LayoutHelper
import org.telegram.ui.Components.UItem
import org.telegram.ui.Components.UniversalAdapter

class OligarchAboutActivity : SettingsPageActivity() {
    override fun getTitle(): CharSequence = LocaleController.getString(R.string.InuAbout)

    private class Header(context: Context) : LinearLayout(context) {
        init {
            orientation = VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, AndroidUtilities.dp(18f), 0, AndroidUtilities.dp(16f))
            val logo = ImageView(context).apply { setImageResource(R.drawable.oligarch_splash) }
            addView(logo, LayoutHelper.createLinear(96, 96, Gravity.CENTER_HORIZONTAL))
            val name = TextView(context).apply {
                text = "Oligarch"
                setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, 22f)
                setTypeface(AndroidUtilities.bold())
                setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText))
                gravity = Gravity.CENTER
            }
            addView(name, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL, 0, 12, 0, 0))
            val tagline = TextView(context).apply {
                text = LocaleController.getString(R.string.OlgAboutTagline)
                setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, 14f)
                setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText2))
                gravity = Gravity.CENTER
            }
            addView(tagline, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL, 0, 4, 0, 0))
        }
    }

    override fun fillItems(items: ArrayList<UItem>, adapter: UniversalAdapter) {
        items.add(UItem.asCustomShadow(Header(context)))
        items.add(UItem.asShadow(null))
        items.add(UItem.asButton(ID_VERSION, R.drawable.msg_info, LocaleController.getString(R.string.OlgAboutVersion),
            "${UpdateHelper.stockVersionName} (${BuildConfig.STOCK_VERSION_CODE})"))
        items.add(mkSubPageButton(ID_ABOUT, R.drawable.msg_help, LocaleController.getString(R.string.OlgAboutOligarch)))
        items.add(UItem.asButton(ID_CHANNEL, R.drawable.msg_channel, LocaleController.getString(R.string.OlgAboutChannel), "@Oligarch_org"))
        items.add(mkSubPageButton(ID_PRIVACY, R.drawable.msg_policy, LocaleController.getString(R.string.OlgPrivacyPolicy)))
        items.add(mkSubPageButton(ID_LICENSES, R.drawable.msg_permissions, LocaleController.getString(R.string.OlgLicenses)))
        items.add(mkSubPageButton(ID_CREDITS, R.drawable.msg_contacts, LocaleController.getString(R.string.OlgCredits)))
        items.add(UItem.asShadow(null))
    }

    private fun showText(title: Int, message: Int) {
        val ctx = context ?: return
        showDialog(
            AlertDialog.Builder(ctx)
                .setTitle(LocaleController.getString(title))
                .setMessage(LocaleController.getString(message))
                .setPositiveButton(LocaleController.getString(R.string.OK), null)
                .create()
        )
    }

    override fun onClick(item: UItem, view: android.view.View, position: Int, x: Float, y: Float) {
        when (item.id) {
            ID_ABOUT -> showText(R.string.OlgAboutOligarch, R.string.OlgAboutText)
            ID_CHANNEL -> Browser.openUrl(context ?: return, "https://t.me/Oligarch_org")
            ID_PRIVACY -> Browser.openUrl(context ?: return, LocaleController.getString(R.string.PrivacyPolicyUrl))
            ID_LICENSES -> showText(R.string.OlgLicenses, R.string.OlgLicensesText)
            ID_CREDITS -> showText(R.string.OlgCredits, R.string.OlgCreditsText)
        }
    }

    companion object {
        private val ID_VERSION = desu.inugram.helpers.InuUtils.generateId()
        private val ID_ABOUT = desu.inugram.helpers.InuUtils.generateId()
        private val ID_CHANNEL = desu.inugram.helpers.InuUtils.generateId()
        private val ID_PRIVACY = desu.inugram.helpers.InuUtils.generateId()
        private val ID_LICENSES = desu.inugram.helpers.InuUtils.generateId()
        private val ID_CREDITS = desu.inugram.helpers.InuUtils.generateId()
    }
}
