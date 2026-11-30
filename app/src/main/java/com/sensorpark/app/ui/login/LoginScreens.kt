package com.sensorpark.app.ui.login

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.graphics.Color
import com.sensorpark.core.ui.theme.SignalYellow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.LocalParking
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sensorpark.app.R
import com.sensorpark.app.ui.profile.CategorySelector
import com.sensorpark.core.ui.components.PrimaryButton
import com.sensorpark.domain.model.AuthErrorReason
import com.sensorpark.domain.model.Category
import com.sensorpark.domain.model.Role
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight

@Composable
fun LoginScreen(onSignUp: () -> Unit, vm: AuthViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }

    AuthForm(
        isSignUp = false,
        state = state,
        actions = {
            PrimaryButton(
                text = stringResource(R.string.sign_in_button),
                onClick = { vm.signIn(email, password) },
                enabled = email.isNotBlank() && password.isNotEmpty(),
                loading = state.loading,
            )
            TextButton(onClick = onSignUp, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(
                    text = stringResource(R.string.sign_in_create_account),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        },
    ) {
        EmailField(email) { email = it }
        PasswordField(password, isError = state.error != null) { password = it }
    }
}

@Composable
fun SignUpScreen(onBack: () -> Unit, vm: AuthViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    var name by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var role by rememberSaveable { mutableStateOf(Role.DRIVER) }
    var category by rememberSaveable { mutableStateOf(Category.STANDARD) }

    AuthForm(
        isSignUp = true,
        state = state,
        actions = {
            PrimaryButton(
                text = stringResource(R.string.sign_up_button),
                onClick = {
                    vm.signUp(name, email, password, role, if (role == Role.DRIVER) category else Category.STANDARD)
                },
                enabled = name.isNotBlank() && email.isNotBlank() && password.isNotEmpty(),
                loading = state.loading,
            )
            TextButton(onClick = onBack) {
                Text(
                    text = stringResource(R.string.sign_up_have_account),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        },
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text(stringResource(R.string.field_name)) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        EmailField(email) { email = it }
        PasswordField(
            value = password,
            isError = state.error == AuthErrorReason.WEAK_PASSWORD,
            // Al registrarse se dice la regla antes del error, y el error queda debajo del campo.
            supporting = stringResource(
                if (state.error == AuthErrorReason.WEAK_PASSWORD) R.string.auth_error_weak_password else R.string.password_hint,
            ),
        ) { password = it }
        RoleSelector(role) { role = it }
        // La prioridad es para quien estaciona: un administrador de estacionamiento no la usa.
        if (role == Role.DRIVER) {
            CategorySelector(selected = category, onSelect = { category = it }, enabled = !state.loading)
        }
    }
}

@Composable
private fun AuthForm(
    isSignUp: Boolean,
    state: AuthUiState,
    actions: (@Composable ColumnScope.() -> Unit)? = null,
    fields: @Composable () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
      Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(
                14.dp,
                if (actions != null) Alignment.Top else Alignment.CenterVertically,
            ),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // El cartel de estacionamiento: P blanca sobre azul, con la línea amarilla abajo.
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .background(SignalYellow, RoundedCornerShape(18.dp))
                    .padding(bottom = 5.dp)
                    .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(18.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "P",
                    style = MaterialTheme.typography.displaySmall,
                    color = Color.White,
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Sensor",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Park",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            Text(
                text = if (isSignUp) stringResource(R.string.sign_up_title) else stringResource(R.string.app_tagline),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(8.dp))

            fields()

            // En el registro, la contraseña corta se avisa debajo de su campo; el resto, abajo.
            state.error?.takeUnless { isSignUp && it == AuthErrorReason.WEAK_PASSWORD }?.let { error ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                        )
                        Text(
                            text = error.message(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            }
        }
        if (actions != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 24.dp, bottom = 16.dp, top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                content = actions,
            )
        }
      }
    }
}

/** Los dos roles que se pueden elegir al registrarse. `ADMIN` no se ofrece. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RoleSelector(selected: Role, onSelect: (Role) -> Unit) {
    val options = listOf(
        Role.DRIVER to stringResource(R.string.role_driver),
        Role.PARKING_ADMIN to stringResource(R.string.role_parking_admin),
    )
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.role_selector_title),
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        )
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max),
        ) {
            options.forEachIndexed { index, (role, label) ->
                val isSelected = selected == role
                SegmentedButton(
                    modifier = Modifier.fillMaxHeight(),
                    selected = isSelected,
                    onClick = { onSelect(role) },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                    icon = {}, // Desactivamos el slot nativo para que no quede pegado al borde izquierdo
                    label = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        ) {
                            if (isSelected) {
                                SegmentedButtonDefaults.Icon(active = true)
                            }
                            Text(
                                text = label,
                                textAlign = TextAlign.Center,
                            )
                        }
                    },
                )
            }
        }
    }
}



@Composable
private fun EmailField(value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(stringResource(R.string.field_email)) },
        leadingIcon = {
            Icon(
                imageVector = Icons.Rounded.AlternateEmail,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        shape = RoundedCornerShape(16.dp),
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun PasswordField(
    value: String,
    isError: Boolean = false,
    supporting: String? = null,
    onChange: (String) -> Unit,
) {
    var passwordVisible by rememberSaveable { mutableStateOf(false) }

    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(stringResource(R.string.field_password)) },
        isError = isError,
        supportingText = supporting?.let { { Text(it) } },
        leadingIcon = {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        trailingIcon = {
            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                Icon(
                    imageVector = if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    contentDescription = stringResource(
                        if (passwordVisible) R.string.password_hide else R.string.password_show,
                    ),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        shape = RoundedCornerShape(16.dp),
        singleLine = true,
        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun AuthErrorReason.message(): String = stringResource(
    when (this) {
        AuthErrorReason.WEAK_PASSWORD -> R.string.auth_error_weak_password
        AuthErrorReason.EMAIL_IN_USE -> R.string.auth_error_email_in_use
        AuthErrorReason.INVALID_CREDENTIALS -> R.string.auth_error_invalid_credentials
        AuthErrorReason.NO_CONNECTION -> R.string.auth_error_no_connection
        AuthErrorReason.UNKNOWN -> R.string.auth_error_unknown
    },
)
