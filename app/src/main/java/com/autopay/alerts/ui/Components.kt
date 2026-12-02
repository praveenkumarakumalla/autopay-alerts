package com.autopay.alerts.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.autopay.alerts.data.Txn
import com.autopay.alerts.data.TxnType
import com.autopay.alerts.data.UpcomingDebit

fun categoryIcon(category: String): ImageVector = when (category) {
    "Entertainment" -> Icons.Filled.Movie
    "Food" -> Icons.Filled.Fastfood
    "Shopping" -> Icons.Filled.ShoppingBag
    "Travel" -> Icons.Filled.DirectionsCar
    "Bills" -> Icons.Filled.Receipt
    "Recharge" -> Icons.Filled.PhoneAndroid
    "Wallet" -> Icons.Filled.AccountBalanceWallet
    "Finance", "Investment" -> Icons.Filled.ShowChart
    "Loan" -> Icons.Filled.RequestQuote
    "Insurance" -> Icons.Filled.HealthAndSafety
    "Transfer" -> Icons.Filled.SwapHoriz
    "Fuel" -> Icons.Filled.LocalGasStation
    "Grocery" -> Icons.Filled.LocalGroceryStore
    "ATM" -> Icons.Filled.LocalAtm
    "Salary", "Income" -> Icons.Filled.Work
    else -> Icons.Filled.Payments
}

/** Glossy 3D bubble logo: brand-colour sphere, specular highlight, soft coloured glow + category bubble. */
@Composable
fun BrandAvatar(
    name: String,
    color: Long,
    category: String,
    size: Dp = 54.dp,
    iconKey: String? = name,
    badgeKey: String? = null,
) {
    val c = Color(color)
    val real = rememberAppIcon(iconKey)
    val badgeIcon = rememberAppIcon(badgeKey)
    if (real != null) {
        // Real app logo from the installed app, in a glowing white bubble
        Box(Modifier.size(size + 2.dp)) {
            Box(
                Modifier
                    .size(size)
                    .shadow(size * 0.18f, CircleShape, ambientColor = c, spotColor = c)
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(2.dp, Brush.linearGradient(listOf(c.copy(alpha = 0.6f), Color.White, c.copy(alpha = 0.35f))), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                androidx.compose.foundation.Image(
                    bitmap = real, contentDescription = name,
                    modifier = Modifier.fillMaxSize().padding(3.dp).clip(CircleShape),
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                )
            }
            if (badgeIcon != null && badgeKey != iconKey) MiniAppBadge(badgeIcon, size, Modifier.align(Alignment.BottomEnd))
        }
        return
    }
    val light = androidx.compose.ui.graphics.lerp(c, Color.White, 0.45f)
    val dark = androidx.compose.ui.graphics.lerp(c, Color.Black, 0.28f)
    Box(Modifier.size(size + 2.dp)) {
        Box(
            Modifier
                .size(size)
                .shadow(elevation = size * 0.16f, shape = CircleShape, ambientColor = c, spotColor = c)
                .clip(CircleShape)
                .drawBehind {
                    val r = this.size.minDimension / 2f
                    drawCircle(
                        Brush.radialGradient(
                            listOf(light, c, dark),
                            center = Offset(this.size.width * 0.32f, this.size.height * 0.28f),
                            radius = r * 1.6f,
                        )
                    )
                    // glossy top highlight
                    drawOval(
                        Brush.verticalGradient(
                            listOf(Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0f)),
                            startY = this.size.height * 0.06f, endY = this.size.height * 0.5f,
                        ),
                        topLeft = Offset(this.size.width * 0.18f, this.size.height * 0.06f),
                        size = Size(this.size.width * 0.64f, this.size.height * 0.42f),
                    )
                    // small sparkle
                    drawCircle(Color.White.copy(alpha = 0.7f), radius = r * 0.09f, center = Offset(this.size.width * 0.3f, this.size.height * 0.24f))
                }
                .border(1.5.dp, Color.White.copy(alpha = 0.55f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                Fmt.initials(name),
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                fontSize = (size.value * 0.36f).sp,
                style = androidx.compose.ui.text.TextStyle(
                    shadow = androidx.compose.ui.graphics.Shadow(dark.copy(alpha = 0.6f), Offset(0f, 2f), 4f)
                ),
            )
        }
        if (badgeIcon != null) {
            MiniAppBadge(badgeIcon, size, Modifier.align(Alignment.BottomEnd))
        } else Box(
            Modifier
                .size(size * 0.44f)
                .align(Alignment.BottomEnd)
                .shadow(3.dp, CircleShape)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(Color.White, Color(0xFFF1EEFF))))
                .border(1.dp, c.copy(alpha = 0.35f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(categoryIcon(category), null, tint = c, modifier = Modifier.size(size * 0.26f))
        }
    }
}

@Composable
private fun MiniAppBadge(icon: androidx.compose.ui.graphics.ImageBitmap, size: Dp, modifier: Modifier) {
    Box(
        modifier
            .size(size * 0.46f)
            .shadow(3.dp, CircleShape)
            .clip(CircleShape)
            .background(Color.White)
            .padding(1.5.dp),
    ) {
        androidx.compose.foundation.Image(
            bitmap = icon, contentDescription = null,
            modifier = Modifier.fillMaxSize().clip(CircleShape),
            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
        )
    }
}

/** Bank logo: real bank app icon if installed, else glossy bubble. */
@Composable
fun BankLogo(code: String, color: Long, size: Dp = 48.dp) {
    val real = rememberAppIcon(code)
    if (real != null) {
        Box(
            Modifier.size(size)
                .shadow(size * 0.18f, CircleShape, ambientColor = Color(color), spotColor = Color(color))
                .clip(CircleShape).background(Color.White).padding(2.dp),
        ) {
            androidx.compose.foundation.Image(
                bitmap = real, contentDescription = code,
                modifier = Modifier.fillMaxSize().clip(CircleShape),
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            )
        }
    } else BubbleIcon(Icons.Filled.AccountBalance, Color(color), size)
}

/** Glossy bubble used for bank icons. */
@Composable
fun BubbleIcon(icon: ImageVector, color: Color, size: Dp = 40.dp) {
    val light = androidx.compose.ui.graphics.lerp(color, Color.White, 0.45f)
    val dark = androidx.compose.ui.graphics.lerp(color, Color.Black, 0.25f)
    Box(
        Modifier
            .size(size)
            .shadow(size * 0.18f, CircleShape, ambientColor = color, spotColor = color)
            .clip(CircleShape)
            .drawBehind {
                drawCircle(Brush.radialGradient(listOf(light, color, dark), center = Offset(this.size.width * 0.3f, this.size.height * 0.28f), radius = this.size.minDimension * 0.8f))
                drawOval(
                    Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.5f), Color.Transparent), startY = 0f, endY = this.size.height * 0.5f),
                    topLeft = Offset(this.size.width * 0.18f, this.size.height * 0.05f),
                    size = Size(this.size.width * 0.64f, this.size.height * 0.4f),
                )
            }
            .border(1.5.dp, Color.White.copy(alpha = 0.55f), CircleShape),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(size * 0.5f)) }
}

@Composable
fun BankBadge(short: String, color: Long) {
    Text(
        short,
        color = Color(color),
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color(color).copy(alpha = 0.12f))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

@Composable
fun Pill(text: String, fg: Color, bg: Color, modifier: Modifier = Modifier) {
    Text(
        text,
        color = fg,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

@Composable
fun SectionCard(
    title: String,
    modifier: Modifier = Modifier,
    action: String? = null,
    onAction: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(
        modifier
            .fillMaxWidth()
            .shadow(14.dp, RoundedCornerShape(26.dp), ambientColor = AppColors.Glow.copy(alpha = 0.25f), spotColor = AppColors.Glow.copy(alpha = 0.35f))
            .clip(RoundedCornerShape(26.dp))
            .background(Color.White)
            .border(1.dp, Brush.linearGradient(listOf(Color(0xFFE4DCFF), Color.White, Color(0xFFFBE0F0))), RoundedCornerShape(26.dp)),
    ) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(width = 4.dp, height = 18.dp).clip(RoundedCornerShape(50)).background(AppColors.navBrush))
                Spacer(Modifier.width(8.dp))
                Text(title, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, color = AppColors.TextMain, modifier = Modifier.weight(1f))
                if (action != null && onAction != null) {
                    Text(
                        action,
                        color = AppColors.Brand,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { onAction() }.padding(6.dp),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
fun TxnRow(t: Txn, onClick: () -> Unit) {
    val isCredit = t.type == TxnType.CREDIT
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BrandAvatar(t.merchant.name, t.merchant.color, t.merchant.category, badgeKey = t.viaApp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                if (isCredit) (t.counterparty ?: t.merchant.name) else t.merchant.name,
                fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = AppColors.TextMain,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                BankBadge(t.bank.short, t.bank.color)
                t.account?.let {
                    Spacer(Modifier.width(4.dp))
                    Text(it, fontSize = 11.sp, color = AppColors.TextSub)
                }
                if (t.isAutoPay) {
                    Spacer(Modifier.width(4.dp))
                    Pill("AutoPay", AppColors.Brand, Color(0xFFEDE9FF))
                } else t.viaApp?.let {
                    Spacer(Modifier.width(4.dp))
                    Text("· $it", fontSize = 11.sp, color = AppColors.TextSub, maxLines = 1)
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(Fmt.dateTime(t.date), fontSize = 11.sp, color = AppColors.TextSub)
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                (if (isCredit) "+ " else "− ") + Fmt.money(t.amount),
                color = if (isCredit) AppColors.Credit else AppColors.Debit,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
            )
            Text(t.mode, fontSize = 11.sp, color = AppColors.TextSub)
        }
    }
}

@Composable
fun UpcomingRow(u: UpcomingDebit, onSpeak: () -> Unit) {
    val days = com.autopay.alerts.data.DateParser.daysBetween(System.currentTimeMillis(), u.dueDate)
    val (fg, bg) = when {
        days <= 1 -> AppColors.Debit to AppColors.DebitBg
        days <= 3 -> Color(0xFFB45309) to AppColors.WarnBg
        else -> AppColors.Brand to Color(0xFFEDE9FF)
    }
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BrandAvatar(u.merchant.name, u.merchant.color, u.merchant.category)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(u.merchant.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                BankBadge(u.bankShort, u.bankColor)
                Spacer(Modifier.width(6.dp))
                Text(Fmt.dayShort(u.dueDate), fontSize = 12.sp, color = AppColors.TextSub)
            }
            Text(u.source, fontSize = 11.sp, color = AppColors.TextSub)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(Fmt.money(u.amount), fontWeight = FontWeight.Bold, fontSize = 15.sp, color = AppColors.TextMain)
            Spacer(Modifier.height(4.dp))
            Pill(Fmt.dueLabel(u.dueDate), fg, bg)
        }
        IconButton(onClick = onSpeak) {
            Icon(Icons.Filled.VolumeUp, "Speak", tint = AppColors.Brand)
        }
    }
}

@Composable
fun StatTile(label: String, value: String, brush: Brush, icon: ImageVector, modifier: Modifier = Modifier) {
    Box(
        modifier
            .shadow(10.dp, RoundedCornerShape(22.dp), ambientColor = AppColors.Glow.copy(alpha = 0.3f), spotColor = AppColors.Glow.copy(alpha = 0.4f))
            .clip(RoundedCornerShape(22.dp))
            .background(brush)
            .drawBehind {
                drawCircle(Color.White.copy(alpha = 0.14f), radius = this.size.height * 0.7f, center = Offset(this.size.width * 1.0f, 0f))
                drawCircle(Color.White.copy(alpha = 0.10f), radius = this.size.height * 0.35f, center = Offset(this.size.width * 0.15f, this.size.height * 1.05f))
            }
            .padding(14.dp),
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(26.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.25f)),
                    contentAlignment = Alignment.Center,
                ) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(16.dp)) }
                Spacer(Modifier.width(8.dp))
                Text(label, color = Color.White.copy(alpha = 0.92f), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(8.dp))
            Text(value, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, maxLines = 1)
        }
    }
}

@Composable
fun ProgressBar(fraction: Float, color: Color, modifier: Modifier = Modifier, height: Dp = 8.dp) {
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.13f)),
    ) {
        Box(
            Modifier
                .fillMaxWidth(fraction.coerceIn(0.02f, 1f))
                .fillMaxHeight()
                .clip(RoundedCornerShape(50))
                .background(color),
        )
    }
}

@Composable
fun EmptyNote(text: String) {
    Text(text, color = AppColors.TextSub, fontSize = 13.sp, modifier = Modifier.padding(vertical = 8.dp))
}

/** Donut chart: slices = (color, value). */
@Composable
fun Donut(slices: List<Pair<Color, Float>>, modifier: Modifier = Modifier, thickness: Dp = 22.dp) {
    val total = slices.sumOf { it.second.toDouble() }.toFloat().takeIf { it > 0f } ?: 1f
    Canvas(modifier) {
        val stroke = thickness.toPx()
        val d = minOf(size.width, size.height) - stroke
        val topLeft = Offset((size.width - d) / 2f, (size.height - d) / 2f)
        var start = -90f
        if (slices.isEmpty()) {
            drawArc(Color(0xFFE9EAF2), 0f, 360f, false, topLeft, Size(d, d), style = Stroke(stroke))
        }
        slices.forEach { (c, v) ->
            val sweep = 360f * v / total
            drawArc(c, start, (sweep - 1.2f).coerceAtLeast(0.5f), false, topLeft, Size(d, d), style = Stroke(stroke))
            start += sweep
        }
    }
}

/** Paired vertical bars (credit green, debit red) for each bucket. */
@Composable
fun PairBars(
    credits: List<Float>,
    debits: List<Float>,
    labels: List<String>,
    modifier: Modifier = Modifier,
) {
    val max = (credits + debits).maxOrNull()?.takeIf { it > 0f } ?: 1f
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().height(140.dp)) {
            val n = maxOf(credits.size, debits.size).coerceAtLeast(1)
            val slot = size.width / n
            val barW = (slot * 0.34f).coerceAtMost(18.dp.toPx())
            val r = CornerRadius(barW / 2f, barW / 2f)
            // baseline
            drawLine(Color(0xFFE9EAF2), Offset(0f, size.height), Offset(size.width, size.height), 2f)
            for (i in 0 until n) {
                val cx = slot * i + slot / 2f
                val ch = (credits.getOrElse(i) { 0f } / max) * (size.height - 4f)
                val dh = (debits.getOrElse(i) { 0f } / max) * (size.height - 4f)
                if (ch > 0f) drawRoundRect(AppColors.Credit, Offset(cx - barW - 1f, size.height - ch), Size(barW, ch), r)
                if (dh > 0f) drawRoundRect(AppColors.Debit, Offset(cx + 1f, size.height - dh), Size(barW, dh), r)
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth()) {
            labels.forEach {
                Text(it, fontSize = 10.sp, color = AppColors.TextSub, modifier = Modifier.weight(1f), maxLines = 1,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
    }
}

@Composable
fun Legend(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(6.dp))
        Text(label, fontSize = 12.sp, color = AppColors.TextSub)
    }
}
