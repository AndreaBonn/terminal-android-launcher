package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CalculatorTest {
    @Test fun arithmeticAndFormatting() {
        val cases = mapOf("2+3*4" to "14", "(2+3)*4" to "20", "1,5+2.5" to "4", "-3*-2" to "6", "10/4" to "2,5", "1/3" to "0,3333333333", "0.1+0.2" to "0,3")
        cases.forEach { (input, expected) -> assertEquals(input, expected, (Calculator.calculate(input) as CalcResult.Value).formatted()) }
    }
    @Test fun calculate_twentyDigitIntegers_staysExact() {
        assertEquals("12345678901234567891", (Calculator.calculate("12345678901234567890+1") as CalcResult.Value).formatted())
    }
    @Test fun invalidExpressionsReturnErrors() {
        val cases = mapOf("5/0" to "divisione per zero", "2+" to "espressione incompleta", "((1)" to "parentesi non chiusa")
        cases.forEach { (input, expected) -> assertEquals(expected, (Calculator.calculate(input) as CalcResult.Error).message) }
        listOf("2 3", "1.000,5", "(".repeat(10000)).forEach {
            assertTrue(Calculator.calculate(it) is CalcResult.Error)
        }
        assertTrue((Calculator.calculate("2 3") as CalcResult.Error).message.startsWith("espressione non valida:"))
        assertTrue((Calculator.calculate("1.000,5") as CalcResult.Error).message.startsWith("espressione non valida:"))
    }
}
