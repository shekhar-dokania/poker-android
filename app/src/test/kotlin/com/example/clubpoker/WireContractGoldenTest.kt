package com.example.clubpoker

import com.example.clubpoker.data.BlindSpeed
import com.example.clubpoker.data.BountyMode
import com.example.clubpoker.data.MiniJson
import com.example.clubpoker.data.PayoutScheme
import com.example.clubpoker.data.PokerApiClient
import com.example.clubpoker.data.RemoteConfig
import com.example.clubpoker.data.TournamentEntryMode
import com.example.clubpoker.data.TournamentEntryStatus
import com.example.clubpoker.data.TournamentStartMode
import com.example.clubpoker.data.TournamentStatus
import com.example.clubpoker.data.TournamentWsEvent
import com.example.clubpoker.data.optObjList
import com.example.clubpoker.data.optString
import com.example.clubpoker.data.parseMyStatsResponse
import com.example.clubpoker.data.parseRemoteConfig
import com.example.clubpoker.data.parseStatsCardCode
import com.example.clubpoker.data.parseTournamentLobbyResponse
import com.example.clubpoker.data.parseTournamentWsEvent
import com.example.clubpoker.proto.ActionKind
import com.example.clubpoker.proto.ActionRejectReason
import com.example.clubpoker.proto.GameVariant
import com.example.clubpoker.proto.PreActionKind
import com.example.clubpoker.proto.ProtoCodec
import com.example.clubpoker.proto.RitChoiceKind
import com.example.clubpoker.proto.RitDecisionKind
import com.example.clubpoker.proto.RitSeatChoice
import com.example.clubpoker.proto.SeatStatus
import com.example.clubpoker.proto.SeedCeremonyPhase
import com.example.clubpoker.proto.ServerPayload
import com.example.clubpoker.proto.SignalQuality
import com.example.clubpoker.proto.Street
import com.example.clubpoker.proto.TableDeltaKind
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.MessageDigest

/**
 * Layer 2 cross-repo wire contract verification against the standalone bundled
 * `contracts/v1/` goldens exported by `poker-backend` (`export_contract_goldens`).
 */
class WireContractGoldenTest {

    private companion object {
        const val GOLDEN_ROOT = "contracts/v1"
        const val FIXED_NOW_SECS = 1_766_500_000L
        const val FIXED_NOW_MS = FIXED_NOW_SECS * 1_000L
        const val FIXED_FAIRNESS_HASH =
            "a1b2c3d4e5f60718293a4b5c6d7e8f90a1b2c3d4e5f60718293a4b5c6d7e8f90"

        val EXPECTED_GOLDEN_PATHS = setOf(
            "proto/client_join_or_resume.bin",
            "proto/client_player_action.bin",
            "proto/client_chat_command.bin",
            "proto/server_table_snapshot_plo4_rit.bin",
            "proto/server_table_snapshot_plo5.bin",
            "proto/server_delta_deal_event.bin",
            "proto/server_delta_action_applied.bin",
            "proto/server_delta_rit_offer.bin",
            "proto/server_delta_double_board_award.bin",
            "proto/server_action_ack.bin",
            "proto/server_seed_ceremony.bin",
            "json/remote_config_default.json",
            "json/stats_me_free.json",
            "json/stats_me_pro.json",
            "json/tournament_lobby_member.json",
            "json/tournament_lobby_director.json",
            "json/notifications_inbox.json",
            "json/tournament_ws_events.json",
        )
    }

    private fun readGoldenBytes(relPath: String): ByteArray {
        val resourcePath = "$GOLDEN_ROOT/$relPath"
        val stream = javaClass.classLoader?.getResourceAsStream(resourcePath)
            ?: error("Missing bundled golden resource: $resourcePath")
        return stream.use { it.readBytes() }
    }

    private fun readGoldenText(relPath: String): String =
        readGoldenBytes(relPath).toString(Charsets.UTF_8)

    private fun sha256HexLower(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        val hex = CharArray(digest.size * 2)
        val alphabet = "0123456789abcdef"
        for (i in digest.indices) {
            val v = digest[i].toInt() and 0xFF
            hex[i * 2] = alphabet[v ushr 4]
            hex[i * 2 + 1] = alphabet[v and 0x0F]
        }
        return String(hex)
    }

    // =========================================================================
    // 1. Manifest Integrity
    // =========================================================================

    @Test
    fun manifestIntegrityMatchesAllBundledGoldens() {
        val manifest = MiniJson.parseObject(readGoldenText("manifest.json"))
        assertEquals(1L, (manifest["schema_version"] as Number).toLong())
        assertEquals(FIXED_NOW_SECS, (manifest["generated_at_secs"] as Number).toLong())

        val files = manifest.optObjList("files")
        assertEquals(EXPECTED_GOLDEN_PATHS.size, files.size)

        val seenPaths = mutableSetOf<String>()
        for (entry in files) {
            val relPath = entry.optString("path", "")
            val expectedBytes = (entry["bytes"] as Number).toInt()
            val expectedSha = entry.optString("sha256", "")
            assertTrue("Non-empty path required", relPath.isNotEmpty())
            assertTrue("Duplicate manifest path: $relPath", seenPaths.add(relPath))

            val actual = readGoldenBytes(relPath)
            assertEquals("Byte length mismatch for $relPath", expectedBytes, actual.size)
            assertEquals("SHA-256 mismatch for $relPath", expectedSha, sha256HexLower(actual))
        }
        assertEquals(EXPECTED_GOLDEN_PATHS, seenPaths)
    }

    // =========================================================================
    // 2. Protobuf v3 Server Envelope Goldens (7 frames)
    // =========================================================================

    @Test
    fun decodeServerTableSnapshotPlo4RitGolden() {
        val env = ProtoCodec.decodeServerEnvelope(readGoldenBytes("proto/server_table_snapshot_plo4_rit.bin"))
        assertEquals(55L, env.serverSeq)
        assertEquals(FIXED_NOW_MS, env.serverTimeMs)

        val snap = (env.payload as ServerPayload.Snapshot).snapshot
        assertEquals("tbl-7001", snap.tableId)
        assertEquals("PLO4 High Society", snap.tableName)
        assertEquals(GameVariant.PLO4, snap.variant)
        assertEquals(6, snap.maxSeats)
        assertEquals(25L, snap.smallBlind)
        assertEquals(50L, snap.bigBlind)
        assertEquals(10L, snap.ante)
        assertEquals(1001L, snap.handId)
        assertEquals(Street.RIT_CONSENT, snap.street)
        assertEquals(0, snap.dealerSeat)
        assertEquals(2, snap.actingSeat)
        assertEquals(18L, snap.turnToken)
        assertEquals(7_500, snap.turnRemainingMs)
        assertFalse(snap.isDisconnectGrace)
        assertFalse(snap.isPaused)
        assertFalse(snap.isDoubleBoard)
        assertEquals(listOf(12, 24, 36), snap.boardA.map { it.raw })
        assertTrue(snap.boardB.isEmpty())

        assertEquals(2, snap.pots.size)
        assertEquals(2_400L, snap.pots[0].amount)
        assertEquals(listOf(0, 2, 4), snap.pots[0].eligibleSeats)
        assertEquals(800L, snap.pots[1].amount)
        assertEquals(listOf(0, 2), snap.pots[1].eligibleSeats)

        assertEquals(2, snap.seats.size)
        val alice = snap.seats[0]
        assertEquals(0, alice.seat)
        assertEquals(101L, alice.userId)
        assertEquals("Alice", alice.displayName)
        assertEquals(0L, alice.stack)
        assertEquals(1_200L, alice.streetBet)
        assertEquals(SeatStatus.ALL_IN, alice.status)
        assertEquals(listOf(51, 50, 49, 48), alice.holeCards.map { it.raw })
        assertEquals(4, alice.holeCardCount)
        assertEquals(SignalQuality.GOOD, alice.signal)
        assertEquals(30_000, alice.timebankRemainingMs)
        assertFalse(alice.isStraddling)
        assertEquals("avatar_ace", alice.avatarId)
        assertEquals(6_150, alice.equityBps)
        assertEquals(3, alice.timebankChips)

        val bob = snap.seats[1]
        assertEquals(2, bob.seat)
        assertEquals(102L, bob.userId)
        assertEquals("Bob", bob.displayName)
        assertEquals(1_850L, bob.stack)
        assertEquals(1_200L, bob.streetBet)
        assertEquals(SeatStatus.ALL_IN, bob.status)
        assertTrue("Opponent hole cards must stay strictly redacted", bob.holeCards.isEmpty())
        assertEquals(4, bob.holeCardCount)
        assertEquals(SignalQuality.FAIR, bob.signal)
        assertEquals(15_000, bob.timebankRemainingMs)
        assertTrue(bob.isStraddling)
        assertEquals("avatar_king", bob.avatarId)
        assertEquals(3_850, bob.equityBps)
        assertEquals(2, bob.timebankChips)

        assertEquals(1_200L, snap.currentBet)
        assertEquals(2_400L, snap.minRaiseTo)
        assertEquals(listOf(201L, 202L), snap.waitlistUserIds)
        assertTrue(snap.ritOffered)
        assertEquals(6_200, snap.ritRemainingMs)
        assertFalse(snap.rabbitHuntAvailable)
        assertTrue(snap.allowUtgStraddle)
        assertTrue(snap.allowMississippiStraddle)
        assertFalse(snap.viewerStraddleOptIn)
        assertFalse(snap.isAllInRunout)
        assertEquals(0, snap.postHandRemainingMs)
        assertFalse(snap.isTimebankActive)
        assertFalse(snap.isRoe)
        assertTrue(snap.requireBuyinApproval)
        assertEquals(1, snap.pendingBuyinRequestCount)
        assertEquals(15_000, snap.timebankChipMs)
        assertEquals(PreActionKind.PRE_ACTION_CALL, snap.viewerPreAction)
        assertEquals(1_200L, snap.viewerPreActionAmount)
        assertEquals(FIXED_FAIRNESS_HASH, snap.fairnessHash)
        assertEquals(1_500L, snap.viewerRatholeMinBuyin)
        assertEquals(FIXED_NOW_MS + 1_800_000L, snap.viewerRatholeExpiresAtMs)
        assertEquals(FIXED_NOW_MS - 3_600_000L, snap.tableCreatedAtMs)
        assertEquals(
            listOf(
                RitSeatChoice(seat = 0, choice = RitChoiceKind.TWICE),
                RitSeatChoice(seat = 2, choice = RitChoiceKind.PENDING),
            ),
            snap.ritChoices,
        )
        assertEquals(RitDecisionKind.NONE, snap.ritDecision)
    }

    @Test
    fun decodeServerTableSnapshotPlo5Golden() {
        val env = ProtoCodec.decodeServerEnvelope(readGoldenBytes("proto/server_table_snapshot_plo5.bin"))
        assertEquals(62L, env.serverSeq)
        assertEquals(FIXED_NOW_MS + 7_000L, env.serverTimeMs)

        val snap = (env.payload as ServerPayload.Snapshot).snapshot
        assertEquals("tbl-7005", snap.tableId)
        assertEquals("PLO5 High Society", snap.tableName)
        assertEquals(GameVariant.PLO5, snap.variant)
        assertTrue(snap.variant.isOmaha)
        assertEquals(6, snap.maxSeats)
        assertEquals(25L, snap.smallBlind)
        assertEquals(50L, snap.bigBlind)
        assertEquals(0L, snap.ante)
        assertEquals(1004L, snap.handId)
        assertEquals(Street.FLOP, snap.street)
        assertEquals(0, snap.dealerSeat)
        assertEquals(2, snap.actingSeat)
        assertEquals(25L, snap.turnToken)
        assertEquals(15_000, snap.turnRemainingMs)
        assertEquals(listOf(12, 24, 36), snap.boardA.map { it.raw })
        assertTrue(snap.boardB.isEmpty())

        assertEquals(1, snap.pots.size)
        assertEquals(600L, snap.pots[0].amount)
        assertEquals(listOf(0, 2), snap.pots[0].eligibleSeats)

        assertEquals(2, snap.seats.size)
        val alice = snap.seats[0]
        assertEquals(0, alice.seat)
        assertEquals(101L, alice.userId)
        assertEquals("Alice", alice.displayName)
        assertEquals(4_700L, alice.stack)
        assertEquals(300L, alice.streetBet)
        assertEquals(SeatStatus.ACTIVE, alice.status)
        assertEquals(listOf(51, 50, 49, 48, 47), alice.holeCards.map { it.raw })
        assertEquals(5, alice.holeCardCount)

        val bob = snap.seats[1]
        assertEquals(2, bob.seat)
        assertEquals(102L, bob.userId)
        assertEquals("Bob", bob.displayName)
        assertEquals(4_700L, bob.stack)
        assertEquals(300L, bob.streetBet)
        assertEquals(SeatStatus.ACTIVE, bob.status)
        assertTrue("Opponent PLO5 hole cards must stay strictly redacted", bob.holeCards.isEmpty())
        assertEquals(5, bob.holeCardCount)

        assertEquals(300L, snap.currentBet)
        assertEquals(600L, snap.minRaiseTo)
        assertTrue(snap.allowUtgStraddle)
        assertFalse(snap.allowMississippiStraddle)
        assertFalse(snap.isRoe)
        assertEquals(FIXED_FAIRNESS_HASH, snap.fairnessHash)
    }

    @Test
    fun decodeServerDeltaDealEventGolden() {
        val env = ProtoCodec.decodeServerEnvelope(readGoldenBytes("proto/server_delta_deal_event.bin"))
        assertEquals(56L, env.serverSeq)
        assertEquals(FIXED_NOW_MS + 1_000L, env.serverTimeMs)

        val delta = (env.payload as ServerPayload.Delta).delta
        assertEquals(1002L, delta.handId)
        val deal = (delta.kind as TableDeltaKind.Deal).event
        assertEquals(Street.PREFLOP, deal.street)
        assertTrue(deal.boardACards.isEmpty())
        assertTrue(deal.boardBCards.isEmpty())
        assertEquals(listOf(51, 38, 25, 12), deal.viewerHoleCards.map { it.raw })
        assertEquals(1, deal.dealerSeat)
        assertEquals(3, deal.nextActorSeat)
        assertEquals(20_000, deal.turnRemainingMs)
        assertEquals(22L, deal.turnToken)
        assertFalse(deal.isBombPot)
        assertFalse(deal.isDoubleBoard)
        assertEquals(135L, deal.potTotal)
        assertEquals(FIXED_FAIRNESS_HASH, deal.fairnessHash)
    }

    @Test
    fun decodeServerDeltaActionAppliedGolden() {
        val env = ProtoCodec.decodeServerEnvelope(readGoldenBytes("proto/server_delta_action_applied.bin"))
        assertEquals(57L, env.serverSeq)
        assertEquals(FIXED_NOW_MS + 2_500L, env.serverTimeMs)

        val delta = (env.payload as ServerPayload.Delta).delta
        assertEquals(1002L, delta.handId)
        val action = (delta.kind as TableDeltaKind.Action).event
        assertEquals(3, action.seat)
        assertEquals(ActionKind.RAISE_TO, action.actionKind)
        assertEquals(175L, action.amount)
        assertEquals(4_825L, action.newStack)
        assertEquals(310L, action.potTotal)
        assertEquals(4, action.nextActorSeat)
        assertEquals(20_000, action.turnRemainingMs)
        assertFalse(action.isAutoAction)
    }

    @Test
    fun decodeServerDeltaRitOfferGolden() {
        val env = ProtoCodec.decodeServerEnvelope(readGoldenBytes("proto/server_delta_rit_offer.bin"))
        assertEquals(58L, env.serverSeq)
        assertEquals(FIXED_NOW_MS + 3_000L, env.serverTimeMs)

        val delta = (env.payload as ServerPayload.Delta).delta
        assertEquals(1002L, delta.handId)
        val offer = (delta.kind as TableDeltaKind.RitOffer).event
        assertEquals(8_000, offer.timeoutMs)
        assertEquals(listOf(0, 2), offer.eligibleSeats)
        assertTrue(offer.isResolved)
        assertTrue(offer.accepted)
        assertEquals(
            listOf(
                RitSeatChoice(seat = 0, choice = RitChoiceKind.TWICE),
                RitSeatChoice(seat = 2, choice = RitChoiceKind.TWICE),
            ),
            offer.choices,
        )
    }

    @Test
    fun decodeServerDeltaDoubleBoardAwardGolden() {
        val env = ProtoCodec.decodeServerEnvelope(readGoldenBytes("proto/server_delta_double_board_award.bin"))
        assertEquals(59L, env.serverSeq)
        assertEquals(FIXED_NOW_MS + 4_500L, env.serverTimeMs)

        val delta = (env.payload as ServerPayload.Delta).delta
        assertEquals(1002L, delta.handId)
        val award = (delta.kind as TableDeltaKind.Award).event
        assertEquals(4_000, award.postHandTimeoutMs)

        assertEquals(2, award.awards.size)
        val board0 = award.awards[0]
        assertEquals(0, board0.boardIndex)
        assertEquals(0, board0.potIndex)
        assertEquals(listOf(0), board0.winnerSeats)
        assertEquals(1_201L, board0.amountEach)
        assertEquals(0, board0.oddChipSeat)
        assertEquals("Full House, Aces full of Kings", board0.handDescription)
        assertEquals(listOf(51, 38, 25, 12, 37), board0.winningCards.map { it.raw })

        val board1 = award.awards[1]
        assertEquals(1, board1.boardIndex)
        assertEquals(0, board1.potIndex)
        assertEquals(listOf(2), board1.winnerSeats)
        assertEquals(1_200L, board1.amountEach)
        assertNull(board1.oddChipSeat)
        assertEquals("Nut Flush, Ace-high", board1.handDescription)
        assertEquals(listOf(49, 45, 42, 40, 39), board1.winningCards.map { it.raw })

        assertEquals(2, award.revealedHands.size)
        assertEquals(0, award.revealedHands[0].seat)
        assertEquals(listOf(51, 50, 49, 48), award.revealedHands[0].cards.map { it.raw })
        assertEquals(2, award.revealedHands[1].seat)
        assertEquals(listOf(47, 46, 45, 44), award.revealedHands[1].cards.map { it.raw })
    }

    @Test
    fun decodeServerActionAckGolden() {
        val env = ProtoCodec.decodeServerEnvelope(readGoldenBytes("proto/server_action_ack.bin"))
        assertEquals(60L, env.serverSeq)
        assertEquals(FIXED_NOW_MS + 5_000L, env.serverTimeMs)

        val ack = (env.payload as ServerPayload.Ack).ack
        assertEquals(2L, ack.clientMsgId)
        assertEquals(1001L, ack.handId)
        assertEquals(17L, ack.turnToken)
        assertTrue(ack.accepted)
        assertFalse(ack.duplicate)
        assertEquals(ActionRejectReason.NONE, ack.reason)
    }

    @Test
    fun decodeServerSeedCeremonyGolden() {
        val env = ProtoCodec.decodeServerEnvelope(readGoldenBytes("proto/server_seed_ceremony.bin"))
        assertEquals(61L, env.serverSeq)
        assertEquals(FIXED_NOW_MS + 6_000L, env.serverTimeMs)

        val ceremony = (env.payload as ServerPayload.SeedCeremony).event
        assertEquals(1003L, ceremony.handId)
        assertEquals(SeedCeremonyPhase.SEED_CEREMONY_REVEAL, ceremony.phase)
        assertArrayEquals(ByteArray(32) { 0xAB.toByte() }, ceremony.serverCommit)
        assertEquals(2, ceremony.clientCommits.size)
        assertEquals(0, ceremony.clientCommits[0].seat)
        assertArrayEquals(ByteArray(32) { 0x11.toByte() }, ceremony.clientCommits[0].clientCommit)
        assertEquals(2, ceremony.clientCommits[1].seat)
        assertArrayEquals(ByteArray(32) { 0x22.toByte() }, ceremony.clientCommits[1].clientCommit)
    }

    // =========================================================================
    // 3. Protobuf v3 Client Envelope Goldens (3 frames, exact byte equality)
    // =========================================================================

    @Test
    fun encodeClientJoinOrResumeMatchesGoldenByteForByte() {
        val expected = readGoldenBytes("proto/client_join_or_resume.bin")
        val actual = ProtoCodec.encodeJoinOrResume(
            clientMsgId = 1L,
            tableId = "tbl-7001",
            authJwt = "contract.golden.jwt",
            lastSeenServerSeq = 42L,
            takeOver = false,
            protocolVersion = 1,
        )
        assertArrayEquals(expected, actual)
    }

    @Test
    fun encodeClientPlayerActionMatchesGoldenByteForByte() {
        val expected = readGoldenBytes("proto/client_player_action.bin")
        val actual = ProtoCodec.encodePlayerAction(
            clientMsgId = 2L,
            handId = 1001L,
            turnToken = 17L,
            actionKind = ActionKind.RAISE_TO,
            amount = 600L,
        )
        assertArrayEquals(expected, actual)
    }

    @Test
    fun encodeClientChatCommandMatchesGoldenByteForByte() {
        val expected = readGoldenBytes("proto/client_chat_command.bin")
        val actual = ProtoCodec.encodeChatReaction(
            clientMsgId = 3L,
            reactionId = 4,
            targetSeat = 3,
        )
        assertArrayEquals(expected, actual)
    }

    // =========================================================================
    // 4. JSON Wire Contract Goldens (7 files)
    // =========================================================================

    @Test
    fun parseRemoteConfigDefaultGolden() {
        val cfg = parseRemoteConfig(readGoldenText("json/remote_config_default.json"))
        assertNotNull(cfg)
        cfg!!

        assertEquals(1, cfg.schemaVersion)
        assertEquals(1L, cfg.configVersion)
        assertEquals(60L, cfg.ttlSecs)
        assertFalse(cfg.maintenance.enabled)
        assertTrue(cfg.maintenance.allowActiveTables)
        assertFalse(cfg.auth.phoneEnabled)

        assertEquals(1, cfg.android.minSupportedBuild)
        assertEquals(42, cfg.android.recommendedBuild)
        assertEquals("1.0.37", cfg.android.minSupportedVersion)
        assertEquals("1.0.41", cfg.android.latestVersion)
        assertEquals("https://acekicker.app", cfg.urls.shareWebBaseUrl)
        assertEquals(listOf("NLH", "PLO4", "PLO5", "ROE"), cfg.quickSeat.variants)
        assertEquals(3, cfg.billing.packs.size)

        assertFalse(cfg.stats.enabled)
        assertTrue(cfg.stats.opponentHudEnabled)
        assertEquals(30, cfg.stats.minHandsForArchetype)
        assertEquals(100, cfg.stats.minHandsForReliable)
        assertEquals(7, cfg.stats.proTrialDays)
        assertEquals(200L, cfg.stats.creditPass24hCostCenti)
        assertEquals(500L, cfg.stats.creditPass7dCostCenti)
        assertEquals(1500L, cfg.stats.creditPass30dCostCenti)
        assertEquals("", cfg.stats.proMonthlySku)
        assertEquals("", cfg.stats.proAnnualSku)

        assertFalse(cfg.tournaments.enabled)
        assertEquals(90, cfg.tournaments.maxPlayers)
        assertEquals(10, cfg.tournaments.maxTablesPerTournament)

        assertFalse(cfg.tables.clubPoolEnabled)
        assertEquals(1000, cfg.tables.clubPoolMaxBps)
    }

    @Test
    fun parseStatsMeFreeAndProGoldens() {
        val free = parseMyStatsResponse(MiniJson.parseObject(readGoldenText("json/stats_me_free.json")))
        assertEquals(101L, free.userId)
        assertEquals("club", free.scopeKind)
        assertEquals(7L, free.clubId)
        assertEquals("all", free.variant)
        assertEquals("all", free.format)
        assertFalse(free.isPro)
        assertTrue(free.proLocked)
        assertEquals(40L, free.handsDealt)
        assertEquals("reliable", free.sampleConfidence)
        assertEquals("calling_station", free.archetype.key)
        assertEquals(72.5, free.basics.vpip, 0.001)
        assertEquals(42.5, free.basics.pfr, 0.001)
        assertEquals(85.0, free.basics.bbPer100, 0.001)
        assertEquals(0.8, free.basics.af!!, 0.001)
        assertEquals(35.4, free.basics.afq!!, 0.001)
        // Strict Free tier redaction
        assertNull(free.advanced)
        assertTrue(free.byPosition.isEmpty())
        assertTrue(free.byStack.isEmpty())
        assertNull(free.sizing)
        assertNull(free.profitSplit)
        assertTrue(free.leaks.isEmpty())
        assertTrue(free.showdowns.isEmpty())

        val pro = parseMyStatsResponse(MiniJson.parseObject(readGoldenText("json/stats_me_pro.json")))
        assertEquals(101L, pro.userId)
        assertTrue(pro.isPro)
        assertFalse(pro.proLocked)
        assertEquals(40L, pro.handsDealt)
        assertEquals("calling_station", pro.archetype.key)
        val adv = checkNotNull(pro.advanced)
        assertEquals(57.1, adv.atsPct!!, 0.001)
        assertEquals(20.0, adv.threebetPct!!, 0.001)
        assertEquals(54.5, adv.fourbetPct!!, 0.001)
        assertEquals(57.5, adv.sawFlopPct, 0.001)
        assertNull(adv.foldCbetFlopPct)
        assertNull(adv.ritAcceptPct)
        assertEquals(4, pro.byPosition.size)
        assertEquals(listOf("co", "btn", "sb", "bb"), pro.byPosition.map { it.position })
        assertEquals(2, pro.byStack.size)
        assertEquals(listOf("b60_100", "gt100"), pro.byStack.map { it.stackBucket })
        val sizing = checkNotNull(pro.sizing)
        assertEquals(15L, sizing.smallCnt)
        assertEquals(2L, sizing.medCnt)
        assertEquals(0L, sizing.largeCnt)
        assertEquals(0L, sizing.overbetCnt)
        val profitSplit = checkNotNull(pro.profitSplit)
        assertEquals(3400L, profitSplit.totalBbWonX100)
        assertEquals(-3200L, profitSplit.showdownBbWonX100)
        assertEquals(6600L, profitSplit.nonShowdownBbWonX100)
        assertEquals(2, pro.leaks.size)
        assertEquals("Passive preflop entry gap", pro.leaks[0].title)
        assertEquals(7, pro.showdowns.size)
        assertEquals(38659000631329L, pro.showdowns[0].handId)
        assertEquals(listOf("2d", "Ah"), pro.showdowns[0].holeCards)
        assertEquals(5, pro.showdowns[0].boardCards.size)
        for (sd in pro.showdowns) {
            for (code in sd.holeCards + sd.boardCards) {
                assertNotNull("Expected valid card code '$code'", parseStatsCardCode(code))
            }
        }
    }

    @Test
    fun parseTournamentLobbyMemberAndDirectorGoldens() {
        val member = parseTournamentLobbyResponse(readGoldenText("json/tournament_lobby_member.json"))
        assertEquals(1L, member.id)
        assertEquals(7L, member.clubId)
        assertEquals("Friday Night PKO Championship", member.name)
        assertEquals(TournamentStatus.REGISTERING, member.status)
        assertFalse(member.isDirector)
        assertEquals("ACEKICK1", member.inviteCode)
        assertTrue(member.allowGuestLink)
        assertEquals(TournamentStartMode.SNG, member.config.startMode)
        assertEquals(TournamentEntryMode.REENTRY, member.config.entryMode)
        assertEquals(BountyMode.PROGRESSIVE, member.config.bountyMode)
        assertEquals(BlindSpeed.REGULAR, member.config.blindSpeed)
        assertEquals(PayoutScheme.Top3, member.config.payoutScheme)
        assertEquals(23, member.blindLevels.size)
        assertEquals(600_000L, member.levelRemainingMs)
        assertEquals(50L, member.currentBlinds.smallBlind)
        assertEquals(100L, member.currentBlinds.bigBlind)
        assertEquals(750L, member.prizePoolChips)
        assertEquals(200L, member.bountyPoolChips)
        assertEquals(listOf(750L), member.payouts)
        // Strict member privacy: no Club Pool, no total collected, no pending entries, no admin events
        assertNull(member.clubPoolChips)
        assertNull(member.config.clubPoolEntryBps)
        assertNull(member.totalBuyinCollected)
        assertEquals(1, member.standings.size)
        assertEquals("Alice", member.standings[0].displayName)
        assertTrue(member.standings.none { it.status == TournamentEntryStatus.PENDING })
        assertEquals(2, member.events.size)
        assertTrue(member.events.none { it.kind == "ENTRY_PENDING" })

        val director = parseTournamentLobbyResponse(readGoldenText("json/tournament_lobby_director.json"))
        assertEquals(1L, director.id)
        assertTrue(director.isDirector)
        assertEquals(50L, director.clubPoolChips)
        assertEquals(500, director.config.clubPoolEntryBps)
        assertEquals(1_000L, director.totalBuyinCollected)
        assertEquals(2, director.standings.size)
        val pendingStanding = director.standings.firstOrNull { it.status == TournamentEntryStatus.PENDING }
        assertNotNull(pendingStanding)
        assertEquals(102L, pendingStanding!!.userId)
        assertEquals("Bob", pendingStanding.displayName)
        assertEquals(3, director.events.size)
        assertTrue(director.events.any { it.kind == "ENTRY_PENDING" })
    }

    @Test
    fun parseNotificationsInboxGolden() {
        val inbox = PokerApiClient.parseNotificationsResponse(readGoldenText("json/notifications_inbox.json"))
        assertEquals(2, inbox.unreadCount)
        assertEquals(1, inbox.actionRequiredCount)
        assertEquals(3, inbox.notifications.size)

        val fyi = inbox.notifications[0]
        assertEquals(3L, fyi.notificationId)
        assertEquals("CLUB_TABLE_STARTED", fyi.kind)
        assertEquals(7L, fyi.clubId)
        assertEquals(9001L, fyi.tableId)
        assertFalse(fyi.isRead)
        assertFalse(fyi.actionRequired)
        assertNull(fyi.resolvedAtSecs)
        assertNull(fyi.resolutionLabel)

        val approved = inbox.notifications[1]
        assertEquals(2L, approved.notificationId)
        assertEquals("TABLE_BUYIN_REQUEST", approved.kind)
        assertEquals(9001L, approved.tableId)
        assertTrue(approved.isRead)
        assertTrue(approved.actionRequired)
        assertEquals(1766499880L, approved.resolvedAtSecs)
        assertEquals("Approved", approved.resolutionLabel)
        assertEquals(101L, approved.applicantUserId)

        val joinReq = inbox.notifications[2]
        assertEquals(1L, joinReq.notificationId)
        assertEquals("CLUB_JOIN_REQUEST", joinReq.kind)
        assertNull(joinReq.tableId)
        assertFalse(joinReq.isRead)
        assertTrue(joinReq.actionRequired)
        assertNull(joinReq.resolvedAtSecs)
        assertNull(joinReq.resolutionLabel)
        assertEquals(203L, joinReq.applicantUserId)
    }

    @Test
    fun parseAllSevenTournamentWsEventsGolden() {
        val rawArray = MiniJson.parseArray(readGoldenText("json/tournament_ws_events.json"))
        assertEquals(7, rawArray.size)

        val parsed = rawArray.mapIndexed { idx, item ->
            val env = parseTournamentWsEvent(MiniJson.stringify(item))
            assertNotNull("Expected tournament WS event at index $idx to decode", env)
            env!!
        }

        assertEquals(listOf(1L, 2L, 3L, 4L, 5L, 6L, 7L), parsed.map { it.serverSeq })
        assertTrue(parsed.all { it.tournamentId == 42L })

        val hud = parsed[0].event as TournamentWsEvent.HudUpdate
        assertEquals(TournamentStatus.RUNNING, hud.status)
        assertEquals(3, hud.currentLevel)
        assertEquals(2, hud.currentLevelIdx)
        assertFalse(hud.isBreak)
        assertEquals(100L, hud.smallBlind)
        assertEquals(200L, hud.bigBlind)
        assertEquals(200L, hud.ante)
        assertTrue(hud.bigBlindAnte)
        assertEquals(150L, hud.nextSmallBlind)
        assertEquals(300L, hud.nextBigBlind)
        assertEquals(300L, hud.nextAnte)
        assertEquals(true, hud.nextBigBlindAnte)
        assertEquals(420_000L, hud.levelRemainingMs)
        assertEquals(14, hud.playersRemaining)
        assertEquals(18, hud.totalEntries)
        assertEquals(2, hud.activeTables)
        assertEquals(12_857L, hud.avgStack)
        assertEquals(13_500L, hud.prizePoolChips)
        assertFalse(hud.lateRegClosed)
        assertFalse(hud.handForHand)
        assertEquals(3, hud.paidPlaces)
        assertEquals(2, hud.pendingEntries)

        val moved = parsed[1].event as TournamentWsEvent.TableMoved
        assertEquals(104L, moved.userId)
        assertEquals(9102L, moved.fromTableId)
        assertEquals(5, moved.fromSeat)
        assertEquals(9101L, moved.toTableId)
        assertEquals(1, moved.toTableNumber)
        assertEquals(7, moved.toSeat)
        assertEquals(9450L, moved.stackChips)
        assertFalse(moved.isFinalTable)
        assertEquals("balance", moved.reason)

        val breakStart = parsed[2].event as TournamentWsEvent.BreakStarted
        assertEquals(300L, breakStart.durationSecs)
        assertEquals(300_000L, breakStart.remainingMs)
        assertFalse(breakStart.manual)
        assertEquals("5-minute break.", breakStart.message)

        val breakEnd = parsed[3].event as TournamentWsEvent.BreakEnded
        assertEquals(4, breakEnd.currentLevel)
        assertEquals(150L, breakEnd.smallBlind)
        assertEquals(300L, breakEnd.bigBlind)
        assertEquals(300L, breakEnd.ante)
        assertTrue(breakEnd.bigBlindAnte)

        val ann = parsed[4].event as TournamentWsEvent.Announcement
        assertEquals("Final table starts in 2 minutes.", ann.message)
        assertEquals(1L, ann.actorUserId)

        val elim = parsed[5].event as TournamentWsEvent.Eliminated
        assertEquals(109L, elim.userId)
        assertEquals("Dave", elim.displayName)
        assertEquals(9101L, elim.tableId)
        assertEquals(3, elim.seat)
        assertEquals(4, elim.finishRank)
        assertEquals(listOf(101L), elim.eliminatedBy)
        assertEquals(100L, elim.bountyLockedChips)
        assertEquals(100L, elim.bountyHeadAddedChips)
        assertEquals(3, elim.playersRemaining)
        assertFalse(elim.canReenter)

        val fin = parsed[6].event as TournamentWsEvent.Finished
        assertEquals(101L, fin.winnerUserId)
        assertEquals("Alice", fin.winnerDisplayName)
        assertEquals(6750L, fin.winnerPayoutChips)
        assertEquals(1100L, fin.winnerBountiesWonChips)
        assertEquals(13500L, fin.prizePoolChips)
        assertEquals(18, fin.totalEntries)
    }

    // =========================================================================
    // 5. Mixed-Version N-1 / N+1 JSON Compatibility Tests (P1 #10)
    // =========================================================================

    @Test
    fun remoteConfigDecodesOlderNMinus1AndNewerNPlus1Payloads() {
        // N-1: minimal payload missing optional feature sections and fields
        val nMinus1 = """{"schema_version": 1}"""
        val oldCfg = parseRemoteConfig(nMinus1)
        assertNotNull(oldCfg)
        oldCfg!!
        val defaults = RemoteConfig.DEFAULT
        assertEquals(defaults.configVersion, oldCfg.configVersion)
        assertEquals(defaults.ttlSecs, oldCfg.ttlSecs)
        assertEquals(defaults.maintenance.enabled, oldCfg.maintenance.enabled)
        assertEquals(defaults.quickSeat.enabled, oldCfg.quickSeat.enabled)
        assertEquals(defaults.tables.clubPoolEnabled, oldCfg.tables.clubPoolEnabled)
        assertEquals(defaults.tournaments.enabled, oldCfg.tournaments.enabled)
        assertEquals(defaults.stats.enabled, oldCfg.stats.enabled)
        assertEquals(defaults.stats.opponentHudEnabled, oldCfg.stats.opponentHudEnabled)
        assertEquals(defaults.limits.ws.heartbeatIntervalMs, oldCfg.limits.ws.heartbeatIntervalMs)
        assertTrue(oldCfg.auth.phoneEnabled)

        // N+1: golden payload augmented with unknown top-level and nested extra fields
        val root = MiniJson.parseObject(readGoldenText("json/remote_config_default.json")).toMutableMap()
        root["future_flag"] = true
        root["future_section"] = mapOf("nested" to listOf(1, 2, 3), "label" to "v2")
        val statsObj = (root["stats"] as Map<*, *>).entries.associate { it.key.toString() to it.value }.toMutableMap()
        statsObj["future_stats_metric"] = "enabled"
        root["stats"] = statsObj
        val tournObj = (root["tournaments"] as Map<*, *>).entries.associate { it.key.toString() to it.value }.toMutableMap()
        tournObj["future_scheduler_mode"] = "turbo_v2"
        root["tournaments"] = tournObj

        val newCfg = parseRemoteConfig(MiniJson.stringify(root))
        assertNotNull(newCfg)
        newCfg!!
        assertEquals(1, newCfg.schemaVersion)
        assertEquals(1L, newCfg.configVersion)
        assertFalse(newCfg.stats.enabled)
        assertTrue(newCfg.stats.opponentHudEnabled)
        assertFalse(newCfg.tournaments.enabled)
        assertEquals(90, newCfg.tournaments.maxPlayers)
        assertFalse(newCfg.auth.phoneEnabled)
    }

    @Test
    fun tournamentLobbyDecodesOlderNMinus1AndNewerNPlus1Payloads() {
        // N-1: minimal payload missing optional blocks & arrays
        val nMinus1 = """{"id": 99, "name": "Legacy Sit & Go", "status": "registering"}"""
        val oldLobby = parseTournamentLobbyResponse(nMinus1)
        assertEquals(99L, oldLobby.id)
        assertEquals(0L, oldLobby.clubId)
        assertEquals("Legacy Sit & Go", oldLobby.name)
        assertEquals(TournamentStatus.REGISTERING, oldLobby.status)
        assertFalse(oldLobby.isDirector)
        assertFalse(oldLobby.lateRegClosed)
        assertNull(oldLobby.nextBlinds)
        assertNull(oldLobby.clubPoolChips)
        assertNull(oldLobby.totalBuyinCollected)
        assertTrue(oldLobby.blindLevels.isEmpty())
        assertTrue(oldLobby.standings.isEmpty())
        assertTrue(oldLobby.tables.isEmpty())
        assertTrue(oldLobby.events.isEmpty())
        assertTrue(oldLobby.currentBlinds.bigBlindAnte)
        assertFalse(oldLobby.currentBlinds.isBreak)

        // N+1: golden member payload augmented with unknown extra fields
        val root = MiniJson.parseObject(readGoldenText("json/tournament_lobby_member.json")).toMutableMap()
        root["future_satellite_id"] = 4242L
        root["future_metadata"] = mapOf("theme" to "neon", "tiers" to listOf("gold", "platinum"))
        val cfgObj = (root["config"] as Map<*, *>).entries.associate { it.key.toString() to it.value }.toMutableMap()
        cfgObj["future_dynamic_clock"] = true
        root["config"] = cfgObj
        val curBlinds = (root["current_blinds"] as Map<*, *>).entries.associate { it.key.toString() to it.value }.toMutableMap()
        curBlinds["future_button_ante"] = 25L
        root["current_blinds"] = curBlinds

        val newLobby = parseTournamentLobbyResponse(MiniJson.stringify(root))
        assertEquals(1L, newLobby.id)
        assertEquals("Friday Night PKO Championship", newLobby.name)
        assertEquals(TournamentStatus.REGISTERING, newLobby.status)
        assertFalse(newLobby.isDirector)
        assertNull(newLobby.clubPoolChips)
        assertEquals(750L, newLobby.prizePoolChips)
    }

    @Test
    fun myStatsResponseDecodesOlderNMinus1AndNewerNPlus1Payloads() {
        // N-1: minimal payload missing optional sections
        val nMinus1 = MiniJson.parseObject("""{"user_id": 505}""")
        val oldStats = parseMyStatsResponse(nMinus1)
        assertEquals(505L, oldStats.userId)
        assertEquals("global_self", oldStats.scopeKind)
        assertNull(oldStats.clubId)
        assertEquals("all", oldStats.variant)
        assertEquals("all", oldStats.format)
        assertFalse(oldStats.isPro)
        assertTrue(oldStats.proLocked)
        assertEquals(0L, oldStats.handsDealt)
        assertEquals("low", oldStats.sampleConfidence)
        assertEquals("unknown", oldStats.archetype.key)
        assertNull(oldStats.advanced)
        assertTrue(oldStats.byPosition.isEmpty())
        assertTrue(oldStats.byStack.isEmpty())
        assertNull(oldStats.sizing)
        assertNull(oldStats.profitSplit)
        assertTrue(oldStats.leaks.isEmpty())
        assertTrue(oldStats.showdowns.isEmpty())

        // N+1: golden pro payload augmented with unknown extra fields
        val root = MiniJson.parseObject(readGoldenText("json/stats_me_pro.json")).toMutableMap()
        root["future_ai_coach"] = mapOf("enabled" to true, "version" to 2)
        val basicsObj = (root["basics"] as Map<*, *>).entries.associate { it.key.toString() to it.value }.toMutableMap()
        basicsObj["future_vpip_trend"] = 1.25
        root["basics"] = basicsObj
        val tourneyObj = (root["tournament_career"] as Map<*, *>).entries.associate { it.key.toString() to it.value }.toMutableMap()
        tourneyObj["future_final_tables"] = 3
        root["tournament_career"] = tourneyObj

        val newStats = parseMyStatsResponse(root)
        assertEquals(101L, newStats.userId)
        assertTrue(newStats.isPro)
        assertFalse(newStats.proLocked)
        assertEquals(40L, newStats.handsDealt)
        assertNotNull(newStats.advanced)
        assertEquals(7, newStats.showdowns.size)
    }

    @Test
    fun activeTableSummaryDecodesOlderNMinus1AndNewerNPlus1Payloads() {
        // N-1: minimal table entry with missing optional fields
        val nMinus1 = """{"tables": [{"table_id": 77}]}"""
        val oldList = PokerApiClient.parseActiveTablesResponse(nMinus1)
        assertEquals(1, oldList.size)
        val oldTable = oldList[0]
        assertEquals(77L, oldTable.tableId)
        assertNull(oldTable.roomCode)
        assertEquals("Table", oldTable.tableName)
        assertEquals("Nlh", oldTable.variant)
        assertEquals(10L, oldTable.smallBlind)
        assertEquals(20L, oldTable.bigBlind)
        assertEquals(400L, oldTable.minBuyin)
        assertEquals(2000L, oldTable.maxBuyin)
        assertEquals(6, oldTable.maxSeats)
        assertEquals(0, oldTable.seatedPlayers)
        assertNull(oldTable.clubId)
        assertNull(oldTable.clubName)
        assertFalse(oldTable.canTerminate)
        assertFalse(oldTable.terminating)
        assertFalse(oldTable.isHeroSeated)
        assertFalse(oldTable.isHeroTurn)
        assertFalse(oldTable.isQuickSeat)
        assertNull(oldTable.tournamentId)
        assertNull(oldTable.tournamentName)

        // N+1: full entry with unknown extra root and table fields
        val nPlus1 = """
            {
              "future_cursor": "abc123",
              "tables": [
                {
                  "table_id": 88,
                  "room_code": "KICK88",
                  "table_name": "Weekend PLO",
                  "variant": "PLO4",
                  "small_blind": 25,
                  "big_blind": 50,
                  "min_buyin": 1000,
                  "max_buyin": 5000,
                  "max_seats": 9,
                  "seated_players": 5,
                  "club_id": 7,
                  "club_name": "Ace Club",
                  "can_terminate": true,
                  "terminating": false,
                  "is_hero_seated": true,
                  "is_hero_turn": true,
                  "is_quick_seat": false,
                  "tournament_id": 42,
                  "tournament_name": "Sunday Cup",
                  "future_theme_id": "emerald_v2",
                  "future_badges": ["hot", "deep"]
                }
              ]
            }
        """.trimIndent()
        val newList = PokerApiClient.parseActiveTablesResponse(nPlus1)
        assertEquals(1, newList.size)
        val newTable = newList[0]
        assertEquals(88L, newTable.tableId)
        assertEquals("KICK88", newTable.roomCode)
        assertEquals("Weekend PLO", newTable.tableName)
        assertEquals("PLO4", newTable.variant)
        assertEquals(25L, newTable.smallBlind)
        assertEquals(50L, newTable.bigBlind)
        assertEquals(1000L, newTable.minBuyin)
        assertEquals(5000L, newTable.maxBuyin)
        assertEquals(9, newTable.maxSeats)
        assertEquals(5, newTable.seatedPlayers)
        assertEquals(7L, newTable.clubId)
        assertEquals("Ace Club", newTable.clubName)
        assertTrue(newTable.canTerminate)
        assertFalse(newTable.terminating)
        assertTrue(newTable.isHeroSeated)
        assertTrue(newTable.isHeroTurn)
        assertFalse(newTable.isQuickSeat)
        assertEquals(42L, newTable.tournamentId)
        assertEquals("Sunday Cup", newTable.tournamentName)
    }
}
