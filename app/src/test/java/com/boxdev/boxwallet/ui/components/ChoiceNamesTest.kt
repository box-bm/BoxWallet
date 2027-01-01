package com.boxdev.boxwallet.ui.components

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.boxdev.boxwallet.domain.model.AccountColor
import com.boxdev.boxwallet.util.accountIconOptions
import com.boxdev.boxwallet.util.categoryIconOptions
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ChoiceNamesTest {

    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private val icons = listOf(categoryIconOptions, accountIconOptions)

    @Test
    fun `every icon in a picker has a name`() {
        assertEquals(emptyList<String>(), icons.flatten().map { it.first }.filter { it !in iconNames })
    }

    @Test
    @Config(qualifiers = "es")
    fun `no two choices of a picker sound the same in Spanish`() = assertDistinct()

    @Test
    fun `no two choices of a picker sound the same in English`() = assertDistinct()

    private fun assertDistinct() {
        val pickers = icons.map { options -> options.map { context.getString(iconName(it.first)) } } +
            listOf(AccountColor.entries.map { context.getString(it.nameRes) })
        pickers.forEach { names -> assertEquals(names.distinct(), names) }
    }
}
