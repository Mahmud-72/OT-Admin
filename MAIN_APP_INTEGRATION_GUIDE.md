# OT Admin → Main App (`com.overtime.bd`) Integration Prompt Pack

Use these exact prompts inside your **Overtime Tracker BD (`com.overtime.bd`)** project in **Google AI Studio Build** — no manual Kotlin copy-pasting required.

---

## Step 1: Publish Updated Firestore Rules First
Open **Firebase Console → Project `overtime-tracker-bd-76e60` → Firestore Database → Rules**, update `match /app_config/{docId}` as shown below (or paste the full `/firestore.rules` file), and click **Publish**:

```rules
match /app_config/{docId} {
  allow get: if docId in ['version_control', 'remote_flags'] || isAdmin();
  allow list, create, update: if isAdmin();
  allow delete: if false;
}
```
*(When you later run Prompt 2, expand the list to `['version_control', 'remote_flags', 'in_app_notices', 'support_links', 'domain_presets']`.)*

---

## Step 2: Prompt 1 — Remote Flags & Ad Kill-Switch (Phase 1)
Copy and paste this into your **Main App** Google AI Studio Build chat:

```text
I have a separate companion admin app called "OT Admin" connected to the same Firebase project (Spark $0 free tier). Please connect this main app safely to Firestore document `app_config/remote_flags` so I can remotely control ads, maintenance banners, and feature flags WITHOUT changing or breaking any existing user data, overtime calculations, or `app_config/version_control` logic.

STRICT SAFETY & $0 SPARK FREE-TIER RULES:
1. Do NOT use `addSnapshotListener()` anywhere. Fetch `app_config/remote_flags` with a single `.get()` call ONLY when the local cache is older than 4 hours (TTL = 4 hours).
2. Store the fetched flags locally (using our existing SharedPreferences or DataStore pattern) with a `last_fetch_ms` timestamp.
3. Offline-first & fail-safe: On app launch, immediately read from local cache/safe defaults so the app never blocks or crashes offline or on `PERMISSION_DENIED`/network errors.
4. Do NOT touch or modify any of the 9 private `users/{userId}` subcollections or local user records.
5. Keep `app_config/version_control` working exactly as before.

EXACT FIRESTORE DOCUMENT & FIELD NAMES (`app_config/remote_flags`):
- `ads_enabled` (Boolean, default true)
- `banner_ads_enabled` (Boolean, default true)
- `interstitial_enabled` (Boolean, default true)
- `native_ads_enabled` (Boolean, default false)
- `app_open_ads_enabled` (Boolean, default false)
- `rewarded_ads_enabled` (Boolean, default false)
- `ad_crisis_kill_switch` (Boolean, default false)
- `interstitial_cooldown_sec` (Int, default 60, enforce minimum 30 seconds in code)
- `max_interstitials_per_day` (Int, default 6, clamp 0..100)
- `app_open_cooldown_hours` (Int, default 4, clamp 1..72)
- `new_user_ad_grace_days` (Int, default 2, clamp 0..30)
- `maintenance_mode_enabled` (Boolean, default false)
- `maintenance_banner_enabled` (Boolean, default false)
- `maintenance_start_utc` (String, optional ISO UTC)
- `maintenance_end_utc` (String, optional ISO UTC)
- `maintenance_banner_text_en`, `maintenance_banner_text_bn`, `maintenance_banner_text_hi`, `maintenance_banner_text_ta`, `maintenance_banner_text_ar` (String)
- `feature_cloud_sync_enabled` (Boolean, default true)
- `feature_pdf_export_enabled` (Boolean, default true)
- `feature_piece_rate_enabled` (Boolean, default true)

REQUIRED BEHAVIOR IN THE MAIN APP:
1. Create a `RemoteFlagsManager` that parses all fields safely (`as? Boolean ?: default`, `as? Number`) with try/catch fallback to cached/default values.
2. Wire an Ad Guard helper in front of ALL existing AdMob load/show calls:
   - If `ad_crisis_kill_switch == true` OR `ads_enabled == false`, immediately skip loading/showing ALL ad formats.
   - Respect each format toggle (`banner_ads_enabled`, `interstitial_enabled`, `native_ads_enabled`, `app_open_ads_enabled`, `rewarded_ads_enabled`).
   - Enforce `new_user_ad_grace_days` (using package `firstInstallTime`), `interstitial_cooldown_sec` (min 30s), `max_interstitials_per_day` (tracked per local date), and `app_open_cooldown_hours`.
3. Wire Feature Toggles safely (never delete or hide existing saved user data):
   - When `feature_cloud_sync_enabled == false`, pause background/manual cloud sync triggers and show a short localized notice while keeping all local entries working.
   - When `feature_pdf_export_enabled == false`, disable/guard the PDF export action with a short localized maintenance message.
   - When `feature_piece_rate_enabled == false`, prevent creating new piece-rate entries with a short notice, while keeping existing saved piece-rate history viewable.
4. Wire the Maintenance Banner on the Home screen:
   - When `maintenance_banner_enabled == true`, display a dismissible/non-blocking warning banner using the user's current language (`en/bn/hi/ta/ar`, falling back to `en`) with proper RTL layout for Arabic (`ar`).
   - Never block local overtime logging even if `maintenance_mode_enabled == true` (only show a prominent notice that cloud services are under maintenance).
5. Build and verify that the project compiles cleanly with zero errors, and report which screens/managers were updated.
```

---

## Step 3: Prompt 2 — Optional Phase 2 Hooks (Notices, Support Links, Presets)
First update Firestore Rules `allow get:` to include `'in_app_notices', 'support_links', 'domain_presets'`, then paste this into your **Main App** chat:

```text
Now connect the remaining 3 optional OT Admin documents using the exact same 4-hour local cache and fail-safe `get()` pattern (zero `addSnapshotListener()` calls, offline-first, never break existing features or user data):

1. `app_config/in_app_notices`:
   - Read field `notices_json` (JSON array string, max 10 items).
   - Each item has: `id`, `severity` (`info`/`warning`/`critical`), `enabled` (Boolean), `dismissible` (Boolean), `target_min_version` (Int), `target_max_version` (Int), `start_utc`, `end_utc`, `titles` (object with en/bn/hi/ta/ar), `bodies` (object with en/bn/hi/ta/ar), `cta_label`, `cta_url`.
   - Show enabled notices matching the app's `versionCode` cleanly on the Home screen or a Notices dialog with proper RTL support for `ar`. Validate `cta_url` starts with `https://` before opening.

2. `app_config/support_links`:
   - Fields: `support_whatsapp_url`, `support_telegram_url`, `facebook_page_url`, `youtube_tutorial_url`, `privacy_policy_url`, `terms_url`, `faq_url`, `support_email`.
   - Use these remote values in our Settings/Help/About screen whenever non-empty (and starting with `https://` for URLs), falling back cleanly to our existing hardcoded defaults when blank or offline.

3. `app_config/domain_presets`:
   - Fields: `default_overtime_multipliers_csv` (e.g. "1.5, 2.0, 2.5"), `default_backup_reminder_days` (Int, 1..90), `currency_defaults_csv`, `holiday_notes_json`.
   - Use only as default suggestions/presets for new entries without modifying any existing user records or calculations.

Verify the project compiles cleanly and summarize all changes.
```

---

## Step 4: Prompt 3 — Final Safety & Quota Audit (Before Play Store Release)
Paste this after Prompt 1 (and Prompt 2, if used):

```text
Please audit the OT Admin integration we just added and confirm:
1. There are ZERO `addSnapshotListener()` calls anywhere on `app_config/*`.
2. Every remote config fetch uses a 4-hour local cache TTL and fails silently without crashing if offline or denied by Firestore rules.
3. All `app_config/remote_flags` field names match OT Admin exactly, and `interstitial_cooldown_sec` is clamped to at least 30 seconds.
4. No existing user data, overtime/salary formulas, or private `users/{userId}` subcollections were altered.
5. `ad_crisis_kill_switch = true` stops ALL ad requests immediately.
6. Local overtime entry stays accessible even during maintenance mode.
Report the audit result concisely and fix any issue found.
```

---

## Step 5: Test & Safe Rollout Checklist
1. Install the newly built Main App APK on a test phone.
2. In **OT Admin → Controls → Flags & Ads**, toggle `maintenance_banner_enabled = true`, add a Bangla message, review diff, and publish.
3. Restart the test Main App (or clear its app storage) and verify the banner appears.
4. Test `ad_crisis_kill_switch = true` and verify all ads stop.
5. Reset both flags back to `false` in OT Admin before rolling out to production.
6. Release on Play Console using **10%–20% Staged Rollout** first, check Crash-Free % and Spark daily reads, then increase to 100%.
