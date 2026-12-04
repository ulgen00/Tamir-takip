@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)
package com.cepatolyesi.app.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import com.cepatolyesi.app.IosUi
import platform.Contacts.CNContact
import platform.Contacts.CNContactFormatter
import platform.Contacts.CNContactFormatterStyle
import platform.Contacts.CNContactPhoneNumbersKey
import platform.Contacts.CNContactProperty
import platform.Contacts.CNLabeledValue
import platform.Contacts.CNPhoneNumber
import platform.ContactsUI.CNContactPickerDelegateProtocol
import platform.ContactsUI.CNContactPickerViewController
import platform.Foundation.NSPredicate
import platform.darwin.NSObject

/** Telefon numarasını forma uygun yapar: +90 532…, 0090…, 532… → 0532 123 45 67; yabancı numara olduğu gibi kalır */
fun normalizePhone(raw: String): String {
    val d = raw.filter(Char::isDigit)
    val local = when {
        d.startsWith("0090") && d.length == 14 -> d.drop(4)
        d.startsWith("90") && d.length == 12 -> d.drop(2)
        d.startsWith("0") && d.length == 11 -> d.drop(1)
        d.length == 10 && !raw.trim().startsWith("+") -> d
        else -> null
    }
    return if (local != null) com.cepatolyesi.app.fmtPhone("0$local") else raw.trim()
}

// Rehber penceresi açıkken temsilci silinmesin
private var keepPicker: NSObject? = null

private fun contactName(c: CNContact) = (CNContactFormatter.stringFromContact(c, CNContactFormatterStyle.CNContactFormatterStyleFullName)
    ?: listOf(c.givenName, c.familyName).filter { it.isNotBlank() }.joinToString(" ")).trim()

/**
 * İsim kutusunun sağındaki "Rehberden seç" düğmesi: iPhone'un kendi rehber penceresi açılır (rehber izni gerekmez).
 * Kişinin tek numarası varsa o, birden çok varsa dokunulan numara alınır.
 */
@Composable
fun ContactPickButton(onPicked: (name: String, phone: String) -> Unit) {
    val cb by rememberUpdatedState(onPicked)
    IconButton(onClick = {
        val top = IosUi.top() ?: return@IconButton
        val picker = CNContactPickerViewController()
        picker.displayedPropertyKeys = listOf(CNContactPhoneNumbersKey)
        picker.predicateForEnablingContact = NSPredicate.predicateWithFormat("phoneNumbers.@count > 0")
        // Tek numaralı kişide numara sorulmadan seçilir, çok numaralıda numara listesi açılır
        picker.predicateForSelectionOfContact = NSPredicate.predicateWithFormat("phoneNumbers.@count == 1")
        val d = object : NSObject(), CNContactPickerDelegateProtocol {
            override fun contactPicker(picker: CNContactPickerViewController, didSelectContact: CNContact) {
                keepPicker = null
                val num = (didSelectContact.phoneNumbers.firstOrNull() as? CNLabeledValue)?.value as? CNPhoneNumber
                cb(contactName(didSelectContact), normalizePhone(num?.stringValue ?: ""))
            }
            override fun contactPicker(picker: CNContactPickerViewController, didSelectContactProperty: CNContactProperty) {
                keepPicker = null
                val num = didSelectContactProperty.value as? CNPhoneNumber
                cb(contactName(didSelectContactProperty.contact), normalizePhone(num?.stringValue ?: ""))
            }
            override fun contactPickerDidCancel(picker: CNContactPickerViewController) { keepPicker = null }
        }
        keepPicker = d
        picker.delegate = d
        top.presentViewController(picker, animated = true, completion = null)
    }) { Icon(Icons.Filled.Contacts, "Rehberden seç") }
}
