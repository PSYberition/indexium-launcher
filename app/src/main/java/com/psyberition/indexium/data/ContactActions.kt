package com.psyberition.indexium.data

/** What the contact card's two buttons do. [id] is the stable name used when saving a default. */
enum class ContactAction(val id: String) { Call("call"), Message("message") }

/** A shortcut as automatic linking sees it, free of platform types. */
data class FoldShortcut(val key: String, val label: String, val packageName: String, val categories: Set<String> = emptySet())

/** A contact as automatic linking sees it. */
data class FoldContact(val key: String, val name: String)

/**
 * Finds the per-person calling and messaging shortcuts that apps such as Messages, WhatsApp or
 * Signal publish ("Jane Doe", "Call Jane Doe"), tells which of the two they are, and pairs them with
 * the contact they are named after. Plain functions, unit tested.
 */
object ShortcutFolding {
    private const val CONVERSATION = "android.shortcut.conversation"

    private val callWords = setOf("call", "calls", "calling", "dial", "phone")
    private val messageWords = setOf("message", "messages", "messaging", "text", "texting", "sms", "chat", "chatting", "dm", "send")

    /** Words around a person's name in such labels; stripped before comparing with the contact. */
    private val noiseWords = callWords + messageWords + setOf("video", "voice", "audio", "to", "with", "a", "new")

    private val dialerPackages = setOf(
        "com.google.android.dialer", "com.android.dialer", "com.samsung.android.dialer",
        "com.android.server.telecom", "com.oneplus.dialer",
    )
    private val messagingPackages = setOf(
        "com.google.android.apps.messaging", "com.android.messaging", "com.android.mms",
        "com.samsung.android.messaging", "com.whatsapp", "com.whatsapp.w4b", "org.thoughtcrime.securesms",
        "org.telegram.messenger", "org.thunderdog.challegram", "com.discord", "com.facebook.orca",
        "com.facebook.mlite", "com.viber.voip", "com.skype.raider", "com.Slack", "com.snapchat.android",
        "com.instagram.android", "jp.naver.line.android", "com.tencent.mm", "im.vector.app", "org.signal.messenger",
        "com.google.android.apps.dynamite", "com.microsoft.teams", "us.zoom.videomeetings",
    )

    /** Contacts apps, whose per-person shortcuts open the contact itself (not a call or a message). */
    private val contactsPackages = setOf(
        "com.google.android.contacts", "com.android.contacts", "com.samsung.android.contacts",
        "com.samsung.android.app.contacts", "com.oneplus.contacts", "com.oplus.contacts",
        "com.sonyericsson.android.socialphonebook", "com.motorola.contacts",
    )

    /**
     * Whether a shortcut is for calling a person or messaging one, or null when it is neither (a
     * "New incognito tab" shortcut, a map shortcut...). A call word in the label wins, then a message
     * word, then the app (a dialer, a chat app) or a conversation category. Chat apps' unlabeled
     * conversation shortcuts are therefore messages: when unsure, a shortcut is a message.
     */
    fun classify(label: String, packageName: String, categories: Set<String> = emptySet()): ContactAction? {
        val words = words(label)
        return when {
            words.any { it in callWords } -> ContactAction.Call
            words.any { it in messageWords } -> ContactAction.Message
            packageName in dialerPackages -> ContactAction.Call
            packageName in messagingPackages || CONVERSATION in categories -> ContactAction.Message
            else -> null
        }
    }

    /**
     * Whether a shortcut comes from a Contacts app. Such a shortcut opens the person's contact page;
     * it is never offered as a way to call or message them, whatever its label says.
     */
    fun isContactsApp(packageName: String): Boolean = packageName in contactsPackages

    /**
     * Whether a shortcut labeled [label] is clearly about the contact named [contactName]: the same
     * words in any order ("Doe, Jane" for "Jane Doe"), once without anything stripped and once with
     * the call/message words around the name removed ("Call Jane Doe", "Chat with Jane Doe"). A
     * label that only shares a first name does not match.
     */
    fun matchesContact(label: String, contactName: String): Boolean {
        val name = words(contactName).sorted()
        if (name.isEmpty()) return false
        val plain = words(label).sorted()
        if (plain == name) return true
        val stripped = words(label).filterNot { it in noiseWords }.sorted()
        return stripped.isNotEmpty() && stripped == name
    }

    /**
     * The shortcuts to link now, as (contact key, shortcut key). Only calling and messaging shortcuts,
     * and shortcuts from a Contacts app, that are not linked yet, were not unlinked by the user (see [LinkState.autoSkip]) and match
     * exactly one person; a name shared by two different contacts is left alone.
     */
    fun plan(shortcuts: List<FoldShortcut>, contacts: List<FoldContact>, links: LinkState): List<Pair<String, String>> {
        if (contacts.isEmpty()) return emptyList()
        // Contacts by their sorted name words, so each shortcut is one lookup (same rule as [matchesContact]).
        val byName = HashMap<List<String>, MutableSet<String>>()
        for (c in contacts) {
            val name = words(c.name).sorted()
            if (name.isNotEmpty()) byName.getOrPut(name) { LinkedHashSet() } += (links.primaryOf(c.key) ?: c.key)
        }
        val out = ArrayList<Pair<String, String>>()
        for (shortcut in shortcuts) {
            if (shortcut.key in links.autoSkip || links.isLinked(shortcut.key)) continue
            if (classify(shortcut.label, shortcut.packageName, shortcut.categories) == null &&
                !isContactsApp(shortcut.packageName)
            ) continue
            val all = words(shortcut.label)
            val stripped = all.filterNot { it in noiseWords }.sorted()
            val people = LinkedHashSet<String>()
            byName[all.sorted()]?.let(people::addAll)
            if (stripped.isNotEmpty()) byName[stripped]?.let(people::addAll)
            if (people.size == 1) out += people.first() to shortcut.key
        }
        return out
    }

    private fun words(s: String): List<String> =
        s.lowercase().map { if (it.isLetterOrDigit()) it else ' ' }.joinToString("").split(' ').filter { it.isNotEmpty() }
}

/** One way to perform a [ContactAction]: the system app, or an app's shortcut for the contact. */
data class ActionOption(
    /** The app's package; this is what "Always" saves. Empty when the system app is unknown. */
    val packageName: String,
    /** The app's name, as the chooser shows it. */
    val label: String,
    /** The shortcut that starts it, or null for the system dialer or SMS app. */
    val shortcutKey: String? = null,
)

/** A contact's shortcut that can perform an action, for [ContactActionOptions.build]. */
data class ActionShortcut(val key: String, val label: String, val packageName: String, val appLabel: String)

/** What a tap on Call or Message does. */
sealed interface ActionStep {
    data class Launch(val option: ActionOption) : ActionStep
    data class Choose(val options: List<ActionOption>) : ActionStep
}

object ContactActionOptions {
    /**
     * The options for one tap: the system app first, then one shortcut per other app. A shortcut of the
     * same app as the system option adds nothing (that app already opens with the number), and a
     * plain call is preferred over a video call when an app has both.
     */
    fun build(system: ActionOption, shortcuts: List<ActionShortcut>): List<ActionOption> {
        val out = arrayListOf(system)
        val ordered = shortcuts.sortedWith(compareBy({ "video" in it.label.lowercase() }, { it.appLabel.lowercase() }, { it.label.lowercase() }))
        for (s in ordered) {
            if (out.none { it.packageName == s.packageName }) out += ActionOption(s.packageName, s.appLabel, s.key)
        }
        return out
    }

    /**
     * One option launches at once. With several, the saved default [savedPackage] launches if this
     * contact has it; otherwise the user picks.
     */
    fun decide(options: List<ActionOption>, savedPackage: String?): ActionStep {
        if (options.size == 1) return ActionStep.Launch(options.first())
        val saved = savedPackage?.let { pkg -> options.firstOrNull { it.packageName == pkg } }
        return if (saved != null) ActionStep.Launch(saved) else ActionStep.Choose(options)
    }
}
