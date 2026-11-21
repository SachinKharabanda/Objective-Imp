package com.sachin_k.interp;

import com.sachin_k.SourcePos;
import com.sachin_k.ast.Program;
import com.sachin_k.error.RuntimeError;
import com.sachin_k.error.TypeError;
import com.sachin_k.lexer.Lexer;
import com.sachin_k.parser.Parser;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InterpreterTest {
    private static Program parse(String source) {
        return new Parser(new Lexer(source).tokenize()).parseProgram();
    }

    private static long run(String source, long... inputs) {
        return new Interpreter().run(parse(source), java.util.Arrays.stream(inputs).boxed().toList());
    }

    private static void runtimeError(String source, String marker, String message, long... inputs) {
        RuntimeError error = assertThrows(RuntimeError.class, () -> run(source, inputs));
        int index = source.indexOf(marker);
        assertTrue(index >= 0, "missing marker in test source");
        int line = 1;
        int column = 1;
        for (int i = 0; i < index; i++) {
            if (source.charAt(i) == '\n') { line++; column = 1; }
            else column++;
        }
        assertEquals(new SourcePos(line, column), error.pos());
        assertTrue(error.getMessage().contains(message), error.getMessage());
    }

    @Test
    void computesArithmeticComparisonsAndPrimitiveEquality() {
        assertEquals(7, run("main(int x, int y) { return x + y; }", 3, 4));
        assertEquals(0, run("main(int x) { return x; }", 0));
        assertEquals(9, run("main(int x) { return 1 + 2 * 4; }", 1));
        assertEquals(5, run("main(int x) { return 10 - 3 - 2; }", 1));
        assertEquals(2, run("main(int x) { return (-7 / 3) + 4; }", 1));
        assertEquals(1, run("main(int x) { return (-7 % 3) + 2; }", 1));
        assertEquals(1, run("main(int x) { if ((x < 3) && (x <= 2) && "
                + "(x > 0) && (x >= 1) && (x == 2) && (true != false)) "
                + "{ return 1; } else { return 0; } }", 2));
    }

    @Test
    void executesLoopsScopesAssignmentsAndNestedReturns() {
        String source = "main(int x) { int result = 0; { int result = 99; skip; } "
                + "while (x > 0) { result = result + x; x = x - 1; } "
                + "if (result == 6) { { return result; } result = 99; } "
                + "else { return result; } return 100; }";
        assertEquals(6, run(source, 3));
        assertEquals(0, run(source, 0));
        assertEquals(1, run("main(int x) { while (true) { if (x > 0) "
                + "{ return 1; } else { return 2; } } return 3; }", 5));
    }

    @Test
    void methodCallsUseThisAndShareStateThroughAliases() {
        String source = "class Counter { int count; "
                + "int add(int n) { this.count = this.count + n; return this.count; } } "
                + "main(int x) { Counter a = new Counter(); Counter b = a; "
                + "a.add(x); return b.count; }";
        assertEquals(5, run(source, 5));
        assertEquals(0, run(source, 0));
    }

    @Test
    void evaluatesReceiverThenArgumentsFromLeftToRight() {
        String source = "class C { int n; "
                + "C self(int v) { this.n = v; return this; } "
                + "int mark(int v) { this.n = this.n * 10 + v; return v; } "
                + "int result(int a, int b) { return this.n * 100 + a * 10 + b; } } "
                + "main(int x) { C c = new C(); return c.self(1).result(c.mark(2), c.mark(3)); }";
        assertEquals(12323, run(source, 0));
    }

    @Test
    void strictBinaryOperandsEvaluateLeftToRightAndCalleeVariablesStayLocal() {
        String order = "class C { int n; "
                + "int mark(int v) { this.n = this.n * 10 + v; return v; } } "
                + "main(int x) { C c = new C(); int y = c.mark(1) + c.mark(2); "
                + "return c.n * 10 + y; }";
        assertEquals(123, run(order, 0));

        String locals = "class C { int bump(int x) { x = x + 1; return x; } } "
                + "main(int x) { C c = new C(); int y = c.bump(x); return x * 10 + y; }";
        assertEquals(45, run(locals, 4));
    }

    @Test
    void fieldAssignmentReadsCurrentObjectAfterEvaluatingValue() {
        String source = "class C { int a; int b; "
                + "C receiver() { this.a = 1; return this; } "
                + "int value() { this.b = 2; return 3; } } "
                + "main(int x) { C c = new C(); c.receiver().a = c.value(); "
                + "return c.b * 10 + c.a; }";
        assertEquals(23, run(source, 0));
    }

    @Test
    void collectionMethodsMutateAtTheSameAddressAndRejectDuplicates() {
        String source = "main(int x) { List a = new List(); List b = a.append(x); "
                + "b.append(x + 1); Set s = new Set(); Set t = s.add(x); "
                + "t.add(x); t.add(x + 1); "
                + "if (s.contains(x) && !s.contains(x + 2)) "
                + "{ return a.get(0) + b.get(1) + a.size() + s.size(); } "
                + "else { return 0; } }";
        assertEquals(13, run(source, 4));
        assertEquals(5, run(source, 0));
    }

    @Test
    void shortCircuitsWithoutRunningSkippedCalls() {
        String source = "class C { int n; "
                + "bool bump() { this.n = this.n + 1; return true; } } "
                + "main(int x) { C c = new C(); "
                + "if (false && c.bump()) { skip; } else { skip; } "
                + "if (true || c.bump()) { skip; } else { skip; } "
                + "if (true && c.bump()) { skip; } else { skip; } "
                + "if (false || c.bump()) { skip; } else { skip; } "
                + "return c.n; }";
        assertEquals(2, run(source, 0));
    }

    @Test
    void rejectsDivisionRemainderOverflowAndBadIndicesAtSourcePositions() {
        runtimeError("main(int x) { return 1 / 0; }", "/", "Division by zero", 0);
        runtimeError("main(int x) { return 1 % 0; }", "%", "Remainder by zero", 0);
        runtimeError("main(int x) { return 9223372036854775807 + 1; }", "+", "overflow", 0);
        runtimeError("main(int x) { return 3037000500 * 3037000500; }", "*", "overflow", 0);
        runtimeError("main(int x) { return (-9223372036854775807 - 1) / -1; }",
                "/", "overflow", 0);
        runtimeError("main(int x) { return -(-9223372036854775807 - 1); }",
                "-(-", "overflow", 0);
        runtimeError("main(int x) { return new List().get(0); }", "get", "out of range", 0);
        runtimeError("main(int x) { List a = new List(); a.append(x); return a.get(-1); }",
                "get", "out of range", 0);
    }

    @Test
    void rejectsNegativeFinalResultAndInvalidInputs() {
        runtimeError("main(int x) { return x - 2; }", "{", "natural number", 1);
        runtimeError("main(int x) { return x; }", "main", "expects 1 input");
        runtimeError("main(int x) { return x; }", "main", "natural numbers", -1);
    }

    @Test
    void typeChecksBeforeAnyProgramEvaluation() {
        String source = "main(int x) { return true + (1 / 0); }";
        assertThrows(TypeError.class, () -> run(source, 0));
    }
}
