const FALLBACK_MANIFEST = {
  versionCode: 2,
  versionName: "1.0.1",
  apkUrl:
    "https://github.com/iyeasin722/BLACK-MESSENGER/releases/download/v1.0.1/BLACK-MESSENGER-v1.0.1.apk",
  sha256: "c92c0dd637f881b6d29567a5dd1267e973d882427ed0abf3d6103c8d1c892a0e",
  fileSizeBytes: 97264217,
  releaseTag: "v1.0.1",
  changelog: [
    "Official Telegram TDLib 1.8.70 MTProto sync & offline Room cache hydration",
    "Multi-account isolation and real TDLib media uploads",
    "Stability and performance improvements",
  ],
};

const VERSION_JSON_URL =
  "https://raw.githubusercontent.com/iyeasin722/BLACK-MESSENGER/main/version.json";

const TRANSLATIONS = {
  en: {
    navFeatures: "Features",
    navVerify: "SHA-256",
    navInstall: "Install Guide",
    navDownload: "Download APK",
    heroTitle: 'Your App.<br /><span class="accent-gradient">Telegram\'s Infrastructure.</span>',
    heroSubtitle:
      "BLACK MESSENGER is a native Jetpack Compose Android messenger powered by Telegram's official TDLib MTProto engine—featuring Keystore-encrypted multi-account isolation, instant offline Room cache hydration, and verified direct APK releases.",
    allReleasesBtn: "All GitHub Releases",
    metaVersion: "Version",
    metaSize: "APK Size",
    metaMinOs: "Requirement",
    metaPackage: "Package ID",
    specEngine: "Protocol Engine",
    specSecurity: "DB Encryption",
    specStorage: "Offline Cache",
    specUpdater: "In-App Updates",
    changelogTitle: "Release Notes",
    featuresEyebrow: "CORE ARCHITECTURE",
    featuresTitle: "Built strictly on real Telegram TDLib infrastructure",
    featuresLead:
      "Designed in Kotlin & Jetpack Compose with AMOLED obsidian aesthetics, zero mocked chat data, and verified cryptographic integrity.",
    f1Title: "Real TDLib 1.8.70 MTProto",
    f1Desc:
      "Full official Telegram authentication flow (country picker, phone number, OTP code, registration, and 2FA password recovery) directly over TDLib MTProto.",
    f2Title: "Multi-Account Keystore Isolation",
    f2Desc:
      "Switch seamlessly between multiple Telegram accounts. Each session uses isolated TDLib directories and its own Android Keystore AES-256-GCM encryption key.",
    f3Title: "Instant Offline Room Hydration",
    f3Desc:
      "Chats and message histories hydrate immediately from account-scoped Room cache tables before MTProto finishes connecting, then sync in real time.",
    f4Title: "Resumable Media & In-App Updates",
    f4Desc:
      "Direct TDLib media transfers to any chat or cloud pre-upload, plus built-in GitHub Releases update checking with automatic SHA-256 verification.",
    verifyEyebrow: "CRYPTOGRAPHIC VERIFICATION",
    verifyTitle: "Verify your downloaded APK checksum",
    verifyDesc:
      "Every official release APK is signed with the original release key and matched against its SHA-256 digest before installation.",
    copyBtn: "Copy",
    copiedBtn: "Copied",
    downloadShort: "Download",
    installEyebrow: "QUICK SETUP",
    installTitle: "How to install on Android",
    s1Title: "Download the signed APK",
    s1Desc:
      "Tap the Download button above to fetch the APK directly from GitHub Releases (no ZIP extraction needed).",
    s2Title: "Allow installation source",
    s2Desc:
      "Open the downloaded .apk file from your browser or Files app and enable Allow from this source if Android prompts you.",
    s3Title: "Sign in with Telegram",
    s3Desc:
      "Launch BLACK MESSENGER, enter your phone number and OTP code, and future releases update directly inside Settings → Updates.",
    footerTag: "Powered by Yeasin XYZ · Owner: Yeasin Ali",
  },
  bn: {
    navFeatures: "ফিচারসমূহ",
    navVerify: "SHA-256",
    navInstall: "ইনস্টল গাইড",
    navDownload: "APK ডাউনলোড",
    heroTitle: 'আপনার অ্যাপ।<br /><span class="accent-gradient">Telegram-এর শক্তিশালী নেটওয়ার্ক।</span>',
    heroSubtitle:
      "BLACK MESSENGER হলো Kotlin ও Jetpack Compose-এ তৈরি আধুনিক Android মেসেঞ্জার, যা সরাসরি অফিসিয়াল Telegram TDLib MTProto ইঞ্জিনে চলে—সাথে আছে Keystore এনক্রিপ্টেড মাল্টি-অ্যাকাউন্ট সুবিধা ও অফলাইন Room ক্যাশ।",
    allReleasesBtn: "সব GitHub Releases",
    metaVersion: "ভার্সন",
    metaSize: "APK সাইজ",
    metaMinOs: "ন্যূনতম Android",
    metaPackage: "প্যাকেজ আইডি",
    specEngine: "প্রোটোকল ইঞ্জিন",
    specSecurity: "ডাটাবেস নিরাপত্তা",
    specStorage: "অফলাইন ক্যাশ",
    specUpdater: "অ্যাপ আপডেট",
    changelogTitle: "রিলিজ নোটস",
    featuresEyebrow: "মূল আর্কিটেকচার",
    featuresTitle: "সম্পূর্ণ আসল Telegram TDLib সিস্টেমে নির্মিত",
    featuresLead:
      "AMOLED কালো ডিজাইন, রিয়েল-টাইম MTProto সিঙ্ক, এবং SHA-256 ভেরিফায়েড অফিসিয়াল APK রিলিজ।",
    f1Title: "আসল TDLib 1.8.70 MTProto",
    f1Desc:
      "কান্ট্রি কোড, ফোন নম্বর, OTP কোড, রেজিস্ট্রেশন ও 2FA পাসওয়ার্ডসহ সম্পূর্ণ অফিসিয়াল Telegram লগইন সিস্টেম।",
    f2Title: "মাল্টি-অ্যাকাউন্ট সুরক্ষা",
    f2Desc:
      "একাধিক Telegram অ্যাকাউন্ট লগইন করে সহজেই সুইচ করুন—প্রতিটি অ্যাকাউন্ট আলাদা ফোল্ডার ও Android Keystore AES-256-GCM কী দিয়ে সুরক্ষিত।",
    f3Title: "তাৎক্ষণিক অফলাইন Room ক্যাশ",
    f3Desc:
      "নেটওয়ার্ক কানেক্ট হওয়ার আগেই সংরক্ষিত চ্যাট ও মেসেজ দেখাবে এবং কানেক্ট হওয়া মাত্র রিয়েল-টাইমে আপডেট হবে।",
    f4Title: "সরাসরি মিডিয়া আপলোড ও অটো-আপডেট",
    f4Desc:
      "যেকোনো Telegram চ্যাটে সরাসরি মিডিয়া ও ফাইল আপলোড এবং GitHub Releases থেকে নিরাপদ SHA-256 যাচাইকৃত ইন-অ্যাপ আপডেট।",
    verifyEyebrow: "নিরাপত্তা যাচাই",
    verifyTitle: "ডাউনলোড করা APK-এর SHA-256 চেকসাম",
    verifyDesc:
      "প্রতিটি অফিসিয়াল রিলিজ APK মূল কী দিয়ে সাইন করা এবং ইনস্টলের আগে SHA-256 হ্যাশ দিয়ে যাচাই করা যায়।",
    copyBtn: "কপি করুন",
    copiedBtn: "কপি হয়েছে",
    downloadShort: "ডাউনলোড",
    installEyebrow: "সহজ সেটআপ",
    installTitle: "Android ফোনে যেভাবে ইনস্টল করবেন",
    s1Title: "সরাসরি APK ডাউনলোড করুন",
    s1Desc:
      "উপরের Download বাটনে ক্লিক করলে GitHub Releases থেকে কোনো ZIP ছাড়াই সরাসরি .apk ফাইল ডাউনলোড হবে।",
    s2Title: "ইনস্টল পারমিশন দিন",
    s2Desc:
      "ডাউনলোড শেষ হলে .apk ফাইলে ট্যাপ করুন এবং প্রয়োজন হলে Allow from this source চালু করে Install করুন।",
    s3Title: "Telegram দিয়ে লগইন করুন",
    s3Desc:
      "অ্যাপ ওপেন করে ফোন নম্বর ও OTP দিয়ে লগইন করুন; পরবর্তী ভার্সনগুলো অ্যাপের Settings → Updates থেকেই আপডেট হবে।",
    footerTag: "Powered by Yeasin XYZ · নির্মাতা: Yeasin Ali",
  },
};

let currentLang = "en";

function formatMb(bytes) {
  if (!bytes || bytes <= 0) return "—";
  return `${(bytes / (1024 * 1024)).toFixed(2)} MB`;
}

function applyManifest(manifest) {
  if (!manifest || !manifest.apkUrl) return;

  const tag = manifest.releaseTag || `v${manifest.versionName}`;
  const fileName = manifest.apkUrl.split("/").pop() || `BLACK-MESSENGER-${tag}.apk`;

  document.getElementById("releaseBadgeText").textContent =
    `Official Release ${tag} · TDLib 1.8.70`;
  document.getElementById("heroDownloadLabel").textContent = `Download ${fileName}`;
  document.getElementById("metaVersionValue").textContent =
    `${tag} (build ${manifest.versionCode})`;
  document.getElementById("metaSizeValue").textContent = formatMb(manifest.fileSizeBytes);
  document.getElementById("cardTagValue").textContent = tag;
  document.getElementById("changelogTag").textContent = tag;
  document.getElementById("sha256Value").textContent = manifest.sha256 || "Pending";
  document.getElementById("directUrlValue").textContent = manifest.apkUrl;

  ["navDownloadBtn", "heroDownloadBtn", "verifyDownloadBtn"].forEach((id) => {
    const el = document.getElementById(id);
    if (el) el.setAttribute("href", manifest.apkUrl);
  });

  if (Array.isArray(manifest.changelog) && manifest.changelog.length > 0) {
    const list = document.getElementById("changelogList");
    list.replaceChildren();
    manifest.changelog.forEach((line) => {
      const li = document.createElement("li");
      li.textContent = String(line);
      list.appendChild(li);
    });
  }
}

function applyLanguage(lang) {
  currentLang = lang;
  const dict = TRANSLATIONS[lang];
  document.querySelectorAll("[data-i18n]").forEach((el) => {
    const key = el.getAttribute("data-i18n");
    if (!dict[key]) return;
    if (key === "heroTitle") {
      el.innerHTML = dict[key];
    } else {
      el.textContent = dict[key];
    }
  });
  document.getElementById("langToggle").textContent = lang === "en" ? "বাংলা" : "English";
}

async function loadLatestManifest() {
  applyManifest(FALLBACK_MANIFEST);
  try {
    const response = await fetch(VERSION_JSON_URL, { cache: "no-store" });
    if (!response.ok) return;
    const live = await response.json();
    if (live && typeof live.apkUrl === "string" && live.apkUrl.startsWith("https://")) {
      applyManifest(live);
    }
  } catch {
    // Keep verified fallback manifest when offline or rate-limited
  }
}

document.getElementById("langToggle").addEventListener("click", () => {
  applyLanguage(currentLang === "en" ? "bn" : "en");
});

document.getElementById("copyShaBtn").addEventListener("click", async () => {
  const hash = document.getElementById("sha256Value").textContent.trim();
  const btn = document.getElementById("copyShaBtn");
  try {
    await navigator.clipboard.writeText(hash);
    btn.textContent = TRANSLATIONS[currentLang].copiedBtn;
    setTimeout(() => {
      btn.textContent = TRANSLATIONS[currentLang].copyBtn;
    }, 1800);
  } catch {
    // Clipboard blocked
  }
});

applyLanguage("en");
loadLatestManifest();
