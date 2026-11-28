package com.cepatolyesi.app

import android.app.Activity
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Intent
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.provider.ContactsContract
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.cepatolyesi.app.ui.normalizePhone
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Rehberden kişi seçince ad ve numara forma yazılır */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h852dp-xxhdpi")
class ContactTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    /** Rehber yerine geçen sahte sağlayıcı: seçilen numara satırını döner */
    class FakeContacts : ContentProvider() {
        override fun onCreate() = true
        override fun query(uri: Uri, p: Array<out String>?, s: String?, a: Array<out String>?, o: String?): Cursor =
            MatrixCursor(arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER)).apply {
                addRow(arrayOf(if (uri.lastPathSegment == "2") "Mehmet Kaya" else "Ayşe Yılmaz", if (uri.lastPathSegment == "2") "0 (555) 111-22-33" else "+90 532 123 45 67"))
            }
        override fun getType(uri: Uri) = null
        override fun insert(uri: Uri, v: ContentValues?) = null
        override fun delete(uri: Uri, s: String?, a: Array<out String>?) = 0
        override fun update(uri: Uri, v: ContentValues?, s: String?, a: Array<out String>?) = 0
    }

    @Test fun normalize() {
        assertEquals("0532 123 45 67", normalizePhone("+90 532 123 45 67"))
        assertEquals("0532 123 45 67", normalizePhone("0090 532 123 4567"))
        assertEquals("0532 123 45 67", normalizePhone("05321234567"))
        assertEquals("0532 123 45 67", normalizePhone("532-123-4567"))
        assertEquals("0212 555 44 33", normalizePhone("(0212) 555 44 33"))
        assertEquals("+49 151 2345678", normalizePhone("+49 151 2345678"))
    }

    private fun pick(id: Int) {
        val sa = shadowOf(rule.activity)
        val started = sa.nextStartedActivityForResult
        assertEquals(Intent.ACTION_PICK, started.intent.action)
        assertEquals(ContactsContract.CommonDataKinds.Phone.CONTENT_TYPE, started.intent.type)
        rule.runOnUiThread { sa.receiveResult(started.intent, Activity.RESULT_OK, Intent().setData(Uri.parse("content://test.rehber/data/$id"))) }
        rule.waitForIdle()
    }

    @Test fun pickIntoForms() {
        Robolectric.setupContentProvider(FakeContacts::class.java, "test.rehber")
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[AppViewModel::class.java]
        rule.runOnUiThread { vm.updateNav(NavMode.DRAWER); vm.updateMode(ShopMode.BOTH); vm.store.fromJson("{}") }
        // Tamir formu: müşteri
        rule.onNodeWithContentDescription("Yeni kayıt ekle").performClick()
        rule.onNodeWithContentDescription("Rehberden seç").performClick()
        pick(1)
        rule.onNode(hasText("Ayşe Yılmaz") and hasSetTextAction()).assertExists()
        rule.onNode(hasText("0532 123 45 67") and hasSetTextAction()).assertExists()
        rule.onNodeWithContentDescription("Kapat").performClick(); rule.waitForIdle()
        // Alım-satım formu: satan kişi
        rule.onNodeWithContentDescription("Seçenekler").performClick(); rule.onNodeWithText("Alım-Satım").performClick()
        rule.onNodeWithContentDescription("Telefon al").performClick()
        rule.onAllNodesWithContentDescription("Rehberden seç")[0].performScrollTo().performClick()
        pick(2)
        rule.onNode(hasText("Mehmet Kaya") and hasSetTextAction()).assertExists()
        rule.onNode(hasText("0555 111 22 33") and hasSetTextAction()).assertExists()
        rule.runOnUiThread { vm.store.fromJson("{}"); vm.store.save() }
    }
}
