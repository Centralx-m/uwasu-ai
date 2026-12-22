package com.uwasu.agent.phone

import android.content.Context
import android.provider.ContactsContract

data class UwasuContact(val name: String, val phoneNumbers: List<String>)

/**
 * Read-only contact lookup. Requires READ_CONTACTS runtime permission.
 * Keep results in memory only; do not upload contact data.
 */
class UwasuContactsManager(private val context: Context) {
    fun search(query: String, limit: Int = 20): List<UwasuContact> {
        if (!UwasuPermissionChecker.hasContacts(context)) return emptyList()
        val needle = query.trim()
        if (needle.isEmpty()) return emptyList()

        val results = mutableListOf<UwasuContact>()
        val uri = ContactsContract.CommonDataKinds.Phone.CONTENT_URI
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )
        val selection = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?"
        val args = arrayOf("%$needle%")

        try {
            context.contentResolver.query(uri, projection, selection, args,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC")?.use { cursor ->
                val nameCol = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numberCol = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val grouped = linkedMapOf<String, MutableList<String>>()
                while (cursor.moveToNext() && grouped.size < limit) {
                    val name = if (nameCol >= 0) cursor.getString(nameCol).orEmpty() else ""
                    val number = if (numberCol >= 0) cursor.getString(numberCol).orEmpty() else ""
                    if (name.isNotBlank() && number.isNotBlank()) {
                        grouped.getOrPut(name) { mutableListOf() }.add(number)
                    }
                }
                grouped.forEach { (name, numbers) -> results.add(UwasuContact(name, numbers.distinct())) }
            }
        } catch (_: SecurityException) {
            return emptyList()
        } catch (_: Exception) {
            return emptyList()
        }
        return results
    }
}
