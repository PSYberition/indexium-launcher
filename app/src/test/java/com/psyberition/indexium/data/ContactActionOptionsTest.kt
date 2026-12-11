package com.psyberition.indexium.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ContactActionOptionsTest {
    private val phone = ActionOption("com.google.android.dialer", "Phone")
    private val sms = ActionOption("com.google.android.apps.messaging", "Messages")
    private fun shortcut(pkg: String, app: String, label: String = "Jane Doe", id: String = label) =
        ActionShortcut("shortcut:$pkg/$id#0", label, pkg, app)

    @Test fun noShortcutsMeansJustTheSystemApp() {
        assertEquals(listOf(phone), ContactActionOptions.build(phone, emptyList()))
    }

    @Test fun buildsOneOptionPerAppAfterTheSystemApp() {
        val options = ContactActionOptions.build(
            sms,
            listOf(
                shortcut("org.signal.messenger", "Signal"),
                shortcut("com.whatsapp", "WhatsApp"),
                shortcut("com.whatsapp", "WhatsApp", id = "second"),
            ),
        )
        assertEquals(listOf("Messages", "Signal", "WhatsApp"), options.map { it.label })
        assertEquals(null, options.first().shortcutKey)
        assertTrue(options.drop(1).all { it.shortcutKey != null })
    }

    @Test fun aShortcutOfTheSystemAppIsNotAnExtraOption() {
        val options = ContactActionOptions.build(sms, listOf(shortcut("com.google.android.apps.messaging", "Messages")))
        assertEquals(listOf(sms), options)
    }

    @Test fun aPlainCallBeatsAVideoCallFromTheSameApp() {
        val options = ContactActionOptions.build(
            phone,
            listOf(
                shortcut("com.whatsapp", "WhatsApp", label = "Video call Jane", id = "v"),
                shortcut("com.whatsapp", "WhatsApp", label = "Call Jane", id = "c"),
            ),
        )
        assertEquals("c", options[1].shortcutKey!!.substringAfter("/").substringBefore("#"))
    }

    @Test fun oneOptionLaunchesAtOnceEvenWithASavedDefault() {
        assertEquals(ActionStep.Launch(phone), ContactActionOptions.decide(listOf(phone), "com.whatsapp"))
    }

    @Test fun severalOptionsAskUnlessASavedDefaultIsAmongThem() {
        val whatsapp = ActionOption("com.whatsapp", "WhatsApp", "shortcut:com.whatsapp/x#0")
        val options = listOf(sms, whatsapp)
        assertEquals(ActionStep.Choose(options), ContactActionOptions.decide(options, null))
        assertEquals(ActionStep.Launch(whatsapp), ContactActionOptions.decide(options, "com.whatsapp"))
        assertEquals(ActionStep.Launch(sms), ContactActionOptions.decide(options, sms.packageName))
        // The saved app has nothing for this contact: ask again.
        assertEquals(ActionStep.Choose(options), ContactActionOptions.decide(options, "org.signal.messenger"))
    }

    @Test fun defaultsAreKeptPerAction() {
        val d = LauncherDefaultApps().with(ContactAction.Call, "com.whatsapp")
        assertEquals("com.whatsapp", d.packageFor(ContactAction.Call))
        assertEquals(null, d.packageFor(ContactAction.Message))
        assertEquals(LauncherDefaultApps(), d.with(ContactAction.Call, null))
    }
}
