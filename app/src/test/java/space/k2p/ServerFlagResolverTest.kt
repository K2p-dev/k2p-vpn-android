package space.k2p

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import space.k2p.core.vpn.ServerFlagResolver
import space.k2p.core.vpn.VpnServerNode

class ServerFlagResolverTest {

    @Test
    fun parsesIsoAlpha2PrefixesCaseInsensitivelyAndCleansName() {
        val lv = ServerFlagResolver.parseNodeRemark("lv Латвия")
        assertEquals("🇱🇻", lv.flagEmoji)
        assertEquals("Латвия", lv.displayName)
        assertEquals("Латвия", lv.countryName)

        val nl = ServerFlagResolver.parseNodeRemark("NL - Нидерланды LTE")
        assertEquals("🇳🇱", nl.flagEmoji)
        assertEquals("Нидерланды", nl.displayName)
        assertTrue(nl.isLte)

        val ee = ServerFlagResolver.parseNodeRemark("[ee] Эстония")
        assertEquals("🇪🇪", ee.flagEmoji)
        assertEquals("Эстония", ee.displayName)

        val pl = ServerFlagResolver.parseNodeRemark("pl: Польша")
        assertEquals("🇵🇱", pl.flagEmoji)
        assertEquals("Польша", pl.displayName)

        val de = ServerFlagResolver.parseNodeRemark("De Германия")
        assertEquals("🇩🇪", de.flagEmoji)
        assertEquals("Германия", de.displayName)

        val uk = ServerFlagResolver.parseNodeRemark("uk Лондон")
        assertEquals("🇬🇧", uk.flagEmoji)
        assertEquals("Лондон", uk.displayName)

        val gb = ServerFlagResolver.parseNodeRemark("GB Лондон")
        assertEquals("🇬🇧", gb.flagEmoji)
        assertEquals("Лондон", gb.displayName)
    }

    @Test
    fun extractsExistingRegionalIndicatorFlagWithoutDuplicationOrSurrogateSplit() {
        val existing = ServerFlagResolver.parseNodeRemark("🇱🇻 Латвия - LTE")
        assertEquals("🇱🇻", existing.flagEmoji)
        assertEquals("Латвия", existing.displayName)
        assertTrue(existing.isLte)
        assertEquals(2, existing.flagEmoji.codePointCount(0, existing.flagEmoji.length))

        val bothFlagAndPrefix = ServerFlagResolver.parseNodeRemark("🇱🇻 lv Латвия")
        assertEquals("🇱🇻", bothFlagAndPrefix.flagEmoji)
        assertEquals("Латвия", bothFlagAndPrefix.displayName)

        val onlyFlag = ServerFlagResolver.parseNodeRemark("🇺🇸")
        assertEquals("🇺🇸", onlyFlag.flagEmoji)
        assertEquals("США", onlyFlag.displayName)
    }

    @Test
    fun resolvesCountriesByKeywordsWithoutFalsePositives() {
        val latvia = ServerFlagResolver.parseNodeRemark("Latvia Riga 01")
        assertEquals("🇱🇻", latvia.flagEmoji)
        assertEquals("Latvia Riga 01", latvia.displayName)

        val finland = ServerFlagResolver.parseNodeRemark("Финляндия (Хельсинки)")
        assertEquals("🇫🇮", finland.flagEmoji)
        assertEquals("Финляндия (Хельсинки)", finland.displayName)

        val austria = ServerFlagResolver.parseNodeRemark("Austria Vienna")
        assertEquals("🇦🇹", austria.flagEmoji)
        assertFalse(austria.flagEmoji == "🇺🇸")

        val australia = ServerFlagResolver.parseNodeRemark("Австралия Сидней")
        assertEquals("🇦🇺", australia.flagEmoji)
        assertFalse(australia.flagEmoji == "🇺🇸")

        val turkey = ServerFlagResolver.parseNodeRemark("Турция Стамбул")
        assertEquals("🇹🇷", turkey.flagEmoji)

        val kazakhstan = ServerFlagResolver.parseNodeRemark("Казахстан Алматы")
        assertEquals("🇰🇿", kazakhstan.flagEmoji)
    }

    @Test
    fun fallsBackToGlobeWhenCountryUnknown() {
        val unknown = ServerFlagResolver.parseNodeRemark("Custom Fast Node 01", "vpn.example.com")
        assertEquals("🌐", unknown.flagEmoji)
        assertEquals("Custom Fast Node 01", unknown.displayName)
        assertEquals("Сервер", unknown.countryName)
    }

    @Test
    fun resolvesFromNodeRawUriAndFormatsDisplayTitleWithoutDuplicatingFlags() {
        val staleNode = VpnServerNode(
            id = "1",
            name = "lv Латвия",
            flagEmoji = "🌐",
            countryName = "Сервер",
            protocolLabel = "VLESS • XHTTP • REALITY",
            rawUri = "vless://uuid@example.com:443?type=xhttp#lv%20%D0%9B%D0%B0%D1%82%D0%B2%D0%B8%D1%8F",
            protocol = "vless",
            host = "example.com",
            port = 443,
            uuidOrPassword = "uuid"
        )
        assertEquals("🇱🇻", ServerFlagResolver.resolveFlag(staleNode))
        assertEquals("Латвия", ServerFlagResolver.resolveDisplayName(staleNode))
        assertEquals("🇱🇻 Латвия", ServerFlagResolver.formatDisplayTitle(staleNode))
        assertEquals("🇱🇻 Латвия", ServerFlagResolver.ensureFlagPrefix("🇱🇻 Латвия"))
    }
}
