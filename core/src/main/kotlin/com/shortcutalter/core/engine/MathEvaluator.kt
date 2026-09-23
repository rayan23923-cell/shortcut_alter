package com.shortcutalter.core.engine

import kotlin.math.pow

/** Recursive-descent evaluator for `+ - * / % ^`, parentheses and unary minus. */
object MathEvaluator {
    fun evaluate(expression: String): Double = Parser(expression).parse()

    private class Parser(private val src: String) {
        private var pos = 0

        fun parse(): Double {
            val value = expr()
            skipSpaces()
            if (pos < src.length) fail("Unexpected '${src[pos]}'")
            return value
        }

        private fun expr(): Double {
            var value = term()
            while (true) {
                value = when {
                    eat('+') -> value + term()
                    eat('-') -> value - term()
                    else -> return value
                }
            }
        }

        private fun term(): Double {
            var value = power()
            while (true) {
                value = when {
                    eat('*') -> value * power()
                    eat('/') -> power().let { d -> if (d == 0.0) fail("Division by zero") else value / d }
                    eat('%') -> power().let { d -> if (d == 0.0) fail("Division by zero") else value % d }
                    else -> return value
                }
            }
        }

        // Right-associative: 2^3^2 == 2^(3^2).
        private fun power(): Double {
            val base = unary()
            return if (eat('^')) base.pow(power()) else base
        }

        private fun unary(): Double = when {
            eat('-') -> -unary()
            eat('+') -> unary()
            else -> primary()
        }

        private fun primary(): Double {
            if (eat('(')) {
                val value = expr()
                if (!eat(')')) fail("Missing ')'")
                return value
            }
            skipSpaces()
            val start = pos
            while (pos < src.length && (src[pos].isDigit() || src[pos] == '.')) pos++
            if (start == pos) fail(if (pos < src.length) "Unexpected '${src[pos]}'" else "Unexpected end of expression")
            return src.substring(start, pos).toDoubleOrNull() ?: fail("Invalid number '${src.substring(start, pos)}'")
        }

        private fun eat(c: Char): Boolean {
            skipSpaces()
            if (pos < src.length && src[pos] == c) {
                pos++
                return true
            }
            return false
        }

        private fun skipSpaces() {
            while (pos < src.length && src[pos].isWhitespace()) pos++
        }

        private fun fail(message: String): Nothing = throw ShortcutException("Math: $message")
    }
}
