package com.example.clubpoker.proto

import java.io.ByteArrayOutputStream

/**
 * Full Protobuf v3 wire-format encoder/decoder matching `crates/poker-proto/src/schema.rs`.
 */
object ProtoCodec {
    private const val WIRE_VARINT = 0
    private const val WIRE_64 = 1
    private const val WIRE_LEN = 2
    private const val WIRE_32 = 5

    // =========================================================================
    // Low-level Writer
    // =========================================================================

    private fun writeVarint(out: ByteArrayOutputStream, value: Long) {
        var v = value
        while ((v and 0x7FL.inv()) != 0L) {
            out.write(((v and 0x7F) or 0x80).toInt())
            v = v ushr 7
        }
        out.write((v and 0x7F).toInt())
    }

    private fun writeTag(out: ByteArrayOutputStream, field: Int, wireType: Int) {
        writeVarint(out, ((field shl 3) or wireType).toLong())
    }

    private fun writeString(out: ByteArrayOutputStream, field: Int, value: String, always: Boolean = false) {
        if (!always && value.isEmpty()) return
        val bytes = value.toByteArray(Charsets.UTF_8)
        writeTag(out, field, WIRE_LEN)
        writeVarint(out, bytes.size.toLong())
        out.write(bytes)
    }

    private fun writeBytes(out: ByteArrayOutputStream, field: Int, value: ByteArray, always: Boolean = false) {
        if (!always && value.isEmpty()) return
        writeTag(out, field, WIRE_LEN)
        writeVarint(out, value.size.toLong())
        out.write(value)
    }

    private fun writeUInt64(out: ByteArrayOutputStream, field: Int, value: Long, always: Boolean = false) {
        if (!always && value == 0L) return
        writeTag(out, field, WIRE_VARINT)
        writeVarint(out, value)
    }

    private fun writeSInt64(out: ByteArrayOutputStream, field: Int, value: Long, always: Boolean = false) {
        if (!always && value == 0L) return
        val zigzag = (value shl 1) xor (value shr 63)
        writeTag(out, field, WIRE_VARINT)
        writeVarint(out, zigzag)
    }

    private fun writeUInt32(out: ByteArrayOutputStream, field: Int, value: Int, always: Boolean = false) {
        if (!always && value == 0) return
        writeTag(out, field, WIRE_VARINT)
        writeVarint(out, value.toLong() and 0xFFFFFFFFL)
    }

    private fun writeBool(out: ByteArrayOutputStream, field: Int, value: Boolean, always: Boolean = false) {
        if (!always && !value) return
        writeTag(out, field, WIRE_VARINT)
        out.write(if (value) 1 else 0)
    }

    private fun writeMessage(out: ByteArrayOutputStream, field: Int, payload: ByteArray) {
        writeTag(out, field, WIRE_LEN)
        writeVarint(out, payload.size.toLong())
        out.write(payload)
    }

    private fun wrapClientEnvelope(clientMsgId: Long, payloadField: Int, payloadBytes: ByteArray): ByteArray =
        ByteArrayOutputStream().apply {
            writeUInt64(this, 1, clientMsgId)
            writeMessage(this, payloadField, payloadBytes)
        }.toByteArray()

    // =========================================================================
    // ClientEnvelope Encoders
    // =========================================================================

    fun encodeJoinOrResume(
        clientMsgId: Long,
        tableId: String,
        authJwt: String,
        lastSeenServerSeq: Long = 0L,
        takeOver: Boolean = true,
        protocolVersion: Int = 1,
    ): ByteArray {
        val join = ByteArrayOutputStream().apply {
            writeString(this, 1, tableId)
            writeString(this, 2, authJwt)
            writeUInt64(this, 3, lastSeenServerSeq)
            writeBool(this, 4, takeOver)
            writeUInt32(this, 5, protocolVersion)
        }.toByteArray()
        return wrapClientEnvelope(clientMsgId, 2, join)
    }

    fun encodePlayerAction(
        clientMsgId: Long,
        handId: Long,
        turnToken: Long,
        actionKind: ActionKind,
        amount: Long = 0L,
    ): ByteArray {
        val body = ByteArrayOutputStream().apply {
            writeUInt64(this, 1, handId)
            writeUInt64(this, 2, turnToken)
            writeUInt32(this, 3, actionKind.wire)
            writeUInt64(this, 4, amount)
        }.toByteArray()
        return wrapClientEnvelope(clientMsgId, 3, body)
    }

    fun encodeRitResponse(clientMsgId: Long, handId: Long, accept: Boolean): ByteArray {
        val body = ByteArrayOutputStream().apply {
            writeUInt64(this, 1, handId)
            writeBool(this, 2, accept)
        }.toByteArray()
        return wrapClientEnvelope(clientMsgId, 4, body)
    }

    fun encodeShowCards(
        clientMsgId: Long,
        handId: Long,
        mask: ShowMask,
        customMask: Int = 0,
    ): ByteArray {
        val body = ByteArrayOutputStream().apply {
            writeUInt64(this, 1, handId)
            writeUInt32(this, 2, mask.wire)
            writeUInt32(this, 3, customMask)
        }.toByteArray()
        return wrapClientEnvelope(clientMsgId, 5, body)
    }

    fun encodeRabbitHunt(clientMsgId: Long, handId: Long): ByteArray {
        val body = ByteArrayOutputStream().apply {
            writeUInt64(this, 1, handId)
        }.toByteArray()
        return wrapClientEnvelope(clientMsgId, 6, body)
    }

    fun encodeAckSeq(clientMsgId: Long, lastReceivedServerSeq: Long): ByteArray {
        val body = ByteArrayOutputStream().apply {
            writeUInt64(this, 1, lastReceivedServerSeq)
        }.toByteArray()
        return wrapClientEnvelope(clientMsgId, 7, body)
    }

    fun encodePing(clientMsgId: Long, clientTsMs: Long): ByteArray {
        val body = ByteArrayOutputStream().apply {
            writeUInt64(this, 1, clientTsMs)
        }.toByteArray()
        return wrapClientEnvelope(clientMsgId, 8, body)
    }

    fun encodeFloorCommand(clientMsgId: Long, command: FloorCommand): ByteArray {
        val floor = ByteArrayOutputStream()
        when (command) {
            is FloorCommand.ApproveBuyIn -> {
                val body = ByteArrayOutputStream().apply {
                    writeString(this, 1, command.requestId)
                    writeUInt64(this, 2, command.userId)
                    writeUInt64(this, 3, command.amount)
                    writeBool(this, 4, command.approved)
                }.toByteArray()
                writeMessage(floor, 1, body)
            }
            is FloorCommand.PauseTable -> {
                val body = ByteArrayOutputStream().apply {
                    writeBool(this, 1, command.paused)
                    writeString(this, 2, command.reason)
                }.toByteArray()
                writeMessage(floor, 2, body)
            }
            is FloorCommand.QueueBombPot -> {
                val body = ByteArrayOutputStream().apply {
                    writeUInt64(this, 1, command.ante)
                    writeBool(this, 2, command.doubleBoard)
                }.toByteArray()
                writeMessage(floor, 3, body)
            }
            is FloorCommand.KickPlayer -> {
                val body = ByteArrayOutputStream().apply {
                    writeUInt64(this, 1, command.userId)
                    writeUInt32(this, 2, command.seat.coerceAtLeast(0))
                    writeBool(this, 3, command.banFromClub)
                    writeString(this, 4, command.reason)
                }.toByteArray()
                writeMessage(floor, 4, body)
            }
            is FloorCommand.ForceSitOut -> {
                val body = ByteArrayOutputStream().apply {
                    writeUInt64(this, 1, command.userId)
                    writeUInt32(this, 2, command.seat.coerceAtLeast(0))
                }.toByteArray()
                writeMessage(floor, 5, body)
            }
            is FloorCommand.AdjustStackCmd -> {
                val body = ByteArrayOutputStream().apply {
                    writeUInt32(this, 1, command.seat.coerceAtLeast(0))
                    writeSInt64(this, 2, command.delta)
                    writeString(this, 3, command.reason)
                }.toByteArray()
                writeMessage(floor, 6, body)
            }
        }
        return wrapClientEnvelope(clientMsgId, 9, floor.toByteArray())
    }

    fun encodeFloorPause(clientMsgId: Long, paused: Boolean, reason: String): ByteArray =
        encodeFloorCommand(clientMsgId, FloorCommand.PauseTable(paused = paused, reason = reason))

    fun encodeFloorBombPot(clientMsgId: Long, ante: Long, doubleBoard: Boolean): ByteArray =
        encodeFloorCommand(clientMsgId, FloorCommand.QueueBombPot(ante = ante, doubleBoard = doubleBoard))

    fun encodeFloorApproveBuyIn(
        clientMsgId: Long,
        requestId: String,
        userId: Long,
        amount: Long,
        approved: Boolean,
    ): ByteArray = encodeFloorCommand(
        clientMsgId,
        FloorCommand.ApproveBuyIn(requestId = requestId, userId = userId, amount = amount, approved = approved),
    )

    fun encodeFloorKick(
        clientMsgId: Long,
        userId: Long,
        seat: Int,
        banFromClub: Boolean = false,
        reason: String = "",
    ): ByteArray = encodeFloorCommand(
        clientMsgId,
        FloorCommand.KickPlayer(userId = userId, seat = seat, banFromClub = banFromClub, reason = reason),
    )

    fun encodeFloorForceSitOut(
        clientMsgId: Long,
        userId: Long,
        seat: Int,
    ): ByteArray = encodeFloorCommand(
        clientMsgId,
        FloorCommand.ForceSitOut(userId = userId, seat = seat),
    )

    fun encodeFloorAdjustStack(
        clientMsgId: Long,
        seat: Int,
        delta: Long,
        reason: String = "",
    ): ByteArray = encodeFloorCommand(
        clientMsgId,
        FloorCommand.AdjustStackCmd(seat = seat, delta = delta, reason = reason),
    )

    fun encodeChatText(clientMsgId: Long, text: String): ByteArray {
        val chat = ByteArrayOutputStream().apply {
            writeString(this, 1, text, always = true)
        }.toByteArray()
        return wrapClientEnvelope(clientMsgId, 10, chat)
    }

    fun encodeChatReaction(clientMsgId: Long, reactionId: Int, targetSeat: Int? = null): ByteArray {
        val chat = ByteArrayOutputStream().apply {
            writeUInt32(this, 2, reactionId, always = true)
            if (targetSeat != null) writeUInt32(this, 3, targetSeat, always = true)
        }.toByteArray()
        return wrapClientEnvelope(clientMsgId, 10, chat)
    }

    fun encodeActivateTimebank(clientMsgId: Long, handId: Long, turnToken: Long): ByteArray {
        val body = ByteArrayOutputStream().apply {
            writeUInt64(this, 1, handId)
            writeUInt64(this, 2, turnToken)
        }.toByteArray()
        return wrapClientEnvelope(clientMsgId, 11, body)
    }

    fun encodeSetPreAction(
        clientMsgId: Long,
        handId: Long,
        kind: PreActionKind,
        expectedBet: Long = 0L,
    ): ByteArray {
        val body = ByteArrayOutputStream().apply {
            writeUInt64(this, 1, handId)
            writeUInt32(this, 2, kind.wire)
            writeUInt64(this, 3, expectedBet)
        }.toByteArray()
        return wrapClientEnvelope(clientMsgId, 12, body)
    }

    fun encodeSeedCommit(
        clientMsgId: Long,
        handId: Long,
        clientCommit: ByteArray,
    ): ByteArray {
        val body = ByteArrayOutputStream().apply {
            writeUInt64(this, 1, handId)
            writeBytes(this, 2, clientCommit)
        }.toByteArray()
        return wrapClientEnvelope(clientMsgId, 13, body)
    }

    fun encodeSeedReveal(
        clientMsgId: Long,
        handId: Long,
        clientSecret: ByteArray,
    ): ByteArray {
        val body = ByteArrayOutputStream().apply {
            writeUInt64(this, 1, handId)
            writeBytes(this, 2, clientSecret)
        }.toByteArray()
        return wrapClientEnvelope(clientMsgId, 14, body)
    }

    internal fun decodeSeedCommitEnvelope(bytes: ByteArray): Pair<Long, SeedCommitCmd> {
        val r = Reader(bytes)
        var clientMsgId = 0L
        var handId = 0L
        var commit = ByteArray(0)
        r.forEachField { field, _ ->
            when (field) {
                1 -> { clientMsgId = r.readVarint(); true }
                13 -> {
                    val sub = r.readSubReader()
                    sub.forEachField { f, _ ->
                        when (f) {
                            1 -> { handId = sub.readVarint(); true }
                            2 -> { commit = sub.readBytes(); true }
                            else -> false
                        }
                    }
                    true
                }
                else -> false
            }
        }
        return clientMsgId to SeedCommitCmd(handId = handId, clientCommit = commit)
    }

    internal fun decodeSeedRevealEnvelope(bytes: ByteArray): Pair<Long, SeedRevealCmd> {
        val r = Reader(bytes)
        var clientMsgId = 0L
        var handId = 0L
        var secret = ByteArray(0)
        r.forEachField { field, _ ->
            when (field) {
                1 -> { clientMsgId = r.readVarint(); true }
                14 -> {
                    val sub = r.readSubReader()
                    sub.forEachField { f, _ ->
                        when (f) {
                            1 -> { handId = sub.readVarint(); true }
                            2 -> { secret = sub.readBytes(); true }
                            else -> false
                        }
                    }
                    true
                }
                else -> false
            }
        }
        return clientMsgId to SeedRevealCmd(handId = handId, clientSecret = secret)
    }

    internal fun decodeSetPreActionEnvelope(bytes: ByteArray): Pair<Long, SetPreActionCmd> {
        val r = Reader(bytes)
        var clientMsgId = 0L
        var cmd = SetPreActionCmd()
        r.forEachField { field, _ ->
            when (field) {
                1 -> { clientMsgId = r.readVarint(); true }
                12 -> {
                    val sub = r.readSubReader()
                    var handId = 0L
                    var kind = PreActionKind.PRE_ACTION_NONE
                    var expectedBet = 0L
                    sub.forEachField { f, _ ->
                        when (f) {
                            1 -> { handId = sub.readVarint(); true }
                            2 -> { kind = PreActionKind.fromWire(sub.readVarint().toInt()); true }
                            3 -> { expectedBet = sub.readVarint(); true }
                            else -> false
                        }
                    }
                    cmd = SetPreActionCmd(handId = handId, kind = kind, expectedBet = expectedBet)
                    true
                }
                else -> false
            }
        }
        return clientMsgId to cmd
    }

    // =========================================================================
    // Low-level Reader
    // =========================================================================

    private class Reader(
        private val buf: ByteArray,
        private var pos: Int = 0,
        private val limit: Int = buf.size,
    ) {
        val hasRemaining: Boolean get() = pos < limit

        fun readVarint(): Long {
            var result = 0L
            var shift = 0
            while (pos < limit && shift < 64) {
                val b = buf[pos++].toInt() and 0xFF
                result = result or ((b.toLong() and 0x7FL) shl shift)
                if ((b and 0x80) == 0) return result
                shift += 7
            }
            return result
        }

        fun readBytes(): ByteArray {
            val len = readVarint().toInt().coerceAtLeast(0).coerceAtMost(limit - pos)
            val out = buf.copyOfRange(pos, pos + len)
            pos += len
            return out
        }

        fun readString(): String = readBytes().toString(Charsets.UTF_8)

        fun readSubReader(): Reader {
            val len = readVarint().toInt().coerceAtLeast(0).coerceAtMost(limit - pos)
            val sub = Reader(buf, pos, pos + len)
            pos += len
            return sub
        }

        fun readRepeatedU32(wire: Int, dest: MutableList<Int>) {
            if (wire == WIRE_LEN) {
                val sub = readSubReader()
                while (sub.hasRemaining) dest.add(sub.readVarint().toInt())
            } else {
                dest.add(readVarint().toInt())
            }
        }

        fun readRepeatedU64(wire: Int, dest: MutableList<Long>) {
            if (wire == WIRE_LEN) {
                val sub = readSubReader()
                while (sub.hasRemaining) dest.add(sub.readVarint())
            } else {
                dest.add(readVarint())
            }
        }

        fun skip(wire: Int) {
            when (wire) {
                WIRE_VARINT -> readVarint()
                WIRE_64 -> pos = (pos + 8).coerceAtMost(limit)
                WIRE_LEN -> {
                    val len = readVarint()
                    if (len < 0L || len > (limit - pos).toLong()) {
                        pos = limit
                    } else {
                        pos += len.toInt()
                    }
                }
                WIRE_32 -> pos = (pos + 4).coerceAtMost(limit)
                else -> pos = limit
            }
        }

        inline fun forEachField(block: (field: Int, wire: Int) -> Boolean) {
            while (hasRemaining) {
                val tag = readVarint()
                val field = (tag ushr 3).toInt()
                val wire = (tag and 0x7L).toInt()
                if (!block(field, wire)) skip(wire)
            }
        }
    }

    // =========================================================================
    // ServerEnvelope Decoder
    // =========================================================================

    fun decodeServerEnvelope(bytes: ByteArray): ServerEnvelope {
        val r = Reader(bytes)
        var seq = 0L
        var timeMs = 0L
        var payload: ServerPayload? = null

        r.forEachField { field, wire ->
            when (field) {
                1 -> { seq = r.readVarint(); true }
                2 -> { timeMs = r.readVarint(); true }
                3 -> { payload = ServerPayload.Snapshot(decodeTableSnapshot(r.readSubReader())); true }
                4 -> { payload = ServerPayload.Delta(decodeTableDelta(r.readSubReader())); true }
                5 -> { payload = ServerPayload.Ack(decodeActionAck(r.readSubReader())); true }
                6 -> { payload = ServerPayload.PongPayload(decodePong(r.readSubReader())); true }
                7 -> { payload = ServerPayload.SignalUpdate(decodeSignalMap(r.readSubReader())); true }
                8 -> { payload = ServerPayload.Notice(decodeSessionNotice(r.readSubReader())); true }
                9 -> { payload = ServerPayload.SeedCeremony(decodeSeedCeremonyEvent(r.readSubReader())); true }
                else -> false
            }
        }
        return ServerEnvelope(serverSeq = seq, serverTimeMs = timeMs, payload = payload)
    }

    internal fun encodeServerEnvelopeForTest(env: ServerEnvelope): ByteArray {
        val out = ByteArrayOutputStream()
        writeUInt64(out, 1, env.serverSeq)
        writeUInt64(out, 2, env.serverTimeMs)
        when (val p = env.payload) {
            is ServerPayload.SeedCeremony -> {
                val evOut = ByteArrayOutputStream().apply {
                    writeUInt64(this, 1, p.event.handId)
                    writeUInt32(this, 2, p.event.phase.wire)
                    writeBytes(this, 3, p.event.serverCommit)
                    for (c in p.event.clientCommits) {
                        val cOut = ByteArrayOutputStream().apply {
                            writeUInt32(this, 1, c.seat)
                            writeBytes(this, 2, c.clientCommit)
                        }.toByteArray()
                        writeMessage(this, 4, cOut)
                    }
                }.toByteArray()
                writeMessage(out, 9, evOut)
            }
            else -> Unit
        }
        return out.toByteArray()
    }

    private fun decodeSeedCeremonyEvent(r: Reader): SeedCeremonyEvent {
        var handId = 0L
        var phase = SeedCeremonyPhase.SEED_CEREMONY_UNSPECIFIED
        var serverCommit = ByteArray(0)
        val clientCommits = mutableListOf<SeatSeedCommit>()
        r.forEachField { field, _ ->
            when (field) {
                1 -> { handId = r.readVarint(); true }
                2 -> { phase = SeedCeremonyPhase.fromWire(r.readVarint().toInt()); true }
                3 -> { serverCommit = r.readBytes(); true }
                4 -> {
                    val sub = r.readSubReader()
                    var seat = 0
                    var commit = ByteArray(0)
                    sub.forEachField { f, _ ->
                        when (f) {
                            1 -> { seat = sub.readVarint().toInt(); true }
                            2 -> { commit = sub.readBytes(); true }
                            else -> false
                        }
                    }
                    clientCommits += SeatSeedCommit(seat = seat, clientCommit = commit)
                    true
                }
                else -> false
            }
        }
        return SeedCeremonyEvent(
            handId = handId,
            phase = phase,
            serverCommit = serverCommit,
            clientCommits = clientCommits,
        )
    }

    private fun decodeTableSnapshot(r: Reader): TableSnapshot {
        var tableId = ""
        var tableName = ""
        var variant = GameVariant.NLH
        var maxSeats = 6
        var smallBlind = 0L
        var bigBlind = 0L
        var ante = 0L
        var handId = 0L
        var street = Street.WAITING
        var dealerSeat = 0
        var actingSeat: Int? = null
        var turnToken = 0L
        var turnRemainingMs = 0
        var isDisconnectGrace = false
        var isPaused = false
        var isDoubleBoard = false
        var boardA: List<PokerCard> = emptyList()
        var boardB: List<PokerCard> = emptyList()
        val pots = mutableListOf<PotView>()
        val seats = mutableListOf<SeatView>()
        var currentBet = 0L
        var minRaiseTo = 0L
        val waitlist = mutableListOf<Long>()
        var ritOffered = false
        var ritRemainingMs = 0
        var rabbitHuntAvailable = false
        var allowUtgStraddle = false
        var allowMississippiStraddle = false
        var viewerStraddleOptIn = false
        var isAllInRunout = false
        var postHandRemainingMs = 0
        var isTimebankActive = false
        var isRoe = false
        var requireBuyinApproval = false
        var pendingBuyinRequestCount = 0
        var timebankChipMs = 0
        var viewerPreAction = PreActionKind.PRE_ACTION_NONE
        var viewerPreActionAmount = 0L
        var fairnessHash = ""
        var viewerRatholeMinBuyin = 0L
        var viewerRatholeExpiresAtMs = 0L
        var tableCreatedAtMs = 0L
        val ritChoices = mutableListOf<RitSeatChoice>()
        var ritDecision = RitDecisionKind.NONE

        r.forEachField { field, wire ->
            when (field) {
                1 -> { tableId = r.readString(); true }
                2 -> { tableName = r.readString(); true }
                3 -> { variant = GameVariant.fromWire(r.readVarint().toInt()); true }
                4 -> { maxSeats = r.readVarint().toInt(); true }
                5 -> { smallBlind = r.readVarint(); true }
                6 -> { bigBlind = r.readVarint(); true }
                7 -> { ante = r.readVarint(); true }
                8 -> { handId = r.readVarint(); true }
                9 -> { street = Street.fromWire(r.readVarint().toInt()); true }
                10 -> { dealerSeat = r.readVarint().toInt(); true }
                11 -> { actingSeat = r.readVarint().toInt(); true }
                12 -> { turnToken = r.readVarint(); true }
                13 -> { turnRemainingMs = r.readVarint().toInt(); true }
                14 -> { isDisconnectGrace = r.readVarint() != 0L; true }
                15 -> { isPaused = r.readVarint() != 0L; true }
                16 -> { isDoubleBoard = r.readVarint() != 0L; true }
                17 -> { boardA = PokerCard.fromBytes(r.readBytes()); true }
                18 -> { boardB = PokerCard.fromBytes(r.readBytes()); true }
                19 -> { pots.add(decodePotView(r.readSubReader())); true }
                20 -> { seats.add(decodeSeatView(r.readSubReader())); true }
                21 -> { currentBet = r.readVarint(); true }
                22 -> { minRaiseTo = r.readVarint(); true }
                23 -> { r.readRepeatedU64(wire, waitlist); true }
                24 -> { ritOffered = r.readVarint() != 0L; true }
                25 -> { ritRemainingMs = r.readVarint().toInt(); true }
                26 -> { rabbitHuntAvailable = r.readVarint() != 0L; true }
                27 -> { allowUtgStraddle = r.readVarint() != 0L; true }
                28 -> { allowMississippiStraddle = r.readVarint() != 0L; true }
                29 -> { viewerStraddleOptIn = r.readVarint() != 0L; true }
                30 -> { isAllInRunout = r.readVarint() != 0L; true }
                31 -> { postHandRemainingMs = r.readVarint().toInt(); true }
                32 -> { isTimebankActive = r.readVarint() != 0L; true }
                33 -> { isRoe = r.readVarint() != 0L; true }
                34 -> { requireBuyinApproval = r.readVarint() != 0L; true }
                35 -> { pendingBuyinRequestCount = r.readVarint().toInt(); true }
                36 -> { timebankChipMs = r.readVarint().toInt(); true }
                37 -> { viewerPreAction = PreActionKind.fromWire(r.readVarint().toInt()); true }
                38 -> { viewerPreActionAmount = r.readVarint(); true }
                39 -> { fairnessHash = r.readString(); true }
                40 -> { viewerRatholeMinBuyin = r.readVarint(); true }
                41 -> { viewerRatholeExpiresAtMs = r.readVarint(); true }
                42 -> { tableCreatedAtMs = r.readVarint(); true }
                43 -> { ritChoices.add(decodeRitSeatChoice(r.readSubReader())); true }
                44 -> { ritDecision = RitDecisionKind.fromWire(r.readVarint().toInt()); true }
                else -> false
            }
        }
        return TableSnapshot(
            tableId = tableId,
            tableName = tableName,
            variant = variant,
            maxSeats = maxSeats,
            smallBlind = smallBlind,
            bigBlind = bigBlind,
            ante = ante,
            handId = handId,
            street = street,
            dealerSeat = dealerSeat,
            actingSeat = actingSeat,
            turnToken = turnToken,
            turnRemainingMs = turnRemainingMs,
            isDisconnectGrace = isDisconnectGrace,
            isPaused = isPaused,
            isDoubleBoard = isDoubleBoard,
            boardA = boardA,
            boardB = boardB,
            pots = pots,
            seats = seats,
            currentBet = currentBet,
            minRaiseTo = minRaiseTo,
            waitlistUserIds = waitlist,
            ritOffered = ritOffered,
            ritRemainingMs = ritRemainingMs,
            rabbitHuntAvailable = rabbitHuntAvailable,
            allowUtgStraddle = allowUtgStraddle,
            allowMississippiStraddle = allowMississippiStraddle,
            viewerStraddleOptIn = viewerStraddleOptIn,
            isAllInRunout = isAllInRunout,
            postHandRemainingMs = postHandRemainingMs,
            isTimebankActive = isTimebankActive,
            isRoe = isRoe,
            requireBuyinApproval = requireBuyinApproval,
            pendingBuyinRequestCount = pendingBuyinRequestCount,
            timebankChipMs = timebankChipMs,
            viewerPreAction = viewerPreAction,
            viewerPreActionAmount = viewerPreActionAmount,
            fairnessHash = fairnessHash,
            viewerRatholeMinBuyin = viewerRatholeMinBuyin,
            viewerRatholeExpiresAtMs = viewerRatholeExpiresAtMs,
            tableCreatedAtMs = tableCreatedAtMs,
            ritChoices = ritChoices,
            ritDecision = ritDecision,
        )
    }

    private fun decodePotView(r: Reader): PotView {
        var amount = 0L
        val eligible = mutableListOf<Int>()
        r.forEachField { field, wire ->
            when (field) {
                1 -> { amount = r.readVarint(); true }
                2 -> { r.readRepeatedU32(wire, eligible); true }
                else -> false
            }
        }
        return PotView(amount = amount, eligibleSeats = eligible)
    }

    private fun decodeSeatView(r: Reader): SeatView {
        var seat = 0
        var userId = 0L
        var displayName = ""
        var stack = 0L
        var streetBet = 0L
        var status = SeatStatus.EMPTY
        var holeCards: List<PokerCard> = emptyList()
        var holeCardCount = 0
        var signal = SignalQuality.GOOD
        var timebankRemainingMs = 0
        var isStraddling = false
        var avatarId = ""
        var equityBps: Int? = null
        var timebankChips = 0

        r.forEachField { field, _ ->
            when (field) {
                1 -> { seat = r.readVarint().toInt(); true }
                2 -> { userId = r.readVarint(); true }
                3 -> {
                    val raw = r.readString()
                    displayName = if (raw.isBlank()) "" else com.example.clubpoker.data.formatPlayerDisplayName(raw)
                    true
                }
                4 -> { stack = r.readVarint(); true }
                5 -> { streetBet = r.readVarint(); true }
                6 -> { status = SeatStatus.fromWire(r.readVarint().toInt()); true }
                7 -> { holeCards = PokerCard.fromBytes(r.readBytes()); true }
                8 -> { holeCardCount = r.readVarint().toInt(); true }
                9 -> { signal = SignalQuality.fromWire(r.readVarint().toInt()); true }
                10 -> { timebankRemainingMs = r.readVarint().toInt(); true }
                11 -> { isStraddling = r.readVarint() != 0L; true }
                12 -> { avatarId = r.readString(); true }
                13 -> { equityBps = r.readVarint().toInt(); true }
                14 -> { timebankChips = r.readVarint().toInt(); true }
                else -> false
            }
        }
        return SeatView(
            seat = seat,
            userId = userId,
            displayName = displayName,
            stack = stack,
            streetBet = streetBet,
            status = status,
            holeCards = holeCards,
            holeCardCount = holeCardCount,
            signal = signal,
            timebankRemainingMs = timebankRemainingMs,
            isStraddling = isStraddling,
            avatarId = avatarId,
            equityBps = equityBps,
            timebankChips = timebankChips,
        )
    }

    private fun decodeTableDelta(r: Reader): TableDelta {
        var handId = 0L
        var kind: TableDeltaKind? = null
        r.forEachField { field, _ ->
            when (field) {
                1 -> { handId = r.readVarint(); true }
                2 -> { kind = TableDeltaKind.Action(decodeActionApplied(r.readSubReader())); true }
                3 -> { kind = TableDeltaKind.Deal(decodeDealEvent(r.readSubReader())); true }
                4 -> { kind = TableDeltaKind.RitOffer(decodeRitOffer(r.readSubReader())); true }
                5 -> { kind = TableDeltaKind.Award(decodeDoubleBoardAward(r.readSubReader())); true }
                6 -> { kind = TableDeltaKind.RabbitHunt(decodeRabbitHunt(r.readSubReader())); true }
                7 -> { kind = TableDeltaKind.Chat(decodeChatEvent(r.readSubReader())); true }
                else -> false
            }
        }
        return TableDelta(handId = handId, kind = kind)
    }

    private fun decodeActionApplied(r: Reader): ActionApplied {
        var seat = 0
        var actionKind = ActionKind.FOLD
        var amount = 0L
        var newStack = 0L
        var potTotal = 0L
        var nextActorSeat: Int? = null
        var turnRemainingMs = 0
        var isAutoAction = false
        r.forEachField { field, _ ->
            when (field) {
                1 -> { seat = r.readVarint().toInt(); true }
                2 -> { actionKind = ActionKind.fromWire(r.readVarint().toInt()); true }
                3 -> { amount = r.readVarint(); true }
                4 -> { newStack = r.readVarint(); true }
                5 -> { potTotal = r.readVarint(); true }
                6 -> { nextActorSeat = r.readVarint().toInt(); true }
                7 -> { turnRemainingMs = r.readVarint().toInt(); true }
                8 -> { isAutoAction = r.readVarint() != 0L; true }
                else -> false
            }
        }
        return ActionApplied(seat, actionKind, amount, newStack, potTotal, nextActorSeat, turnRemainingMs, isAutoAction)
    }

    private fun decodeDealEvent(r: Reader): DealEvent {
        var street = Street.WAITING
        var boardA: List<PokerCard> = emptyList()
        var boardB: List<PokerCard> = emptyList()
        var viewerHole: List<PokerCard> = emptyList()
        var dealerSeat = 0
        var nextActorSeat: Int? = null
        var turnRemainingMs = 0
        var turnToken = 0L
        var isBombPot = false
        var isDoubleBoard = false
        var potTotal = 0L
        var fairnessHash = ""
        r.forEachField { field, _ ->
            when (field) {
                1 -> { street = Street.fromWire(r.readVarint().toInt()); true }
                2 -> { boardA = PokerCard.fromBytes(r.readBytes()); true }
                3 -> { boardB = PokerCard.fromBytes(r.readBytes()); true }
                4 -> { viewerHole = PokerCard.fromBytes(r.readBytes()); true }
                5 -> { dealerSeat = r.readVarint().toInt(); true }
                6 -> { nextActorSeat = r.readVarint().toInt(); true }
                7 -> { turnRemainingMs = r.readVarint().toInt(); true }
                8 -> { turnToken = r.readVarint(); true }
                9 -> { isBombPot = r.readVarint() != 0L; true }
                10 -> { isDoubleBoard = r.readVarint() != 0L; true }
                11 -> { potTotal = r.readVarint(); true }
                12 -> { fairnessHash = r.readString(); true }
                else -> false
            }
        }
        return DealEvent(
            street, boardA, boardB, viewerHole, dealerSeat, nextActorSeat,
            turnRemainingMs, turnToken, isBombPot, isDoubleBoard, potTotal, fairnessHash,
        )
    }

    private fun decodeRitSeatChoice(r: Reader): RitSeatChoice {
        var seat = 0
        var choice = RitChoiceKind.PENDING
        r.forEachField { field, _ ->
            when (field) {
                1 -> { seat = r.readVarint().toInt(); true }
                2 -> { choice = RitChoiceKind.fromWire(r.readVarint().toInt()); true }
                else -> false
            }
        }
        return RitSeatChoice(seat, choice)
    }

    private fun decodeRitOffer(r: Reader): RitOfferEvent {
        var timeoutMs = 0
        val seats = mutableListOf<Int>()
        var isResolved = false
        var accepted = false
        val choices = mutableListOf<RitSeatChoice>()
        r.forEachField { field, wire ->
            when (field) {
                1 -> { timeoutMs = r.readVarint().toInt(); true }
                2 -> { r.readRepeatedU32(wire, seats); true }
                3 -> { isResolved = r.readVarint() != 0L; true }
                4 -> { accepted = r.readVarint() != 0L; true }
                5 -> { choices.add(decodeRitSeatChoice(r.readSubReader())); true }
                else -> false
            }
        }
        return RitOfferEvent(timeoutMs, seats, isResolved, accepted, choices)
    }

    private fun decodeDoubleBoardAward(r: Reader): DoubleBoardAwardEvent {
        val awards = mutableListOf<BoardPotAward>()
        val revealed = mutableListOf<RevealedHand>()
        var postHandTimeoutMs = 0
        r.forEachField { field, _ ->
            when (field) {
                1 -> { awards.add(decodeBoardPotAward(r.readSubReader())); true }
                2 -> { revealed.add(decodeRevealedHand(r.readSubReader())); true }
                3 -> { postHandTimeoutMs = r.readVarint().toInt(); true }
                else -> false
            }
        }
        return DoubleBoardAwardEvent(awards, revealed, postHandTimeoutMs)
    }

    private fun decodeBoardPotAward(r: Reader): BoardPotAward {
        var boardIndex = 0
        var potIndex = 0
        val winners = mutableListOf<Int>()
        var amountEach = 0L
        var oddChipSeat: Int? = null
        var desc = ""
        var winningCards: List<PokerCard> = emptyList()
        r.forEachField { field, wire ->
            when (field) {
                1 -> { boardIndex = r.readVarint().toInt(); true }
                2 -> { potIndex = r.readVarint().toInt(); true }
                3 -> { r.readRepeatedU32(wire, winners); true }
                4 -> { amountEach = r.readVarint(); true }
                5 -> { oddChipSeat = r.readVarint().toInt(); true }
                6 -> { desc = r.readString(); true }
                7 -> { winningCards = PokerCard.fromBytes(r.readBytes()); true }
                else -> false
            }
        }
        return BoardPotAward(boardIndex, potIndex, winners, amountEach, oddChipSeat, desc, winningCards)
    }

    private fun decodeRevealedHand(r: Reader): RevealedHand {
        var seat = 0
        var cards: List<PokerCard> = emptyList()
        r.forEachField { field, _ ->
            when (field) {
                1 -> { seat = r.readVarint().toInt(); true }
                2 -> { cards = PokerCard.fromBytes(r.readBytes()); true }
                else -> false
            }
        }
        return RevealedHand(seat, cards)
    }

    private fun decodeRabbitHunt(r: Reader): RabbitHuntEvent {
        var fromStreet = Street.WAITING
        var cards: List<PokerCard> = emptyList()
        var notDealt = false
        var reqBy = 0
        r.forEachField { field, _ ->
            when (field) {
                1 -> { fromStreet = Street.fromWire(r.readVarint().toInt()); true }
                2 -> { cards = PokerCard.fromBytes(r.readBytes()); true }
                3 -> { notDealt = r.readVarint() != 0L; true }
                4 -> { reqBy = r.readVarint().toInt(); true }
                else -> false
            }
        }
        return RabbitHuntEvent(fromStreet, cards, notDealt, reqBy)
    }

    private fun decodeChatEvent(r: Reader): ChatEvent {
        var seat = 0
        var userId = 0L
        var name = ""
        var content: ChatContent? = null
        r.forEachField { field, _ ->
            when (field) {
                1 -> { seat = r.readVarint().toInt(); true }
                2 -> { userId = r.readVarint(); true }
                3 -> { name = r.readString(); true }
                4 -> { content = ChatContent.Text(r.readString()); true }
                5 -> { content = ChatContent.PresetReaction(r.readVarint().toInt()); true }
                else -> false
            }
        }
        return ChatEvent(seat, userId, name, content)
    }

    private fun decodeActionAck(r: Reader): ActionAck {
        var clientMsgId = 0L
        var handId = 0L
        var turnToken = 0L
        var accepted = false
        var duplicate = false
        var reason = ActionRejectReason.NONE
        r.forEachField { field, _ ->
            when (field) {
                1 -> { clientMsgId = r.readVarint(); true }
                2 -> { handId = r.readVarint(); true }
                3 -> { turnToken = r.readVarint(); true }
                4 -> { accepted = r.readVarint() != 0L; true }
                5 -> { duplicate = r.readVarint() != 0L; true }
                6 -> { reason = ActionRejectReason.fromWire(r.readVarint().toInt()); true }
                else -> false
            }
        }
        return ActionAck(clientMsgId, handId, turnToken, accepted, duplicate, reason)
    }

    private fun decodePong(r: Reader): Pong {
        var clientTs = 0L
        var serverTs = 0L
        r.forEachField { field, _ ->
            when (field) {
                1 -> { clientTs = r.readVarint(); true }
                2 -> { serverTs = r.readVarint(); true }
                else -> false
            }
        }
        return Pong(clientTs, serverTs)
    }

    private fun decodeSignalMap(r: Reader): SignalMapUpdate {
        val entries = mutableListOf<SeatSignal>()
        r.forEachField { field, _ ->
            when (field) {
                1 -> {
                    val sub = r.readSubReader()
                    var seat = 0
                    var quality = SignalQuality.GOOD
                    var rtt = 0
                    sub.forEachField { f, _ ->
                        when (f) {
                            1 -> { seat = sub.readVarint().toInt(); true }
                            2 -> { quality = SignalQuality.fromWire(sub.readVarint().toInt()); true }
                            3 -> { rtt = sub.readVarint().toInt(); true }
                            else -> false
                        }
                    }
                    entries.add(SeatSignal(seat, quality, rtt))
                    true
                }
                else -> false
            }
        }
        return SignalMapUpdate(entries)
    }

    private fun decodeSessionNotice(r: Reader): SessionNotice {
        var notice: SessionNotice = SessionNotice.Moderation("")
        r.forEachField { field, _ ->
            when (field) {
                1 -> {
                    val sub = r.readSubReader()
                    var mins = 0
                    var bal = 0L
                    sub.forEachField { f, _ ->
                        when (f) {
                            1 -> { mins = sub.readVarint().toInt(); true }
                            2 -> { bal = sub.readVarint(); true }
                            else -> false
                        }
                    }
                    notice = SessionNotice.LowCredits(mins, bal)
                    true
                }
                2 -> {
                    val sub = r.readSubReader()
                    var msg = ""
                    sub.forEachField { f, _ ->
                        if (f == 1) { msg = sub.readString(); true } else false
                    }
                    notice = SessionNotice.TakenOverByNewDevice(msg)
                    true
                }
                3 -> {
                    val sub = r.readSubReader()
                    var seq = 0L
                    sub.forEachField { f, _ ->
                        if (f == 1) { seq = sub.readVarint(); true } else false
                    }
                    notice = SessionNotice.NeedsSnapshotResync(seq)
                    true
                }
                4 -> {
                    val sub = r.readSubReader()
                    var reason = ""
                    var zero = false
                    sub.forEachField { f, _ ->
                        when (f) {
                            1 -> { reason = sub.readString(); true }
                            2 -> { zero = sub.readVarint() != 0L; true }
                            else -> false
                        }
                    }
                    notice = SessionNotice.TablePaused(reason, zero)
                    true
                }
                5 -> {
                    val sub = r.readSubReader()
                    var msg = ""
                    sub.forEachField { f, _ ->
                        if (f == 1) { msg = sub.readString(); true } else false
                    }
                    notice = SessionNotice.Moderation(msg)
                    true
                }
                else -> false
            }
        }
        return notice
    }
}
