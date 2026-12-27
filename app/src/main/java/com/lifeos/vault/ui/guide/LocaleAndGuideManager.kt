package com.lifeos.vault.ui.guide

import android.content.Context
import android.telephony.TelephonyManager
import java.util.Locale

data class LanguageOption(
    val tag: String,
    val nativeLabel: String,
    val englishLabel: String,
    val isRtl: Boolean = false
)

data class SmartGuideInfo(
    val id: String,
    val title: String,
    val whatItDoes: String,
    val whatItNeeds: String,
    val limitAndRule: String
)

data class UiStrings(
    val home: String,
    val gesture: String,
    val vault: String,
    val settings: String,
    val thisMonth: String,
    val spend: String,
    val income: String,
    val cash: String,
    val credit: String,
    val scanPhoto: String,
    val addEntry: String,
    val askLedgerHint: String,
    val askBtn: String,
    val recentRecords: String,
    val expiringSoon: String,
    val exportTitle: String,
    val backupBtn: String,
    val appLockTitle: String,
    val languageLabel: String
)

object LocaleAndGuideManager {

        val allLanguages = listOf(
        LanguageOption("en", "English", "English", false),
        LanguageOption("zh-Hans", "普通话 (Mandarin)", "Mandarin Chinese", false),
        LanguageOption("hi", "हिन्दी", "Hindi", false),
        LanguageOption("es", "Español", "Spanish", false),
        LanguageOption("ar", "العربية الفصحى", "Modern Standard Arabic", true),
        LanguageOption("fr", "Français", "French", false),
        LanguageOption("bn", "বাংলা", "Bengali", false),
        LanguageOption("pt", "Português", "Portuguese", false),
        LanguageOption("id", "Bahasa Indonesia", "Indonesian", false),
        LanguageOption("ur", "اردو", "Urdu", true),
        LanguageOption("ru", "Русский", "Russian", false),
        LanguageOption("de", "Deutsch", "Standard German", false),
        LanguageOption("ja", "日本語", "Japanese", false),
        LanguageOption("pcm", "Naijá", "Nigerian Pidgin", false),
        LanguageOption("arz", "مصري", "Egyptian Arabic", true),
        LanguageOption("mr", "मराठी", "Marathi", false),
        LanguageOption("vi", "Tiếng Việt", "Vietnamese", false),
        LanguageOption("te", "తెలుగు", "Telugu", false),
        LanguageOption("sw", "Kiswahili", "Swahili", false),
        LanguageOption("ha", "Hausa", "Hausa", false),
        LanguageOption("tr", "Türkçe", "Turkish", false),
        LanguageOption("ta", "தமிழ்", "Tamil", false),
        LanguageOption("yue", "粵語", "Cantonese (Yue Chinese)", false),
        LanguageOption("wuu", "吴语", "Wu Chinese", false),
        LanguageOption("tl", "Tagalog", "Tagalog", false),
        LanguageOption("ko", "한국어", "Korean", false),
        LanguageOption("pnb", "پنجابی (لهندا)", "Western Punjabi", true),
        LanguageOption("fa", "فارسی", "Iranian Persian (Farsi)", true),
        LanguageOption("am", "አማርኛ", "Amharic", false),
        LanguageOption("th", "ไทย", "Thai", false),
        LanguageOption("jv", "Basa Jawa", "Javanese", false),
        LanguageOption("it", "Italiano", "Italian", false),
        LanguageOption("gu", "ગુજરાતી", "Gujarati", false),
        LanguageOption("kn", "ಕನ್ನಡ", "Kannada", false),
        LanguageOption("apc", "شامي", "Levantine Arabic", true),
        LanguageOption("apd", "سوداني", "Sudanese Arabic", true),
        LanguageOption("yo", "Yorùbá", "Yoruba", false),
        LanguageOption("bho", "भोजपुरी", "Bhojpuri", false),
        LanguageOption("nan", "閩南語", "Min Nan Chinese", false),
        LanguageOption("pl", "Polski", "Polish", false),
        LanguageOption("cjy", "晋语", "Jinyu Chinese", false),
        LanguageOption("or", "ଓଡ଼ିଆ", "Odia (Oriya)", false),
        LanguageOption("ml", "മലയാളം", "Malayalam", false),
        LanguageOption("mai", "मैथिली", "Maithili", false),
        LanguageOption("uk", "Українська", "Ukrainian", false),
        LanguageOption("pa", "ਪੰਜਾਬੀ", "Eastern Punjabi", false),
        LanguageOption("su", "Basa Sunda", "Sundanese", false),
        LanguageOption("arq", "جزائري", "Algerian Arabic", true),
        LanguageOption("ary", "الدارجة المغربية", "Moroccan Arabic", true),
        LanguageOption("nl", "Nederlands", "Dutch", false)
    )

    fun isRtlLanguage(tag: String): Boolean {
        val clean = tag.lowercase(Locale.getDefault())
        return clean.startsWith("ar") || clean.startsWith("ur") || clean.startsWith("fa") || clean == "pnb"
    }

    fun isRtlLanguage(tag: String): Boolean = tag == "ar" || tag == "ur"

    fun getTtsLocale(tag: String): Locale = when (tag) {
        "zh" -> Locale.SIMPLIFIED_CHINESE
        "hi", "hi-Latn" -> Locale("hi", "IN")
        "es" -> Locale("es", "ES")
        "ar" -> Locale("ar")
        "fr" -> Locale.FRENCH
        "bn" -> Locale("bn", "IN")
        "pt" -> Locale("pt", "BR")
        "id" -> Locale("in", "ID")
        "ur" -> Locale("ur", "PK")
        else -> Locale.ENGLISH
    }

    fun strings(tag: String): UiStrings = when (tag) {
        "zh" -> UiStrings("首页", "手势", "保险库", "设置", "本月概览", "支出", "收入", "现金", "待收借款", "扫描账单", "记一笔", "离线提问 (如: 燃料, 退款, 税务)", "查询", "加密记录", "即将到期提醒", "导出账本 (PDF / Excel / 文本)", "加密备份 (.zip)", "应用锁 (指纹 / 密码)", "语言: 中文")
        "hi" -> UiStrings("होम", "जेस्चर", "तिजोरी", "सेटिंग्स", "इस महीने का सारांश", "खर्च", "आय", "नकद", "बकाया उधार", "बिल स्कैन", "एंट्री जोड़ें", "ऑफ़लाइन सवाल पूछें (जैसे: fuel, udhar, tax)", "पूछें", "हालिया रिकॉर्ड", "जल्द समाप्त होने वाले", "डेटा एक्सपोर्ट (PDF / Excel / Text)", "एन्क्रिप्टेड बैकअप (.zip)", "ऐप लॉक (Fingerprint / PIN)", "भाषा: हिन्दी")
        "es" -> UiStrings("Inicio", "Gestos", "Bóveda", "Ajustes", "Este Mes", "Gasto", "Ingreso", "Efectivo", "Crédito Pendiente", "Escanear", "Añadir", "Pregunta sin conexión (ej: fuel, tax, refund)", "Buscar", "Registros Cifrados", "Próximos a Vencer", "Exportar Datos (PDF / Excel / Texto)", "Copia Cifrada (.zip)", "Bloqueo Biométrico / PIN", "Idioma: Español")
        "ar" -> UiStrings("الرئيسية", "الإيماءات", "الخزنة", "الإعدادات", "ملخص الشهر", "المصروفات", "الدخل", "النقد", "الائتمان المعلق", "مسح فاتورة", "إضافة قيد", "اسأل السجل بلا إنترنت (مثل: fuel, tax)", "بحث", "السجلات المشفرة", "تنتهي صلاحيتها قريباً", "تصدير البيانات (PDF / Excel / نص)", "نسخة مشفرة (.zip)", "قفل التطبيق (البصمة / الرمز)", "اللغة: العربية")
        "fr" -> UiStrings("Accueil", "Gestes", "Coffre", "Réglages", "Ce Mois", "Dépenses", "Revenus", "Espèces", "Crédit en Attente", "Scanner", "Ajouter", "Question hors-ligne (ex: fuel, tax, refund)", "Demander", "Dossiers Chiffrés", "Expire Bientôt", "Exporter (PDF / Excel / Texte)", "Sauvegarde Chiffrée (.zip)", "Verrouillage Biométrique", "Langue: Français")
        "bn" -> UiStrings("হোম", "জেসচার", "ভল্ট", "সেটিংস", "এই মাসের সারসংক্ষেপ", "খরচ", "আয়", "নগদ", "বাকি ধার", "বিল স্ক্যান", "এন্ট্রি যোগ", "অফলাইনে প্রশ্ন করুন (যেমন: fuel, tax)", "খুঁজুন", "এনক্রিপ্ট করা রেকর্ড", "শীঘ্রই মেয়াদ শেষ", "ডেটা এক্সপোর্ট (PDF / Excel / Text)", "এনক্রিপ্টেড ব্যাকআপ (.zip)", "অ্যাপ লক (ফিঙ্গারপ্রিন্ট / পিন)", "ভাষা: বাংলা")
        "pt" -> UiStrings("Início", "Gestos", "Cofre", "Ajustes", "Este Mês", "Gastos", "Receita", "Dinheiro", "Crédito Pendente", "Escanear", "Adicionar", "Pergunte offline (ex: fuel, tax, refund)", "Perguntar", "Registros Criptografados", "Vencendo em Breve", "Exportar Dados (PDF / Excel / Texto)", "Backup Criptografado (.zip)", "Bloqueio Biométrico / PIN", "Idioma: Português")
        "id" -> UiStrings("Beranda", "Gestur", "Brankas", "Pengaturan", "Bulan Ini", "Pengeluaran", "Pemasukan", "Tunai", "Piutang", "Pindai Foto", "Tambah", "Tanya offline (mis: fuel, tax, refund)", "Tanya", "Catatan Terenkripsi", "Segera Kedaluwarsa", "Ekspor Data (PDF / Excel / Teks)", "Cadangan Terenkripsi (.zip)", "Kunci Aplikasi (Sidik Jari / PIN)", "Bahasa: Indonesia")
        "ur" -> UiStrings("ہوم", "اشارے", "تجوری", "سیٹنگز", "اس مہینے کا خلاصہ", "خرچ", "آمدنی", "نقد", "باقی ادھار", "بل اسکین", "اندراج کریں", "آف لائن سوال پوچھیں (مثلاً: fuel, tax)", "پوچھیں", "محفوظ ریکارڈز", "جلد ختم ہونے والے", "ڈیٹا ایکسپورٹ (PDF / Excel / ٹیکسٹ)", "خفیہ بیک اپ (.zip)", "ایپ لاک (فنگر پرنٹ / پن)", "زبان: اردو")
        "hi-Latn" -> UiStrings("Home", "Gesture", "Vault", "Settings", "Is Mahine Ka Hisab", "Kharch", "Income", "Cash", "Pending Udhar", "Bill Scan", "Add Entry", "Offline Q&A puchhein (jaise: fuel, udhar, tax)", "Ask", "Encrypted Records", "Expiring Soon", "Export Data (PDF / Excel / Text)", "Encrypted Backup (.zip)", "App Lock (Fingerprint / PIN)", "Language: Hinglish")
        else -> UiStrings("Home", "Gesture", "Vault", "Settings", "This Month", "Spend", "Income", "Cash", "Pending Credit", "Scan Photo", "Add Entry", "Ask offline ledger (e.g., fuel, credit, tax)", "Ask", "Recent Encrypted Records", "Expiring Soon", "Export Ledger Data (PDF / Excel / Text)", "Encrypted Backup (.zip)", "App Lock (Biometric / Device PIN)", "Language: Pure English")
    }

    fun getOrderedLanguageOptions(context: Context): List<LanguageOption> = allLanguages

    fun getGuide(id: String, langTag: String): SmartGuideInfo {
        val isHindi = langTag == "hi"
        return when (id) {
            "app_lock" -> SmartGuideInfo(
                id = id,
                title = if (isHindi) "ऐप लॉक (Fingerprint / PIN)" else "Full App Lock (Biometric & Device PIN)",
                whatItDoes = if (isHindi) "ऐप खोलते ही फिंगरप्रिंट, फेस या फोन पासवर्ड से पूरी तिजोरी सुरक्षित रखता है।" else "Protects all 27 vault & ledger modules behind Fingerprint, Face Unlock, or Device PIN/Password.",
                whatItNeeds = if (isHindi) "कोई बाहरी परमिशन नहीं—सीधे फोन के हार्डवेयर लॉक का उपयोग करता है।" else "Zero runtime permissions; uses AndroidX BiometricPrompt hardware security.",
                limitAndRule = if (isHindi) "ऐप बंद होते ही सुरक्षा सक्रिय हो जाती है।" else "Automatically locks whenever the app leaves the foreground."
            )
            "photo_import" -> SmartGuideInfo(
                id = id,
                title = if (isHindi) "स्मार्ट OCR और AES-256 फोटो तिजोरी" else "Smart OCR & Encrypted Document Vault (AES-256)",
                whatItDoes = if (isHindi) "ML Kit OCR से असली बिल पहचानता है और फ़ाइल को AES-256 में बंद करता है।" else "Runs offline ML Kit OCR to classify real bills vs. general vault documents, compressing into ~100 KB encrypted WebP.",
                whatItNeeds = if (isHindi) "ज़िरो परमिशन—Android Photo Picker से सिर्फ चुनी गई फोटो आती है।" else "Zero storage permissions via Android Photo Picker or system Share Sheet.",
                limitAndRule = if (isHindi) "गैर-बिल फोटो को UNVERIFIED रखता है और गैलरी कॉपी हटाने की याद दिलाता है।" else "Non-bill photos stay UNVERIFIED (0); prompts you to delete the unencrypted original from Gallery."
            )
            "lock_voice" -> SmartGuideInfo(
                id = id,
                title = if (isHindi) "लॉक-स्क्रीन जेस्चर ड्रॉप-बॉक्स" else "Lock-Screen Write-Only Gesture & Voice Drop-Box",
                whatItDoes = if (isHindi) "लॉक-स्क्रीन पर €, #, e बनाकर तुरंत एंट्री दर्ज करें।" else "Draw €, #, or e or log quick entries even while locked, with ACK beep and spoken confirmation.",
                whatItNeeds = if (isHindi) "वॉइस इनपुट के समय केवल अस्थायी माइक एक्सेस।" else "Temporary audio/mic access only during active input, released immediately afterward.",
                limitAndRule = if (isHindi) "Write-Only: लॉक-स्क्रीन पर पुराना बैलेंस नहीं दिखता।" else "Write-only while locked: viewing balances or records requires Biometric authentication."
            )
            else -> SmartGuideInfo(
                id = id,
                title = if (isHindi) "27-फ़ीचर ऑफ़लाइन तिजोरी (AES-256)" else "27-Feature Offline Zero-Breach Vault",
                whatItDoes = if (isHindi) "बिल, वारंटी, दवाई, ईंधन, उधार, रिफंड और उपस्थिति सब कुछ 100% ऑफ़लाइन सुरक्षित रहता है।" else "Covers all 27 vault, auto-expense, partial refund, expiry guard, and offline Q&A tools locally in Room SQLite + AES-256.",
                whatItNeeds = if (isHindi) "कोई सर्वर नहीं, कोई विज्ञापन नहीं।" else "Zero servers, zero ads, zero telemetry, and allowBackup=false.",
                limitAndRule = if (isHindi) "प्राइवेट एन्क्रिप्टेड .zip बैकअप पूरी तरह आपके नियंत्रण में है।" else "User-controlled encrypted .zip backup & multi-format PDF/Excel/Text export."
            )
        }
    }
}
