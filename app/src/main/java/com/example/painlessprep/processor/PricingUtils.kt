package com.example.painlessprep.processor

import java.math.BigDecimal
import java.math.RoundingMode


/**
 * Default price per square inch to use for testing purposes.
 */
private const val DEFAULT_PRICE_PER_SQUARE_INCH = 0.005

object PricingUtils {


    /**
     * Calculates the cost.
     */
    fun calculateWindowCost(length: Double, width: Double, pricePerSquareInch: Double = DEFAULT_PRICE_PER_SQUARE_INCH): Double {
        require(length.isFinite() && length >= 0.0)
        require(width.isFinite() && width >= 0.0)
        require(pricePerSquareInch.isFinite() && pricePerSquareInch > 0.0)

        return BigDecimal.valueOf(length)
            .multiply(BigDecimal.valueOf(width))
            .multiply(BigDecimal.valueOf(pricePerSquareInch))
            .setScale(2, RoundingMode.HALF_UP)
            .toDouble()
    }

}