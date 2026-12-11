package com.escudocall.app.data.system

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.escudocall.app.domain.PhoneNumberNormalizer

data class SystemContact(
    val contactId: Long,
    val lookupKey: String,
    val name: String,
    val phoneNumber: String,
    val normalizedNumber: String,
    val organization: String?
)

data class ContactLookupMatch(
    val contactId: Long,
    val displayName: String,
    val organization: String?
)

class ContactsReader(private val context: Context) {

    fun hasPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun lookupByPhoneNumber(rawNumber: String?): ContactLookupMatch? {
        if (!hasPermission() || PhoneNumberNormalizer.isPrivateOrEmpty(rawNumber)) return null
        val cleaned = rawNumber!!.trim()
        val uri = Uri.withAppendedPath(
            ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
            Uri.encode(cleaned)
        )
        val projection = arrayOf(
            ContactsContract.PhoneLookup.CONTACT_ID,
            ContactsContract.PhoneLookup.DISPLAY_NAME
        )
        return try {
            context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val contactId = cursor.getLong(0)
                    val displayName = cursor.getString(1) ?: cleaned
                    val org = queryOrganization(contactId)
                    ContactLookupMatch(contactId, displayName, org)
                } else {
                    null
                }
            }
        } catch (_: SecurityException) {
            null
        } catch (_: Exception) {
            null
        }
    }

    fun readAllContacts(): List<SystemContact> {
        if (!hasPermission()) return emptyList()
        val orgMap = readOrganizationsMap()
        val results = mutableListOf<SystemContact>()
        val seenKeys = mutableSetOf<String>()

        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
            ContactsContract.CommonDataKinds.Phone.LOOKUP_KEY,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )
        val sortOrder = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY} ASC"

        try {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                sortOrder
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                val lookupIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.LOOKUP_KEY)
                val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY)
                val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)

                while (cursor.moveToNext()) {
                    val contactId = if (idIdx >= 0) cursor.getLong(idIdx) else continue
                    val name = (if (nameIdx >= 0) cursor.getString(nameIdx) else null)?.trim()
                        .orEmpty().ifEmpty { "Sin nombre" }
                    val rawNumber = (if (numIdx >= 0) cursor.getString(numIdx) else null)?.trim().orEmpty()
                    val normalized = PhoneNumberNormalizer.normalize(rawNumber)
                    if (normalized.isEmpty()) continue

                    val dedupKey = "$contactId|$normalized"
                    if (seenKeys.add(dedupKey)) {
                        results.add(
                            SystemContact(
                                contactId = contactId,
                                lookupKey = (if (lookupIdx >= 0) cursor.getString(lookupIdx) else null) ?: contactId.toString(),
                                name = name,
                                phoneNumber = rawNumber,
                                normalizedNumber = normalized,
                                organization = orgMap[contactId]
                            )
                        )
                    }
                }
            }
        } catch (_: Exception) {
            // Gracefully return partial list if permission revoked mid-read
        }

        return results
    }

    /** Deletes the aggregate contact (all its raw contacts and numbers). */
    fun deleteContact(contactId: Long): Boolean {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CONTACTS) !=
            PackageManager.PERMISSION_GRANTED
        ) return false
        return try {
            context.contentResolver.delete(
                ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, contactId),
                null,
                null
            ) > 0
        } catch (_: Exception) {
            false
        }
    }

    private fun queryOrganization(contactId: Long): String? {
        return try {
            context.contentResolver.query(
                ContactsContract.Data.CONTENT_URI,
                arrayOf(ContactsContract.CommonDataKinds.Organization.COMPANY),
                "${ContactsContract.Data.CONTACT_ID} = ? AND ${ContactsContract.Data.MIMETYPE} = ?",
                arrayOf(
                    contactId.toString(),
                    ContactsContract.CommonDataKinds.Organization.CONTENT_ITEM_TYPE
                ),
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0)?.takeIf { it.isNotBlank() } else null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun readOrganizationsMap(): Map<Long, String> {
        val map = mutableMapOf<Long, String>()
        try {
            context.contentResolver.query(
                ContactsContract.Data.CONTENT_URI,
                arrayOf(
                    ContactsContract.Data.CONTACT_ID,
                    ContactsContract.CommonDataKinds.Organization.COMPANY
                ),
                "${ContactsContract.Data.MIMETYPE} = ?",
                arrayOf(ContactsContract.CommonDataKinds.Organization.CONTENT_ITEM_TYPE),
                null
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(0)
                    val company = cursor.getString(1)?.trim()
                    if (!company.isNullOrEmpty() && !map.containsKey(id)) {
                        map[id] = company
                    }
                }
            }
        } catch (_: Exception) {
            // Ignore organization lookup failure
        }
        return map
    }
}
