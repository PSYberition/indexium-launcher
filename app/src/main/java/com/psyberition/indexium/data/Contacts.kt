package com.psyberition.indexium.data

import android.content.ContentResolver
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import android.provider.ContactsContract
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import androidx.core.graphics.createBitmap

/** One contact in the address book. [lookupKey] is stable across edits and syncs. */
@Immutable
data class ContactEntry(
    val id: Long,
    val lookupKey: String,
    val name: String,
    val photoThumbUri: String?,
) {
    val key: String = ItemKeys.contact(lookupKey)
    val lookupUri: Uri get() = ContactsContract.Contacts.getLookupUri(id, lookupKey)
}

@Immutable
data class ContactPhone(val number: String, val label: String)

@Immutable
data class ContactDetails(val phones: List<ContactPhone>, val emails: List<String>)

/** Reads the address book. Every function blocks, so call them off the main thread. */
class ContactsSource(private val context: Context) {
    private val resolver: ContentResolver = context.contentResolver

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, android.Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED

    /** All visible contacts with a name, sorted alphabetically. */
    fun loadAll(): List<ContactEntry> {
        if (!hasPermission()) return emptyList()
        val projection = arrayOf(
            ContactsContract.Contacts._ID,
            ContactsContract.Contacts.LOOKUP_KEY,
            ContactsContract.Contacts.DISPLAY_NAME_PRIMARY,
            ContactsContract.Contacts.PHOTO_THUMBNAIL_URI,
        )
        val out = ArrayList<ContactEntry>()
        runCatching {
            resolver.query(
                ContactsContract.Contacts.CONTENT_URI, projection,
                "${ContactsContract.Contacts.IN_VISIBLE_GROUP}=1", null, null,
            )?.use { c ->
                while (c.moveToNext()) {
                    val name = c.getString(2)?.trim().orEmpty()
                    val lookup = c.getString(1) ?: continue
                    if (name.isEmpty()) continue
                    out += ContactEntry(c.getLong(0), lookup, name, c.getString(3))
                }
            }
        }
        return out.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
    }

    /** Phone numbers and emails of one contact. */
    fun details(contact: ContactEntry): ContactDetails {
        if (!hasPermission()) return ContactDetails(emptyList(), emptyList())
        val phones = ArrayList<ContactPhone>()
        val emails = ArrayList<String>()
        runCatching {
            val phone = ContactsContract.CommonDataKinds.Phone.CONTENT_URI
            resolver.query(
                phone,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.NUMBER,
                    ContactsContract.CommonDataKinds.Phone.TYPE,
                    ContactsContract.CommonDataKinds.Phone.LABEL,
                ),
                "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID}=?", arrayOf(contact.id.toString()), null,
            )?.use { c ->
                while (c.moveToNext()) {
                    val number = c.getString(0)?.trim().orEmpty()
                    if (number.isEmpty() || phones.any { it.number.filter(Char::isDigit) == number.filter(Char::isDigit) }) continue
                    val label = ContactsContract.CommonDataKinds.Phone
                        .getTypeLabel(context.resources, c.getInt(1), c.getString(2)).toString()
                    phones += ContactPhone(number, label)
                }
            }
        }
        runCatching {
            resolver.query(
                ContactsContract.CommonDataKinds.Email.CONTENT_URI,
                arrayOf(ContactsContract.CommonDataKinds.Email.ADDRESS),
                "${ContactsContract.CommonDataKinds.Email.CONTACT_ID}=?", arrayOf(contact.id.toString()), null,
            )?.use { c ->
                while (c.moveToNext()) {
                    val address = c.getString(0)?.trim().orEmpty()
                    if (address.isNotEmpty() && address !in emails) emails += address
                }
            }
        }
        return ContactDetails(phones, emails)
    }

    /**
     * The contact's picture as a square bitmap of [sizePx] (circle cropping is left to the UI),
     * or an initial on a colour when the contact has none.
     */
    fun avatar(contact: ContactEntry, sizePx: Int, highRes: Boolean = false): Bitmap {
        val photo = photo(contact, highRes)
        if (photo != null) return circleCrop(photo, sizePx)
        return initialAvatar(contact.name, sizePx)
    }

    /** The contact's own photo, or null when it has none (the avatar then shows an initial). */
    fun photo(contact: ContactEntry, highRes: Boolean = false): Bitmap? = runCatching {
        ContactsContract.Contacts.openContactPhotoInputStream(resolver, contact.lookupUri, highRes)?.use {
            BitmapFactory.decodeStream(it)
        }
    }.getOrNull()

    private fun circleCrop(src: Bitmap, sizePx: Int): Bitmap {
        val side = minOf(src.width, src.height)
        val square = Bitmap.createBitmap(src, (src.width - side) / 2, (src.height - side) / 2, side, side)
        val scaled = Bitmap.createScaledBitmap(square, sizePx, sizePx, true)
        val out = createBitmap(sizePx, sizePx)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = android.graphics.BitmapShader(scaled, android.graphics.Shader.TileMode.CLAMP, android.graphics.Shader.TileMode.CLAMP)
        }
        Canvas(out).drawCircle(sizePx / 2f, sizePx / 2f, sizePx / 2f, paint)
        if (square !== src) square.recycle()
        if (scaled !== square) scaled.recycle()
        return out
    }

    companion object {
        /** A round avatar with the name's initial on a colour picked from the name. */
        fun initialAvatar(name: String, sizePx: Int): Bitmap {
            val out = createBitmap(sizePx, sizePx)
            val canvas = Canvas(out)
            val hue = Math.floorMod(name.lowercase().hashCode(), 360).toFloat()
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.HSVToColor(floatArrayOf(hue, 0.42f, 0.62f)) }
            canvas.drawCircle(sizePx / 2f, sizePx / 2f, sizePx / 2f, paint)
            val initial = name.trim().firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "?"
            val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = sizePx * 0.48f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val y = sizePx / 2f - (text.descent() + text.ascent()) / 2f
            canvas.drawText(initial, sizePx / 2f, y, text)
            return out
        }
    }
}
