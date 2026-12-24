package com.example.clubpoker

import com.example.clubpoker.data.ClubSettings
import com.example.clubpoker.data.MiniJson
import com.example.clubpoker.data.RemoteConfig
import com.example.clubpoker.data.STATS_DEFAULT_COMPLIANCE_NOTICE
import com.example.clubpoker.data.formatAggressionFactor
import com.example.clubpoker.data.formatBbPer100
import com.example.clubpoker.data.formatStatsPct
import com.example.clubpoker.data.formatUserFriendlyError
import com.example.clubpoker.data.parseMyStatsResponse
import com.example.clubpoker.data.parseOpponentIntelResponse
import com.example.clubpoker.data.parseRemoteConfig
import com.example.clubpoker.data.parseStatsCardCode
import com.example.clubpoker.data.parseStatsEntitlement
import com.example.clubpoker.data.parseRedeemStatsPassResponse
import com.example.clubpoker.data.parseTableHudResponse
import com.example.clubpoker.data.parseTrialActivationResponse
import com.example.clubpoker.data.parseUpsertNoteResponse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StatsModelsTest {

    private val bannedTerms = listOf("rake", "real money", "cashout", "agent", "union")

    private fun assertComplianceClean(text: String) {
        val lower = text.lowercase()
        for (term in bannedTerms) {
            assertFalse("Found forbidden term '$term' in: $text", lower.contains(term))
        }
    }

    @Test
    fun remoteStatsConfigDefaultsAndParsing() {
        val d = RemoteConfig.DEFAULT.stats
        assertFalse(d.enabled)
        assertTrue(d.opponentHudEnabled)
        assertEquals(30, d.minHandsForArchetype)
        assertEquals(100, d.minHandsForReliable)
        assertEquals(7, d.proTrialDays)
        assertEquals(200L, d.creditPass24hCostCenti)
        assertEquals(500L, d.creditPass7dCostCenti)
        assertEquals(1500L, d.creditPass30dCostCenti)
        assertEquals("", d.proMonthlySku)
        assertEquals("", d.proAnnualSku)

        val missing = parseRemoteConfig("""{"schema_version": 1}""")
        assertNotNull(missing)
        assertFalse(missing!!.stats.enabled)
        assertTrue(missing.stats.opponentHudEnabled)

        val parsed = parseRemoteConfig(
            """
            {
              "schema_version": 1,
              "stats": {
                "enabled": true,
                "opponent_hud_enabled": false,
                "min_hands_for_archetype": 40,
                "min_hands_for_reliable": 25,
                "pro_trial_days": 14,
                "credit_pass_24h_cost_centi": 250,
                "credit_pass_7d_cost_centi": 600,
                "credit_pass_30d_cost_centi": 1800,
                "pro_monthly_sku": "pro_monthly",
                "pro_annual_sku": "pro_annual"
              }
            }
            """.trimIndent(),
        )
        assertNotNull(parsed)
        val s = parsed!!.stats
        assertTrue(s.enabled)
        assertFalse(s.opponentHudEnabled)
        assertEquals(40, s.minHandsForArchetype)
        assertEquals(40, s.minHandsForReliable) // coerced >= minHandsForArchetype
        assertEquals(14, s.proTrialDays)
        assertEquals(250L, s.creditPass24hCostCenti)
        assertEquals(600L, s.creditPass7dCostCenti)
        assertEquals(1800L, s.creditPass30dCostCenti)
        assertEquals("pro_monthly", s.proMonthlySku)
        assertEquals("pro_annual", s.proAnnualSku)
    }

    @Test
    fun clubSettingsAllowOpponentHudDefaultsAndSerialization() {
        val defaults = ClubSettings()
        assertTrue(defaults.allowOpponentHud)

        val overridden = defaults.copy(allowOpponentHud = false)
        assertFalse(overridden.allowOpponentHud)
    }

    @Test
    fun statsEntitlementTrialAndRedeemPassParsing() {
        val entJson = """
            {
              "is_pro": false,
              "tier": "free",
              "source": "free",
              "expires_at_secs": null,
              "trial_available": true,
              "trial_used": false,
              "trial_active": false,
              "trial_started_at_secs": null,
              "pass_expires_at_secs": null,
              "sub_provider": null,
              "sub_status": null,
              "sub_expires_at_secs": null,
              "credit_passes": [
                { "pass_kind": "24h", "cost_centi": 200, "duration_secs": 86400 },
                { "pass_kind": "7d", "cost_centi": 500, "duration_secs": 604800 },
                { "pass_kind": "30d", "cost_centi": 1500, "duration_secs": 2592000 }
              ],
              "pro_monthly_sku": "",
              "pro_annual_sku": "",
              "compliance_notice": "Play Chips analytics only — No Cash Value."
            }
        """.trimIndent()
        val ent = parseStatsEntitlement(MiniJson.parseObject(entJson))
        assertFalse(ent.isPro)
        assertEquals("free", ent.tier)
        assertTrue(ent.trialAvailable)
        assertEquals(3, ent.creditPasses.size)
        assertEquals(500L, ent.creditPasses[1].costCenti)
        assertComplianceClean(ent.complianceNotice)

        val trialJson = """
            {
              "activated": true,
              "is_pro": true,
              "tier": "trial",
              "source": "trial",
              "expires_at_secs": 1800000000,
              "trial_available": false,
              "trial_used": true,
              "trial_active": true,
              "credit_passes": []
            }
        """.trimIndent()
        val trial = parseTrialActivationResponse(MiniJson.parseObject(trialJson))
        assertTrue(trial.activated)
        assertTrue(trial.entitlement.isPro)
        assertTrue(trial.entitlement.trialActive)
        assertEquals(1800000000L, trial.entitlement.expiresAtSecs)

        val redeemJson = """
            {
              "pass_kind": "7d",
              "charged_centi": 500,
              "balance_after_centi": 1200,
              "idempotent_replay": false,
              "entitlement": {
                "is_pro": true,
                "tier": "credit_pass",
                "source": "credit_pass",
                "expires_at_secs": 1800604800,
                "trial_available": false,
                "trial_used": true,
                "trial_active": false,
                "credit_passes": []
              }
            }
        """.trimIndent()
        val redeem = parseRedeemStatsPassResponse(MiniJson.parseObject(redeemJson))
        assertEquals("7d", redeem.passKind)
        assertEquals(500L, redeem.chargedCenti)
        assertEquals(1200L, redeem.balanceAfterCenti)
        assertFalse(redeem.idempotentReplay)
        assertTrue(redeem.entitlement.isPro)
        assertEquals("credit_pass", redeem.entitlement.tier)
    }

    @Test
    fun tableHudParsingCoversSuppressedFreeAndProPlayers() {
        val json = """
            {
              "table_id": 99,
              "club_id": 7,
              "variant": "Nlh",
              "format": "cash",
              "club_hud_enabled": true,
              "hud_allowed": true,
              "is_pro": true,
              "players": [
                {
                  "seat": 0,
                  "user_id": 101,
                  "display_name": "hero_ace",
                  "is_self": true,
                  "stats_suppressed": false,
                  "note": null,
                  "hands_dealt": 140,
                  "sample_confidence": "reliable",
                  "vpip": 24.5,
                  "pfr": 19.2,
                  "archetype": { "key": "tag", "label": "TAG", "summary": "Tight aggressive." },
                  "af": 2.8,
                  "threebet_pct": 8.5
                },
                {
                  "seat": 2,
                  "user_id": 202,
                  "display_name": "villain_x",
                  "is_self": false,
                  "stats_suppressed": true,
                  "note": { "color_tag": "red", "note_text": "Bluffs river", "updated_at_ms": 123456 }
                }
              ],
              "compliance_notice": "Play Chips only — No Cash Value."
            }
        """.trimIndent()
        val hud = parseTableHudResponse(MiniJson.parseObject(json))
        assertEquals(99L, hud.tableId)
        assertEquals(7L, hud.clubId)
        assertTrue(hud.hudAllowed)
        assertTrue(hud.isPro)
        assertEquals(2, hud.players.size)
        val p0 = hud.players[0]
        assertTrue(p0.isSelf)
        assertEquals(140L, p0.handsDealt)
        assertEquals(24.5, p0.vpip!!, 0.001)
        assertEquals("TAG", p0.archetype?.label)
        assertEquals(2.8, p0.af!!, 0.001)

        val p1 = hud.players[1]
        assertTrue(p1.statsSuppressed)
        assertNull(p1.vpip)
        assertNull(p1.handsDealt)
        assertEquals("red", p1.note?.colorTag)
        assertEquals("Bluffs river", p1.note?.noteText)
    }

    @Test
    fun opponentIntelFreeRedactedAndProFullParsing() {
        val freeJson = """
            {
              "target_user_id": 202,
              "club_id": 7,
              "variant": "Nlh",
              "is_self": false,
              "hud_allowed": true,
              "stats_suppressed": false,
              "is_pro": false,
              "pro_locked": true,
              "note": { "color_tag": "green", "updated_at_ms": 5000 },
              "hands_dealt": 55,
              "sample_confidence": "developing",
              "basics": { "vpip": 42.0, "pfr": 12.0, "wtsd": 33.0, "wsd": 48.0, "wwsf": 44.0, "bb_per_100": -8.5, "af": null, "afq": null },
              "archetype": { "key": "calling_station", "label": "Station", "summary": "Calls frequently." },
              "compliance_notice": "Play Chips — No Cash Value."
            }
        """.trimIndent()
        val freeIntel = parseOpponentIntelResponse(MiniJson.parseObject(freeJson))
        assertFalse(freeIntel.isPro)
        assertTrue(freeIntel.proLocked)
        assertEquals("green", freeIntel.note?.colorTag)
        assertNull(freeIntel.note?.noteText)
        assertEquals(55L, freeIntel.handsDealt)
        assertEquals(42.0, freeIntel.basics?.vpip!!, 0.001)
        assertNull(freeIntel.advanced)
        assertTrue(freeIntel.byPosition.isEmpty())
        assertTrue(freeIntel.byStack.isEmpty())
        assertNull(freeIntel.sizing)
        assertNull(freeIntel.profitSplit)
        assertNull(freeIntel.h2h)
        assertTrue(freeIntel.exploitTips.isEmpty())
        assertTrue(freeIntel.showdowns.isEmpty())

        val proJson = """
            {
              "target_user_id": 202,
              "club_id": 7,
              "variant": "Nlh",
              "is_self": false,
              "hud_allowed": true,
              "stats_suppressed": false,
              "is_pro": true,
              "pro_locked": false,
              "note": { "color_tag": "yellow", "note_text": "Overfolds turn", "updated_at_ms": 9000 },
              "hands_dealt": 210,
              "sample_confidence": "reliable",
              "basics": { "vpip": 38.0, "pfr": 18.0, "wtsd": 29.0, "wsd": 51.0, "wwsf": 46.0, "bb_per_100": -3.2, "af": 1.6, "afq": 41.0 },
              "archetype": { "key": "lag", "label": "LAG", "summary": "Loose aggressive." },
              "advanced": { "threebet_pct": 9.5, "cbet_flop_pct": 72.0, "fold_cbet_flop_pct": 64.0, "straddle_pct": 4.0, "saw_flop_pct": 31.0 },
              "by_position": [{ "position": "btn", "hands_dealt": 40, "vpip": 48.0, "pfr": 32.0, "threebet_pct": 12.0, "ats_pct": 55.0, "bb_per_100": 14.5 }],
              "by_stack": [{ "stack_bucket": "gt100", "hands_dealt": 120, "vpip": 36.0, "pfr": 19.0, "threebet_pct": 8.0, "bb_per_100": -1.5 }],
              "sizing": { "small_cnt": 10, "med_cnt": 20, "large_cnt": 5, "overbet_cnt": 1, "small_pct": 27.8, "med_pct": 55.6, "large_pct": 13.9, "overbet_pct": 2.7 },
              "profit_split": { "total_bb_won_x100": -672, "showdown_bb_won_x100": 200, "non_showdown_bb_won_x100": -872, "bb_per_100": -3.2, "showdown_bb_per_100": 0.95, "non_showdown_bb_per_100": -4.15 },
              "h2h": { "hands_together": 65, "hero_net_chips": 420, "hero_net_bb_per_100": 32.3, "biggest_pot_won": 800, "biggest_pot_lost": 350, "hero_3bet_vs_pct": 14.0, "hero_cbet_win_pct": 66.0, "villain_river_bluff_pct": 25.0 },
              "exploit_tips": [{ "title": "C-Bet Frequently", "body": "Folds 64% to flop c-bets.", "severity": "high", "tone": "exploit" }],
              "showdowns": [{ "hand_id": 500, "table_id": 99, "club_id": 7, "user_id": 202, "variant": "Nlh", "hole_cards": ["As", "Kd"], "board_cards": ["Ah", "7c", "2d", "Ts", "3h"], "hand_category": "Pair", "net_delta": 300, "pot_size": 600, "timestamp_ms": 1700000000000 }],
              "compliance_notice": "Play Chips — No Cash Value."
            }
        """.trimIndent()
        val proIntel = parseOpponentIntelResponse(MiniJson.parseObject(proJson))
        assertTrue(proIntel.isPro)
        assertFalse(proIntel.proLocked)
        assertEquals("yellow", proIntel.note?.colorTag)
        assertEquals("Overfolds turn", proIntel.note?.noteText)
        assertEquals(72.0, proIntel.advanced?.cbetFlopPct!!, 0.001)
        assertEquals(1, proIntel.byPosition.size)
        assertEquals("btn", proIntel.byPosition[0].position)
        assertEquals(1, proIntel.byStack.size)
        assertEquals(20L, proIntel.sizing?.medCnt)
        assertEquals(-4.15, proIntel.profitSplit?.nonShowdownBbPer100!!, 0.001)
        assertEquals(65L, proIntel.h2h?.handsTogether)
        assertEquals(420L, proIntel.h2h?.heroNetChips)
        assertEquals(1, proIntel.exploitTips.size)
        assertEquals("exploit", proIntel.exploitTips[0].tone)
        assertEquals(1, proIntel.showdowns.size)
        assertEquals(listOf("As", "Kd"), proIntel.showdowns[0].holeCards)
        assertEquals(5, proIntel.showdowns[0].boardCards.size)
    }

    @Test
    fun myStatsFreeAndProParsing() {
        val proJson = """
            {
              "user_id": 101,
              "scope_kind": "global_self",
              "club_id": null,
              "variant": "all",
              "format": "all",
              "is_pro": true,
              "pro_locked": false,
              "hands_dealt": 310,
              "sample_confidence": "reliable",
              "basics": { "vpip": 23.0, "pfr": 18.5, "wtsd": 26.0, "wsd": 54.0, "wwsf": 48.0, "bb_per_100": 9.4, "af": 3.1, "afq": 52.0 },
              "archetype": { "key": "tag", "label": "TAG", "summary": "Solid tight-aggressive." },
              "tournament_career": { "tournaments_played": 12, "itm_count": 4, "itm_pct": 33.3, "wins": 1, "total_payout_chips": 25000, "total_knockouts": 7, "bounties_won_chips": 2800, "avg_finish_rank": 4.5, "total_entries": 14, "total_rebuys": 2, "total_addons": 1 },
              "advanced": { "threebet_pct": 8.0, "straddle_pct": 2.0, "saw_flop_pct": 25.0 },
              "by_position": [{ "position": "co", "hands_dealt": 50, "vpip": 29.0, "pfr": 25.0, "bb_per_100": 18.2 }],
              "by_stack": [{ "stack_bucket": "b60_100", "hands_dealt": 100, "vpip": 22.0, "pfr": 19.0, "bb_per_100": 7.5 }],
              "sizing": { "small_cnt": 15, "med_cnt": 15, "large_cnt": 10, "overbet_cnt": 0, "small_pct": 37.5, "med_pct": 37.5, "large_pct": 25.0, "overbet_pct": 0.0 },
              "profit_split": { "total_bb_won_x100": 2914, "showdown_bb_won_x100": 1800, "non_showdown_bb_won_x100": 1114, "bb_per_100": 9.4, "showdown_bb_per_100": 5.8, "non_showdown_bb_per_100": 3.6 },
              "leaks": [{ "title": "Small Blind Defense", "body": "Defends too wide OOP.", "estimated_impact": "~2–4 BB/100" }],
              "showdowns": [{ "hand_id": 701, "table_id": 12, "user_id": 101, "variant": "Plo4", "hole_cards": ["As", "Ah", "Ks", "Qh"], "board_cards": ["9s", "5s", "2s"], "hand_category": "Flush", "net_delta": 1200, "pot_size": 2400, "timestamp_ms": 1700001000000 }],
              "compliance_notice": "Play Chips analytics only — No Cash Value."
            }
        """.trimIndent()
        val parsed = parseMyStatsResponse(MiniJson.parseObject(proJson))
        assertEquals(310L, parsed.handsDealt)
        assertEquals(9.4, parsed.basics.bbPer100, 0.001)
        assertEquals(12L, parsed.tournamentCareer.tournamentsPlayed)
        assertEquals(1L, parsed.tournamentCareer.wins)
        assertEquals(2800L, parsed.tournamentCareer.bountiesWonChips)
        assertEquals(1, parsed.leaks.size)
        assertEquals(1, parsed.showdowns.size)
        assertEquals(4, parsed.showdowns[0].holeCards.size)
        assertComplianceClean(parsed.complianceNotice)

        val note = parseUpsertNoteResponse(
            MiniJson.parseObject("""{"owner_user_id":1,"target_user_id":2,"color_tag":"blue","updated_at_ms":1000,"is_pro":false}"""),
        )
        assertEquals("blue", note.colorTag)
        assertNull(note.noteText)
        assertFalse(note.isPro)
    }

    @Test
    fun helpersFormattingAndErrorMappingAreComplianceClean() {
        val aceSpades = parseStatsCardCode("As")
        assertNotNull(aceSpades)
        assertEquals("A", aceSpades!!.rankText)
        assertEquals("♠", aceSpades.suitSymbol)
        val tenHearts = parseStatsCardCode("Th")
        assertNotNull(tenHearts)
        assertEquals("10", tenHearts!!.rankText)
        assertEquals("♥", tenHearts.suitSymbol)
        assertNull(parseStatsCardCode("ZZ"))

        assertEquals("—", formatStatsPct(null))
        assertEquals("25%", formatStatsPct(25.4))
        assertEquals("+9.4", formatBbPer100(9.4))
        assertEquals("-3.2", formatBbPer100(-3.2))
        assertEquals("2.8", formatAggressionFactor(2.8))

        val disabledErr = formatUserFriendlyError(raw = "stats_disabled", errorCode = "stats_disabled", statusCode = 403)
        val proErr = formatUserFriendlyError(raw = "pro_required", errorCode = "pro_required", statusCode = 403)
        assertTrue(disabledErr.contains("disabled", ignoreCase = true))
        assertTrue(proErr.contains("Pro", ignoreCase = true))
        assertComplianceClean(disabledErr)
        assertComplianceClean(proErr)
        assertComplianceClean(STATS_DEFAULT_COMPLIANCE_NOTICE)
    }

    @Test
    fun nextPassRedemptionKeyPersistsAcrossRetriesAndRotatesOnSelectionOrSuccess() {
        var counter = 0
        val gen = { "idem-${++counter}" }

        val first = com.example.clubpoker.ui.stats.nextPassRedemptionKey(null, null, "7d", gen)
        assertEquals("7d" to "idem-1", first)

        // Retry same pass after timeout -> reuses exact same key
        val retry = com.example.clubpoker.ui.stats.nextPassRedemptionKey(first.first, first.second, "7d", gen)
        assertEquals("7d" to "idem-1", retry)

        // Selecting a different pass -> rotates key
        val switched = com.example.clubpoker.ui.stats.nextPassRedemptionKey(retry.first, retry.second, "30d", gen)
        assertEquals("30d" to "idem-2", switched)

        // After success (cleared state) -> generates a fresh key
        val afterSuccess = com.example.clubpoker.ui.stats.nextPassRedemptionKey(null, null, "30d", gen)
        assertEquals("30d" to "idem-3", afterSuccess)
    }

    @Test
    fun statsClubFilterExcludesPendingAndInvalidAndResetsRemovedSelection() {
        val raw = listOf(
            com.example.clubpoker.data.ClubSummary(clubId = 1L, name = "Alpha", status = "Active"),
            com.example.clubpoker.data.ClubSummary(clubId = 2L, name = "Pending Club", status = "Pending"),
            com.example.clubpoker.data.ClubSummary(clubId = 0L, name = "Invalid", status = "Active"),
            com.example.clubpoker.data.ClubSummary(clubId = 1L, name = "Alpha Duplicate", status = "Active"),
            com.example.clubpoker.data.ClubSummary(clubId = 3L, name = "Beta", status = "Active"),
        )
        val filtered = com.example.clubpoker.ui.stats.filterActiveStatsClubs(raw)
        assertEquals(listOf(1L, 3L), filtered.map { it.clubId })
        assertEquals("Alpha", filtered.first().name)
        assertEquals(3L, com.example.clubpoker.ui.stats.resolveSelectedStatsClubId(3L, filtered))
        assertNull(com.example.clubpoker.ui.stats.resolveSelectedStatsClubId(2L, filtered))
        assertNull(com.example.clubpoker.ui.stats.resolveSelectedStatsClubId(null, filtered))
    }

    @Test
    fun buildProSubscriptionOptionsGatedOnNonBlankSkus() {
        val empty = com.example.clubpoker.ui.stats.buildProSubscriptionOptions(
            com.example.clubpoker.data.RemoteStatsConfig(proMonthlySku = "", proAnnualSku = "   "),
        )
        assertTrue(empty.isEmpty())

        val monthlyOnly = com.example.clubpoker.ui.stats.buildProSubscriptionOptions(
            com.example.clubpoker.data.RemoteStatsConfig(proMonthlySku = "  pro_monthly_sub  ", proAnnualSku = ""),
        )
        assertEquals(listOf("pro_monthly_sub"), monthlyOnly.map { it.sku })
        assertEquals("stats_sub_monthly_btn", monthlyOnly.single().testTag)
        assertComplianceClean("${monthlyOnly.single().title} ${monthlyOnly.single().subtitle}")

        val both = com.example.clubpoker.ui.stats.buildProSubscriptionOptions(
            com.example.clubpoker.data.RemoteStatsConfig(
                proMonthlySku = "pro_monthly_sub",
                proAnnualSku = "pro_annual_sub",
            ),
        )
        assertEquals(listOf("pro_monthly_sub", "pro_annual_sub"), both.map { it.sku })
        assertEquals("stats_sub_annual_btn", both[1].testTag)
        assertTrue(both[1].isHighlighted)
        assertEquals("BEST VALUE", both[1].badge)
        both.forEach { opt ->
            assertComplianceClean("${opt.title} ${opt.subtitle} ${opt.badge.orEmpty()}")
        }
    }

    @Test
    fun statGlossaryCoverageComplianceAndSmallSampleGuidance() {
        val requiredKeys = listOf(
            "hands", "vpip", "pfr", "bb_per_100", "af", "afq", "wtsd", "wsd", "wwsf",
            "archetype", "sample_confidence",
            "profit_split", "showdown_bb_per_100", "non_showdown_bb_per_100", "recent_showdowns",
            "preflop_frequencies", "threebet", "fold_to_3bet", "fourbet", "limp", "limp_fold",
            "ats", "fold_bb_steal", "squeeze", "straddle",
            "postflop_frequencies", "saw_flop", "cbet_flop", "fold_cbet_flop", "xr_flop",
            "turn_barrel", "fold_turn", "river_bet", "fold_river", "donk_flop",
            "river_bluff", "rit_accept", "bet_sizing",
            "positions", "stack_depth", "top_leaks", "h2h", "h2h_net_chips", "h2h_3bet", "h2h_cbet_win",
            "tournament_career", "itm", "wins", "avg_rank", "chip_prizes", "kos", "bounties",
            "entries", "rebuys_addons",
        )
        for (key in requiredKeys) {
            val entry = com.example.clubpoker.data.StatGlossary.byKey(key)
            assertNotNull("Missing glossary key: $key", entry)
            assertTrue("Blank badge for $key", entry!!.badge.isNotBlank())
            assertTrue("Blank fullName for $key", entry.fullName.isNotBlank())
            assertTrue("Blank summary for $key", entry.summary.isNotBlank())
            assertTrue("Blank typicalRange for $key", entry.typicalRange.isNotBlank())
            assertTrue("Blank tip for $key", entry.tip.isNotBlank())
        }
        for (entry in com.example.clubpoker.data.StatGlossary.entries) {
            assertComplianceClean("${entry.fullName} ${entry.summary} ${entry.typicalRange} ${entry.tip}")
        }

        val earlyBb = com.example.clubpoker.data.StatGlossary.interpretValue("bb_per_100", 310.0, handsDealt = 18L)
        assertNotNull(earlyBb)
        assertTrue(earlyBb!!.contains("Early sample", ignoreCase = true))

        val strongBb = com.example.clubpoker.data.StatGlossary.interpretValue("bb_per_100", 12.5, handsDealt = 500L)
        assertNotNull(strongBb)
        assertTrue(strongBb!!.contains("strong", ignoreCase = true))

        val balancedVpip = com.example.clubpoker.data.StatGlossary.interpretValue("vpip", 24.0)
        assertNotNull(balancedVpip)
        assertTrue(balancedVpip!!.contains("Balanced", ignoreCase = true))

        val hint = com.example.clubpoker.data.StatGlossary.smallSampleHint(18L, 310.0)
        assertNotNull(hint)
        assertTrue(hint!!.contains("18"))
        assertTrue(hint.contains("+310"))
        assertTrue(hint.contains("+5 to +15"))
        assertComplianceClean(hint)

        assertNull(com.example.clubpoker.data.StatGlossary.smallSampleHint(0L, 0.0))
        assertNull(com.example.clubpoker.data.StatGlossary.smallSampleHint(120L, 12.0))
    }
}
