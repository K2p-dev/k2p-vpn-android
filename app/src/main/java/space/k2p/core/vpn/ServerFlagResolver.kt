package space.k2p.core.vpn

import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.Locale

object ServerFlagResolver {

    const val DEFAULT_FLAG = "🌐"
    private const val REGIONAL_INDICATOR_START = 0x1F1E6
    private const val REGIONAL_INDICATOR_END = 0x1F1FF
    private const val GLOBE_CODE_POINT = 0x1F310

    data class ParsedNodeRemark(
        val displayName: String,
        val flagEmoji: String,
        val countryName: String,
        val isLte: Boolean
    )

    private val VALID_ISO_ALPHA2_CODES: Set<String> by lazy {
        Locale.getISOCountries().map { it.uppercase(Locale.ROOT) }.toSet() + "EU"
    }

    private val LEADING_ISO_PREFIX_REGEX = Regex(
        pattern = """^(?:[\[(]\s*)?([A-Za-z]{2})(?:\s*[])])?(?:$|\s+|[-–—:|._/]+\s*)(.*)$""",
        option = RegexOption.DOT_MATCHES_ALL
    )

    private val LTE_WORD_REGEX = Regex("""\bLTE\b""", RegexOption.IGNORE_CASE)
    private val LTE_STRIP_REGEX = Regex("""[-–—]?\s*\bLTE\b""", RegexOption.IGNORE_CASE)

    private class CompiledKeywordRule(
        val isoCode: String,
        exactWords: List<String> = emptyList(),
        stems: List<String> = emptyList()
    ) {
        val exactPatterns: List<Regex> = exactWords.map { word ->
            Regex("""(^|[^\p{L}])${Regex.escape(word)}($|[^\p{L}])""", RegexOption.IGNORE_CASE)
        }
        val stemPatterns: List<Regex> = stems.map { stem ->
            Regex("""(^|[^\p{L}])${Regex.escape(stem)}""", RegexOption.IGNORE_CASE)
        }

        fun matches(text: String): Boolean {
            return exactPatterns.any { it.containsMatchIn(text) } ||
                stemPatterns.any { it.containsMatchIn(text) }
        }
    }

    private val KEYWORD_RULES = listOf(
        CompiledKeywordRule("LV", exactWords = listOf("riga", "рига"), stems = listOf("латв", "latvia")),
        CompiledKeywordRule("FI", exactWords = listOf("fin", "фин"), stems = listOf("финлянд", "финск", "finland", "хельсинк", "helsinki")),
        CompiledKeywordRule("NL", stems = listOf("нидерланд", "голланд", "netherlands", "holland", "амстердам", "amsterdam")),
        CompiledKeywordRule("US", exactWords = listOf("usa", "сша"), stems = listOf("америк", "united states", "america", "new york", "нью-йорк", "los angeles", "chicago", "miami", "dallas", "seattle", "ashburn")),
        CompiledKeywordRule("RU", stems = listOf("росси", "russia", "москв", "moscow", "спб", "петербург", "saint petersburg", "новосибирск", "екатеринбург")),
        CompiledKeywordRule("DE", stems = listOf("герман", "немец", "germany", "франкфурт", "frankfurt", "берлин", "berlin", "мюнхен", "munich")),
        CompiledKeywordRule("EE", stems = listOf("эстон", "estonia", "таллин", "tallinn")),
        CompiledKeywordRule("LT", stems = listOf("литв", "lithuania", "вильнюс", "vilnius")),
        CompiledKeywordRule("PL", stems = listOf("польш", "польск", "poland", "варшав", "warsaw", "гданьск", "gdansk", "krakow", "краков")),
        CompiledKeywordRule("TR", stems = listOf("турц", "турец", "turkey", "turkiye", "türkiye", "стамбул", "istanbul", "анкар", "ankara")),
        CompiledKeywordRule("KZ", stems = listOf("казах", "kazakhstan", "алматы", "almaty", "астан", "astana")),
        CompiledKeywordRule("GB", exactWords = listOf("uk"), stems = listOf("великобритан", "британ", "англи", "united kingdom", "great britain", "britain", "england", "лондон", "london")),
        CompiledKeywordRule("SE", stems = listOf("швец", "швед", "sweden", "стокгольм", "stockholm")),
        CompiledKeywordRule("NO", exactWords = listOf("oslo", "осло"), stems = listOf("норвег", "norway")),
        CompiledKeywordRule("DK", stems = listOf("дани", "датск", "denmark", "копенгаген", "copenhagen")),
        CompiledKeywordRule("FR", exactWords = listOf("lyon", "лион"), stems = listOf("франц", "france", "париж", "paris", "марсел", "marseille")),
        CompiledKeywordRule("ES", stems = listOf("испан", "spain", "мадрид", "madrid", "барселон", "barcelona")),
        CompiledKeywordRule("IT", exactWords = listOf("rome", "рим"), stems = listOf("итал", "italy", "милан", "milan")),
        CompiledKeywordRule("CH", exactWords = listOf("bern", "берн"), stems = listOf("швейцар", "switzerland", "цюрих", "zurich", "женев", "geneva")),
        CompiledKeywordRule("AT", exactWords = listOf("вена"), stems = listOf("австри", "austria", "vienna")),
        CompiledKeywordRule("CZ", stems = listOf("чехи", "чешск", "czech", "прага", "prague")),
        CompiledKeywordRule("BE", stems = listOf("бельги", "belgium", "брюссел", "brussels")),
        CompiledKeywordRule("IE", stems = listOf("ирланд", "ireland", "дублин", "dublin")),
        CompiledKeywordRule("PT", stems = listOf("португал", "portugal", "лиссабон", "lisbon")),
        CompiledKeywordRule("RO", stems = listOf("румын", "romania", "бухарест", "bucharest")),
        CompiledKeywordRule("BG", stems = listOf("болгар", "bulgaria", "софия", "sofia")),
        CompiledKeywordRule("HU", stems = listOf("венгр", "hungary", "будапешт", "budapest")),
        CompiledKeywordRule("GR", stems = listOf("грец", "греч", "greece", "афин", "athens")),
        CompiledKeywordRule("MD", stems = listOf("молдов", "молдав", "moldova", "кишин", "chisinau")),
        CompiledKeywordRule("UA", exactWords = listOf("kiev", "kyiv", "киев"), stems = listOf("украин", "ukraine")),
        CompiledKeywordRule("BY", exactWords = listOf("минск", "minsk"), stems = listOf("беларус", "белорус", "belarus")),
        CompiledKeywordRule("GE", stems = listOf("грузи", "georgia", "тбилис", "tbilisi")),
        CompiledKeywordRule("AM", stems = listOf("армен", "armenia", "ереван", "yerevan")),
        CompiledKeywordRule("AZ", exactWords = listOf("baku", "баку"), stems = listOf("азербайдж", "azerbaijan")),
        CompiledKeywordRule("UZ", stems = listOf("узбек", "uzbekistan", "ташкент", "tashkent")),
        CompiledKeywordRule("AE", exactWords = listOf("uae", "оаэ"), stems = listOf("эмират", "дубай", "dubai", "emirates")),
        CompiledKeywordRule("IL", stems = listOf("израил", "israel", "тель-авив", "tel aviv")),
        CompiledKeywordRule("CA", stems = listOf("канад", "canada", "торонт", "toronto", "монреал", "montreal", "ванкувер", "vancouver")),
        CompiledKeywordRule("BR", stems = listOf("бразил", "brazil", "сан-паул", "sao paulo")),
        CompiledKeywordRule("JP", stems = listOf("япон", "japan", "токио", "tokyo", "осака", "osaka")),
        CompiledKeywordRule("KR", stems = listOf("коре", "korea", "сеул", "seoul")),
        CompiledKeywordRule("SG", stems = listOf("сингапур", "singapore")),
        CompiledKeywordRule("HK", stems = listOf("гонконг", "hong kong", "hongkong")),
        CompiledKeywordRule("TW", stems = listOf("тайван", "taiwan", "тайбэ", "taipei")),
        CompiledKeywordRule("IN", exactWords = listOf("дели", "delhi"), stems = listOf("инди", "india", "мумба", "mumbai")),
        CompiledKeywordRule("VN", stems = listOf("вьетнам", "vietnam", "ханой", "hanoi", "хошимин", "ho chi minh")),
        CompiledKeywordRule("TH", stems = listOf("таиланд", "thailand", "бангкок", "bangkok")),
        CompiledKeywordRule("ID", stems = listOf("индонез", "indonesia", "джакарт", "jakarta")),
        CompiledKeywordRule("AU", stems = listOf("австрал", "australia", "сидне", "sydney", "мельбурн", "melbourne")),
        CompiledKeywordRule("RS", stems = listOf("серб", "serbia", "белград", "belgrade")),
        CompiledKeywordRule("CY", stems = listOf("кипр", "cyprus", "лимасол", "limassol", "никоси", "nicosia")),
        CompiledKeywordRule("IS", stems = listOf("исланд", "iceland", "рейкьявик", "reykjavik")),
        CompiledKeywordRule("LU", stems = listOf("люксембург", "luxembourg")),
        CompiledKeywordRule("SK", stems = listOf("словак", "slovakia", "братислав", "bratislava")),
        CompiledKeywordRule("SI", stems = listOf("словен", "slovenia", "люблян", "ljubljana")),
        CompiledKeywordRule("HR", stems = listOf("хорват", "croatia", "загреб", "zagreb")),
        CompiledKeywordRule("ME", stems = listOf("черногор", "montenegro", "подгориц", "podgorica")),
        CompiledKeywordRule("AL", stems = listOf("албан", "albania", "тиран", "tirana")),
        CompiledKeywordRule("MX", stems = listOf("мексик", "mexico")),
        CompiledKeywordRule("AR", stems = listOf("аргентин", "argentina", "буэнос", "buenos aires")),
        CompiledKeywordRule("ZA", exactWords = listOf("юар"), stems = listOf("south africa", "йоханнесбург", "johannesburg", "кейптаун", "cape town")),
        CompiledKeywordRule("EG", stems = listOf("егип", "egypt", "каир", "cairo")),
        CompiledKeywordRule("EU", exactWords = listOf("eu", "ес"), stems = listOf("европ", "europe"))
    )

    private val COUNTRY_NAMES_RU = mapOf(
        "LV" to "Латвия",
        "FI" to "Финляндия",
        "NL" to "Нидерланды",
        "US" to "США",
        "RU" to "Россия",
        "DE" to "Германия",
        "EE" to "Эстония",
        "LT" to "Литва",
        "PL" to "Польша",
        "TR" to "Турция",
        "KZ" to "Казахстан",
        "GB" to "Великобритания",
        "SE" to "Швеция",
        "NO" to "Норвегия",
        "DK" to "Дания",
        "FR" to "Франция",
        "ES" to "Испания",
        "IT" to "Италия",
        "CH" to "Швейцария",
        "AT" to "Австрия",
        "CZ" to "Чехия",
        "BE" to "Бельгия",
        "IE" to "Ирландия",
        "PT" to "Португалия",
        "RO" to "Румыния",
        "BG" to "Болгария",
        "HU" to "Венгрия",
        "GR" to "Греция",
        "MD" to "Молдова",
        "UA" to "Украина",
        "BY" to "Беларусь",
        "GE" to "Грузия",
        "AM" to "Армения",
        "AZ" to "Азербайджан",
        "UZ" to "Узбекистан",
        "AE" to "ОАЭ",
        "IL" to "Израиль",
        "CA" to "Канада",
        "BR" to "Бразилия",
        "JP" to "Япония",
        "KR" to "Южная Корея",
        "SG" to "Сингапур",
        "HK" to "Гонконг",
        "TW" to "Тайвань",
        "IN" to "Индия",
        "VN" to "Вьетнам",
        "TH" to "Таиланд",
        "ID" to "Индонезия",
        "AU" to "Австралия",
        "RS" to "Сербия",
        "CY" to "Кипр",
        "IS" to "Исландия",
        "LU" to "Люксембург",
        "SK" to "Словакия",
        "SI" to "Словения",
        "HR" to "Хорватия",
        "ME" to "Черногория",
        "AL" to "Албания",
        "MX" to "Мексика",
        "AR" to "Аргентина",
        "ZA" to "ЮАР",
        "EG" to "Египет",
        "EU" to "Европа"
    )

    private val NON_COUNTRY_TLDS = setOf(
        "COM", "NET", "ORG", "INFO", "BIZ", "IO", "ME", "CO", "AI", "TV", "CC", "TO", "XYZ",
        "TOP", "SITE", "ONLINE", "SPACE", "CLUB", "PRO", "VIP", "APP", "DEV", "CLOUD", "VPN"
    )

    fun parseNodeRemark(rawRemark: String, host: String = ""): ParsedNodeRemark {
        var text = rawRemark.trim()

        // 1. Extract leading Regional Indicator flag emoji (two U+1F1E6..U+1F1FF code points) without breaking UTF-16 surrogates
        var leadingFlag: String? = null
        var resolvedIso: String? = null
        val extracted = extractLeadingRegionalFlag(text)
        if (extracted != null) {
            leadingFlag = extracted.flag
            resolvedIso = extracted.isoCode
            text = stripLeadingSeparators(extracted.remaining)
        } else if (text.isNotEmpty() && text.codePointAt(0) == GLOBE_CODE_POINT) {
            val afterGlobe = text.substring(Character.charCount(GLOBE_CODE_POINT))
            text = stripLeadingSeparators(afterGlobe)
        }

        // 2. Check leading 2-letter ISO 3166-1 alpha-2 code (case-insensitive, word/space/dash boundary) BEFORE trimming/stripping
        val isoPrefixMatch = extractLeadingIsoPrefix(text)
        if (isoPrefixMatch != null) {
            val prefixIso = isoPrefixMatch.isoCode
            val remaining = stripLeadingSeparators(isoPrefixMatch.remaining)
            if (leadingFlag == null) {
                resolvedIso = prefixIso
                leadingFlag = countryCodeToFlagEmoji(prefixIso)
                text = remaining
            } else if (prefixIso == resolvedIso && remaining.isNotBlank()) {
                // Avoid duplicating code when both flag and ISO prefix are present (e.g., "🇱🇻 lv Латвия")
                text = remaining
            }
        }

        // 3. Detect & strip LTE marker
        val isLte = LTE_WORD_REGEX.containsMatchIn(text)
        if (isLte) {
            text = text
                .replace(LTE_STRIP_REGEX, "")
                .trim()
                .trimEnd('-', '–', '—', ':', '|')
                .trim()
        }

        // 4. Fallback keyword search (and ccTLD fallback) if no leading flag/ISO prefix was resolved
        if (leadingFlag == null) {
            val fallbackIso = detectIsoByKeywords(rawRemark) ?: detectIsoByHostTld(host)
            if (fallbackIso != null) {
                resolvedIso = fallbackIso
                leadingFlag = countryCodeToFlagEmoji(fallbackIso)
            }
        }

        val finalFlag = leadingFlag ?: DEFAULT_FLAG
        val countryName = resolveCountryName(resolvedIso)
        val finalName = when {
            text.isNotBlank() -> text
            resolvedIso != null -> countryName
            rawRemark.trim().isNotBlank() -> rawRemark.trim()
            host.isNotBlank() -> host
            else -> "Сервер"
        }

        return ParsedNodeRemark(
            displayName = finalName,
            flagEmoji = finalFlag,
            countryName = countryName,
            isLte = isLte
        )
    }

    fun resolveFlag(remarkOrName: String, host: String = ""): String {
        return parseNodeRemark(remarkOrName, host).flagEmoji
    }

    fun resolveFlag(node: VpnServerNode?): String {
        if (node == null) return DEFAULT_FLAG
        val rawRemark = extractRemarkFromRawUri(node.rawUri)
        if (!rawRemark.isNullOrBlank()) {
            val resolvedFromUri = parseNodeRemark(rawRemark, node.host).flagEmoji
            if (resolvedFromUri != DEFAULT_FLAG) return resolvedFromUri
        }
        val resolvedFromName = parseNodeRemark(node.name, node.host).flagEmoji
        if (resolvedFromName != DEFAULT_FLAG) return resolvedFromName

        val existing = node.flagEmoji.trim()
        val existingFlag = extractLeadingRegionalFlag(existing)
        if (existingFlag != null) {
            return existingFlag.flag
        }
        return DEFAULT_FLAG
    }

    fun resolveDisplayName(node: VpnServerNode?): String {
        if (node == null) return "Выберите сервер"
        val rawRemark = extractRemarkFromRawUri(node.rawUri)
        if (!rawRemark.isNullOrBlank()) {
            return parseNodeRemark(rawRemark, node.host).displayName
        }
        return parseNodeRemark(node.name, node.host).displayName
    }

    fun formatDisplayTitle(node: VpnServerNode): String {
        val flag = resolveFlag(node)
        val cleanName = resolveDisplayName(node)
        return "$flag $cleanName".trim()
    }

    fun ensureFlagPrefix(serverName: String, host: String = ""): String {
        val trimmed = serverName.trim()
        if (trimmed.isBlank()) return ""
        val parsed = parseNodeRemark(trimmed, host)
        return "${parsed.flagEmoji} ${parsed.displayName}".trim()
    }

    fun countryCodeToFlagEmoji(rawCode: String): String {
        val normalized = normalizeIsoCode(rawCode) ?: return DEFAULT_FLAG
        val first = REGIONAL_INDICATOR_START + (normalized[0] - 'A')
        val second = REGIONAL_INDICATOR_START + (normalized[1] - 'A')
        return StringBuilder(4)
            .appendCodePoint(first)
            .appendCodePoint(second)
            .toString()
    }

    fun normalizeIsoCode(rawCode: String): String? {
        val upper = rawCode.trim().uppercase(Locale.ROOT)
        val mapped = if (upper == "UK") "GB" else upper
        if (mapped.length != 2) return null
        if (mapped[0] !in 'A'..'Z' || mapped[1] !in 'A'..'Z') return null
        return if (mapped in VALID_ISO_ALPHA2_CODES) mapped else null
    }

    private data class LeadingFlagMatch(
        val flag: String,
        val isoCode: String?,
        val remaining: String
    )

    private fun extractLeadingRegionalFlag(text: String): LeadingFlagMatch? {
        if (text.isEmpty()) return null
        val cp1 = text.codePointAt(0)
        if (cp1 !in REGIONAL_INDICATOR_START..REGIONAL_INDICATOR_END) return null
        val len1 = Character.charCount(cp1)
        if (len1 >= text.length) return null
        val cp2 = text.codePointAt(len1)
        if (cp2 !in REGIONAL_INDICATOR_START..REGIONAL_INDICATOR_END) return null
        val len2 = Character.charCount(cp2)

        val flag = StringBuilder(len1 + len2)
            .appendCodePoint(cp1)
            .appendCodePoint(cp2)
            .toString()
        val char1 = ('A' + (cp1 - REGIONAL_INDICATOR_START))
        val char2 = ('A' + (cp2 - REGIONAL_INDICATOR_START))
        val iso = normalizeIsoCode("$char1$char2")
        val remaining = text.substring(len1 + len2)
        return LeadingFlagMatch(flag = flag, isoCode = iso, remaining = remaining)
    }

    private data class LeadingIsoMatch(
        val isoCode: String,
        val remaining: String
    )

    private fun extractLeadingIsoPrefix(text: String): LeadingIsoMatch? {
        val trimmed = text.trimStart()
        val match = LEADING_ISO_PREFIX_REGEX.matchEntire(trimmed) ?: return null
        val rawCode = match.groupValues[1]
        val normalized = normalizeIsoCode(rawCode) ?: return null
        val remaining = match.groupValues[2]
        return LeadingIsoMatch(isoCode = normalized, remaining = remaining)
    }

    private fun stripLeadingSeparators(input: String): String {
        return input.trimStart { ch ->
            ch.isWhitespace() || ch == '-' || ch == '–' || ch == '—' || ch == ':' || ch == '|' || ch == '/' || ch == '.' || ch == '_'
        }.trim()
    }

    private fun detectIsoByKeywords(rawRemark: String): String? {
        val text = rawRemark.trim()
        if (text.isBlank()) return null
        return KEYWORD_RULES.firstOrNull { it.matches(text) }?.isoCode
    }

    private fun detectIsoByHostTld(host: String): String? {
        val cleanHost = host.trim().lowercase(Locale.ROOT)
        if (cleanHost.isBlank() || cleanHost.all { it.isDigit() || it == '.' || it == ':' }) {
            return null
        }
        val tld = cleanHost.substringAfterLast('.', "")
        if (tld.length != 2) return null
        val normalized = normalizeIsoCode(tld) ?: return null
        return if (normalized in NON_COUNTRY_TLDS) null else normalized
    }

    private fun resolveCountryName(isoCode: String?): String {
        if (isoCode == null) return "Сервер"
        COUNTRY_NAMES_RU[isoCode]?.let { return it }
        val localized = Locale("", isoCode).getDisplayCountry(Locale("ru")).trim()
        return localized.ifBlank { isoCode }
    }

    private fun extractRemarkFromRawUri(rawUri: String): String? {
        if (!rawUri.contains('#')) return null
        val rawFragment = rawUri.substringAfter('#').trim()
        if (rawFragment.isBlank()) return null
        val decoded = try {
            URLDecoder.decode(rawFragment.replace("+", "%2B"), StandardCharsets.UTF_8.name())
        } catch (_: Exception) {
            rawFragment
        }
        return decoded.trim().takeIf { it.isNotBlank() }
    }
}
