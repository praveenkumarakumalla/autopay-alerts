package com.autopay.alerts.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.autopay.alerts.data.BudgetStatus
import com.autopay.alerts.data.MoneyCalc
import com.autopay.alerts.data.MoneyPrefs
import com.autopay.alerts.data.ScanResult

val budgetCategories = listOf("Food", "Shopping", "Entertainment", "Travel", "Bills", "Recharge", "Grocery", "Fuel", "Transfer", "Investment", "Loan", "Insurance", "ATM", "Other")

fun budgetColor(f: Float): Color = when {
    f >= 1f -> AppColors.Debit
    f >= 0.8f -> AppColors.Warn
    else -> AppColors.Credit
}

@Composable
fun BudgetScreen(r: ScanResult) {
    val ctx = LocalContext.current
    val mp = remember { MoneyPrefs(ctx) }
    var version by remember { mutableIntStateOf(0) }
    val statuses = remember(r, version) { MoneyCalc.budgets(r.txns, mp) }
    val catSpend = remember(r) { MoneyCalc.categorySpend(r.txns) }
    var editing by remember { mutableStateOf<String?>(null) } // "Total" or category

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        item {
            val total = statuses.firstOrNull { it.label == "Total" }
            SectionCard("Monthly budget") {
                if (total == null) {
                    Text("Set a monthly spending limit. You'll get a notification and voice alert at 80% and 100%.", fontSize = 14.sp, color = AppColors.TextSub)
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = { editing = "Total" }, modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.Blue),
                    ) { Text("Set monthly budget", fontWeight = FontWeight.Bold) }
                } else {
                    BudgetRow(total, big = true) { editing = "Total" }
                    val left = total.budget - total.spent
                    val daysLeft = java.time.YearMonth.now().lengthOfMonth() - java.time.LocalDate.now().dayOfMonth + 1
                    Text(
                        if (left >= 0) "${Fmt.money(left)} left · about ${Fmt.money(left / daysLeft)} per day for $daysLeft days"
                        else "Over budget by ${Fmt.money(-left)}",
                        fontSize = 13.sp, color = if (left >= 0) AppColors.TextSub else AppColors.Debit, fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
        item {
            SectionCard("Category budgets") {
                Text("Tap a category to set its limit.", fontSize = 13.sp, color = AppColors.TextSub)
                Spacer(Modifier.height(6.dp))
                val budgets = mp.categoryBudgets()
                budgetCategories.forEachIndexed { i, cat ->
                    if (i > 0) Separator(52.dp)
                    val spent = catSpend[cat] ?: 0.0
                    val b = budgets[cat]
                    Row(
                        Modifier.fillMaxWidth().iosPress { editing = cat }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BubbleIcon(categoryIcon(cat), categoryTint(cat), 34.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Row {
                                Text(cat, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
                                Text(
                                    Fmt.money(spent) + (b?.let { " / " + Fmt.money(it) } ?: ""),
                                    fontSize = 14.sp, fontWeight = FontWeight.Bold,
                                    color = if (b != null && spent > b) AppColors.Debit else AppColors.TextMain,
                                )
                            }
                            if (b != null) {
                                Spacer(Modifier.height(6.dp))
                                ProgressBar((spent / b).toFloat(), budgetColor((spent / b).toFloat()))
                            } else {
                                Text("No limit", fontSize = 12.sp, color = AppColors.TextSub)
                            }
                        }
                    }
                }
            }
        }
        item {
            var lowOn by remember { mutableStateOf(mp.lowBalanceAlert) }
            var largeOn by remember { mutableStateOf(mp.largeSpendAlert) }
            var low by remember { mutableStateOf(mp.lowBalance.toLong().toString()) }
            var large by remember { mutableStateOf(mp.largeSpend.toLong().toString()) }
            SectionCard("Smart alerts") {
                SettingsRow(Icons.Filled.BatteryAlert, AppColors.Warn, "Low balance alert", "When any account goes below ₹${low.ifBlank { "0" }}",
                    trailing = { IOSSwitch(lowOn) { lowOn = it; mp.lowBalanceAlert = it } })
                if (lowOn) AmountField("Low balance limit (₹)", low) { low = it; it.toDoubleOrNull()?.let { v -> mp.lowBalance = v } }
                Separator(44.dp)
                SettingsRow(Icons.Filled.Warning, AppColors.Debit, "Large spend alert", "When a single debit is ₹${large.ifBlank { "0" }} or more",
                    trailing = { IOSSwitch(largeOn) { largeOn = it; mp.largeSpendAlert = it } })
                if (largeOn) AmountField("Large spend limit (₹)", large) { large = it; it.toDoubleOrNull()?.let { v -> mp.largeSpend = v } }
            }
        }
    }

    editing?.let { key ->
        val current = if (key == "Total") mp.monthlyBudget else (mp.categoryBudgets()[key] ?: 0.0)
        BudgetDialog(
            title = if (key == "Total") "Monthly budget" else "$key budget",
            initial = if (current > 0) current.toLong().toString() else "",
            onDismiss = { editing = null },
            onSave = { v ->
                if (key == "Total") mp.monthlyBudget = v else mp.setCategoryBudget(key, v)
                version++; editing = null
            },
        )
    }
}

fun categoryTint(cat: String): Color = when (cat) {
    "Food" -> Color(0xFFFF9500); "Shopping" -> Color(0xFF007AFF); "Entertainment" -> Color(0xFFFF2D55)
    "Travel" -> Color(0xFF5856D6); "Bills" -> Color(0xFFFFCC00); "Recharge" -> Color(0xFFFF3B30)
    "Grocery" -> Color(0xFF34C759); "Fuel" -> Color(0xFFFF6B00); "Transfer" -> Color(0xFF30B0C7)
    "Investment" -> Color(0xFF00C7BE); "Loan" -> Color(0xFFA2845E); "Insurance" -> Color(0xFF32ADE6)
    "ATM" -> Color(0xFF8E8E93); else -> Color(0xFFAF52DE)
}

@Composable
fun BudgetRow(b: BudgetStatus, big: Boolean = false, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().iosPress(onClick).padding(vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(Fmt.money(b.spent), fontSize = if (big) 28.sp else 16.sp, fontWeight = FontWeight.ExtraBold, color = budgetColor(b.fraction))
            Text("  of " + Fmt.money(b.budget), fontSize = if (big) 15.sp else 13.sp, color = AppColors.TextSub, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(bottom = if (big) 4.dp else 1.dp))
            Spacer(Modifier.weight(1f))
            Text("${(b.fraction * 100).toInt()}%", fontWeight = FontWeight.Bold, color = budgetColor(b.fraction))
        }
        Spacer(Modifier.height(8.dp))
        ProgressBar(b.fraction, budgetColor(b.fraction), height = if (big) 10.dp else 6.dp)
    }
}

@Composable
private fun AmountField(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { t -> onChange(t.filter { it.isDigit() }.take(8)) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().padding(start = 42.dp, bottom = 6.dp),
    )
}

@Composable
private fun BudgetDialog(title: String, initial: String, onDismiss: () -> Unit, onSave: (Double) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(16.dp),
        containerColor = Color.White,
        title = { Text(title, fontWeight = FontWeight.ExtraBold) },
        text = {
            Column {
                Text("Enter amount per month. Leave empty or 0 to remove.", fontSize = 14.sp, color = AppColors.TextSub)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = text, onValueChange = { t -> text = t.filter { it.isDigit() }.take(8) },
                    prefix = { Text("₹ ") }, singleLine = true, shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            }
        },
        confirmButton = { TextButton(onClick = { onSave(text.toDoubleOrNull() ?: 0.0) }) { Text("Save", fontWeight = FontWeight.Bold, color = AppColors.Blue) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = AppColors.Blue) } },
    )
}
