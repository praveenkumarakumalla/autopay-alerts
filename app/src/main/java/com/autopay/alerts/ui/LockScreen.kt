package com.autopay.alerts.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun LockScreen(onUnlock: () -> Unit) {
    LaunchedEffect(Unit) { onUnlock() }
    Column(
        Modifier.fillMaxSize().background(AppColors.Bg).padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        BubbleIcon(Icons.Filled.Lock, AppColors.Blue, 76.dp)
        Spacer(Modifier.height(20.dp))
        Text("AutoPay Alerts is locked", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(6.dp))
        Text("Unlock to see your money details", fontSize = 15.sp, color = AppColors.TextSub)
        Spacer(Modifier.height(28.dp))
        Button(
            onClick = onUnlock,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = AppColors.Blue),
        ) {
            Icon(Icons.Filled.Fingerprint, null, tint = Color.White)
            Spacer(Modifier.width(8.dp))
            Text("Unlock", fontSize = 17.sp, fontWeight = FontWeight.Bold)
        }
    }
}
