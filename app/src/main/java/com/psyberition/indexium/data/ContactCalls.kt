package com.psyberition.indexium.data

/** What the contact card's call button does. */
enum class CallStep {
    /** CALL_PHONE is granted: place the call directly (ACTION_CALL). */
    PlaceDirect,

    /** Not granted yet: ask for CALL_PHONE, then decide again from the result. */
    RequestPermission,

    /** CALL_PHONE denied: open the dialer with the number filled in (ACTION_DIAL). */
    OpenDialer,
}

object ContactCalls {
    /** The call button was tapped. */
    fun onTap(callPermissionGranted: Boolean): CallStep =
        if (callPermissionGranted) CallStep.PlaceDirect else CallStep.RequestPermission

    /** The permission dialog was answered. */
    fun afterPermissionResult(granted: Boolean): CallStep =
        if (granted) CallStep.PlaceDirect else CallStep.OpenDialer
}
