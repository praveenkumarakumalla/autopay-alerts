package com.autopay.alerts.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.autopay.alerts.data.Txn
import com.autopay.alerts.data.TxnType
import com.autopay.alerts.data.UpcomingDebit

/** Raised look: soft pink shadow so cards and tabs appear to come out of the screen. */
fun Modifier.raised(shape: Shape, elevation: Dp = 10.dp): Modifier =
    this.shadow(elevation, shape, clip = false, ambientColor = AppColors.Shadow.copy(alpha = 0.45f), spotColor = AppColors.Shadow.copy(alpha = 0.55f))

/** iOS app-icon "squircle". */
val Squircle: Shape = RoundedCornerShape(percent = 24)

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

/** iOS-style press feedback: gentle scale-down + light haptic. */
@Composable
fun Modifier.iosPress(onClick: () -> Unit): Modifier {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val sc by animateFloatAsState(if (pressed) 0.97f else 1f, spring(dampingRatio = 0.6f, stiffness = 900f), label = "press")
    val haptic = LocalHapticFeedback.current
    return this
        .scale(sc)
        .clickable(interactionSource = interaction, indication = null) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        }
}

/** App logo in iOS squircle: real installed-app icon, else flat gradient squircle with initials. */
@Composable
fun BrandAvatar(
    name: String,
    color: Long,
    category: String,
    size: Dp = 50.dp,
    iconKey: String? = name,
    badgeKey: String? = null,
) {
    val c = Color(color)
    val real = rememberAppIcon(iconKey)
    val badgeIcon = rememberAppIcon(badgeKey)
    Box(Modifier.size(size + 3.dp)) {
        Box(
            Modifier
                .size(size)
                .shadow(2.dp, Squircle)
                .clip(Squircle)
                .then(
                    if (real != null) Modifier.background(Color.White)
                    else Modifier.background(Brush.verticalGradient(listOf(lerp(c, Color.White, 0.22f), c)))
                )
                .border(0.5.dp, Color.Black.copy(alpha = 0.08f), Squircle),
            contentAlignment = Alignment.Center,
        ) {
            if (real != null) {
                Image(real, name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else if (category == "Transfer" || category == "Other") {
                Text(Fmt.initials(name), color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = (size.value * 0.36f).sp)
            } else {
                Icon(categoryIcon(category), null, tint = Color.White, modifier = Modifier.size(size * 0.52f))
            }
        }
        if (badgeIcon != null && badgeKey != iconKey) {
            Box(
                Modifier.align(Alignment.BottomEnd).size(size * 0.44f)
                    .clip(RoundedCornerShape(percent = 26)).background(Color.White).padding(1.5.dp)
                    .clip(RoundedCornerShape(percent = 26)),
            ) { Image(badgeIcon, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        }
    }
}

/** Bank logo: real bank app icon (squircle) if installed, else coloured squircle. */
@Composable
fun BankLogo(code: String, color: Long, size: Dp = 48.dp) {
    val real = rememberAppIcon(code)
    if (real != null) {
        Box(Modifier.size(size).shadow(2.dp, Squircle).clip(Squircle).background(Color.White)) {
            Image(real, code, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
    } else BubbleIcon(Icons.Filled.AccountBalance, Color(color), size)
}

/** iOS Settings-style icon: white glyph on a coloured squircle. */
@Composable
fun BubbleIcon(icon: ImageVector, color: Color, size: Dp = 40.dp) {
    Box(
        Modifier.size(size).clip(Squircle).background(Brush.verticalGradient(listOf(lerp(color, Color.White, 0.18f), color))),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(size * 0.56f)) }
}

@Composable
fun BankBadge(short: String, color: Long) {
    Text(
        short,
        color = Color(color),
        fontSize = 11.sp,
        fontWeight = FontWeight.ExtraBold,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color(color).copy(alpha = 0.10f))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

@Composable
fun Pill(text: String, fg: Color, bg: Color, modifier: Modifier = Modifier) {
    Text(
        text,
        color = fg,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        modifier = modifier.clip(RoundedCornerShape(50)).background(bg).padding(horizontal = 9.dp, vertical = 3.dp),
    )
}

/** iOS inset-grouped section: bold header outside, white rounded card inside. */
@Composable
fun SectionCard(
    title: String,
    modifier: Modifier = Modifier,
    action: String? = null,
    onAction: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 2.dp, bottom = 8.dp), verticalAlignment = Alignment.Bottom) {
            Text(title, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, letterSpacing = (-0.3).sp, color = AppColors.TextMain, modifier = Modifier.weight(1f))
            if (action != null && onAction != null) {
                Text(
                    action, color = AppColors.Blue, fontWeight = FontWeight.SemiBold, fontSize = 16.sp,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { onAction() }.padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
        Column(
            Modifier.fillMaxWidth().raised(RoundedCornerShape(20.dp)).clip(RoundedCornerShape(20.dp)).background(AppColors.Card)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            content = content,
        )
    }
}

/** Hairline separator inset from the leading icon, like iOS lists. */
@Composable
fun Separator(inset: Dp = 62.dp) {
    HorizontalDivider(Modifier.padding(start = inset), thickness = 0.6.dp, color = AppColors.Line)
}

@Composable
fun TxnRow(t: Txn, onClick: () -> Unit) {
    val isCredit = t.type == TxnType.CREDIT
    Row(
        Modifier.fillMaxWidth().iosPress(onClick).padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BrandAvatar(t.merchant.name, t.merchant.color, t.merchant.category, 46.dp, badgeKey = t.viaApp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                if (isCredit) (t.counterparty ?: t.merchant.name) else t.merchant.name,
                fontWeight = FontWeight.Bold, fontSize = 15.sp, color = AppColors.TextMain,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                listOfNotNull(t.bank.short + (t.account?.let { " ••" + it.takeLast(4) } ?: ""), if (t.selfTransfer) "Self transfer" else if (t.isAutoPay) "AutoPay" else t.viaApp, Fmt.dateTime(t.date))
                    .joinToString(" · "),
                fontSize = 13.sp, color = AppColors.TextSub, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            (if (isCredit) "+" else "−") + Fmt.money(t.amount),
            color = if (t.selfTransfer) AppColors.TextSub else if (isCredit) AppColors.Credit else AppColors.TextMain,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
        )
    }
}

@Composable
fun UpcomingRow(u: UpcomingDebit, onSpeak: () -> Unit) {
    val days = com.autopay.alerts.data.DateParser.daysBetween(System.currentTimeMillis(), u.dueDate)
    val (fg, bg) = when {
        days <= 1 -> AppColors.Debit to AppColors.DebitBg
        days <= 3 -> AppColors.Warn to AppColors.WarnBg
        else -> AppColors.Blue to Color(0xFFE5F1FF)
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        BrandAvatar(u.merchant.name, u.merchant.color, u.merchant.category, 46.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(u.merchant.name, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(2.dp))
            Text("${u.bankShort} · ${Fmt.dayShort(u.dueDate)}", fontSize = 13.sp, color = AppColors.TextSub, maxLines = 1)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(Fmt.money(u.amount), fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Spacer(Modifier.height(3.dp))
            Pill(Fmt.dueLabel(u.dueDate), fg, bg)
        }
        IconButton(onClick = onSpeak) { Icon(Icons.Filled.VolumeUp, "Speak", tint = AppColors.Blue) }
    }
}

/** iOS widget-style tile: white rounded card, coloured icon squircle, big number. */
@Composable
fun StatTile(label: String, value: String, brush: Brush, icon: ImageVector, modifier: Modifier = Modifier) {
    Column(modifier.raised(RoundedCornerShape(18.dp)).clip(RoundedCornerShape(18.dp)).background(Color.White).padding(14.dp)) {
        Box(Modifier.size(30.dp).clip(Squircle).background(brush), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.height(10.dp))
        Text(value, color = AppColors.TextMain, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, maxLines = 1, letterSpacing = (-0.4).sp)
        Text(label, color = AppColors.TextSub, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
fun ProgressBar(fraction: Float, color: Color, modifier: Modifier = Modifier, height: Dp = 6.dp) {
    Box(modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(50)).background(AppColors.Fill)) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0.02f, 1f)).fillMaxHeight().clip(RoundedCornerShape(50)).background(color))
    }
}

@Composable
fun EmptyNote(text: String) {
    Text(text, color = AppColors.TextSub, fontSize = 15.sp, modifier = Modifier.padding(vertical = 8.dp))
}

/** iOS UISwitch look: green track, white knob with shadow, spring animation. */
@Composable
fun IOSSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val haptic = LocalHapticFeedback.current
    val track by animateColorAsState(if (checked) AppColors.Credit else Color(0xFFE9E9EA), label = "track")
    val offset by animateDpAsState(if (checked) 20.dp else 0.dp, spring(dampingRatio = 0.7f, stiffness = 700f), label = "knob")
    Box(
        Modifier.size(width = 51.dp, height = 31.dp).clip(RoundedCornerShape(50)).background(track)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onCheckedChange(!checked)
            }
            .padding(2.dp),
    ) {
        Box(Modifier.offset(x = offset).size(27.dp).shadow(3.dp, CircleShape).clip(CircleShape).background(Color.White))
    }
}

/** iOS segmented control. */
@Composable
fun SegmentedControl(items: List<String>, selected: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    val haptic = LocalHapticFeedback.current
    Row(modifier.clip(RoundedCornerShape(10.dp)).background(AppColors.Fill).padding(2.dp)) {
        items.forEachIndexed { i, label ->
            val sel = i == selected
            Box(
                Modifier.weight(1f).height(32.dp)
                    .then(if (sel) Modifier.raised(RoundedCornerShape(8.dp), 5.dp).clip(RoundedCornerShape(8.dp)).background(Color.White) else Modifier)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onSelect(i)
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(label, fontSize = 14.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.SemiBold, color = AppColors.TextMain, maxLines = 1)
            }
        }
    }
}

/** iOS grouped-list row with coloured icon squircle and chevron (Settings style). */
@Composable
fun SettingsRow(icon: ImageVector, iconColor: Color, title: String, subtitle: String? = null, trailing: (@Composable () -> Unit)? = null, onClick: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().then(if (onClick != null) Modifier.iosPress(onClick) else Modifier).padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BubbleIcon(icon, iconColor, 30.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            if (subtitle != null) Text(subtitle, fontSize = 13.sp, color = AppColors.TextSub)
        }
        if (trailing != null) trailing()
        else if (onClick != null) Icon(Icons.Filled.ChevronRight, null, tint = AppColors.Tertiary)
    }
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
