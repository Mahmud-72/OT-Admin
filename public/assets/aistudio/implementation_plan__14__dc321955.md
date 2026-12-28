# `sync_manifest`-Gated Remote Config Plan (Rules + Smart Read)

`firestore.rules`-এ `'sync_manifest'` যোগ করে মেইন অ্যাপে **manifest-gated স্মার্ট রিড** চালু করলে প্রতিবার ৪–৫টি ডকুমেন্ট পড়ার বদলে সাধারণত শুধু **১টি ডকুমেন্ট (`app_config/sync_manifest`)** পড়া হবে—ফলে **$0 Spark ফ্রি টিয়ারের রিড খরচ ৭৫%–৮০% পর্যন্ত কমে যাবে** এবং যেকোনো কনফিগ পরিবর্তনের সাথে সাথে শুধু পরিবর্তিত ডকুমেন্টটিই ফেচ হবে।

## User Review & কোড লেখার আগে ঠিক যা যা লাগবে

> [!IMPORTANT]
> কোনো অনুমান করে ভুল স্কিমা বসাব না—কোড লেখার আগে OT Admin থেকে নিচের **৫টি তথ্য** (বা একটি ছোট স্পেক/স্যাম্পল JSON) পাঠান:

1. **`app_config/sync_manifest`-এর exact ফিল্ড নাম ও ডেটা টাইপ:**
   - প্রতিটা ডকুমেন্টের রিভিশন কীভাবে রাখা আছে? (`Long`/`Int` কাউন্টার, `String` হ্যাশ/UUID, নাকি `Timestamp`?)
   - কোনো আলাদা `schema_version`, `updated_at`, `updated_by` বা `ttl_minutes` ফিল্ড আছে কি না?
2. **কোন কোন ডকুমেন্ট `sync_manifest`-এ ট্র্যাক করা হয়?**
   - `remote_flags`, `in_app_notices`, `support_links`, `domain_presets` — এবং `version_control`-ও কি এর মধ্যে আছে?
3. **Atomic Write ও Rollback আচরণ:**
   - OT Admin কোনো ডক সেভ বা ১-ট্যাপ **Rollback** করার সময় কি একই `WriteBatch`-এ `sync_manifest` আপডেট করে, এবং Rollback-এ রিভিশন টোকেন কি **সবসময় নতুন/বড় মান** হয় (পুরোনো মানে ফিরে যায় না)?
4. **ডকুমেন্ট না থাকলে / প্রথমবার সেটআপে:**
   - OT Admin কি শুরুতে `app_config/sync_manifest` তৈরি করে, নাকি কখনো `!doc.exists()` অবস্থা থাকতে পারে?
5. **কোনো অতিরিক্ত পরিবর্তন ও ভার্সন টার্গেট:**
   - আগের স্পেকের পর `remote_flags`, `in_app_notices`, `support_links`, `domain_presets` বা `version_control`-এ কোনো নতুন ফিল্ড যোগ/পরিবর্তন হয়েছে কি না?
   - এই পরিবর্তনের সাথে `versionCode / versionName` কি `46 / 1.1.14`-ই থাকবে, নাকি নতুন ভার্সন হবে?

## 1. Architecture & Smart Read Flow

```text
┌──────────────────────────────┐      ┌───────────────────────────────────┐
│  OT Admin App                │      │  Firestore (overtime-tracker-bd)  │
│  Save / Rollback (WriteBatch)│─────▶│  1. Updated app_config/<doc>      │
│  Always bumps NEW rev token  │      │  2. app_config/sync_manifest      │
└──────────────────────────────┘      └─────────────────┬─────────────────┘
                                                        │
                                     1. One-shot .get(Source.SERVER)
                                        (ZERO snapshot listeners)
                                                        ▼
┌─────────────────────────────────────────────────────────────────────────┐
│  Main App RemoteAppConfigManager (TTL-gated + in-flight lock + backoff) │
│                                                                         │
│  • Fetch app_config/sync_manifest (1 read!)                             │
│  • If !exists / invalid / error ──▶ Safe fallback: direct fetch / cache │
│  • Compare per-doc token using STRICT EQUALITY (remote != local)        │
│    (plus 24h safety reconciliation to recover from missed bumps)        │
│      ├─ remote_flags changed?     ──▶ .get(remote_flags)                │
│      ├─ in_app_notices changed?   ──▶ .get(in_app_notices)              │
│      ├─ support_links changed?    ──▶ .get(support_links)               │
│      └─ domain_presets changed?   ──▶ .get(domain_presets)              │
│  • Save per-doc token ONLY AFTER that specific doc fetch succeeds       │
└─────────────────────────────────────────────────────────────────────────┘
```

## 2. ১০০% ঝুঁকিমুক্ত সমাধান তালিকা (Risk Register)

| # | সম্ভাব্য ঝুঁকি | প্রভাব | ১০০% সমাধান |
|---|---|---|---|
| ১ | **Rules ডিপ্লয়ের আগেই নতুন অ্যাপ চালানো** | `PERMISSION_DENIED` আসবে | প্রথমে `firestore.rules`-এ `'sync_manifest'` যুক্ত করে **Firebase Console-এ Publish** করতে হবে, তারপর নতুন মেইন অ্যাপ রিলিজ দিতে হবে। |
| ২ | **`sync_manifest` এখনো তৈরি না থাকা (`!doc.exists()`)** | অ্যাপ কখনো কনফিগ আপডেট পাবে না | `!doc.exists()` হলে নীরবে প্রচলিত ৪-ডক ডিরেক্ট ফেচে ফলব্যাক করবে এবং TTL স্ট্যাম্প করে রাখবে (রিড স্প্যাম বন্ধ)। |
| ৩ | **Partial Write বা মিসড বাম্প (Stale Cache)** | OT Admin-এ বদলালেও ইউজার পুরোনো ডেটা দেখবে | OT Admin-এ একই `WriteBatch`-এ আপডেট + মেইন অ্যাপে প্রতি **২৪ ঘণ্টায় একবার ফুল রিকনসিলিয়েশন** (যাতে কখনোই চিরস্থায়ী স্টেল না থাকে)। |
| ৪ | **Rollback-এ পুরোনো রিভিশন নম্বর ফিরে আসা** | আগে ক্যাশ থাকা ফোনে রোলব্যাক কাজ করবে না | রিভিশন নম্বর **সবসময় ক্রমবর্ধমান (`+1`)** অথবা ইউনিক টোকেন হতে হবে, এবং মেইন অ্যাপে `remoteToken != cachedToken` (strict equality) চেক থাকবে। |
| ৫ | **ডিভাইসের ঘড়ি ভুল থাকা (Clock Skew)** | আপডেট স্কিপ হতে পারে | সময় তুলনা (`remoteTime > localTime`) নয়—শুধু `!=` টোকেন তুলনা এবং `ageMs < 0` হলে নিরাপদ রিফ্রেশ। |
| ৬ | **ভুল টাইপ / R8 Minification ক্র্যাশ** | Release APK ক্র্যাশ বা স্কিপ | কোনো reflection `toObject` নয়—ম্যানুয়াল R8-safe পার্সার (`Number`/`String`/`Timestamp` → `String` টোকেন)। |
| ৭ | **ক্যাশ আংশিক নষ্ট বা মুছে যাওয়া** | টোকেন আছে কিন্তু ডকের JSON নেই | কোনো ডকের লোকাল JSON অনুপস্থিত বা করাপ্ট হলে তার টোকেন ইগনোর করে ওই ডকটি আবার ফেচ করবে; এবং **ডক সফলভাবে সেভ হওয়ার পরেই** টোকেন আপডেট হবে। |
| ৮ | **ভুল `sync_manifest` ফিল্ডে Force Update লকআউট** | `version_control` অচল বা আটকে যাওয়া | `version_control`-এর বিদ্যমান `AppUpdateChecker` নিরাপদ ফলব্যাকসহ অক্ষত থাকবে; অফলাইন/লোকাল ডেটা কখনো ব্লক হবে না। |
| ৯ | **Spark $0 কোটা ও ইন-ফ্লাইট রেস** | বেশি রিড খরচ | শূন্য realtime listener, একটি `AtomicBoolean` লক, ১৫ মিনিটের failure backoff, এবং প্রয়োজন হলে নিরাপদ ১–৪ ঘণ্টার TTL (১,০০০ DAU-তে দৈনিক মাত্র ~৬,০০০ রিড)। |
| ১০ | **কন্ট্রাক্ট টেস্ট অমিল** | CI/টেস্ট ফেইল | `firestore.rules`-এ `'sync_manifest'` যুক্ত করার সাথে সাথে `FirestoreRulesContractTest`-এ ৬টি ডক আইডি এবং `RemoteAppConfigTest`-এ manifest diff/rollback/fallback/clock-skew/corrupt-cache টেস্ট যুক্ত করা। |

## 3. বাস্তবায়নের ধাপ (স্কিমা পাওয়ার পর)

1. `firestore.rules`-এ `'sync_manifest'` যোগ করে `FirestoreRulesContractTest` আপডেট ও পাস করানো।
2. `RemoteAppConfigModels.kt`-এ exact `sync_manifest` মডেল ও R8-safe ম্যানুয়াল পার্সার যোগ করা।
3. `RemoteAppConfigManager.kt`-এ per-doc token ক্যাশ, selective fetch, missing-doc fallback ও 24h reconciliation যুক্ত করা।
4. সব এজ-কেস ইউনিট টেস্ট (`RemoteAppConfigTest`), ফুল টেস্ট সুইট, `compile_applet` এবং `:app:verifyReleaseR8Readiness` পাস করানো।
5. সবশেষে আপনাকে Firebase Console-এ `firestore.rules` Publish করার রিমাইন্ডার দেওয়া।
