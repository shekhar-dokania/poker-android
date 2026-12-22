package com.example.clubpoker

import com.example.clubpoker.billing.PLAY_BILLING_SKUS
import com.example.clubpoker.billing.StoreProductInfo
import com.example.clubpoker.data.CreditPackItem
import com.example.clubpoker.ui.billing.BillingHistoryFilter
import com.example.clubpoker.ui.billing.HOSTING_CREDITS_DISCLOSURE
import com.example.clubpoker.ui.billing.PurchaseMode
import com.example.clubpoker.ui.billing.TopUpIdempotencyTracker
import com.example.clubpoker.ui.billing.computePackHostingHours
import com.example.clubpoker.ui.billing.formatBillingErrorMessage
import com.example.clubpoker.ui.billing.formatBillingTimestamp
import com.example.clubpoker.ui.billing.formatCredits
import com.example.clubpoker.ui.billing.formatHourlyRateSubtitle
import com.example.clubpoker.ui.billing.formatSignedCreditDelta
import com.example.clubpoker.ui.billing.normalizePromoCodeInput
import com.example.clubpoker.ui.billing.resolvePackDisplayPrice
import com.example.clubpoker.ui.billing.resolvePurchaseMode
import com.example.clubpoker.ui.billing.validatePromoCodeInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class BillingUiLogicTest {

    @Test
    fun creditFormattingHandlesStarterGrantsTickDecrementsZeroAndNegatives() {
        assertEquals("4.00", formatCredits(400L))
        assertEquals("3.75", formatCredits(375L))
        assertEquals("0.25", formatCredits(25L))
        assertEquals("0.00", formatCredits(0L))
        assertEquals("125.00", formatCredits(12_500L))
        assertEquals("-0.25", formatCredits(-25L))
        assertEquals("-10.05", formatCredits(-1_005L))
    }

    @Test
    fun ledgerDeltaFormattingPrefixesPlusAndMinusAccurately() {
        assertEquals("+4.00 Credits", formatSignedCreditDelta(400L))
        assertEquals("+10.00 Credits", formatSignedCreditDelta(1_000L))
        assertEquals("-0.25 Credits", formatSignedCreditDelta(-25L))
        assertEquals("-1.50 Credits", formatSignedCreditDelta(-150L))
        assertEquals("0.00 Credits", formatSignedCreditDelta(0L))
    }

    @Test
    fun hourlyRateSubtitleFormatsFlatOneCreditPerHourRate() {
        assertEquals(
            "Rate: 1.00 Credit/hr (0.25 / 15m)",
            formatHourlyRateSubtitle(hourlyRateCentiCredits = 100L, tickCostCentiCredits = 25L),
        )
    }

    @Test
    fun promoCodeValidationNormalizesAndRejectsInvalidInputs() {
        assertEquals("HOMEGAME10", normalizePromoCodeInput("  homegame10 "))
        assertEquals("BETA-20_OK", normalizePromoCodeInput("beta-20_ok"))

        assertNull(validatePromoCodeInput("HOMEGAME10"))
        assertNull(validatePromoCodeInput("  friends_50-beta "))
        assertNull(validatePromoCodeInput("A".repeat(64)))

        assertNotNull(validatePromoCodeInput(""))
        assertNotNull(validatePromoCodeInput("   "))
        assertNotNull(validatePromoCodeInput("A".repeat(65)))
        assertNotNull(validatePromoCodeInput("BAD CODE!"))
        assertNotNull(validatePromoCodeInput("PROMO@2026"))
    }

    @Test
    fun packHostingHoursCalculationsMatchFlatRate() {
        assertEquals(10L, computePackHostingHours(1_000L, 100L))
        assertEquals(45L, computePackHostingHours(4_500L, 100L))
        assertEquals(125L, computePackHostingHours(12_500L, 100L))
        assertEquals(0L, computePackHostingHours(0L, 100L))
        assertEquals(0L, computePackHostingHours(-100L, 100L))
        // Fallback to default 100 centi/hr if server reports non-positive rate
        assertEquals(10L, computePackHostingHours(1_000L, 0L))
    }

    @Test
    fun topUpIdempotencyTrackerReusesKeyUntilResolved() {
        var seq = 0
        val tracker = TopUpIdempotencyTracker { "uuid-${++seq}" }

        val firstAttemptKey = tracker.keyForAttempt("pack_starter_10")
        assertEquals("uuid-1", firstAttemptKey)

        // Retry after transient failure reuses exact same UUID
        val retryKey = tracker.keyForAttempt("pack_starter_10")
        assertEquals(firstAttemptKey, retryKey)

        // Independent SKU gets its own stable key
        val otherSkuKey = tracker.keyForAttempt("pack_regular_45")
        assertEquals("uuid-2", otherSkuKey)
        assertNotEquals(firstAttemptKey, otherSkuKey)

        // Resolving starter pack clears only that SKU so next purchase gets a fresh UUID
        tracker.markResolved("pack_starter_10")
        assertNull(tracker.peekKey("pack_starter_10"))
        assertEquals("uuid-2", tracker.peekKey("pack_regular_45"))

        val secondPurchaseKey = tracker.keyForAttempt("pack_starter_10")
        assertEquals("uuid-3", secondPurchaseKey)
    }

    @Test
    fun billingErrorFormatterAndHistoryFiltersAndTimestampsWorkCleanly() {
        assertTrue(
            formatBillingErrorMessage("HTTP 409 (promo_already_redeemed): already redeemed")
                .contains("already redeemed"),
        )
        assertTrue(
            formatBillingErrorMessage("HTTP 404 (promo_not_found): unknown")
                .contains("not found"),
        )
        assertTrue(
            formatBillingErrorMessage("HTTP 409 (promo_exhausted): max reached")
                .contains("redemption limit"),
        )
        assertTrue(
            formatBillingErrorMessage("HTTP 403 (beta_purchase_disabled): disabled")
                .contains("disabled"),
        )
        assertTrue(
            formatBillingErrorMessage("HTTP 409 (receipt_conflict): conflict")
                .contains("conflicts"),
        )

        assertEquals(listOf("all", "credits", "charges"), BillingHistoryFilter.entries.map { it.apiKind })
        assertEquals("—", formatBillingTimestamp(0L))
        assertTrue(
            formatBillingTimestamp(1765468800L, TimeZone.getTimeZone("UTC")).contains("2025"),
        )
    }

    @Test
    fun purchaseModeGatingPrefersStoreIapAndOnlyFallsBackToBetaWhenCatalogAllows() {
        assertEquals(
            PurchaseMode.StoreIap,
            resolvePurchaseMode(hasStoreProduct = true, betaPurchaseEnabled = false),
        )
        assertEquals(
            PurchaseMode.StoreIap,
            resolvePurchaseMode(hasStoreProduct = true, betaPurchaseEnabled = true),
        )
        assertEquals(
            PurchaseMode.BetaSandbox,
            resolvePurchaseMode(hasStoreProduct = false, betaPurchaseEnabled = true),
        )
        assertEquals(
            PurchaseMode.Unavailable,
            resolvePurchaseMode(hasStoreProduct = false, betaPurchaseEnabled = false),
        )
        assertEquals(
            PurchaseMode.Unavailable,
            resolvePurchaseMode(hasStoreProduct = false, betaPurchaseEnabled = true, allowDevBilling = false),
        )
        assertEquals(
            PurchaseMode.StoreIap,
            resolvePurchaseMode(hasStoreProduct = true, betaPurchaseEnabled = true, allowDevBilling = false),
        )
        assertEquals(
            PurchaseMode.BetaSandbox,
            resolvePurchaseMode(hasStoreProduct = false, betaPurchaseEnabled = true, allowDevBilling = true),
        )
    }

    @Test
    fun localizedStorePriceOverridesCatalogFallbackPrice() {
        val pack = CreditPackItem(
            sku = "pack_starter_10",
            title = "Starter Pack",
            subtitle = "10 hosting hours",
            centiCredits = 1_000L,
            credits = 10L,
            estimatedHours = 10L,
            displayPrice = "$4.99",
            currency = "USD",
        )
        val localized = mapOf(
            "pack_starter_10" to StoreProductInfo(
                sku = "pack_starter_10",
                formattedPrice = "€5,49",
                priceCurrencyCode = "EUR",
            ),
        )

        assertEquals("€5,49", resolvePackDisplayPrice(pack, localized))
        assertEquals("$4.99", resolvePackDisplayPrice(pack, emptyMap()))
        assertEquals(
            listOf("pack_starter_10", "pack_regular_45", "pack_club_125"),
            PLAY_BILLING_SKUS,
        )
    }

    @Test
    fun hostingCreditsDisclosureCopyMatchesStoreComplianceCopyVerbatim() {
        assertEquals(
            "Hosting Credits pay for private table hosting time only; no cash value, cannot be exchanged for chips or cash",
            HOSTING_CREDITS_DISCLOSURE,
        )
    }
}
