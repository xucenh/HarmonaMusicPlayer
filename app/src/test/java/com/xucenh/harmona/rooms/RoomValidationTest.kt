package com.xucenh.harmona.rooms

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RoomValidationTest {
    @Test
    fun usernameRulesMatchContract() {
        assertEquals(ValidationError.UsernameEmpty, RoomValidation.validateUsername(""))
        assertEquals(ValidationError.UsernameTooLong, RoomValidation.validateUsername("a".repeat(33)))
        assertEquals(
            ValidationError.UsernameControlChars,
            RoomValidation.validateUsername("a\nb"),
        )
        assertEquals(
            ValidationError.UsernameControlChars,
            RoomValidation.validateUsername("a\tb"),
        )
        assertEquals(
            ValidationError.UsernameReserved,
            RoomValidation.validateUsername("Admin"),
        )
        assertEquals(
            ValidationError.UsernameReserved,
            RoomValidation.validateUsername("ADMINISTRATOR"),
        )
        assertNull(RoomValidation.validateUsername("alice"))
        assertNull(RoomValidation.validateUsername("a".repeat(32)))
    }

    @Test
    fun registrationRequiresEightCharsAndMaxSeventyTwoBytes() {
        assertNull(RoomValidation.validateRegistration("alice", "12345678"))
        assertEquals(
            ValidationError.PasswordTooShort,
            RoomValidation.validateRegistration("alice", "1234567"),
        )
        // 36 * 2 bytes = 72 bytes, still valid.
        assertNull(RoomValidation.validateRegistration("alice", "é".repeat(36)))
        // 37 * 2 bytes = 74 bytes, too long even though char count is small.
        assertEquals(
            ValidationError.PasswordTooLong,
            RoomValidation.validateRegistration("alice", "é".repeat(37)),
        )
    }

    @Test
    fun loginRequiresBothFieldsButNotRegistrationStrength() {
        assertEquals(ValidationError.UsernameEmpty, RoomValidation.validateLogin("", "x"))
        assertEquals(ValidationError.PasswordEmpty, RoomValidation.validateLogin("alice", ""))
        assertNull(RoomValidation.validateLogin("alice", "x"))
    }

    @Test
    fun roomNameRulesMatchContract() {
        assertEquals(ValidationError.RoomNameEmpty, RoomValidation.validateRoomName(""))
        assertEquals(ValidationError.RoomNameTooLong, RoomValidation.validateRoomName("a".repeat(61)))
        assertEquals(
            ValidationError.RoomNameControlChars,
            RoomValidation.validateRoomName("chill\nroom"),
        )
        assertNull(RoomValidation.validateRoomName("Chill room"))
        assertNull(RoomValidation.validateRoomName("a".repeat(60)))
    }

    @Test
    fun roomPasswordRulesMatchContract() {
        assertNull(RoomValidation.validateRoomPassword(""))
        assertEquals(
            ValidationError.RoomPasswordOnlySpaces,
            RoomValidation.validateRoomPassword("      "),
        )
        assertEquals(
            ValidationError.RoomPasswordTooShort,
            RoomValidation.validateRoomPassword("12345"),
        )
        assertNull(RoomValidation.validateRoomPassword("123456"))
        assertNull(RoomValidation.validateRoomPassword("é".repeat(36)))
        assertEquals(
            ValidationError.RoomPasswordTooLong,
            RoomValidation.validateRoomPassword("é".repeat(37)),
        )
    }

    @Test
    fun roomIdRequiresContent() {
        assertEquals(ValidationError.RoomIdEmpty, RoomValidation.validateRoomId("   "))
        assertNull(RoomValidation.validateRoomId("ABC123"))
    }
}
