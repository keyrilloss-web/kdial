package com.kdial.app

import android.content.Context
import android.telecom.Call
import android.telecom.CallScreeningService
import org.json.JSONObject

class GlassCallScreeningService : CallScreeningService() {
    override fun onScreenCall(callDetails: Call.Details) {
        if (callDetails.callDirection != Call.Details.DIRECTION_INCOMING) {
            respondToCall(callDetails, CallResponse.Builder().build())
            return
        }
        val rawNum = callDetails.handle?.schemeSpecificPart?.replace(Regex("[^\\d+]"), "") ?: ""
        val prefs = getSharedPreferences("glassphone_block", Context.MODE_PRIVATE)
        val cfgStr = prefs.getString("config", null)
        var shouldBlock = false
        var notify = true

        if (cfgStr != null) {
            try {
                val cfg = JSONObject(cfgStr)
                notify = cfg.optBoolean("blockNotify", true)
                val blockUnknown = cfg.optBoolean("blockUnknown", false)
                val allow = cfg.optJSONArray("allowlist")
                val block = cfg.optJSONArray("blocklist")

                var isAllowed = false
                if (allow != null && rawNum.isNotEmpty()) {
                    for (i in 0 until allow.length()) {
                        val a = allow.optString(i).takeLast(9)
                        if (a.isNotEmpty() && rawNum.endsWith(a)) isAllowed = true
                    }
                }
                if (!isAllowed) {
                    if (rawNum.isEmpty() && blockUnknown) shouldBlock = true
                    else if (block != null) {
                        for (i in 0 until block.length()) {
                            val b = block.optString(i).takeLast(9)
                            if (b.isNotEmpty() && rawNum.endsWith(b)) shouldBlock = true
                        }
                    }
                }
            } catch (_: Exception) {}
        }

        val response = CallResponse.Builder()
            .setDisallowCall(shouldBlock)
            .setRejectCall(shouldBlock)
            .setSkipCallLog(false)
            .setSkipNotification(shouldBlock && !notify)
            .build()
        respondToCall(callDetails, response)
    }
}