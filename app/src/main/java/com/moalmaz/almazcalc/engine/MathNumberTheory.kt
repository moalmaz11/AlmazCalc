package com.moalmaz.almazcalc.engine

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import kotlin.math.*
import kotlin.random.Random

/** Integer and combinatorial helpers (factorial, gamma, nPr, nCr, gcd, lcm, prime factors). Moved out of MathEngine. */
internal object MathNumberTheory {
    fun factorial(n: Double): Double {
        if (n < 0.0 && n == floor(n)) throw IllegalArgumentException("Math Error")
        if (n == floor(n) && n >= 0.0 && n <= 170.0) {
            var res = 1.0
            for (i in 2..n.toInt()) res *= i
            return res
        }
        return gamma(n + 1.0)
    }

    fun nPr(n: Double, r: Double): Double {
        if (n < 0 || r < 0 || r > n || n != floor(n) || r != floor(r)) {
            throw IllegalArgumentException("Math Error")
        }
        var res = 1.0
        for (i in 0 until r.toInt()) res *= (n - i)
        return res
    }

    fun nCr(n: Double, r: Double): Double {
        if (n < 0 || r < 0 || r > n || n != floor(n) || r != floor(r)) {
            throw IllegalArgumentException("Math Error")
        }
        val k = min(r.toInt(), (n - r).toInt())
        var res = 1.0
        for (i in 1..k) res = res * (n - k + i) / i
        return res
    }

    fun gcd(aIn: Long, bIn: Long): Long {
        var a = abs(aIn)
        var b = abs(bIn)
        while (b != 0L) {
            val t = b
            b = a % b
            a = t
        }
        return a
    }

    fun lcm(aIn: Long, bIn: Long): Long {
        if (aIn == 0L || bIn == 0L) return 0L
        return abs(aIn / gcd(aIn, bIn) * bIn)
    }

    fun primeFactorize(value: Double): String {
        if (value != floor(value) || value < 2.0 || value > 1e12) {
            return MathFormat.formatDecimal(value, 10)
        }
        var n = value.toLong()
        val factors = mutableListOf<Pair<Long, Int>>()
        var d = 2L
        while (d * d <= n) {
            var count = 0
            while (n % d == 0L) {
                n /= d
                count++
            }
            if (count > 0) factors.add(d to count)
            d = if (d == 2L) 3L else d + 2L
        }
        if (n > 1L) factors.add(n to 1)
        return factors.joinToString(" × ") { (prime, exp) ->
            if (exp == 1) "$prime" else "$prime${MathFormat.toSuperscript(exp)}"
        }
    }

    private fun gamma(zInput: Double): Double {
        val g = 7.0
        val p = doubleArrayOf(
            0.99999999999980993,
            676.5203681218851,
            -1259.1392167224028,
            771.32342877765313,
            -176.61502916214059,
            12.507343278686905,
            -0.13857109526572012,
            9.9843695780195716e-6,
            1.5056327351493116e-7
        )
        return if (zInput < 0.5) {
            PI / (sin(PI * zInput) * gamma(1.0 - zInput))
        } else {
            val z = zInput - 1.0
            var x = p[0]
            for (i in 1 until p.size) x += p[i] / (z + i)
            val t = z + g + 0.5
            sqrt(2.0 * PI) * t.pow(z + 0.5) * exp(-t) * x
        }
    }
}
