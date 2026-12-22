package com.androsaver

import android.widget.EditText
import android.view.View
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OneDriveFolderSettingTest {
    @Test
    fun remoteCanFocusFolderPath() {
        ActivityScenario.launch(OneDriveSetupActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val clientId = activity.findViewById<View>(R.id.clientIdEdit)
                val folder = activity.findViewById<View>(R.id.folderEdit)
                val recursive = activity.findViewById<View>(R.id.recursiveSwitch)
                assertSame(folder, clientId.focusSearch(View.FOCUS_DOWN))
                assertSame(folder, recursive.focusSearch(View.FOCUS_UP))
            }
        }
    }

    @Test
    fun savesFolderOnFocusLossAndWhenLeaving() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val prefs = Prefs.get(context)
        val hadValue = prefs.contains(Prefs.ONEDRIVE_FOLDER)
        val original = prefs.getString(Prefs.ONEDRIVE_FOLDER, "")
        try {
            ActivityScenario.launch(OneDriveSetupActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    val folder = activity.findViewById<EditText>(R.id.folderEdit)
                    folder.requestFocus()
                    folder.setText(" Photos ")
                    folder.clearFocus()
                    assertEquals("Photos", prefs.getString(Prefs.ONEDRIVE_FOLDER, ""))
                    folder.requestFocus()
                    folder.setText("Other")
                }
                scenario.moveToState(Lifecycle.State.CREATED)
                assertEquals("Other", prefs.getString(Prefs.ONEDRIVE_FOLDER, ""))
            }
        } finally {
            val editor = prefs.edit()
            if (hadValue) editor.putString(Prefs.ONEDRIVE_FOLDER, original)
            else editor.remove(Prefs.ONEDRIVE_FOLDER)
            editor.commit()
        }
    }
}
