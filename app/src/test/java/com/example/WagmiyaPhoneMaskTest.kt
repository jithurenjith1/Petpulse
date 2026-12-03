package com.example

import com.petpulse.app.ui.components.maskPhone
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The first real unit test in the project.
 *
 * It covers maskPhone, which is pure Kotlin and decides what a customer sees of a
 * partner's number. That rule is worth pinning down: a regression here leaks a phone
 * number to the public, which is exactly the class of bug this project has already
 * had once.
 *
 * Kept deliberately small. Money paths (cart total, discount, commission) are not
 * tested yet because that arithmetic lives inside PetViewModel and cannot be reached
 * without an Android runtime - extracting it into pure functions is the next step.
 */
class WagmiyaPhoneMaskTest {

    @Test
    fun masksASpacedIndianNumber() {
        assertEquals("+91 98XXX XX210", maskPhone("+91 98765 43210"))
    }

    @Test
    fun masksABareTenDigitNumber() {
        assertEquals("+91 98XXX XX210", maskPhone("9876543210"))
    }

    @Test
    fun keepsOnlyTheFirstTwoAndLastThreeDigits() {
        val masked = maskPhone("9876543210")
        assertEquals(true, masked.startsWith("+91 98"))
        assertEquals(true, masked.endsWith("210"))
        assertEquals(false, masked.contains("7654"))
    }

    @Test
    fun hidesEverythingWhenTheNumberIsTooShort() {
        assertEquals("\u2022\u2022\u2022\u2022\u2022\u2022\u2022\u2022\u2022\u2022", maskPhone("12345"))
    }

    @Test
    fun handlesACountryCodeWithNoSpaces() {
        assertEquals("+91 98XXX XX210", maskPhone("+919876543210"))
    }
}
