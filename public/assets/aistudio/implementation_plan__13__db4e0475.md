# OT Admin Audit, Launch Checklist & Risk-Zero Plan (Main App `v1.1.14 / 46`)

মেইন অ্যাপ (`com.overtime.bd`) এখন **`v1.1.14 (versionCode 46)`**-এ OT Admin-এর হুবহু স্পেসিফিকেশন মেনে ইন্টিগ্রেটেড ও রিলিজ-বিল্ড প্রস্তুত। নিচে এখন আপনার **Firebase Console**, **OT Admin অ্যাপ**-এ কী কী চেক ও আপডেট করতে হবে, সব ঝুঁকির ১০০% সমাধান, এবং OT Admin-এর Google AI Studio-তে দেওয়ার জন্য **সরাসরি কপি-পেস্টযোগ্য প্রম্পট** দেওয়া হলো।

## User Review & Critical Reality Check

> [!IMPORTANT]
> মেইন অ্যাপের বর্তমান কোডের সাথে মিলিয়ে নিশ্চিত হওয়া দুটি গুরুত্বপূর্ণ বিষয়:

- **ভার্সন আপডেট হয়েছে:** স্পেকের পুরোনো নোটে `v1.1.12 / 44` ছিল, কিন্তু মেইন অ্যাপের আসল লাইভ ভার্সন এখন **`v1.1.14 / 46`**। তাই OT Admin-এ সব ডিফল্ট/লাইভ ভ্যালু এখন `46` অনুযায়ী সেট ও চেক করতে হবে।
- **Active বনাম Reserved ফিল্ড:** মেইন অ্যাপের এই রিলিজে `banner_ads_enabled`, `interstitial_enabled`, `ad_crisis_kill_switch`, কুলডাউন/ডেইলি-ক্যাপ/গ্রেস-ডে, মেইনটেন্যান্স ব্যানার, ৩টি ফিচার টগল (`cloud_sync`, `pdf_export`, `piece_rate`), `in_app_notices` এবং `support_links` **১০০% সক্রিয়**। কিন্তু `native_ads_enabled`, `app_open_ads_enabled`, `rewarded_ads_enabled`, `app_open_cooldown_hours`, `domain_presets`, এবং `version_control`-এর `recommended_version_code` / `review_prompt_*` ফিল্ডগুলো স্কিমায় সংরক্ষিত থাকলেও মেইন অ্যাপের বর্তমান UI-তে এখনো ব্যবহৃত হচ্ছে না—OT Admin-এ এগুলোতে **"Reserved"** লেবেল থাকা উচিত।

## 1. এখনই Firebase Console-এ যা চেক ও Publish করবেন

1. **Publish `firestore.rules` (`overtime-tracker-bd-76e60`):**
   - মেইন অ্যাপের আপডেট করা `firestore.rules` হুবহু copy করে **Firestore Database → Rules → Publish** করুন।
   - নিশ্চিত করুন `isAdmin()`-এ তিনটি শর্তই আছে: `uid == 'J51IP26d1kbXst8cf7VFe9SI4xJ2'`, `email == 'freefiremahmud072@gmail.com'`, `email_verified == true`।
   - নিশ্চিত করুন `app_config/{docId}`-এ ৫টি ডক আইডিই (`version_control`, `remote_flags`, `in_app_notices`, `support_links`, `domain_presets`) `allow get`-এ আছে এবং `allow delete: if false;` আছে।
2. **Firebase Auth যাচাই:**
   - **Authentication → Users**-এ গিয়ে দেখুন `freefiremahmud072@gmail.com`-এর UID হুবহু `J51IP26d1kbXst8cf7VFe9SI4xJ2` এবং Email Verified আছে কি না।
3. **OT Admin App Registration (SHA-1/SHA-256):**
   - Debug SHA-1 ইতিমধ্যেই যুক্ত আছে (`AD:DD:AD:0F:E5:A9:F1:8D:BE:C1:30:F2:D6:88:3A:3B:21:C5:44:56`)।
   - যদি ভবিষ্যতে OT Admin-এর **Release APK** বানান, তাহলে অবশ্যই তার release keystore-এর **SHA-1 ও SHA-256** **Project Settings → `com.overtime.bd.admin`**-এ যোগ করবেন।

## 2. OT Admin ↔ Main App সিঙ্ক আর্কিটেকচার (Current Live State)

```text
┌──────────────────────────┐        ┌──────────────────────────────────┐
│  OT Admin App            │        │  Firestore (overtime-tracker-bd) │
│  com.overtime.bd.admin   │───────▶│  app_config/version_control      │
│  UID + Verified Email    │ write  │  app_config/remote_flags         │
│  SetOptions.merge()      │ only   │  app_config/in_app_notices       │
│  History + Audit Logs    │        │  app_config/support_links        │
└──────────────────────────┘        │  app_config/domain_presets       │
                                    └────────────────┬─────────────────┘
                                                     │ one-shot .get()
                                                     │ (0 listeners, $0 Spark)
                                                     ▼
                                    ┌──────────────────────────────────┐
                                    │  Main App (com.overtime.bd)      │
                                    │  v1.1.14 / versionCode 46        │
                                    │  • version_control: 2h cooldown  │
                                    │  • other 4 docs: 4h TTL cache    │
                                    │  • 15m failure backoff + offline │
                                    └──────────────────────────────────┘
```

## 3. OT Admin অ্যাপে এখন যা যা চেক করবেন (Verification Checklist)

- **Version Control (`app_config/version_control`):**
  - `min_version_code <= 46`, `latest_version_code = 46`, `force_update = false` রাখুন *(Play Store-এ `46` সবার জন্য লাইভ হওয়ার আগে কখনোই `min_version_code = 46` বা `force_update = true` দেবেন না)*।
  - `update_url` ও `play_store_url` অবশ্যই `https://play.google.com/...` বা `market://details?id=com.overtime.bd`।
- **Remote Flags (`app_config/remote_flags`):**
  - `ads_enabled = true`, `banner_ads_enabled = true`, `interstitial_enabled = true`, `ad_crisis_kill_switch = false`।
  - `interstitial_cooldown_sec = 60` (`30..3600`), `max_interstitials_per_day = 6` (`0..100`), `new_user_ad_grace_days = 2` (`0..30`)।
  - `maintenance_mode_enabled = false`, `maintenance_banner_enabled = false`।
  - `feature_cloud_sync_enabled = true`, `feature_pdf_export_enabled = true`, `feature_piece_rate_enabled = true`।
- **In-App Notices (`app_config/in_app_notices`):**
  - সর্বোচ্চ ১০টি নোটিশ, প্রতিটি `id` ইউনিক, `cta_url` খালি অথবা `https://`, `target_max_version` ডিফল্ট `999999` (যাতে ভবিষ্যতে ভার্সন `1000+` হলেও সমস্যা না হয়), UTC ফরম্যাট `yyyy-MM-dd'T'HH:mm:ss'Z'`।
- **Support Links (`app_config/support_links`):**
  - সব URL খালি অথবা `https://`, `support_email` বৈধ ইমেইল ফরম্যাটে।
- **Spark $0 কোটা ও নিরাপত্তা:**
  - `users` মোট সংখ্যা গণনায় **শুধু `AggregateSource.SERVER` count** ব্যবহার হচ্ছে কি না (কখনো full `users` list ডাউনলোড নয়)।
  - প্রতিটি সেভে `admin_config_history` ও `admin_audit_logs` তৈরি হচ্ছে কি না এবং `admin_security/{uid}`-এ লক সক্রিয় আছে কি না।
- **লাইভ স্মোক টেস্ট (টেস্ট ফোনে):**
  1. `maintenance_banner_enabled = true` করে মেইন অ্যাপে ব্যানার দেখুন (অফলাইন/লোকাল কাজ চালু থাকে কি না যাচাই করুন) → শেষে `false` করুন।
  2. `ad_crisis_kill_switch = true` করে Banner ও Interstitial বন্ধ হয় কি না দেখুন → শেষে `false` করুন।
  3. একটি টেস্ট `in_app_notices` (`target_min_version = 46`, `target_max_version = 999999`, `dismissible = true`) দেখিয়ে Close করে নিশ্চিত করুন আবার ফিরে আসছে না → শেষে ডিলিট/ডিসেবল করুন।
  - *(নোট: মেইন অ্যাপে `remote_flags` ইত্যাদি ৪ ঘণ্টা ক্যাশ থাকে, তাই সাথে সাথে দেখতে টেস্ট ফোনে অ্যাপের Cache/Data Clear বা পুনরায় ইনস্টল করে দেখুন।)*

## 4. OT Admin সাইডের ১০০% ঝুঁকি ও সমাধান (Risk Register)

| # | ঝুঁকি | ১০০% সমাধান |
|---|---|---|
| ১ | **Premature Force Update লকআউট** | `min_version_code > published` বা `force_update=true && latest_version_code > installed` হলে OT Admin-এ রেড ওয়ার্নিং ও ২-ধাপের টাইপ-কনফার্মেশন (`UPDATE` লিখে নিশ্চিত করা)। |
| ২ | **ভুল সেভে অন্য ফিল্ড মুছে যাওয়া** | প্রতিটি `app_config/*` সেভে অবশ্যই `SetOptions.merge()` ব্যবহার এবং সেভের আগে `admin_config_history` স্ন্যাপশট + ১-ট্যাপ Rollback। |
| ৩ | **অপশনাল `cta_url` / `support_*_url`-এ অনিরাপদ লিংক** | সেভের আগেই `https://` ভ্যালিডেশন (আর `update_url`/`play_store_url`-এ শুধু `https://` বা `market://`); ইমেইলে regex ভ্যালিডেশন। |
| ৪ | **UTC সময় উল্টো বা ভুল ফরম্যাটে যাওয়া** | `start_utc > end_utc` হলে সেভ ব্লক করা এবং `DateTimePicker` থেকে সরাসরি `yyyy-MM-dd'T'HH:mm:ss'Z'` তৈরি। |
| ৫ | **Reserved ফিল্ড নিয়ে বিভ্রান্তি** | মেইন অ্যাপে এখনো অব্যবহৃত ফিল্ডগুলোতে (`native/app_open/rewarded`, `app_open_cooldown_hours`, `domain_presets`, `recommended_version_code`, `review_prompt_*`) পরিষ্কার **"Reserved (Main App future)"** ব্যাজ। |
| ৬ | **`notices_json` লিমিট / ডুপ্লিকেট ID / পুরোনো ID রিইউজ** | সর্বোচ্চ ১০টি সীমা, অটো-ইউনিক ID (`notice_<timestamp>`), আর এডিটের সময় নতুন বার্তা হলে নতুন ID তৈরির অপশন (যাতে আগে Close করা ইউজাররাও নতুন বার্তা দেখে)। |
| ৭ | **ভুল `target_max_version` (যেমন 44 আটকে থাকা)** | নতুন নোটিশে ডিফল্ট `target_min_version = 1`, `target_max_version = 999999` এবং `min <= max` চেক। |
| ৮ | **Spark $0 কোটা শেষ হওয়া** | OT Admin-এও কোনো `addSnapshotListener()` নয়; `users` গণনায় শুধু `.count().get(AggregateSource.SERVER)`। |
| ৯ | **অ্যাডমিন অ্যাকাউন্ট / PIN নিরাপত্তা** | Google Sign-In + UID (`J51IP26d1kbXst8cf7VFe9SI4xJ2`) + verified email চেক এবং প্রতিটি সেভে `admin_audit_logs` রেকর্ড। |
| ১০ | **Release Keystore Sign-In ব্যর্থতা** | Debug ও Release উভয় keystore-এর SHA-1/SHA-256 Firebase Console-এ রেজিস্টার করার রিমাইন্ডার। |
| ১১ | **মেইন অ্যাপের ক্যাশ দেরি (2h / 4h TTL) বিভ্রান্তি** | OT Admin-এর প্রতিটি পাবলিশ সফল হওয়ার পর স্পষ্ট নোট দেখাবে: *"Main App picks up `version_control` within ~2h and other flags/notices within ~4h (unless app cache is cleared)."* |
| ১২ | **ডিলিট বা স্কিমা ড্রিফট** | কোনো `app_config/*` ডকুমেন্টে Delete বাটন না রাখা এবং ৫টি ডক আইডি ও সব ফিল্ড নাম `const val`-এ লক রাখা। |

## 5. OT Admin-এর Google AI Studio-তে দেওয়ার জন্য রেডি প্রম্পট

নিচের পুরো বক্সটি কপি করে আপনার **OT Admin (`com.overtime.bd.admin`)** প্রজেক্টের Google AI Studio-তে দিন:

```text
AUDIT & HARDEN OT ADMIN APP (`com.overtime.bd.admin`) FOR 100% COMPATIBILITY WITH MAIN APP (`com.overtime.bd` v1.1.14 / versionCode 46)

Context (Verified Facts — DO NOT change these IDs):
- Firebase Project ID: overtime-tracker-bd-76e60
- Admin UID: J51IP26d1kbXst8cf7VFe9SI4xJ2
- Admin Email (verified): freefiremahmud072@gmail.com
- Main App current live version: versionCode = 46, versionName = "1.1.14"
- Free Tier: $0 Firebase Spark (ZERO addSnapshotListener(), ZERO Cloud Functions)

Do an audit first and fix ONLY gaps/risks so OT Admin is 100% safe, schema-exact, and synced with Main App:

1. EXACT `app_config/*` DOC IDs & FIELD NAMES (use `SetOptions.merge()`, NEVER delete any `app_config/*` doc, keep `updated_at` & `updated_by`):
   - `version_control`:
     * Active in Main App (2h cooldown): `min_version_code` (Int), `latest_version_code` (Int), `force_update` (Boolean), `update_url` (String), `play_store_url` (String), `update_title_<lang>`, `update_desc_<lang>`, `update_btn_text_<lang>`, `dismiss_btn_text_<lang>` (`en, bn, hi, ta, ar`).
     * Label clearly as "Reserved (not yet used by Main App UI)": `recommended_version_code`, `review_prompt_min_sessions`, `review_prompt_cooldown_days`.
     * Default safe values: `min_version_code <= 46`, `latest_version_code = 46`, `force_update = false`.
   - `remote_flags`:
     * Active in Main App (4h TTL): `ads_enabled`, `banner_ads_enabled`, `interstitial_enabled`, `ad_crisis_kill_switch`, `interstitial_cooldown_sec` (clamp `30..3600`, default `60`), `max_interstitials_per_day` (clamp `0..100`, default `6`), `new_user_ad_grace_days` (clamp `0..30`, default `2`), `maintenance_mode_enabled`, `maintenance_banner_enabled`, `maintenance_start_utc`, `maintenance_end_utc`, `maintenance_banner_text_<lang>`, `feature_cloud_sync_enabled`, `feature_pdf_export_enabled`, `feature_piece_rate_enabled`.
     * Label clearly as "Reserved (cached in Main App, future UI/ad format)": `native_ads_enabled`, `app_open_ads_enabled`, `rewarded_ads_enabled`, `app_open_cooldown_hours` (clamp `1..72`).
   - `in_app_notices`:
     * `notices_json` (JSON array string, max 10 items, unique `id`, `severity`: `"info"|"warning"|"critical"`, `enabled`, `dismissible`, `target_min_version` default `1`, `target_max_version` default `999999`, `start_utc`, `end_utc`, `titles`/`bodies` maps for `en, bn, hi, ta, ar`, `cta_label`, `cta_url`) and `active_count` (Int).
     * Provide a "Create new Notice ID" action when editing an existing notice so previously dismissed users can see major updates.
   - `support_links`:
     * `support_whatsapp_url`, `support_telegram_url`, `facebook_page_url`, `youtube_tutorial_url`, `privacy_policy_url`, `terms_url`, `faq_url`, `support_email` (all String; blank falls back to Main App defaults).
   - `domain_presets`:
     * Mark section clearly as "Synced & Reserved (cached in Main App; future entry defaults)". Keep `default_overtime_multipliers_csv`, `default_backup_reminder_days` (`1..90`), `currency_defaults_csv`, `holiday_notes_json` valid JSON.

2. MANDATORY SAFETY VALIDATIONS (Block invalid saves BEFORE writing to Firestore):
   - Force-update & maintenance guardrail: if `force_update == true` or `min_version_code > 46` or `maintenance_mode_enabled == true` or `ad_crisis_kill_switch == true` or disabling `feature_cloud_sync_enabled` / `feature_pdf_export_enabled` / `feature_piece_rate_enabled`, show a clear Diff Preview + Confirmation Dialog before saving.
   - URL safety: `cta_url` and all `support_*_url` / `privacy_policy_url` / `terms_url` / `faq_url` must be empty OR start with `https://`. `update_url` / `play_store_url` must be empty OR `https://` / `market://`.
   - Email safety: `support_email` must be empty OR valid email format.
   - Notice safety: max 10 items, no duplicate IDs, `target_min_version >= 1`, `target_max_version >= target_min_version`, strict ISO UTC (`yyyy-MM-dd'T'HH:mm:ss'Z'`), block save if `start_utc > end_utc` (also validate `maintenance_start_utc <= maintenance_end_utc`).
   - Numeric bounds: enforce exact Main App hard caps (`interstitial_cooldown_sec` 30..3600, `max_interstitials_per_day` 0..100, `app_open_cooldown_hours` 1..72, `new_user_ad_grace_days` 0..30, `default_backup_reminder_days` 1..90).
   - JSON validity: verify `notices_json` parses as a valid JSON array and `holiday_notes_json` parses as a valid JSON object.

3. SECURITY, QUOTA & AUDIT:
   - Confirm ZERO `addSnapshotListener()` across OT Admin.
   - Confirm user count uses ONLY `.count().get(AggregateSource.SERVER)` (never download full `users` collection).
   - Confirm every config publish saves an append-only rollback snapshot in `admin_config_history` and an audit entry in `admin_audit_logs`, and 1-tap rollback uses `SetOptions.merge()`.
   - Enforce admin sign-in guard: require UID == `J51IP26d1kbXst8cf7VFe9SI4xJ2` AND verified email == `freefiremahmud072@gmail.com`.
   - Never use reflection `toObject()` in any Release-minified path; use manual safe parsing.

4. POST-PUBLISH UX CLARITY:
   - After every successful save, display the propagation note: "`version_control` syncs to Main App within ~2h cooldown; `remote_flags`, `in_app_notices`, `support_links`, and `domain_presets` sync within ~4h TTL cache."
   - Include a compact Status Checklist badge inside OT Admin showing `Main App Target: v1.1.14 (46)` and read-only note reminding to register Release keystore SHA-1/SHA-256 in Firebase Console before building a signed Release APK.

5. VERIFY & REPORT:
   - Keep existing UI style and working features intact.
   - Run unit tests for all validators (URL, email, UTC window, hard caps, max-10 notices, duplicate ID, JSON validity) and verify Debug compile + Release R8 readiness.
   - Report every issue found, every fix applied, and confirm exact schema parity with zero `addSnapshotListener()` and zero `toObject()`.
```
