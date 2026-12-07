package com.example

import com.petpulse.app.data.model.CartItem
import com.petpulse.app.util.Pricing
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The money rules, pinned down.
 *
 * Every case here is a rule the shop charges by: Care 10%, Premium 15%, everything
 * else 0%, and a total that is the basket minus the discount plus delivery and never
 * goes negative. Pricing is pure Kotlin with no Android in it, which is the only
 * reason these can run as plain JVM tests - the same arithmetic used to live inline
 * in PetViewModel and in two checkout composables, where no test could reach it.
 */
class PricingTest {

    private fun item(priceInr: Double, quantity: Int) = CartItem(
        id = "cart-$priceInr-$quantity",
        itemId = "item-$priceInr",
        title = "Test item",
        subtitle = "",
        priceInr = priceInr,
        quantity = quantity
    )

    // ---- discount ----

    @Test
    fun carePlanTakesTenPercent() {
        assertEquals(100.0, Pricing.discountInr(1000.0, "care"), 0.0)
    }

    @Test
    fun premiumPlanTakesFifteenPercent() {
        assertEquals(150.0, Pricing.discountInr(1000.0, "premium"), 0.0)
    }

    @Test
    fun basicPlanHasNoDiscount() {
        assertEquals(0.0, Pricing.discountInr(1000.0, ""), 0.0)
        assertEquals(0.0, Pricing.discountInr(1000.0, "basic"), 0.0)
    }

    @Test
    fun unknownPlanHasNoDiscount() {
        // A plan value we do not recognise must never turn into a guessed discount.
        assertEquals(0.0, Pricing.discountInr(1000.0, "gold"), 0.0)
        assertEquals(0, Pricing.discountPercent("gold"))
    }

    @Test
    fun planKeyIsTrimmedAndCaseInsensitive() {
        // carePlan is edited by hand in the Firebase console, so spacing and case vary.
        assertEquals(15, Pricing.discountPercent("  Premium "))
        assertEquals(10, Pricing.discountPercent("CARE"))
        assertEquals(150.0, Pricing.discountInr(1000.0, " PREMIUM "), 0.0)
    }

    @Test
    fun discountScalesWithTheBasket() {
        assertEquals(33.333, Pricing.discountInr(333.33, "care"), 0.0001)
        assertEquals(0.0, Pricing.discountInr(0.0, "premium"), 0.0)
    }

    // ---- total ----

    @Test
    fun totalIsSubtotalPlusDeliveryMinusDiscount() {
        // 1000 basket, 40 delivery, 10% Care discount -> 940.
        assertEquals(940.0, Pricing.totalInr(1000.0, 40.0, 100.0), 0.0)
    }

    @Test
    fun totalIsNeverNegative() {
        // A discount larger than basket + fee floors at zero instead of going negative.
        assertEquals(0.0, Pricing.totalInr(100.0, 0.0, 500.0), 0.0)
        assertEquals(0.0, Pricing.totalInr(0.0, 0.0, 0.0), 0.0)
    }

    // ---- subtotal ----

    @Test
    fun subtotalMultipliesPriceByQuantity() {
        val cart = listOf(item(500.0, 2), item(250.0, 1))
        assertEquals(1250.0, Pricing.subtotalInr(cart), 0.0)
    }

    @Test
    fun emptyCartIsZero() {
        assertEquals(0.0, Pricing.subtotalInr(emptyList()), 0.0)
    }

    // ---- the three together, the way checkout does it ----

    @Test
    fun careOrderEndToEnd() {
        val cart = listOf(item(400.0, 2), item(200.0, 1)) // 1000
        val subtotal = Pricing.subtotalInr(cart)
        val discount = Pricing.discountInr(subtotal, "care")
        assertEquals(1000.0, subtotal, 0.0)
        assertEquals(100.0, discount, 0.0)
        assertEquals(940.0, Pricing.totalInr(subtotal, 40.0, discount), 0.0)
    }
}
