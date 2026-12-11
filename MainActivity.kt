
package com.yourname.smartcanteen

import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.google.firebase.auth.FirebaseAuth

// PREMIUM BOTANICAL GREEN THEME
private val CanteenColors = lightColorScheme(
    primary = Color(0xFF174C3A),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD7E9DE),
    secondary = Color(0xFF6F927D),
    tertiary = Color(0xFFB58A50),
    background = Color(0xFFF5F7F2),
    surface = Color(0xFFFCFDFB),
    onSurface = Color(0xFF17251D),
    error = Color(0xFFBA3939)
)

private val CanteenShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(
                "orders",
                "Order updates",
                NotificationManager.IMPORTANCE_HIGH
            )

            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(channel)
        }

        setContent {
            MaterialTheme(
                colorScheme = CanteenColors,
                shapes = CanteenShapes
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .systemBarsPadding()
                            .imePadding()
                    ) {
                        CanteenApp()
                    }
                }
            }
        }
    }
}

@Composable
fun CanteenApp() {

    var user by remember {
        mutableStateOf(FirebaseAuth.getInstance().currentUser)
    }

    var isOwner by remember {
        mutableStateOf<Boolean?>(null)
    }

    LaunchedEffect(user?.uid) {
        isOwner = null

        val uid = user?.uid

        if (uid != null) {
            CanteenRepo.checkOwner(uid) {
                isOwner = it
            }
        }
    }

    val logout = {
        CanteenRepo.clearToken {
            FirebaseAuth.getInstance().signOut()
            user = null
        }
    }

    when {
        user == null -> {
            LoginScreen(
                onLoggedIn = {
                    user = FirebaseAuth.getInstance().currentUser
                }
            )
        }

        isOwner == null -> {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        }

        isOwner == true -> {
            OwnerApp(onLogout = logout)
        }

        else -> {
            MainApp(
                uid = user!!.uid,
                phone = user?.phoneNumber ?: "",
                onLogout = logout
            )
        }
    }
}
