package org.openflow.engine.scripting

import org.openflow.core.common.CubicBezier
import kotlin.math.*

/**
 * Result of evaluating an expression with syntax diagnostics.
 */
sealed interface ExpressionEvalResult {
    data class Success(val value: Double, val evalTimeNanos: Long) : ExpressionEvalResult
    data class Error(val message: String, val position: Int) : ExpressionEvalResult
}

/**
 * Interface for evaluating procedural expressions on animation parameters.
 */
interface ExpressionEvaluator {
    fun evaluate(
        expression: String,
        time: Double,
        value: Double,
        variables: Map<String, Double> = emptyMap()
    ): Double

    fun evaluateChecked(
        expression: String,
        time: Double,
        value: Double,
        variables: Map<String, Double> = emptyMap()
    ): ExpressionEvalResult
}

/**
 * Pure Kotlin parser and evaluator supporting standard After Effects-style expressions.
 * Built-in variables: `time`, `value`, `PI`, `E`, plus optional variables map.
 * Built-in functions: `wiggle(freq, amp, [time])`, `linear(t, tMin, tMax, val1, val2)`,
 * `ease(t, tMin, tMax, val1, val2)`, `clamp(val, min, max)`, `sin(x)`, `cos(x)`,
 * `tan(x)`, `abs(x)`, `min(a, b)`, `max(a, b)`, `pow(base, exp)`, `sqrt(x)`, `exp(x)`,
 * `floor(x)`, `ceil(x)`, `round(x)`. `Math.` prefixes (e.g. `Math.sin`, `Math.PI`) are accepted.
 */
class PureKotlinExpressionEvaluator : ExpressionEvaluator {

    override fun evaluate(
        expression: String,
        time: Double,
        value: Double,
        variables: Map<String, Double>
    ): Double {
        return when (val result = evaluateChecked(expression, time, value, variables)) {
            is ExpressionEvalResult.Success -> result.value
            is ExpressionEvalResult.Error -> 0.0
        }
    }

    override fun evaluateChecked(
        expression: String,
        time: Double,
        value: Double,
        variables: Map<String, Double>
    ): ExpressionEvalResult {
        val sanitized = expression.trim()
        if (sanitized.isEmpty()) {
            return ExpressionEvalResult.Success(value = value, evalTimeNanos = 0L)
        }

        return try {
            val startNanos = System.nanoTime()
            val tokens = tokenize(sanitized)
            val context = HashMap<String, Double>(variables)
            context["time"] = time
            context["value"] = value
            context["PI"] = PI
            context["E"] = E
            context["tau"] = 2.0 * PI

            val parser = Parser(tokens, context, time, sanitized.length)
            val result = parser.parse()
            ExpressionEvalResult.Success(
                value = result,
                evalTimeNanos = System.nanoTime() - startNanos
            )
        } catch (e: ExpressionSyntaxException) {
            ExpressionEvalResult.Error(
                message = e.message ?: "Syntax error",
                position = e.position
            )
        }
    }

    private fun tokenize(input: String): List<Token> {
        val tokens = mutableListOf<Token>()
        var i = 0
        while (i < input.length) {
            val c = input[i]
            val start = i
            when {
                c.isWhitespace() -> i++
                c.isDigit() || (c == '.' && i + 1 < input.length && input[i + 1].isDigit()) -> {
                    var hasDot = false
                    while (i < input.length && (input[i].isDigit() || input[i] == '.')) {
                        if (input[i] == '.') {
                            if (hasDot) break
                            hasDot = true
                        }
                        i++
                    }
                    val number = input.substring(start, i).toDoubleOrNull()
                        ?: throw ExpressionSyntaxException("Invalid number", start)
                    tokens.add(Token(TokenType.NUMBER, start, number = number))
                }
                c.isLetter() || c == '_' || c == '$' -> {
                    val name = readIdentifier(input, start).also { i = it.second }.first
                    if (name == "Math" && i < input.length && input[i] == '.') {
                        val memberStart = i
                        i++
                        if (i >= input.length || !(input[i].isLetter() || input[i] == '_')) {
                            throw ExpressionSyntaxException("Expected Math member name", memberStart)
                        }
                        val (memberName, nextIndex) = readIdentifier(input, i)
                        i = nextIndex
                        tokens.add(Token(TokenType.IDENTIFIER, start, text = memberName))
                    } else {
                        tokens.add(Token(TokenType.IDENTIFIER, start, text = name))
                    }
                }
                c == '+' -> tokens.add(Token(TokenType.PLUS, start)).also { i++ }
                c == '-' -> tokens.add(Token(TokenType.MINUS, start)).also { i++ }
                c == '*' -> tokens.add(Token(TokenType.MULTIPLY, start)).also { i++ }
                c == '/' && i + 1 < input.length && input[i + 1] == '/' -> {
                    while (i < input.length && input[i] != '\n') i++
                }
                c == '/' && i + 1 < input.length && input[i + 1] == '*' -> {
                    val commentEnd = input.indexOf("*/", start + 2)
                    if (commentEnd < 0) {
                        throw ExpressionSyntaxException("Unterminated block comment", start)
                    }
                    i = commentEnd + 2
                }
                c == '/' -> tokens.add(Token(TokenType.DIVIDE, start)).also { i++ }
                c == '%' -> tokens.add(Token(TokenType.MODULO, start)).also { i++ }
                c == '(' -> tokens.add(Token(TokenType.LPAREN, start)).also { i++ }
                c == ')' -> tokens.add(Token(TokenType.RPAREN, start)).also { i++ }
                c == ',' -> tokens.add(Token(TokenType.COMMA, start)).also { i++ }
                c == ';' -> i++ // Statement terminator ignored in expression
                else -> throw ExpressionSyntaxException("Unexpected character '$c'", start)
            }
        }
        return tokens
    }

    private fun readIdentifier(input: String, start: Int): Pair<String, Int> {
        var i = start
        while (i < input.length && (input[i].isLetterOrDigit() || input[i] == '_' || input[i] == '$')) {
            i++
        }
        return input.substring(start, i) to i
    }

    private enum class TokenType {
        NUMBER, IDENTIFIER, PLUS, MINUS, MULTIPLY, DIVIDE, MODULO, LPAREN, RPAREN, COMMA
    }

    private data class Token(
        val type: TokenType,
        val position: Int,
        val number: Double = 0.0,
        val text: String = ""
    )

    private class ExpressionSyntaxException(message: String, val position: Int) : Exception(message)

    private class Parser(
        private val tokens: List<Token>,
        private val context: Map<String, Double>,
        private val currentTime: Double,
        private val sourceLength: Int
    ) {
        private var pos = 0

        fun parse(): Double {
            if (tokens.isEmpty()) return context["value"] ?: 0.0
            val result = parseExpression()
            val leftover = peek()
            if (leftover != null) {
                throw ExpressionSyntaxException("Unexpected token", leftover.position)
            }
            return result
        }

        private fun peek(): Token? = if (pos < tokens.size) tokens[pos] else null
        private fun consume(): Token = tokens[pos++]

        private fun parseExpression(): Double = parseAdditive()

        private fun parseAdditive(): Double {
            var left = parseMultiplicative()
            while (true) {
                when (peek()?.type) {
                    TokenType.PLUS -> {
                        consume()
                        left += parseMultiplicative()
                    }
                    TokenType.MINUS -> {
                        consume()
                        left -= parseMultiplicative()
                    }
                    else -> return left
                }
            }
        }

        private fun parseMultiplicative(): Double {
            var left = parseUnary()
            while (true) {
                when (peek()?.type) {
                    TokenType.MULTIPLY -> {
                        consume()
                        left *= parseUnary()
                    }
                    TokenType.DIVIDE -> {
                        consume()
                        val right = parseUnary()
                        left = if (right != 0.0) left / right else 0.0
                    }
                    TokenType.MODULO -> {
                        consume()
                        val right = parseUnary()
                        left = if (right != 0.0) left % right else 0.0
                    }
                    else -> return left
                }
            }
        }

        private fun parseUnary(): Double {
            return when (peek()?.type) {
                TokenType.PLUS -> {
                    consume()
                    parseUnary()
                }
                TokenType.MINUS -> {
                    consume()
                    -parseUnary()
                }
                else -> parsePrimary()
            }
        }

        private fun parsePrimary(): Double {
            val token = peek()
                ?: throw ExpressionSyntaxException("Unexpected end of expression", sourceLength)
            return when (token.type) {
                TokenType.NUMBER -> {
                    consume()
                    token.number
                }
                TokenType.IDENTIFIER -> {
                    consume()
                    if (peek()?.type == TokenType.LPAREN) {
                        parseFunctionCall(token.text)
                    } else {
                        context[token.text] ?: 0.0
                    }
                }
                TokenType.LPAREN -> {
                    consume()
                    val result = parseExpression()
                    expect(TokenType.RPAREN, "Expected ')'")
                    result
                }
                else -> throw ExpressionSyntaxException("Unexpected token", token.position)
            }
        }

        private fun expect(type: TokenType, message: String) {
            val token = peek()
            if (token == null) {
                throw ExpressionSyntaxException(message, sourceLength)
            }
            if (token.type != type) {
                throw ExpressionSyntaxException(message, token.position)
            }
            consume()
        }

        private fun parseFunctionCall(name: String): Double {
            consume() // consume '('
            val args = mutableListOf<Double>()
            if (peek()?.type != TokenType.RPAREN) {
                args.add(parseExpression())
                while (peek()?.type == TokenType.COMMA) {
                    consume() // consume ','
                    args.add(parseExpression())
                }
            }
            expect(TokenType.RPAREN, "Expected ')'")

            return evaluateBuiltin(name.lowercase(), args)
        }

        private fun evaluateBuiltin(name: String, args: List<Double>): Double {
            return when (name) {
                "wiggle" -> {
                    // wiggle(freq, amp, [t])
                    val freq = args.getOrElse(0) { 0.0 }
                    val amp = args.getOrElse(1) { 0.0 }
                    val t = args.getOrElse(2) { currentTime }
                    sampleWiggle(freq, amp, t)
                }
                "linear" -> {
                    // linear(t, tMin, tMax, val1, val2) or linear(t, val1, val2)
                    when (args.size) {
                        3 -> {
                            val t = args[0].coerceIn(0.0, 1.0)
                            args[1] + (args[2] - args[1]) * t
                        }
                        5 -> {
                            val t = args[0]
                            val tMin = args[1]
                            val tMax = args[2]
                            val val1 = args[3]
                            val val2 = args[4]
                            if (tMin == tMax) val1
                            else {
                                val progress = ((t - tMin) / (tMax - tMin)).coerceIn(0.0, 1.0)
                                val1 + (val2 - val1) * progress
                            }
                        }
                        else -> 0.0
                    }
                }
                "ease" -> {
                    // ease(t, tMin, tMax, val1, val2) with standard cubic bezier
                    if (args.size >= 5) {
                        val t = args[0]
                        val tMin = args[1]
                        val tMax = args[2]
                        val val1 = args[3]
                        val val2 = args[4]
                        if (tMin == tMax) val1
                        else {
                            val progress = ((t - tMin) / (tMax - tMin)).coerceIn(0.0, 1.0)
                            val eased = CubicBezier.solve(progress, 0.42, 0.0, 0.58, 1.0)
                            val1 + (val2 - val1) * eased
                        }
                    } else 0.0
                }
                "clamp" -> {
                    // clamp(val, min, max)
                    val v = args.getOrElse(0) { 0.0 }
                    val min = args.getOrElse(1) { 0.0 }
                    val max = args.getOrElse(2) { 1.0 }
                    v.coerceIn(min, max)
                }
                "sin" -> sin(args.getOrElse(0) { 0.0 })
                "cos" -> cos(args.getOrElse(0) { 0.0 })
                "tan" -> tan(args.getOrElse(0) { 0.0 })
                "abs" -> abs(args.getOrElse(0) { 0.0 })
                "sqrt" -> sqrt(args.getOrElse(0) { 0.0 }.coerceAtLeast(0.0))
                "exp" -> exp(args.getOrElse(0) { 0.0 })
                "pow" -> args.getOrElse(0) { 0.0 }.pow(args.getOrElse(1) { 1.0 })
                "min" -> min(args.getOrElse(0) { 0.0 }, args.getOrElse(1) { 0.0 })
                "max" -> max(args.getOrElse(0) { 0.0 }, args.getOrElse(1) { 0.0 })
                "floor" -> floor(args.getOrElse(0) { 0.0 })
                "ceil" -> ceil(args.getOrElse(0) { 0.0 })
                "round" -> args.getOrElse(0) { 0.0 }.roundToLong().toDouble()
                else -> 0.0
            }
        }

        private fun sampleWiggle(freq: Double, amp: Double, t: Double): Double {
            // Pseudo-random continuous noise using sinusoidal harmonics
            val w1 = sin(t * freq * 2.0 * PI)
            val w2 = sin(t * freq * 1.414 * PI + 1.23) * 0.5
            val w3 = sin(t * freq * 2.718 * PI + 4.56) * 0.25
            val normalized = (w1 + w2 + w3) / 1.75
            return normalized * amp
        }
    }
}
