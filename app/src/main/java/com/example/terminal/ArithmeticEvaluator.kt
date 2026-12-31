package com.example.terminal

import kotlin.math.abs

/**
 * Clean standalone recursive-descent arithmetic parser (supports +, -, *, /, %, parentheses).
 */
object ArithmeticEvaluator {
    fun evaluate(raw: String): Double {
        val input = raw.replace(" ", "")
        if (input.isEmpty()) throw IllegalArgumentException("Empty expression")
        val parser = Parser(input)
        val result = parser.parseExpression()
        if (parser.hasRemaining()) {
            throw IllegalArgumentException("Unexpected '${parser.remaining()}'")
        }
        return result
    }

    private class Parser(private val src: String) {
        private var pos = 0

        fun hasRemaining(): Boolean = pos < src.length
        fun remaining(): String = src.substring(pos)

        private fun peek(): Char = if (pos < src.length) src[pos] else '\u0000'
        private fun eat(ch: Char): Boolean {
            if (peek() == ch) {
                pos++
                return true
            }
            return false
        }

        fun parseExpression(): Double {
            var x = parseTerm()
            while (true) {
                x = when {
                    eat('+') -> x + parseTerm()
                    eat('-') -> x - parseTerm()
                    else -> return x
                }
            }
        }

        private fun parseTerm(): Double {
            var x = parseFactor()
            while (true) {
                x = when {
                    eat('*') -> x * parseFactor()
                    eat('/') -> {
                        val d = parseFactor()
                        if (abs(d) < 1e-12) throw ArithmeticException("Division by zero")
                        x / d
                    }
                    eat('%') -> x % parseFactor()
                    else -> return x
                }
            }
        }

        private fun parseFactor(): Double {
            if (eat('+')) return parseFactor()
            if (eat('-')) return -parseFactor()
            if (eat('(')) {
                val inner = parseExpression()
                if (!eat(')')) throw IllegalArgumentException("Missing closing parenthesis")
                return inner
            }
            val start = pos
            while (peek().isDigit() || peek() == '.') pos++
            if (start == pos) throw IllegalArgumentException("Unexpected character '${peek()}'")
            return src.substring(start, pos).toDouble()
        }
    }
}
