package app.loaders.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.loaders.AppState
import app.loaders.QualityLevels
import app.loaders.Toolchain
import app.loaders.library.LibraryEntry
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class Destination { HOME, DOWNLOADS, LIBRARY, SETTINGS, SUPPORT }
enum class SettingsPage { ROOT, APPEARANCE, DOWNLOADS, ENGINES, UPDATES, ABOUT, LICENSES }
enum class Appearance { DARK, LIGHT, SYSTEM }

/** Copy for the screens added on top of the home screen. */
class UiStrings(
    val navHome: String,
    val navDownloads: String,
    val navLibrary: String,
    val navSettings: String,
    val settingsGeneral: String,
    val settingsAppearance: String,
    val settingsAppearanceDesc: String,
    val settingsDownloads: String,
    val settingsDownloadsDesc: String,
    val settingsEngines: String,
    val settingsEnginesDesc: String,
    val settingsAdvanced: String,
    val settingsAbout: String,
    val settingsAboutDesc: String,
    val settingsLicenses: String,
    val settingsLicensesDesc: String,
    val appearanceTitle: String,
    val appearanceDark: String,
    val appearanceLight: String,
    val appearanceSystem: String,
    val languageTitle: String,
    val languageDesc: String,
    val folderTitle: String,
    val qualityTitle: String,
    val qualityDesc: String,
    val concurrencyTitle: String,
    val concurrencyDesc: String,
    val subtitlesTitle: String,
    val subtitlesDesc: String,
    val enginesTitle: String,
    val enginesDesc: String,
    val enginesUpdate: String,
    val enginesYtDlp: String,
    val enginesFfmpeg: String,
    val aboutTitle: String,
    val aboutCraftedBy: String,
    val aboutCraftedByEnglish: String,
    val aboutVersion: String,
    val aboutPrivacy: String,
    val aboutPrivacyBody: String,
    val licensesTitle: String,
    val libraryTitle: String,
    val librarySearch: String,
    val libraryAll: String,
    val libraryVideo: String,
    val libraryAudio: String,
    val libraryFailed: String,
    val libraryEmpty: String,
    val libraryEmptyHint: String,
    val libraryOpen: String,
    val libraryFolder: String,
    val libraryDelete: String,
    val libraryDetails: String,
    val libraryPath: String,
    val librarySize: String,
    val libraryQuality: String,
    val libraryDate: String,
    val librarySource: String,
    val libraryDeleteConfirm: String,
    val back: String,
    val downloadsTitle: String,
    val homeTitle: String,
    val navSupport: String,
    val supportTitle: String,
    val supportIntro: String,
    val supportDescription: String,
    val supportDiagnostics: String,
    val supportDiagnosticsDesc: String,
    val supportSend: String,
    val supportSent: String,
    val reportNotSent: String,
    val reportWait: String,
    val supportNeedDescription: String,
    val supportPrivacy: String,
    val supportLogTitle: String,
    val supportLogDesc: String,
    val supportShow: String,
    val supportHide: String,
    val supportCopy: String,
    val supportSave: String,
    val reportError: String,
    val reportCopy: String,
    val reportCopied: String,
    val supportSaved: String,
    val supportCopied: String,
    val supportNoLog: String,
    val updatesApp: String,
    val updatesCurrent: String,
    val updatesCheck: String,
    val updatesChecking: String,
    val updatesUpToDate: String,
    val updatesAvailable: String,
    val updatesDownloading: String,
    val updatesReady: String,
    val updatesFailed: String,
    val updatesHint: String,
    val updatesInstall: String,
    val whatsNew: String,
    val whatsNewNone: String,
    val confirmDeleteTitle: String,
    val confirmDeleteBody: String,
    val confirmDelete: String,
    val keepIt: String,
    val containerTitle: String,
    val containerAuto: String,
    val containerMp4: String,
    val containerWebm: String,
    val containerHint: String,
    val updatesPrivacy: String,
    val updatesWaitDownloads: String,
    val updateNotWritable: String,
    val updatesUseInstaller: String,
    val updateNeedsInstaller: String,
    val closeTitle: String,
    val closeBody: String,
    val closeConfirm: String,
    val closeCancel: String,
    val enginesEngine: String,
    val enginesDenoOn: String,
    val enginesDenoOff: String,
    val enginesUpToDate: String,
    val enginesFetching: String,
    val enginesCheck: String,
    val enginesUpdated: String,
)

fun uiStrings(ar: Boolean): UiStrings = if (ar) UiStrings(
    navHome = "الرئيسية",
    navDownloads = "التحميلات",
    navLibrary = "المكتبة",
    navSettings = "الإعدادات",
    settingsGeneral = "عام",
    settingsAppearance = "المظهر",
    settingsAppearanceDesc = "الوضع الغامق أو الفاتح",
    settingsDownloads = "التحميلات",
    settingsDownloadsDesc = "المجلد والجودة والترجمة والتزامن",
    settingsEngines = "المحرّكات",
    settingsEnginesDesc = "yt-dlp و ffmpeg",
    settingsAdvanced = "متقدّم",
    settingsAbout = "عن التطبيق",
    settingsAboutDesc = "الإصدار والخصوصية",
    settingsLicenses = "التراخيص",
    settingsLicensesDesc = "تراخيص المكتبات المستخدمة",
    appearanceTitle = "المظهر",
    appearanceDark = "غامق",
    appearanceLight = "فاتح",
    appearanceSystem = "حسب النظام",
    languageTitle = "اللغة",
    languageDesc = "عربي أو إنجليزي",
    folderTitle = "مجلد التحميل",
    qualityTitle = "الجودة الافتراضية",
    qualityDesc = "اللي بتتختار أول ما تفتح التطبيق",
    concurrencyTitle = "عدد التحميلات المتزامنة",
    concurrencyDesc = "من 1 إلى 4 تحميلات في نفس الوقت",
    subtitlesTitle = "تحميل الترجمة",
    subtitlesDesc = "بتنزل جنب الفيديو لو متاحة",
    enginesTitle = "المحرّكات",
    enginesDesc = "الأدوات اللي بتنزّل الفيديو، بتتحدّث من GitHub",
    enginesUpdate = "تحديث دلوقتي",
    enginesYtDlp = "yt-dlp",
    enginesFfmpeg = "ffmpeg",
    aboutTitle = "عن التطبيق",
    aboutCraftedBy = "صنع بكل حب بواسطة زياد يحيى",
    aboutCraftedByEnglish = "Made with love by Ziad Yahya",
    aboutVersion = "الإصدار",
    aboutPrivacy = "الخصوصية",
    aboutPrivacyBody = "مفيش تتبّع ولا إحصائيات ولا حسابات. الإنترنت بيستخدم في تحميل الأدوات والفيديوهات اللي بتطلبها بس.",
    licensesTitle = "التراخيص",
    libraryTitle = "المكتبة",
    librarySearch = "ابحث بالاسم",
    libraryAll = "الكل",
    libraryVideo = "فيديو",
    libraryAudio = "صوت",
    libraryFailed = "فشل",
    libraryEmpty = "المكتبة فاضية",
    libraryEmptyHint = "أي حاجة بتنزّلها بتتحفظ هنا",
    libraryOpen = "فتح",
    libraryFolder = "المجلد",
    libraryDelete = "مسح",
    libraryDetails = "التفاصيل",
    libraryPath = "المسار",
    librarySize = "الحجم",
    libraryQuality = "الجودة",
    libraryDate = "التاريخ",
    librarySource = "المصدر",
    libraryDeleteConfirm = "أكيد عايز تمسح الملف؟",
    back = "رجوع",
    downloadsTitle = "التحميلات",
    homeTitle = "الرئيسية",
    navSupport = "الدعم",
    supportTitle = "الدعم",
    supportIntro = "اكتب اللي حصل، والبلاغ هيوصل لصاحب التطبيق على طول، من غير حساب GitHub.",
    supportDescription = "وصف المشكلة (مطلوب)",
    supportDiagnostics = "ابعت تفاصيل تقنية",
    supportDiagnosticsDesc = "إصدار التطبيق والنظام وملخص منضّف للخطأ، من غير أي روابط أو مسارات أو أسماء",
    supportSend = "إرسال",
    supportSent = "اتبعتت، شكرًا",
    reportNotSent = "البلاغ ماتبعتش ({why}). النص متنسخ، ابعتلي بيه",
    reportWait = "البلاغ ماتبعتش (السيرفر قال استنى شوية). النص متنسخ، ابعتلي بيه",
    supportNeedDescription = "اكتب وصف المشكلة الأول",
    supportPrivacy = "مفيش تتبّع. اللي بيتبعت هو اللي مكتوب فوق بس، والبلاغ بينشر في صفحة مشاكل التطبيق العامة، فمتحطش فيه حاجة خاصة زي رقمك أو إيميلك.",
    supportLogTitle = "سجل التشغيل",
    supportLogDesc = "آخر جزء من السجل، لو حبيت تقراه أو تبعته.",
    supportShow = "اعرض",
    supportHide = "اقفل",
    supportCopy = "انسخ",
    supportSave = "احفظ اللوج",
    reportError = "أبلغ عن الخطأ",
    reportCopy = "انسخ البلاغ",
    reportCopied = "اتنسخ",
    supportSaved = "اتحفظ في {path}",
    supportCopied = "اتنسخ",
    supportNoLog = "مفيش سجل لسه.",
    updatesApp = "تحديث التطبيق",
    updatesCurrent = "الإصدار الحالي",
    updatesCheck = "اتأكد من التحديثات",
    updatesChecking = "بيسأل GitHub...",
    updatesUpToDate = "إنت على آخر إصدار",
    updatesAvailable = "فيه إصدار جديد {v}",
    updatesDownloading = "بينزّل التحديث...",
    updatesReady = "خلص التحديث، التطبيق هيفتح تاني لوحده",
    updatesFailed = "التحديث مكمّلش، وإنت لسه على النسخة القديمة",
    updatesHint = "الفحص قراءة بس من GitHub، من غير أي بيانات عنك.",
    updatesInstall = "تحديث",
    whatsNew = "الجديد في {v}",
    whatsNewNone = "مفيش تغييرات مكتوبة للإصدار ده.",
    confirmDeleteTitle = "تحذف الملف؟",
    confirmDeleteBody = "الملف هيتشال من الجهاز مش من القايمة بس.",
    confirmDelete = "امسح",
    keepIt = "سيبها",
    containerTitle = "الصيغة النهائية للفيديو",
    containerAuto = "تلقائي",
    containerMp4 = "MP4",
    containerWebm = "WEBM",
    containerHint = "تلقائي معناها MP4، إلا لو الفيديو والصوت الاتنين WEBM.",
    updatesPrivacy = "التحديث بيتفك جنب مجلد التطبيق، وبعد ما التطبيق يقفل بيتعمل تبديل: القديم يتنحى والجديد ياخد مكانه، ولو الجديد مقلعتش القديم بيرجع. مفيش ملفات بتتكتب فوق نسخة شغالة.",
    updatesWaitDownloads = "فيه تحميل شغال. استنى يخلص الأول، التحديث بيقفل التطبيق.",
    updateNotWritable = "مجلد التطبيق مش قابل للكتابة، فمش هقدر أستبدل الملفات. انقله لمكان تقدر تكتب فيه (زي مجلد المستخدم أو Downloads) وجرب تاني.",
    updatesUseInstaller = "ثبّت بالمُثبِّت",
    updateNeedsInstaller = "التحديث نزّل بس مش عارف يستبدل ملفات البرنامج. المُثبِّت بيعمل نفس الشغل، وإعداداتك ومجلد التحميل مش هيتلمسوا.",
    closeTitle = "فيه تحميل لسه شغال",
    closeBody = "فيه {n} تحميل لسه شغال. لو قفلت لودرز دلوقتي التحميل هيقف وملفه هيبقى ناقص.",
    closeConfirm = "اقفل على أي حال",
    closeCancel = "سيبني أكمّل",
    enginesEngine = "محرك التحميل",
    enginesDenoOn = "محرك الجافاسكريبت موجود",
    enginesDenoOff = "محرك الجافاسكريبت مش موجود",
    enginesUpToDate = "محدّث بالفعل ({v})",
    enginesFetching = "بينزّل {v}",
    enginesCheck = "اتأكد من التحديث",
    enginesUpdated = "اتحدّث لـ {v}",
) else UiStrings(
    navHome = "Home",
    navDownloads = "Downloads",
    navLibrary = "Library",
    navSettings = "Settings",
    settingsGeneral = "General",
    settingsAppearance = "Appearance",
    settingsAppearanceDesc = "Dark or light mode",
    settingsDownloads = "Downloads",
    settingsDownloadsDesc = "Folder, quality, subtitles, concurrency",
    settingsEngines = "Engines",
    settingsEnginesDesc = "yt-dlp and ffmpeg",
    settingsAdvanced = "Advanced",
    settingsAbout = "About",
    settingsAboutDesc = "Version and privacy",
    settingsLicenses = "Licenses",
    settingsLicensesDesc = "Libraries this app uses",
    appearanceTitle = "Appearance",
    appearanceDark = "Dark",
    appearanceLight = "Light",
    appearanceSystem = "Follow system",
    languageTitle = "Language",
    languageDesc = "Arabic or English",
    folderTitle = "Download folder",
    qualityTitle = "Default quality",
    qualityDesc = "Pre-selected when the app opens",
    concurrencyTitle = "Simultaneous downloads",
    concurrencyDesc = "One to four at a time",
    subtitlesTitle = "Download subtitles",
    subtitlesDesc = "Saved next to the video when available",
    enginesTitle = "Engines",
    enginesDesc = "The tools that do the downloading, updated from GitHub",
    enginesUpdate = "Update now",
    enginesYtDlp = "yt-dlp",
    enginesFfmpeg = "ffmpeg",
    aboutTitle = "About",
    aboutCraftedBy = "Made with love by Ziad Yahya",
    aboutCraftedByEnglish = "Made with love by Ziad Yahya",
    aboutVersion = "Version",
    aboutPrivacy = "Privacy",
    aboutPrivacyBody = "No tracking, no analytics, no accounts. The network is used only to fetch the tools and the videos you ask for.",
    licensesTitle = "Licenses",
    libraryTitle = "Library",
    librarySearch = "Search by name",
    libraryAll = "All",
    libraryVideo = "Video",
    libraryAudio = "Audio",
    libraryFailed = "Failed",
    libraryEmpty = "The library is empty",
    libraryEmptyHint = "Everything you download lands here",
    libraryOpen = "Open",
    libraryFolder = "Folder",
    libraryDelete = "Delete",
    libraryDetails = "Details",
    libraryPath = "Path",
    librarySize = "Size",
    libraryQuality = "Quality",
    libraryDate = "Date",
    librarySource = "Source",
    libraryDeleteConfirm = "Delete this file?",
    back = "Back",
    downloadsTitle = "Downloads",
    homeTitle = "Home",
    navSupport = "Support",
    supportTitle = "Support",
    supportIntro = "Describe what happened and it goes straight to the app's author. No GitHub account needed.",
    supportDescription = "What happened? (required)",
    supportDiagnostics = "Attach technical details",
    supportDiagnosticsDesc = "App version, OS, and a cleaned-up error summary. No links, paths or names",
    supportSend = "Send",
    supportSent = "Sent, thank you",
    reportNotSent = "The report was not sent ({why}). The text is copied, send it to me",
    reportWait = "The report was not sent (the server asked to wait a bit). The text is copied, send it to me",
    supportNeedDescription = "Write the description first",
    supportPrivacy = "No tracking. Only what you see above is sent, and the report is posted in the app's public issue tracker, so do not put anything private in it.",
    supportLogTitle = "Activity log",
    supportLogDesc = "The last part of the run log, if you want to read it or send it.",
    supportShow = "Show",
    supportHide = "Hide",
    supportCopy = "Copy",
    supportSave = "Save log",
    reportError = "Report this error",
    reportCopy = "Copy report",
    reportCopied = "Copied",
    supportSaved = "Saved to {path}",
    supportCopied = "Copied",
    supportNoLog = "No log yet.",
    updatesApp = "App updates",
    updatesCurrent = "Current version",
    updatesCheck = "Check for updates",
    updatesChecking = "Asking GitHub...",
    updatesUpToDate = "You are on the latest version",
    updatesAvailable = "Version {v} is available",
    updatesDownloading = "Downloading the update...",
    updatesReady = "Update ready, the app will restart",
    updatesFailed = "The update failed, the current app is untouched",
    updatesHint = "The check is a plain read from GitHub, with nothing about you in it.",
    updatesInstall = "Update",
    whatsNew = "What's new in {v}",
    whatsNewNone = "No written changes for this version.",
    confirmDeleteTitle = "Delete this file?",
    confirmDeleteBody = "The file is removed from your disk, not just from this list.",
    confirmDelete = "Delete",
    keepIt = "Keep it",
    containerTitle = "Output container",
    containerAuto = "Auto",
    containerMp4 = "MP4",
    containerWebm = "WEBM",
    containerHint = "Auto means MP4, unless both the video and audio streams are WEBM.",
    updatesPrivacy = "The update is unpacked next to the app folder. After the app closes the two are swapped by rename: the old folder steps aside and the new one takes its place. If the new build does not start, the old folder comes back. No file is ever copied over a running install.",
    updatesWaitDownloads = "A download is running. Let it finish first, the update closes the app.",
    updateNotWritable = "The app folder is not writable, so the files cannot be replaced. Move the app folder somewhere writable (your user folder or Downloads) and try again.",
    updatesUseInstaller = "Install with the installer",
    updateNeedsInstaller = "The update downloaded but could not replace the app files. The installer does the same job, and your settings and download folder are not touched.",
    closeTitle = "A download is still running",
    closeBody = "There is {n} download still running. If you close LOADERS now it stops, and its file is left incomplete.",
    closeConfirm = "Close anyway",
    closeCancel = "Keep downloading",
    enginesEngine = "Download engine",
    enginesDenoOn = "JavaScript runtime ready",
    enginesDenoOff = "JavaScript runtime missing",
    enginesUpToDate = "Already up to date, nothing to download ({v})",
    enginesFetching = "Downloading {v}",
    enginesCheck = "Check for engine updates",
    enginesUpdated = "Updated to {v}",
)

@Composable
fun SettingsRoot(state: AppState, s: UiStrings) {
    val page = state.settingsPage.value
    if (page == SettingsPage.ROOT) {
        val rootState = androidx.compose.foundation.lazy.rememberLazyListState()
        androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
        LazyColumn(state = rootState, modifier = Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(end = 10.dp, bottom = Space.xl)) {
            item {
                SectionHeader(s.settingsGeneral)
                LoadersCard {
                    NavRow(Icons.Outlined.Palette, s.settingsAppearance, s.settingsAppearanceDesc, state.appearanceLabel(s)) { state.settingsPage.value = SettingsPage.APPEARANCE }
                    Divider()
                    NavRow(Icons.Outlined.Download, s.settingsDownloads, s.settingsDownloadsDesc) { state.settingsPage.value = SettingsPage.DOWNLOADS }
                    Divider()
                    NavRow(Icons.Outlined.SystemUpdate, s.settingsEngines, s.settingsEnginesDesc) { state.settingsPage.value = SettingsPage.ENGINES }
                    Divider()
                    NavRow(Icons.Outlined.SystemUpdate, s.updatesApp, s.updatesHint) { state.settingsPage.value = SettingsPage.UPDATES }
                }
            }
            item {
                SectionHeader(s.settingsAbout)
                LoadersCard {
                    NavRow(Icons.Outlined.Info, s.settingsAbout, s.settingsAboutDesc) { state.settingsPage.value = SettingsPage.ABOUT }
                    Divider()
                    NavRow(Icons.Outlined.VerifiedUser, s.settingsLicenses, s.settingsLicensesDesc) { state.settingsPage.value = SettingsPage.LICENSES }
                    Divider()
                    NavRow(Icons.Outlined.Email, s.navSupport, s.supportIntro) { state.destination.value = Destination.SUPPORT }
                }
            }
        }
        app.loaders.ui.LoadersScrollbar(
            adapter = androidx.compose.foundation.rememberScrollbarAdapter(rootState),
            modifier = Modifier.align(androidx.compose.ui.Alignment.CenterEnd).fillMaxHeight(),
        )
        }
        return
    }

    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = Space.sm)) {
            IconButton(onClick = { state.settingsPage.value = SettingsPage.ROOT }) {
                Icon(Icons.Outlined.ArrowBack, contentDescription = s.back, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
                when (page) {
                    SettingsPage.APPEARANCE -> s.appearanceTitle
                    SettingsPage.DOWNLOADS -> s.settingsDownloads
                    SettingsPage.ENGINES -> s.enginesTitle
                    SettingsPage.UPDATES -> s.updatesApp
                    SettingsPage.ABOUT -> s.aboutTitle
                    SettingsPage.LICENSES -> s.licensesTitle
                    SettingsPage.ROOT -> ""
                },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        when (page) {
            SettingsPage.APPEARANCE -> AppearancePage(state, s)
            SettingsPage.DOWNLOADS -> DownloadsSettingsPage(state, s)
            SettingsPage.ENGINES -> EnginesPage(state, s)
            SettingsPage.UPDATES -> UpdatesPage(state, s)
            SettingsPage.ABOUT -> AboutPage(state, s)
            SettingsPage.LICENSES -> LicensesPage(state, s)
            SettingsPage.ROOT -> Unit
        }
    }
}

@Composable
private fun AppearancePage(state: AppState, s: UiStrings) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        SectionHeader(s.appearanceTitle)
        LoadersCard {
            ChoiceRow(s.appearanceDark, state.appearance.value == Appearance.DARK) { state.setAppearance(Appearance.DARK) }
            Divider()
            ChoiceRow(s.appearanceLight, state.appearance.value == Appearance.LIGHT) { state.setAppearance(Appearance.LIGHT) }
            Divider()
            ChoiceRow(s.appearanceSystem, state.appearance.value == Appearance.SYSTEM) { state.setAppearance(Appearance.SYSTEM) }
        }
        SectionHeader(s.languageTitle)
        LoadersCard {
            ChoiceRow("العربية", state.lang.value == app.loaders.Lang.AR) { state.setLang(app.loaders.Lang.AR) }
            Divider()
            ChoiceRow("English", state.lang.value == app.loaders.Lang.EN) { state.setLang(app.loaders.Lang.EN) }
        }
    }
}

@Composable
private fun ChoiceRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = Space.md, vertical = Space.sm),
    ) {
        Text(
            label,
            style = MaterialTheme.typography.titleSmall,
            color = if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Text("✓", color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.titleSmall)
        }
    }
}

@Composable
private fun DownloadsSettingsPage(state: AppState, s: UiStrings) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        SectionHeader(s.folderTitle)
        LoadersCard {
            NavRow(
                Icons.Outlined.FolderOpen,
                state.downloadDir.value.absolutePath,
                null,
                s.libraryFolder,
            ) { state.pickFolder() }
            Divider()
            SwitchRow(Icons.Outlined.Download, s.subtitlesTitle, s.subtitlesDesc, state.subtitles.value) { state.setSubtitles(it) }
        }
        SectionHeader(s.qualityTitle)
        LoadersCard {
            QualityLevels.all.forEachIndexed { index, quality ->
                if (index > 0) Divider()
                ChoiceRow(quality.label(state.lang.value), state.quality.value.id == quality.id) { state.setQuality(quality) }
            }
        }
        SectionHeader(s.containerTitle)
        LoadersCard {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(Space.md),
            ) {
                listOf(
                    "auto" to s.containerAuto,
                    "mp4" to s.containerMp4,
                    "webm" to s.containerWebm,
                ).forEach { (key, label) ->
                    val selected = state.container.value == key
                    Surface(
                        color = if (selected) MaterialTheme.colorScheme.secondary else Color.Transparent,
                        shape = PillShape,
                        modifier = Modifier
                            .clip(PillShape)
                            .border(1.dp, if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant, PillShape)
                            .clickable { state.setContainer(key) },
                    ) {
                        Text(
                            label,
                            color = if (selected) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(Space.xs))
            Text(
                s.containerHint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Space.md, vertical = Space.xs),
            )
        }
        SectionHeader(s.concurrencyTitle)
        LoadersCard {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(Space.md)) {
                Text(
                    "${state.concurrency.value}",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.secondary,
                )
                Spacer(Modifier.width(Space.md))
                Column(Modifier.weight(1f)) {
                    Text(s.concurrencyTitle, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                    Text(s.concurrencyDesc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton(onClick = { state.setConcurrency(state.concurrency.value - 1) }) { Text("−") }
                TextButton(onClick = { state.setConcurrency(state.concurrency.value + 1) }) { Text("+") }
            }
        }
    }
}

@Composable
private fun EnginesPage(state: AppState, s: UiStrings) {
    val toolchain = remember { Toolchain(app.loaders.AppPaths.binDir) }
    // Read what is installed as soon as the page opens: a button that cannot say
    // what you have cannot say whether an update is worth its data.
    val installed = remember { androidx.compose.runtime.mutableStateOf(state.engineInstalled.value) }
    remember {
        if (installed.value.isBlank()) {
            kotlin.concurrent.thread(isDaemon = true) {
                val version = toolchain.installedVersion()
                installed.value = version
                state.engineInstalled.value = version
            }
        }
        true
    }
    val denoPresent = remember { toolchain.deno() != null }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        SectionHeader(s.enginesTitle)
        LoadersCard {
            Text(
                s.enginesDesc,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Space.md, vertical = Space.xs),
            )
            Divider()
            Row(Modifier.padding(Space.md), verticalAlignment = Alignment.CenterVertically) {
                Text(s.enginesEngine, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                Text(
                    listOf(
                        "yt-dlp " + state.engineInstalled.value.ifBlank { installed.value }.ifBlank { "—" },
                        if (denoPresent) s.enginesDenoOn else s.enginesDenoOff,
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (denoPresent) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Divider()
            NavRow(Icons.Outlined.Code, s.enginesYtDlp, toolchain.ytDlp()?.absolutePath ?: "—", null) { state.updateEngines() }
            Divider()
            NavRow(Icons.Outlined.Code, s.enginesFfmpeg, toolchain.ffmpeg()?.absolutePath ?: "—", null) { state.updateEngines() }
            Divider()
            Row(Modifier.padding(Space.md), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    when {
                        state.toolState.value == app.loaders.ToolState.FETCHING ->
                            "${(state.toolProgress.value * 100).toInt()}%  " + s.enginesFetching.replace(
                                "{v}",
                                state.engineLatest.value.ifBlank { "yt-dlp" },
                            )
                        state.engineNote.value == "uptodate" ->
                            s.enginesUpToDate.replace("{v}", state.engineInstalled.value.ifBlank { "yt-dlp" })
                        state.engineNote.value == "updated" ->
                            s.enginesUpdated.replace("{v}", state.engineInstalled.value.ifBlank { "yt-dlp" })
                        else -> ""
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = { state.updateEngines() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary,
                    ),
                    shape = PillShape,
                ) { Text(s.enginesCheck) }
            }
        }
    }
}

@Composable
private fun AboutPage(state: AppState, s: UiStrings) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        SectionHeader(s.aboutTitle)
        LoadersCard {
            Row(Modifier.padding(Space.md)) {
                Text(s.aboutVersion, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                Text(app.loaders.updates.APP_VERSION, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Divider()
            Column(Modifier.padding(Space.md)) {
                Text(s.aboutPrivacy, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(Space.xxs))
                Text(s.aboutPrivacyBody, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        // The same pill the Android build carries, so the two apps sign off alike.
        Spacer(Modifier.height(Space.md))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            Surface(
                shape = PillShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = Space.md, vertical = Space.xs),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.xs),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Favorite,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(16.dp),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            s.aboutCraftedBy,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        // The signature reads the same on both platforms: the Arabic line and the
                        // English line both belong here, and the English one is skipped when it
                        // would only repeat the localized line.
                        if (s.aboutCraftedByEnglish != s.aboutCraftedBy) {
                            Text(
                                s.aboutCraftedByEnglish,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LicensesPage(state: AppState, s: UiStrings) {
    val items = listOf(
        "yt-dlp" to "Unlicense",
        "FFmpeg" to "LGPL 2.1+",
        "Kotlin" to "Apache 2.0",
        "Compose Multiplatform" to "Apache 2.0",
        "IBM Plex Sans Arabic" to "SIL OFL 1.1",
        "Space Grotesk" to "SIL OFL 1.1",
        "JetBrains Mono" to "SIL OFL 1.1",
    )
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        SectionHeader(s.licensesTitle)
        LoadersCard {
            items.forEachIndexed { index, item ->
                if (index > 0) Divider()
                Row(Modifier.padding(horizontal = Space.md, vertical = Space.sm)) {
                    Text(item.first, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                    Text(item.second, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
fun LibraryScreen(state: AppState, s: UiStrings) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("all") }
    val entries = state.libraryEntries.filter { entry ->
        val matchesQuery = query.isBlank() || entry.title.contains(query, ignoreCase = true)
        val matchesFilter = when (filter) {
            "video" -> entry.kind == "video"
            "audio" -> entry.kind == "audio"
            "failed" -> entry.status == "failed"
            else -> true
        }
        matchesQuery && matchesFilter
    }

    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
            placeholder = { Text(s.librarySearch, style = MaterialTheme.typography.bodyMedium) },
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.secondary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
        )
        Spacer(Modifier.height(Space.sm))
        Row(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
            listOf("all" to s.libraryAll, "video" to s.libraryVideo, "audio" to s.libraryAudio, "failed" to s.libraryFailed).forEach { (key, label) ->
                FilterChip(label, filter == key) { filter = key }
            }
        }
        Spacer(Modifier.height(Space.sm))
        if (entries.isEmpty()) {
            EmptyState(s.libraryEmpty, s.libraryEmptyHint, Modifier.weight(1f))
        } else {
            val libraryState = androidx.compose.foundation.lazy.rememberLazyListState()
            androidx.compose.foundation.layout.Box(Modifier.weight(1f).fillMaxWidth()) {
                LazyColumn(state = libraryState, modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                    items(entries, key = { it.id }) { entry -> LibraryRow(entry, state, s) }
                }
                app.loaders.ui.LoadersScrollbar(
                    adapter = androidx.compose.foundation.rememberScrollbarAdapter(libraryState),
                    modifier = Modifier.align(androidx.compose.ui.Alignment.CenterEnd).fillMaxHeight(),
                )
            }
        }
    }
}

@Composable
private fun FilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        color = if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = PillShape,
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = Space.md, vertical = Space.xs),
        )
    }
}

@Composable
private fun LibraryRow(entry: LibraryEntry, state: AppState, s: UiStrings) {
    var expanded by remember { mutableStateOf(false) }
    val exists = entry.file.exists()
    LoadersCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (entry.thumbPath.isNotBlank()) {
                Thumb(entry.thumbPath, Modifier.width(88.dp).height(50.dp))
            } else {
                Box(Modifier.width(88.dp).height(50.dp), contentAlignment = Alignment.Center) {
                    Icon(
                        if (entry.kind == "audio") Icons.Outlined.PlayArrow else Icons.Outlined.VideoLibrary,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Spacer(Modifier.width(Space.md))
            Column(Modifier.weight(1f)) {
                Text(
                    entry.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOf(entry.sizeText(), entry.quality, formatDate(entry.timestamp)).filter { it.isNotBlank() }.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (entry.status == "failed") {
                StatusBadge(s.libraryFailed, MaterialTheme.colorScheme.error)
            } else if (!exists) {
                StatusBadge("—", MaterialTheme.colorScheme.outline)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = Space.xs)) {
            TextButton(onClick = { expanded = !expanded }) { Text(s.libraryDetails) }
            Spacer(Modifier.weight(1f))
            if (exists && entry.status != "failed") {
                TextButton(onClick = { state.openEntry(entry) }) { Text(s.libraryOpen) }
                TextButton(onClick = { state.openFolder(entry.file.parentFile ?: state.downloadDir.value) }) { Text(s.libraryFolder) }
            }
            var confirmingDelete by remember { mutableStateOf(false) }
            TextButton(onClick = { confirmingDelete = true }) {
                Text(s.libraryDelete, color = MaterialTheme.colorScheme.error)
            }
            if (confirmingDelete) {
                LoadersConfirmDialog(
                    title = s.confirmDeleteTitle,
                    body = s.confirmDeleteBody,
                    confirmLabel = s.confirmDelete,
                    cancelLabel = s.keepIt,
                    onConfirm = {
                        confirmingDelete = false
                        state.deleteEntry(entry)
                    },
                    onDismiss = { confirmingDelete = false },
                )
            }
        }
        if (expanded) {
            Column(Modifier.padding(top = Space.xs)) {
                DetailLine(s.libraryPath, entry.path)
                if (entry.sizeText().isNotBlank()) DetailLine(s.librarySize, entry.sizeText())
                DetailLine(s.libraryQuality, entry.quality)
                DetailLine(s.libraryDate, formatDate(entry.timestamp))
                if (entry.url.isNotBlank()) DetailLine(s.librarySource, entry.url)
                if (entry.error.isNotBlank()) DetailLine(s.libraryFailed, entry.error)
            }
        }
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(88.dp),
        )
        Text(
            ltr(value),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun formatDate(timestamp: Long): String {
    if (timestamp <= 0L) return ""
    return runCatching {
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(timestamp))
    }.getOrDefault("")
}
