package com.aichatbot.tool;

import dev.langchain4j.agent.tool.Tool;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.script.ScriptEngine;
import javax.script.ScriptEngineManager;
import javax.script.ScriptException;

/**
 * 计算器工具 —— 双引擎策略: 优先使用 JavaScript ScriptEngine (支持复杂表达式),
 * 不可用时回退到内置的递归下降解析器 (支持基本四则运算和幂运算).
 */
@Slf4j
@Component
public class CalculatorTool {

    @Tool("执行数学计算。参数 expression 为数学表达式，支持加减乘除、括号、幂运算等，如 '2+3*4', '(10+5)*2', 'Math.pow(2,8)'")
    public String calculate(String expression) {
        log.info("Calculator tool invoked: expression={}", expression);
        try {
            ScriptEngineManager manager = new ScriptEngineManager();
            ScriptEngine engine = manager.getEngineByName("JavaScript");

            if (engine == null) {
                return fallbackCalculate(expression);
            }

            Object result = engine.eval(expression);
            return String.format("计算结果：%s = %s", expression, result.toString());
        } catch (ScriptException e) {
            log.warn("Script engine failed for expression: {}", expression, e);
            return fallbackCalculate(expression);
        } catch (Exception e) {
            log.error("Calculation failed for expression: {}", expression, e);
            return "计算失败：" + e.getMessage() + "。请检查表达式是否正确。";
        }
    }

    /**
     * Fallback calculation for simple arithmetic when JavaScript engine is unavailable
     */
    private String fallbackCalculate(String expression) {
        try {
            // Very basic arithmetic parser
            String cleaned = expression.replaceAll("\\s+", "");
            double result = evalBasic(cleaned);
            return String.format("计算结果：%s = %s", expression, formatResult(result));
        } catch (Exception e) {
            return "计算失败：表达式格式不正确，请使用基本的数学表达式。如 2+3*4";
        }
    }

    private double evalBasic(String expr) throws Exception {
        return new Object() {
            int pos = -1, ch;

            void nextChar() {
                ch = (++pos < expr.length()) ? expr.charAt(pos) : -1;
            }

            boolean eat(int charToEat) {
                while (ch == ' ') nextChar();
                if (ch == charToEat) {
                    nextChar();
                    return true;
                }
                return false;
            }

            double parse() {
                nextChar();
                double x = parseExpression();
                if (pos < expr.length()) throw new RuntimeException("Unexpected: " + (char) ch);
                return x;
            }

            double parseExpression() {
                double x = parseTerm();
                for (;;) {
                    if (eat('+')) x += parseTerm();
                    else if (eat('-')) x -= parseTerm();
                    else return x;
                }
            }

            double parseTerm() {
                double x = parseFactor();
                for (;;) {
                    if (eat('*')) x *= parseFactor();
                    else if (eat('/')) x /= parseFactor();
                    else if (eat('%')) x %= parseFactor();
                    else return x;
                }
            }

            double parseFactor() {
                if (eat('+')) return parseFactor();
                if (eat('-')) return -parseFactor();

                double x;
                int startPos = this.pos;
                if (eat('(')) {
                    x = parseExpression();
                    eat(')');
                } else if ((ch >= '0' && ch <= '9') || ch == '.') {
                    while ((ch >= '0' && ch <= '9') || ch == '.') nextChar();
                    x = Double.parseDouble(expr.substring(startPos, this.pos));
                } else {
                    throw new RuntimeException("Unexpected: " + (char) ch);
                }

                if (eat('^')) x = Math.pow(x, parseFactor());
                return x;
            }
        }.parse();
    }

    private String formatResult(double result) {
        if (result == Math.floor(result) && !Double.isInfinite(result)) {
            return String.valueOf((long) result);
        }
        return String.valueOf(Math.round(result * 10000.0) / 10000.0);
    }
}
