package com.example.callshield

import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.provider.CallLog
import android.provider.ContactsContract
import android.telecom.Call
import android.telecom.CallScreeningService

class CallBlockerService : CallScreeningService() {

    override fun onScreenCall(callDetails: Call.Details) {
        val number = callDetails.handle?.schemeSpecificPart ?: ""
        val p = getSharedPreferences("cfg", Context.MODE_PRIVATE)
        val blockingOn = p.getBoolean("blocking_on", false)

        if (!blockingOn || isKnownContact(number)) {
            // Blocking is OFF, or it's a known contact: allow normally
            respondToCall(callDetails, CallResponse.Builder().build())
            return
        }

        // Blocking is ON and number is unknown: reject the call
        val response = CallResponse.Builder()
            .setDisallowCall(true)
            .setRejectCall(true)
            .setSkipNotification(true)
            .setSkipCallLog(false)
            .build()
        respondToCall(callDetails, response)

        android.os.Handler(mainLooper).postDelayed({
            deleteCallLogEntry(number)
        }, 1500)
    }

    private fun isKnownContact(number: String): Boolean {
        if (number.isEmpty()) return false
        val uri = Uri.withAppendedPath(
            ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number))
        val cursor: Cursor? = contentResolver.query(
            uri, arrayOf(ContactsContract.PhoneLookup._ID), null, null, null)
        val found = cursor?.use { it.moveToFirst() } ?: false
        return found
    }

    private fun deleteCallLogEntry(number: String) {
        try {
            val selection = "${CallLog.Calls.NUMBER} = ?"
            contentResolver.delete(CallLog.Calls.CONTENT_URI, selection, arrayOf(number))
        } catch (e: SecurityException) {
        }
    }
}
