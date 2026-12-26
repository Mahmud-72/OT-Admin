# OT Admin ↔ Main App Firebase ইন্টিগ্রেশন পরিকল্পনা (কোনো কোড পরিবর্তন ছাড়াই)

> **বর্তমান অবস্থা:** কোনো ফাইল পরিবর্তন করা হয়নি। এই পরিকল্পনায় আগে তালিকাভুক্ত করা হয়েছে **OT Admin অ্যাপ থেকে আপনাকে ঠিক কী কী তথ্য দিতে হবে**, এরপর কীভাবে নিরাপদে ফায়ারবেসের মাধ্যমে কানেক্ট করা হবে এবং প্রতিটি ঝুঁকির ১০০% সমাধান।

---

## ১. OT Admin অ্যাপ থেকে আপনার ঠিক কী কী তথ্য দিতে হবে (Mandatory Checklist)

নিচের তথ্যগুলো আপনার পরের মেসেজে দিলে মেইন অ্যাপ ও `firestore.rules` হুবহু সেই অনুযায়ী যুক্ত করা যাবে:

1. **Admin Google Account-এর Firebase Auth UID (অবশ্যই লাগবে):**
   - ইমেইল নয়—Firebase Console → **Authentication → Users** থেকে exact `UID` দিন (একাধিক অ্যাডমিন হলে সবগুলো UID)।
   - *(নিরাপত্তা নোট: কখনোই পাসওয়ার্ড, Service Account JSON বা Private Key এখানে দেবেন না।)*
2. **OT Admin-এ ইতিমধ্যে ব্যবহৃত Collection ও Document নাম:**
   - এই মেইন অ্যাপে ইতিমধ্যেই `app_config/version_control` চালু আছে।
   - নিশ্চিত করুন আপনার OT Admin কি এই নিচের প্রস্তাবিত নামগুলো ব্যবহার করবে, নাকি আগে থেকেই আলাদা নাম (যেমন `admin_settings/...`, `config/ads`) তৈরি করা আছে:
     - `app_config/version_control` *(বিদ্যমান — ভার্সন কন্ট্রোল)*
     - `app_config/ad_control` *(নতুন — অ্যাড কন্ট্রোল)*
     - `app_config/app_status` *(নতুন — মেইনটেন্যান্স ও নোটিশ)*
3. **প্রতিটি ডকুমেন্টের Exact Field Names ও Data Types:**
   - যদি OT Admin ইতিমধ্যে তৈরি হয়ে থাকে, তবে সেখানে যে field name-গুলো ব্যবহার করেছেন (যেমন `bannerEnabled` বনাম `banner_enabled`, `cooldownSeconds` বনাম `interstitial_cooldown_sec`) তার সঠিক তালিকা দিন—যাতে একটিও অক্ষর বা টাইপ অমিল না হয়।
   - আর যদি OT Admin-এও নিচের স্কিমা বসাতে চান, শুধু **"প্রস্তাবিত স্কিমা ব্যবহার করব"** বললেই হবে।
4. **ব্যবহারিক আচরণ (৩টি ছোট সিদ্ধান্ত):**
   - **মেইনটেন্যান্স মোড চালু থাকলে:** ইউজাররা কি শুধু মেইনটেন্যান্স স্ক্রিন দেখবে, নাকি অফলাইনে নিজেদের পুরোনো ডেটা পড়তে পারবে?
   - **রিমোট অ্যাড ইউনিট ID:** ভুল বা খালি থাকলে কি অ্যাপের বর্তমান নিরাপদ Release ID-তে অটো-ফলব্যাক করবে? *(প্রস্তাবিত: হ্যাঁ)*
   - **নোটিশ ব্যানার:** ইউজার কি একবার দেখে `Close / Dismiss` করতে পারবে, নাকি নতুন `notice_id` না দেওয়া পর্যন্ত লুকানো থাকবে?
5. **আপনার নিজের Firebase Console চেকলিস্ট (এখানে শেয়ার না করলেও হবে):**
   - OT Admin অ্যাপের `package name` ও `SHA-1 / SHA-256` যেন `overtime-tracker-bd-76e60` প্রজেক্টে আলাদা Android App হিসেবে যুক্ত থাকে, যাতে অ্যাডমিন অ্যাপে Google Sign-In ঠিকভাবে কাজ করে।

---

## ২. প্রস্তাবিত Firestore Schema (`overtime-tracker-bd-76e60`)

### ক) `app_config/version_control` *(বিদ্যমান — ১০০% ব্যাকওয়ার্ড-কম্প্যাটিবল)*
বর্তমানে `AppUpdateChecker.kt` যেগুলো পড়ছে, সব অক্ষত থাকবে:
- `min_version_code` (`Number`), `latest_version_code` (`Number`), `force_update` (`Boolean`)
- `update_url` / `play_store_url` (`String`)
- ৫ ভাষায় (`en`, `bn`, `hi`, `ta`, `ar`): `update_title_<lang>`, `update_desc_<lang>`, `update_btn_text_<lang>`, `dismiss_btn_text_<lang>`
- অডিট ফিল্ড (ঐচ্ছিক): `updated_at` (`Timestamp`), `updated_by` (`String`)

### খ) `app_config/ad_control` *(নতুন)*
- `ads_master_enabled` (`Boolean`, default: `true`)
- `banner_enabled` (`Boolean`, default: `true`)
- `interstitial_enabled` (`Boolean`, default: `true`)
- `interstitial_cooldown_sec` (`Number`, সীমা: `30..3600`, default: `60`)
- `interstitial_load_timeout_sec` (`Number`, সীমা: `5..20`, default: `10`)
- `banner_ad_unit_id` (`String`, ফরম্যাট: `^ca-app-pub-[0-9]+/[0-9]+$`)
- `interstitial_ad_unit_id` (`String`, ফরম্যাট: `^ca-app-pub-[0-9]+/[0-9]+$`)
- `updated_at` (`Timestamp`), `updated_by` (`String`)

### গ) `app_config/app_status` *(নতুন)*
- `maintenance_enabled` (`Boolean`, default: `false`)
- `maintenance_allow_offline_read` (`Boolean`, default: `true`)
- `maintenance_title_<lang>` & `maintenance_msg_<lang>` (`String`, `en/bn/hi/ta/ar`)
- `notice_enabled` (`Boolean`, default: `false`)
- `notice_id` (`String`, e.g. `"notice_2026_12_01"` — পরিবর্তন করলে ইউজারকে আবার দেখাবে)
- `notice_type` (`String`: `"INFO" | "WARNING" | "UPDATE"`)
- `notice_dismissible` (`Boolean`, default: `true`)
- `notice_title_<lang>` & `notice_msg_<lang>` (`String`, `en/bn/hi/ta/ar`)
- `notice_action_url` (`String`, শুধু `https://`) & `notice_action_label_<lang>` (`String`)
- `updated_at` (`Timestamp`), `updated_by` (`String`)

---

## ৩. জিরো-ট্রাস্ট Security Rules ডিজাইন (`firestore.rules`)
- **ইউজার ডেটা ১০০% অক্ষত:** `users/{userId}/...`-এর কোনো রুল পরিবর্তন করা হবে না।
- **`app_config/{docId}` রুল:**
  - `allow get`: শুধু `docId in ['version_control', 'ad_control', 'app_status']`।
  - `allow list`: `false`।
  - `allow create, update`: শুধু `isAdmin()` (নির্দিষ্ট Admin UID allowlist + `request.auth.token.email_verified == true`) **এবং** strict field allowlist, type check, numeric range check ও Ad Unit ID regex validation!
  - `allow delete`: `false` (ভুলবশত কনফিগ ডকুমেন্ট ডিলিট হওয়া ঠেকাবে)।
- **Admin Audit Log (ঐচ্ছিক):** OT Admin-এর প্রতিটি পরিবর্তনের হিস্টোরি রাখতে চাইলে আলাদা `admin_audit_logs/{logId}` (`allow read, create: if isAdmin(); allow update, delete: if false;`) যোগ করা যাবে—সাধারণ ইউজাররা এটি কখনো পড়তে বা লিখতে পারবে না।

---

## ৪. মেইন অ্যাপে যা যা যুক্ত হবে *(তথ্য পাওয়ার পর ও অনুমোদনের পর)*
1. **`RemoteAppConfigManager` + `DataStore` ক্যাশ:**
   - ২ ঘণ্টার বদলে কনফিগ অনুযায়ী safe fetch cooldown (যেমন ৩০–৬০ মিনিট) + অ্যাপ ফোরগ্রাউন্ডে ফিরলে throttled refresh + নেটওয়ার্ক না থাকলে সর্বশেষ ক্যাশড ভ্যালু।
2. **`AdmobBanner` ও `InterstitialAdManager` কানেকশন:**
   - `ads_master_enabled`, `banner_enabled`, `interstitial_enabled` ও `interstitial_cooldown_sec` রিমোটলি প্রয়োগ হবে।
   - **রিলিজ-সেফ ID রেজোলিউশন:** Debug বিল্ডে সবসময় Google Test Ad ID থাকবে; Release বিল্ডে শুধু valid `ca-app-pub-...` রিমোট ID থাকলে সেটি নেবে, নইলে বর্তমান hardcoded নিরাপদ ID ব্যবহার করবে (`Banner: .../5740981993`, `Interstitial: .../6430017173`)।
3. **`MaintenanceGate` ও `GlobalNoticeBanner`:**
   - `ForceUpdateRequired`-এর পরেই নিরাপদ优先级 ক্রমে `MaintenanceGate` চলবে।
   - হোমের উপরে কমপ্যাক্ট ও Dismissible `GlobalNoticeBanner` দেখাবে—নিচের `AdmobBanner` বা কোনো বাটন ঢাকবে না।

---

## ৫. সম্পূর্ণ ঝুঁকি বিশ্লেষণ ও ১০০% সমাধান (Risk Register)

| # | সম্ভাব্য ঝুঁকি | প্রভাব | ১০০% সমাধান |
|---|---|---|---|
| ১ | **Unauthorized Write (হ্যাকিং ঝুঁকি)** | যেকোনো ইউজার অ্যাড বন্ধ বা ভুয়া আপডেট লিংক বসাতে পারে | `firestore.rules`-এ শুধু **Admin UID allowlist** + `email_verified == true` এবং `delete: false`। |
| ২ | **ভুল Ad Unit ID / Test ID রিলিজে যাওয়া** | আয় বন্ধ বা AdMob Invalid Traffic সাসপেনশন | Rules-এ Regex যাচাই + অ্যাপে Debug বিল্ডে hardcoded Test ID বাধ্যতামূলক + Release-এ invalid/blank/test ID এলে অটো-ফলব্যাক নিরাপদ Release ID। |
| ৩ | **ভুল করে `interstitial_cooldown_sec = 0` দেওয়া** | অতিরিক্ত অ্যাডে AdMob পলিসি লঙ্ঘন ও ইউজার বিরক্তি | Security Rules ও অ্যাপ—দুই জায়গাতেই ন্যূনতম `30` সেকেন্ড এবং সর্বোচ্চ `3600` সেকেন্ডের হার্ড ক্যাপ (clamp)। |
| ৪ | **মেইনটেন্যান্স মোড ভুল করে চালু রাখা / অফলাইন ইউজার লক** | শ্রমিকরা নিজেদের বেতন/OT হিসাব দেখতে পারবেন না | `maintenance_allow_offline_read = true` সাপোর্ট, শুধুমাত্র সার্ভার কনফিগ পেলেই মেইনটেন্যান্স চালু এবং অফলাইন/টাইমআউটে স্বাভাবিক ব্যবহার চালু রাখা। |
| ৫ | **OT Admin ও মেইন অ্যাপের field name / type অমিল** | রিমোট কনফিগ কাজ করবে না বা ক্র্যাশ হবে | `AppUpdateChecker`-এর মতো defensive parser (`Number`/`String`/`Boolean` সেফ কনভার্সন) + শেয়ার্ড ইউনিট টেস্ট। |
| ৬ | **Firestore Read Quota বেড়ে যাওয়া** | অতিরিক্ত বিল বা কোটা শেষ | `DataStore` ক্যাশ + TTL cooldown + `in-flight` গার্ড (প্রতিটি স্ক্রিন ওপেনে Firestore read হবে না)। |
| ৭ | **কনফিগ ডকুমেন্ট ডিলিট বা করাপ্ট হওয়া** | অ্যাপ ভেঙে যেতে পারে | `allow delete: if false` + অ্যাপের প্রতিটি ফিল্ডে নিরাপদ ডিফল্ট ফলব্যাক। |
| ৮ | **অননুমোদিত / `http://` ফিশিং লিংক** | Play Store পলিসি ভায়োলেশন | `update_url` ও `notice_action_url`-এ Rules ও অ্যাপ—দুই জায়গাতেই শুধু `https://` বা `market://` অনুমোদন। |
| ৯ | **নোটিশ ব্যানার `AdmobBanner` বা টপবার ঢেকে ফেলা** | অ্যাক্সিডেন্টাল অ্যাড ক্লিক (AdMob পলিসি ঝুঁকি) | নোটিশ ব্যানার শুধু স্ক্রলের ভেতরে / টপবারের নিচে আলাদা প্যাডিংয়ে রেন্ডার হবে; বটম ব্যানারের সাথে কখনোই ওভারল্যাপ করবে না। |
| ১০ | **রিলিজ বিল্ড / R8 ইস্যু** | মিনিফিকেশনের পর মডেল ফিল্ড হারানো | কোনো reflection-based `toObject()` নয়—ম্যানুয়াল `doc.get(...)` / `doc.getString(...)` ব্যবহার, ফলে R8 Full Mode-এ ১০০% নিরাপদ। |
| ১১ | **পুরোনো ইউজার ডেটা লস** | Room/Firestore ডেটা ক্ষতি | Room DB (v14), DAO, মাইগ্রেশন ও `users/{userId}` কালেকশনে কোনো পরিবর্তনই হবে না। |
| ১২ | **Google Play Console মেটাডেটা/অ্যাড পলিসি** | রিমোটলি হঠাৎ অ্যাড বিহেভিয়ার পাল্টানো | প্রতি আপডেটে `AdmobBanner` ও `Interstitial` কুলডাউন নীতি বজায় রাখা, এবং Google-এর `AdChoices`/UI স্পষ্টতা অক্ষত রাখা। |

---

## ৬. পরবর্তী ধাপ
অনুগ্রহ করে **ধাপ ১-এর তালিকা অনুযায়ী আপনার OT Admin-এর তথ্যগুলো (Admin UID, Collection/Document/Field নাম, এবং ৩টি ছোট সিদ্ধান্ত)** পাঠান। তথ্য পেলেই আমরা কোনো ঝুঁকি ছাড়াই ধাপে ধাপে, টেস্ট-গেটেড পদ্ধতিতে `firestore.rules` + মেইন অ্যাপের কানেকশন সম্পন্ন করব।
