package com.github.terminallauncher.core

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

sealed interface CalcResult {
    data class Value(val number: BigDecimal) : CalcResult {
        fun formatted(): String = number.setScale(10, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString().replace('.', ',')
    }
    data class Error(val message: String) : CalcResult
}

object Calculator {
    fun calculate(expression: String): CalcResult = try {
        val parser = ExpressionParser(expression)
        CalcResult.Value(parser.parse())
    } catch (error: CalcFailure) {
        CalcResult.Error(error.message ?: "espressione non valida: $expression")
    } catch (_: ArithmeticException) {
        CalcResult.Error("espressione non valida: $expression")
    }
}

private class CalcFailure(message: String) : RuntimeException(message)

private class ExpressionParser(private val input: String) {
    private var position = 0
    private val context = MathContext.DECIMAL128

    fun parse(): BigDecimal {
        val result = expression(0)
        skipSpaces()
        if (position != input.length) invalid()
        return result
    }

    private fun expression(depth: Int): BigDecimal {
        var result = term(depth)
        while (true) {
            result = when {
                take('+') -> result.add(term(depth), context)
                take('-') -> result.subtract(term(depth), context)
                else -> return result
            }
        }
    }

    private fun term(depth: Int): BigDecimal {
        var result = factor(depth)
        while (true) {
            result = when {
                take('*') -> result.multiply(factor(depth), context)
                take('/') -> {
                    val divisor = factor(depth)
                    if (divisor.signum() == 0) throw CalcFailure("divisione per zero")
                    result.divide(divisor, context)
                }
                else -> return result
            }
        }
    }

    private fun factor(depth: Int): BigDecimal {
        if (depth >= MAX_DEPTH) invalid()
        if (take('+')) return factor(depth + 1)
        if (take('-')) return factor(depth + 1).negate(context)
        if (take('(')) {
            val result = expression(depth + 1)
            if (!take(')')) throw CalcFailure("parentesi non chiusa")
            return result
        }
        return number()
    }

    private fun number(): BigDecimal {
        skipSpaces()
        if (position == input.length) throw CalcFailure("espressione incompleta")
        val start = position
        var separators = 0
        var digits = 0
        while (position < input.length && (input[position].isDigit() || input[position] == '.' || input[position] == ',')) {
            if (input[position].isDigit()) digits++ else separators++
            position++
        }
        if (digits == 0 || separators > 1) invalid()
        return input.substring(start, position).replace(',', '.').toBigDecimalOrNull(context) ?: invalid()
    }

    private fun take(char: Char): Boolean {
        skipSpaces()
        if (position >= input.length || input[position] != char) return false
        position++
        return true
    }

    private fun skipSpaces() {
        while (position < input.length && input[position].isWhitespace()) position++
    }

    private fun invalid(): Nothing = throw CalcFailure("espressione non valida: $input")

    private companion object { const val MAX_DEPTH = 100 }
}
