package com.example.painlessprep

import com.example.painlessprep.processor.PricingUtils
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.exp


class PricingUnitTest {

    @Test
    fun testCalculateWindowCost() {
        val length = 12.45
        val width = 7.23
        val pricing = 0.005

        val cost = PricingUtils.calculateWindowCost(length,width, pricing);
        val expectedCost = 0.45
        assertEquals(expectedCost, cost, 0.0);
    }
}
