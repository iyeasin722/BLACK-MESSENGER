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
const GITHUB_LATEST_RELEASE_URL =
  "https://api.github.com/repos/iyeasin722/BLACK-MESSENGER/releases/latest";
const ALLOWED_APK_PREFIX =
  "https://github.com/iyeasin722/BLACK-MESSENGER/releases/download/";

const TRANSLATIONS = {
  en: {
    navFeatures: "Features",
    navVerify: "SHA-256",
    navInstall: "Install Guide",
    navDownload: "1-Click APK",
    heroTitleLead: "Your App.",
    heroTitleAccent: "Telegram's Infrastructure.",
    heroSubtitle:
      "BLACK MESSENGER is a native Jetpack Compose Android messenger powered by Telegram's official TDLib 1.8.70 MTProto engine—featuring full photo/video/GIF viewing, Secret Chats, Groups & Channels, Keystore multi-account isolation, and 1-click verified APK downloads.",
    allReleasesBtn: "GitHub Releases",
    retryDownload: "Retry",
    toastTitle: "APK Download Started!",
    toastDesc:
      "Check your browser notifications. If Google Play Protect asks, tap More details → Install anyway.",
    trustSigned: "✓ Signed Release APK",
    trustNoZip: "✓ Direct .apk (No ZIP)",
    trustPlayProtect: "✓ Play Protect Safe Tip Included",
    metaVersion: "Version",
    metaSize: "APK Size",
    metaMinOs: "Requirement",
    metaPackage: "Package ID",
    tabChats: "Chats",
    tabMedia: "Media Viewer",
    tabSpecs: "Specs & Notes",
    previewSavedTitle: "Saved Messages",
    previewSavedSub: "Photo, video & cloud files synced via MTProto",
    previewGroupSub: "Group · Tap replies & pinned messages to jump",
    previewSecretTitle: "Secret Chat · E2EE",
    previewSecretSub: "Direct TDLib end-to-end encrypted chat",
    previewChannelSub: "Channel · Verified APK release notifications",
    previewChatsFooter: "Includes Folders, Unread Filter, Archive & Multi-Account Switcher",
    previewSaveChip: "Save / Share",
    previewMediaTitle: "In-App Photo & Full-Screen Video Player",
    previewMediaSub: "Pinch-to-zoom images, ExoPlayer video/GIF playback, voice notes & stickers.",
    specEngine: "Protocol Engine",
    specSecurity: "DB Encryption",
    specStorage: "Offline Cache",
    specUpdater: "In-App Updates",
    changelogTitle: "Release Notes",
    featuresEyebrow: "CORE ARCHITECTURE",
    featuresTitle: "Complete Telegram experience on genuine TDLib MTProto",
    featuresLead:
      "Built in Kotlin & Jetpack Compose with AMOLED obsidian & light/dark theme switching, real media playback, and cryptographic integrity.",
    f1Title: "Real TDLib 1.8.70 MTProto & Chats",
    f1Desc:
      "Full Telegram login (country code, phone, OTP, 2FA), Saved Messages, Secret Chats, Groups & Channels creation, Mark Read/Unread, and tap-to-scroll replies.",
    f2Title: "In-App Photo, Video, GIF & Voice",
    f2Desc:
      "Watch Telegram videos and GIFs full-screen, zoom photos, play voice notes & video circles, view stickers/polls/locations, and save media straight to Gallery.",
    f3Title: "Multi-Account Keystore Isolation",
    f3Desc:
      "Add and switch multiple Telegram accounts with isolated TDLib directories, Room offline cache tables, and Android Keystore AES-256-GCM encryption.",
    f4Title: "1-Click Release & SHA-256 Auto-Update",
    f4Desc:
      "Download signed .apk builds directly from GitHub Releases—with built-in SHA-256 checksum verification and one-tap updates inside Settings → Updates.",
    verifyEyebrow: "CRYPTOGRAPHIC VERIFICATION",
    verifyTitle: "Verify your downloaded APK checksum",
    verifyDesc:
      "Every official release APK is signed with the original release key and checked against its SHA-256 digest before installation.",
    shareBtn: "Share Download Page",
    sharedBtn: "Link Copied",
    copyBtn: "Copy",
    copyLinkBtn: "Copy Link",
    copiedBtn: "Copied",
    downloadShort: "Download",
    installEyebrow: "QUICK SETUP",
    installTitle: "How to install on Android (Play Protect & Troubleshooting)",
    installLead:
      "Follow these 4 quick steps for a smooth installation without Play Store prompts blocking your APK.",
    s1Title: "1-Click Download APK",
    s1Desc:
      "Tap any Download button on this page to get the signed .apk file directly from GitHub Releases—no ZIP extraction required.",
    s2Title: "Allow Installation Source",
    s2Desc:
      "Open the downloaded .apk from Chrome or Files, then enable Allow from this source if Android asks for permission.",
    s3Title: "Google Play Protect Prompt",
    s3Desc:
      'If Google Play Protect shows a warning dialog, tap More details → Install anyway. If you see "App not installed", uninstall any older debug/test build first.',
    s4Title: "Sign In with Telegram",
    s4Desc:
      "Launch BLACK MESSENGER, sign in with your phone number and OTP code, and get future updates inside Settings → Updates.",
    mobileDownloadCta: "1-Click Download",
    footerTag: "Powered by Yeasin XYZ · Owner: Yeasin Ali",
    badgePrefix: "Official Release",
    heroBtnTitle: "1-Click Download APK",
    heroBtnSubPrefix: "Direct signed .apk",
    heroBtnSubSuffix: "No ZIP",
  },
  bn: {
    navFeatures: "ফিচারসমূহ",
    navVerify: "SHA-256",
    navInstall: "ইনস্টল গাইড",
    navDownload: "১-ক্লিক APK",
    heroTitleLead: "আপনার অ্যাপ।",
    heroTitleAccent: "Telegram-এর আসল নেটওয়ার্ক।",
    heroSubtitle:
      "BLACK MESSENGER হলো Kotlin ও Jetpack Compose-এ তৈরি আধুনিক Android মেসেঞ্জার, যা অফিসিয়াল Telegram TDLib 1.8.70 MTProto ইঞ্জিনে চলে—সাথে আছে ছবি/ভিডিও/GIF ভিউয়ার, Secret Chat, Group/Channel ও ১-ক্লিকে আসল APK ডাউনলোড।",
    allReleasesBtn: "GitHub Releases",
    retryDownload: "আবার চেষ্টা",
    toastTitle: "APK ডাউনলোড শুরু হয়েছে!",
    toastDesc:
      "ব্রাউজারের ডাউনলোড নোটিফিকেশন দেখুন। Google Play Protect সতর্কতা দেখালে More details → Install anyway চাপুন।",
    trustSigned: "✓ সাইন করা অফিসিয়াল APK",
    trustNoZip: "✓ সরাসরি .apk (ZIP নয়)",
    trustPlayProtect: "✓ Play Protect গাইড যুক্ত",
    metaVersion: "ভার্সন",
    metaSize: "APK সাইজ",
    metaMinOs: "ন্যূনতম Android",
    metaPackage: "প্যাকেজ আইডি",
    tabChats: "চ্যাটস",
    tabMedia: "মিডিয়া ভিউয়ার",
    tabSpecs: "স্পেকস ও নোট",
    previewSavedTitle: "Saved Messages",
    previewSavedSub: "ছবি, ভিডিও ও ক্লাউড ফাইল MTProto-তে সিঙ্ক",
    previewGroupSub: "গ্রুপ · রিপ্লাই বা পিন করা মেসেজে ট্যাপ করলে জাম্প করবে",
    previewSecretTitle: "Secret Chat · E2EE",
    previewSecretSub: "সরাসরি TDLib এন্ড-টু-এন্ড এনক্রিপ্টেড চ্যাট",
    previewChannelSub: "চ্যানেল · অফিসিয়াল APK আপডেট নোটিফিকেশন",
    previewChatsFooter: "ফোল্ডার, Unread ফিল্টার, আর্কাইভ ও মাল্টি-অ্যাকাউন্ট সুইচার",
    previewSaveChip: "সেভ / শেয়ার",
    previewMediaTitle: "ইন-অ্যাপ ফটো ও ফুল-স্ক্রিন ভিডিও প্লেয়ার",
    previewMediaSub: "জুম ফটো, ExoPlayer ভিডিও/GIF প্লেব্যাক, ভয়েস নোট ও স্টিকার।",
    specEngine: "প্রোটোকল ইঞ্জিন",
    specSecurity: "ডাটাবেস নিরাপত্তা",
    specStorage: "অফলাইন ক্যাশ",
    specUpdater: "অ্যাপ আপডেট",
    changelogTitle: "রিলিজ নোটস",
    featuresEyebrow: "মূল আর্কিটেকচার",
    featuresTitle: "সম্পূর্ণ Telegram অভিজ্ঞতা — আসল TDLib MTProto-তে নির্মিত",
    featuresLead:
      "AMOLED কালো ও লাইট/ডার্ক থিম, রিয়েল-টাইম মিডিয়া প্লেব্যাক এবং SHA-256 যাচাইকৃত অফিসিয়াল APK রিলিজ।",
    f1Title: "আসল TDLib 1.8.70 MTProto ও চ্যাট",
    f1Desc:
      "ফোন নম্বর, OTP ও 2FA লগইন, Saved Messages, Secret Chat, Group ও Channel তৈরি, Mark Read/Unread এবং ট্যাপ-টু-স্ক্রল রিপ্লাই।",
    f2Title: "ইন-অ্যাপ ফটো, ভিডিও, GIF ও ভয়েস",
    f2Desc:
      "অ্যাপের ভেতরেই Telegram-এর ছবি জুম করুন, ফুল-স্ক্রিন ভিডিও ও GIF দেখুন, ভয়েস নোট ও স্টিকার চালান এবং গ্যালারিতে সেভ করুন।",
    f3Title: "মাল্টি-অ্যাকাউন্ট Keystore সুরক্ষা",
    f3Desc:
      "একাধিক Telegram অ্যাকাউন্ট লগইন করে সহজেই সুইচ করুন—প্রতিটি সেশন আলাদা ফোল্ডার ও AES-256-GCM কী দিয়ে সুরক্ষিত।",
    f4Title: "১-ক্লিক ডাউনলোড ও SHA-256 অটো-আপডেট",
    f4Desc:
      "GitHub Releases থেকে সরাসরি সাইন করা .apk ডাউনলোড করুন—সাথে থাকছে Settings → Updates-এ ওয়ান-ট্যাপ ইন-অ্যাপ আপডেট।",
    verifyEyebrow: "নিরাপত্তা যাচাই",
    verifyTitle: "ডাউনলোড করা APK-এর SHA-256 চেকসাম",
    verifyDesc:
      "প্রতিটি অফিসিয়াল রিলিজ APK মূল রিলিজ কী দিয়ে সাইন করা এবং ইনস্টলের আগে SHA-256 দিয়ে যাচাই করা যায়।",
    shareBtn: "ডাউনলোড পেজ শেয়ার করুন",
    sharedBtn: "লিংক কপি হয়েছে",
    copyBtn: "কপি",
    copyLinkBtn: "লিংক কপি",
    copiedBtn: "কপি হয়েছে",
    downloadShort: "ডাউনলোড",
    installEyebrow: "সহজ সেটআপ",
    installTitle: "Android ফোনে ইনস্টল ও Play Protect সমাধান",
    installLead:
      "কোনো ঝামেলা ছাড়া APK ইনস্টল করতে নিচের ৪টি সহজ ধাপ অনুসরণ করুন।",
    s1Title: "১-ক্লিকে APK ডাউনলোড করুন",
    s1Desc:
      "এই পেজের যেকোনো ডাউনলোড বাটনে ট্যাপ করলে GitHub Releases থেকে সরাসরি .apk ফাইল ডাউনলোড হবে—কোনো ZIP আনজিপ করতে হবে না।",
    s2Title: "ইনস্টল পারমিশন দিন",
    s2Desc:
      "ডাউনলোড শেষ হলে .apk ফাইলে ট্যাপ করুন এবং ব্রাউজার চাইলে Allow from this source চালু করে দিন।",
    s3Title: "Google Play Protect সতর্কতা সমাধান",
    s3Desc:
      'ইনস্টলের সময় Play Protect সতর্কতা দেখালে More details → Install anyway চাপুন। "App not installed" দেখালে আগের পুরোনো/ডিবাগ অ্যাপটি আগে আনইনস্টল করুন।',
    s4Title: "Telegram দিয়ে লগইন করুন",
    s4Desc:
      "অ্যাপ ওপেন করে ফোন নম্বর ও OTP দিয়ে লগইন করুন; পরবর্তী আপডেটগুলো অ্যাপের Settings → Updates থেকেই ১ ক্লিকে পাবেন।",
    mobileDownloadCta: "১-ক্লিক ডাউনলোড",
    footerTag: "Powered by Yeasin XYZ · নির্মাতা: Yeasin Ali",
    badgePrefix: "অফিসিয়াল রিলিজ",
    heroBtnTitle: "১-ক্লিক APK ডাউনলোড",
    heroBtnSubPrefix: "সরাসরি সাইন করা .apk",
    heroBtnSubSuffix: "ZIP নয়",
  },
};

let currentLang = "en";
let activeManifest = { ...FALLBACK_MANIFEST };

function isTrustedApkUrl(url) {
  return (
    typeof url === "string" &&
    url.startsWith(ALLOWED_APK_PREFIX) &&
    url.toLowerCase().endsWith(".apk")
  );
}

function formatMb(bytes) {
  if (!bytes || bytes <= 0) return "—";
  return `${(bytes / (1024 * 1024)).toFixed(2)} MB`;
}

function compareSemverTag(a, b) {
  const parse = (tag) =>
    String(tag || "")
      .replace(/^v/i, "")
      .split(".")
      .map((n) => parseInt(n, 10) || 0);
  const pa = parse(a);
  const pb = parse(b);
  const len = Math.max(pa.length, pb.length);
  for (let i = 0; i < len; i += 1) {
    const diff = (pa[i] || 0) - (pb[i] || 0);
    if (diff !== 0) return diff;
  }
  return 0;
}

function updateDynamicText() {
  const dict = TRANSLATIONS[currentLang];
  const tag = activeManifest.releaseTag || `v${activeManifest.versionName}`;
  const sizeText = formatMb(activeManifest.fileSizeBytes);

  document.getElementById("releaseBadgeText").textContent =
    `${dict.badgePrefix} ${tag} · TDLib 1.8.70`;
  document.getElementById("heroDownloadLabel").textContent =
    `${dict.heroBtnTitle} (${tag})`;
  document.getElementById("heroDownloadSub").textContent =
    `${dict.heroBtnSubPrefix} · ${sizeText} · ${dict.heroBtnSubSuffix}`;
  document.getElementById("mobileStickyMeta").textContent = `${tag} · ${sizeText}`;
}

function applyManifest(manifest) {
  if (!manifest || !isTrustedApkUrl(manifest.apkUrl)) return;
  activeManifest = manifest;

  const tag = manifest.releaseTag || `v${manifest.versionName}`;
  const fileName = manifest.apkUrl.split("/").pop() || `BLACK-MESSENGER-${tag}.apk`;

  document.getElementById("metaVersionValue").textContent = manifest.versionCode
    ? `${tag} (build ${manifest.versionCode})`
    : tag;
  document.getElementById("metaSizeValue").textContent = formatMb(manifest.fileSizeBytes);
  document.getElementById("changelogTag").textContent = tag;
  document.getElementById("sha256Value").textContent = manifest.sha256 || "Verified on GitHub Releases";
  document.getElementById("directUrlValue").textContent = manifest.apkUrl;

  document.querySelectorAll(".download-trigger, #downloadToastFallback").forEach((el) => {
    el.setAttribute("href", manifest.apkUrl);
    el.setAttribute("download", fileName);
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

  updateDynamicText();
}

function renderHeroTitle(dict) {
  const el = document.querySelector('[data-i18n="heroTitle"]');
  if (!el) return;
  const accent = document.createElement("span");
  accent.className = "accent-gradient";
  accent.textContent = dict.heroTitleAccent;
  el.replaceChildren(
    document.createTextNode(dict.heroTitleLead),
    document.createElement("br"),
    accent
  );
}

function applyLanguage(lang, persist = false) {
  currentLang = TRANSLATIONS[lang] ? lang : "en";
  if (persist) {
    try {
      localStorage.setItem("bm_lang", currentLang);
    } catch {
      // Ignore storage failures
    }
  }
  document.documentElement.lang = currentLang;
  const dict = TRANSLATIONS[currentLang];

  renderHeroTitle(dict);

  document.querySelectorAll("[data-i18n]").forEach((el) => {
    const key = el.getAttribute("data-i18n");
    if (key === "heroTitle" || !dict[key]) return;
    el.textContent = dict[key];
  });

  document.getElementById("downloadToastTitle").textContent = dict.toastTitle;
  document.getElementById("downloadToastDesc").textContent = dict.toastDesc;
  document.getElementById("langToggle").textContent =
    currentLang === "en" ? "বাংলা" : "English";

  updateDynamicText();
}

function showDownloadStartedBanner() {
  const banner = document.getElementById("downloadStatusBanner");
  if (!banner) return;
  banner.hidden = false;
}

function triggerDirectApkDownload() {
  showDownloadStartedBanner();
  const link = document.createElement("a");
  link.href = activeManifest.apkUrl;
  link.download =
    activeManifest.apkUrl.split("/").pop() || "BLACK-MESSENGER.apk";
  link.style.display = "none";
  document.body.appendChild(link);
  link.click();
  document.body.removeChild(link);
}

async function fetchVersionJson() {
  try {
    const res = await fetch(VERSION_JSON_URL, { cache: "no-store" });
    if (!res.ok) return null;
    const data = await res.json();
    return data && isTrustedApkUrl(data.apkUrl) ? data : null;
  } catch {
    return null;
  }
}

async function fetchLatestGithubRelease() {
  try {
    const res = await fetch(GITHUB_LATEST_RELEASE_URL, {
      headers: { Accept: "application/vnd.github+json" },
    });
    if (!res.ok) return null;
    const release = await res.json();
    const assets = Array.isArray(release.assets) ? release.assets : [];
    const apkAsset = assets.find(
      (asset) =>
        asset &&
        typeof asset.browser_download_url === "string" &&
        isTrustedApkUrl(asset.browser_download_url)
    );
    if (!apkAsset) return null;

    const tag = release.tag_name || "";
    const body = typeof release.body === "string" ? release.body : "";
    const shaMatch = body.match(/\b[a-f0-9]{64}\b/i);
    return {
      versionCode: null,
      versionName: tag.replace(/^v/i, ""),
      releaseTag: tag,
      apkUrl: apkAsset.browser_download_url,
      fileSizeBytes: apkAsset.size || 0,
      sha256: shaMatch ? shaMatch[0].toLowerCase() : null,
      changelog: null,
    };
  } catch {
    return null;
  }
}

async function loadLatestManifest() {
  applyManifest(FALLBACK_MANIFEST);

  const [manifestData, releaseData] = await Promise.all([
    fetchVersionJson(),
    fetchLatestGithubRelease(),
  ]);

  let chosen = manifestData || FALLBACK_MANIFEST;

  if (releaseData) {
    const cmp = compareSemverTag(releaseData.releaseTag, chosen.releaseTag);
    if (cmp > 0) {
      chosen = {
        versionCode: null,
        versionName: releaseData.versionName,
        releaseTag: releaseData.releaseTag,
        apkUrl: releaseData.apkUrl,
        fileSizeBytes: releaseData.fileSizeBytes || chosen.fileSizeBytes,
        sha256: releaseData.sha256,
        changelog: chosen.changelog,
      };
    } else if (cmp === 0 && releaseData.fileSizeBytes > 0) {
      chosen = {
        ...chosen,
        apkUrl: releaseData.apkUrl,
        fileSizeBytes: releaseData.fileSizeBytes,
        sha256: chosen.sha256 || releaseData.sha256,
      };
    }
  }

  applyManifest(chosen);

  const params = new URLSearchParams(window.location.search);
  if (params.get("download") === "1" || window.location.hash === "#autodownload") {
    triggerDirectApkDownload();
  }
}

function initPreviewTabs() {
  const tabs = document.querySelectorAll(".preview-tab");
  const panels = document.querySelectorAll(".preview-panel");
  tabs.forEach((tab) => {
    tab.addEventListener("click", () => {
      const target = tab.getAttribute("data-tab");
      tabs.forEach((t) => {
        const active = t === tab;
        t.classList.toggle("is-active", active);
        t.setAttribute("aria-selected", active ? "true" : "false");
      });
      panels.forEach((panel) => {
        const match = panel.getAttribute("data-panel") === target;
        panel.classList.toggle("is-active", match);
        panel.hidden = !match;
      });
    });
  });
}

function detectInitialLang() {
  const params = new URLSearchParams(window.location.search);
  const queryLang = params.get("lang");
  if (queryLang === "bn" || queryLang === "en") return queryLang;

  try {
    const saved = localStorage.getItem("bm_lang");
    if (saved === "bn" || saved === "en") return saved;
  } catch {
    // Ignore storage failures
  }

  const browserLang = (navigator.language || "").toLowerCase();
  return browserLang.startsWith("bn") ? "bn" : "en";
}

async function copyTextWithFeedback(text, buttonEl, defaultKey, doneKey) {
  try {
    await navigator.clipboard.writeText(text);
    buttonEl.textContent = TRANSLATIONS[currentLang][doneKey];
    setTimeout(() => {
      buttonEl.textContent = TRANSLATIONS[currentLang][defaultKey];
    }, 1800);
  } catch {
    // Clipboard blocked
  }
}

document.getElementById("langToggle").addEventListener("click", () => {
  applyLanguage(currentLang === "en" ? "bn" : "en", true);
});

document.querySelectorAll(".download-trigger").forEach((el) => {
  el.addEventListener("click", () => {
    showDownloadStartedBanner();
  });
});

document.getElementById("copyShaBtn").addEventListener("click", (e) => {
  const hash = document.getElementById("sha256Value").textContent.trim();
  copyTextWithFeedback(hash, e.currentTarget, "copyBtn", "copiedBtn");
});

document.getElementById("copyUrlBtn").addEventListener("click", (e) => {
  const url = document.getElementById("directUrlValue").textContent.trim();
  copyTextWithFeedback(url, e.currentTarget, "copyLinkBtn", "copiedBtn");
});

document.getElementById("sharePageBtn").addEventListener("click", async (e) => {
  const btn = e.currentTarget;
  const shareUrl = window.location.href;
  if (navigator.share) {
    try {
      await navigator.share({
        title: "BLACK MESSENGER — Official APK Download",
        text: "Download BLACK MESSENGER Android APK in 1 click.",
        url: shareUrl,
      });
      return;
    } catch {
      // User canceled or native share unsupported; fallback to copy
    }
  }
  copyTextWithFeedback(shareUrl, btn, "shareBtn", "sharedBtn");
});

initPreviewTabs();
applyLanguage(detectInitialLang(), false);
loadLatestManifest();
