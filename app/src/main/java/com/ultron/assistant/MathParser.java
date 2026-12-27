package com.ultron.assistant;

import java.util.Locale;

public class MathParser {
    private final String expr;
    private int pos = 0;

    private MathParser(String raw) {
        this.expr = raw.toLowerCase(Locale.US)
            .replace("×", "*")
            .replace("÷", "/")
            .replace("−", "-")
            .replace("pi", String.valueOf(Math.PI))
            .replace("square root of", "sqrt")
            .replaceAll("\\s+", "");
    }

    public static double evaluate(String raw) {
        MathParser p = new MathParser(raw);
        double val = p.parseExpression();
        if (p.pos != p.expr.length() || !Double.isFinite(val)) {
            throw new IllegalArgumentException("Invalid expression");
        }
        return val;
    }

    private boolean eat(char ch) {
        if (pos < expr.length() && expr.charAt(pos) == ch) {
            pos++;
            return true;
        }
        return false;
    }

    private double parseExpression() {
        double v = parseTerm();
        while (pos < expr.length()) {
            if (eat('+')) v += parseTerm();
            else if (eat('-')) v -= parseTerm();
            else break;
        }
        return v;
    }

    private double parseTerm() {
        double v = parsePower();
        while (pos < expr.length()) {
            if (eat('*')) v *= parsePower();
            else if (eat('/')) {
                double d = parsePower();
                if (d == 0) throw new IllegalArgumentException("Division by zero");
                v /= d;
            } else if (eat('%')) {
                v %= parsePower();
            } else break;
        }
        return v;
    }

    private double parsePower() {
        double base = parseUnary();
        if (eat('^')) return Math.pow(base, parsePower());
        return base;
    }

    private double parseUnary() {
        if (eat('+')) return parseUnary();
        if (eat('-')) return -parseUnary();
        return parsePrimary();
    }

    private double parsePrimary() {
        if (eat('(')) {
            double v = parseExpression();
            if (!eat(')')) throw new IllegalArgumentException("Missing )");
            return v;
        }
        String[] fns = {"sqrt", "sin", "cos", "tan", "abs", "log", "ln", "round", "floor", "ceil"};
        for (String fn : fns) {
            if (expr.startsWith(fn, pos)) {
                pos += fn.length();
                double arg;
                if (eat('(')) {
                    arg = parseExpression();
                    if (!eat(')')) throw new IllegalArgumentException("Missing )");
                } else {
                    arg = parseUnary();
                }
                switch (fn) {
                    case "sqrt": return Math.sqrt(arg);
                    case "sin": return Math.sin(arg);
                    case "cos": return Math.cos(arg);
                    case "tan": return Math.tan(arg);
                    case "abs": return Math.abs(arg);
                    case "log": return Math.log10(arg);
                    case "ln": return Math.log(arg);
                    case "round": return Math.round(arg);
                    case "floor": return Math.floor(arg);
                    case "ceil": return Math.ceil(arg);
                }
            }
        }
        int start = pos;
        while (pos < expr.length() && (Character.isDigit(expr.charAt(pos)) || expr.charAt(pos) == '.')) {
            pos++;
        }
        if (pos > start) {
            return Double.parseDouble(expr.substring(start, pos));
        }
        if (pos < expr.length() && expr.charAt(pos) == 'e') {
            pos++;
            return Math.E;
        }
        throw new IllegalArgumentException("Unexpected token");
    }
}
