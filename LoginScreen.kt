
package com.yourname.smartcanteen

import android.app.Activity
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.google.firebase.FirebaseException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import java.util.concurrent.TimeUnit

@Composable
fun LoginScreen(onLoggedIn: () -> Unit) {
    var ownerMode by remember { mutableStateOf(false) }

    if (ownerMode) {
        OwnerLoginScreen(
            onLoggedIn = onLoggedIn,
            onBack = { ownerMode = false }
        )
    } else {
        CustomerLoginScreen(
            onLoggedIn = onLoggedIn,
            onOwnerLogin = { ownerMode = true }
        )
    }
}

@Composable
fun OwnerLoginScreen(
    onLoggedIn: () -> Unit,
    onBack: () -> Unit
) {
    val auth = remember { FirebaseAuth.getInstance() }

    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun login() {
        error = null
        loading = true

        auth.signInWithEmailAndPassword(email.trim(), password)
            .addOnSuccessListener { result ->
                val uid = result.user?.uid

                if (uid == null) {
                    loading = false
                    error = "Login failed. Please try again."
                    return@addOnSuccessListener
                }

                CanteenRepo.checkOwner(uid) { isOwner ->
                    loading = false

                    if (isOwner) {
                        onLoggedIn()
                    } else {
                        auth.signOut()
                        error = "This account is not an owner account."
                    }
                }
            }
            .addOnFailureListener {
                loading = false
                error = "Incorrect email or password."
            }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.primaryContainer
        ) {
            Text(
                "🧑‍🍳",
                modifier = Modifier.padding(22.dp),
                style = MaterialTheme.typography.displayMedium
            )
        }

        Spacer(Modifier.height(14.dp))

        Text(
            "Owner workspace",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.primary
        )

        Spacer(Modifier.height(24.dp))

        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Email") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Password") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(16.dp))

        Button(
            onClick = { login() },
            enabled = email.isNotBlank() &&
                password.length >= 6 && !loading,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (loading) "Logging in..." else "Login")
        }

        TextButton(
            onClick = onBack,
            enabled = !loading
        ) {
            Text("← Customer login")
        }

        error?.let {
            Spacer(Modifier.height(12.dp))
            Text(it, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
fun CustomerLoginScreen(
    onLoggedIn: () -> Unit,
    onOwnerLogin: () -> Unit
) {
    val activity = LocalContext.current as Activity
    val auth = remember { FirebaseAuth.getInstance() }

    var phone by remember { mutableStateOf("") }
    var otp by remember { mutableStateOf("") }
    var verificationId by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun signIn(credential: PhoneAuthCredential) {
        auth.signInWithCredential(credential)
            .addOnSuccessListener {
                loading = false
                onLoggedIn()
            }
            .addOnFailureListener {
                loading = false
                error = "Incorrect OTP. Please try again."
            }
    }

    fun sendOtp() {
        error = null
        loading = true

        val options = PhoneAuthOptions.newBuilder(auth)
            .setPhoneNumber("+91$phone")
            .setTimeout(60L, TimeUnit.SECONDS)
            .setActivity(activity)
            .setCallbacks(
                object : PhoneAuthProvider
                    .OnVerificationStateChangedCallbacks() {

                    override fun onVerificationCompleted(
                        credential: PhoneAuthCredential
                    ) {
                        signIn(credential)
                    }

                    override fun onVerificationFailed(
                        e: FirebaseException
                    ) {
                        loading = false
                        error = e.localizedMessage
                            ?: "Verification failed. Try again."
                    }

                    override fun onCodeSent(
                        id: String,
                        token: PhoneAuthProvider.ForceResendingToken
                    ) {
                        loading = false
                        verificationId = id
                    }
                }
            )
            .build()

        PhoneAuthProvider.verifyPhoneNumber(options)
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = RoundedCornerShape(30.dp),
            color = MaterialTheme.colorScheme.primary
        ) {
            Text(
                "🍽️",
                modifier = Modifier.padding(24.dp),
                style = MaterialTheme.typography.displayMedium
            )
        }

        Spacer(Modifier.height(14.dp))

        Text(
            "Smart Canteen",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.primary
        )

        Text(
            "Fresh food. Easy pickup.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.secondary
        )

        Spacer(Modifier.height(24.dp))

        if (verificationId == null) {
            Text("Enter your mobile number to login")

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = phone,
                onValueChange = {
                    if (it.length <= 10 && it.all(Char::isDigit)) {
                        phone = it
                    }
                },
                label = { Text("10 digit mobile number") },
                prefix = { Text("+91 ") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Phone
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(16.dp))

            Button(
                onClick = { sendOtp() },
                enabled = phone.length == 10 && !loading,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (loading) "Sending..." else "Send OTP")
            }
        } else {
            Text("Enter the 6 digit OTP sent to +91 $phone")

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = otp,
                onValueChange = {
                    if (it.length <= 6 && it.all(Char::isDigit)) {
                        otp = it
                    }
                },
                label = { Text("OTP") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(16.dp))

            Button(
                onClick = {
                    loading = true
                    error = null
                    signIn(
                        PhoneAuthProvider.getCredential(
                            verificationId!!,
                            otp
                        )
                    )
                },
                enabled = otp.length == 6 && !loading,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (loading) "Verifying..." else "Verify and login")
            }

            TextButton(
                onClick = {
                    verificationId = null
                    otp = ""
                    error = null
                }
            ) {
                Text("Change number")
            }
        }

        error?.let {
            Spacer(Modifier.height(12.dp))
            Text(it, color = MaterialTheme.colorScheme.error)
        }

        Spacer(Modifier.height(24.dp))

        TextButton(
            onClick = onOwnerLogin,
            enabled = !loading
        ) {
            Text("Owner login")
        }
    }
}
