package rars.simulator;

import rars.Globals;
import rars.riscv.hardware.AddressErrorException;
import rars.riscv.hardware.ControlAndStatusRegisterFile;
import rars.riscv.hardware.FloatingPointRegisterFile;
import rars.riscv.hardware.Memory;
import rars.riscv.hardware.Register;
import rars.riscv.hardware.RegisterFile;
import rars.util.Binary;

import java.util.ArrayList;
import java.util.List;

/**
 * Represents a conditional breakpoint with an optional boolean expression
 * on registers/memory and a hit count threshold N (break on every N-th matching hit).
 */
public final class BreakpointCondition {
    private final String expression;
    private final int hitCount;
    private int currentHits = 0;
    private int totalHits = 0;
    private final ExprNode compiled;

    public BreakpointCondition(String expression, int hitCount) {
        if (hitCount < 1) {
            throw new IllegalArgumentException("Hit count N must be >= 1");
        }
        this.expression = expression == null ? "" : expression.trim();
        this.hitCount = hitCount;
        this.compiled = this.expression.isEmpty() ? null : parseOr(this.expression);
    }

    public String getExpression() {
        return expression;
    }

    public int getHitCount() {
        return hitCount;
    }

    public int getCurrentHits() {
        return currentHits;
    }

    public int getTotalHits() {
        return totalHits;
    }

    public void resetHits() {
        currentHits = 0;
        totalHits = 0;
    }

    public boolean isTrivial() {
        return expression.isEmpty() && hitCount == 1;
    }

    private static java.util.function.ToIntFunction<String> capabilityResolver;
    private static java.util.function.ToIntFunction<String> breakpointHitsResolver;
    private static java.util.function.Function<String, Integer> symbolResolver;

    public static void setCapabilityResolver(java.util.function.ToIntFunction<String> resolver) {
        capabilityResolver = resolver;
    }

    public static void setBreakpointHitsResolver(java.util.function.ToIntFunction<String> resolver) {
        breakpointHitsResolver = resolver;
    }

    public static void setSymbolResolver(java.util.function.Function<String, Integer> resolver) {
        symbolResolver = resolver;
    }

    public static final class EvalResult {
        public final int value;
        public final boolean unsigned;
        public EvalResult(int value, boolean unsigned) {
            this.value = value;
            this.unsigned = unsigned;
        }
    }

    /**
     * Evaluates a value expression and returns both the 32-bit value and whether it is unsigned.
     */
    public static EvalResult evalValueResult(String expr) throws AddressErrorException {
        ValNode node = parseValue(expr);
        return new EvalResult(node.eval(), node.isUnsigned());
    }

    /**
     * Evaluates a value expression (register, mem[...], cap(...), or integer literal) against current simulator state.
     */
    public static int evalValue(String expr) throws AddressErrorException {
        return parseValue(expr).eval();
    }

    /**
     * Evaluates a boolean condition expression (supporting '!', comparisons, '&&', '||', and truthy integer expressions).
     */
    public static boolean evalCondition(String expr) {
        if (expr == null || expr.trim().isEmpty()) {
            throw new IllegalArgumentException("Empty condition expression");
        }
        return parseOr(expr.trim(), true).eval();
    }

    /**
     * Evaluates condition (if any) and hit count; returns true when execution should break.
     */
    public boolean shouldBreak() {
        if (compiled != null && !compiled.eval()) {
            return false;
        }
        currentHits++;
        totalHits++;
        if (currentHits >= hitCount) {
            currentHits = 0;
            return true;
        }
        return false;
    }

    public String formatSummary() {
        StringBuilder sb = new StringBuilder();
        if (!expression.isEmpty()) {
            sb.append("Condition: ").append(expression);
        } else {
            sb.append("Unconditional");
        }
        if (hitCount > 1) {
            sb.append(" (break after ").append(hitCount).append(" hits, current: ").append(currentHits).append(')');
        }
        return sb.toString();
    }

    // --- Expression AST & Parser ---

    private interface ExprNode {
        boolean eval();
    }

    private interface ValNode {
        int eval() throws AddressErrorException;
        default boolean isUnsigned() { return false; }
    }

    private static ExprNode parseOr(String s) {
        return parseOr(s, false);
    }

    private static ExprNode parseOr(String s, boolean allowTruthy) {
        List<String> parts = splitTopLevel(s, "||");
        if (parts.size() == 1) {
            return parseAnd(parts.get(0), allowTruthy);
        }
        List<ExprNode> children = new ArrayList<>();
        for (String p : parts) {
            children.add(parseAnd(p, allowTruthy));
        }
        return () -> {
            for (ExprNode c : children) {
                if (c.eval()) {
                    return true;
                }
            }
            return false;
        };
    }

    private static ExprNode parseAnd(String s, boolean allowTruthy) {
        List<String> parts = splitTopLevel(s, "&&");
        if (parts.size() == 1) {
            return parseComparison(parts.get(0), allowTruthy);
        }
        List<ExprNode> children = new ArrayList<>();
        for (String p : parts) {
            children.add(parseComparison(p, allowTruthy));
        }
        return () -> {
            for (ExprNode c : children) {
                if (!c.eval()) {
                    return false;
                }
            }
            return true;
        };
    }

    private static ExprNode parseComparison(String raw, boolean allowTruthy) {
        String s = stripOuterParens(raw.trim());
        if (s.startsWith("!") && !s.startsWith("!=")) {
            ExprNode inner = parseOr(s.substring(1).trim(), allowTruthy);
            return () -> !inner.eval();
        }
        String[] ops = {"<=u", ">=u", "<u", ">u", "==", "!=", "<=", ">=", "<", ">"};
        for (String op : ops) {
            int idx = findTopLevelOp(s, op);
            if (idx >= 0) {
                String lhsStr = s.substring(0, idx).trim();
                String rhsStr = s.substring(idx + op.length()).trim();
                if (lhsStr.isEmpty() || rhsStr.isEmpty()) {
                    throw new IllegalArgumentException("Missing operand around '" + op + "' in: " + s);
                }
                ValNode lhs = parseValue(lhsStr);
                ValNode rhs = parseValue(rhsStr);
                final boolean unsignedCmp = lhs.isUnsigned() || rhs.isUnsigned();
                return () -> {
                    try {
                        int a = lhs.eval();
                        int b = rhs.eval();
                        switch (op) {
                            case "==": return a == b;
                            case "!=": return a != b;
                            case "<":  return unsignedCmp ? Integer.compareUnsigned(a, b) < 0 : a < b;
                            case "<=": return unsignedCmp ? Integer.compareUnsigned(a, b) <= 0 : a <= b;
                            case ">":  return unsignedCmp ? Integer.compareUnsigned(a, b) > 0 : a > b;
                            case ">=": return unsignedCmp ? Integer.compareUnsigned(a, b) >= 0 : a >= b;
                            case "<u": return Integer.compareUnsigned(a, b) < 0;
                            case "<=u": return Integer.compareUnsigned(a, b) <= 0;
                            case ">u": return Integer.compareUnsigned(a, b) > 0;
                            case ">=u": return Integer.compareUnsigned(a, b) >= 0;
                            default: return false;
                        }
                    } catch (AddressErrorException aee) {
                        return false;
                    }
                };
            }
        }
        if (allowTruthy) {
            ValNode val = parseValue(s);
            return () -> {
                try {
                    return val.eval() != 0;
                } catch (AddressErrorException aee) {
                    return false;
                }
            };
        }
        throw new IllegalArgumentException("Expected comparison operator (==, !=, <, <=, >, >=) in: " + s);
    }

    private static ValNode parseValue(String raw) {
        String s = stripOuterParens(raw.trim());
        if (s.isEmpty()) {
            throw new IllegalArgumentException("Empty value expression");
        }

        // Memory dereference: mem[expr], mem8[expr], mem8u[expr], mem16[expr], mem16u[expr], mem32[expr], *(expr)
        String lower = s.toLowerCase();
        if (lower.startsWith("*(") && s.endsWith(")")) {
            ValNode addrNode = parseAddrExpr(s.substring(2, s.length() - 1));
            return () -> Globals.memory.getWordNoNotify(addrNode.eval());
        }
        if (lower.startsWith("mem")) {
            int lb = s.indexOf('[');
            int rb = s.lastIndexOf(']');
            if (lb > 0 && rb == s.length() - 1) {
                String prefix = lower.substring(3, lb).trim();
                ValNode addrNode = parseAddrExpr(s.substring(lb + 1, rb));
                return readMemoryWithWidth("mem" + prefix, prefix, addrNode);
            }
        }
        if (lower.startsWith("stack")) {
            int lb = s.indexOf('[');
            int rb = s.lastIndexOf(']');
            if (lb > 0 && rb == s.length() - 1) {
                String prefix = lower.substring(5, lb).trim();
                ValNode offsetNode = parseAddrExpr(s.substring(lb + 1, rb));
                ValNode addrNode = () -> (int) RegisterFile.getRegisters()[RegisterFile.STACK_POINTER_REGISTER].getValueNoNotify() + offsetNode.eval();
                return readMemoryWithWidth("stack" + prefix, prefix, addrNode);
            }
        }
        if (lower.startsWith("frame[")) {
            int rb = s.indexOf(']', 6);
            if (rb > 6) {
                ValNode idxNode = parseAddrExpr(s.substring(6, rb));
                String tail = s.substring(rb + 1).trim();
                if (tail.startsWith(".")) {
                    String field = tail.substring(1).trim().toLowerCase();
                    return () -> evalFrameField(idxNode.eval(), field);
                }
                if (tail.startsWith("[") && tail.endsWith("]")) {
                    ValNode offsetNode = parseAddrExpr(tail.substring(1, tail.length() - 1));
                    return () -> {
                        int k = idxNode.eval();
                        int base = CallStack.getInstance().getFrameSpLow(k);
                        return Globals.memory.getWordNoNotify(base + offsetNode.eval());
                    };
                }
            }
        }

        // Address / arithmetic expression (literal, register, or reg +/- offset)
        return parseAddrExpr(s);
    }

    private static ValNode readMemoryWithWidth(String label, String prefix, ValNode addrNode) {
        switch (prefix) {
            case "":
            case "32":
                return () -> Globals.memory.getWordNoNotify(addrNode.eval());
            case "8":
                return () -> {
                    int a = addrNode.eval();
                    return (byte) ((Globals.memory.getWordNoNotify(a & ~3) >>> ((a & 3) * 8)) & 0xFF);
                };
            case "8u":
                return () -> {
                    int a = addrNode.eval();
                    return (Globals.memory.getWordNoNotify(a & ~3) >>> ((a & 3) * 8)) & 0xFF;
                };
            case "16":
                return () -> {
                    int a = addrNode.eval();
                    if ((a & 3) <= 2) {
                        return (short) ((Globals.memory.getWordNoNotify(a & ~3) >>> ((a & 3) * 8)) & 0xFFFF);
                    }
                    return (short) Globals.memory.getHalf(a);
                };
            case "16u":
                return () -> {
                    int a = addrNode.eval();
                    if ((a & 3) <= 2) {
                        return (Globals.memory.getWordNoNotify(a & ~3) >>> ((a & 3) * 8)) & 0xFFFF;
                    }
                    return Globals.memory.getHalf(a) & 0xFFFF;
                };
            default:
                throw new IllegalArgumentException("Unknown memory width '" + label + "'");
        }
    }

    private static int evalFrameField(int k, String field) {
        CallStack cs = CallStack.getInstance();
        CallStack.Frame f = cs.getFrame(k);
        switch (field) {
            case "sp": return f.getSpAtEntry();
            case "fp": return f.getFpAtEntry();
            case "pc": return f.getEntryPC();
            case "ra": return f.getReturnPC();
            case "callsite": return f.getCallSitePC();
            case "size": return cs.getFrameSize(k);
            default: throw new IllegalArgumentException("Unknown frame field: '" + field + "'");
        }
    }

    private static ValNode parseAddrExpr(String raw) {
        String s = stripOuterParens(raw.trim());
        if (s.isEmpty()) {
            throw new IllegalArgumentException("Empty address/value expression");
        }
        int plus = findTopLevelAddSub(s, '+');
        if (plus > 0) {
            ValNode left = parseAddrExpr(s.substring(0, plus));
            ValNode right = parseAddrExpr(s.substring(plus + 1));
            return new ValNode() {
                @Override public int eval() throws AddressErrorException { return left.eval() + right.eval(); }
                @Override public boolean isUnsigned() { return left.isUnsigned() || right.isUnsigned(); }
            };
        }
        int minus = findTopLevelAddSub(s, '-');
        if (minus > 0) {
            ValNode left = parseAddrExpr(s.substring(0, minus));
            ValNode right = parseAddrExpr(s.substring(minus + 1));
            return new ValNode() {
                @Override public int eval() throws AddressErrorException { return left.eval() - right.eval(); }
                @Override public boolean isUnsigned() { return left.isUnsigned() || right.isUnsigned(); }
            };
        }
        return parseAtom(s);
    }

    private static ValNode parseAtom(String s) {
        // Unsigned decimal literal: e.g. 10u, 3000000000u, 4294967295U
        if (s.length() >= 2 && (s.endsWith("u") || s.endsWith("U")) && Character.isDigit(s.charAt(0))) {
            String digits = s.substring(0, s.length() - 1);
            boolean allDigits = true;
            for (int i = 0; i < digits.length(); i++) {
                if (!Character.isDigit(digits.charAt(i))) {
                    allDigits = false;
                    break;
                }
            }
            if (allDigits) {
                final int uval = Integer.parseUnsignedInt(digits);
                return new ValNode() {
                    @Override public int eval() { return uval; }
                    @Override public boolean isUnsigned() { return true; }
                };
            }
        }

        // Hexadecimal (0x...) or binary (0b...) integer literal
        if (s.startsWith("0x") || s.startsWith("0X") || s.startsWith("0b") || s.startsWith("0B")
                || s.startsWith("-0x") || s.startsWith("-0X") || s.startsWith("-0b") || s.startsWith("-0B")) {
            final int lit = Binary.stringToInt(s);
            return () -> lit;
        }

        // Signed decimal integer literal (strictly [-2147483648, 2147483647])
        if (isSignedDecimalLiteral(s)) {
            final int lit = Integer.parseInt(s);
            return () -> lit;
        }

        // Floating-point literal (IEEE-754 binary32 bit representation): e.g. 1.5, -2.5f, 1.0e-2
        if ((s.indexOf('.') >= 0 || s.indexOf('e') >= 0 || s.indexOf('E') >= 0)
                && (Character.isDigit(s.charAt(0)) || s.charAt(0) == '-' || s.charAt(0) == '.')) {
            try {
                String num = (s.endsWith("f") || s.endsWith("F")) ? s.substring(0, s.length() - 1) : s;
                final int bits = Float.floatToRawIntBits(Float.parseFloat(num));
                return () -> bits;
            } catch (NumberFormatException ignored) {
            }
        }

        // Explicit float-to-IEEE754-bits helper: f32bits(1.5) / fbits(1.5)
        String lowerRaw = s.toLowerCase();
        if ((lowerRaw.startsWith("f32bits(") || lowerRaw.startsWith("fbits(")) && s.endsWith(")")) {
            int lp = s.indexOf('(');
            String inner = s.substring(lp + 1, s.length() - 1).trim();
            if (inner.endsWith("f") || inner.endsWith("F")) {
                inner = inner.substring(0, inner.length() - 1).trim();
            }
            final int bits = Float.floatToRawIntBits(Float.parseFloat(inner));
            return () -> bits;
        }

        // Simulator capability query: cap(name)
        if (lowerRaw.startsWith("cap(") && s.endsWith(")")) {
            String capName = s.substring(4, s.length() - 1).trim();
            if (capabilityResolver == null) {
                throw new IllegalArgumentException("Capability queries are not initialized");
            }
            int capVal = capabilityResolver.applyAsInt(capName);
            return () -> capVal;
        }

        // Stack frame depth query
        if ("framedepth".equals(lowerRaw)) {
            return () -> CallStack.getInstance().getDepth();
        }

        // Breakpoint current hit count query: breakhits(addr|label)
        if (lowerRaw.startsWith("breakhits(") && s.endsWith(")")) {
            String target = s.substring(10, s.length() - 1).trim();
            if (breakpointHitsResolver == null) {
                throw new IllegalArgumentException("Breakpoint hit queries are not initialized");
            }
            return () -> breakpointHitsResolver.applyAsInt(target);
        }

        // Register (with optional $)
        String name = s.startsWith("$") ? s.substring(1) : s;
        String lower = name.toLowerCase();
        if ("pc".equals(lower)) {
            return RegisterFile::getProgramCounter;
        }
        Register gpr = RegisterFile.getRegister(lower);
        if (gpr != null) {
            return () -> (int) gpr.getValueNoNotify();
        }
        Register csr = ControlAndStatusRegisterFile.getRegister(lower);
        if (csr != null) {
            return () -> (int) csr.getValueNoNotify();
        }
        Register fpr = FloatingPointRegisterFile.getRegister(lower);
        if (fpr != null) {
            return () -> (int) fpr.getValueNoNotify();
        }
        if (symbolResolver != null) {
            Integer symAddr = symbolResolver.apply(s);
            if (symAddr != null) {
                final int resolved = symAddr;
                return () -> resolved;
            }
        }
        throw new IllegalArgumentException("Unknown register or invalid literal: '" + s + "'");
    }

    private static boolean isSignedDecimalLiteral(String s) {
        if (s == null || s.isEmpty()) {
            return false;
        }
        int start = (s.charAt(0) == '-') ? 1 : 0;
        if (start >= s.length()) {
            return false;
        }
        for (int i = start; i < s.length(); i++) {
            if (!Character.isDigit(s.charAt(i))) {
                return false;
            }
        }
        return true;
    }

    private static String stripOuterParens(String s) {
        while (s.startsWith("(") && s.endsWith(")")) {
            int depth = 0;
            boolean wrapsAll = true;
            for (int i = 0; i < s.length(); i++) {
                char c = s.charAt(i);
                if (c == '(' || c == '[') depth++;
                else if (c == ')' || c == ']') depth--;
                if (depth == 0 && i < s.length() - 1) {
                    wrapsAll = false;
                    break;
                }
            }
            if (!wrapsAll) break;
            s = s.substring(1, s.length() - 1).trim();
        }
        return s;
    }

    private static List<String> splitTopLevel(String s, String sep) {
        List<String> out = new ArrayList<>();
        int depth = 0;
        int start = 0;
        for (int i = 0; i <= s.length() - sep.length(); i++) {
            char c = s.charAt(i);
            if (c == '(' || c == '[') depth++;
            else if (c == ')' || c == ']') depth--;
            if (depth == 0 && s.startsWith(sep, i)) {
                out.add(s.substring(start, i));
                i += sep.length() - 1;
                start = i + 1;
            }
        }
        out.add(s.substring(start));
        return out;
    }

    private static int findTopLevelOp(String s, String op) {
        int depth = 0;
        for (int i = 0; i <= s.length() - op.length(); i++) {
            char c = s.charAt(i);
            if (c == '(' || c == '[') depth++;
            else if (c == ')' || c == ']') depth--;
            if (depth == 0 && s.startsWith(op, i)) {
                return i;
            }
        }
        return -1;
    }

    private static int findTopLevelAddSub(String s, char op) {
        int depth = 0;
        for (int i = s.length() - 1; i > 0; i--) {
            char c = s.charAt(i);
            if (c == ')' || c == ']') depth++;
            else if (c == '(' || c == '[') depth--;
            if (depth == 0 && c == op) {
                return i;
            }
        }
        return -1;
    }
}
