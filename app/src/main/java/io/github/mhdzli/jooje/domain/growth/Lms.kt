package io.github.mhdzli.jooje.domain.growth

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Box-Cox power (L), median (M) and coefficient of variation (S) at one age or
 * length, as published in the WHO Child Growth Standards.
 */
data class Lms(val l: Double, val m: Double, val s: Double) {

    /** Measurement at z-score [z]: X = M·(1 + L·S·Z)^(1/L), or M·exp(S·Z) when L = 0. */
    fun valueAt(z: Double): Double =
        if (abs(l) < L_EPS) m * exp(s * z) else m * (1 + l * s * z).pow(1 / l)

    /** Plain LMS z-score: z = ((X/M)^L − 1) / (L·S), or ln(X/M)/S when L = 0. */
    fun zScore(x: Double): Double =
        if (abs(l) < L_EPS) ln(x / m) / s else ((x / m).pow(l) - 1) / (l * s)

    /**
     * The WHO "restricted" z-score used for weight-based indicators. The skewed
     * weight distribution makes plain LMS unreliable in the tails, so beyond ±3 SD
     * WHO measures distance in units of the gap between the 2 SD and 3 SD curves:
     *
     *   z > 3:  z* = 3 + (X − SD3) / (SD3 − SD2)
     *   z < −3: z* = −3 + (X − SD3neg) / (SD2neg − SD3neg)
     *
     * (WHO Child Growth Standards: Methods and development, 2006, chapter 7.)
     */
    fun zScoreRestricted(x: Double): Double {
        val z = zScore(x)
        return when {
            z > 3 -> {
                val sd3 = valueAt(3.0)
                3 + (x - sd3) / (sd3 - valueAt(2.0))
            }
            z < -3 -> {
                val sd3neg = valueAt(-3.0)
                -3 + (x - sd3neg) / (valueAt(-2.0) - sd3neg)
            }
            else -> z
        }
    }

    private companion object {
        const val L_EPS = 1e-9
    }
}

object Normal {
    /**
     * Standard normal cumulative distribution Φ(z), computed from erfc with the
     * Chebyshev fit from Numerical Recipes (relative error < 1.2e-7 everywhere),
     * which is far finer than a percentile label needs.
     */
    fun cdf(z: Double): Double = 0.5 * erfc(-z / sqrt(2.0))

    private fun erfc(x: Double): Double {
        val ax = abs(x)
        val t = 1.0 / (1.0 + 0.5 * ax)
        val r = t * exp(
            -ax * ax - 1.26551223 + t * (1.00002368 + t * (0.37409196 + t * (0.09678418 +
                t * (-0.18628806 + t * (0.27886807 + t * (-1.13520398 + t * (1.48851587 +
                    t * (-0.82215223 + t * 0.17087277)))))))),
        )
        return if (x >= 0) r else 2.0 - r
    }
}
