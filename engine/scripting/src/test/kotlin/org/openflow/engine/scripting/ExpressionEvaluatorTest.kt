package org.openflow.engine.scripting

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ExpressionEvaluatorTest {

    private val evaluator = PureKotlinExpressionEvaluator()

    @Test
    fun testBasicArithmeticAndVariables() {
        val result = evaluator.evaluate("value + time * 10", time = 2.5, value = 50.0)
        assertEquals(75.0, result, 0.001)

        val complex = evaluator.evaluate("(10 + 20) * 2 - 5 / 2.5", time = 0.0, value = 0.0)
        assertEquals(58.0, complex, 0.001)
    }

    @Test
    fun testLinearAndClampFunctions() {
        val clamped = evaluator.evaluate("clamp(150, 0, 100)", time = 0.0, value = 0.0)
        assertEquals(100.0, clamped, 0.001)

        val lin = evaluator.evaluate("linear(time, 0, 10, 0, 100)", time = 5.0, value = 0.0)
        assertEquals(50.0, lin, 0.001)
    }

    @Test
    fun testWiggleFunction() {
        val w1 = evaluator.evaluate("value + wiggle(5, 20)", time = 1.0, value = 100.0)
        assertTrue(w1 in 70.0..130.0)
    }

    @Test
    fun testMalformedExpressionReturnsErrorWithPosition() {
        val expression = "value + (time * 2"
        val result = evaluator.evaluateChecked(expression, time = 1.0, value = 10.0)
        assertTrue(result is ExpressionEvalResult.Error)
        assertTrue(result.message.isNotBlank())
        assertEquals(expression.length, result.position)

        val unexpected = evaluator.evaluateChecked("value + ? 2", time = 0.0, value = 1.0)
        assertTrue(unexpected is ExpressionEvalResult.Error)
        assertEquals(8, unexpected.position)
    }

    @Test
    fun testCheckedWiggleIsDeterministicAndTimed() {
        val first = evaluator.evaluateChecked("value + wiggle(4, 10)", time = 1.5, value = 100.0)
        assertTrue(first is ExpressionEvalResult.Success)
        assertTrue(first.evalTimeNanos >= 0L)
        val second = evaluator.evaluateChecked("value + wiggle(4, 10)", time = 1.5, value = 100.0)
        assertTrue(second is ExpressionEvalResult.Success)
        assertEquals(first.value, second.value, 0.0)
    }

    @Test
    fun testExpBuiltinAndMathPrefix() {
        val exp = evaluator.evaluateChecked("exp(1.0)", time = 0.0, value = 0.0)
        assertTrue(exp is ExpressionEvalResult.Success)
        assertEquals(kotlin.math.E, exp.value, 0.001)
        val mathExp = evaluator.evaluateChecked("Math.exp(0.0)", time = 0.0, value = 0.0)
        assertTrue(mathExp is ExpressionEvalResult.Success)
        assertEquals(1.0, mathExp.value, 0.001)
    }

    @Test
    fun testInertiaBouncePresetExpressionShape() {
        val expression = "value + (velocity * amp) * sin(time * freq * 2.0 * PI) / exp(decay * time)"
        val result = evaluator.evaluateChecked(
            expression = expression,
            time = 0.25,
            value = 10.0,
            variables = mapOf("velocity" to 1.0, "amp" to 0.05, "freq" to 4.0, "decay" to 2.0)
        )
        assertTrue(result is ExpressionEvalResult.Success)
        assertTrue(result.value.isFinite())
        val zero = evaluator.evaluateChecked(
            expression = expression,
            time = 0.0,
            value = 10.0,
            variables = mapOf("velocity" to 1.0, "amp" to 0.05, "freq" to 4.0, "decay" to 2.0)
        )
        assertTrue(zero is ExpressionEvalResult.Success)
        assertEquals(10.0, zero.value, 0.0001)
    }
}
