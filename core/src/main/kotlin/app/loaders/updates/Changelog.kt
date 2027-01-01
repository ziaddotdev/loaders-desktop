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
        "0.7.7" to Entry(
            en = listOf(
                "A report that does not go out now says why: the relay's own reason, or that it asked to wait a moment when it has seen too many reports from one network, instead of one generic sentence.",
                "When a report fails, the whole report is copied to the clipboard and the screen says so, in Support and on the banner that appears when an update fails. Nothing the person typed is lost when the relay cannot be reached.",
                "About signs the app the way the Android build does: صنع بكل حب بواسطة زياد يحيى with Made with love by Ziad Yahya underneath it, in the same pill at the bottom of the screen.",
            ),
            ar = listOf(
                "البلاغ اللي مابيتبعتش بقى يقول السبب: سبب السيرفر نفسه، أو إنه طلب استنى شوية لما يكون شاف بلاغات كتير من نفس الشبكة، بدل جملة عامة واحدة.",
                "لما الإرسال يفشل، البلاغ كله بيتنسخ للكليبورد والشاشة بتقول كده، في صفحة الدعم وعلى بانر فشل التحديث. اللي كتبه المستخدم مش بيضيع لما السيرفر مايتوصلش.",
                "صفحة عن التطبيق بقت بتوقّع زي نسخة الأندرويد: «صنع بكل حب بواسطة زياد يحيى» وتحتها «Made with love by Ziad Yahya»، في نفس الشكل تحت آخر الصفحة.",
            ),
        ),
        "0.7.6" to Entry(
            en = listOf(
                "Reporting a problem goes to LOADERS' own relay now, not a Google form. One button sends it, and it arrives as an issue on the public repo without you needing a GitHub account. Links, paths and names are stripped out of the technical part before it leaves, and nothing else about you is sent.",
                "The same report button is in Support and on the banner that appears when an update fails, so an error can be sent from wherever you meet it.",
                "Arabic is one voice across the whole app: the buttons carry the Egyptian verb for downloading, one noun names the idea everywhere, the formal words that had crept in are gone, and counts now read correctly instead of one fixed noun glued to any number.",
                "Smaller fixes: the support screen no longer says the report goes to the Android form, the privacy line says plainly that a report is published publicly, and the time-left and subtitle labels read properly.",
            ),
            ar = listOf(
                "الإبلاغ عن مشكلة بقى رايح لسيرفر لودرز نفسه بدل جوجل فورم: زرار واحد بيبعته، وبيوصل كبلاغ على الريبو العام من غير ما تحتاج حساب GitHub. اللينكات والمسارات والأسماء بتتشال من الجزء التقني قبل ما يتبعت، ومفيش أي حاجة تانية عنك بتبعت.",
                "نفس زرار الإبلاغ موجود في صفحة الدعم وعلى البانر اللي بيظهر لما التحديث يفشل، فالخطأ ينفع يتبعت من المكان اللي شفته فيه.",
                "العربي بقى بصوت واحد في التطبيق كله: «نزّل» على الأزرار، و«التحميل» للمفهوم نفسه، و«جرّب تاني» و«اقفل» بدل الكلمات الفصحى القديمة، والأعداد بقت مظبوطة (3 فيديوهات، 4 صيغ) بدل اسم ثابت ملزوق على أي رقم.",
                "تصليحات صغيرة: صفحة الدعم مبقتش تقول إن البلاغ بيروح فورم أندرويد، وسطر الخصوصية بيقول بصراحة إن البلاغ بينشر للعامة، و«الوقت الباقي» و«مع الترجمة» بقوا أوضح.",
            ),
        ),
        "0.7.5" to Entry(
            en = listOf(
                "Every error can be sent from inside the app: one button opens a prefilled issue on the public repo with that error, when it happened, what the app was doing and the last log lines. Copy report does the same without a network.",
                "A real log file on disk: levelled lines, five files of 2 MB each, kept in the data folder so an update cannot delete it. Support can save it or copy it, and it is scrubbed of your folder and user name before it is written.",
                "An update installs from inside the app again: the check that rejected every release as incomplete is gone, an older build that kept its settings inside the app folder hands them over before the folder is swapped, and when the folder cannot be replaced the app offers the installer instead.",
                "Updating from 0.7.2 or 0.7.3 now passes the old version's own check, so it updates from inside the app. If the in-app update fails for any reason, install this MSI once by hand.",
                "A download that is merging, converting or fetching subtitles now shows a moving bar and how long it has been working, instead of a percentage that had already reached the end.",
                "The update area shows a real loading indicator while it checks and while it downloads.",
            ),
            ar = listOf(
                "أي خطأ بقى ينفع تبعته من جوه التطبيق: زرار واحد بيفتح بلاغ متعبّي على الريبو فيه الخطأ ووقته واللي التطبيق كان بيعمله وآخر سطور اللوج. وزرار «انسخ البلاغ» بيعمل نفس الحاجة من غير نت.",
                "ملف لوج حقيقي على الديسك: سطور بمستويات، ٥ ملفات × ٢ ميجا، في مجلد البيانات عشان التحديث مايمسحهوش. صفحة الدعم بتحفظه أو تنسخه، وبيتشال منه مسار مجلدك واسم المستخدم قبل ما يتكتب.",
                "التحديث بقى بيركّب من جوه التطبيق تاني: الفحص اللي كان بيرفض كل إصدار على إنه ناقص اتشال، والنسخة القديمة اللي كانت بتحفظ إعداداتها جوه مجلد التطبيق بتسلّمها قبل ما المجلد يتبدل، ولو المجلد مش قابل للاستبدال التطبيق بيعرض المُثبِّت.",
                "التحديث من ٠.٧.٢ أو ٠.٧.٣ بقى بيعدّي فحص النسخة القديمة نفسها، فبيتحدّث من جوه التطبيق. ولو التحديث من جوه التطبيق فشل لأي سبب، ثبّت الـMSI ده مرة واحدة بإيدك.",
                "التحميل اللي بيدمج أو بيحوّل أو بينزّل الترجمة بقى بيعرض شريط متحرك وقد إيه وهو شغال، بدل نسبة كانت وصلت لآخرها.",
                "صفحة التحديث بقت بتعرض مؤشر تحميل حقيقي وهو بيتأكد ووهو بينزّل.",
            ),
        ),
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
