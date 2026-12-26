package com.lifeos.vault.ui.guide

import android.content.Context
import android.telephony.TelephonyManager
import java.util.Locale

data class LanguageOption(
    val tag: String,
    val nativeLabel: String,
    val englishLabel: String,
    val isRegionalTopMatch: Boolean = false
)

data class SmartGuideInfo(
    val id: String,
    val title: String,
    val whatItDoes: String,
    val whatItNeeds: String,
    val limitAndRule: String
)

object LocaleAndGuideManager {

    fun detectSystemLanguageTag(): String {
        val sysLang = Locale.getDefault().language.lowercase(Locale.ROOT)
        return when (sysLang) {
            "hi" -> "hi"
            else -> "en"
        }
    }

    fun getOrderedLanguageOptions(context: Context): List<LanguageOption> {
        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        val countryIso = (tm?.simCountryIso?.takeIf { it.isNotBlank() }
            ?: tm?.networkCountryIso?.takeIf { it.isNotBlank() }
            ?: Locale.getDefault().country)
            .uppercase(Locale.ROOT)

        val sysLang = Locale.getDefault().language.lowercase(Locale.ROOT)

        val baseList = listOf(
            LanguageOption("hi", "हिन्दी (Hindi)", "Hindi"),
            LanguageOption("hi-Latn", "Hinglish (Hindi + English)", "Hinglish"),
            LanguageOption("en", "English", "English")
        )

        val topTag = when {
            sysLang == "hi" -> "hi"
            countryIso == "IN" -> "hi-Latn"
            else -> "en"
        }

        val topOption = baseList.first { it.tag == topTag }.copy(isRegionalTopMatch = true)
        val englishFallback = baseList.first { it.tag == "en" }
        val remaining = baseList.filter { it.tag != topTag && it.tag != "en" }

        return buildList {
            add(topOption)
            if (topOption.tag != "en") add(englishFallback)
            addAll(remaining)
        }
    }

    fun getGuide(id: String, langTag: String): SmartGuideInfo {
        val isHindi = langTag == "hi"
        val isHinglish = langTag == "hi-Latn"

        return when (id) {
            "app_lock" -> when {
                isHindi -> SmartGuideInfo(
                    id = id,
                    title = "ऐप लॉक (Fingerprint / मोबाइल पासवर्ड)",
                    whatItDoes = "ऐप खोलते ही आपके फिंगरप्रिंट, फेस या मोबाइल PIN/पैटर्न से पूरी तिजोरी सुरक्षित रखेगा।",
                    whatItNeeds = "कोई बाहरी परमिशन नहीं—सीधे फोन के हार्डवेयर लॉक का उपयोग करता है।",
                    limitAndRule = "ऐप बंद करने या बैकग्राउंड में जाने पर चुने गए समय के अनुसार तुरंत लॉक हो जाएगा।"
                )
                isHinglish -> SmartGuideInfo(
                    id = id,
                    title = "Full App Lock (Fingerprint / Device PIN)",
                    whatItDoes = "App kholte hi aapke Fingerprint, Face ya Mobile PIN/Password se poore APK ko lock rakhega.",
                    whatItNeeds = "Koi extra permission nahi—seedha phone ke hardware lock ka use karta hai.",
                    limitAndRule = "Toggle ON karte hi har baar app kholne par biometric ya phone password maangega."
                )
                else -> SmartGuideInfo(
                    id = id,
                    title = "Full App Lock (Biometric & Device PIN)",
                    whatItDoes = "Protects the entire app behind your Fingerprint, Face Unlock, or device PIN/Pattern/Password.",
                    whatItNeeds = "Zero runtime permissions; uses AndroidX BiometricPrompt hardware security.",
                    limitAndRule = "Locks automatically whenever the app leaves the foreground."
                )
            }

            "photo_import" -> when {
                isHindi -> SmartGuideInfo(
                    id = id,
                    title = "बिल / दवाई फोटो तिजोरी (AES-256)",
                    whatItDoes = "गैलरी या शेयर किए गए बिल/दवाई के पत्ते को हार्डवेयर AES-256 एन्क्रिप्शन में बंद करता है।",
                    whatItNeeds = "ज़िरो परमिशन (0 Permission)—Android Photo Picker से सिर्फ चुनी गई फोटो ही ऐप में आती है।",
                    limitAndRule = "हर फोटो ~100 KB WebP और ~8 KB थंबनेल में कंप्रेस होती है; गैलरी की मूल कॉपी आप खुद डिलीट कर सकते हैं।"
                )
                isHinglish -> SmartGuideInfo(
                    id = id,
                    title = "Bill & Medicine Photo Vault (AES-256)",
                    whatItDoes = "Gallery ya Share ki hui bill/medicine photo ko hardware AES-256 encryption mein lock karta hai.",
                    whatItNeeds = "Zero Permission—Android Photo Picker se sirf aapki chuni hui photo hi app mein aati hai.",
                    limitAndRule = "Har file ~100 KB encrypted WebP banti hai; save hone ke baad original gallery photo delete karne ka option milega."
                )
                else -> SmartGuideInfo(
                    id = id,
                    title = "Encrypted Bill & Medicine Vault (AES-256)",
                    whatItDoes = "Locks selected bills or medicine strips inside private hardware-backed AES-256 storage.",
                    whatItNeeds = "Zero permissions via Android Photo Picker or system Share Sheet.",
                    limitAndRule = "Downsampled to ~100 KB encrypted WebP + ~8 KB thumbnail; prompts you to delete the unencrypted gallery copy."
                )
            }

            "lock_voice" -> when {
                isHindi -> SmartGuideInfo(
                    id = id,
                    title = "लॉक-स्क्रीन जेस्चर और वॉइस ड्रॉप-बॉक्स",
                    whatItDoes = "फोन अनलॉक किए बिना सीक्रेट निशान बनाकर बोलकर खर्च या उधार दर्ज करें।",
                    whatItNeeds = "माइक परमिशन (RECORD_AUDIO) केवल बोलने के कुछ सेकंड के लिए चालू होती है और तुरंत बंद हो जाती है।",
                    limitAndRule = "सीमा: लॉक-स्क्रीन पर केवल नई एंट्री जुड़ती है; पुराना बैलेंस सुनने के लिए फिंगरप्रिंट अनिवार्य है।"
                )
                isHinglish -> SmartGuideInfo(
                    id = id,
                    title = "Lock-Screen Gesture & Voice Drop-Box",
                    whatItDoes = "Phone unlock kiye bina secret pattern banakar bolkar kharch ya udhar darj karein.",
                    whatItNeeds = "Mic permission (RECORD_AUDIO) sirf bolne ke kuch second ke liye on hoti hai aur turant release ho jaati hai.",
                    limitAndRule = "Limit: Lock-screen par sirf nayi entry add hoti hai; purana balance sunne ke liye Fingerprint zaroori hai."
                )
                else -> SmartGuideInfo(
                    id = id,
                    title = "Lock-Screen Gesture & Voice Drop-Box",
                    whatItDoes = "Draw your secret symbol on the lock screen to log expenses or udhar by voice.",
                    whatItNeeds = "Microphone access only during active speech; released immediately on completion.",
                    limitAndRule = "Write-only while locked: reading balances or records requires Biometric authentication."
                )
            }

            else -> SmartGuideInfo(
                id = id,
                title = if (isHindi) "ऑफ़लाइन प्राइवेसी सुरक्षा" else "Offline Zero-Breach Vault",
                whatItDoes = if (isHindi) "आपका पूरा डेटा बिना किसी बाहरी सर्वर के आपके ही फोन में सुरक्षित रहता है।"
                else "All records stay 100% offline inside your phone's local Room SQLite & Hardware Keystore.",
                whatItNeeds = if (isHindi) "सामान्य उपयोग के लिए कोई परमिशन नहीं चाहिए।" else "Zero permissions needed for core ledger, search, and vault operations.",
                limitAndRule = if (isHindi) "कोई विज्ञापन नहीं, कोई डेटा शेयरिंग नहीं।" else "No ads, no telemetry, and allowBackup is disabled for security."
            )
        }
    }
}
