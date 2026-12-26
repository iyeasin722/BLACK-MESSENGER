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
    videoPreviewLabel: "INTERACTIVE PREVIEW",
    loadVideoBtn: "Load Video",
    filtersHeading: "Color & Contrast",
    filtersReset: "Reset",
    filterContrast: "Contrast",
    filterBrightness: "Brightness",
    filterSaturation: "Saturation",
    frameCapturedPrefix: "Saved frame",
    frameCaptureFailed: "Capture unavailable",
    captionsHeading: "Subtitles / CC",
    captionsOff: "Off",
    loadCaptionBtn: "Load .vtt / .srt",
    captionsLoadedPrefix: "Loaded subtitles",
    captionsLoadFailed: "Invalid subtitle file",
    captionsOnLabel: "CC on",
    captionsOffLabel: "CC off",
    skipToContent: "Skip to content",
    dataSaverBadge: "DATA SAVER",
    bufferingLabel: "Buffering video",
    videoErrorTitle: "Playback interrupted",
    videoRetryBtn: "Retry",
    shortcutsHeading: "Keyboard Shortcuts",
    scPlayPause: "Play / Pause",
    scSeek5: "Seek ±5s",
    scSeek10: "Seek ±10s",
    scVolume: "Volume ±10%",
    scPercent: "Jump 0–90%",
    scToggles: "CC / Mute / Loop",
    scActions: "Frame / Full / Help",
    ariaPlay: "Play video",
    ariaPause: "Pause video",
    ariaMute: "Mute audio",
    ariaUnmute: "Unmute audio",
    ariaLoopOn: "Enable loop",
    ariaLoopOff: "Disable loop",
    ariaFsEnter: "Enter fullscreen",
    ariaFsExit: "Exit fullscreen",
    ariaCcOn: "Enable subtitles",
    ariaCcOff: "Disable subtitles",
    ariaSpeedPrefix: "Playback speed",
    volumeLabel: "Volume",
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
    premiumEyebrow: "PREMIUM READY",
    premiumTitle: "Telegram & BLACK Premium Support",
    premiumDesc:
      "Account Premium status syncs automatically via TDLib 1.8.70 and server-verified API profiles—no duplicate billing or fake checkout walls.",
    premiumPerk1: "4 GB full-resolution cloud uploads & priority downloads",
    premiumPerk2: "HD video streaming & faster media sync",
    premiumPerk3: "Verified Premium star badge across profiles & chats",
    premiumPerk4: "Expanded pinned chats, folders & saved collections",
    premiumNote:
      "Synced directly from your Telegram account · No extra fee inside BLACK MESSENGER",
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
    videoPreviewLabel: "ইন্টারেক্টিভ প্রিভিউ",
    loadVideoBtn: "ভিডিও লোড",
    filtersHeading: "কালার ও কনট্রাস্ট",
    filtersReset: "রিসেট",
    filterContrast: "কনট্রাস্ট",
    filterBrightness: "ব্রাইটনেস",
    filterSaturation: "স্যাচুরেশন",
    frameCapturedPrefix: "ফ্রেম সেভ হয়েছে",
    frameCaptureFailed: "ফ্রেম সেভ করা যায়নি",
    captionsHeading: "সাবটাইটেল / CC",
    captionsOff: "বন্ধ",
    loadCaptionBtn: ".vtt / .srt লোড করুন",
    captionsLoadedPrefix: "সাবটাইটেল লোড হয়েছে",
    captionsLoadFailed: "ভুল সাবটাইটেল ফাইল",
    captionsOnLabel: "CC চালু",
    captionsOffLabel: "CC বন্ধ",
    skipToContent: "মূল কন্টেন্টে যান",
    dataSaverBadge: "ডেটা সেভার",
    bufferingLabel: "ভিডিও লোড হচ্ছে",
    videoErrorTitle: "প্লেব্যাক থেমে গেছে",
    videoRetryBtn: "আবার চেষ্টা করুন",
    shortcutsHeading: "কিবোর্ড শর্টকাট",
    scPlayPause: "চালান / বিরতি",
    scSeek5: "সিক ±৫ সে.",
    scSeek10: "সিক ±১০ সে.",
    scVolume: "ভলিউম ±১০%",
    scPercent: "জাম্প ০–৯০%",
    scToggles: "CC / মিউট / লুপ",
    scActions: "ফ্রেম / ফুল / সাহায্য",
    ariaPlay: "ভিডিও চালান",
    ariaPause: "ভিডিও থামান",
    ariaMute: "সাউন্ড মিউট করুন",
    ariaUnmute: "সাউন্ড চালু করুন",
    ariaLoopOn: "লুপ চালু করুন",
    ariaLoopOff: "লুপ বন্ধ করুন",
    ariaFsEnter: "ফুলস্ক্রিন করুন",
    ariaFsExit: "ফুলস্ক্রিন বন্ধ করুন",
    ariaCcOn: "সাবটাইটেল চালু করুন",
    ariaCcOff: "সাবটাইটেল বন্ধ করুন",
    ariaSpeedPrefix: "প্লেব্যাক স্পিড",
    volumeLabel: "ভলিউম",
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
    premiumEyebrow: "প্রিমিয়াম রেডি",
    premiumTitle: "Telegram ও BLACK Premium সাপোর্ট",
    premiumDesc:
      "অ্যাকাউন্টের Premium স্ট্যাটাস সরাসরি TDLib 1.8.70 ও সার্ভার-ভেরিফায়েড প্রোফাইল থেকে সিঙ্ক হয়—কোনো ডুপ্লিকেট বিলিং বা ভুয়া পেমেন্ট নেই।",
    premiumPerk1: "৪ জিবি ফুল-রেজোলিউশন ক্লাউড আপলোড ও প্রায়োরিটি ডাউনলোড",
    premiumPerk2: "HD ভিডিও স্ট্রিমিং ও দ্রুত মিডিয়া সিঙ্ক",
    premiumPerk3: "প্রোফাইল ও চ্যাটে ভেরিফায়েড Premium স্টার ব্যাজ",
    premiumPerk4: "বেশি পিন করা চ্যাট, ফোল্ডার ও সেভড কালেকশন",
    premiumNote:
      "সরাসরি আপনার Telegram অ্যাকাউন্ট থেকে সিঙ্ক · BLACK MESSENGER-এ কোনো অতিরিক্ত ফি নেই",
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
  refreshCaptionUi();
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

async function fetchWithTimeout(url, options = {}, timeoutMs = 6000) {
  if (typeof AbortController !== "function") {
    return fetch(url, options);
  }
  const controller = new AbortController();
  const timer = window.setTimeout(() => controller.abort(), timeoutMs);
  try {
    return await fetch(url, { ...options, signal: controller.signal });
  } finally {
    window.clearTimeout(timer);
  }
}

async function fetchVersionJson() {
  try {
    const res = await fetchWithTimeout(VERSION_JSON_URL, { cache: "no-store" }, 6000);
    if (!res.ok) return null;
    const data = await res.json();
    return data && isTrustedApkUrl(data.apkUrl) ? data : null;
  } catch {
    return null;
  }
}

async function fetchLatestGithubRelease() {
  try {
    const res = await fetchWithTimeout(
      GITHUB_LATEST_RELEASE_URL,
      { headers: { Accept: "application/vnd.github+json" } },
      6000
    );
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

let pausePreviewVideo = () => {};
let closeCaptionMenu = () => {};
let refreshCaptionUi = () => {};

const panelEntranceTimers = new WeakMap();

function triggerPanelEntrance(panel) {
  if (!panel || panel.hidden) return;

  const existingTimer = panelEntranceTimers.get(panel);
  if (existingTimer) {
    window.clearTimeout(existingTimer);
    panelEntranceTimers.delete(panel);
  }

  panel.classList.remove("is-entering");

  const prefersReducedMotion =
    typeof window.matchMedia === "function" &&
    window.matchMedia("(prefers-reduced-motion: reduce)").matches;
  if (prefersReducedMotion) return;

  const targets = panel.querySelectorAll(
    ".tg-chat-row, .phone-bottom-pill, .media-stage, .video-player-shell, .video-filter-panel, .media-chip"
  );
  if (!targets.length) return;

  targets.forEach((el, index) => {
    const delayMs = Math.min(index * 45, 270);
    el.style.setProperty("--enter-delay", `${delayMs}ms`);
  });

  // Restart CSS animation cleanly on repeated tab switches.
  void panel.offsetWidth;
  panel.classList.add("is-entering");

  const timerId = window.setTimeout(() => {
    panel.classList.remove("is-entering");
    panelEntranceTimers.delete(panel);
  }, 750);
  panelEntranceTimers.set(panel, timerId);
}

function initPreviewTabs() {
  const tabs = Array.from(document.querySelectorAll(".preview-tab"));
  const panels = document.querySelectorAll(".preview-panel");

  const activateTab = (tab, moveFocus = false) => {
    const target = tab.getAttribute("data-tab");
    if (target !== "media") {
      pausePreviewVideo();
      closeCaptionMenu();
    }
    tabs.forEach((t) => {
      const active = t === tab;
      t.classList.toggle("is-active", active);
      t.setAttribute("aria-selected", active ? "true" : "false");
      t.setAttribute("tabindex", active ? "0" : "-1");
    });
    if (moveFocus) tab.focus();

    panels.forEach((panel) => {
      const match = panel.getAttribute("data-panel") === target;
      panel.classList.toggle("is-active", match);
      panel.hidden = !match;
      if (match) {
        triggerPanelEntrance(panel);
      } else {
        const timerId = panelEntranceTimers.get(panel);
        if (timerId) {
          window.clearTimeout(timerId);
          panelEntranceTimers.delete(panel);
        }
        panel.classList.remove("is-entering");
      }
    });
  };

  tabs.forEach((tab, index) => {
    tab.addEventListener("click", () => activateTab(tab, false));
    tab.addEventListener("keydown", (e) => {
      let nextIdx = -1;
      if (e.key === "ArrowRight") nextIdx = (index + 1) % tabs.length;
      else if (e.key === "ArrowLeft") nextIdx = (index - 1 + tabs.length) % tabs.length;
      else if (e.key === "Home") nextIdx = 0;
      else if (e.key === "End") nextIdx = tabs.length - 1;
      if (nextIdx >= 0) {
        e.preventDefault();
        activateTab(tabs[nextIdx], true);
      }
    });
  });

  const initialActive = document.querySelector(".preview-panel.is-active:not([hidden])");
  if (initialActive) {
    triggerPanelEntrance(initialActive);
  }
}

function formatMediaTime(seconds) {
  const safe = Number.isFinite(seconds) && seconds > 0 ? Math.floor(seconds) : 0;
  const hrs = Math.floor(safe / 3600);
  const mins = Math.floor((safe % 3600) / 60);
  const secs = safe % 60;
  if (hrs > 0) {
    return `${hrs}:${String(mins).padStart(2, "0")}:${String(secs).padStart(2, "0")}`;
  }
  return `${String(mins).padStart(2, "0")}:${String(secs).padStart(2, "0")}`;
}

function initVideoPreviewPlayer() {
  const shell = document.getElementById("videoPlayerShell");
  const video = document.getElementById("previewVideo");
  const playPauseBtn = document.getElementById("videoPlayPauseBtn");
  const overlayPlayBtn = document.getElementById("videoOverlayPlayBtn");
  const muteBtn = document.getElementById("videoMuteBtn");
  const loopBtn = document.getElementById("videoLoopBtn");
  const captureBtn = document.getElementById("videoCaptureBtn");
  const shutterFlash = document.getElementById("videoShutterFlash");
  const captureToast = document.getElementById("videoCaptureToast");
  const speedBtn = document.getElementById("videoSpeedBtn");
  const fullscreenBtn = document.getElementById("videoFullscreenBtn");
  const ccWrap = document.getElementById("videoCcWrap");
  const ccBtn = document.getElementById("videoCcBtn");
  const ccMenuBtn = document.getElementById("videoCcMenuBtn");
  const ccMenu = document.getElementById("videoCcMenu");
  const ccTrackList = document.getElementById("videoCcTrackList");
  const captionOverlay = document.getElementById("videoCaptionOverlay");
  const captionTextEl = document.getElementById("videoCaptionText");
  const loadCaptionBtn = document.getElementById("loadCaptionBtn");
  const captionFileInput = document.getElementById("captionFileInput");
  const dataSaverBadge = document.getElementById("dataSaverBadge");
  const bufferSpinner = document.getElementById("videoBufferSpinner");
  const errorOverlay = document.getElementById("videoErrorOverlay");
  const retryBtn = document.getElementById("videoRetryBtn");
  const seekFeedback = document.getElementById("videoSeekFeedback");
  const shortcutsBtn = document.getElementById("videoShortcutsBtn");
  const shortcutsOverlay = document.getElementById("videoShortcutsOverlay");
  const shortcutsCloseBtn = document.getElementById("videoShortcutsCloseBtn");
  const waveformCanvas = document.getElementById("audioWaveformCanvas");
  const seekbar = document.getElementById("videoSeekbar");
  const bufferBar = document.getElementById("videoBufferBar");
  const currentTimeEl = document.getElementById("videoCurrentTime");
  const durationEl = document.getElementById("videoDuration");
  const loadVideoBtn = document.getElementById("loadVideoBtn");
  const fileInput = document.getElementById("videoFileInput");
  const sourceLabelEl = document.getElementById("videoSourceLabel");
  const titleEl = document.getElementById("videoTitleText");
  const filterLayer = document.getElementById("videoFilterLayer");
  const filterResetBtn = document.getElementById("videoFilterResetBtn");
  const contrastSlider = document.getElementById("videoContrastSlider");
  const brightnessSlider = document.getElementById("videoBrightnessSlider");
  const saturationSlider = document.getElementById("videoSaturationSlider");
  const contrastValueEl = document.getElementById("videoContrastValue");
  const brightnessValueEl = document.getElementById("videoBrightnessValue");
  const saturationValueEl = document.getElementById("videoSaturationValue");
  const presetBtns = document.querySelectorAll(".filter-preset-btn");

  if (!shell || !video || !playPauseBtn || !seekbar || !fullscreenBtn) return;

  const PREVIEW_DURATION_SEC = 45;
  const SPEED_STEPS = [1, 1.25, 1.5, 2, 0.5, 0.75];

  let hasRealMedia = false;
  let isAudioOnlyMedia = false;
  let activeObjectUrl = null;
  let isPlaying = false;
  let isMuted = false;
  let isLooping = false;
  let speedIndex = 0;
  let simTimeSec = 0;
  let rafId = null;
  let lastFrameMs = 0;
  let isScrubbing = false;

  const waveformCtx = waveformCanvas ? waveformCanvas.getContext("2d") : null;
  let audioCtx = null;
  let audioAnalyser = null;
  let audioSourceNode = null;
  let waveformData = null;
  let freqData = null;
  let visualizerRafId = null;
  let visualizerPhase = 0;
  let waveformResizeObserver = null;
  let waveformWidth = 0;
  let waveformHeight = 0;
  let audioConnectFailed = false;

  const prefersReducedMotionQuery = () =>
    typeof window.matchMedia === "function" &&
    window.matchMedia("(prefers-reduced-motion: reduce)").matches;

  const resizeWaveformCanvas = () => {
    if (!waveformCanvas || !waveformCtx) return;
    const rect = waveformCanvas.getBoundingClientRect();
    if (rect.width <= 0 || rect.height <= 0) return;
    const dpr = Math.min(window.devicePixelRatio || 1, 2);
    waveformWidth = rect.width;
    waveformHeight = rect.height;
    waveformCanvas.width = Math.round(rect.width * dpr);
    waveformCanvas.height = Math.round(rect.height * dpr);
    waveformCtx.setTransform(dpr, 0, 0, dpr, 0, 0);
  };

  const ensureAudioAnalyser = () => {
    if (!hasRealMedia || audioConnectFailed) return false;
    if (!audioCtx) {
      const AudioCtor = window.AudioContext || window.webkitAudioContext;
      if (!AudioCtor) {
        audioConnectFailed = true;
        return false;
      }
      try {
        audioCtx = new AudioCtor();
        audioAnalyser = audioCtx.createAnalyser();
        audioAnalyser.fftSize = 256;
        audioAnalyser.smoothingTimeConstant = 0.82;
        audioSourceNode = audioCtx.createMediaElementSource(video);
        audioSourceNode.connect(audioAnalyser);
        audioAnalyser.connect(audioCtx.destination);
        waveformData = new Uint8Array(audioAnalyser.fftSize);
        freqData = new Uint8Array(audioAnalyser.frequencyBinCount);
      } catch {
        audioConnectFailed = true;
        audioAnalyser = null;
        return false;
      }
    }
    if (audioCtx && audioCtx.state === "suspended") {
      audioCtx.resume().catch(() => {});
    }
    return Boolean(audioAnalyser);
  };

  const drawWaveformFrame = (isLiveAnimated = true) => {
    if (!waveformCanvas || !waveformCtx) return;
    if (waveformWidth <= 0 || waveformHeight <= 0) {
      resizeWaveformCanvas();
    }
    const w = waveformWidth;
    const h = waveformHeight;
    if (w <= 0 || h <= 0) return;

    waveformCtx.clearRect(0, 0, w, h);

    const midY = h * 0.56;
    const maxAmp = h * (isAudioOnlyMedia ? 0.38 : 0.32);
    const barCount = Math.min(48, Math.max(24, Math.floor(w / 9)));
    const barGap = 2.5;
    const barWidth = Math.max(2, (w - barGap * (barCount - 1)) / barCount);
    const gain = isMuted ? 0 : Math.min(Math.max(video.volume, 0), 1);

    const useRealAnalyser = Boolean(
      hasRealMedia &&
        audioAnalyser &&
        waveformData &&
        freqData &&
        audioCtx &&
        audioCtx.state === "running"
    );
    if (useRealAnalyser && !isMuted) {
      audioAnalyser.getByteTimeDomainData(waveformData);
      audioAnalyser.getByteFrequencyData(freqData);
    }

    // Subtle mirrored frequency bars behind the waveform line.
    const barGrad = waveformCtx.createLinearGradient(0, midY - maxAmp, 0, midY + maxAmp);
    barGrad.addColorStop(0, "rgba(103, 232, 249, 0.42)");
    barGrad.addColorStop(0.5, "rgba(41, 182, 246, 0.2)");
    barGrad.addColorStop(1, "rgba(42, 171, 238, 0.38)");
    waveformCtx.fillStyle = barGrad;

    for (let i = 0; i < barCount; i += 1) {
      const normX = i / Math.max(barCount - 1, 1);
      const envelope = Math.sin(normX * Math.PI);
      let level = 0.04;

      if (gain > 0) {
        if (useRealAnalyser) {
          const binIdx = Math.min(
            freqData.length - 1,
            Math.floor(normX * freqData.length * 0.72)
          );
          level = Math.max(0.06, (freqData[binIdx] / 255) * 0.95);
        } else {
          const harmonic =
            0.45 * Math.sin(visualizerPhase * 2.4 + i * 0.42) +
            0.35 * Math.sin(visualizerPhase * 4.1 - i * 0.28) +
            0.2 * Math.cos(visualizerPhase * 1.5 + i * 0.65);
          level = (0.22 + 0.56 * Math.abs(harmonic)) * (0.35 + 0.65 * envelope) * gain;
          if (!isLiveAnimated) level *= 0.6;
        }
      }

      const barH = Math.max(2, level * maxAmp * 1.55);
      const x = i * (barWidth + barGap);
      const y = midY - barH * 0.5;
      if (typeof waveformCtx.roundRect === "function") {
        waveformCtx.beginPath();
        waveformCtx.roundRect(x, y, barWidth, barH, 2);
        waveformCtx.fill();
      } else {
        waveformCtx.fillRect(x, y, barWidth, barH);
      }
    }

    // Crisp smooth oscilloscope waveform line.
    const lineGrad = waveformCtx.createLinearGradient(0, 0, w, 0);
    lineGrad.addColorStop(0, "rgba(42, 171, 238, 0.2)");
    lineGrad.addColorStop(0.18, "rgba(103, 232, 249, 0.95)");
    lineGrad.addColorStop(0.5, "#e0f7ff");
    lineGrad.addColorStop(0.82, "rgba(103, 232, 249, 0.95)");
    lineGrad.addColorStop(1, "rgba(42, 171, 238, 0.2)");

    waveformCtx.save();
    waveformCtx.beginPath();
    waveformCtx.lineWidth = 2;
    waveformCtx.lineJoin = "round";
    waveformCtx.lineCap = "round";
    waveformCtx.strokeStyle = lineGrad;
    waveformCtx.shadowColor = "rgba(41, 182, 246, 0.55)";
    waveformCtx.shadowBlur = 8;

    const sampleCount = useRealAnalyser ? waveformData.length : 84;
    for (let i = 0; i < sampleCount; i += 1) {
      const t = i / (sampleCount - 1);
      const x = t * w;
      const edgeFade = Math.sin(t * Math.PI);
      let yOffset = 0;

      if (gain > 0) {
        if (useRealAnalyser) {
          const sample = (waveformData[i] - 128) / 128;
          yOffset = sample * maxAmp * 1.15 * edgeFade;
        } else {
          const wave =
            0.55 * Math.sin(t * Math.PI * 6 + visualizerPhase * 3.2) +
            0.28 * Math.sin(t * Math.PI * 11 - visualizerPhase * 4.6) +
            0.17 * Math.sin(t * Math.PI * 3 + visualizerPhase * 1.9);
          yOffset = wave * maxAmp * 0.78 * edgeFade * gain;
        }
      }

      const y = midY + yOffset;
      if (i === 0) waveformCtx.moveTo(x, y);
      else waveformCtx.lineTo(x, y);
    }

    waveformCtx.stroke();
    waveformCtx.restore();

    if (isLiveAnimated) {
      visualizerPhase += 0.032 * SPEED_STEPS[speedIndex];
    }
  };

  const stopWaveformLoop = () => {
    if (visualizerRafId !== null) {
      cancelAnimationFrame(visualizerRafId);
      visualizerRafId = null;
    }
  };

  const startWaveformLoop = () => {
    if (!waveformCanvas || !waveformCtx) return;
    stopWaveformLoop();
    resizeWaveformCanvas();
    if (prefersReducedMotionQuery()) {
      drawWaveformFrame(false);
      return;
    }
    const tick = () => {
      if (!isPlaying) {
        stopWaveformLoop();
        return;
      }
      drawWaveformFrame(true);
      visualizerRafId = requestAnimationFrame(tick);
    };
    visualizerRafId = requestAnimationFrame(tick);
  };

  if (waveformCanvas) {
    if (typeof ResizeObserver === "function") {
      waveformResizeObserver = new ResizeObserver(() => {
        resizeWaveformCanvas();
        if (isPlaying || isAudioOnlyMedia) drawWaveformFrame(false);
      });
      waveformResizeObserver.observe(waveformCanvas);
    } else {
      window.addEventListener("resize", () => {
        resizeWaveformCanvas();
        if (isPlaying || isAudioOnlyMedia) drawWaveformFrame(false);
      });
    }
  }

  const conn = navigator.connection || navigator.mozConnection || navigator.webkitConnection;
  const isSlowOrSaveData = Boolean(
    conn && (conn.saveData || conn.effectiveType === "slow-2g" || conn.effectiveType === "2g")
  );
  if (isSlowOrSaveData) {
    video.preload = "none";
    if (dataSaverBadge) dataSaverBadge.hidden = false;
  }

  let controlsIdleTimer = null;
  let seekFeedbackTimer = null;
  let lastTouchTap = { time: 0, side: null };

  const setBuffering = (active) => {
    if (bufferSpinner) bufferSpinner.hidden = !active;
  };

  const setErrorState = (hasError) => {
    if (errorOverlay) errorOverlay.hidden = !hasError;
    if (hasError) setBuffering(false);
  };

  const showSeekFeedback = (deltaSec) => {
    if (!seekFeedback) return;
    const isRight = deltaSec >= 0;
    seekFeedback.textContent = isRight ? `+${deltaSec}s` : `${deltaSec}s`;
    seekFeedback.classList.toggle("is-right", isRight);
    seekFeedback.classList.toggle("is-left", !isRight);
    seekFeedback.hidden = false;
    seekFeedback.classList.remove("is-pop");
    void seekFeedback.offsetWidth;
    seekFeedback.classList.add("is-pop");
    if (seekFeedbackTimer !== null) window.clearTimeout(seekFeedbackTimer);
    seekFeedbackTimer = window.setTimeout(() => {
      seekFeedback.hidden = true;
      seekFeedback.classList.remove("is-pop");
      seekFeedbackTimer = null;
    }, 550);
  };

  const setShortcutsOpen = (open) => {
    if (!shortcutsOverlay || !shortcutsBtn) return;
    shortcutsOverlay.hidden = !open;
    shortcutsBtn.setAttribute("aria-expanded", open ? "true" : "false");
    if (open) {
      setCaptionMenuOpen(false);
      if (shortcutsCloseBtn) shortcutsCloseBtn.focus();
    }
  };

  const resetControlsIdle = () => {
    shell.classList.remove("is-controls-idle");
    if (controlsIdleTimer !== null) {
      window.clearTimeout(controlsIdleTimer);
      controlsIdleTimer = null;
    }
    if (
      hasRealMedia &&
      isPlaying &&
      (!ccMenu || ccMenu.hidden) &&
      (!shortcutsOverlay || shortcutsOverlay.hidden)
    ) {
      controlsIdleTimer = window.setTimeout(() => {
        shell.classList.add("is-controls-idle");
        controlsIdleTimer = null;
      }, 2800);
    }
  };

  const getDuration = () =>
    hasRealMedia && Number.isFinite(video.duration) && video.duration > 0
      ? video.duration
      : PREVIEW_DURATION_SEC;

  const getCurrentTime = () => (hasRealMedia ? video.currentTime || 0 : simTimeSec);

  const setSeekVisual = (timeSec, durationSec) => {
    const dur = durationSec > 0 ? durationSec : 1;
    const clamped = Math.min(Math.max(timeSec, 0), dur);
    const ratio = clamped / dur;
    const currentFormatted = formatMediaTime(clamped);
    const durationFormatted = formatMediaTime(dur);
    seekbar.value = String(Math.round(ratio * 1000));
    seekbar.style.setProperty("--seek-progress", `${(ratio * 100).toFixed(2)}%`);
    seekbar.setAttribute("aria-valuetext", `${currentFormatted} / ${durationFormatted}`);
    currentTimeEl.textContent = currentFormatted;
    durationEl.textContent = durationFormatted;
  };

  const updateBufferVisual = () => {
    if (!bufferBar) return;
    if (!hasRealMedia || !video.buffered || video.buffered.length === 0 || !video.duration) {
      bufferBar.style.width = "0%";
      return;
    }
    const end = video.buffered.end(video.buffered.length - 1);
    const pct = Math.min(Math.max((end / video.duration) * 100, 0), 100);
    bufferBar.style.width = `${pct.toFixed(1)}%`;
  };

  const syncPlayIcons = () => {
    const dict = TRANSLATIONS[currentLang] || TRANSLATIONS.en;
    shell.classList.toggle("is-playing", isPlaying);
    [playPauseBtn, overlayPlayBtn].forEach((btn) => {
      if (!btn) return;
      const playIcon = btn.querySelector(".icon-play");
      const pauseIcon = btn.querySelector(".icon-pause");
      if (playIcon) playIcon.hidden = isPlaying;
      if (pauseIcon) pauseIcon.hidden = !isPlaying;
      btn.setAttribute("aria-label", isPlaying ? dict.ariaPause : dict.ariaPlay);
    });
    playPauseBtn.setAttribute("aria-pressed", isPlaying ? "true" : "false");
    if (isPlaying) {
      startWaveformLoop();
    } else {
      stopWaveformLoop();
      if (isAudioOnlyMedia) drawWaveformFrame(false);
    }
    resetControlsIdle();
  };

  const syncMuteIcons = () => {
    if (!muteBtn) return;
    const dict = TRANSLATIONS[currentLang] || TRANSLATIONS.en;
    const onIcon = muteBtn.querySelector(".icon-vol-on");
    const offIcon = muteBtn.querySelector(".icon-vol-off");
    if (onIcon) onIcon.hidden = isMuted;
    if (offIcon) offIcon.hidden = !isMuted;
    muteBtn.setAttribute("aria-pressed", isMuted ? "true" : "false");
    muteBtn.setAttribute("aria-label", isMuted ? dict.ariaUnmute : dict.ariaMute);
    if (isPlaying || isAudioOnlyMedia) drawWaveformFrame(false);
  };

  const syncLoopState = () => {
    if (!loopBtn) return;
    const dict = TRANSLATIONS[currentLang] || TRANSLATIONS.en;
    loopBtn.classList.toggle("is-active", isLooping);
    loopBtn.setAttribute("aria-pressed", isLooping ? "true" : "false");
    loopBtn.setAttribute("aria-label", isLooping ? dict.ariaLoopOff : dict.ariaLoopOn);
  };

  const syncSpeedLabel = () => {
    if (!speedBtn) return;
    const dict = TRANSLATIONS[currentLang] || TRANSLATIONS.en;
    const rate = SPEED_STEPS[speedIndex];
    speedBtn.textContent = `${rate}x`;
    speedBtn.setAttribute("aria-label", `${dict.ariaSpeedPrefix} ${rate}x`);
  };

  const isFullscreenActive = () =>
    document.fullscreenElement === shell ||
    document.webkitFullscreenElement === shell ||
    shell.classList.contains("is-fullscreen-fallback");

  const syncFullscreenIcons = () => {
    const dict = TRANSLATIONS[currentLang] || TRANSLATIONS.en;
    const active = isFullscreenActive();
    const enterIcon = fullscreenBtn.querySelector(".icon-fs-enter");
    const exitIcon = fullscreenBtn.querySelector(".icon-fs-exit");
    if (enterIcon) enterIcon.hidden = active;
    if (exitIcon) exitIcon.hidden = !active;
    fullscreenBtn.setAttribute("aria-pressed", active ? "true" : "false");
    fullscreenBtn.setAttribute("aria-label", active ? dict.ariaFsExit : dict.ariaFsEnter);
  };

  const stopSimLoop = () => {
    if (rafId !== null) {
      cancelAnimationFrame(rafId);
      rafId = null;
    }
    lastFrameMs = 0;
  };

  const simTick = (nowMs) => {
    if (!isPlaying || hasRealMedia) {
      stopSimLoop();
      return;
    }
    if (lastFrameMs > 0 && !isScrubbing) {
      const deltaSec = (nowMs - lastFrameMs) / 1000;
      simTimeSec += deltaSec * SPEED_STEPS[speedIndex];
      if (simTimeSec >= PREVIEW_DURATION_SEC) {
        if (isLooping) {
          simTimeSec = 0;
          setSeekVisual(simTimeSec, PREVIEW_DURATION_SEC);
          renderActiveCaption(simTimeSec);
        } else {
          simTimeSec = PREVIEW_DURATION_SEC;
          isPlaying = false;
          syncPlayIcons();
          setSeekVisual(simTimeSec, PREVIEW_DURATION_SEC);
          renderActiveCaption(simTimeSec);
          stopSimLoop();
          return;
        }
      }
      setSeekVisual(simTimeSec, PREVIEW_DURATION_SEC);
      renderActiveCaption(simTimeSec);
    }
    lastFrameMs = nowMs;
    rafId = requestAnimationFrame(simTick);
  };

  const play = async () => {
    if (hasRealMedia) {
      if (video.ended) video.currentTime = 0;
      ensureAudioAnalyser();
      try {
        await video.play();
        isPlaying = true;
      } catch {
        isPlaying = false;
      }
      syncPlayIcons();
      return;
    }
    if (simTimeSec >= PREVIEW_DURATION_SEC) simTimeSec = 0;
    isPlaying = true;
    syncPlayIcons();
    lastFrameMs = 0;
    rafId = requestAnimationFrame(simTick);
  };

  const pause = () => {
    if (hasRealMedia) {
      video.pause();
    }
    isPlaying = false;
    stopSimLoop();
    syncPlayIcons();
  };

  pausePreviewVideo = pause;

  const togglePlayPause = () => {
    if (isPlaying) pause();
    else play();
  };

  const seekTo = (targetSec) => {
    const dur = getDuration();
    const clamped = Math.min(Math.max(targetSec, 0), dur);
    if (hasRealMedia) {
      video.currentTime = clamped;
    } else {
      simTimeSec = clamped;
    }
    setSeekVisual(clamped, dur);
    renderActiveCaption(clamped);
  };

  const toggleMute = () => {
    isMuted = !isMuted;
    video.muted = isMuted;
    syncMuteIcons();
  };

  const toggleLoop = () => {
    isLooping = !isLooping;
    video.loop = isLooping;
    syncLoopState();
  };

  const adjustVolume = (delta) => {
    const dict = TRANSLATIONS[currentLang] || TRANSLATIONS.en;
    const current = isMuted ? 0 : video.volume;
    const next = Math.min(Math.max(Math.round((current + delta) * 10) / 10, 0), 1);
    video.volume = next;
    isMuted = next === 0;
    video.muted = isMuted;
    syncMuteIcons();
    showCaptureToast(`${dict.volumeLabel} ${Math.round(next * 100)}%`);
  };

  const cycleSpeed = () => {
    speedIndex = (speedIndex + 1) % SPEED_STEPS.length;
    video.playbackRate = SPEED_STEPS[speedIndex];
    syncSpeedLabel();
  };

  const toggleFullscreen = async () => {
    if (isFullscreenActive()) {
      shell.classList.remove("is-fullscreen-fallback");
      if (document.fullscreenElement === shell && document.exitFullscreen) {
        try {
          await document.exitFullscreen();
        } catch {
          // Ignore exit errors
        }
      } else if (document.webkitFullscreenElement === shell && document.webkitExitFullscreen) {
        document.webkitExitFullscreen();
      }
      syncFullscreenIcons();
      return;
    }

    try {
      if (shell.requestFullscreen) {
        await shell.requestFullscreen();
      } else if (shell.webkitRequestFullscreen) {
        shell.webkitRequestFullscreen();
      } else {
        shell.classList.add("is-fullscreen-fallback");
      }
    } catch {
      shell.classList.add("is-fullscreen-fallback");
    }
    syncFullscreenIcons();
  };

  playPauseBtn.addEventListener("click", togglePlayPause);
  if (overlayPlayBtn) overlayPlayBtn.addEventListener("click", togglePlayPause);
  video.addEventListener("click", togglePlayPause);
  if (muteBtn) muteBtn.addEventListener("click", toggleMute);
  if (loopBtn) loopBtn.addEventListener("click", toggleLoop);
  if (speedBtn) speedBtn.addEventListener("click", cycleSpeed);
  fullscreenBtn.addEventListener("click", toggleFullscreen);

  seekbar.addEventListener("input", () => {
    isScrubbing = true;
    const dur = getDuration();
    const targetSec = (Number(seekbar.value) / 1000) * dur;
    setSeekVisual(targetSec, dur);
  });

  seekbar.addEventListener("change", () => {
    const dur = getDuration();
    const targetSec = (Number(seekbar.value) / 1000) * dur;
    seekTo(targetSec);
    isScrubbing = false;
  });

  video.addEventListener("loadedmetadata", () => {
    setSeekVisual(video.currentTime || 0, getDuration());
    updateBufferVisual();
    syncNativeTextTracks();
    renderActiveCaption(video.currentTime || 0);
  });

  video.addEventListener("timeupdate", () => {
    if (!hasRealMedia || isScrubbing) return;
    setSeekVisual(video.currentTime || 0, getDuration());
    renderActiveCaption(video.currentTime || 0);
  });

  video.addEventListener("progress", updateBufferVisual);
  video.addEventListener("waiting", () => {
    if (hasRealMedia) setBuffering(true);
  });
  video.addEventListener("stalled", () => {
    if (hasRealMedia && isPlaying) setBuffering(true);
  });
  video.addEventListener("canplay", () => setBuffering(false));
  video.addEventListener("playing", () => {
    setBuffering(false);
    setErrorState(false);
  });
  video.addEventListener("error", () => {
    if (hasRealMedia) {
      isPlaying = false;
      syncPlayIcons();
      setErrorState(true);
    }
  });
  video.addEventListener("play", () => {
    isPlaying = true;
    setErrorState(false);
    syncPlayIcons();
  });
  video.addEventListener("pause", () => {
    isPlaying = false;
    setBuffering(false);
    syncPlayIcons();
  });
  video.addEventListener("ended", () => {
    isPlaying = false;
    setBuffering(false);
    syncPlayIcons();
    renderActiveCaption(getDuration());
  });
  video.addEventListener("dblclick", (e) => {
    e.preventDefault();
    toggleFullscreen();
  });

  shell.addEventListener("pointermove", resetControlsIdle, { passive: true });
  shell.addEventListener("touchend", (e) => {
    if (e.target.closest(".video-controls, .video-overlay-play, .vc-cc-menu, .video-shortcuts-overlay, .video-error-overlay")) {
      return;
    }
    const rect = shell.getBoundingClientRect();
    const touch = e.changedTouches && e.changedTouches[0];
    if (!touch || rect.width <= 0) return;
    const relX = (touch.clientX - rect.left) / rect.width;
    const side = relX < 0.35 ? "left" : relX > 0.65 ? "right" : null;
    const now = Date.now();
    if (side && lastTouchTap.side === side && now - lastTouchTap.time < 320) {
      e.preventDefault();
      const delta = side === "right" ? 5 : -5;
      seekTo(getCurrentTime() + delta);
      showSeekFeedback(delta);
      lastTouchTap = { time: 0, side: null };
    } else {
      lastTouchTap = { time: now, side };
    }
    resetControlsIdle();
  });

  if (retryBtn) {
    retryBtn.addEventListener("click", () => {
      if (!hasRealMedia) return;
      setErrorState(false);
      setBuffering(true);
      video.load();
      play();
    });
  }

  if (shortcutsBtn) {
    shortcutsBtn.addEventListener("click", () => {
      setShortcutsOpen(shortcutsOverlay ? shortcutsOverlay.hidden : false);
    });
  }
  if (shortcutsCloseBtn) {
    shortcutsCloseBtn.addEventListener("click", () => {
      setShortcutsOpen(false);
      if (shortcutsBtn) shortcutsBtn.focus();
    });
  }

  if (loadVideoBtn && fileInput) {
    loadVideoBtn.addEventListener("click", () => fileInput.click());
    fileInput.addEventListener("change", () => {
      const file = fileInput.files && fileInput.files[0];
      if (!file || (!file.type.startsWith("video/") && !file.type.startsWith("audio/"))) return;

      pause();
      if (activeObjectUrl) {
        URL.revokeObjectURL(activeObjectUrl);
        activeObjectUrl = null;
      }

      activeObjectUrl = URL.createObjectURL(file);
      hasRealMedia = true;
      isAudioOnlyMedia = file.type.startsWith("audio/");
      shell.classList.add("has-media");
      shell.classList.toggle("is-audio-only", isAudioOnlyMedia);
      video.src = activeObjectUrl;
      video.muted = isMuted;
      video.loop = isLooping;
      video.playbackRate = SPEED_STEPS[speedIndex];
      video.load();
      if (sourceLabelEl) {
        sourceLabelEl.removeAttribute("data-i18n");
        sourceLabelEl.textContent = file.name.slice(0, 28);
      }
      if (titleEl) titleEl.textContent = file.name;
      customCaptionTracks = [];
      activeCaptionTrackId = null;
      syncNativeTextTracks();
      renderCaptionTrackMenu();
      syncCaptionToggleState();
      renderActiveCaption(0);
      setSeekVisual(0, PREVIEW_DURATION_SEC);
      updateBufferVisual();
      resizeWaveformCanvas();
      if (isAudioOnlyMedia) drawWaveformFrame(false);
      fileInput.value = "";
    });
  }

  shell.addEventListener("keydown", (e) => {
    if (e.target === seekbar && (e.key === "ArrowLeft" || e.key === "ArrowRight")) {
      return;
    }
    const key = e.key.toLowerCase();
    if (key !== "escape" && ccMenu && !ccMenu.hidden && ccMenu.contains(e.target)) {
      return;
    }
    resetControlsIdle();
    if (key === " " || key === "k") {
      e.preventDefault();
      togglePlayPause();
    } else if (key === "arrowleft" && e.shiftKey) {
      e.preventDefault();
      seekTo(getCurrentTime() - 10);
      showSeekFeedback(-10);
    } else if (key === "arrowright" && e.shiftKey) {
      e.preventDefault();
      seekTo(getCurrentTime() + 10);
      showSeekFeedback(10);
    } else if (key === "arrowleft") {
      e.preventDefault();
      seekTo(getCurrentTime() - 5);
      showSeekFeedback(-5);
    } else if (key === "arrowright") {
      e.preventDefault();
      seekTo(getCurrentTime() + 5);
      showSeekFeedback(5);
    } else if (key === "j") {
      e.preventDefault();
      seekTo(getCurrentTime() - 10);
      showSeekFeedback(-10);
    } else if (key === "arrowup") {
      e.preventDefault();
      adjustVolume(0.1);
    } else if (key === "arrowdown") {
      e.preventDefault();
      adjustVolume(-0.1);
    } else if (key === "home") {
      e.preventDefault();
      seekTo(0);
    } else if (key === "end") {
      e.preventDefault();
      seekTo(getDuration());
    } else if (/^[0-9]$/.test(key)) {
      e.preventDefault();
      seekTo((Number(key) / 10) * getDuration());
    } else if (key === "?" || (key === "/" && e.shiftKey)) {
      e.preventDefault();
      setShortcutsOpen(shortcutsOverlay ? shortcutsOverlay.hidden : false);
    } else if (key === "m") {
      e.preventDefault();
      toggleMute();
    } else if (key === "c") {
      e.preventDefault();
      toggleCaptions();
    } else if (key === "l") {
      e.preventDefault();
      toggleLoop();
    } else if (key === "s") {
      e.preventDefault();
      captureCurrentFrame();
    } else if (key === "f") {
      e.preventDefault();
      toggleFullscreen();
    } else if (key === "escape") {
      if (shortcutsOverlay && !shortcutsOverlay.hidden) {
        e.preventDefault();
        setShortcutsOpen(false);
        if (shortcutsBtn) shortcutsBtn.focus();
      } else if (ccMenu && !ccMenu.hidden) {
        e.preventDefault();
        setCaptionMenuOpen(false);
        if (ccMenuBtn) ccMenuBtn.focus();
      } else if (shell.classList.contains("is-fullscreen-fallback")) {
        shell.classList.remove("is-fullscreen-fallback");
        syncFullscreenIcons();
      }
    }
  });

  document.addEventListener("fullscreenchange", syncFullscreenIcons);
  document.addEventListener("webkitfullscreenchange", syncFullscreenIcons);

  window.addEventListener("beforeunload", () => {
    stopSimLoop();
    stopWaveformLoop();
    if (waveformResizeObserver) {
      waveformResizeObserver.disconnect();
      waveformResizeObserver = null;
    }
    if (audioCtx && typeof audioCtx.close === "function") {
      audioCtx.close().catch(() => {});
      audioCtx = null;
    }
    if (activeObjectUrl) {
      URL.revokeObjectURL(activeObjectUrl);
      activeObjectUrl = null;
    }
  });

  const FILTER_PRESETS = {
    normal: { contrast: 100, brightness: 100, saturation: 100, extra: "" },
    vivid: { contrast: 112, brightness: 104, saturation: 140, extra: "" },
    cyan: { contrast: 110, brightness: 100, saturation: 125, extra: "hue-rotate(15deg)" },
    noir: { contrast: 125, brightness: 98, saturation: 0, extra: "" },
    sepia: { contrast: 105, brightness: 100, saturation: 90, extra: "sepia(0.85)" },
    warm: { contrast: 106, brightness: 105, saturation: 128, extra: "sepia(0.24)" },
  };
  let activePresetKey = "normal";

  const syncSliderFill = (slider) => {
    if (!slider) return;
    const min = Number(slider.min) || 0;
    const max = Number(slider.max) || 100;
    const val = Number(slider.value) || 0;
    const pct = max > min ? ((val - min) / (max - min)) * 100 : 0;
    slider.style.setProperty("--range-fill", `${pct.toFixed(1)}%`);
  };

  const applyVideoFilters = () => {
    const contrast = contrastSlider ? Number(contrastSlider.value) : 100;
    const brightness = brightnessSlider ? Number(brightnessSlider.value) : 100;
    const saturation = saturationSlider ? Number(saturationSlider.value) : 100;
    const extra = FILTER_PRESETS[activePresetKey]?.extra || "";

    if (contrastValueEl) contrastValueEl.textContent = `${contrast}%`;
    if (brightnessValueEl) brightnessValueEl.textContent = `${brightness}%`;
    if (saturationValueEl) saturationValueEl.textContent = `${saturation}%`;
    if (contrastSlider) contrastSlider.setAttribute("aria-valuetext", `${contrast}%`);
    if (brightnessSlider) brightnessSlider.setAttribute("aria-valuetext", `${brightness}%`);
    if (saturationSlider) saturationSlider.setAttribute("aria-valuetext", `${saturation}%`);
    syncSliderFill(contrastSlider);
    syncSliderFill(brightnessSlider);
    syncSliderFill(saturationSlider);

    if (filterLayer) {
      const parts = [
        `contrast(${contrast}%)`,
        `brightness(${brightness}%)`,
        `saturate(${saturation}%)`,
      ];
      if (extra) parts.push(extra);
      filterLayer.style.filter = parts.join(" ");
    }
  };

  const setActivePreset = (presetKey) => {
    const preset = FILTER_PRESETS[presetKey] || FILTER_PRESETS.normal;
    activePresetKey = FILTER_PRESETS[presetKey] ? presetKey : "normal";
    if (contrastSlider) contrastSlider.value = String(preset.contrast);
    if (brightnessSlider) brightnessSlider.value = String(preset.brightness);
    if (saturationSlider) saturationSlider.value = String(preset.saturation);
    presetBtns.forEach((btn) => {
      const active = btn.getAttribute("data-filter-preset") === activePresetKey;
      btn.classList.toggle("is-active", active);
      btn.setAttribute("aria-pressed", active ? "true" : "false");
    });
    applyVideoFilters();
  };

  presetBtns.forEach((btn) => {
    btn.addEventListener("click", () => {
      const key = btn.getAttribute("data-filter-preset") || "normal";
      setActivePreset(key);
    });
  });

  [contrastSlider, brightnessSlider, saturationSlider].forEach((slider) => {
    if (!slider) return;
    slider.addEventListener("input", applyVideoFilters);
  });

  if (filterResetBtn) {
    filterResetBtn.addEventListener("click", () => setActivePreset("normal"));
  }

  let captureToastTimer = null;

  const showCaptureToast = (message) => {
    if (!captureToast) return;
    captureToast.textContent = message;
    captureToast.hidden = false;
    if (captureToastTimer !== null) clearTimeout(captureToastTimer);
    captureToastTimer = setTimeout(() => {
      captureToast.hidden = true;
      captureToastTimer = null;
    }, 1800);
  };

  const triggerShutterFlash = () => {
    if (!shutterFlash) return;
    shutterFlash.classList.remove("is-flashing");
    // Force reflow so rapid captures retrigger the flash animation.
    void shutterFlash.offsetWidth;
    shutterFlash.classList.add("is-flashing");
  };

  const loadPosterImage = () =>
    new Promise((resolve, reject) => {
      const img = new Image();
      img.onload = () => resolve(img);
      img.onerror = () => reject(new Error("Poster load failed"));
      img.src = video.poster || "./assets/hero-bg.jpg";
    });

  const downloadCanvasAsPng = (canvas, fileName) =>
    new Promise((resolve, reject) => {
      if (typeof canvas.toBlob !== "function") {
        reject(new Error("Canvas export unavailable"));
        return;
      }
      canvas.toBlob((blob) => {
        if (!blob) {
          reject(new Error("Empty image blob"));
          return;
        }
        const url = URL.createObjectURL(blob);
        const link = document.createElement("a");
        link.href = url;
        link.download = fileName;
        link.style.display = "none";
        document.body.appendChild(link);
        link.click();
        document.body.removeChild(link);
        setTimeout(() => URL.revokeObjectURL(url), 1000);
        resolve();
      }, "image/png");
    });

  const captureCurrentFrame = async () => {
    const dict = TRANSLATIONS[currentLang] || TRANSLATIONS.en;
    const currentSec = getCurrentTime();
    const stamp = formatMediaTime(currentSec);
    const safeStamp = stamp.replace(/:/g, "-");
    const activeFilter =
      filterLayer && filterLayer.style.filter ? filterLayer.style.filter : "none";

    try {
      let source;
      let width;
      let height;

      if (hasRealMedia && video.videoWidth > 0 && video.videoHeight > 0) {
        source = video;
        width = video.videoWidth;
        height = video.videoHeight;
      } else {
        const posterImg = await loadPosterImage();
        source = posterImg;
        width = posterImg.naturalWidth || 1280;
        height = posterImg.naturalHeight || 720;
      }

      const canvas = document.createElement("canvas");
      canvas.width = width;
      canvas.height = height;
      const ctx = canvas.getContext("2d");
      if (!ctx) throw new Error("2D context unavailable");

      if ("filter" in ctx) {
        ctx.filter = activeFilter;
      }
      ctx.drawImage(source, 0, 0, width, height);

      await downloadCanvasAsPng(canvas, `black-messenger-frame-${safeStamp}.png`);
      triggerShutterFlash();
      showCaptureToast(`${dict.frameCapturedPrefix} (${stamp})`);
    } catch {
      showCaptureToast(dict.frameCaptureFailed);
    }
  };

  if (captureBtn) {
    captureBtn.addEventListener("click", captureCurrentFrame);
  }

  const BUILTIN_CAPTION_TRACKS = [
    {
      id: "builtin-en",
      label: "English (EN)",
      source: "builtin",
      cues: [
        { start: 0, end: 7, text: "BLACK MESSENGER runs on genuine TDLib 1.8.70 MTProto." },
        { start: 7, end: 15, text: "Stream Telegram videos with custom seek, loop & speed controls." },
        { start: 15, end: 23, text: "Switch color presets or fine-tune contrast, brightness & saturation." },
        { start: 23, end: 31, text: "Capture the current frame as a PNG anytime with the camera button." },
        { start: 31, end: 39, text: "Multi-account sessions stay isolated with Keystore AES-256-GCM." },
        { start: 39, end: 45, text: "Load your own video and .vtt or .srt subtitles right from this menu." },
      ],
    },
    {
      id: "builtin-bn",
      label: "বাংলা (BN)",
      source: "builtin",
      cues: [
        { start: 0, end: 7, text: "BLACK MESSENGER চলে আসল TDLib 1.8.70 MTProto ইঞ্জিনে।" },
        { start: 7, end: 15, text: "সিক, লুপ ও স্পিড কন্ট্রোলসহ সহজে Telegram ভিডিও দেখুন।" },
        { start: 15, end: 23, text: "রিয়েল-টাইম কালার প্রিসেট ও কনট্রাস্ট স্লাইডার ব্যবহার করুন।" },
        { start: 23, end: 31, text: "ক্যামেরা বাটনে ট্যাপ করে যেকোনো ফ্রেম PNG হিসেবে সেভ করুন।" },
        { start: 31, end: 39, text: "Keystore AES-256-GCM দিয়ে প্রতিটি অ্যাকাউন্ট আলাদা ও সুরক্ষিত।" },
        { start: 39, end: 45, text: "এই মেনু থেকে নিজস্ব .vtt বা .srt সাবটাইটেল লোড করতে পারবেন।" },
      ],
    },
  ];

  let customCaptionTracks = [];
  let nativeCaptionTracks = [];
  let activeCaptionTrackId = null;
  let lastCaptionTrackId = null;
  let customTrackSeq = 0;

  const parseSubtitleTimestamp = (raw) => {
    const clean = String(raw || "").trim().replace(",", ".");
    const parts = clean.split(":").map((p) => Number(p));
    if (parts.some((n) => !Number.isFinite(n))) return NaN;
    if (parts.length === 3) return parts[0] * 3600 + parts[1] * 60 + parts[2];
    if (parts.length === 2) return parts[0] * 60 + parts[1];
    return NaN;
  };

  const stripSubtitleMarkup = (text) =>
    String(text || "")
      .replace(/<[^>]+>/g, "")
      .replace(/\r/g, "")
      .trim();

  const parseSubtitleFile = (rawText) => {
    const normalized = String(rawText || "").replace(/^\uFEFF/, "").replace(/\r\n/g, "\n").replace(/\r/g, "\n");
    const blocks = normalized.split(/\n{2,}/);
    const cues = [];

    blocks.forEach((block) => {
      const lines = block
        .split("\n")
        .map((line) => line.trim())
        .filter(Boolean);
      if (!lines.length) return;
      if (lines[0].toUpperCase().startsWith("WEBVTT") || lines[0].toUpperCase().startsWith("NOTE")) {
        return;
      }

      const timeLineIdx = lines.findIndex((line) => line.includes("-->"));
      if (timeLineIdx === -1) return;

      const timePart = lines[timeLineIdx];
      const [startRaw, endRest] = timePart.split("-->");
      if (!startRaw || !endRest) return;
      const endRaw = endRest.trim().split(/\s+/)[0];
      const start = parseSubtitleTimestamp(startRaw);
      const end = parseSubtitleTimestamp(endRaw);
      if (!Number.isFinite(start) || !Number.isFinite(end) || end <= start) return;

      const cueText = lines
        .slice(timeLineIdx + 1)
        .map(stripSubtitleMarkup)
        .filter(Boolean)
        .join("\n");
      if (cueText) cues.push({ start, end, text: cueText });
    });

    return cues;
  };

  const getAvailableCaptionTracks = () => {
    const list = [];
    if (!hasRealMedia) {
      list.push(...BUILTIN_CAPTION_TRACKS);
    }
    list.push(...nativeCaptionTracks);
    list.push(...customCaptionTracks);
    return list;
  };

  const getActiveCaptionTrack = () =>
    getAvailableCaptionTracks().find((track) => track.id === activeCaptionTrackId) || null;

  const syncNativeTextTracks = () => {
    nativeCaptionTracks = [];
    if (!video.textTracks || video.textTracks.length === 0) return;
    for (let i = 0; i < video.textTracks.length; i += 1) {
      const track = video.textTracks[i];
      if (track.kind !== "subtitles" && track.kind !== "captions") continue;
      // Keep native rendering hidden so the styled overlay renders cues once.
      track.mode = "hidden";
      const label = track.label || (track.language ? track.language.toUpperCase() : `Track ${i + 1}`);
      nativeCaptionTracks.push({
        id: `native-${i}`,
        label,
        source: "native",
        nativeTrack: track,
      });
    }
  };

  const renderActiveCaption = (timeSec) => {
    if (!captionOverlay || !captionTextEl) return;
    const track = getActiveCaptionTrack();
    if (!track) {
      captionTextEl.textContent = "";
      captionOverlay.hidden = true;
      return;
    }

    let text = "";
    if (track.source === "native" && track.nativeTrack) {
      const activeCues = track.nativeTrack.activeCues;
      if (activeCues && activeCues.length > 0) {
        const lines = [];
        for (let i = 0; i < activeCues.length; i += 1) {
          const cueText = stripSubtitleMarkup(activeCues[i].text);
          if (cueText) lines.push(cueText);
        }
        text = lines.join("\n");
      }
    } else if (Array.isArray(track.cues)) {
      const matched = track.cues.filter((cue) => timeSec >= cue.start && timeSec < cue.end);
      text = matched.map((cue) => cue.text).join("\n");
    }

    if (text) {
      captionTextEl.textContent = text;
      captionOverlay.hidden = false;
    } else {
      captionTextEl.textContent = "";
      captionOverlay.hidden = true;
    }
  };

  const syncCaptionToggleState = () => {
    if (!ccBtn) return;
    const dict = TRANSLATIONS[currentLang] || TRANSLATIONS.en;
    const active = Boolean(getActiveCaptionTrack());
    ccBtn.classList.toggle("is-active", active);
    ccBtn.setAttribute("aria-pressed", active ? "true" : "false");
    ccBtn.setAttribute("aria-label", active ? dict.ariaCcOff : dict.ariaCcOn);
  };

  const setCaptionMenuOpen = (open) => {
    if (!ccMenu || !ccMenuBtn) return;
    ccMenu.hidden = !open;
    ccMenuBtn.classList.toggle("is-open", open);
    ccMenuBtn.setAttribute("aria-expanded", open ? "true" : "false");
  };

  closeCaptionMenu = () => {
    setCaptionMenuOpen(false);
    setShortcutsOpen(false);
    if (controlsIdleTimer !== null) {
      window.clearTimeout(controlsIdleTimer);
      controlsIdleTimer = null;
    }
    shell.classList.remove("is-controls-idle");
  };

  const selectCaptionTrack = (trackId, announce = false) => {
    const dict = TRANSLATIONS[currentLang] || TRANSLATIONS.en;
    const tracks = getAvailableCaptionTracks();
    const matched = trackId ? tracks.find((track) => track.id === trackId) : null;

    if (matched) {
      activeCaptionTrackId = matched.id;
      lastCaptionTrackId = matched.id;
      if (announce) showCaptureToast(`${dict.captionsOnLabel}: ${matched.label}`);
    } else {
      activeCaptionTrackId = null;
      if (announce) showCaptureToast(dict.captionsOffLabel);
    }

    syncCaptionToggleState();
    renderCaptionTrackMenu();
    renderActiveCaption(getCurrentTime());
  };

  const toggleCaptions = () => {
    const dict = TRANSLATIONS[currentLang] || TRANSLATIONS.en;
    if (getActiveCaptionTrack()) {
      selectCaptionTrack(null, true);
      return;
    }

    const tracks = getAvailableCaptionTracks();
    if (!tracks.length) {
      setCaptionMenuOpen(true);
      showCaptureToast(dict.loadCaptionBtn);
      return;
    }

    const preferredLangId = currentLang === "bn" ? "builtin-bn" : "builtin-en";
    const fallbackTrack =
      tracks.find((t) => t.id === lastCaptionTrackId) ||
      tracks.find((t) => t.id === preferredLangId) ||
      tracks[0];
    selectCaptionTrack(fallbackTrack.id, true);
  };

  const renderCaptionTrackMenu = () => {
    if (!ccTrackList) return;
    const dict = TRANSLATIONS[currentLang] || TRANSLATIONS.en;
    const tracks = getAvailableCaptionTracks();
    ccTrackList.replaceChildren();

    const addOption = (id, label, isSelected) => {
      const btn = document.createElement("button");
      btn.type = "button";
      btn.className = isSelected ? "vc-cc-option is-active" : "vc-cc-option";
      btn.setAttribute("role", "menuitemradio");
      btn.setAttribute("aria-checked", isSelected ? "true" : "false");

      const labelSpan = document.createElement("span");
      labelSpan.className = "vc-cc-option-label";
      labelSpan.textContent = label;
      btn.appendChild(labelSpan);

      if (isSelected) {
        const check = document.createElement("span");
        check.className = "vc-cc-option-check";
        check.setAttribute("aria-hidden", "true");
        check.textContent = "✓";
        btn.appendChild(check);
      }

      btn.addEventListener("click", () => {
        selectCaptionTrack(id, true);
        setCaptionMenuOpen(false);
      });
      ccTrackList.appendChild(btn);
    };

    addOption(null, dict.captionsOff, !activeCaptionTrackId);
    tracks.forEach((track) => {
      addOption(track.id, track.label, activeCaptionTrackId === track.id);
    });
  };

  refreshCaptionUi = () => {
    renderCaptionTrackMenu();
    syncCaptionToggleState();
    syncPlayIcons();
    syncMuteIcons();
    syncLoopState();
    syncFullscreenIcons();
    syncSpeedLabel();
  };

  if (ccBtn) {
    ccBtn.addEventListener("click", toggleCaptions);
  }

  if (ccMenuBtn && ccMenu) {
    ccMenuBtn.addEventListener("click", (e) => {
      e.stopPropagation();
      const willOpen = ccMenu.hidden;
      if (willOpen) {
        syncNativeTextTracks();
        renderCaptionTrackMenu();
      }
      setCaptionMenuOpen(willOpen);
      if (willOpen) {
        const activeOption = ccMenu.querySelector('.vc-cc-option.is-active') || ccMenu.querySelector('[role="menuitemradio"]');
        if (activeOption) activeOption.focus();
      }
    });

    ccMenu.addEventListener("keydown", (e) => {
      const items = Array.from(ccMenu.querySelectorAll("button"));
      const idx = items.indexOf(document.activeElement);
      if (e.key === "ArrowDown") {
        e.preventDefault();
        items[(idx + 1) % items.length]?.focus();
      } else if (e.key === "ArrowUp") {
        e.preventDefault();
        items[(idx - 1 + items.length) % items.length]?.focus();
      }
    });
  }

  document.addEventListener("click", (e) => {
    if (ccWrap && !ccWrap.contains(e.target)) {
      setCaptionMenuOpen(false);
    }
  });

  if (loadCaptionBtn && captionFileInput) {
    loadCaptionBtn.addEventListener("click", () => {
      setCaptionMenuOpen(false);
      captionFileInput.click();
    });

    captionFileInput.addEventListener("change", async () => {
      const dict = TRANSLATIONS[currentLang] || TRANSLATIONS.en;
      const file = captionFileInput.files && captionFileInput.files[0];
      captionFileInput.value = "";
      if (!file) return;

      try {
        const content = await file.text();
        const cues = parseSubtitleFile(content);
        if (!cues.length) {
          showCaptureToast(dict.captionsLoadFailed);
          return;
        }
        customTrackSeq += 1;
        const cleanName = file.name.replace(/\.(vtt|srt)$/i, "").slice(0, 22) || `Track ${customTrackSeq}`;
        const newTrack = {
          id: `custom-${customTrackSeq}`,
          label: cleanName,
          source: "custom",
          cues,
        };
        customCaptionTracks.push(newTrack);
        selectCaptionTrack(newTrack.id, false);
        showCaptureToast(`${dict.captionsLoadedPrefix}: ${cleanName}`);
      } catch {
        showCaptureToast(dict.captionsLoadFailed);
      }
    });
  }

  if (video.textTracks && typeof video.textTracks.addEventListener === "function") {
    video.textTracks.addEventListener("addtrack", () => {
      syncNativeTextTracks();
      renderCaptionTrackMenu();
    });
    video.textTracks.addEventListener("removetrack", () => {
      syncNativeTextTracks();
      if (activeCaptionTrackId && !getActiveCaptionTrack()) {
        activeCaptionTrackId = null;
      }
      renderCaptionTrackMenu();
      syncCaptionToggleState();
      renderActiveCaption(getCurrentTime());
    });
  }

  setSeekVisual(0, PREVIEW_DURATION_SEC);
  syncPlayIcons();
  syncMuteIcons();
  syncLoopState();
  syncSpeedLabel();
  syncFullscreenIcons();
  setActivePreset("normal");
  syncNativeTextTracks();
  renderCaptionTrackMenu();
  syncCaptionToggleState();
  renderActiveCaption(0);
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
initVideoPreviewPlayer();
applyLanguage(detectInitialLang(), false);
loadLatestManifest();
