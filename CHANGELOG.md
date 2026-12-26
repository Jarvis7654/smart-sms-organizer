# Changelog

## v3.2.0 (Play Protect & Release Hardening)
### Changed
- **Unique `applicationId` (`com.jarvis7654.smartsmsorganizer`):** Migrated away from upstream `dev.octoshrimpy.quik` so signed releases have a distinct identity for Google Play Protect appeals and Google Play distribution (requires a fresh install when upgrading from v3.1.0).
- **Hardened manifest permissions:** Removed `CALL_PHONE` (call actions safely open the system dialer via `ACTION_DIAL`), scoped `WRITE_EXTERNAL_STORAGE` to `maxSdkVersion="28"`, and removed deprecated `requestLegacyExternalStorage="true"`.
- **Widget & shortcut package compatibility:** Updated `shortcuts.xml`, `WidgetManagerImpl`, `StartActivityFromWidgetReceiver`, and `PRIVACY` so widgets and app shortcuts work cleanly with the new `applicationId`.
- **Docs:** Added Google Play Protect Enhanced Fraud Protection install guidance (ADB, Obtainium, and Play Protect appeal readiness) and fixed UTF-8 characters in `README.md`.

## v3.1.0
### Fixed
- **Sync no longer wipes organizer state:** categories, "move future SMS" rules, starred messages, drafts, and demo threads now survive a re-sync (they live only in the app database, so sync carries them over).
- **Fresh installs now organize history:** the full inbox is classified and reminders are extracted during the first sync (previously only upgraded installs got this via a database migration).
- **Auto-delete is per-message:** OTP/promo auto-delete now classifies each stale message individually instead of deleting whole threads based on the thread's latest message.
- **Backup/restore round-trips organizer state:** plain categories are exported, reminders keep their conversation links and dismissed state, restore waits for sync to finish before applying state, and re-restoring no longer duplicates messages. Backup failures no longer report success.
- **OTP extraction:** amounts like "Rs 2499" are no longer mistaken for the OTP code; un-comma'd amounts ("Rs 25000") are no longer truncated; bare balances ("Bal: 14,500") are recognised.
- **Finance Passbook:** balance-first SMS are parsed, credit-card payments are no longer counted as income, merchant names are clean ("Amazon India", not "Amazon India via"), an empty month honestly shows ₹0 instead of all-time totals, and the same bank on two SIMs stays two accounts. The passbook also scans a wider, finance-filtered window instead of the newest 400 messages.
- **Reminders:** flights with a PNR are no longer typed as trains; "due in 4 days"-style relative dates work; 24-hour times keep their hour (23:45 no longer becomes 12:45); year-less dates roll into next January; reminder notifications are checked hourly and can no longer be missed.
- **Classification:** a friend's "I'll pay you back" or "Dr. Sharma's appointment" now stays Personal; unambiguous bank signals from numeric senders still land in Transactions; TRAI `-P` promotional senders are honoured even when the promo mentions payment words.
- Deleted messages now delete their reminders; the Upcoming tab's category chips work; onboarding back-press no longer loops the tutorial; targetSdk raised to 34 with the Android 14 foreground-service type declared.
### Added
- Regression tests: `ReminderExtractorTest` (new) plus expanded classifier/finance coverage (27 tests total, up from 8).
- CI release workflow (`build-and-release.yml`) now finds `SmartSmsOrganizer-v*` artifacts instead of the old `QUIK-v*` names.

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
