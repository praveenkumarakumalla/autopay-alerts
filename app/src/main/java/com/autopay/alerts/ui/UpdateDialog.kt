package com.autopay.alerts.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.autopay.alerts.MainViewModel
import com.autopay.alerts.Updater

@Composable
fun UpdateDialog(vm: MainViewModel) {
    val rel = vm.update ?: return
    val ctx = LocalContext.current
    val progress = vm.updateProgress
    AlertDialog(
        onDismissRequest = { if (progress == null) vm.dismissUpdate() },
        shape = RoundedCornerShape(20.dp),
        containerColor = Color.White,
        icon = { BubbleIcon(Icons.Filled.SystemUpdate, AppColors.Blue, 52.dp) },
        title = { Text("Update available", fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Text("AutoPay Alerts ${rel.tag} is ready. Your data and settings stay as they are.", fontSize = 14.sp, color = AppColors.TextSub)
                if (!Updater.canInstall(ctx)) {
                    Spacer(Modifier.height(8.dp))
                    Text("First time only: allow \"Install unknown apps\" for AutoPay Alerts, then come back and tap Update again.", fontSize = 13.sp, color = AppColors.Warn, fontWeight = FontWeight.Bold)
                }
                if (progress != null) {
                    Spacer(Modifier.height(14.dp))
                    ProgressBar(progress, AppColors.Blue, height = 8.dp)
                    Text("Downloading… ${(progress * 100).toInt()}%", fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
                }
                vm.updateError?.let { Text(it, color = AppColors.Debit, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp)) }
            }
        },
        confirmButton = {
            TextButton(onClick = { vm.startUpdate() }, enabled = progress == null) {
                Text(if (Updater.canInstall(ctx)) "Update now" else "Allow & update", color = AppColors.Blue, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { if (progress == null) TextButton(onClick = { vm.dismissUpdate() }) { Text("Later", color = AppColors.Blue) } },
    )
}
