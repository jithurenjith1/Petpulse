package com.petpulse.app.ui.screens

import android.util.Log
import com.petpulse.app.ui.components.InlineFieldError

import androidx.compose.ui.res.stringResource
import com.petpulse.app.R

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.petpulse.app.ui.viewmodel.AuthViewModel
import com.google.android.gms.auth.api.signin.GoogleSignIn

private val CoralPrimary = Color(0xFF6A4C93)
private val CoralLight = Color(0xFFEDE3F8)
private val CreamBg = Color(0xFFFBF6F0)
private val TealAccent = Color(0xFF1D7A6E)
private val DarkText = Color(0xFF241F2B)

@Composable
fun LoginScreen(authViewModel: AuthViewModel, onAuthSuccess: () -> Unit) {
    val authState by authViewModel.authState.collectAsState()
    val context = LocalContext.current
    var isLoginMode by remember { mutableStateOf(true) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    // Inline field validation. Errors appear only after the user has touched a
    // field, so a blank form never opens covered in red.
    var emailTouched by remember { mutableStateOf(false) }
    var passwordTouched by remember { mutableStateOf(false) }
    val emailError: String? = if (
        emailTouched && email.isNotBlank() &&
        !android.util.Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()
    ) "Enter a valid email address" else null
    val passwordError: String? = if (passwordTouched && password.isNotEmpty() && password.length < 6)
        "Password must be at least 6 characters" else null

    val googleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
        try {
            val account = task.getResult(Exception::class.java)
            authViewModel.handleGoogleSignInResult(account)
        } catch (e: Exception) {
            Log.e("Wagmiya/LoginScreen", "swallowed exception", e)
            Toast.makeText(context, e.localizedMessage ?: "Google error", Toast.LENGTH_LONG).show()
        }
    }

    LaunchedEffect(authState.isAuthenticated) { if (authState.isAuthenticated) onAuthSuccess() }
    LaunchedEffect(authState.error) {
        authState.error?.let { Toast.makeText(context, it, Toast.LENGTH_LONG).show(); authViewModel.clearError() }
    }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp).padding(top = 60.dp, bottom = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(modifier = Modifier.size(72.dp).clip(CircleShape).background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer))), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Pets, contentDescription = "Wagmiya", tint = Color.White, modifier = Modifier.size(36.dp))
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(text = "Wagmiya", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
            Text(text = if (isLoginMode) "Welcome back!" else "Create your account", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
            Spacer(modifier = Modifier.height(32.dp))
            OutlinedTextField(value = email, onValueChange = { email = it; emailTouched = true }, isError = emailError != null, supportingText = { InlineFieldError(emailError) }, label = { Text(stringResource(R.string.login_email)) }, leadingIcon = { Icon(Icons.Default.Email, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), shape = RoundedCornerShape(12.dp), colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = MaterialTheme.colorScheme.primary, unfocusedBorderColor = MaterialTheme.colorScheme.outline, focusedContainerColor = MaterialTheme.colorScheme.surface, unfocusedContainerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(value = password, onValueChange = { password = it; passwordTouched = true }, isError = passwordError != null, supportingText = { InlineFieldError(passwordError) }, label = { Text(stringResource(R.string.login_password)) }, leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }, trailingIcon = { IconButton(onClick = { passwordVisible = !passwordVisible }) { Icon(if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility, contentDescription = "Toggle password", tint = MaterialTheme.colorScheme.onSurfaceVariant) } }, singleLine = true, visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), shape = RoundedCornerShape(12.dp), colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = MaterialTheme.colorScheme.primary, unfocusedBorderColor = MaterialTheme.colorScheme.outline, focusedContainerColor = MaterialTheme.colorScheme.surface, unfocusedContainerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth())
            AnimatedVisibility(visible = !isLoginMode, enter = fadeIn(), exit = fadeOut()) {
                Column {
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(value = confirmPassword, onValueChange = { confirmPassword = it }, label = { Text(stringResource(R.string.login_confirm_password)) }, leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }, singleLine = true, visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), shape = RoundedCornerShape(12.dp), colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = MaterialTheme.colorScheme.primary, unfocusedBorderColor = MaterialTheme.colorScheme.outline, focusedContainerColor = MaterialTheme.colorScheme.surface, unfocusedContainerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth())
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
            Button(onClick = {
                if (isLoginMode) { authViewModel.signInWithEmail(email.trim(), password) }
                else {
                    if (password != confirmPassword) { Toast.makeText(context, "Passwords do not match", Toast.LENGTH_SHORT).show(); return@Button }
                    if (password.length < 6) { Toast.makeText(context, "Password must be at least 6 characters", Toast.LENGTH_SHORT).show(); return@Button }
                    authViewModel.signUpWithEmail(email.trim(), password)
                }
            }, enabled = !authState.isLoading && email.isNotBlank() && password.isNotBlank(), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, disabledContainerColor = MaterialTheme.colorScheme.primaryContainer), modifier = Modifier.fillMaxWidth().height(52.dp)) {
                if (authState.isLoading) { CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(24.dp)) }
                else { Text(text = if (isLoginMode) "Sign In" else "Sign Up", fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                HorizontalDivider(modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.outline)
                Text(text = stringResource(R.string.login_or), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 12.dp))
                HorizontalDivider(modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.outline)
            }
            Spacer(modifier = Modifier.height(16.dp))
            OutlinedButton(onClick = {
                val intent = authViewModel.getGoogleSignInIntent(context)
                if (intent != null) { googleLauncher.launch(intent) }
            }, enabled = !authState.isLoading, shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.outlinedButtonColors(containerColor = MaterialTheme.colorScheme.surface), border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline), modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Text(text = stringResource(R.string.login_continue_with_google), fontSize = 15.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onBackground)
            }
            Spacer(modifier = Modifier.weight(1f))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                Text(text = if (isLoginMode) "Don't have an account? " else "Already have an account? ", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                Text(text = if (isLoginMode) "Sign Up" else "Sign In", color = TealAccent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { isLoginMode = !isLoginMode })
            }
        }
    }
}
