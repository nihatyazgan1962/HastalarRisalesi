package com.nihatyazgan.hastalarrisalesi

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import java.util.Locale

data class SentenceSpan(
    val start: Int,
    val end: Int,
    val text: String
)

data class TextBlock(
    val index: Int,
    val text: String,
    val isArabic: Boolean,
    val isHeader: Boolean,
    val sentences: List<SentenceSpan>
)

data class ReadingSegment(
    val globalIndex: Int,
    val blockIndex: Int,
    val sentenceIndex: Int,
    val startInBlock: Int,
    val endInBlock: Int,
    val rawText: String,
    val isArabic: Boolean,
    val charStart: Int,
    val charEnd: Int
)

private val ARABIC_CHAR_REGEX = Regex("[\\u0600-\\u06FF\\u0750-\\u077F\\uFB50-\\uFDFF\\uFE70-\\uFEFF]")
private val LATIN_CHAR_REGEX = Regex("[A-Za-zÇĞİÖŞÜçğıöşüâîûÂÎÛàÀ]")

fun containsArabic(text: String): Boolean = ARABIC_CHAR_REGEX.containsMatchIn(text)

fun isArabicBlock(text: String): Boolean {
    val arabicCount = ARABIC_CHAR_REGEX.findAll(text).count()
    if (arabicCount == 0) return false
    val latinCount = LATIN_CHAR_REGEX.findAll(text).count()
    return arabicCount > latinCount
}

/**
 * Hastalar Risalesi metinlerindeki Arapça ayet, hadis ve duaların
 * cihazda Arapça TTS yüklü değilse Türkçe erkek sesle düzgün okunması için okunuş karşılıkları.
 */
private val arabicPhoneticEntries: List<Pair<String, String>> = listOf(
    "بِسْمِ اللّٰهِ الرَّحْمٰنِ الرَّحِيمِ" to "Bismillahirrahmanirrahim",
    "﷽" to "Bismillahirrahmanirrahim",
    "اَلَّذ۪ينَ اِذَٓا اَصَابَتْهُمْ مُص۪يبَةٌ قَالُٓوا اِنَّا لِلّٰهِ وَاِنَّٓا اِلَيْهِ رَاجِعُونَ" to
        "Ellezine iza esabethüm musibetün kalu inna lillahi ve inna ileyhi raciun",
    "وَالَّذ۪ي هُوَ يُطْعِمُن۪ي وَيَسْق۪ينِ ❋ وَاِذَا مَرِضْتُ فَهُوَ يَشْف۪ينِ" to
        "Vellezi hüve yutimuni ve yeskin. Ve iza meridtü fehüve yeşfin",
    "اِنَّمَا الْاَشْيَاءُ تُعْرَفُ بِاَضْدَادِهَا" to
        "İnnemel eşyaü türefü bi ezdadiha",
    "قُلْ مَا يَعْبَؤُ۬ا بِكُمْ رَبّ۪ي لَوْلَا دُعَٓاؤُكُمْ" to
        "Kul ma yabeü biküm rabbi levla düaüküm",
    "اَشَدُّ النَّاسِ بَلَاءً اَلْاَنْبِيَاءُ ثُمَّ الْاَوْلِيَاءُ ، اَلْاَمْثَلُ فَالْاَمْثَلُ" to
        "Eşeddün nasi belaen el enbiyaü sümmel evliyaü, el emselü fel emsel",
    "اِنَّ الْاِنْسَانَ لَيَطْغٰى ❋ اَنْ رَاٰهُ اسْتَغْنٰى" to
        "İnnel insane leyatğa, en reahüs tağna",
    "لِكُلِّ مُص۪يبَةٍ اِنَّا لِلّٰهِ وَاِنَّٓا اِلَيْهِ رَاجِعُونَ" to
        "Li külli musibetin inna lillahi ve inna ileyhi raciun",
    "اَلْحَمْدُ لِلّٰهِ الَّذ۪ي هَدٰينَا لِهٰذَا وَمَا كُنَّا لِنَهْتَدِيَ لَوْلَٓا اَنْ هَدٰينَا اللّٰهُ لَقَدْ جَٓاءَتْ رُسُلُ رَبِّنَا بِالْحَقِّ" to
        "Elhamdülillahillezi hedana lihaza ve ma künna linehtediye levla en hedanallah. Lekad caet rüsülü rabbina bil hak",
    "سُبْحَانَكَ لَا عِلْمَ لَنَٓا اِلَّا مَا عَلَّمْتَنَٓا اِنَّكَ اَنْتَ الْعَل۪يمُ الْحَك۪يمُ" to
        "Sübhaneke la ilme lena illa ma allemtena inneke entel alimül hakim",
    "اَللّٰهُمَّ صَلِّ عَلٰى سَيِّدِنَا مُحَمَّدٍ ، طِبِّ الْقُلُوبِ وَدَوَائِهَا وَعَافِيَةِ الْاَبْدَانِ وَشِفَائِهَا وَنُورِ الْاَبْصَارِ وَضِيَائِهَا وَعَلٰى اٰلِهِ وَصَحْبِهِ وَسَلِّمْ" to
        "Allahümme salli ala seyyidina Muhammedin tıbbil kulubi ve devaiha, ve afiyetil ebdani ve şifaiha, ve nuril ebsari ve ziyaaiha, ve ala alihi ve sahbihi ve sellim",
    "وَهُوَ لِكُلِّ دَاءٍ دَوَاءٌ" to
        "Ve hüve li külli dain devaün"
)

fun arabicPhoneticFor(arabicText: String): String? {
    val trimmed = arabicText.trim()
    arabicPhoneticEntries.firstOrNull { trimmed == it.first || trimmed.contains(it.first) }?.let {
        return it.second
    }
    return null
}

/**
 * Satır sonu tireleriyle bölünmüş kelimeleri birleştirir ve paragraf içi gereksiz
 * tek satır sonlarını temizler.
 */
fun normalizeParagraphText(raw: String): String {
    return raw
        .replace("\r\n", "\n")
        .replace(Regex("([\\p{L}])[\\-‑]\\s*\\n\\s*([\\p{L}])"), "$1$2")
        .replace(Regex("(?<!\\n)\\n(?!\\n)"), " ")
        .replace(Regex("[ \\t]{2,}"), " ")
        .trim()
}

/**
 * Bir Türkçe paragrafı doğal cümlelere böler (okuma oku ve TTS senkronizasyonu için).
 */
fun splitIntoSentences(paragraph: String): List<SentenceSpan> {
    if (paragraph.isBlank()) return emptyList()
    val result = mutableListOf<SentenceSpan>()
    var start = 0
    val len = paragraph.length
    var i = 0
    while (i < len) {
        val ch = paragraph[i]
        val isTerminal = ch == '.' || ch == '!' || ch == '?' || ch == '…'
        if (isTerminal) {
            // Ardışık noktalama ve kapanış tırnağını cümleye dahil et
            var end = i + 1
            while (end < len && paragraph[end] in charArrayOf('.', '!', '?', '…', '”', '"', '’', '\'', ')')) {
                end++
            }
            val nextIsSpaceOrEnd = end >= len || paragraph[end].isWhitespace()
            if (nextIsSpaceOrEnd) {
                val seg = paragraph.substring(start, end).trim()
                if (seg.isNotEmpty()) {
                    val actualStart = paragraph.indexOf(seg, start).coerceAtLeast(start)
                    result.add(SentenceSpan(actualStart, actualStart + seg.length, seg))
                }
                start = end
                while (start < len && paragraph[start].isWhitespace()) start++
                i = start
                continue
            }
        }
        i++
    }
    if (start < len) {
        val rem = paragraph.substring(start).trim()
        if (rem.isNotEmpty()) {
            val actualStart = paragraph.indexOf(rem, start).coerceAtLeast(start)
            result.add(SentenceSpan(actualStart, actualStart + rem.length, rem))
        }
    }
    return if (result.isEmpty()) listOf(SentenceSpan(0, paragraph.length, paragraph)) else result
}

/**
 * Bölüm metnini düzgün bloklara (Türkçe paragraflar ve Arapça ayet/dua blokları)
 * ve düz bir okuma segment listesine dönüştürür.
 */
fun parseBodyToBlocksAndSegments(body: String): Pair<List<TextBlock>, List<ReadingSegment>> {
    val rawBlocks = body
        .replace("\r\n", "\n")
        .split(Regex("\\n\\s*\\n"))
        .map { normalizeParagraphText(it) }
        .filter { it.isNotEmpty() }

    val blocks = mutableListOf<TextBlock>()
    val segments = mutableListOf<ReadingSegment>()
    var charCursor = 0
    var globalIdx = 0

    rawBlocks.forEachIndexed { bIdx, rawBlock ->
        val isHeader = rawBlock.startsWith("---") ||
            (rawBlock.length < 55 && !isArabicBlock(rawBlock) && !rawBlock.endsWith(".") && !rawBlock.endsWith("!") && !rawBlock.endsWith("?"))
        val cleanBlock = if (rawBlock.startsWith("---")) {
            rawBlock.trim('-', ' ')
        } else {
            rawBlock
        }
        val arabic = isArabicBlock(cleanBlock)
        val sentences = if (arabic || isHeader) {
            listOf(SentenceSpan(0, cleanBlock.length, cleanBlock))
        } else {
            splitIntoSentences(cleanBlock)
        }
        blocks.add(
            TextBlock(
                index = bIdx,
                text = cleanBlock,
                isArabic = arabic,
                isHeader = isHeader,
                sentences = sentences
            )
        )
        sentences.forEachIndexed { sIdx, span ->
            val segLen = span.text.length.coerceAtLeast(1)
            segments.add(
                ReadingSegment(
                    globalIndex = globalIdx++,
                    blockIndex = bIdx,
                    sentenceIndex = sIdx,
                    startInBlock = span.start,
                    endInBlock = span.end,
                    rawText = span.text,
                    isArabic = arabic,
                    charStart = charCursor,
                    charEnd = charCursor + segLen
                )
            )
            charCursor += segLen + 1
        }
    }
    return Pair(blocks, segments)
}

/**
 * Türkçe TTS için noktalama simgelerini sesli okunmayacak şekilde temizler,
 * satır içi Arapça ibareleri okunuşlarıyla değiştirir ve Osmanlıca karakterleri akıcılaştırır.
 */
fun cleanForTurkishTts(text: String): String {
    var out = text
    // Satır içinde geçen Arapça ibareleri okunuşlarıyla değiştir
    for ((ar, phonetic) in arabicPhoneticEntries) {
        if (out.contains(ar)) {
            out = out.replace(ar, " $phonetic ")
        }
    }
    out = out
        .replace("﷽", " Bismillahirrahmanirrahim ")
        .replace("❋", ", ")
        .replace("…", ".")
        .replace(Regex("\\.{2,}"), ".")
        .replace("—", ", ")
        .replace("–", " ")
        .replace(Regex("-{2,}"), " ")
        .replace("«", "")
        .replace("»", "")
        .replace("“", "")
        .replace("”", "")
        .replace("\"", "")
        .replace("*", "")
        .replace("(", ", ")
        .replace(")", ", ")
        .replace("[", "")
        .replace("]", "")
        // Osmanlıca özel karakterleri TTS'in takılmadan okuması için düzelt
        .replace("à", "a")
        .replace("À", "A")
        .replace("‑zede", "zede")
        .replace("-zede", "zede")
        .replace("‑", " ")
        .replace("-", " ")
        .replace("’", "")
        .replace("'", "")
        // Kalan okunmamış Arapça karakter varsa temizle
        .replace(ARABIC_CHAR_REGEX, " ")
        // Fazla noktalama ve boşlukları sadeleştir
        .replace(Regex("\\s*,\\s*,+"), ", ")
        .replace(Regex("\\s+([.,!?;:])"), "$1")
        .replace(Regex("\\s{2,}"), " ")
        .trim()
    return out
}

/**
 * Arapça TTS için temizleme (sembol ve gereksiz işaretleri kaldırır).
 */
fun cleanForArabicTts(text: String): String {
    return text
        .replace("﷽", "بِسْمِ اللّٰهِ الرَّحْمٰنِ الرَّحِيمِ")
        .replace("❋", "، ")
        .replace("«", "")
        .replace("»", "")
        .replace("*", "")
        .replace(Regex("\\([^)]*\\)"), "")
        .replace(Regex("\\s{2,}"), " ")
        .trim()
}

/**
 * Global Kullanıcı Kuralına uygun olarak erkek sesli Türkçe + Arapça TTS yöneticisi.
 * - Türkçe erkek sesleri önceliklidir (tr-tr-x-ama, tr-tr-x-tmc, wavenet-b/e, standard-b/e, male/erkek).
 * - Bayan ses kodları (tr-tr-x-mfm, tr-tr-x-efu, tr-tr-x-cfs, female, kadin, bayan) hariç tutulur.
 * - Cihazda yalnızca bayan ses varsa pitch = 0.72f ile kalın erkek tonuna çekilir.
 * - Arapça bloklar: cihazda Arapça ses varsa Arapça erkek sesle, yoksa Türkçe erkek ses + okunuş ile okunur.
 */
class MaleTtsController(
    context: Context,
    private val onReadyChange: (Boolean) -> Unit,
    private val onSpeakingChange: (Boolean) -> Unit,
    private val onSegmentStart: (Int) -> Unit
) {
    private val appCtx = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var isReady = false
    private var isArabicSupported = false

    private var turkishMaleVoice: Voice? = null
    private var turkishNeedsLowPitch = false
    private var arabicMaleVoice: Voice? = null
    private var arabicNeedsLowPitch = false

    private var queue: List<TtsItem> = emptyList()
    private var currentIdx = -1
    private var speechRate = 1.0f
    private var isSpeakingInternal = false

    data class TtsItem(
        val segmentIndex: Int,
        val text: String,
        val isArabic: Boolean,
        val phoneticFallback: String? = null
    )

    init {
        tts = TextToSpeech(appCtx) { status ->
            if (status == TextToSpeech.SUCCESS) {
                configureVoices()
                setupListener()
                mainHandler.post { onReadyChange(isReady) }
            } else {
                isReady = false
                mainHandler.post { onReadyChange(false) }
            }
        }
    }

    private fun configureVoices() {
        val engine = tts ?: return
        val trLocale = Locale("tr", "TR")
        val trRes = engine.setLanguage(trLocale)
        isReady = trRes != TextToSpeech.LANG_MISSING_DATA && trRes != TextToSpeech.LANG_NOT_SUPPORTED

        val arLocale = Locale("ar")
        val arAvail = engine.isLanguageAvailable(arLocale)
        isArabicSupported = arAvail >= TextToSpeech.LANG_AVAILABLE

        val voices = try { engine.voices ?: emptySet() } catch (_: Exception) { emptySet() }

        // Türkçe erkek ses seçimi
        val trExcluded = listOf("tr-tr-x-mfm", "tr-tr-x-efu", "tr-tr-x-cfs", "female", "kadin", "bayan")
        val trPreferred = listOf("tr-tr-x-ama", "tr-tr-x-tmc", "wavenet-b", "wavenet-e", "standard-b", "standard-e", "male", "erkek")
        val trVoices = voices.filter { it.locale.language.equals("tr", ignoreCase = true) }
        val trAllowed = trVoices.filter { v ->
            val n = v.name.lowercase(Locale.ROOT)
            trExcluded.none { n.contains(it) }
        }
        turkishMaleVoice = trPreferred.firstNotNullOfOrNull { pref ->
            trAllowed.firstOrNull { !it.isNetworkConnectionRequired && it.name.lowercase(Locale.ROOT).contains(pref) }
                ?: trAllowed.firstOrNull { it.name.lowercase(Locale.ROOT).contains(pref) }
        } ?: trAllowed.firstOrNull { !it.isNetworkConnectionRequired } ?: trAllowed.firstOrNull()
        turkishNeedsLowPitch = (turkishMaleVoice == null)

        // Arapça erkek ses seçimi
        if (isArabicSupported) {
            val arExcluded = listOf("ar-xa-x-arz", "ar-xa-x-are", "wavenet-a", "wavenet-d", "standard-a", "standard-d", "female")
            val arPreferred = listOf("ar-xa-x-ard", "ar-xa-x-arc", "wavenet-b", "wavenet-c", "standard-b", "standard-c", "male")
            val arVoices = voices.filter { it.locale.language.equals("ar", ignoreCase = true) }
            val arAllowed = arVoices.filter { v ->
                val n = v.name.lowercase(Locale.ROOT)
                arExcluded.none { n.contains(it) }
            }
            arabicMaleVoice = arPreferred.firstNotNullOfOrNull { pref ->
                arAllowed.firstOrNull { !it.isNetworkConnectionRequired && it.name.lowercase(Locale.ROOT).contains(pref) }
                    ?: arAllowed.firstOrNull { it.name.lowercase(Locale.ROOT).contains(pref) }
            } ?: arAllowed.firstOrNull { !it.isNetworkConnectionRequired } ?: arAllowed.firstOrNull()
            arabicNeedsLowPitch = (arabicMaleVoice == null)
        }

        applyTurkishVoice()
    }

    private fun applyTurkishVoice() {
        val engine = tts ?: return
        val voice = turkishMaleVoice
        if (voice != null) {
            engine.voice = voice
            engine.setPitch(1.0f)
        } else {
            engine.setLanguage(Locale("tr", "TR"))
            engine.setPitch(if (turkishNeedsLowPitch) 0.72f else 1.0f)
        }
    }

    private fun applyArabicVoice() {
        val engine = tts ?: return
        val voice = arabicMaleVoice
        if (voice != null) {
            engine.voice = voice
            engine.setPitch(1.0f)
        } else {
            engine.setLanguage(Locale("ar"))
            engine.setPitch(if (arabicNeedsLowPitch) 0.72f else 1.0f)
        }
    }

    private fun setupListener() {
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                val idx = utteranceId?.removePrefix("seg_")?.toIntOrNull() ?: return
                val segIdx = queue.getOrNull(idx)?.segmentIndex ?: return
                mainHandler.post { onSegmentStart(segIdx) }
            }

            override fun onDone(utteranceId: String?) {
                val idx = utteranceId?.removePrefix("seg_")?.toIntOrNull() ?: return
                mainHandler.post {
                    if (!isSpeakingInternal) return@post
                    if (idx == currentIdx) {
                        speakAt(idx + 1)
                    }
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                val idx = utteranceId?.removePrefix("seg_")?.toIntOrNull()
                mainHandler.post {
                    if (!isSpeakingInternal) return@post
                    if (idx != null && idx == currentIdx && idx + 1 < queue.size) {
                        speakAt(idx + 1)
                    } else {
                        stop()
                    }
                }
            }
        })
    }

    fun speakItems(items: List<TtsItem>, rate: Float, startIndex: Int = 0) {
        if (!isReady || items.isEmpty()) return
        speechRate = rate
        queue = items
        isSpeakingInternal = true
        onSpeakingChange(true)
        speakAt(startIndex.coerceIn(0, items.lastIndex))
    }

    private fun speakAt(idx: Int) {
        val engine = tts ?: return
        if (!isSpeakingInternal || idx < 0 || idx >= queue.size) {
            stop()
            return
        }
        currentIdx = idx
        val item = queue[idx]

        val spokenText: String
        if (item.isArabic && isArabicSupported) {
            applyArabicVoice()
            engine.setSpeechRate((speechRate * 0.9f).coerceIn(0.5f, 1.4f))
            spokenText = cleanForArabicTts(item.text)
        } else if (item.isArabic) {
            applyTurkishVoice()
            engine.setSpeechRate((speechRate * 0.92f).coerceIn(0.5f, 1.5f))
            val fallback = item.phoneticFallback ?: arabicPhoneticFor(item.text)
            spokenText = if (!fallback.isNullOrBlank()) cleanForTurkishTts(fallback) else ""
        } else {
            applyTurkishVoice()
            engine.setSpeechRate(speechRate)
            spokenText = cleanForTurkishTts(item.text)
        }

        if (spokenText.isBlank()) {
            speakAt(idx + 1)
            return
        }

        onSegmentStart(item.segmentIndex)
        engine.speak(spokenText, TextToSpeech.QUEUE_FLUSH, null, "seg_$idx")
    }

    fun stop() {
        isSpeakingInternal = false
        currentIdx = -1
        queue = emptyList()
        try { tts?.stop() } catch (_: Exception) {}
        onSpeakingChange(false)
        onSegmentStart(-1)
    }

    fun shutdown() {
        stop()
        try { tts?.shutdown() } catch (_: Exception) {}
        tts = null
    }
}
