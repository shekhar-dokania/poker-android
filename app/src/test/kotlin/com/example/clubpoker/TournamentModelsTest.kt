package com.example.clubpoker

import com.example.clubpoker.data.BlindSpeed
import com.example.clubpoker.data.BountyMode
import com.example.clubpoker.data.PayoutScheme
import com.example.clubpoker.data.RemoteConfig
import com.example.clubpoker.data.TournamentConfig
import com.example.clubpoker.data.TournamentEntryMode
import com.example.clubpoker.data.TournamentStartMode
import com.example.clubpoker.data.TournamentStatus
import com.example.clubpoker.data.TournamentWsEvent
import com.example.clubpoker.data.computePayoutPreviewChips
import com.example.clubpoker.data.formatBlindsSummary
import com.example.clubpoker.data.formatStackInBigBlinds
import com.example.clubpoker.data.formatTournamentClock
import com.example.clubpoker.data.formatTournamentFormatBadges
import com.example.clubpoker.data.formatTournamentResultsCsv
import com.example.clubpoker.data.formatTournamentResultsShareText
import com.example.clubpoker.data.generatePreviewBlindLevels
import com.example.clubpoker.data.parseRemoteConfig
import com.example.clubpoker.data.parseTournamentListResponse
import com.example.clubpoker.data.parseTournamentLobbyResponse
import com.example.clubpoker.data.parseTournamentResultsResponse
import com.example.clubpoker.data.parseTournamentWsEvent
import com.example.clubpoker.ui.table.TableStateReducer
import com.example.clubpoker.ui.table.TableUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TournamentModelsTest {

    private val bannedWords = listOf("rake", "real money", "cashout", "agent", "union")

    private fun assertComplianceClean(text: String) {
        val lower = text.lowercase()
        for (word in bannedWords) {
            assertFalse("Found forbidden term '$word' in: $text", lower.contains(word))
        }
    }

    @Test
    fun remoteConfigTournamentsDefaultsAndParsing() {
        val defaults = RemoteConfig.DEFAULT.tournaments
        assertFalse(defaults.enabled)
        assertEquals(90, defaults.maxPlayers)
        assertEquals(10, defaults.maxTablesPerTournament)

        val missing = parseRemoteConfig("""{"schema_version": 1}""")
        assertNotNull(missing)
        assertFalse(missing!!.tournaments.enabled)
        assertEquals(90, missing.tournaments.maxPlayers)
        assertEquals(10, missing.tournaments.maxTablesPerTournament)

        val parsed = parseRemoteConfig(
            """
            {
              "schema_version": 1,
              "tournaments": {
                "enabled": true,
                "max_players": 180,
                "max_tables_per_tournament": 20
              }
            }
            """.trimIndent(),
        )
        assertNotNull(parsed)
        assertTrue(parsed!!.tournaments.enabled)
        assertEquals(180, parsed.tournaments.maxPlayers)
        assertEquals(20, parsed.tournaments.maxTablesPerTournament)
    }

    @Test
    fun parseTournamentListAndPrivacyOmission() {
        val json = """
            {
              "tournaments": [
                {
                  "id": 11,
                  "club_id": 7,
                  "creator_user_id": 100,
                  "name": "Friday PKO",
                  "status": "running",
                  "variant": "Nlh",
                  "table_size": 9,
                  "min_players": 4,
                  "max_players": 27,
                  "buyin_chips": 1000,
                  "starting_stack": 10000,
                  "start_mode": "Scheduled",
                  "scheduled_start_ms": 1700000000000,
                  "entry_mode": "Reentry",
                  "bounty_mode": "Progressive",
                  "bounty_chips": 400,
                  "blind_speed": "Turbo",
                  "current_level": 3,
                  "small_blind": 100,
                  "big_blind": 200,
                  "ante": 200,
                  "big_blind_ante": true,
                  "level_remaining_ms": 245000,
                  "late_reg_closed": false,
                  "prize_pool_chips": 15000,
                  "bounty_pool_chips": 10000,
                  "players_remaining": 14,
                  "total_entries": 25,
                  "active_tables": 2,
                  "created_at_ms": 1699990000000,
                  "started_at_ms": 1700000000000,
                  "ended_at_ms": null
                }
              ],
              "upcoming": [],
              "live": [
                {
                  "id": 11,
                  "club_id": 7,
                  "creator_user_id": 100,
                  "name": "Friday PKO",
                  "status": "running",
                  "variant": "Nlh",
                  "table_size": 9,
                  "min_players": 4,
                  "max_players": 27,
                  "buyin_chips": 1000,
                  "starting_stack": 10000,
                  "start_mode": "Scheduled",
                  "scheduled_start_ms": 1700000000000,
                  "entry_mode": "Reentry",
                  "bounty_mode": "Progressive",
                  "bounty_chips": 400,
                  "blind_speed": "Turbo",
                  "current_level": 3,
                  "small_blind": 100,
                  "big_blind": 200,
                  "ante": 200,
                  "big_blind_ante": true,
                  "level_remaining_ms": 245000,
                  "late_reg_closed": false,
                  "prize_pool_chips": 15000,
                  "bounty_pool_chips": 10000,
                  "players_remaining": 14,
                  "total_entries": 25,
                  "active_tables": 2,
                  "created_at_ms": 1699990000000,
                  "started_at_ms": 1700000000000,
                  "ended_at_ms": null,
                  "club_pool_chips": 1250,
                  "club_pool_entry_bps": 500
                }
              ],
              "completed": []
            }
        """.trimIndent()
        val parsed = parseTournamentListResponse(json)
        assertEquals(1, parsed.tournaments.size)
        assertNull(parsed.tournaments[0].clubPoolChips)
        assertNull(parsed.tournaments[0].clubPoolEntryBps)
        assertEquals(TournamentStatus.RUNNING, parsed.live[0].status)
        assertEquals(1250L, parsed.live[0].clubPoolChips)
        assertEquals(500, parsed.live[0].clubPoolEntryBps)
        assertEquals(listOf("MTT", "Re-entry", "PKO"), formatTournamentFormatBadges(
            parsed.live[0].startMode,
            parsed.live[0].entryMode,
            parsed.live[0].bountyMode,
            parsed.live[0].maxPlayers,
            parsed.live[0].tableSize,
        ))
    }

    @Test
    fun parseLobbyAndResultsEnforceClubPoolPrivacyAndShareCompliance() {
        val memberResults = parseTournamentResultsResponse(
            """
            {
              "tournament_id": 42,
              "club_id": 9,
              "name": "Sunday Main Event",
              "status": "finished",
              "prize_pool_chips": 21000,
              "bounty_pool_chips": 5600,
              "total_payouts_chips": 21000,
              "total_bounties_won_chips": 5600,
              "total_entries": 28,
              "total_rebuys": 0,
              "total_addons": 0,
              "payouts": [10500, 6300, 4200],
              "rankings": [
                {
                  "user_id": 1,
                  "display_name": "Alice",
                  "status": "finished",
                  "finish_rank": 1,
                  "payout_chips": 10500,
                  "bounties_won_chips": 1400,
                  "current_bounty_chips": 0,
                  "knockouts": 4,
                  "entry_count": 1,
                  "rebuy_count": 0,
                  "addon_taken": false,
                  "eliminated_by": [],
                  "eliminated_at_ms": null
                },
                {
                  "user_id": 2,
                  "display_name": "Bob, Jr.",
                  "status": "eliminated",
                  "finish_rank": 2,
                  "payout_chips": 6300,
                  "bounties_won_chips": 400,
                  "current_bounty_chips": 0,
                  "knockouts": 2,
                  "entry_count": 2,
                  "rebuy_count": 0,
                  "addon_taken": false,
                  "eliminated_by": [1],
                  "eliminated_at_ms": 1700001000000
                }
              ],
              "started_at_ms": 1700000000000,
              "ended_at_ms": 1700002000000,
              "is_director": false
            }
            """.trimIndent(),
        )
        assertFalse(memberResults.isDirector)
        assertNull(memberResults.clubPoolChips)
        val memberShare = formatTournamentResultsShareText(memberResults)
        val memberCsv = formatTournamentResultsCsv(memberResults)
        assertComplianceClean(memberShare)
        assertComplianceClean(memberCsv)
        assertFalse(memberShare.contains("Club Pool"))
        assertFalse(memberCsv.contains("Club Pool"))
        assertTrue(memberCsv.contains("Bob Jr"))
        val quotedCsv = formatTournamentResultsCsv(
            memberResults.copy(
                rankings = listOf(memberResults.rankings[1].copy(displayName = "Bob, Jr.")),
            ),
        )
        assertTrue(quotedCsv.contains("\"Bob, Jr.\""))

        val directorResults = parseTournamentResultsResponse(
            """
            {
              "tournament_id": 42,
              "club_id": 9,
              "name": "Sunday Main Event",
              "status": "finished",
              "prize_pool_chips": 21000,
              "bounty_pool_chips": 5600,
              "total_payouts_chips": 21000,
              "total_bounties_won_chips": 5600,
              "total_entries": 28,
              "total_rebuys": 0,
              "total_addons": 0,
              "payouts": [10500, 6300, 4200],
              "rankings": [],
              "started_at_ms": 1700000000000,
              "ended_at_ms": 1700002000000,
              "is_director": true,
              "club_pool_chips": 1400,
              "club_pool_entry_bps": 500,
              "total_buyin_collected": 28000
            }
            """.trimIndent(),
        )
        assertTrue(directorResults.isDirector)
        assertEquals(1400L, directorResults.clubPoolChips)
        assertEquals(28000L, directorResults.totalBuyinCollected)
        val dirShare = formatTournamentResultsShareText(directorResults)
        val dirShareWithUrl = formatTournamentResultsShareText(
            directorResults,
            shareUrl = "https://acekicker.app/t/SUNDAY28",
        )
        val dirShareWithPool = formatTournamentResultsShareText(
            directorResults,
            shareUrl = "https://acekicker.app/t/SUNDAY28",
            includeClubPool = true,
        )
        val dirCsv = formatTournamentResultsCsv(directorResults)
        assertFalse(dirShare.contains("Club Pool"))
        assertFalse(dirShareWithUrl.contains("Club Pool"))
        assertTrue(dirShareWithUrl.contains("https://acekicker.app/t/SUNDAY28"))
        assertTrue(dirShareWithPool.contains("Club Pool 1,400"))
        assertTrue(dirShareWithPool.contains("https://acekicker.app/t/SUNDAY28"))
        assertTrue(dirCsv.contains(",Club Pool,Summary,1400,"))
        assertComplianceClean(dirShare)
        assertComplianceClean(dirShareWithUrl)
        assertComplianceClean(dirShareWithPool)
        assertComplianceClean(dirCsv)
    }

    @Test
    fun parseAllSevenTournamentWsEventsAndReduceState() {
        val hudJson = """{"server_seq":1,"server_time_ms":1000,"tournament_id":9,"type":"TournamentHudUpdate","payload":{"status":"hand_for_hand","current_level":4,"current_level_idx":3,"is_break":false,"small_blind":200,"big_blind":400,"ante":400,"big_blind_ante":true,"next_small_blind":300,"next_big_blind":600,"next_ante":600,"next_big_blind_ante":true,"level_remaining_ms":120000,"players_remaining":4,"total_entries":20,"active_tables":1,"avg_stack":50000,"prize_pool_chips":18000,"late_reg_closed":true,"hand_for_hand":true,"paid_places":3}}"""
        val moveJson = """{"server_seq":2,"server_time_ms":1001,"tournament_id":9,"type":"TournamentTableMoved","payload":{"user_id":55,"from_table_id":10,"from_seat":2,"to_table_id":11,"to_table_number":1,"to_seat":4,"stack_chips":12500,"is_final_table":true,"reason":"final_table"}}"""
        val brkStartJson = """{"server_seq":3,"server_time_ms":1002,"tournament_id":9,"type":"TournamentBreakStarted","payload":{"duration_secs":300,"remaining_ms":300000,"manual":true,"message":"5m chip race break"}}"""
        val brkEndJson = """{"server_seq":4,"server_time_ms":1003,"tournament_id":9,"type":"TournamentBreakEnded","payload":{"current_level":5,"small_blind":300,"big_blind":600,"ante":600,"big_blind_ante":true}}"""
        val annJson = """{"server_seq":5,"server_time_ms":1004,"tournament_id":9,"type":"TournamentAnnouncement","payload":{"message":"Final table starts shortly!","actor_user_id":1}}"""
        val elimJson = """{"server_seq":6,"server_time_ms":1005,"tournament_id":9,"type":"TournamentEliminated","payload":{"user_id":55,"display_name":"Hero","table_id":11,"seat":4,"finish_rank":4,"eliminated_by":[77],"bounty_locked_chips":200,"bounty_head_added_chips":200,"players_remaining":3,"can_reenter":false}}"""
        val finJson = """{"server_seq":7,"server_time_ms":1006,"tournament_id":9,"type":"TournamentFinished","payload":{"winner_user_id":77,"winner_display_name":"Champ","winner_payout_chips":9000,"winner_bounties_won_chips":1500,"prize_pool_chips":18000,"total_entries":20}}"""

        val hud = parseTournamentWsEvent(hudJson)!!
        assertTrue(hud.event is TournamentWsEvent.HudUpdate)
        val mv = parseTournamentWsEvent(moveJson)!!
        assertTrue(mv.event is TournamentWsEvent.TableMoved)
        val bs = parseTournamentWsEvent(brkStartJson)!!
        assertTrue(bs.event is TournamentWsEvent.BreakStarted)
        val be = parseTournamentWsEvent(brkEndJson)!!
        assertTrue(be.event is TournamentWsEvent.BreakEnded)
        val an = parseTournamentWsEvent(annJson)!!
        assertTrue(an.event is TournamentWsEvent.Announcement)
        val el = parseTournamentWsEvent(elimJson)!!
        assertTrue(el.event is TournamentWsEvent.Eliminated)
        val fn = parseTournamentWsEvent(finJson)!!
        assertTrue(fn.event is TournamentWsEvent.Finished)

        var state = TableUiState(numericTableId = 10L, heroUserId = 55L, isPaused = true)
        state = TableStateReducer.reduceTournamentEvent(state, hud, heroUserId = 55L)
        assertTrue(state.inTournamentMode)
        assertEquals(TournamentStatus.HAND_FOR_HAND, state.tournamentStatus)
        assertTrue(state.tournamentHud!!.handForHand)

        state = TableStateReducer.reduceTournamentEvent(state, mv, heroUserId = 55L)
        assertNotNull(state.tournamentPendingMove)
        assertEquals(11L, state.tournamentPendingMove!!.toTableId)

        state = TableStateReducer.reduceTournamentEvent(state, bs, heroUserId = 55L)
        assertNotNull(state.tournamentBreak)
        state = TableStateReducer.advanceTimersTick(state, stepMs = 1000)
        assertEquals(299_000L, state.tournamentBreak!!.remainingMs)

        state = TableStateReducer.reduceTournamentEvent(state, be, heroUserId = 55L)
        assertNull(state.tournamentBreak)
        assertEquals(600L, state.bigBlind)

        state = TableStateReducer.reduceTournamentEvent(state, an, heroUserId = 55L)
        assertEquals("Final table starts shortly!", state.tournamentAnnouncement!!.message)

        state = TableStateReducer.reduceTournamentEvent(state, el, heroUserId = 55L)
        assertEquals(4, state.tournamentHeroFinishRank)
        assertNotNull(state.tournamentEliminatedEvent)

        state = TableStateReducer.reduceTournamentEvent(state, fn, heroUserId = 55L)
        assertEquals(TournamentStatus.FINISHED, state.tournamentStatus)
        assertEquals("Champ", state.tournamentFinishedEvent!!.winnerDisplayName)
    }

    @Test
    fun formattersPayoutsAndBlindScheduleHelpersWork() {
        assertEquals("04:05", formatTournamentClock(244_500L))
        assertEquals("1:02:03", formatTournamentClock(3_723_000L))
        assertEquals("100/200 (BBA 200)", formatBlindsSummary(100, 200, 200, true))
        assertEquals("100/200 (ante 25)", formatBlindsSummary(100, 200, 25, false))
        assertEquals("25 BB", formatStackInBigBlinds(5000, 200))
        assertEquals("4.5 BB", formatStackInBigBlinds(900, 200))

        val levels = generatePreviewBlindLevels(BlindSpeed.TURBO, 10_000L, true)
        assertTrue(levels.any { it.isBreak })
        assertTrue(levels.first().durationSecs == 300L)

        val split = computePayoutPreviewChips(1000L, 10, PayoutScheme.Top3)
        assertEquals(3, split.size)
        assertEquals(1000L, split.sumOf { it.second })

        val custom = PayoutScheme.Custom(listOf(6000, 4000))
        assertEquals(custom, PayoutScheme.fromWire(custom.toWireValue()))
        assertEquals(PayoutScheme.WinnerTakeAll, PayoutScheme.fromWire("WinnerTakeAll"))

        val lobby = parseTournamentLobbyResponse(
            """
            {
              "id": 5,
              "club_id": 2,
              "creator_user_id": 9,
              "name": "Quick SNG",
              "status": "registering",
              "config": {
                "variant": "Plo4",
                "table_size": 6,
                "min_players": 2,
                "max_players": 6,
                "starting_stack": 5000,
                "buyin_chips": 500,
                "start_mode": "Sng",
                "entry_mode": "Freezeout",
                "bounty_mode": "None",
                "blind_speed": "Regular",
                "payout_scheme": "Top2"
              },
              "blind_levels": [],
              "current_level_idx": 0,
              "level_remaining_ms": 600000,
              "current_blinds": { "level": 1, "small_blind": 25, "big_blind": 50, "ante": 0, "big_blind_ante": false, "is_break": false },
              "next_blinds": null,
              "late_reg_closed": false,
              "prize_pool_chips": 0,
              "bounty_pool_chips": 0,
              "total_entries": 0,
              "total_rebuys": 0,
              "total_addons": 0,
              "players_remaining": 0,
              "avg_stack": 0,
              "payouts": [],
              "standings": [],
              "tables": [],
              "events": [],
              "my_entry": null,
              "is_director": false,
              "created_at_ms": 1,
              "updated_at_ms": 1
            }
            """.trimIndent(),
        )
        assertNull(lobby.clubPoolChips)
        assertNull(lobby.config.clubPoolEntryBps)
        assertEquals(TournamentStartMode.SNG, lobby.config.startMode)
        assertEquals(TournamentEntryMode.FREEZEOUT, lobby.config.entryMode)
        assertEquals(BountyMode.NONE, lobby.config.bountyMode)
    }
}
