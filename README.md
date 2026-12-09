# Smart SMS Organizer

**An open-source, 100% offline Android SMS organizer inspired by Microsoft SMS Organizer** â€” built on top of [QUIK](https://github.com/octoshrimpy/quik) / QKSMS (GPLv3).

Smart SMS Organizer automatically sorts your inbox into **Personal, Transactions, OTP, Offers, and Spam**, tracks your **bank balances & monthly spending** in an on-device Finance Passbook, extracts **upcoming bills, flights, and deliveries**, lets you copy OTPs in one tap, and backs up your full organizer state locally â€” **with zero cloud accounts, zero telemetry, and no internet permission required**.

---

## Feature Showcase

<table>
  <tr>
    <td align="center" width="33%">
      <img src="docs/screenshots/smart-inbox-otp.svg" alt="Smart Inbox & Inline OTP Copy" width="240" /><br />
      <b>Smart Inbox &amp; Inline OTP Copy</b><br />
      <sub>Unread category tabs, inline Copy OTP pill, balance badges &amp; Unread filter</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/screenshots/finance-passbook.svg" alt="Finance Passbook Dashboard" width="240" /><br />
      <b>Finance Passbook</b><br />
      <sub>Monthly Spent vs. Credited, spending breakdown &amp; bank account balances</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/screenshots/upcoming-reminders.svg" alt="Upcoming Reminders" width="240" /><br />
      <b>Upcoming Reminders</b><br />
      <sub>Auto-extracted bills, flights, trains &amp; order deliveries</sub>
    </td>
  </tr>
  <tr>
    <td align="center" colspan="1">
      <img src="docs/screenshots/otp-popup-backup.svg" alt="OTP Popup & Scheduled Local Backup" width="240" /><br />
      <b>OTP Popup &amp; Local Auto-Backup</b><br />
      <sub>Floating 1-tap OTP popup + scheduled offline JSON backups</sub>
    </td>
    <td align="center" colspan="2">
      <img src="docs/screenshots/onboarding-demo.svg" alt="Guided Tutorial & Removable Demo SMS" width="240" /><br />
      <b>First-Launch Tutorial &amp; Demo SMS</b><br />
      <sub>Explore every feature with isolated demo SMS â€” removable in 1 tap from Settings</sub>
    </td>
  </tr>
</table>

---

## Key Features (v3.1.0)

| Feature | Description |
| --- | --- |
| **Smart Auto-Organized Inbox** | Automatically classifies incoming SMS on-device into **Personal**, **Transactions**, **OTP**, **Offers**, and **Spam** â€” including Indian TRAI DLT header detection (`-P`, `-T`, `-S`, `-G`). |
| **Bottom Navigation & Unread Filter** | Quick-switch bottom bar (**Messages / Finance / Reminders / Offers**), unread-only badges on category tabs, and a 1-tap **Unread** filter toggle. |
| **Finance / Passbook Dashboard** | Aggregates bank, card, and UPI SMS on-device into account balance cards (`HDFC Bank â€¢â€¢4821`, `SBI â€¢â€¢9104`, etc.), monthly **Total Spent vs. Total Credited**, category spending bars, and a clickable transactions ledger. |
| **One-Tap OTP Copy & Floating Popup** | Inline `Copy <OTP>` pill directly on inbox rows, floating OTP popup on arrival, and optional **24-hour auto-delete** for expired OTPs. |
| **Upcoming Reminders** | Automatically extracts bill due dates, flights, trains, buses, appointments, and order deliveries into reminder cards â€” plus manual custom reminders. |
| **Smart Inbox Hygiene** | Silence notifications for **Offers & Spam** (muted by default) and optionally auto-delete unstarred promotional & spam threads older than **30 days**. |
| **Move-to Category Rules** | Long-press any conversation â†’ **Move to Category** with an option to remember the rule for all future SMS from that sender. |
| **Scheduled Local JSON Backup** | Automatic **Daily / Weekly / Monthly** offline backups to your chosen local Storage Access Framework (SAF) folder â€” preserving **SMS messages, Starred messages, Move-to category rules, and active Reminders**. No cloud or Google Drive required. |
| **First-Launch Tutorial & Demo SMS** | Guided 4-step walkthrough with optional isolated demo SMS (stored only in app Realm â€” never modifies your device SMS database). Remove or reload demo SMS anytime from **Settings â†’ Tutorial & Demo Data**. |

---

## Installation

1. Download **`SmartSmsOrganizer-v3.1.0-release.apk`** from the latest [GitHub Release](https://github.com/Jarvis7654/smart-sms-organizer/releases).
2. Enable **Install unknown apps** for your browser or file manager if prompted by Android.
3. Open **Smart SMS Organizer** â€” complete the quick 4-step tutorial (toggle **Load sample tutorial SMS** ON if you want to preview every feature immediately).
4. Set **Smart SMS Organizer** as your default SMS app when ready to organize your real messages.
5. Remove the tutorial messages anytime via **Settings â†’ Tutorial & Demo Data â†’ Remove Demo / Tutorial SMS**.

---

## Privacy & Permissions

- **100% Offline:** The `INTERNET` permission is commented out in `AndroidManifest.xml`. Your SMS, OTPs, and financial summaries **never leave your device**.
- **Isolated Demo Data:** Sample tutorial messages use synthetic local Realm IDs and never touch Android's system `Telephony.Sms` database.
- **Standard SMS Permissions:** `READ_SMS`, `RECEIVE_SMS`, `SEND_SMS`, `READ_CONTACTS` (for sender names), and `POST_NOTIFICATIONS` (for personal & reminder alerts).

---

## Building from Source

Requirements: **JDK 17** and **Android SDK 34** (`platforms;android-34`, `build-tools;34.0.0`).

```bash
git clone https://github.com/Jarvis7654/smart-sms-organizer.git
cd smart-sms-organizer
./gradlew :domain:test :presentation:assembleDebug
```

The debug APK is generated at:
`presentation/build/outputs/apk/debug/SmartSmsOrganizer-v3.1.0-release.apk`

---

## License & Credits

Licensed under the **GNU General Public License v3.0 (GPLv3)** â€” see [LICENSE](LICENSE).
Based on [QUIK](https://github.com/octoshrimpy/quik) and [QKSMS](https://github.com/moezbhatti/qksms).
