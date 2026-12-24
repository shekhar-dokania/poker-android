package com.example.clubpoker.data

import java.util.Locale
import kotlin.math.abs

enum class StatGlossaryCategory(val title: String) {
    CORE("Core Basics"),
    WIN_RATE("Win Rate & Showdown"),
    PREFLOP("Preflop Actions"),
    POSTFLOP("Postflop & Sizing"),
    TABLES_AND_POSITIONS("Positions, Stacks & Leaks"),
    TOURNAMENTS("Tournaments"),
}

data class StatGlossaryEntry(
    val key: String,
    val badge: String,
    val fullName: String,
    val category: StatGlossaryCategory,
    val summary: String,
    val typicalRange: String,
    val tip: String,
)

object StatGlossary {

    val entries: List<StatGlossaryEntry> = listOf(
        // Core Basics
        StatGlossaryEntry(
            key = "hands",
            badge = "HANDS",
            fullName = "Hands Dealt",
            category = StatGlossaryCategory.CORE,
            summary = "Total hands played in the selected filter. Every other percentage becomes more trustworthy as this number grows.",
            typicalRange = "30+ unlocks Archetype • 100+ developing • 1,000+ reliable win rate",
            tip = "Before drawing big conclusions from your percentages, check how many hands are in the sample.",
        ),
        StatGlossaryEntry(
            key = "vpip",
            badge = "VPIP",
            fullName = "Voluntarily Put Chips In Pot",
            category = StatGlossaryCategory.CORE,
            summary = "How often you choose to call or raise before the flop (forced blinds don't count unless you put extra chips in).",
            typicalRange = "20–30% balanced (6-max) • <18% tight • >35% loose",
            tip = "Think of VPIP as how picky you are with starting hands. Tighter players wait for stronger cards.",
        ),
        StatGlossaryEntry(
            key = "pfr",
            badge = "PFR",
            fullName = "Preflop Raise",
            category = StatGlossaryCategory.CORE,
            summary = "How often you enter a pot by raising before the flop instead of just calling.",
            typicalRange = "15–24% balanced • ideally within ~6 points of VPIP",
            tip = "A big gap between VPIP and PFR means you are calling preflop a lot instead of taking control by raising.",
        ),
        StatGlossaryEntry(
            key = "bb_per_100",
            badge = "BB/100",
            fullName = "Virtual Chip Win Rate (BB/100)",
            category = StatGlossaryCategory.CORE,
            summary = "Average big blinds of Play Chips won or lost per 100 hands, so you can compare results fairly across different blinds. No Cash Value.",
            typicalRange = "Over 1,000+ hands: +5 to +15 BB/100 is strong • 0 is break-even • <100 hands swings wildly (±200+)",
            tip = "Don't overreact to huge numbers like +310 or -250 in a small session — a couple of big pots move BB/100 dramatically early on.",
        ),
        StatGlossaryEntry(
            key = "af",
            badge = "AF",
            fullName = "Aggression Factor",
            category = StatGlossaryCategory.CORE,
            summary = "Ratio of your bets and raises compared to calls after the flop: (Bets + Raises) ÷ Calls.",
            typicalRange = "2.0–3.5 balanced • <1.5 passive • >4.0 very aggressive",
            tip = "Higher AF means you tend to bet or raise rather than just calling. Very low AF often means missing value or giving free cards.",
        ),
        StatGlossaryEntry(
            key = "afq",
            badge = "AFq",
            fullName = "Aggression Frequency",
            category = StatGlossaryCategory.CORE,
            summary = "Percentage of postflop turns where you bet or raise instead of checking, calling, or folding.",
            typicalRange = "40–55% balanced • <35% passive • >60% very aggressive",
            tip = "Unlike AF, AFq also counts folds, making it easier to read on small samples.",
        ),
        StatGlossaryEntry(
            key = "wtsd",
            badge = "WTSD",
            fullName = "Went to Showdown",
            category = StatGlossaryCategory.CORE,
            summary = "After seeing the flop, how often you stay in all the way until cards are flipped at showdown.",
            typicalRange = "24–32% balanced • >35% calling down light • <20% folding often",
            tip = "Compare WTSD with W\$SD: going to showdown often only works if you win a healthy share when you get there.", // compliance-allow: standard poker stat acronym W$SD (Won at Showdown)
        ),
        StatGlossaryEntry(
            key = "wsd",
            badge = "W\$SD", // compliance-allow: standard poker stat acronym W$SD (Won at Showdown)
            fullName = "Won at Showdown",
            category = StatGlossaryCategory.CORE,
            summary = "How often you win the pot once you reach showdown and cards are revealed.",
            typicalRange = "48–56% balanced • <45% calling too light • >58% very strong",
            tip = "A very high W\$SD with a very low WTSD usually means you only stick around with monster hands.", // compliance-allow: standard poker stat acronym W$SD (Won at Showdown)
        ),
        StatGlossaryEntry(
            key = "wwsf",
            badge = "WWSF",
            fullName = "Won When Saw Flop",
            category = StatGlossaryCategory.CORE,
            summary = "Percentage of pots you win — either at showdown or by making opponents fold — after seeing the flop.",
            typicalRange = "42–52% balanced • >54% very active postflop",
            tip = "If your WWSF is low, you may be giving up too many flops when nobody hits a big hand.",
        ),
        StatGlossaryEntry(
            key = "archetype",
            badge = "STYLE",
            fullName = "Player Archetype",
            category = StatGlossaryCategory.CORE,
            summary = "A quick playstyle label (like Tight-Aggressive, Loose-Aggressive, Nit, or Calling Station) calculated from your VPIP, PFR, and aggression.",
            typicalRange = "Unlocks once you pass the minimum hand count for the selected filter",
            tip = "Treat archetypes as a quick snapshot, not a fixed label — players often adjust styles by stake or table flow.",
        ),
        StatGlossaryEntry(
            key = "sample_confidence",
            badge = "SAMPLE",
            fullName = "Sample Confidence",
            category = StatGlossaryCategory.CORE,
            summary = "Shows how reliable these numbers are based on hands dealt: Low under 30–99 hands, Developing in the middle, Reliable at 100+ hands.",
            typicalRange = "Preflop stats stabilize around 100+ hands • BB/100 needs 1,000+ hands",
            tip = "Use Low-sample stats as fun context only; rely on Reliable samples when adjusting your strategy.",
        ),

        // Win Rate & Showdown Split
        StatGlossaryEntry(
            key = "profit_split",
            badge = "SPLIT",
            fullName = "Showdown vs Non-Showdown BB/100",
            category = StatGlossaryCategory.WIN_RATE,
            summary = "Splits your total Virtual Chip Win Rate into Play Chips won when cards are flipped at showdown versus won earlier when opponents fold.",
            typicalRange = "Many steady players show a positive Showdown line with a flat or slightly negative Non-Showdown line",
            tip = "If Non-Showdown is plunging steeply, you may be folding too much to pressure or giving up pots too easily.",
        ),
        StatGlossaryEntry(
            key = "showdown_bb_per_100",
            badge = "SD BB/100",
            fullName = "Showdown BB/100",
            category = StatGlossaryCategory.WIN_RATE,
            summary = "Your Play Chips win rate specifically from pots that went all the way to showdown (often called the Blue Line).",
            typicalRange = "Positive in most winning samples",
            tip = "Driven by strong hand selection, solid value betting, and avoiding hopeless bluff-catches.",
        ),
        StatGlossaryEntry(
            key = "non_showdown_bb_per_100",
            badge = "NON-SD",
            fullName = "Non-Showdown BB/100",
            category = StatGlossaryCategory.WIN_RATE,
            summary = "Your Play Chips win rate in pots decided before showdown through steals, continuation bets, bluffs, and folds (often called the Red Line).",
            typicalRange = "Often near 0 or slightly negative for solid tight players; positive for aggressive players",
            tip = "Look at Showdown and Non-Showdown together — the total BB/100 is simply both lines added together.",
        ),
        StatGlossaryEntry(
            key = "recent_showdowns",
            badge = "REVEALED",
            fullName = "Recent Revealed Showdowns",
            category = StatGlossaryCategory.WIN_RATE,
            summary = "Recent hands where cards were flipped at showdown, showing hole cards, community board, pot size, and Play Chips result.",
            typicalRange = "Up to the most recent revealed showdowns in your filter",
            tip = "Scanning showdowns helps you spot patterns in what hands reach the river and how big pots played out.",
        ),

        // Preflop Actions
        StatGlossaryEntry(
            key = "preflop_frequencies",
            badge = "PREFLOP",
            fullName = "Preflop Tendencies",
            category = StatGlossaryCategory.PREFLOP,
            summary = "Tracks how often you re-raise, limp, steal blinds, or defend your Big Blind before the first three community cards are dealt.",
            typicalRange = "Stabilizes noticeably faster than postflop stats",
            tip = "Start with 3-Bet, Limp, and ATS first — those three explain most preflop styles.",
        ),
        StatGlossaryEntry(
            key = "threebet",
            badge = "3-BET",
            fullName = "3-Bet Frequency",
            category = StatGlossaryCategory.PREFLOP,
            summary = "How often you re-raise an opponent's opening raise before the flop (the blind is bet 1, open raise is bet 2, re-raise is the 3-bet).",
            typicalRange = "6–11% balanced • <4% very tight • >13% very aggressive",
            tip = "Opponents with tiny 3-Bet % usually only hold premium pairs or Ace-King when they re-raise.",
        ),
        StatGlossaryEntry(
            key = "fold_to_3bet",
            badge = "FOLD 3B",
            fullName = "Fold to 3-Bet",
            category = StatGlossaryCategory.PREFLOP,
            summary = "How often you fold when someone re-raises your opening raise before the flop.",
            typicalRange = "45–60% balanced • >65% folds too often • <35% continues very wide",
            tip = "If an opponent folds to 3-bets over 65%, re-raising them lighter can win lots of pots preflop.",
        ),
        StatGlossaryEntry(
            key = "fourbet",
            badge = "4-BET",
            fullName = "4-Bet Frequency",
            category = StatGlossaryCategory.PREFLOP,
            summary = "How often you re-raise a 3-bet before the flop.",
            typicalRange = "1.5–4% balanced • usually very strong hands plus select bluffs",
            tip = "Against players with near-0% 4-Bet, a 4-bet usually signals Aces or Kings.",
        ),
        StatGlossaryEntry(
            key = "limp",
            badge = "LIMP",
            fullName = "Limp Frequency",
            category = StatGlossaryCategory.PREFLOP,
            summary = "How often you just call the Big Blind preflop instead of raising when nobody has raised ahead of you.",
            typicalRange = "<8% for aggressive styles • >20% passive/loose",
            tip = "Raising strong hands instead of limping thins the field and builds pots while you hold the advantage.",
        ),
        StatGlossaryEntry(
            key = "limp_fold",
            badge = "LIMP-FOLD",
            fullName = "Limp-Fold Frequency",
            category = StatGlossaryCategory.PREFLOP,
            summary = "How often you limp in and then fold right away when someone behind you raises.",
            typicalRange = "Lower is stronger; high limp-fold leaks blinds over time",
            tip = "Frequent limpers who fold to raises are easy targets to isolate with a raise in position.",
        ),
        StatGlossaryEntry(
            key = "ats",
            badge = "ATS",
            fullName = "Attempt to Steal",
            category = StatGlossaryCategory.PREFLOP,
            summary = "How often you raise first-in from Cutoff, Button, or Small Blind trying to win the blinds.",
            typicalRange = "30–45% balanced • <22% too tight late",
            tip = "Late position is the most profitable area of the table — stealing blinds steadily adds up.",
        ),
        StatGlossaryEntry(
            key = "fold_bb_steal",
            badge = "FOLD BB",
            fullName = "Fold Big Blind vs Steal",
            category = StatGlossaryCategory.PREFLOP,
            summary = "How often you fold your Big Blind when a late-position player raises trying to steal.",
            typicalRange = "45–60% balanced • >65% giving up blinds too easily",
            tip = "Because you already posted the Big Blind, you get a discounted price to defend playable hands.",
        ),
        StatGlossaryEntry(
            key = "squeeze",
            badge = "SQUEEZE",
            fullName = "Squeeze Frequency",
            category = StatGlossaryCategory.PREFLOP,
            summary = "Re-raising preflop after one player raises and at least one other player calls in between.",
            typicalRange = "4–9% balanced",
            tip = "Callers in between often have capped hands, making squeezes effective when you act behind them.",
        ),
        StatGlossaryEntry(
            key = "straddle",
            badge = "STRADDLE",
            fullName = "Straddle Frequency",
            category = StatGlossaryCategory.PREFLOP,
            summary = "How often you post an optional extra blind before seeing your cards when table rules allow it.",
            typicalRange = "Optional style stat — varies heavily by home-game table",
            tip = "Straddling increases effective pot sizes and plays more like a deeper, looser game.",
        ),

        // Postflop & Sizing
        StatGlossaryEntry(
            key = "postflop_frequencies",
            badge = "POSTFLOP",
            fullName = "Postflop Tendencies",
            category = StatGlossaryCategory.POSTFLOP,
            summary = "Shows how often you bet, check-raise, continue firing on the turn, or fold across the flop, turn, and river.",
            typicalRange = "Needs more hands than preflop stats to settle down",
            tip = "Pair C-Bet % with Fold to C-Bet % to understand whether players apply pressure or fold easily.",
        ),
        StatGlossaryEntry(
            key = "saw_flop",
            badge = "SAW FLOP",
            fullName = "Saw Flop Percentage",
            category = StatGlossaryCategory.POSTFLOP,
            summary = "Percentage of all dealt hands where you stayed in to see the first three community cards.",
            typicalRange = "18–28% tight-balanced • >35% very loose",
            tip = "Usually sits slightly below VPIP because some hands end preflop via raises and folds.",
        ),
        StatGlossaryEntry(
            key = "cbet_flop",
            badge = "C-BET",
            fullName = "Flop Continuation Bet",
            category = StatGlossaryCategory.POSTFLOP,
            summary = "When you were the last preflop raiser, how often you bet the flop.",
            typicalRange = "55–72% balanced • >80% very high frequency",
            tip = "Opponents with very high C-Bet % often bet even when they completely missed the flop.",
        ),
        StatGlossaryEntry(
            key = "fold_cbet_flop",
            badge = "FOLD CB",
            fullName = "Fold to Flop C-Bet",
            category = StatGlossaryCategory.POSTFLOP,
            summary = "How often you fold when facing a continuation bet on the flop.",
            typicalRange = "40–55% balanced • >60% over-folding • <30% sticky",
            tip = "If someone folds over 60% on the flop, small continuation bets perform well against them.",
        ),
        StatGlossaryEntry(
            key = "xr_flop",
            badge = "X/R FLOP",
            fullName = "Flop Check-Raise",
            category = StatGlossaryCategory.POSTFLOP,
            summary = "How often you check the flop and then raise after an opponent bets.",
            typicalRange = "6–12% balanced • <4% almost always strong value",
            tip = "A check-raise puts big pressure on continuation bettors and builds pots quickly.",
        ),
        StatGlossaryEntry(
            key = "turn_barrel",
            badge = "TURN BET",
            fullName = "Turn Barrel Frequency",
            category = StatGlossaryCategory.POSTFLOP,
            summary = "After betting the flop, how often you fire a second bet on the turn.",
            typicalRange = "45–60% balanced",
            tip = "Players with low turn barrel % often give up on the turn when they don't improve.",
        ),
        StatGlossaryEntry(
            key = "fold_turn",
            badge = "FOLD TURN",
            fullName = "Fold to Turn Barrel",
            category = StatGlossaryCategory.POSTFLOP,
            summary = "How often you fold when facing a second consecutive bet on the turn.",
            typicalRange = "40–55% balanced • >60% honest/tight on the turn",
            tip = "Watch whether someone calls the flop loosely but drops most hands on the turn.",
        ),
        StatGlossaryEntry(
            key = "river_bet",
            badge = "RIVER BET",
            fullName = "River Bet Frequency",
            category = StatGlossaryCategory.POSTFLOP,
            summary = "How often you bet when you reach the final community card (river), either for value or as a bluff.",
            typicalRange = "25–40% balanced",
            tip = "Very low river bet % usually indicates value-heavy bets; very high suggests more bluffs.",
        ),
        StatGlossaryEntry(
            key = "fold_river",
            badge = "FOLD RIV",
            fullName = "Fold to River Bet",
            category = StatGlossaryCategory.POSTFLOP,
            summary = "How often you fold when facing a bet on the river.",
            typicalRange = "45–60% balanced",
            tip = "River bets represent the largest pots — stay disciplined against tight value bettors.",
        ),
        StatGlossaryEntry(
            key = "donk_flop",
            badge = "DONK",
            fullName = "Flop Donk Bet",
            category = StatGlossaryCategory.POSTFLOP,
            summary = "Leading out with a flop bet into the player who raised preflop instead of checking to them first.",
            typicalRange = "<10% typical in most games",
            tip = "Frequent small donk bets often show medium-strength pairs or draws testing the waters.",
        ),
        StatGlossaryEntry(
            key = "river_bluff",
            badge = "RIV BLUFF",
            fullName = "River Bluff Frequency",
            category = StatGlossaryCategory.POSTFLOP,
            summary = "How often revealed river bets turned out to be missed draws or weak hands attempting to force a fold.",
            typicalRange = "Measured only from hands that reach showdown",
            tip = "Use this alongside sample size — a few revealed bluffs quickly spike this percentage early on.",
        ),
        StatGlossaryEntry(
            key = "rit_accept",
            badge = "RIT",
            fullName = "Run It Twice Accept",
            category = StatGlossaryCategory.POSTFLOP,
            summary = "How often you agree to deal the remaining community cards twice when all-in to split variance.",
            typicalRange = "Pure preference — zero edge difference over the long run",
            tip = "Accepting RIT smooths out big all-in swings without changing expected average results.",
        ),
        StatGlossaryEntry(
            key = "bet_sizing",
            badge = "SIZING",
            fullName = "Postflop Bet Sizing",
            category = StatGlossaryCategory.POSTFLOP,
            summary = "Groups your postflop bets by size relative to the pot: Small (≤40%), Medium (41–75%), Large (76–100%), and Overbet (>100%).",
            typicalRange = "Healthy strategies mix small dry-board bets with larger value/draw-protection bets",
            tip = "If nearly every bet is the exact same size, observant opponents can read your plan faster.",
        ),

        // Positions, Stacks, Leaks & H2H
        StatGlossaryEntry(
            key = "positions",
            badge = "POS",
            fullName = "Positional Breakdown",
            category = StatGlossaryCategory.TABLES_AND_POSITIONS,
            summary = "Compares your stats by seat around the table: EP (Early / acts first), MP (Middle), CO (Cutoff), BTN (Button — acts last postflop), SB (Small Blind), BB (Big Blind).",
            typicalRange = "Most players win the most from BTN & CO and lose slightly from SB & BB (forced blinds)",
            tip = "Acting last gives you extra information on every street — play tighter early and wider on the Button.",
        ),
        StatGlossaryEntry(
            key = "stack_depth",
            badge = "DEPTH",
            fullName = "Stack-Depth Splits",
            category = StatGlossaryCategory.TABLES_AND_POSITIONS,
            summary = "Groups hands by how many big blinds deep your stack was, from short stacks (<15 BB) up to deep stacks (100+ BB).",
            typicalRange = "<15 BB favors push/fold play • 100+ BB rewards deeper postflop skill",
            tip = "Compare your win rate across stack sizes to spot whether short-stack or deep-stack games suit you best.",
        ),
        StatGlossaryEntry(
            key = "top_leaks",
            badge = "LEAKS",
            fullName = "Top Leaks Finder",
            category = StatGlossaryCategory.TABLES_AND_POSITIONS,
            summary = "Automatically flags stat patterns that drift far from balanced ranges, with an estimated Play Chips BB/100 impact.",
            typicalRange = "Appears once you pass the minimum hand threshold with Pro enabled",
            tip = "Focus on one leak at a time — fixing your biggest preflop or flop habit beats chasing every tiny stat.",
        ),
        StatGlossaryEntry(
            key = "h2h",
            badge = "VS YOU",
            fullName = "Head-to-Head vs You",
            category = StatGlossaryCategory.TABLES_AND_POSITIONS,
            summary = "Your direct Play Chips track record in hands played together against this specific opponent in the club.",
            typicalRange = "Early H2H samples swing heavily after 1–2 big pots",
            tip = "Look at tendencies (like 3-Bet vs You) rather than raw chips won over just a handful of encounters.",
        ),
        StatGlossaryEntry(
            key = "h2h_net_chips",
            badge = "NET CHIPS",
            fullName = "Net Play Chips vs Opponent",
            category = StatGlossaryCategory.TABLES_AND_POSITIONS,
            summary = "Total virtual Play Chips you have won or lost across pots played with this opponent. No Cash Value.",
            typicalRange = "Positive means you're ahead in shared pots so far",
            tip = "Use BB/100 alongside Net Chips to see the result normalized for the blinds you played.",
        ),
        StatGlossaryEntry(
            key = "h2h_3bet",
            badge = "3B VS",
            fullName = "3-Bet vs Opponent",
            category = StatGlossaryCategory.TABLES_AND_POSITIONS,
            summary = "How often you re-raise this specific player's preflop opening raises.",
            typicalRange = "6–14% depending on how wide they open",
            tip = "If you frequently re-raise them, expect them to adjust by calling lighter or 4-betting more.",
        ),
        StatGlossaryEntry(
            key = "h2h_cbet_win",
            badge = "CB WIN",
            fullName = "C-Bet Win Rate vs Opponent",
            category = StatGlossaryCategory.TABLES_AND_POSITIONS,
            summary = "How often you win the pot after making a flop continuation bet against this player.",
            typicalRange = "50–70% typical",
            tip = "A high number usually shows this player folds readily to flop pressure.",
        ),

        // Tournaments
        StatGlossaryEntry(
            key = "tournament_career",
            badge = "MTT",
            fullName = "Tournament Career (Play Chips)",
            category = StatGlossaryCategory.TOURNAMENTS,
            summary = "Tracks your club tournament finishes, Play Chips prizes, knockouts, and entries. All prizes are virtual Play Chips with No Cash Value.",
            typicalRange = "Tournaments are naturally high-variance — steady finishes take dozens of events",
            tip = "Check ITM% and Avg Finish together to measure consistency across fields.",
        ),
        StatGlossaryEntry(
            key = "itm",
            badge = "ITM%",
            fullName = "In the Prizes (ITM%)",
            category = StatGlossaryCategory.TOURNAMENTS,
            summary = "Percentage of tournaments where you finished high enough to earn Play Chips prizes.",
            typicalRange = "15–25% is solid in typical multi-table tournaments",
            tip = "Higher ITM% shows solid survival and bubble play; pair it with Wins to gauge deep-run upside.",
        ),
        StatGlossaryEntry(
            key = "wins",
            badge = "WINS",
            fullName = "Tournament Wins",
            category = StatGlossaryCategory.TOURNAMENTS,
            summary = "Total number of 1st-place finishes across completed club tournaments.",
            typicalRange = "Depends on field size — even strong players win a modest share of events",
            tip = "Every final table appearance is a great sign of strong tournament execution.",
        ),
        StatGlossaryEntry(
            key = "avg_rank",
            badge = "AVG FIN",
            fullName = "Average Finish",
            category = StatGlossaryCategory.TOURNAMENTS,
            summary = "Your average final placement across completed tournaments (lower numbers are better).",
            typicalRange = "Better than half the average field size is a strong baseline",
            tip = "Remember that larger tournament fields naturally raise your average finish number.",
        ),
        StatGlossaryEntry(
            key = "chip_prizes",
            badge = "PRIZES",
            fullName = "Play Chips Prizes",
            category = StatGlossaryCategory.TOURNAMENTS,
            summary = "Cumulative virtual Play Chips prizes earned from tournament finishes. No Cash Value.",
            typicalRange = "Reflects total club tournament results over time",
            tip = "Use this purely as a bragging-rights scorecard alongside ITM% and Wins.",
        ),
        StatGlossaryEntry(
            key = "kos",
            badge = "KOs",
            fullName = "Knockouts",
            category = StatGlossaryCategory.TOURNAMENTS,
            summary = "Total number of opponents you eliminated from tournaments.",
            typicalRange = "Tracks bounty-hunting and late-stage pressure",
            tip = "In bounty tournaments, spotting shorter stacks creates extra knockout opportunities.",
        ),
        StatGlossaryEntry(
            key = "bounties",
            badge = "BOUNTY",
            fullName = "Bounty Chips Won",
            category = StatGlossaryCategory.TOURNAMENTS,
            summary = "Extra virtual Play Chips awarded specifically for knocking out opponents in bounty tournaments. No Cash Value.",
            typicalRange = "Applies to Knockout / Bounty tournament formats",
            tip = "Only knockout tournaments add to this total — standard freezeouts focus on main prizes.",
        ),
        StatGlossaryEntry(
            key = "entries",
            badge = "ENTRIES",
            fullName = "Total Entries",
            category = StatGlossaryCategory.TOURNAMENTS,
            summary = "Total tournament bullets played, including initial entries and any re-entries.",
            typicalRange = "Equal to Played when every tournament is a single entry",
            tip = "Comparing Played vs Entries shows how often you re-entered tournaments.",
        ),
        StatGlossaryEntry(
            key = "rebuys_addons",
            badge = "REBUY",
            fullName = "Rebuys & Add-Ons",
            category = StatGlossaryCategory.TOURNAMENTS,
            summary = "Counts optional Play Chips rebuys and break add-ons used across club tournaments. No Cash Value.",
            typicalRange = "Only available in tournament formats configured with rebuys or add-ons",
            tip = "Use this to track how frequently you take extra chip options during early levels.",
        ),
    )

    private val entryMap: Map<String, StatGlossaryEntry> = entries.associateBy { it.key }

    fun byKey(key: String): StatGlossaryEntry? = entryMap[key]

    fun entriesForCategory(category: StatGlossaryCategory): List<StatGlossaryEntry> =
        entries.filter { it.category == category }

    fun interpretValue(key: String, numericValue: Double?, handsDealt: Long? = null): String? {
        val v = numericValue ?: return null
        return when (key) {
            "bb_per_100" -> when {
                handsDealt != null && handsDealt in 1L..99L ->
                    "Early sample ($handsDealt hands) — big swings happen after just a few pots. Wait for 100–500+ hands for a steadier read."
                v >= 10.0 -> "Very strong positive virtual chip win rate over this sample."
                v > 0.0 -> "Positive win rate — you're winning Play Chips over this stretch."
                v > -5.0 -> "Roughly break-even over this sample."
                else -> "Down over this stretch — check Top Leaks and Positional Splits to spot patterns."
            }
            "vpip" -> when {
                v < 18.0 -> "Tight / selective — you wait for strong starting hands."
                v <= 32.0 -> "Balanced — right in the typical active range."
                else -> "Loose / very active — you enter a lot of pots preflop."
            }
            "pfr" -> when {
                v < 12.0 -> "Passive preflop — you rarely open-raise."
                v <= 25.0 -> "Balanced preflop raising frequency."
                else -> "Very aggressive preflop — raising a wide range."
            }
            "af" -> when {
                v < 1.5 -> "Passive postflop — more calling than betting/raising."
                v <= 3.5 -> "Balanced postflop aggression."
                else -> "Highly aggressive — frequent betting and raising."
            }
            "afq" -> when {
                v < 35.0 -> "Passive postflop — checking, calling, or folding most turns."
                v <= 55.0 -> "Balanced postflop aggression frequency."
                else -> "Very aggressive — betting or raising on most postflop turns."
            }
            "wtsd" -> when {
                v < 22.0 -> "Low — you fold often before showdown or win pots early."
                v <= 34.0 -> "Balanced showdown frequency."
                else -> "High — you call down to showdown very often."
            }
            "wsd" -> when {
                v < 45.0 -> "Below typical — you may be calling down too light."
                v <= 58.0 -> "Healthy showdown win rate."
                else -> "Very strong at showdown."
            }
            "wwsf" -> when {
                v < 40.0 -> "Passive postflop — giving up many flops without a fight."
                v <= 52.0 -> "Balanced postflop contest rate."
                else -> "High pressure — fighting aggressively for pots after the flop."
            }
            "threebet" -> when {
                v < 4.5 -> "Tight — mostly re-raising premium hands."
                v <= 11.5 -> "Balanced 3-betting range."
                else -> "Aggressive — applying heavy preflop re-raise pressure."
            }
            "cbet_flop" -> when {
                v < 45.0 -> "Selective — checking back flops fairly often."
                v <= 72.0 -> "Balanced flop continuation betting."
                else -> "Very frequent — betting almost every flop after raising preflop."
            }
            else -> null
        }
    }

    fun smallSampleHint(handsDealt: Long, bbPer100: Double?): String? {
        if (handsDealt <= 0L || handsDealt >= 100L) return null
        if (bbPer100 != null && abs(bbPer100) >= 50.0) {
            val formattedBb = if (bbPer100 >= 0.0) {
                String.format(Locale.US, "+%.0f", bbPer100)
            } else {
                String.format(Locale.US, "%.0f", bbPer100)
            }
            return "Early sample ($handsDealt hands): Big BB/100 swings like $formattedBb are normal after a couple of large pots. Over 1,000+ hands, +5 to +15 BB/100 is already strong."
        }
        return "Early sample ($handsDealt hands): Early stats swing quickly and settle down after 100+ hands. Tap any stat to see a plain-English guide."
    }
}
