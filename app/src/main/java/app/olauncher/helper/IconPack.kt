package app.olauncher.helper

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.content.res.Resources
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Rect
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.Xml
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import app.olauncher.R
import app.olauncher.data.FolderStore
import app.olauncher.data.Prefs
import org.xmlpull.v1.XmlPullParser

/**
 * Icons for the icon column and the dock. Where an icon comes from, in order:
 *  1. the icon chosen for that app (long press on the icon > Change icon)
 *  2. an installed icon pack, if one is selected in settings
 *  3. the built-in Arcticons line icons (~500 popular apps), when that source is selected (the default)
 *  4. Noir's own thin line icons (original artwork: symbols for what an app does, not copies of logos),
 *     or first the app's own monochrome icon (Android 13+) when that source is selected
 *  5. the first letter of the app in a thin circle
 */
object IconPack {

    const val SOURCE_ARCTICONS = "arcticons"
    const val SOURCE_NOIR = "noir"
    const val SOURCE_APP = "app"

    /** Sources built into Noir; anything else is an icon pack's package */
    private val BUILT_IN_SOURCES = setOf(SOURCE_ARCTICONS, SOURCE_NOIR, SOURCE_APP)

    const val OVERRIDE_APP = "app"
    const val OVERRIDE_ARCTICONS = "arcticons"
    const val OVERRIDE_PACK = "pack"
    const val OVERRIDE_LETTER = "letter"
    const val OVERRIDE_NOIR_PREFIX = "noir:"

    private val icons: Map<String, String> = buildMap {
        fun map(icon: String, vararg packages: String) = packages.forEach { put(it, icon) }
        // Phone, messages, contacts
        map("phone", "com.samsung.android.dialer", "com.google.android.dialer", "com.android.dialer")
        map("message", "com.samsung.android.messaging", "com.google.android.apps.messaging", "com.android.mms")
        map("person", "com.samsung.android.app.contacts", "com.google.android.contacts", "com.android.contacts")
        map("chat", "com.facebook.orca", "com.facebook.mlite", "com.reddit.frontpage", "org.thoughtcrime.securesms")
        map("chats", "com.viber.voip", "com.skype.raider")
        map("ticks", "com.whatsapp", "com.whatsapp.w4b")
        map("plane", "org.telegram.messenger", "org.thunderdog.challegram", "org.telegram.plus")
        map("people", "com.facebook.katana", "com.facebook.lite", "com.microsoft.teams")
        map("at", "com.twitter.android", "com.instagram.barcelona", "org.joinmastodon.android")
        map("briefcase", "com.linkedin.android")
        map("headphones", "com.discord", "grit.storytel.app", "com.audible.application")
        map("video_camera", "us.zoom.videomeetings", "com.google.android.apps.tachyon", "com.google.android.apps.meetings")
        // Camera, photos, video
        map("camera", "com.sec.android.app.camera", "com.google.android.GoogleCamera", "com.android.camera",
            "com.instagram.android", "com.snapchat.android")
        map("picture", "com.sec.android.gallery3d", "com.google.android.apps.photos", "com.miui.gallery",
            "com.oneplus.gallery", "com.android.gallery3d", "com.pinterest")
        map("video", "com.google.android.youtube", "app.revanced.android.youtube", "org.videolan.vlc")
        map("video_vertical", "com.zhiliaoapp.musically", "com.ss.android.ugc.trill")
        map("tv", "com.netflix.mediaclient", "com.disney.disneyplus", "com.wbd.stream", "com.hbo.hbonow",
            "tv.twitch.android.app", "com.amazon.avod.thirdpartyclient", "com.google.android.videos")
        map("pencil", "com.canva.editor", "com.niksoftware.snapseed", "com.adobe.lrmobile")
        // Music, audio
        map("music", "com.google.android.apps.youtube.music", "app.revanced.android.apps.youtube.music",
            "com.deezer.android.app", "com.apple.android.music", "com.soundcloud.android")
        map("bars", "com.spotify.music")
        map("wave", "com.shazam.android")
        map("podcast", "au.com.shiftyjelly.pocketcasts", "com.google.android.apps.podcasts")
        map("mic", "com.sec.android.app.voicenote", "com.google.android.apps.recorder")
        // Web, search, AI
        map("globe", "com.android.chrome", "com.sec.android.app.sbrowser", "org.mozilla.firefox",
            "com.brave.browser", "com.opera.browser", "com.microsoft.emmx", "com.duckduckgo.mobile.android")
        map("search", "com.google.android.googlequicksearchbox")
        map("sparkle", "com.openai.chatgpt", "com.google.android.apps.bard", "com.anthropic.claude",
            "com.microsoft.copilot", "ai.perplexity.app.android")
        map("translate", "com.google.android.apps.translate")
        map("terminal", "com.termux")
        // Maps, travel
        map("maps", "com.google.android.apps.maps", "com.here.app.maps")
        map("navigation", "com.waze", "com.sygic.aura")
        map("car", "com.google.android.projection.gearhead", "ee.mtakso.client", "com.ubercab", "com.yandex.taxi")
        map("food", "com.glovo", "com.wolt.android", "com.global.foodpanda.android", "com.takeaway.android")
        // Time, tasks, notes
        map("calendar", "com.samsung.android.calendar", "com.google.android.calendar")
        map("clock", "com.sec.android.app.clockpackage", "com.google.android.deskclock")
        map("calculator", "com.sec.android.app.popupcalculator", "com.google.android.calculator", "com.android.calculator2")
        map("notes", "com.google.android.keep", "com.samsung.android.app.notes", "com.microsoft.office.onenote",
            "com.evernote", "md.obsidian", "notion.id")
        map("tasks", "com.google.android.apps.tasks", "com.microsoft.todos", "com.todoist")
        map("mail", "com.google.android.gm", "com.samsung.android.email.provider", "com.microsoft.office.outlook",
            "ch.protonmail.android", "com.yahoo.mobile.client.android.mail")
        map("document", "com.google.android.apps.docs.editors.docs", "com.microsoft.office.word",
            "com.adobe.reader", "com.microsoft.office.officehubrow")
        map("table", "com.google.android.apps.docs.editors.sheets", "com.microsoft.office.excel")
        map("cloud", "com.google.android.apps.docs", "com.dropbox.android", "com.microsoft.skydrive")
        map("folder", "com.sec.android.app.myfiles", "com.google.android.apps.nbu.files", "com.android.documentsui")
        // Shopping, money
        map("bag", "com.android.vending", "com.sec.android.app.samsungapps", "com.einnovation.temu",
            "com.zzkko", "com.alibaba.aliexpresshd")
        map("cart", "com.amazon.mShop.android.shopping", "ro.emag.android", "com.ebay.mobile")
        map("card", "com.revolut.revolut")
        map("wallet", "com.google.android.apps.walletnfcrel", "com.samsung.android.spay", "com.paypal.android.p2pmobile")
        // Settings, tools, home
        map("sliders", "com.android.settings")
        map("key", "com.google.android.apps.authenticator2", "com.azure.authenticator", "com.x8bit.bitwarden",
            "com.agilebits.onepassword")
        map("shield", "ch.protonvpn.android", "com.nordvpn.android", "com.cloudflare.onedotonedotonedotone")
        map("home", "com.google.android.apps.chromecast.app", "com.samsung.android.oneconnect")
        map("scan", "com.google.ar.lens")
        // Health, reading, games
        map("heart", "com.sec.android.app.shealth", "com.google.android.apps.fitness")
        map("dumbbell", "com.strava", "com.nike.plusgps")
        map("book", "com.amazon.kindle", "com.google.android.apps.books", "com.goodreads")
        map("news", "com.google.android.apps.magazines", "flipboard.app")
        map("gamepad", "com.google.android.play.games", "com.valvesoftware.android.steam.community")
        map("sun", "com.sec.android.daemonapp", "com.google.android.apps.weather", "com.accuweather.android")
    }

    /** For apps not in the list: a word in the package or the name that says what the app does */
    private val keywords = listOf(
        "bank" to "bank", "банк" to "bank", "pay" to "wallet", "wallet" to "wallet",
        "camera" to "camera", "камера" to "camera", "gallery" to "picture", "photo" to "picture",
        "music" to "music", "музик" to "music", "radio" to "podcast", "podcast" to "podcast",
        "mail" to "mail", "поща" to "mail", "weather" to "sun", "време" to "sun",
        "calc" to "calculator", "калкул" to "calculator", "note" to "notes", "бележ" to "notes",
        "calendar" to "calendar", "календар" to "calendar", "clock" to "clock", "часовник" to "clock",
        "map" to "maps", "карт" to "maps", "taxi" to "car", "такси" to "car",
        "food" to "food", "храна" to "food", "shop" to "bag", "store" to "bag", "магазин" to "bag",
        "game" to "gamepad", "игр" to "gamepad", "health" to "heart", "fitness" to "dumbbell",
        "book" to "book", "книг" to "book", "news" to "news", "новини" to "news",
        "browser" to "globe", "vpn" to "shield", "auth" to "key", "pass" to "key",
        "chat" to "chat", "messag" to "message", "съобщ" to "message", "video" to "video", "tv" to "tv",
        "files" to "folder", "файл" to "folder", "scan" to "scan", "home" to "home", "translat" to "translate",
    )

    fun icon(context: Context, packageName: String, label: String): Drawable {
        val prefs = Prefs(context)
        if (FolderStore.isFolder(packageName)) return styledNoir(context, prefs, "folder")!!
        when (val choice = prefs.getIconOverride(packageName)) {
            null -> {}
            OVERRIDE_APP -> monochrome(context, packageName)?.let { return it }
            OVERRIDE_ARCTICONS -> Arcticons.icon(context, packageName)?.let { return it }
            OVERRIDE_PACK -> packIcon(context, prefs.iconSource, packageName)?.let { return it }
            OVERRIDE_LETTER -> return letter(context, label, prefs)
            else -> styledNoir(context, prefs, choice.removePrefix(OVERRIDE_NOIR_PREFIX))?.let { return it }
        }
        return automatic(context, prefs, packageName, label)
    }

    /** The icon an app gets when nothing was chosen for it */
    fun automatic(context: Context, prefs: Prefs, packageName: String, label: String): Drawable {
        val source = prefs.iconSource
        if (source !in BUILT_IN_SOURCES) packIcon(context, source, packageName)?.let { return it }
        if (source == SOURCE_ARCTICONS) Arcticons.icon(context, packageName)?.let { return it }
        if (source == SOURCE_APP) monochrome(context, packageName)?.let { return it }
        noirName(packageName, label)?.let { name -> styledNoir(context, prefs, name)?.let { return it } }
        if (source != SOURCE_APP) monochrome(context, packageName)?.let { return it }
        return letter(context, label, prefs)
    }

    /** Name of the Noir icon for an app: known apps first, then words in its package or name */
    fun noirName(packageName: String, label: String): String? {
        icons[packageName]?.let { return it }
        val haystack = (packageName + " " + label).lowercase()
        return keywords.firstOrNull { haystack.contains(it.first) }?.second
    }

    fun noir(context: Context, name: String): Drawable? =
        NoirIcons.ALL[name]?.let { ContextCompat.getDrawable(context, it)?.mutate() }

    /** Thin lines next to Arcticons, Noir's usual weight otherwise */
    private fun thin(prefs: Prefs) = prefs.iconSource == SOURCE_ARCTICONS

    fun styledNoir(context: Context, prefs: Prefs, name: String): Drawable? =
        (if (thin(prefs)) Arcticons.noirThin(context, name) else null) ?: noir(context, name)

    fun letter(context: Context, label: String, prefs: Prefs = Prefs(context)): Drawable =
        LetterIcon(context, label, if (thin(prefs)) 0.6f else 1.4f)

    fun emptySlot(context: Context): Drawable = ContextCompat.getDrawable(context, R.drawable.noir_icon_add)!!.mutate().apply { alpha = 90 }

    // ---------- The app's own monochrome icon (Android 13+ themed icons) ----------

    fun monochrome(context: Context, packageName: String): Drawable? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
        val pm = context.packageManager
        val icon = try {
            pm.getLaunchIntentForPackage(packageName)?.let { pm.getActivityIcon(it) } ?: pm.getApplicationIcon(packageName)
        } catch (e: Exception) {
            return null
        }
        val mono = (icon as? AdaptiveIconDrawable)?.monochrome ?: return null
        return MonochromeIcon(context, mono.mutate())
    }

    /**
     * The monochrome layer is 108 units with the glyph in the middle; it's scaled so the glyph is
     * about as big as Noir's line icons, and drawn in white like them.
     */
    private class MonochromeIcon(context: Context, private val layer: Drawable) : Drawable() {
        private val density = context.resources.displayMetrics.density
        private val scaled = Rect()

        init {
            layer.colorFilter = PorterDuffColorFilter(0xFFFFFFFF.toInt(), PorterDuff.Mode.SRC_IN)
        }

        override fun onBoundsChange(bounds: Rect) {
            val size = minOf(bounds.width(), bounds.height()) * 1.7f
            val cx = bounds.exactCenterX()
            val cy = bounds.exactCenterY()
            scaled.set((cx - size / 2).toInt(), (cy - size / 2).toInt(), (cx + size / 2).toInt(), (cy + size / 2).toInt())
            layer.bounds = scaled
        }

        override fun draw(canvas: Canvas) {
            val save = canvas.save()
            canvas.clipRect(bounds)
            layer.draw(canvas)
            canvas.restoreToCount(save)
        }

        override fun getIntrinsicWidth() = (24 * density).toInt()
        override fun getIntrinsicHeight() = (24 * density).toInt()
        override fun setAlpha(alpha: Int) {
            layer.alpha = alpha
        }

        override fun setColorFilter(colorFilter: ColorFilter?) {
            layer.colorFilter = colorFilter ?: PorterDuffColorFilter(0xFFFFFFFF.toInt(), PorterDuff.Mode.SRC_IN)
        }

        override fun setTintList(tint: ColorStateList?) {
            if (tint != null) layer.colorFilter = PorterDuffColorFilter(tint.defaultColor, PorterDuff.Mode.SRC_IN)
        }

        @Deprecated("Deprecated in Java")
        override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    // ---------- Icon packs from the Play Store (ADW / Nova format) ----------

    data class InstalledPack(val packageName: String, val label: String)

    private val packIntents = listOf(
        "org.adw.launcher.THEMES", "com.novalauncher.THEME", "com.teslacoilsw.launcher.THEME",
        "com.gau.go.launcherex.theme", "com.anddoes.launcher.THEME",
    )

    fun installedPacks(context: Context): List<InstalledPack> {
        val pm = context.packageManager
        return packIntents.flatMap { action ->
            runCatching { pm.queryIntentActivities(Intent(action), 0) }.getOrDefault(emptyList())
        }.map { it.activityInfo.packageName }.distinct().map { pkg ->
            val label = runCatching { pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() }.getOrDefault(pkg)
            InstalledPack(pkg, label)
        }.sortedBy { it.label.lowercase() }
    }

    private class LoadedPack(val resources: Resources, val byComponent: Map<String, String>, val byPackage: Map<String, String>)

    private var loaded: Pair<String, LoadedPack?>? = null

    private fun pack(context: Context, packPackage: String): LoadedPack? {
        loaded?.let { (pkg, pack) -> if (pkg == packPackage) return pack }
        val pack = runCatching { loadPack(context, packPackage) }.getOrNull()
        loaded = packPackage to pack
        return pack
    }

    /** Forgets the loaded pack, e.g. after another one was chosen or installed */
    fun reset() {
        loaded = null
    }

    private fun loadPack(context: Context, packPackage: String): LoadedPack? {
        val resources = context.packageManager.getResourcesForApplication(packPackage)
        val parser: XmlPullParser = resources.getIdentifier("appfilter", "xml", packPackage).let { id ->
            if (id != 0) resources.getXml(id)
            else Xml.newPullParser().apply { setInput(resources.assets.open("appfilter.xml"), "UTF-8") }
        }
        val byComponent = HashMap<String, String>()
        val byPackage = HashMap<String, String>()
        while (parser.next() != XmlPullParser.END_DOCUMENT) {
            if (parser.eventType != XmlPullParser.START_TAG || parser.name != "item") continue
            val component = parser.getAttributeValue(null, "component") ?: continue
            val drawable = parser.getAttributeValue(null, "drawable") ?: continue
            // "ComponentInfo{com.app/com.app.MainActivity}"
            val flat = component.substringAfter("{").substringBefore("}")
            val name = ComponentName.unflattenFromString(flat) ?: continue
            byComponent.putIfAbsent(name.flattenToString(), drawable)
            byPackage.putIfAbsent(name.packageName, drawable)
        }
        return LoadedPack(resources, byComponent, byPackage)
    }

    fun packIcon(context: Context, packPackage: String, packageName: String): Drawable? {
        if (packPackage in BUILT_IN_SOURCES) return null
        val pack = pack(context, packPackage) ?: return null
        val component = context.packageManager.getLaunchIntentForPackage(packageName)?.component?.flattenToString()
        val name = component?.let { pack.byComponent[it] } ?: pack.byPackage[packageName] ?: return null
        val id = pack.resources.getIdentifier(name, "drawable", packPackage).takeIf { it != 0 } ?: return null
        return runCatching { ResourcesCompat.getDrawable(pack.resources, id, null)?.mutate() }.getOrNull()
    }

    /** First letter in a thin circle, drawn in the launcher's font */
    private class LetterIcon(context: Context, label: String, private val line: Float = 1.4f) : Drawable() {
        private val letter = label.trimStart().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
        private val density = context.resources.displayMetrics.density
        private val circle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = 0xFFFFFFFF.toInt()
        }
        private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textAlign = Paint.Align.CENTER
            typeface = FontManager.typeface(context, FontManager.fontById(Prefs(context).fontId), FontManager.Weight.LIGHT)
        }

        override fun draw(canvas: Canvas) {
            val size = minOf(bounds.width(), bounds.height()).toFloat()
            // Same proportions as the vector icons: circle radius 8.5 and line 1.4 on a 24 grid
            val unit = size / 24f
            circle.strokeWidth = line * unit
            canvas.drawCircle(bounds.exactCenterX(), bounds.exactCenterY(), 8.5f * unit, circle)
            text.textSize = 9.5f * unit
            val y = bounds.exactCenterY() - (text.descent() + text.ascent()) / 2f
            canvas.drawText(letter, bounds.exactCenterX(), y, text)
        }

        override fun getIntrinsicWidth() = (24 * density).toInt()
        override fun getIntrinsicHeight() = (24 * density).toInt()
        override fun setAlpha(alpha: Int) {
            circle.alpha = alpha
            text.alpha = alpha
        }

        override fun setColorFilter(colorFilter: ColorFilter?) {
            circle.colorFilter = colorFilter
            text.colorFilter = colorFilter
        }

        @Deprecated("Deprecated in Java")
        override fun getOpacity() = PixelFormat.TRANSLUCENT
    }
}
