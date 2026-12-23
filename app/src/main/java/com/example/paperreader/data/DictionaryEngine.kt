package com.example.paperreader.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.paperreader.AppConfig
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.collections.iterator
import kotlin.coroutines.resume
import kotlin.text.iterator

object DictionaryEngine {

    private data class WordEntry(
        val transcription: String,
        val rawPinyinTones: List<Pair<String, Int>>,
        val nativeDef: String,
        val ruTrans: String
    )

    private val irregularTranscriptions = mapOf(
        "said" to "[sed]", "went" to "[went]", "gone" to "[ɡɒn]", "came" to "[keɪm]",
        "saw" to "[sɔː]", "seen" to "[siːn]", "made" to "[meɪd]", "knew" to "[njuː]",
        "known" to "[nəʊn]", "thought" to "[θɔːt]", "took" to "[tʊk]", "taken" to "[ˈteɪkən]",
        "found" to "[faʊnd]", "told" to "[təʊld]", "felt" to "[felt]", "left" to "[left]",
        "heard" to "[hɜːd]", "stood" to "[stʊd]", "ran" to "[ræn]", "spoke" to "[spəʊk]",
        "was" to "[wɒz]", "were" to "[wɜː]", "been" to "[biːn]", "had" to "[hæd]", "did" to "[dɪd]"
    )

    private fun getInflectedTranscription(
        surfaceWord: String,
        baseWord: String,
        baseIpa: String
    ): String {
        val lower = surfaceWord.lowercase()
        irregularTranscriptions[lower]?.let { return it }
        if (lower == baseWord.lowercase()) return baseIpa

        val cleanBase = baseIpa.trim('[', ']')
        return when {
            lower.endsWith("ing") && !baseWord.endsWith("ing") -> "[${cleanBase}ɪŋ]"
            lower.endsWith("ed") && !baseWord.endsWith("ed") -> {
                val ending = when {
                    cleanBase.endsWith("t") || cleanBase.endsWith("d") -> "ɪd"
                    cleanBase.lastOrNull() in setOf('p', 'k', 'f', 's', 'ʃ', 't', 'θ') -> "t"
                    else -> "d"
                }
                "[${cleanBase}$ending]"
            }

            lower.endsWith("s") && !baseWord.endsWith("s") -> {
                val ending = when {
                    cleanBase.lastOrNull() in setOf('s', 'z', 'ʃ', 'ʒ') -> "ɪz"
                    cleanBase.lastOrNull() in setOf('p', 't', 'k', 'f', 'θ') -> "s"
                    else -> "z"
                }
                "[${cleanBase}$ending]"
            }

            else -> generateApproxIpa(lower)
        }
    }

    private val builtInWords = mapOf(
        "turn" to WordEntry(
            "[tɜːn]",
            emptyList(),
            "1. Move in a circular direction wholly or partly round an axis or point.\n2. Change or cause to change in nature, state, form, or colour; become.",
            "поворачивать(ся); оборачиваться; превращаться, оказываться"
        ),
        "witch" to WordEntry(
            "[wɪtʃ]",
            emptyList(),
            "A person thought to have magic powers, especially a woman in folklore wearing a pointed hat.",
            "ведьма, колдунья"
        ),
        "night" to WordEntry(
            "[naɪt]",
            emptyList(),
            "The period of darkness in each twenty-four hours; the time from sunset to sunrise.",
            "ночь, вечер"
        ),
        "dark" to WordEntry(
            "[dɑːk]",
            emptyList(),
            "With little or no light; hidden, mysterious, or gloomy.",
            "тёмный, мрачный; темнота"
        ),
        "magic" to WordEntry(
            "[ˈmædʒɪk]",
            emptyList(),
            "The power of apparently influencing events by using mysterious or supernatural forces.",
            "магия, волшебство, колдовство"
        ),
        "shadow" to WordEntry(
            "[ˈʃædəʊ]",
            emptyList(),
            "A dark area or shape produced by a body coming between rays of light and a surface.",
            "тень, полумрак, призрак"
        ),
        "kingdom" to WordEntry(
            "[ˈkɪŋdəm]",
            emptyList(),
            "A country, state, or territory ruled by a king or queen.",
            "королевство, царство"
        ),
        "castle" to WordEntry(
            "[ˈkɑːsl]",
            emptyList(),
            "A large building fortified against attack with thick walls and towers.",
            "замок, крепость"
        ),
        "vampire" to WordEntry(
            "[ˈvæmpaɪə]",
            emptyList(),
            "A mythical creature that subsists by feeding on the vital essence of the living.",
            "вампир, упырь"
        ),
        "forest" to WordEntry(
            "[ˈfɒrɪst]",
            emptyList(),
            "A large area covered chiefly with trees and undergrowth.",
            "лес, лесной массив"
        ),
        "ancient" to WordEntry(
            "[ˈeɪnʃənt]",
            emptyList(),
            "Belonging to the very distant past and no longer in existence.",
            "древний, старинный, античный"
        ),
        "silence" to WordEntry(
            "[ˈsaɪləns]",
            emptyList(),
            "Complete absence of sound; the fact or state of abstaining from speech.",
            "тишина, молчание, безмолвие"
        ),
        "whisper" to WordEntry(
            "[ˈwɪspə]",
            emptyList(),
            "Speak very softly using one's breath rather than one's throat.",
            "шёпот; шептать"
        ),
        "world" to WordEntry(
            "[wɜːld]",
            emptyList(),
            "The earth, together with all of its countries and peoples; a particular sphere of activity.",
            "мир, свет, вселенная"
        ),
        "time" to WordEntry(
            "[taɪm]",
            emptyList(),
            "The indefinite continued progress of existence and events in the past, present, and future.",
            "время, пора, раз"
        ),
        "look" to WordEntry(
            "[lʊk]",
            emptyList(),
            "Direct one's gaze toward someone or something; have the appearance or give the impression of being.",
            "смотреть, глядеть; выглядеть"
        ),
        "say" to WordEntry(
            "[seɪ]",
            emptyList(),
            "Utter words so as to convey information, an opinion, a feeling or intention.",
            "говорить, сказать"
        ),
        "know" to WordEntry(
            "[nəʊ]",
            emptyList(),
            "Be aware of through observation, inquiry, or information.",
            "знать, понимать, узнавать"
        ),
        "think" to WordEntry(
            "[θɪŋk]",
            emptyList(),
            "Have a particular opinion, belief, or idea about someone or something.",
            "думать, полагать, считать"
        ),
        "see" to WordEntry(
            "[siː]",
            emptyList(),
            "Perceive with the eyes; discern visually; understand.",
            "видеть, смотреть, понимать"
        ),
        "come" to WordEntry(
            "[kʌm]",
            emptyList(),
            "Move or travel towards or into a place thought of as near or familiar to the speaker.",
            "приходить, приезжать, наступать"
        ),
        "go" to WordEntry(
            "[ɡəʊ]",
            emptyList(),
            "Move from one place to another; travel; leave or depart.",
            "идти, ехать, уходить"
        ),
        "make" to WordEntry(
            "[meɪk]",
            emptyList(),
            "Form something by putting parts together or combining substances; cause something to exist.",
            "делать, создавать, заставлять"
        ),
        "take" to WordEntry(
            "[teɪk]",
            emptyList(),
            "Lay hold of something with one's hands; reach for and hold; remove from a place.",
            "брать, взять, принимать"
        ),
        "find" to WordEntry(
            "[faɪnd]",
            emptyList(),
            "Discover or perceive by chance or unexpectedly; recognize or discover to be present.",
            "находить, обнаруживать, считать"
        ),
        "give" to WordEntry(
            "[ɡɪv]",
            emptyList(),
            "Freely transfer the possession of something to someone; cause or allow to have.",
            "давать, отдавать, дарить"
        ),
        "tell" to WordEntry(
            "[tel]",
            emptyList(),
            "Communicate information to someone in spoken or written words.",
            "рассказывать, сообщать, говорить"
        ),
        "feel" to WordEntry(
            "[fiːl]",
            emptyList(),
            "Be aware of through touching or being touched; experience an emotion or sensation.",
            "чувствовать, ощущать"
        ),
        "leave" to WordEntry(
            "[liːv]",
            emptyList(),
            "Go away from; allow to remain.",
            "уходить, покидать, оставлять"
        ),
        "hear" to WordEntry(
            "[hɪə]",
            emptyList(),
            "Perceive with the ear the sound made by someone or something.",
            "слышать, услышать, слушать"
        ),
        "stand" to WordEntry(
            "[stænd]",
            emptyList(),
            "Have or maintain an upright position, supported by one's feet.",
            "стоять, вставать, выдерживать"
        ),
        "light" to WordEntry(
            "[laɪt]",
            emptyList(),
            "The natural agent that stimulates sight and makes things visible; of little weight.",
            "свет, огонь; лёгкий, светлый"
        ),
        "hand" to WordEntry(
            "[hænd]",
            emptyList(),
            "The end part of a person's arm beyond the wrist, including the palm, fingers, and thumb.",
            "рука, кисть руки; передавать"
        ),
        "eye" to WordEntry(
            "[aɪ]",
            emptyList(),
            "Each of a pair of globular organs of sight in the head of humans and vertebrate animals.",
            "глаз, око, взгляд"
        ),
        "voice" to WordEntry(
            "[vɔɪs]",
            emptyList(),
            "The sound produced in a person's larynx and uttered through the mouth, as speech or song.",
            "голос, мнение"
        ),
        "door" to WordEntry(
            "[dɔː]",
            emptyList(),
            "A hinged, sliding, or revolving barrier at the entrance to a building, room, or vehicle.",
            "дверь, вход, выход"
        ),
        "man" to WordEntry(
            "[mæn]",
            emptyList(),
            "An adult human male; a human being of either sex.",
            "мужчина, человек"
        ),
        "woman" to WordEntry("[ˈwʊmən]", emptyList(), "An adult female human being.", "женщина"),
        "thing" to WordEntry(
            "[θɪŋ]",
            emptyList(),
            "An object that one need not, cannot, or does not wish to give a specific name to.",
            "вещь, предмет, дело"
        ),
        "way" to WordEntry(
            "[weɪ]",
            emptyList(),
            "A method, style, or manner of doing something; a road, track, or path.",
            "путь, дорога, способ"
        ),
        "你好" to WordEntry(
            "nǐ hǎo",
            listOf("nǐ" to 3, "hǎo" to 3),
            "用于打招呼的敬辞，表示问候。",
            "здравствуйте, привет"
        ),
        "你" to WordEntry("nǐ", listOf("nǐ" to 3), "称对方（一个人）。", "ты, вы"),
        "好" to WordEntry(
            "hǎo",
            listOf("hǎo" to 3),
            "优点多的；使人满意的（跟“坏”相对）。",
            "хороший, хорошо, ладно"
        ),
        "世界" to WordEntry(
            "shì jiè",
            listOf("shì" to 4, "jiè" to 4),
            "自然界和人类社会的一切事物的总和。",
            "мир, вселенная, свет"
        ),
        "今天" to WordEntry(
            "jīn tiān",
            listOf("jīn" to 1, "tiān" to 1),
            "说话的这一天。",
            "сегодня, нынешний день"
        ),
        "天气" to WordEntry(
            "tiān qì",
            listOf("tiān" to 1, "qì" to 4),
            "一定区域一定时间内大气中发生的各种气象变化。",
            "погода"
        ),
        "很" to WordEntry("hěn", listOf("hěn" to 3), "表示程度高；相当。", "очень, весьма"),
        "中国" to WordEntry(
            "zhōng guó",
            listOf("zhōng" to 1, "guó" to 2),
            "中华人民共和国的简称，位于亚洲东部。",
            "Китай"
        ),
        "学习" to WordEntry(
            "xué xí",
            listOf("xué" to 2, "xí" to 2),
            "从阅读、听讲、研究、实践中获得知识或技能。",
            "учиться, изучать, обучение"
        ),
        "书" to WordEntry("shū", listOf("shū" to 1), "装订成册的著作。", "книга, письмо, писать"),
        "谢谢" to WordEntry(
            "xiè xie",
            listOf("xiè" to 4, "xie" to 5),
            "对别人的好意表示感谢。",
            "спасибо, благодарить"
        ),
        "朋友" to WordEntry(
            "péng you",
            listOf("péng" to 2, "you" to 5),
            "彼此有交情的人。",
            "друг, товарищ"
        )
    )
    private val functionWords = mapOf(
        // Артикли и указательные местоимения
        "the" to WordEntry("[ðə / ðiː]", emptyList(), "Definite article: refers to a specific or already known person or thing.", "определённый артикль (этот, тот самый — не переводится)"),
        "a" to WordEntry("[ə / eɪ]", emptyList(), "Indefinite article: refers to any single unspecified person or thing.", "неопределённый артикль (один, какой-то — не переводится)"),
        "an" to WordEntry("[ən / æn]", emptyList(), "Form of the indefinite article 'a' used before vowel sounds.", "неопределённый артикль перед гласными (один, некий)"),
        "this" to WordEntry("[ðɪs]", emptyList(), "Used to identify a specific person or thing close at hand or being indicated.", "этот, эта, это"),
        "that" to WordEntry("[ðæt]", emptyList(), "Used to identify a specific person or thing observed or heard; introduces a clause.", "тот, та, то; что, который"),
        "these" to WordEntry("[ðiːz]", emptyList(), "Plural of 'this': people or things near or just mentioned.", "эти"),
        "those" to WordEntry("[ðəʊz]", emptyList(), "Plural of 'that': people or things farther away or previously mentioned.", "те"),

        // Личные, притяжательные и возвратные местоимения
        "i" to WordEntry("[aɪ]", emptyList(), "First-person singular pronoun: the speaker or writer.", "я"),
        "me" to WordEntry("[miː]", emptyList(), "Object form of 'I': used as the object of a verb or preposition.", "мне, меня, мной"),
        "my" to WordEntry("[maɪ]", emptyList(), "Possessive determiner: belonging to or associated with the speaker.", "мой, моя, моё, мои"),
        "mine" to WordEntry("[maɪn]", emptyList(), "Possessive pronoun: that which belongs to me.", "мой, моя, моё, мои (самостоятельно)"),
        "myself" to WordEntry("[maɪˈself]", emptyList(), "Reflexive/emphatic form of 'I'.", "себя, себе, сам"),
        "you" to WordEntry("[juː]", emptyList(), "Second-person pronoun: the person or people being addressed.", "ты, вы, тебя, вас, тебе, вам"),
        "your" to WordEntry("[jɔː]", emptyList(), "Possessive determiner: belonging to the person or people addressed.", "твой, ваш"),
        "yours" to WordEntry("[jɔːz]", emptyList(), "Possessive pronoun: that which belongs to you.", "твой, ваш (самостоятельно)"),
        "yourself" to WordEntry("[jɔːˈself]", emptyList(), "Reflexive/emphatic form of 'you' (singular).", "себя, сам, сама"),
        "yourselves" to WordEntry("[jɔːˈselvz]", emptyList(), "Reflexive/emphatic form of 'you' (plural).", "себя, сами"),
        "he" to WordEntry("[hiː]", emptyList(), "Third-person singular masculine pronoun.", "он"),
        "him" to WordEntry("[hɪm]", emptyList(), "Object form of 'he'.", "его, ему, им, о нём"),
        "his" to WordEntry("[hɪz]", emptyList(), "Possessive form of 'he': belonging to a male person.", "его (притяжательное)"),
        "himself" to WordEntry("[hɪmˈself]", emptyList(), "Reflexive/emphatic form of 'he'.", "себя, себе, сам"),
        "she" to WordEntry("[ʃiː]", emptyList(), "Third-person singular feminine pronoun.", "она"),
        "her" to WordEntry("[hɜː]", emptyList(), "Object and possessive form of 'she'.", "её, ей, ею"),
        "hers" to WordEntry("[hɜːz]", emptyList(), "Possessive pronoun: that which belongs to her.", "её (самостоятельно)"),
        "herself" to WordEntry("[hɜːˈself]", emptyList(), "Reflexive/emphatic form of 'she'.", "себя, себе, сама"),
        "it" to WordEntry("[ɪt]", emptyList(), "Third-person singular pronoun for a thing, animal, or situation.", "оно, это, его, её"),
        "its" to WordEntry("[ɪts]", emptyList(), "Possessive determiner: belonging to a thing or animal.", "его, её, свой (о предмете или животном)"),
        "itself" to WordEntry("[ɪtˈself]", emptyList(), "Reflexive/emphatic form of 'it'.", "себя, само, само по себе"),
        "we" to WordEntry("[wiː]", emptyList(), "First-person plural pronoun: the speaker and one or more others.", "мы"),
        "us" to WordEntry("[ʌs]", emptyList(), "Object form of 'we'.", "нас, нам, нами"),
        "our" to WordEntry("[ˈaʊə]", emptyList(), "Possessive determiner: belonging to us.", "наш, наша, наше, наши"),
        "ours" to WordEntry("[ˈaʊəz]", emptyList(), "Possessive pronoun: that which belongs to us.", "наш, наши (самостоятельно)"),
        "ourselves" to WordEntry("[ˌaʊəˈselvz]", emptyList(), "Reflexive/emphatic form of 'we'.", "себя, сами"),
        "they" to WordEntry("[ðeɪ]", emptyList(), "Third-person plural pronoun: two or more people or things.", "они"),
        "them" to WordEntry("[ðem]", emptyList(), "Object form of 'they'.", "их, им, ими, о них"),
        "their" to WordEntry("[ðeə]", emptyList(), "Possessive determiner: belonging to them.", "их (притяжательное)"),
        "theirs" to WordEntry("[ðeəz]", emptyList(), "Possessive pronoun: that which belongs to them.", "их (самостоятельно)"),
        "themselves" to WordEntry("[ðəmˈselvz]", emptyList(), "Reflexive/emphatic form of 'they'.", "себя, себе, сами"),

        // Неопределённые и относительные местоимения
        "who" to WordEntry("[huː]", emptyList(), "Interrogative/relative pronoun referring to a person or people.", "кто, который"),
        "whom" to WordEntry("[huːm]", emptyList(), "Formal object form of 'who'.", "кого, кому, которого"),
        "whose" to WordEntry("[huːz]", emptyList(), "Possessive form of 'who' or 'which'.", "чей, чья, чьё, которого"),
        "which" to WordEntry("[wɪtʃ]", emptyList(), "Asking for information specifying one or more items; relative pronoun.", "который, какой, что"),
        "what" to WordEntry("[wɒt]", emptyList(), "Asking for information specifying something; that which.", "что, какой, то что"),
        "someone" to WordEntry("[ˈsʌmwʌn]", emptyList(), "An unknown or unspecified person.", "кто-то, кто-нибудь"),
        "somebody" to WordEntry("[ˈsʌmbədi]", emptyList(), "Some person; someone.", "кто-то, кто-нибудь"),
        "something" to WordEntry("[ˈsʌmθɪŋ]", emptyList(), "A thing that is unspecified or unknown.", "что-то, что-нибудь, нечто"),
        "anyone" to WordEntry("[ˈeniwʌn]", emptyList(), "Any person at all.", "кто-нибудь, любой, никто (в отрицании)"),
        "anybody" to WordEntry("[ˈenibɒdi]", emptyList(), "Any person; anyone.", "кто-нибудь, всякий"),
        "anything" to WordEntry("[ˈeniθɪŋ]", emptyList(), "A thing of any kind, no matter what.", "что-нибудь, всё что угодно, ничто"),
        "everyone" to WordEntry("[ˈevriwʌn]", emptyList(), "Every person; everybody.", "все, каждый"),
        "everybody" to WordEntry("[ˈevribɒdi]", emptyList(), "Every person.", "все, каждый человек"),
        "everything" to WordEntry("[ˈevriθɪŋ]", emptyList(), "All things; all the things of a group or class.", "всё"),
        "no one" to WordEntry("[ˈnəʊ wʌn]", emptyList(), "No person; not anyone.", "никто"),
        "nobody" to WordEntry("[ˈnəʊbədi]", emptyList(), "No person; no one.", "никто, никого"),
        "nothing" to WordEntry("[ˈnʌθɪŋ]", emptyList(), "Not anything; no single thing.", "ничто, ничего"),
        "some" to WordEntry("[sʌm]", emptyList(), "An unspecified amount or number of.", "несколько, некоторые, немного"),
        "any" to WordEntry("[ˈeni]", emptyList(), "One or some of a thing or number of things, no matter how much or many.", "любой, какой-нибудь, сколько-нибудь"),
        "all" to WordEntry("[ɔːl]", emptyList(), "The whole quantity or extent of a particular group or thing.", "все, весь, вся, всё"),
        "both" to WordEntry("[bəʊθ]", emptyList(), "Two people or things regarded and identified together.", "оба, обе"),
        "each" to WordEntry("[iːtʃ]", emptyList(), "Every one of two or more people or things, regarded separately.", "каждый (в отдельности)"),
        "every" to WordEntry("[ˈevri]", emptyList(), "Used to refer to all the individual members of a set without exception.", "каждый, всякий"),
        "either" to WordEntry("[ˈaɪðə / ˈiːðə]", emptyList(), "One or the other of two people or things.", "любой из двух; также (в отрицании)"),
        "neither" to WordEntry("[ˈnaɪðə / ˈniːðə]", emptyList(), "Not the one nor the other of two people or things.", "ни один из двух, ни тот ни другой"),
        "other" to WordEntry("[ˈʌðə]", emptyList(), "Used to refer to a person or thing that is different from one already mentioned.", "другой, иной"),
        "another" to WordEntry("[əˈnʌðə]", emptyList(), "One more; an additional or different person or thing.", "ещё один, другой"),
        "such" to WordEntry("[sʌtʃ]", emptyList(), "Of the type previously implied or mentioned.", "такой, подобный"),
        "none" to WordEntry("[nʌn]", emptyList(), "Not any; no person or persons.", "никто, ничто, ни один"),

        // Основные предлоги (Prepositions)
        "in" to WordEntry("[ɪn]", emptyList(), "Expressing the situation of something enclosed or surrounded by something else.", "в, внутри, через (о времени)"),
        "on" to WordEntry("[ɒn]", emptyList(), "Physically in contact with and supported by a surface; concerning.", "на, по, в (о днях недели)"),
        "at" to WordEntry("[æt]", emptyList(), "Expressing location or arrival in a particular place or position; at a time.", "в, у, на, при (указывает точку или время)"),
        "to" to WordEntry("[tuː / tə]", emptyList(), "Expressing motion in the direction of; infinitive marker before verbs.", "к, в, на, для; частица инфинитива"),
        "for" to WordEntry("[fɔː / fə]", emptyList(), "Intended to belong to or be used by; because of; during a period.", "для, ради, за, в течение, так как"),
        "with" to WordEntry("[wɪð]", emptyList(), "Accompanied by another person or thing; having or possessing.", "с, вместе с, при помощи"),
        "without" to WordEntry("[wɪˈðaʊt]", emptyList(), "In the absence of; not having or showing.", "без"),
        "from" to WordEntry("[frɒm]", emptyList(), "Indicating the point in space or time at which a journey, motion, or action starts.", "из, от, с"),
        "of" to WordEntry("[ɒv / əv]", emptyList(), "Expressing the relationship between a part and a whole or possession.", "из, о, от (передаёт родительный падеж)"),
        "by" to WordEntry("[baɪ]", emptyList(), "Identifying the agent performing an action; beside; not later than.", "у, около, мимо, к (сроку), посредством"),
        "about" to WordEntry("[əˈbaʊt]", emptyList(), "On the subject of; concerning; approximately.", "о, об, насчёт, около, приблизительно"),
        "as" to WordEntry("[æz / əz]", emptyList(), "Used in comparisons; in the role of; while or because.", "как, в качестве, так как, когда"),
        "into" to WordEntry("[ˈɪntuː]", emptyList(), "Expressing movement or action with the result that someone or something becomes enclosed.", "в, внутрь (направление движения)"),
        "out" to WordEntry("[aʊt]", emptyList(), "Moving or appearing to move away from a particular place.", "из, вне, наружу"),
        "over" to WordEntry("[ˈəʊvə]", emptyList(), "Extending directly upwards from; more than; finished.", "над, через, свыше, оконченный"),
        "under" to WordEntry("[ˈʌndə]", emptyList(), "Extending or directly below something; less than.", "под, ниже, при"),
        "between" to WordEntry("[bɪˈtwiːn]", emptyList(), "At, into, or across the space separating two objects or regions.", "между (двумя)"),
        "among" to WordEntry("[əˈmʌŋ]", emptyList(), "Surrounded by; in the company of three or more people or things.", "среди, посреди, между (многими)"),
        "through" to WordEntry("[θruː]", emptyList(), "Moving in one side and out of the other side of; by means of.", "через, сквозь, благодаря"),
        "during" to WordEntry("[ˈdjʊərɪŋ]", emptyList(), "Throughout the course or duration of a period of time.", "в течение, во время"),
        "before" to WordEntry("[bɪˈfɔː]", emptyList(), "During the period of time preceding a particular event or time; in front of.", "до, перед, прежде чем"),
        "after" to WordEntry("[ˈɑːftə]", emptyList(), "In the time following an event or another period of time; behind.", "после, за, спустя"),
        "since" to WordEntry("[sɪns]", emptyList(), "In the intervening period between the time mentioned and the time under consideration.", "с тех пор как, с, так как"),
        "until" to WordEntry("[ʌnˈtɪl]", emptyList(), "Up to the point in time or the event mentioned.", "до, до тех пор пока не"),
        "till" to WordEntry("[tɪl]", emptyList(), "Less formal variant of 'until'.", "до, пока не"),
        "against" to WordEntry("[əˈɡenst]", emptyList(), "In opposition to; in physical contact with.", "против, напротив, о (опереться)"),
        "across" to WordEntry("[əˈkrɒs]", emptyList(), "From one side to the other of a place, area, or object.", "через, поперёк, на той стороне"),
        "along" to WordEntry("[əˈlɒŋ]", emptyList(), "Moving in a constant direction on a path or any more or less horizontal surface.", "вдоль, по"),
        "around" to WordEntry("[əˈraʊnd]", emptyList(), "Located or situated on every side; approximately.", "вокруг, кругом, около"),
        "behind" to WordEntry("[bɪˈhaɪnd]", emptyList(), "At or to the far side of something, typically so as to be hidden by it.", "за, позади, сзади"),
        "beyond" to WordEntry("[bɪˈjɒnd]", emptyList(), "At or to the further side of; outside the limits of.", "за пределами, по ту сторону, сверх"),
        "beside" to WordEntry("[bɪˈsaɪd]", emptyList(), "At the side of; next to.", "рядом с, около, возле"),
        "besides" to WordEntry("[bɪˈsaɪdz]", emptyList(), "In addition to; apart from.", "кроме того, помимо"),
        "near" to WordEntry("[nɪə]", emptyList(), "At or to a short distance away from a place.", "около, возле, близко"),
        "toward" to WordEntry("[təˈwɔːd]", emptyList(), "In the direction of.", "к, по направлению к"),
        "towards" to WordEntry("[təˈwɔːdz]", emptyList(), "In the direction of (British variant of 'toward').", "к, по направлению к, около"),
        "upon" to WordEntry("[əˈpɒn]", emptyList(), "More formal term for 'on', especially in abstract senses.", "на, по, после"),
        "within" to WordEntry("[wɪˈðɪn]", emptyList(), "Inside the range or bounds of something.", "внутри, в пределах, не позднее"),
        "above" to WordEntry("[əˈbʌv]", emptyList(), "In extended space over and not touching; higher than.", "над, выше, свыше"),
        "below" to WordEntry("[bɪˈləʊ]", emptyList(), "At a lower level or layer than.", "ниже, под"),
        "beneath" to WordEntry("[bɪˈniːθ]", emptyList(), "Extending or directly underneath something.", "под, ниже, внизу"),
        "off" to WordEntry("[ɒf]", emptyList(), "Away from the place in question; so as to be removed or separated.", "с, от, прочь, выключено"),
        "onto" to WordEntry("[ˈɒntuː]", emptyList(), "Moving to a location on the surface of.", "на (поверхность)"),
        "throughout" to WordEntry("[θruːˈaʊt]", emptyList(), "In every part of a place or object; from beginning to end.", "повсюду, на всём протяжении"),
        "despite" to WordEntry("[dɪˈspaɪt]", emptyList(), "Without being affected by; in spite of.", "несмотря на, вопреки"),
        "except" to WordEntry("[ɪkˈsept]", emptyList(), "Not including; other than.", "кроме, за исключением"),
// Союзы и связки (Conjunctions)
        "and" to WordEntry("[ænd / ənd]", emptyList(), "Used to connect words of the same part of speech, clauses, or sentences.", "и, а, да"),
        "but" to WordEntry("[bʌt]", emptyList(), "Used to introduce a phrase or clause contrasting with what has already been mentioned.", "но, а, однако, кроме"),
        "or" to WordEntry("[ɔː]", emptyList(), "Used to link alternatives.", "или, либо, иначе"),
        "nor" to WordEntry("[nɔː]", emptyList(), "Used before the second or further of two or more alternatives to indicate that they are each untrue.", "ни, также не"),
        "so" to WordEntry("[səʊ]", emptyList(), "To such a great extent; therefore; in order that.", "так, таким образом, поэтому, итак"),
        "yet" to WordEntry("[jet]", emptyList(), "Up until the present or a specified time; nevertheless.", "ещё, уже, однако, тем не менее"),
        "because" to WordEntry("[bɪˈkɒz]", emptyList(), "For the reason that; since.", "потому что, так как"),
        "if" to WordEntry("[ɪf]", emptyList(), "Introducing a conditional clause; whether.", "если, ли"),
        "unless" to WordEntry("[ʌnˈles]", emptyList(), "Except if; used to introduce the case in which a statement being made is not true.", "если не, пока не"),
        "although" to WordEntry("[ɔːlˈðəʊ]", emptyList(), "In spite of the fact that; even though.", "хотя, несмотря на то что"),
        "though" to WordEntry("[ðəʊ]", emptyList(), "Despite the fact that; however.", "хотя, всё же, однако"),
        "while" to WordEntry("[waɪl]", emptyList(), "During the time that; at the same time as; whereas.", "пока, в то время как, хотя"),
        "whereas" to WordEntry("[ˌweərˈæz]", emptyList(), "In contrast or comparison with the fact that.", "тогда как, принимая во внимание"),
        "whether" to WordEntry("[ˈweðə]", emptyList(), "Expressing a doubt or choice between alternatives.", "ли, будь то"),
        "however" to WordEntry("[haʊˈevə]", emptyList(), "Used to introduce a statement that contrasts with something said previously.", "однако, тем не менее, как бы ни"),
        "therefore" to WordEntry("[ˈðeəfɔː]", emptyList(), "For that reason; consequently.", "поэтому, следовательно"),
        "thus" to WordEntry("[ðʌs]", emptyList(), "As a result or consequence of this; in this manner.", "таким образом, так, следовательно"),
        "moreover" to WordEntry("[mɔːrˈəʊvə]", emptyList(), "As a further matter; besides.", "более того, кроме того"),
        "furthermore" to WordEntry("[ˌfɜːðəˈmɔː]", emptyList(), "In addition; besides.", "к тому же, более того"),
        "meanwhile" to WordEntry("[ˈmiːnwaɪl]", emptyList(), "In the intervening period of time.", "тем временем, между тем"),
        "otherwise" to WordEntry("[ˈʌðəwaɪz]", emptyList(), "In circumstances different from those present or considered; or else.", "иначе, в противном случае, по-другому"),
        "instead" to WordEntry("[ɪnˈsted]", emptyList(), "As an alternative or substitute.", "вместо этого, взамен"),
// Вспомогательные и модальные глаголы
        "be" to WordEntry("[biː]", emptyList(), "Exist; occur; used as an auxiliary verb.", "быть, находиться, являться"),
        "am" to WordEntry("[æm / əm]", emptyList(), "First-person singular present of 'be'.", "есть, являюсь (форма 'be' для I)"),
        "is" to WordEntry("[ɪz]", emptyList(), "Third-person singular present of 'be'.", "есть, является (форма 'be' для he/she/it)"),
        "are" to WordEntry("[ɑː / ə]", emptyList(), "Second-person singular and all plural present forms of 'be'.", "есть, являются (форма 'be' для you/we/they)"),
        "was" to WordEntry("[wɒz]", emptyList(), "First and third-person singular past of 'be'.", "был, была, было"),
        "were" to WordEntry("[wɜː]", emptyList(), "Second-person singular and all plural past forms of 'be'.", "были, был (для you/we/they)"),
        "been" to WordEntry("[biːn]", emptyList(), "Past participle of 'be'.", "бывший, побывавший (причастие от 'be')"),
        "being" to WordEntry("[ˈbiːɪŋ]", emptyList(), "Present participle of 'be'; existence; a living creature.", "будучи; бытие, существо"),
        "have" to WordEntry("[hæv]", emptyList(), "Possess, own, or hold; auxiliary verb for perfect tenses.", "иметь, обладать; вспомогательный глагол"),
        "has" to WordEntry("[hæz]", emptyList(), "Third-person singular present of 'have'.", "имеет (форма 'have' для he/she/it)"),
        "had" to WordEntry("[hæd]", emptyList(), "Past and past participle of 'have'.", "имел, имела, имели"),
        "having" to WordEntry("[ˈhævɪŋ]", emptyList(), "Present participle of 'have'.", "имея, обладая"),
        "do" to WordEntry("[duː]", emptyList(), "Perform an action; auxiliary verb for questions and negatives.", "делать, выполнять; вспомогательный глагол"),
        "does" to WordEntry("[dʌz]", emptyList(), "Third-person singular present of 'do'.", "делает (форма 'do' для he/she/it)"),
        "did" to WordEntry("[dɪd]", emptyList(), "Past of 'do'.", "делал, сделал"),
        "done" to WordEntry("[dʌn]", emptyList(), "Past participle of 'do'; finished.", "сделанный, готовый"),
        "can" to WordEntry("[kæn / kən]", emptyList(), "Be able to; be permitted to.", "мочь, уметь"),
        "could" to WordEntry("[kʊd]", emptyList(), "Past of 'can'; used to indicate possibility or polite request.", "мог, могла, мог бы"),
        "will" to WordEntry("[wɪl]", emptyList(), "Expressing the future tense; expressing inevitable events or willingness.", "вспомогательный глагол будущего времени; воля"),
        "would" to WordEntry("[wʊd]", emptyList(), "Past of 'will'; used for hypothetical situations or polite requests.", "бы (частица условного наклонения), хотел бы"),
        "shall" to WordEntry("[ʃæl]", emptyList(), "Expressing the future tense or strong assertion/obligation.", "должен, следует (будущее время)"),
        "should" to WordEntry("[ʃʊd]", emptyList(), "Used to indicate obligation, duty, or correctness.", "следует, должен, следовало бы"),
        "may" to WordEntry("[meɪ]", emptyList(), "Expressing possibility or permission.", "мочь (иметь разрешение или вероятность)"),
        "might" to WordEntry("[maɪt]", emptyList(), "Past of 'may'; used to express tentative possibility.", "мог бы, возможно, вероятно"),
        "must" to WordEntry("[mʌst]", emptyList(), "Be obliged to; should (expressing necessity).", "должен, обязан, должно быть"),
        "ought" to WordEntry("[ɔːt]", emptyList(), "Used to indicate duty or correctness, typically when criticizing.", "следует, должен (с частицей to)"),
// Вопросительные слова и базовые наречия
        "where" to WordEntry("[weə]", emptyList(), "In or to what place or position.", "где, куда"),
        "when" to WordEntry("[wen]", emptyList(), "At what time; at or on which.", "когда"),
        "why" to WordEntry("[waɪ]", emptyList(), "For what reason or purpose.", "почему, зачем"),
        "how" to WordEntry("[haʊ]", emptyList(), "In what way or manner; by what means.", "как, каким образом, насколько"),
        "here" to WordEntry("[hɪə]", emptyList(), "In, at, or to this place or position.", "здесь, тут, сюда"),
        "there" to WordEntry("[ðeə]", emptyList(), "In, at, or to that place or position.", "там, туда, вот"),
        "now" to WordEntry("[naʊ]", emptyList(), "At the present time or moment.", "сейчас, теперь"),
        "then" to WordEntry("[ðen]", emptyList(), "At that time; after that; next.", "тогда, затем, потом"),
        "always" to WordEntry("[ˈɔːlweɪz]", emptyList(), "At all times; on all occasions.", "всегда"),
        "never" to WordEntry("[ˈnevə]", emptyList(), "At no time in the past or future; not ever.", "никогда"),
        "often" to WordEntry("[ˈɒfn]", emptyList(), "Frequently; many times.", "часто"),
        "sometimes" to WordEntry("[ˈsʌmtaɪmz]", emptyList(), "Occasionally, rather than all of the time.", "иногда, порой"),
        "usually" to WordEntry("[ˈjuːʒuəli]", emptyList(), "Under normal conditions; generally.", "обычно, обыкновенно"),
        "already" to WordEntry("[ɔːlˈredi]", emptyList(), "Before or by now or the time in question.", "уже"),
        "still" to WordEntry("[stɪl]", emptyList(), "Up to and including the present or the time mentioned; not moving.", "всё ещё, до сих пор; неподвижный"),
        "just" to WordEntry("[dʒʌst]", emptyList(), "Exactly; very recently; simply; fair.", "только что, просто, как раз, справедливый"),
        "only" to WordEntry("[ˈəʊnli]", emptyList(), "And no one or nothing more besides; solely.", "только, лишь, единственный"),
        "even" to WordEntry("[ˈiːvn]", emptyList(), "Used to emphasize something surprising or extreme; flat and smooth.", "даже; ровный, чётный"),
        "also" to WordEntry("[ˈɔːlsəʊ]", emptyList(), "In addition; too.", "также, тоже"),
        "too" to WordEntry("[tuː]", emptyList(), "To a higher degree than is desirable; in addition.", "слишком; также, тоже"),
        "very" to WordEntry("[ˈveri]", emptyList(), "In a high degree; extremely.", "очень, весьма, тот самый"),
        "quite" to WordEntry("[kwaɪt]", emptyList(), "To the utmost or most absolute extent; fairly.", "довольно, вполне, совсем"),
        "rather" to WordEntry("[ˈrɑːðə]", emptyList(), "To a certain or significant extent; preferably.", "довольно, скорее, вернее"),
        "almost" to WordEntry("[ˈɔːlməʊst]", emptyList(), "Not quite; very nearly.", "почти, едва не"),
        "enough" to WordEntry("[ɪˈnʌf]", emptyList(), "As much or as many as required.", "достаточно, довольно"),
        "again" to WordEntry("[əˈɡen]", emptyList(), "Another time; once more.", "снова, опять"),
        "ever" to WordEntry("[ˈevə]", emptyList(), "At any time.", "когда-либо, когда-нибудь"),
        "once" to WordEntry("[wʌns]", emptyList(), "On one occasion or for one time only; as soon as.", "однажды, один раз, как только"),
        "soon" to WordEntry("[suːn]", emptyList(), "In or after a short time.", "скоро, вскоре"),
        "perhaps" to WordEntry("[pəˈhæps]", emptyList(), "Used to express uncertainty or possibility.", "возможно, может быть"),
        "maybe" to WordEntry("[ˈmeɪbi]", emptyList(), "Perhaps; possibly.", "может быть, наверное"),
        "really" to WordEntry("[ˈrɪəli]", emptyList(), "In actual fact, as opposed to what is said or imagined.", "действительно, на самом деле, очень"),
        "well" to WordEntry("[wel]", emptyList(), "In a good or satisfactory way; thoroughly.", "хорошо, ладно, что ж; колодец"),
        "not" to WordEntry("[nɒt]", emptyList(), "Used with an auxiliary verb or 'be' to form the negative.", "не, нет"),
        "no" to WordEntry("[nəʊ]", emptyList(), "Not any; used to give a negative response.", "нет, никакой, нисколько"),
        "yes" to WordEntry("[jes]", emptyList(), "Used to give an affirmative response.", "да")
    )
    private val builtInIdioms = mapOf(
        "turn out" to "оказаться, выясниться, получиться",
        "give up" to "сдаваться, бросать (привычку или попытки)",
        "piece of cake" to "проще простого, пустяковое дело",
        "once upon a time" to "давным-давно, однажды",
        "in the middle of" to "посреди, в разгар чего-либо",
        "as a matter of fact" to "на самом деле, фактически",
        "at the same time" to "в то же время, одновременно",
        "by the way" to "кстати, между прочим",
        "for a while" to "на некоторое время, ненадолго",
        "in front of" to "перед, впереди",
        "look forward to" to "с нетерпением ждать",
        "马马虎虎" to "так себе, кое-как, спустя рукава (чэнъюй)",
        "一举两得" to "одним выстрелом убить двух зайцев (чэнъюй)",
        "不知所措" to "растеряться, не знать, что делать (чэнъюй)",
        "画蛇添足" to "переусердствовать, сделать лишнее (чэнъюй)",
        "天气很好" to "погода очень хорошая"
    )
    private var dictDb: UserDictDb? = null

    fun initDb(context: Context) {
        PrebuiltDictManager.init(context.applicationContext)
        if (dictDb == null) {
            dictDb = UserDictDb(context.applicationContext)
        }
    }

    fun getDb(context: Context): UserDictDb {
        initDb(context)
        return dictDb!!
    }

    fun isGoogleMlKitSupported(context: Context): Boolean {
        return try {
            val gmsClass = Class.forName("com.google.android.gms.common.GoogleApiAvailability")
            val getInstance = gmsClass.getMethod("getInstance")
            val instance = getInstance.invoke(null)
            val isAvailable = gmsClass.getMethod("isGooglePlayServicesAvailable", Context::class.java)
            val status = isAvailable.invoke(instance, context) as Int
            status == 0 // ConnectionResult.SUCCESS == 0
        } catch (_: Throwable) {
            false
        }
    }

    fun isNetworkAvailable(context: Context): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return false
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: Throwable) {
            false
        }
    }


    private val toneMarksMap = mapOf(
        'a' to charArrayOf('ā', 'á', 'ǎ', 'à', 'a'),
        'e' to charArrayOf('ē', 'é', 'ě', 'è', 'e'),
        'i' to charArrayOf('ī', 'í', 'ǐ', 'ì', 'i'),
        'o' to charArrayOf('ō', 'ó', 'ǒ', 'ò', 'o'),
        'u' to charArrayOf('ū', 'ú', 'ǔ', 'ù', 'u'),
        'ü' to charArrayOf('ǖ', 'ǘ', 'ǚ', 'ǜ', 'ü')
    )
    private val irregularVerbs = mapOf(
        "was" to "be", "were" to "be", "been" to "be",
        "had" to "have", "did" to "do", "done" to "do",
        "swore" to "swear", "sworn" to "swear",
        "went" to "go", "gone" to "go",
        "saw" to "see", "seen" to "see",
        "took" to "take", "taken" to "take",
        "came" to "come", "gave" to "give", "given" to "give",
        "found" to "find", "thought" to "think", "told" to "tell",
        "became" to "become", "left" to "leave", "felt" to "feel",
        "brought" to "bring", "began" to "begin", "begun" to "begin",
        "kept" to "keep", "held" to "hold", "wrote" to "write", "written" to "write",
        "stood" to "stand", "heard" to "hear", "meant" to "mean", "met" to "meet",
        "ran" to "run", "paid" to "pay", "sat" to "sit",
        "spoke" to "speak", "spoken" to "speak", "led" to "lead",
        "grew" to "grow", "grown" to "grow", "lost" to "lose",
        "fell" to "fall", "fallen" to "fall", "sent" to "send",
        "built" to "build", "understood" to "understand",
        "drew" to "draw", "drawn" to "draw",
        "broke" to "break", "broken" to "break", "spent" to "spend",
        "wore" to "wear", "worn" to "wear",
        "chose" to "choose", "chosen" to "choose",
        "knew" to "know", "known" to "know",
        "threw" to "throw", "thrown" to "throw",
        "caught" to "catch", "taught" to "teach",
        "fought" to "fight", "bought" to "buy"
    )

    private fun applyToneMark(syllable: String, tone: Int): String {
        if (tone !in 1..4) return syllable
        val clean = syllable.replace("u:", "ü").replace("v", "ü")
        val lower = clean.lowercase()
        val idx = tone - 1
        val targetPos = when {
            lower.contains('a') -> lower.indexOf('a')
            lower.contains('e') -> lower.indexOf('e')
            lower.contains("ou") -> lower.indexOf('o')
            else -> lower.indexOfLast { it in "aeiouü" }
        }
        if (targetPos < 0) return clean
        val ch = lower[targetPos]
        val marked = toneMarksMap[ch]?.get(idx) ?: ch
        val finalChar = if (clean[targetPos].isUpperCase()) marked.uppercaseChar() else marked
        return clean.substring(0, targetPos) + finalChar + clean.substring(targetPos + 1)
    }

    fun parsePinyinSyllables(rawPinyin: String): List<PinyinSyllable> {
        if (rawPinyin.isBlank()) return emptyList()
        return rawPinyin.trim().split(Regex("\\s+")).map { token ->
            val digitTone = token.lastOrNull()?.digitToIntOrNull()
            if (digitTone != null && digitTone in 1..5) {
                val markedText = applyToneMark(token.dropLast(1), digitTone)
                PinyinSyllable(markedText, digitTone)
            } else {
                val inferredTone = when {
                    token.any { it in "āēīōūǖĀĒĪŌŪǕ" } -> 1
                    token.any { it in "áéíóúǘÁÉÍÓÚǗ" } -> 2
                    token.any { it in "ǎěǐǒǔǚǍĚǏǑǓǙ" } -> 3
                    token.any { it in "àèìòùǜÀÈÌÒÙǛ" } -> 4
                    else -> 5
                }
                PinyinSyllable(token, inferredTone)
            }
        }
    }

    fun detectLanguage(text: String): WordLang {
        val hasKana = text.any { ch ->
            val code = ch.code
            code in 0x3040..0x309F || code in 0x30A0..0x30FF
        }
        if (hasKana) return WordLang.JA

        val hasChinese = text.any { ch ->
            val code = ch.code
            code in 0x4E00..0x9FFF || code in 0x3400..0x4DBF
        }
        if (hasChinese) return WordLang.ZH

        val hasCyrillic = text.any { it in 'а'..'я' || it in 'А'..'Я' || it == 'ё' || it == 'Ё' }
        if (hasCyrillic) return WordLang.RU

        val hasGermanChars = text.any { it in "äöüßÄÖÜ" }
        if (hasGermanChars) return WordLang.DE

        val hasLatin = text.any { it in 'a'..'z' || it in 'A'..'Z' }
        if (hasLatin) {
            val words = text.lowercase().split(Regex("[^a-z]+")).filter { it.isNotEmpty() }
            val germanMarkers = setOf("der", "die", "das", "und", "nicht", "ich", "ist", "ein", "eine", "zu", "den", "dem", "des", "auf", "für", "mit", "sich", "auch")
            val deHits = words.count { it in germanMarkers }
            if (deHits >= 2 || (words.size in 1..3 && deHits == 1 && words.none { it in setOf("the", "and", "is", "to", "in", "of", "a") })) {
                return WordLang.DE
            }
            return WordLang.EN
        }
        return WordLang.UNKNOWN
    }

    fun isTargetLanguageWord(text: String, targetLang: TargetLang = TargetLang.RU): Boolean {
        return when (targetLang) {
            TargetLang.RU -> text.any { it in 'а'..'я' || it in 'А'..'Я' || it == 'ё' || it == 'Ё' }
            TargetLang.EN -> text.any { it in 'a'..'z' || it in 'A'..'Z' }
        }
    }

    fun hasForeignText(text: String): Boolean {
        return text.any { ch ->
            ch.isLetter() && ch !in 'а'..'я' && ch !in 'А'..'Я' && ch != 'ё' && ch != 'Ё'
        }
    }

    private fun lemmatizeEnglish(word: String): List<String> {
        val w = word.lowercase()
        val candidates = linkedSetOf(w)
        irregularVerbs[w]?.let { candidates.add(it) }
        if (w.endsWith("ies") && w.length > 4) candidates.add(w.dropLast(3) + "y")
        if (w.endsWith("es") && w.length > 3) {
            candidates.add(w.dropLast(2))
            candidates.add(w.dropLast(1))
        }
        if (w.endsWith("s") && w.length > 3) candidates.add(w.dropLast(1))
        if (w.endsWith("ied") && w.length > 4) candidates.add(w.dropLast(3) + "y")
        if (w.endsWith("ed") && w.length > 3) {
            candidates.add(w.dropLast(2))
            candidates.add(w.dropLast(1))
            if (w.length > 4 && w[w.length - 3] == w[w.length - 4]) {
                candidates.add(w.dropLast(3))
            }
        }
        if (w.endsWith("ing") && w.length > 4) {
            val stem = w.dropLast(3)
            candidates.add(stem)
            candidates.add(stem + "e")
            if (stem.length > 2 && stem.last() == stem[stem.length - 2]) {
                candidates.add(stem.dropLast(1))
            }
        }
        if (w.endsWith("ly") && w.length > 4) candidates.add(w.dropLast(2))
        return candidates.toList()
    }

    private fun generateApproxIpa(word: String): String {
        val s = word.lowercase()
            .replace("tion", "ʃn")
            .replace("sion", "ʒn")
            .replace("ight", "aɪt")
            .replace("ough", "ɔː")
            .replace("sh", "ʃ")
            .replace("ch", "tʃ")
            .replace("th", "θ")
            .replace("ph", "f")
            .replace("ee", "iː")
            .replace("oo", "uː")
            .replace("ea", "iː")
            .replace("ai", "eɪ")
            .replace("ay", "eɪ")
            .replace("oa", "əʊ")
            .replace("ou", "aʊ")
            .replace("ow", "aʊ")
            .replace("er", "ə")
            .replace("or", "ɔː")
            .replace("ar", "ɑː")
            .replace("qu", "kw")
            .replace("ck", "k")
            .replace("c", "k")
            .replace("y", "ɪ")
        return "[$s]"
    }

    private val zhExistsCache = object : LinkedHashMap<String, Boolean>(512, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Boolean>?): Boolean = size > 500
    }

    fun wordExistsInDb(word: String): Boolean {
        if (builtInWords.containsKey(word)) return true
        zhExistsCache[word]?.let { return it }
        val db = dictDb ?: return false
        val exists = db.existsZhWord(word)
        zhExistsCache[word] = exists
        return exists
    }

    private fun cleanCedictEnglish(raw: String): String {
        return raw
            .replace(Regex("\\[[^\\]]*\\]"), "")
            .replace(Regex("[\\u4E00-\\u9FFF]+\\|"), "")
            .replace(Regex("[\\u4E00-\\u9FFF]+"), "")
            .replace(Regex("\\(\\s*\\)"), "")
            .replace(Regex("\\s{2,}"), " ")
            .replace(Regex(";\\s*;"), ";")
            .trim(' ', ';', ',', '.')
    }

    // Одиночные слова: строго офлайн (SQLite словарь -> Мини-словарь -> ML Kit -> Пометка "Перевод не найден")
    suspend fun lookupWord(
        context: Context,
        rawWord: String,
        surroundingContext: String = "",
        autoTranslateToRu: Boolean = true,
        useOnline: Boolean = false,
        useGoogleMlKit: Boolean = true,
        targetLang: TargetLang = TargetLang.RU
    ): WordLookupResult = withContext(Dispatchers.IO) {
        initDb(context)
        val clean = rawWord.trim()
            .replace(Regex("’s$|'s$", RegexOption.IGNORE_CASE), "")
            .trim { !it.isLetterOrDigit() }
        val lang = detectLanguage(clean)
        val key = if (lang == WordLang.EN) clean.lowercase() else clean
        val foundIdiom = findIdiomInContext(key, surroundingContext)

        val canTranslateUnknownPhrase = useOnline || OfflineAiTranslator.isModelDownloaded(context)
        val notFoundMessage = if (canTranslateUnknownPhrase) {
            "Перевод слова не найден — попробуйте перевести всё предложение или выделить фразу"
        } else {
            "Перевод не найден"
        }

        // 1. Проверяем служебный словарь (EN), чтобы дать точную грамматическую справку
        val funcMatch = if (lang == WordLang.EN) {
            functionWords[key]?.let { key to it }
                ?: lemmatizeEnglish(key).firstNotNullOfOrNull { cand -> functionWords[cand]?.let { cand to it } }
        } else null

        // 2. Поиск в локальной базе SQLite (prebuilt_dicts.db + user_dicts.db)
        val db = dictDb
        if (db != null && (lang == WordLang.EN || lang == WordLang.ZH)) {
            val candidates = if (lang == WordLang.EN) lemmatizeEnglish(key) else listOf(key)
            val matchedRecords = candidates.mapNotNull { cand -> db.findWord(cand, lang)?.let { cand to it } }

            if (matchedRecords.isNotEmpty()) {
                val (_, primaryRec) = matchedRecords.first()
                val lemmaPair = matchedRecords.last()
                val baseFormWord = funcMatch?.first ?: lemmaPair.first

                val syllables = if (lang == WordLang.ZH) {
                    val rawPin = primaryRec.pinyinRaw.ifBlank { primaryRec.transcription }
                    if (rawPin.isNotBlank()) {
                        parsePinyinSyllables(rawPin)
                    } else {
                        clean.mapNotNull { ch ->
                            val charRec = db.findWord(ch.toString(), WordLang.ZH)
                            val charPin = charRec?.pinyinRaw?.ifBlank { charRec.transcription }.orEmpty()
                            parsePinyinSyllables(charPin).firstOrNull()
                        }
                    }
                } else emptyList()

                val baseIpa = funcMatch?.second?.transcription
                    ?: lemmaPair.second.transcription.ifBlank {
                        builtInWords[baseFormWord]?.transcription
                            ?: if (lang == WordLang.EN) generateApproxIpa(baseFormWord) else ""
                    }
                val surfaceIpa = if (lang == WordLang.EN) {
                    if (funcMatch != null && funcMatch.first == key) funcMatch.second.transcription
                    else getInflectedTranscription(clean, baseFormWord, baseIpa)
                } else baseIpa

                val dbCleanGlosses = matchedRecords
                    .flatMap { it.second.nativeDef.split(Regex("[;\\n]+")) }
                    .map { it.trim() }
                    .filter { it.isNotBlank() }

                val allCleanGlosses = buildList {
                    funcMatch?.second?.nativeDef?.let { add(it) }
                    addAll(dbCleanGlosses)
                }.distinct()

                val combinedNativeDef = allCleanGlosses
                    .take(5)
                    .joinToString("; ")

                val combinedRuRaw = matchedRecords
                    .map { it.second.ruTrans }
                    .filter { it.isNotBlank() }
                    .distinct()
                    .joinToString("; ")

                val cleanedRawTrans = if (lang == WordLang.ZH) cleanCedictEnglish(combinedRuRaw) else combinedRuRaw.trim()
                val distinctMeanings = extractDistinctMeanings(cleanedRawTrans, maxItems = 5)
                val joinedMeanings = distinctMeanings.joinToString(", ")

                fun hasCyrillicChars(s: String): Boolean = s.any { it in 'а'..'я' || it in 'А'..'Я' || it == 'ё' || it == 'Ё' }
                val russianItems = distinctMeanings.filter { hasCyrillicChars(it) }
                val latinItems = distinctMeanings.filter { !hasCyrillicChars(it) && it.any { c -> c in 'a'..'z' || c in 'A'..'Z' } }

                val dbRuText = when {
                    joinedMeanings.isBlank() -> {
                        val rawCandidates = mutableListOf<String>()
                        val baseMl = translateWithMlKit(context, clean, lang, enabled = useGoogleMlKit)
                        if (!baseMl.isNullOrBlank() && !baseMl.equals(clean, ignoreCase = true)) {
                            rawCandidates.add(baseMl.trim().lowercase())
                        }
                        if (lang == WordLang.EN && baseFormWord != key) {
                            val lemmaMl = translateWithMlKit(context, "to $baseFormWord", WordLang.EN, enabled = useGoogleMlKit)
                            if (!lemmaMl.isNullOrBlank()) {
                                rawCandidates.add(lemmaMl.trim().lowercase())
                            }
                        }
                        if (lang == WordLang.EN && dbCleanGlosses.isNotEmpty() && autoTranslateToRu && useGoogleMlKit) {
                            val glossItems = dbCleanGlosses
                                .map { it.substringBefore('"').replace(Regex("\\([^)]*\\)"), "").trim() }
                                .filter { it.length in 4..65 }
                                .distinct()
                                .take(7)

                            if (glossItems.isNotEmpty()) {
                                val batch = glossItems.joinToString(" | ")
                                val translatedGlosses = translateWithMlKit(context, batch, WordLang.EN, enabled = true)
                                if (!translatedGlosses.isNullOrBlank()) {
                                    translatedGlosses.split(Regex("[|\\n;]+")).forEach { line ->
                                        val cleanLine = line.trim()
                                            .removePrefix("чтобы ")
                                            .trimEnd('.', ';', ',')
                                            .lowercase()
                                        if (cleanLine.length in 2..32 && cleanLine.split(' ').size <= 3) {
                                            rawCandidates.add(cleanLine)
                                        }
                                    }
                                }
                            }
                        }
                        val filtered = extractDistinctMeanings(rawCandidates.joinToString("; "), maxItems = 5)
                        if (filtered.isEmpty()) "" else filtered.joinToString(", ")
                    }
                    // В списке есть и русские, и непереведённые английские куски
                    russianItems.isNotEmpty() && latinItems.isNotEmpty() -> {
                        val translatedLatin = if (autoTranslateToRu && useGoogleMlKit) {
                            val batch = latinItems.take(4).map { it.take(60) }.joinToString(" | ")
                            val tr = translateWithMlKit(context, batch, WordLang.EN, enabled = true)
                            if (!tr.isNullOrBlank() && !tr.equals(batch, ignoreCase = true)) {
                                tr.split(Regex("[|\\n;]+"))
                                    .map { it.trim().trimEnd('.', ',', ';').lowercase() }
                                    .filter { it.length >= 2 && hasCyrillicChars(it) }
                            } else emptyList()
                        } else emptyList()

                        extractDistinctMeanings((russianItems + translatedLatin).joinToString("; "), maxItems = 5)
                            .joinToString(", ")
                    }
                    // Все значения на английском (например, CC-CEDICT)
                    russianItems.isEmpty() && latinItems.isNotEmpty() && autoTranslateToRu -> {
                        if (useGoogleMlKit) {
                            val itemsToTranslate = latinItems.take(5).map { it.take(60) }
                            val batchToTranslate = itemsToTranslate.joinToString(" | ")
                            val tr = translateWithMlKit(context, batchToTranslate, WordLang.EN, enabled = true)
                            if (!tr.isNullOrBlank() && !tr.equals(batchToTranslate, ignoreCase = true)) {
                                val rawParts = tr
                                    .split(Regex("[|\\n;]+"))
                                    .map { it.trim().trimEnd('.', ',', ';').lowercase() }
                                    .filter { it.length >= 2 }

                                val translatedList = extractDistinctMeanings(rawParts.joinToString("; "), maxItems = 5)
                                if (translatedList.isNotEmpty()) translatedList.joinToString(", ")
                                else if (funcMatch != null) "" else "[EN] $joinedMeanings"
                            } else {
                                if (funcMatch != null) "" else "[EN] $joinedMeanings"
                            }
                        } else {
                            val localRuBridged = latinItems.mapNotNull { enMeaning ->
                                val cleanEn = enMeaning.lowercase().removePrefix("to ").trim()
                                val enRec = db.findWord(cleanEn, WordLang.EN)
                                val ruFromDb = enRec?.ruTrans?.takeIf { hasCyrillicChars(it) }
                                ruFromDb ?: builtInWords[cleanEn]?.ruTrans ?: functionWords[cleanEn]?.ruTrans
                            }
                            val bridgedList = extractDistinctMeanings(localRuBridged.joinToString("; "), maxItems = 5)
                            if (bridgedList.isNotEmpty()) bridgedList.joinToString(", ")
                            else if (funcMatch != null) "" else "[EN] $joinedMeanings"
                        }
                    }
                    russianItems.isEmpty() && latinItems.isNotEmpty() && !autoTranslateToRu -> {
                        if (funcMatch != null) "" else "[EN] $joinedMeanings"
                    }
                    else -> russianItems.joinToString(", ")
                }


                // Объединяем перевод служебного слова и перевод из SQLite без повторов
                val finalRuText = when {
                    funcMatch != null && dbRuText.isNotBlank() && !dbRuText.startsWith("[EN]") -> {
                        extractDistinctMeanings("${funcMatch.second.ruTrans}; $dbRuText", maxItems = 6)
                            .joinToString(", ")
                    }
                    funcMatch != null -> funcMatch.second.ruTrans
                    dbRuText.isNotBlank() -> dbRuText
                    else -> notFoundMessage
                }

                val nativeDefText = when {
                    combinedNativeDef.isNotBlank() -> combinedNativeDef
                    builtInWords[baseFormWord]?.nativeDef != null -> builtInWords[baseFormWord]!!.nativeDef
                    lang == WordLang.ZH -> "Китайский толковый словарь (ZH-ZH) не загружен."
                    else -> "Толковое определение отсутствует в записи словаря."
                }

                return@withContext WordLookupResult(
                    word = clean,
                    baseForm = baseFormWord,
                    lang = lang,
                    transcription = surfaceIpa,
                    baseTranscription = baseIpa,
                    pinyinSyllables = syllables,
                    nativeDefinition = nativeDefText,
                    russianTranslation = finalRuText,
                    detectedPhrase = foundIdiom,
                    sourceLabel = if (funcMatch != null) "Служебный + словарь SQLite" else "Локальный словарь SQLite"
                )
            }
        }

        // 3. Если в SQLite пусто, но слово есть в служебном или встроенном мини-словаре
        val localPair = funcMatch ?: run {
            builtInWords[key]?.let { key to it } ?: if (lang == WordLang.EN) {
                lemmatizeEnglish(key).firstNotNullOfOrNull { cand -> builtInWords[cand]?.let { cand to it } }
            } else null
        }
        if (localPair != null) {
            val (matchedLemma, localEntry) = localPair
            val baseIpa = localEntry.transcription
            val surfaceIpa = if (lang == WordLang.EN) {
                if (matchedLemma == key) baseIpa else getInflectedTranscription(clean, matchedLemma, baseIpa)
            } else baseIpa
            return@withContext WordLookupResult(
                word = clean,
                baseForm = matchedLemma,
                lang = lang,
                transcription = surfaceIpa,
                baseTranscription = baseIpa,
                pinyinSyllables = localEntry.rawPinyinTones.map { PinyinSyllable(it.first, it.second) },
                nativeDefinition = localEntry.nativeDef,
                russianTranslation = localEntry.ruTrans,
                detectedPhrase = foundIdiom,
                sourceLabel = if (funcMatch != null) "Базовый словарь (служебные)" else "Встроенный мини-словарь"
            )
        }
// 3. Резервный перевод через офлайн ML Kit (если ни в одном словаре нет)
        val mlFallback = translateWithMlKit(context, clean, lang, enabled = useGoogleMlKit)
        val guessedLemma =
            if (lang == WordLang.EN) lemmatizeEnglish(key).lastOrNull() ?: key else clean
        val baseIpa = if (lang == WordLang.EN) generateApproxIpa(guessedLemma) else ""
        val surfaceIpa =
            if (lang == WordLang.EN) getInflectedTranscription(clean, guessedLemma, baseIpa) else ""
        val hasValidMl = !mlFallback.isNullOrBlank() && !mlFallback.equals(clean, ignoreCase = true)
        val finalRuText = if (hasValidMl) mlFallback else notFoundMessage
        val nativeDefinition = when (lang) {
            WordLang.EN -> "Толковое определение отсутствует в базе словаря."
            WordLang.ZH -> "基础词库暂无该词的汉语释义。"
            WordLang.DE, WordLang.JA -> "Толковое определение отсутствует в базе словаря."
            WordLang.RU, WordLang.UNKNOWN -> ""
        }
        return@withContext WordLookupResult(
            word = clean,
            baseForm = guessedLemma,
            lang = lang,
            transcription = surfaceIpa,
            baseTranscription = baseIpa,
            pinyinSyllables = emptyList(),
            nativeDefinition = nativeDefinition,
            russianTranslation = finalRuText,
            detectedPhrase = foundIdiom,
            sourceLabel = when {
                hasValidMl -> "Офлайн переводчик (ML Kit)"
                !useGoogleMlKit -> "ML Kit отключён (нет в словаре)"
                else -> "Не найдено в базах"
            }
        )
    }

    // Выделенные фразы и предложения:
// 1) Если стоит галка "Онлайн-перевод фраз (интернет)" -> идём в интернет
// 2) Иначе если загружена ИИ-модель -> переводим через неё
// 3) Иначе своими силами (словарь идиом -> ML Kit)
    suspend fun translatePhrase(
        context: Context,
        rawPhrase: String,
        useOnline: Boolean = false,
        surroundingSentence: String = "",
        isLiteraryStyle: Boolean = true,
        isAlternative: Boolean = false,
        idleTimeoutMinutes: Int = 3,
        useGoogleMlKit: Boolean = true,
        targetLang: TargetLang = TargetLang.RU
    ): PhraseLookupResult = withContext(Dispatchers.IO) {
        val trimmed = rawPhrase.trim()
        if (!hasForeignText(trimmed)) {
            return@withContext PhraseLookupResult(trimmed, trimmed, "Текст уже на русском")
        }

        val lang = detectLanguage(trimmed)
        val hasCyrillic = trimmed.any { it in 'а'..'я' || it in 'А'..'Я' || it == 'ё' || it == 'Ё' }
        // Если текст смешанный (например, французская вставка в русском предложении) — используем автоопределение
        val useAutoDetect = hasCyrillic || lang == WordLang.UNKNOWN

        val hasNetwork = useOnline && isNetworkAvailable(context)

        // 1. Если включена галка про интернет и сеть реально доступна
        if (hasNetwork && !isAlternative) {
            val onlineResult = withTimeoutOrNull(8000L) {
                translateOnlineApi(trimmed, if (useAutoDetect) WordLang.UNKNOWN else lang, targetLang)
            }
            if (!onlineResult.isNullOrBlank()) {
                return@withContext PhraseLookupResult(trimmed, onlineResult, "Онлайн-переводчик")
            }
        }

        // 2. Если онлайн выключен или нет сети, но есть офлайн ИИ-модель
        val wordCount = if (lang == WordLang.ZH) trimmed.length else trimmed.split(Regex("\\s+")).size
        if ((!hasNetwork || isAlternative) && (wordCount >= 2 || isAlternative) && OfflineAiTranslator.isModelDownloaded(context)) {
            val aiResult = OfflineAiTranslator.translateLiteraryPhrase(
                context = context,
                phrase = trimmed,
                lang = lang,
                surroundingSentence = surroundingSentence,
                isLiterary = isLiteraryStyle,
                isAlternative = isAlternative,
                idleTimeoutMinutes = idleTimeoutMinutes
            )
            if (!aiResult.isNullOrBlank()) {
                val styleTag = when {
                    isAlternative -> "Вариант 2"
                    isLiteraryStyle -> "Худ."
                    else -> "Точн."
                }
                val offlineNote = if (useOnline && !hasNetwork) " • нет сети" else ""
                return@withContext PhraseLookupResult(trimmed, aiResult, "Офлайн ИИ-модель ($styleTag$offlineNote)")
            }
        }

        // 3. Своими силами: словарь идиом -> офлайн ML Kit
        val normalized = if (lang == WordLang.EN) {
            trimmed.lowercase().trimEnd('.', ',', '!', '?', ';', ':')
        } else {
            trimmed.replace(" ", "")
        }
        val idiomMatch = builtInIdioms[normalized]
        if (idiomMatch != null) {
            return@withContext PhraseLookupResult(trimmed, idiomMatch, "Словарь идиом")
        }

        val mlLang = if (lang in setOf(WordLang.EN, WordLang.ZH, WordLang.DE, WordLang.JA)) lang else WordLang.EN
        val mlTranslation = translateWithMlKit(context, trimmed, mlLang, enabled = useGoogleMlKit)
        return@withContext PhraseLookupResult(
            phrase = trimmed,
            russianTranslation = mlTranslation ?: "Не удалось перевести",
            sourceLabel = if (useOnline && !hasNetwork) "Офлайн-перевод (ML Kit • нет сети)" else "Офлайн-перевод (ML Kit)"
        )
    }
    suspend fun analyzePhraseDetails(
        context: Context,
        phrase: String,
        lang: WordLang,
        idleTimeoutMinutes: Int = 5
    ): String = withContext(Dispatchers.IO) {
        val clean = phrase.trim()
        if (clean.isBlank()) return@withContext "Нечего разбирать."

        // 1. Если скачана офлайн ИИ-модель — делаем живой лингвистический разбор
        if (OfflineAiTranslator.isModelDownloaded(context)) {
            val aiAnalysis = OfflineAiTranslator.analyzeSentenceGrammar(
                context = context,
                sentence = clean,
                lang = lang,
                idleTimeoutMinutes = idleTimeoutMinutes
            )
            if (!aiAnalysis.isNullOrBlank()) {
                return@withContext aiAnalysis
            }
        }

        // 2. Офлайн-разбор через основной движок lookupWord
        val notes = mutableListOf<String>()

        if (lang == WordLang.EN) {
            val tokens = Regex("[a-zA-Z’']+").findAll(clean).map { it.value }.toList()
            val vocabNotes = mutableListOf<String>()
            val seen = mutableSetOf<String>()

            for (tok in tokens) {
                val lowTok = tok.lowercase().replace("’", "'")
                if (lowTok.length < 3 || !seen.add(lowTok)) continue
                if (vocabNotes.size >= 6) break

                val res = lookupWord(
                    context = context,
                    rawWord = tok,
                    surroundingContext = clean,
                    autoTranslateToRu = true,
                    useOnline = false,
                    useGoogleMlKit = false
                )
                val tr = res.russianTranslation
                    .removePrefix("[EN] ")
                    .split(',', ';')
                    .firstOrNull()
                    ?.trim()
                    .orEmpty()

                if (tr.isNotBlank() && !tr.equals("Перевод не найден", ignoreCase = true)) {
                    val baseTag = if (res.word.isNotBlank() && !res.word.equals(lowTok, ignoreCase = true)) {
                        " (${res.word})"
                    } else ""
                    vocabNotes.add("«$tok»$baseTag — $tr")
                }
            }

            if (vocabNotes.isNotEmpty()) {
                notes.add("• Ключевые слова в предложении:\n  " + vocabNotes.joinToString("\n  "))
            }
        } else if (lang == WordLang.ZH) {
            val zhChars = clean.filter { c ->
                val code = c.code
                code in 0x4E00..0x9FFF || code in 0x3400..0x4DBF
            }
            val zhNotes = mutableListOf<String>()
            val seen = mutableSetOf<Char>()

            for (ch in zhChars) {
                if (!seen.add(ch)) continue
                if (zhNotes.size >= 6) break

                val res = lookupWord(
                    context = context,
                    rawWord = ch.toString(),
                    surroundingContext = clean,
                    autoTranslateToRu = true,
                    useOnline = false,
                    useGoogleMlKit = false
                )
                val tr = res.russianTranslation
                    .removePrefix("[EN] ")
                    .split(',', ';')
                    .firstOrNull()
                    ?.trim()
                    .orEmpty()

                if (tr.isNotBlank() && !tr.equals("Перевод не найден", ignoreCase = true)) {
                    val py = if (res.transcription.isNotBlank()) " [${res.transcription}]" else ""
                    zhNotes.add("$ch$py — $tr")
                }
            }

            if (zhNotes.isNotEmpty()) {
                notes.add("• Разбор иероглифов:\n  " + zhNotes.joinToString("\n  "))
            }
        }

        if (notes.isEmpty()) {
            "Для подробного разбора грамматики и идиом скачайте офлайн ИИ-модель в Настройках."
        } else {
            notes.joinToString("\n")
        }
    }
    private fun findIdiomInContext(wordKey: String, context: String): PhraseLookupResult? {
        if (context.isBlank() || wordKey.isBlank()) return null
        val lowerContext = context.lowercase()
        val lemmas = if (detectLanguage(wordKey) == WordLang.EN) lemmatizeEnglish(wordKey) else listOf(wordKey)
        for ((idiom, translation) in builtInIdioms) {
            if (lemmas.any { idiom.contains(it) } && lowerContext.contains(idiom)) {
                return PhraseLookupResult(
                    phrase = idiom,
                    russianTranslation = translation,
                    sourceLabel = "Словарь идиом"
                )
            }
        }
        return null
    }
    private val mlTranslators = mutableMapOf<String, Translator>()
    private val readyMlLangs = mutableSetOf<String>()

    private suspend fun translateWithMlKit(context: Context, text: String, lang: WordLang, enabled: Boolean = true): String? {
        if (!enabled || text.isBlank()) return null
        val sourceLangCode = when (lang) {
            WordLang.EN -> TranslateLanguage.ENGLISH
            WordLang.ZH -> TranslateLanguage.CHINESE
            WordLang.DE -> TranslateLanguage.GERMAN
            WordLang.JA -> TranslateLanguage.JAPANESE
            WordLang.RU, WordLang.UNKNOWN -> return null
        }

        val translator = mlTranslators.getOrPut(sourceLangCode) {
            Translation.getClient(
                TranslatorOptions.Builder()
                    .setSourceLanguage(sourceLangCode)
                    .setTargetLanguage(TranslateLanguage.RUSSIAN)
                    .build()
            )
        }

        if (sourceLangCode !in readyMlLangs) {
            val strings = com.example.paperreader.getCurrentAppStrings(context)
            var toastShown = false
            val hintHandler = android.os.Handler(android.os.Looper.getMainLooper())
            val showToastTask = Runnable {
                toastShown = true
                android.widget.Toast.makeText(context, strings.mlKitDownloadToast, android.widget.Toast.LENGTH_LONG).show()
            }
            // Показываем подсказку только если пакет реально качается из сети (> 1.2 сек), а не уже лежит на диске
            hintHandler.postDelayed(showToastTask, 1200L)

            val downloaded = try {
                withTimeoutOrNull(15000L) {
                    suspendCancellableCoroutine { cont ->
                        translator.downloadModelIfNeeded(DownloadConditions.Builder().build())
                            .addOnSuccessListener { if (cont.isActive) cont.resume(true) }
                            .addOnFailureListener { if (cont.isActive) cont.resume(false) }
                    }
                } ?: false
            } finally {
                hintHandler.removeCallbacks(showToastTask)
            }
            if (!downloaded) return null
            readyMlLangs.add(sourceLangCode)
        }

        return withTimeoutOrNull(2500L) {
            suspendCancellableCoroutine { cont ->
                translator.translate(text)
                    .addOnSuccessListener { translatedText ->
                        if (cont.isActive) cont.resume(translatedText)
                    }
                    .addOnFailureListener {
                        if (cont.isActive) cont.resume(null)
                    }
            }
        }
    }

    private fun splitTextIntoChunks(text: String, maxChunkLen: Int = 350): List<String> {
        if (text.length <= maxChunkLen) return listOf(text)
        val chunks = mutableListOf<String>()
        val sentences = text.split(Regex("(?<=[.!?。！？\\n])\\s*"))
        val current = StringBuilder()
        for (sentence in sentences) {
            if (sentence.isBlank()) continue
            if (current.length + sentence.length + 1 <= maxChunkLen) {
                if (current.isNotEmpty()) current.append(' ')
                current.append(sentence)
            } else {
                if (current.isNotEmpty()) {
                    chunks.add(current.toString().trim())
                    current.clear()
                }
                if (sentence.length <= maxChunkLen) {
                    current.append(sentence)
                } else {
                    var idx = 0
                    while (idx < sentence.length) {
                        val end = (idx + maxChunkLen).coerceAtMost(sentence.length)
                        chunks.add(sentence.substring(idx, end).trim())
                        idx = end
                    }
                }
            }
        }
        if (current.isNotEmpty()) chunks.add(current.toString().trim())
        return chunks
    }
    private suspend fun translateOnlineApi(
        text: String,
        lang: WordLang,
        targetLang: TargetLang = TargetLang.RU
    ): String? = withContext(Dispatchers.IO) {
        val sl = when (lang) {
            WordLang.ZH -> "zh-CN"
            WordLang.EN -> "en"
            WordLang.DE -> "de"
            WordLang.JA -> "ja"
            else -> "auto"
        }
        val tl = targetLang.code
        val chunks = splitTextIntoChunks(text.trim(), maxChunkLen = 350)
        val translatedChunks = mutableListOf<String>()
        for (chunk in chunks) {
            val partResult = translateChunkGoogleFree(chunk, sl, tl)
                ?: (if (sl != "auto") translateChunkMyMemory(chunk, sl, tl) else null)
            if (partResult.isNullOrBlank()) return@withContext null
            translatedChunks.add(partResult)
        }
        translatedChunks.joinToString(" ").trim().takeIf { it.isNotBlank() }
    }

    private fun translateChunkGoogleFree(query: String, sl: String, tl: String = "ru"): String? {
        var conn: HttpURLConnection? = null
        return try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val host = "translate" + ".googleapis.com"
            val urlStr = "https://$host/translate_a/single?client=gtx&sl=$sl&tl=$tl&dt=t&q=$encoded"
            conn = URL(urlStr).openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.connectTimeout = AppConfig.ONLINE_TRANSLATE_TIMEOUT_MS
            conn.readTimeout = AppConfig.ONLINE_TRANSLATE_TIMEOUT_MS
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Android)")
            if (conn.responseCode == 200) {
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val rootArray = JSONArray(body)
                val sentencesArray = rootArray.optJSONArray(0) ?: return null
                val sb = StringBuilder()
                for (i in 0 until sentencesArray.length()) {
                    val piece = sentencesArray.optJSONArray(i)?.optString(0)
                    if (!piece.isNullOrEmpty() && piece != "null") {
                        sb.append(piece)
                    }
                }
                sb.toString().trim().takeIf { it.isNotBlank() }
            } else null
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun translateChunkMyMemory(query: String, sl: String, tl: String = "ru"): String? {
        var conn: HttpURLConnection? = null
        return try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val host = "api.mymemory.translated.net"
            val urlStr = "https://$host/get?q=$encoded&langpair=$sl|$tl"
            conn = URL(urlStr).openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.connectTimeout = AppConfig.ONLINE_TRANSLATE_TIMEOUT_MS
            conn.readTimeout = AppConfig.ONLINE_TRANSLATE_TIMEOUT_MS
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Android)")
            if (conn.responseCode == 200) {
                val response = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val json = JSONObject(response)
                if (json.optInt("responseStatus", 200) != 200) return null
                val translated = json.optJSONObject("responseData")?.optString("translatedText")?.trim()
                if (!translated.isNullOrBlank() &&
                    !translated.equals("null", ignoreCase = true) &&
                    !translated.contains("MYMEMORY WARNING", ignoreCase = true)
                ) {
                    translated
                } else null
            } else null
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun extractDistinctMeanings(rawText: String, maxItems: Int = 5): List<String> {
        if (rawText.isBlank()) return emptyList()
        val parts = rawText
            .replace(Regex("\\b\\d+[.)]\\s*"), ";")
            .split(Regex("[;,/|\\n]+"))
            .map { it.trim().removePrefix("to ").trim() }
            .filter { it.isNotEmpty() }

        val distinct = mutableListOf<String>()
        val seenNormalized = mutableSetOf<String>()

        for (part in parts) {
            val norm = part.lowercase().replace(Regex("\\([^)]*\\)"), "").trim()
            if (norm.isNotEmpty() && norm !in seenNormalized) {
                seenNormalized.add(norm)
                distinct.add(part)
                if (distinct.size >= maxItems) break
            }
        }
        return if (distinct.isNotEmpty()) distinct else listOf(rawText.trim())
    }
}