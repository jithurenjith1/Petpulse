package com.petpulse.app.util

import com.petpulse.app.data.model.CartItem

/**
 * Every rupee the marketplace charges, in one place.
 *
 * These are pure functions on purpose: no ViewModel, no Firestore, no Android. The
 * cart total was previously computed inline in three places (the order the customer
 * actually places, the cart sheet and the escrow checkout dialog), so a change to the
 * plan rules had to be made three times and could drift between what the customer saw
 * and what was charged. PricingTest pins the rules down.
 *
 * Percentages are kept as whole numbers and applied as `subtotal * percent / 100.0`
 * rather than `subtotal * 0.10`, so the result stays exact for the round amounts the
 * shop actually uses (1000.0 -> 100.0, not 100.00000000000001).
 */
object Pricing {

    /** Care plan discount, in percent of the pre-discount basket. */
    const val CARE_PERCENT = 10

    /** Premium plan discount, in percent of the pre-discount basket. */
    const val PREMIUM_PERCENT = 15

    /**
     * Pre-discount basket value: sum of (unit price x quantity).
     *
     * A negative quantity or price is not expected - the cart never produces one -
     * and is not silently corrected here, so a bad input stays visible instead of
     * quietly becoming a cheaper order.
     */
    fun subtotalInr(items: List<CartItem>): Double =
        items.sumOf { it.priceInr * it.quantity }

    /**
     * Discount percent for a plan key as stored on `users/{uid}.carePlan`
     * ("" / "care" / "premium"). Matching is trimmed and case-insensitive, and an
     * unrecognised plan is treated as Basic - 0%, never a guessed discount.
     */
    fun discountPercent(plan: String): Int = when (plan.trim().lowercase()) {
        "premium" -> PREMIUM_PERCENT
        "care" -> CARE_PERCENT
        else -> 0
    }

    /** The plan discount in rupees for a basket of [subtotal]. */
    fun discountInr(subtotal: Double, plan: String): Double =
        subtotal * discountPercent(plan) / 100.0

    /**
     * What the customer pays: basket, minus the plan discount, plus delivery.
     *
     * The subtraction happens before the fee is added, exactly as the original
     * inline expression did, so previously stored totals stay bit-identical. The
     * floor at zero is a guard, not a rule: with real inputs (discount never above
     * 15% of the basket, fee never negative) the result is already positive, and
     * Firestore rejects a negative totalInr anyway.
     */
    fun totalInr(subtotal: Double, deliveryFee: Double, discount: Double): Double =
        (subtotal - discount + deliveryFee).coerceAtLeast(0.0)
}
