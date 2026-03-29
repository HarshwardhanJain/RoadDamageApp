package com.example.roaddamageapp.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.roaddamageapp.ui.theme.BrandBlue

@Composable
fun SignupScreen(
    onSignupSuccess: () -> Unit,
    onGoBack: () -> Unit,
    viewModel: SignupViewModel = hiltViewModel()
) {
    val focus = LocalFocusManager.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var first by remember { mutableStateOf("") }
    var last by remember { mutableStateOf("") }
    var mobile by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var confirmVisible by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.signupSuccess) {
        if (uiState.signupSuccess) {
            viewModel.onNavigated()
            onSignupSuccess()
        }
    }

    val onBg = MaterialTheme.colorScheme.onBackground
    val outline = MaterialTheme.colorScheme.outline
    val surface = MaterialTheme.colorScheme.surface

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.weight(0.5f))

        // Back arrow on the left, title centred in the same row
        Box(modifier = Modifier.fillMaxWidth()) {
            IconButton(onClick = onGoBack, modifier = Modifier.size(40.dp).align(Alignment.CenterStart)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = onBg
                )
            }
            Text(
                text = "Sign up",
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = onBg,
                textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        Spacer(Modifier.height(6.dp))

        Text(
            text = "Create an account to continue!",
            fontSize = 13.sp,
            color = Color.Black,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.weight(0.6f))

        // First Name
        SignupField(
            label = "First Name",
            value = first,
            onValueChange = { first = it; viewModel.clearError() },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
        )

        Spacer(Modifier.height(10.dp))

        // Last Name
        SignupField(
            label = "Last Name",
            value = last,
            onValueChange = { last = it; viewModel.clearError() },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
        )

        Spacer(Modifier.height(10.dp))

        // Email
        SignupField(
            label = "Email",
            value = email,
            onValueChange = { email = it; viewModel.clearError() },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Next
            )
        )

        Spacer(Modifier.height(10.dp))

        // Phone
        SignupField(
            label = "Phone Number (optional)",
            value = mobile,
            onValueChange = { mobile = it },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Phone,
                imeAction = ImeAction.Next
            )
        )

        Spacer(Modifier.height(10.dp))

        // Password
        SignupField(
            label = "Password",
            value = password,
            onValueChange = { password = it; viewModel.clearError() },
            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Next
            ),
            trailingIcon = {
                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                    Icon(
                        imageVector = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                        contentDescription = null,
                        tint = onBg.copy(alpha = 0.5f)
                    )
                }
            }
        )

        Spacer(Modifier.height(10.dp))

        // Confirm Password
        SignupField(
            label = "Confirm Password",
            value = confirm,
            onValueChange = { confirm = it; viewModel.clearError() },
            visualTransformation = if (confirmVisible) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
            trailingIcon = {
                IconButton(onClick = { confirmVisible = !confirmVisible }) {
                    Icon(
                        imageVector = if (confirmVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                        contentDescription = null,
                        tint = onBg.copy(alpha = 0.5f)
                    )
                }
            }
        )

        if (uiState.error != null) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = uiState.error!!,
                color = MaterialTheme.colorScheme.error,
                fontSize = 12.sp,
                textAlign = TextAlign.Center
            )
        }

        Spacer(Modifier.weight(0.7f))

        // Register button
        Button(
            onClick = {
                viewModel.register(
                    firstName = first,
                    lastName = last,
                    mobile = mobile,
                    email = email,
                    password = password,
                    confirmPassword = confirm
                )
            },
            enabled = !uiState.loading,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = BrandBlue)
        ) {
            Text(
                text = if (uiState.loading) "Creating account..." else "Register",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White
            )
        }

        Spacer(Modifier.weight(0.6f))

        // Login link
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Already have an account?",
                fontSize = 14.sp,
                color = Color.Black
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = "Log in",
                color = Color.Black,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clickable { onGoBack() }
            )
        }

        Spacer(Modifier.weight(0.3f))
    }
}

@Composable
private fun SignupField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingIcon: @Composable (() -> Unit)? = null
) {
    val onBg = MaterialTheme.colorScheme.onBackground
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, fontSize = 13.sp) },
        singleLine = true,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        trailingIcon = trailingIcon,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = BrandBlue,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            focusedTextColor = onBg,
            unfocusedTextColor = onBg,
            focusedLabelColor = BrandBlue,
            unfocusedLabelColor = Color.Black,
            cursorColor = BrandBlue
        )
    )
}
