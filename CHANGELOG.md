# Changelog

## v3.0.0 (Public Release)
### Added
- **Finance / Passbook Dashboard (`FinanceExtractor` + `FinanceAdapter`):** On-device aggregation of bank, card, and UPI SMS into account balance cards, monthly **Total Spent vs. Total Credited**, spending category breakdown bars, and a clickable recent transactions ledger.
- **SMS Organizer Bottom Navigation Bar:** Quick-switch bar for **Messages**, **Finance**, **Reminders**, and **Offers**.
- **Unread-Only Tab Counts & Unread Filter:** Category tabs now display unread counts, paired with a quick **Unread** filter chip in the organizer bar.
- **Full Local Organizer State Backup:** Extended offline SAF JSON backup & restore (`BackupRepositoryImpl`) to preserve **Starred messages**, **Move-to category override rules**, and **active Reminders** alongside SMS (no Google Drive required; backward-compatible with older backups).
- **Initial Onboarding Tutorial (`OnboardingActivity`):** First-launch 4-step walkthrough showcasing all organizer features with an opt-in switch to seed 8 isolated demo SMS threads & 3 demo reminders.
- **One-Tap Demo SMS Management in Settings:** Added **Settings → Tutorial & Demo Data** with **Remove Demo / Tutorial SMS** (cleans all demo threads & reminders without touching real SMS) and **Replay Feature Tutorial**.
- **Unit Tests:** Added `FinanceExtractorTest` alongside `MessageClassifierTest` in `:domain`.
- **Release Documentation & Feature Screenshots:** Added 5 UI feature screenshots under `docs/screenshots/` and refreshed `README.md`.

## v2.1.0
### Fixed
- Fixed a crash in `ReceiveSmsWorker` caused by missing `reminderRepo` injection in `InjectionWorkerFactory`.
### Added
- Indian TRAI DLT header suffix detection (`-P`, `-T`, `-S`, `-G`) and available-balance extraction in `MessageClassifier`.
- Inline 1-tap `Copy <OTP>` pill and available-balance badge on inbox rows.
- **Mute Offers & Spam** notifications toggle (enabled by default).
- Opt-in **30-day auto-delete** for unstarred, unpinned Offers & Spam threads.
- **Scheduled Local Auto-Backup** (`Off / Daily / Weekly / Monthly`) via WorkManager + last backup timestamp in Backup settings.

## v2.0.0
- Initial SMS Organizer-style overhaul: smart categories, OTP popup, Upcoming reminders tab, Starred messages, Move-to category overrides, and 24-hour OTP auto-delete.
