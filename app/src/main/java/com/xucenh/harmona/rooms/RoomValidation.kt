package com.xucenh.harmona.rooms

import java.util.Locale

object RoomValidation {
    private val ReservedUsernames = setOf("admin", "administrator")

    fun validateRegistration(username: String, password: String): ValidationError? {
        validateUsername(username)?.let { return it }
        if (password.length < 8) return ValidationError.PasswordTooShort
        if (password.toByteArray(Charsets.UTF_8).size > 72) return ValidationError.PasswordTooLong
        return null
    }

    fun validateLogin(username: String, password: String): ValidationError? {
        if (username.isEmpty()) return ValidationError.UsernameEmpty
        if (password.isEmpty()) return ValidationError.PasswordEmpty
        return null
    }

    fun validateUsername(username: String): ValidationError? {
        if (username.isEmpty()) return ValidationError.UsernameEmpty
        if (username.length > 32) return ValidationError.UsernameTooLong
        if (username.any { it == '\r' || it == '\n' || it == '\t' }) {
            return ValidationError.UsernameControlChars
        }
        if (username.lowercase(Locale.ROOT) in ReservedUsernames) {
            return ValidationError.UsernameReserved
        }
        return null
    }

    fun validateRoomName(name: String): ValidationError? {
        if (name.isEmpty()) return ValidationError.RoomNameEmpty
        if (name.length > 60) return ValidationError.RoomNameTooLong
        if (name.any { it.isISOControl() }) return ValidationError.RoomNameControlChars
        return null
    }

    fun validateRoomPassword(password: String, allowEmpty: Boolean = true): ValidationError? {
        if (password.isEmpty()) return null
        if (password.isBlank()) return ValidationError.RoomPasswordOnlySpaces
        val bytes = password.toByteArray(Charsets.UTF_8).size
        if (bytes < 6) return ValidationError.RoomPasswordTooShort
        if (bytes > 72) return ValidationError.RoomPasswordTooLong
        return null
    }

    fun validateRoomId(roomId: String): ValidationError? {
        if (roomId.trim().isEmpty()) return ValidationError.RoomIdEmpty
        return null
    }
}
