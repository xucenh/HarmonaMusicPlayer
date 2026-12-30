package com.xucenh.harmona.ui.rooms

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.xucenh.harmona.R
import com.xucenh.harmona.rooms.ApiError
import com.xucenh.harmona.rooms.RoomSummary
import com.xucenh.harmona.rooms.ValidationError

enum class AuthDialogMode {
    SignIn,
    CreateAccount,
}

@Composable
internal fun apiErrorText(error: ApiError?): String? {
    if (error == null) return null
    val validation = error.validation
    if (validation != null) return validationErrorText(validation)
    return when {
        error.isNetworkError -> stringResource(R.string.rooms_error_network)
        error.status == 429 -> {
            val retryAfter = error.retryAfterSeconds
            if (retryAfter != null) {
                stringResource(R.string.rooms_error_rate_limited, retryAfter)
            } else {
                stringResource(R.string.rooms_error_rate_limited_short)
            }
        }
        error.status == 401 -> stringResource(R.string.rooms_error_session_expired)
        !error.message.isNullOrBlank() -> error.message
        error.status == 404 -> stringResource(R.string.rooms_error_room_not_found)
        else -> stringResource(R.string.rooms_error_generic)
    }
}

@Composable
internal fun validationErrorText(error: ValidationError): String = stringResource(
    when (error) {
        ValidationError.UsernameEmpty -> R.string.rooms_error_username_empty
        ValidationError.UsernameTooLong -> R.string.rooms_error_username_too_long
        ValidationError.UsernameControlChars -> R.string.rooms_error_username_control
        ValidationError.UsernameReserved -> R.string.rooms_error_username_reserved
        ValidationError.PasswordEmpty -> R.string.rooms_error_password_empty
        ValidationError.PasswordTooShort -> R.string.rooms_error_password_short
        ValidationError.PasswordTooLong -> R.string.rooms_error_password_long
        ValidationError.RoomNameEmpty -> R.string.rooms_error_room_name_empty
        ValidationError.RoomNameTooLong -> R.string.rooms_error_room_name_long
        ValidationError.RoomNameControlChars -> R.string.rooms_error_room_name_control
        ValidationError.RoomPasswordOnlySpaces -> R.string.rooms_error_room_password_spaces
        ValidationError.RoomPasswordTooShort -> R.string.rooms_error_room_password_short
        ValidationError.RoomPasswordTooLong -> R.string.rooms_error_room_password_long
        ValidationError.RoomIdEmpty -> R.string.rooms_error_room_id_empty
    },
)

@Composable
internal fun RoomsDialog(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .imePadding(),
            shape = MaterialTheme.shapes.extraLargeIncreased,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier
                    .padding(24.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                )
                Spacer(Modifier.height(16.dp))
                content()
            }
        }
    }
}

@Composable
internal fun RoomsDialogTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isPassword: Boolean = false,
    keyboardType: KeyboardType = if (isPassword) KeyboardType.Password else KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Done,
    onImeAction: () -> Unit = {},
    focusRequester: FocusRequester? = null,
) {
    TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .fillMaxWidth()
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier),
        enabled = enabled,
        singleLine = true,
        shape = MaterialTheme.shapes.extraLarge,
        placeholder = {
            Text(
                text = placeholder,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        },
        visualTransformation = if (isPassword) {
            PasswordVisualTransformation()
        } else {
            VisualTransformation.None
        },
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboardType,
            imeAction = imeAction,
        ),
        keyboardActions = KeyboardActions(
            onDone = { onImeAction() },
            onNext = { onImeAction() },
            onGo = { onImeAction() },
            onSearch = { onImeAction() },
        ),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent,
        ),
    )
}

@Composable
internal fun RoomsDialogErrorMessage(error: ApiError?, mismatch: Boolean = false) {
    val message = apiErrorText(error)
    val mismatchText = if (mismatch) stringResource(R.string.rooms_error_password_mismatch) else null
    val visible = message != null || mismatchText != null
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()) +
            expandVertically(animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec()),
        exit = fadeOut(MaterialTheme.motionScheme.defaultEffectsSpec()) +
            shrinkVertically(animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec()),
    ) {
        Column {
            Spacer(Modifier.height(10.dp))
            Text(
                text = message ?: mismatchText.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun RoomsDialogButtons(
    cancelLabel: String,
    confirmLabel: String,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
    confirmEnabled: Boolean = true,
    busy: Boolean = false,
    destructive: Boolean = false,
) {
    Spacer(Modifier.height(20.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        FilledTonalButton(
            onClick = onCancel,
            enabled = !busy,
            modifier = Modifier.weight(1f),
        ) {
            Text(
                text = cancelLabel,
                style = MaterialTheme.typography.labelLargeEmphasized,
            )
        }
        Button(
            onClick = onConfirm,
            enabled = confirmEnabled && !busy,
            colors = if (destructive) {
                ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                )
            } else {
                ButtonDefaults.buttonColors()
            },
            modifier = Modifier.weight(1f),
        ) {
            if (busy) {
                LoadingIndicator(modifier = Modifier.size(20.dp))
            } else {
                Text(
                    text = confirmLabel,
                    style = MaterialTheme.typography.labelLargeEmphasized,
                )
            }
        }
    }
}

@Composable
internal fun AuthDialog(
    mode: AuthDialogMode,
    busy: Boolean,
    error: ApiError?,
    onDismiss: () -> Unit,
    onSubmit: (username: String, password: String) -> Unit,
) {
    var username by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }
    var mismatch by remember { mutableStateOf(false) }
    val usernameFocus = remember { FocusRequester() }
    val passwordFocus = remember { FocusRequester() }
    val submit = {
        if (!busy) {
            if (mode == AuthDialogMode.CreateAccount && password != confirmPassword) {
                mismatch = true
            } else {
                mismatch = false
                onSubmit(username, password)
            }
        }
    }
    LaunchedEffect(Unit) { usernameFocus.requestFocus() }
    RoomsDialog(
        title = stringResource(
            if (mode == AuthDialogMode.SignIn) {
                R.string.rooms_auth_sign_in_title
            } else {
                R.string.rooms_auth_create_title
            },
        ),
        onDismiss = onDismiss,
    ) {
        RoomsDialogTextField(
            value = username,
            onValueChange = { username = it; mismatch = false },
            placeholder = stringResource(R.string.rooms_auth_username_label),
            enabled = !busy,
            imeAction = ImeAction.Next,
            onImeAction = { passwordFocus.requestFocus() },
            focusRequester = usernameFocus,
        )
        Spacer(Modifier.height(12.dp))
        RoomsDialogTextField(
            value = password,
            onValueChange = { password = it; mismatch = false },
            placeholder = stringResource(R.string.rooms_auth_password_label),
            enabled = !busy,
            isPassword = true,
            imeAction = if (mode == AuthDialogMode.CreateAccount) {
                ImeAction.Next
            } else {
                ImeAction.Done
            },
            onImeAction = submit,
            focusRequester = passwordFocus,
        )
        if (mode == AuthDialogMode.CreateAccount) {
            Spacer(Modifier.height(12.dp))
            RoomsDialogTextField(
                value = confirmPassword,
                onValueChange = { confirmPassword = it; mismatch = false },
                placeholder = stringResource(R.string.rooms_auth_confirm_password_label),
                enabled = !busy,
                isPassword = true,
                imeAction = ImeAction.Done,
                onImeAction = submit,
            )
        }
        RoomsDialogErrorMessage(error = error, mismatch = mismatch)
        RoomsDialogButtons(
            cancelLabel = stringResource(R.string.action_cancel),
            confirmLabel = stringResource(
                if (mode == AuthDialogMode.SignIn) {
                    R.string.rooms_auth_submit_sign_in
                } else {
                    R.string.rooms_auth_submit_create
                },
            ),
            onCancel = onDismiss,
            onConfirm = submit,
            busy = busy,
        )
    }
}

@Composable
internal fun CreateRoomDialog(
    busy: Boolean,
    error: ApiError?,
    onDismiss: () -> Unit,
    onConfirm: (name: String, password: String) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }
    var mismatch by remember { mutableStateOf(false) }
    val nameFocus = remember { FocusRequester() }
    val submit = {
        if (!busy) {
            if (password != confirmPassword) {
                mismatch = true
            } else {
                mismatch = false
                onConfirm(name, password)
            }
        }
    }
    LaunchedEffect(Unit) { nameFocus.requestFocus() }
    RoomsDialog(
        title = stringResource(R.string.rooms_create_dialog_title),
        onDismiss = onDismiss,
    ) {
        RoomsDialogTextField(
            value = name,
            onValueChange = { name = it; mismatch = false },
            placeholder = stringResource(R.string.rooms_room_name_label),
            enabled = !busy,
            imeAction = ImeAction.Next,
            onImeAction = {},
            focusRequester = nameFocus,
        )
        Spacer(Modifier.height(12.dp))
        RoomsDialogTextField(
            value = password,
            onValueChange = { password = it; mismatch = false },
            placeholder = stringResource(R.string.rooms_room_password_label),
            enabled = !busy,
            isPassword = true,
            imeAction = ImeAction.Next,
        )
        Spacer(Modifier.height(12.dp))
        RoomsDialogTextField(
            value = confirmPassword,
            onValueChange = { confirmPassword = it; mismatch = false },
            placeholder = stringResource(R.string.rooms_room_password_confirm_label),
            enabled = !busy,
            isPassword = true,
            imeAction = ImeAction.Done,
            onImeAction = submit,
        )
        RoomsDialogErrorMessage(error = error, mismatch = mismatch)
        RoomsDialogButtons(
            cancelLabel = stringResource(R.string.action_cancel),
            confirmLabel = stringResource(R.string.action_create),
            onCancel = onDismiss,
            onConfirm = submit,
            busy = busy,
        )
    }
}

@Composable
internal fun JoinRoomDialog(
    busy: Boolean,
    error: ApiError?,
    onDismiss: () -> Unit,
    onContinue: (roomId: String) -> Unit,
) {
    var roomId by rememberSaveable { mutableStateOf("") }
    val roomIdFocus = remember { FocusRequester() }
    val submit = { if (!busy) onContinue(roomId) }
    LaunchedEffect(Unit) { roomIdFocus.requestFocus() }
    RoomsDialog(
        title = stringResource(R.string.rooms_join_dialog_title),
        onDismiss = onDismiss,
    ) {
        RoomsDialogTextField(
            value = roomId,
            onValueChange = { roomId = it.uppercase() },
            placeholder = stringResource(R.string.rooms_join_id_label),
            enabled = !busy,
            imeAction = ImeAction.Done,
            onImeAction = submit,
            focusRequester = roomIdFocus,
        )
        RoomsDialogErrorMessage(error = error)
        RoomsDialogButtons(
            cancelLabel = stringResource(R.string.action_cancel),
            confirmLabel = stringResource(R.string.rooms_join_continue),
            onCancel = onDismiss,
            onConfirm = submit,
            busy = busy,
        )
    }
}

@Composable
internal fun UnlockRoomDialog(
    room: RoomSummary,
    busy: Boolean,
    error: ApiError?,
    onDismiss: () -> Unit,
    onUnlock: (password: String) -> Unit,
) {
    var password by rememberSaveable { mutableStateOf("") }
    val passwordFocus = remember { FocusRequester() }
    val submit = { if (!busy) onUnlock(password) }
    LaunchedEffect(Unit) { passwordFocus.requestFocus() }
    RoomsDialog(
        title = stringResource(R.string.rooms_join_locked_title),
        onDismiss = onDismiss,
    ) {
        Text(
            text = stringResource(R.string.rooms_join_locked_body, room.name),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))
        RoomsDialogTextField(
            value = password,
            onValueChange = { password = it },
            placeholder = stringResource(R.string.rooms_room_password_label),
            enabled = !busy,
            isPassword = true,
            imeAction = ImeAction.Done,
            onImeAction = submit,
            focusRequester = passwordFocus,
        )
        RoomsDialogErrorMessage(error = error)
        RoomsDialogButtons(
            cancelLabel = stringResource(R.string.action_cancel),
            confirmLabel = stringResource(R.string.rooms_join_unlock),
            onCancel = onDismiss,
            onConfirm = submit,
            busy = busy,
        )
    }
}

@Composable
internal fun RenameRoomDialog(
    initialName: String,
    busy: Boolean,
    error: ApiError?,
    onDismiss: () -> Unit,
    onRename: (name: String) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(initialName) }
    val nameFocus = remember { FocusRequester() }
    val submit = { if (!busy) onRename(name) }
    LaunchedEffect(Unit) { nameFocus.requestFocus() }
    RoomsDialog(
        title = stringResource(R.string.rooms_rename_dialog_title),
        onDismiss = onDismiss,
    ) {
        RoomsDialogTextField(
            value = name,
            onValueChange = { name = it },
            placeholder = stringResource(R.string.rooms_room_name_label),
            enabled = !busy,
            imeAction = ImeAction.Done,
            onImeAction = submit,
            focusRequester = nameFocus,
        )
        RoomsDialogErrorMessage(error = error)
        RoomsDialogButtons(
            cancelLabel = stringResource(R.string.action_cancel),
            confirmLabel = stringResource(R.string.rooms_rename_action),
            onCancel = onDismiss,
            onConfirm = submit,
            busy = busy,
        )
    }
}

@Composable
internal fun RoomPasswordDialog(
    roomName: String,
    busy: Boolean,
    error: ApiError?,
    onDismiss: () -> Unit,
    onSave: (password: String) -> Unit,
) {
    var password by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }
    var mismatch by remember { mutableStateOf(false) }
    val passwordFocus = remember { FocusRequester() }
    val submit = {
        if (!busy) {
            if (password != confirmPassword) {
                mismatch = true
            } else {
                mismatch = false
                onSave(password)
            }
        }
    }
    LaunchedEffect(Unit) { passwordFocus.requestFocus() }
    RoomsDialog(
        title = stringResource(R.string.rooms_password_dialog_title),
        onDismiss = onDismiss,
    ) {
        Text(
            text = stringResource(R.string.rooms_password_dialog_body, roomName),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))
        RoomsDialogTextField(
            value = password,
            onValueChange = { password = it; mismatch = false },
            placeholder = stringResource(R.string.rooms_room_password_label),
            enabled = !busy,
            isPassword = true,
            imeAction = ImeAction.Next,
            focusRequester = passwordFocus,
        )
        Spacer(Modifier.height(12.dp))
        RoomsDialogTextField(
            value = confirmPassword,
            onValueChange = { confirmPassword = it; mismatch = false },
            placeholder = stringResource(R.string.rooms_room_password_confirm_label),
            enabled = !busy,
            isPassword = true,
            imeAction = ImeAction.Done,
            onImeAction = submit,
        )
        Text(
            text = stringResource(R.string.rooms_room_password_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 8.dp, top = 8.dp),
        )
        RoomsDialogErrorMessage(error = error, mismatch = mismatch)
        RoomsDialogButtons(
            cancelLabel = stringResource(R.string.action_cancel),
            confirmLabel = stringResource(R.string.rooms_password_dialog_action),
            onCancel = onDismiss,
            onConfirm = submit,
            busy = busy,
        )
    }
}

@Composable
internal fun DeleteRoomDialog(
    roomName: String,
    busy: Boolean,
    error: ApiError?,
    onDismiss: () -> Unit,
    onDelete: () -> Unit,
) {
    RoomsDialog(
        title = stringResource(R.string.rooms_delete_dialog_title),
        onDismiss = onDismiss,
    ) {
        Text(
            text = stringResource(R.string.rooms_delete_dialog_message, roomName),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        RoomsDialogErrorMessage(error = error)
        RoomsDialogButtons(
            cancelLabel = stringResource(R.string.action_cancel),
            confirmLabel = stringResource(R.string.action_delete),
            onCancel = onDismiss,
            onConfirm = { if (!busy) onDelete() },
            busy = busy,
            destructive = true,
        )
    }
}
