package app.loaders.updates

/**
 * What actually changed in each version, written by hand when that version
 * ships. The update area shows the entry for the version being installed: the
 * new version before the update, the same version again after it restarts.
 * A version with no entry gets a neutral line, never a made-up summary.
 */
object Changelog {

    private class Entry(val en: List<String>, val ar: List<String>)

    private val entries: Map<String, Entry> = mapOf(
        "0.7.4" to Entry(
            en = listOf(
                "An update now checks what an app image really holds, so it installs instead of stopping on a file no build makes.",
                "The engines page compares the yt-dlp you have with the latest and says you are up to date, instead of downloading it again.",
                "Download folder and settings live outside the app folder, so an update cannot touch them.",
                "QR code in the rail opens the Android app.",
                "Support shows the last part of the run log, to copy or send.",
                "This changelog: the real changes of each version, in the update area.",
            ),
            ar = listOf(
                "التحديث بقى بيتأكد من اللي جوه صورة التطبيق، فبيركّب بدل ما يقف على ملف مفيش نسخة بتعمله.",
                "صفحة المحركات بتقارن yt-dlp اللي عندك بأحدث إصدار وتقولك إنك على آخر إصدار بدل ما تنزّله تاني.",
                "مجلد التحميل والإعدادات بقوا بره مجلد التطبيق، فالتحديث مش بيمسهم.",
                "كود QR في الشريط بيفتح تطبيق أندرويد.",
                "صفحة الدعم بتعرض آخر جزء من سجل التشغيل، تنسخه أو تبعته.",
                "قايمة التغييرات دي: اللي اتغيّر فعلاً في كل إصدار، جوه صفحة التحديث.",
            ),
        ),
        "0.7.3" to Entry(
            en = listOf(
                "Download problems are said in plain language: a missing folder, not enough free space, a link that refuses the download.",
                "Arabic titles keep their characters instead of turning into question marks.",
                "A JavaScript runtime is fetched on first run, so links that need one work.",
                "The Downloads row no longer moves when the activity indicator appears.",
            ),
            ar = listOf(
                "مشاكل التحميل بقت بكلام واضح: مجلد مش موجود، مساحة مش كفاية، لينك رافض التحميل.",
                "العناوين العربية بقت بتحافظ على حروفها بدل ما تتحول لعلامات استفهام.",
                "بيتظبط JavaScript runtime أول تشغيل، فاللينكات اللي محتاجاه بتشتغل.",
                "صف التحميلات مبقاش بيتحرك لما مؤشر النشاط يظهر.",
            ),
        ),
        "0.7.2" to Entry(
            en = listOf(
                "Asks before closing while a download is running.",
                "A crash writes a log and says where it is, instead of the window vanishing.",
                "The window remembers its size and position.",
                "One place for the update check.",
            ),
            ar = listOf(
                "بيسأل قبل ما يقفل وفيه تحميل شغال.",
                "لو حصل كراش بيتكتب سجل ويقولك مكانه، بدل ما الشباك يختفي.",
                "الشباك بيفتكر مقاسه ومكانه.",
                "فحص التحديث بقى في مكان واحد.",
            ),
        ),
        "0.7.1" to Entry(
            en = listOf(
                "Fixed a crash when scrolling nested lists.",
                "Deleting a download asks first.",
                "The format picker closes after a download starts.",
            ),
            ar = listOf(
                "اتصلّح كراش وقت تمرير القوايم المتداخلة.",
                "مسح تحميل بقى بيسأل الأول.",
                "قايمة الصيغ بتتقفل بعد ما التحميل يبدأ.",
            ),
        ),
        "0.7.0" to Entry(
            en = listOf(
                "Downloads are saved as H.264/AAC mp4, so they play everywhere.",
                "Settings sub-pages scroll.",
            ),
            ar = listOf(
                "التحميلات بتتحفظ H.264/AAC mp4، فبتشتغل في أي مكان.",
                "صفحات الإعدادات الفرعية بتتمرر.",
            ),
        ),
        "0.6.0" to Entry(
            en = listOf(
                "Updates install by staging a new copy next to the app and swapping folders, so a half-copied app is never left behind.",
            ),
            ar = listOf(
                "التحديث بيتفك جنب التطبيق وبعدين بيتعمل تبديل للمجلدات، فمفيش نسخة نصف منسوخة.",
            ),
        ),
    )

    private fun normalise(version: String): String =
        version.trim().removePrefix("v").removePrefix("V").trim()

    fun has(version: String): Boolean = entries.containsKey(normalise(version))

    /** The lines for a version, or an empty list when this version has no entry. */
    fun lines(version: String, arabic: Boolean): List<String> {
        val entry = entries[normalise(version)] ?: return emptyList()
        return if (arabic) entry.ar else entry.en
    }
}
