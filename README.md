# AutoPay Alerts 🔔

Android app that reads your **bank SMS on the phone**, finds every transaction and **upcoming auto-debit**, and **speaks alerts out loud**.

## Features
- **Voice reminders** – "Netflix, 499 rupees will be debited tomorrow." Spoken 2 days before, 1 day before and on the due day (morning 9:00 + evening 19:00).
- **Money received voice alert** – "You have received 2500 rupees from Priya in your HDFC account, via Google Pay."
- **Debit voice alert** for every new bank debit.
- **Auto-debit detection** – UPI AutoPay, e-mandate, NACH/ECS, standing instructions, pre-debit notices, plus monthly prediction from past auto-debits.
- **Bank tabs** – HDFC, SBI, ICICI, Axis, Kotak, Bank of Baroda, IOB, Federal, PNB, Canara, Union, + 25 more banks & wallets (MobiKwik, Paytm…).
- **Insights** – monthly credit/debit, day-wise chart, category donut, top apps/merchants with brand colours, who sent you money, by bank, by account/card, 6-month trend.
- **Fraud Shield** – flags scam SMS: fake KYC/PAN, fake challans, parcel/customs fee, lottery, electricity disconnection, shortened/suspicious links.
- Voice in **English, Telugu, Hindi**. Loud mode raises volume while speaking.
- 100% offline – no internet permission, nothing leaves the phone.

## Build
Every push to `main` builds a signed APK with GitHub Actions and publishes it under **Releases**.

Tech: Kotlin, Jetpack Compose (Material 3), Android TextToSpeech, AlarmManager, SMS BroadcastReceiver. minSdk 26 (Android 8.0).
