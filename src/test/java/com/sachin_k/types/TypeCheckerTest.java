package com.sachin_k.types;

import com.sachin_k.SourcePos;
import com.sachin_k.ast.Program;
import com.sachin_k.error.TypeError;
import com.sachin_k.lexer.Lexer;
import com.sachin_k.parser.Parser;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TypeCheckerTest {
    private static void check(String source) {
        Program program = new Parser(new Lexer(source).tokenize()).parseProgram();
        new TypeChecker().check(program);
    }

    private static void rejects(String source, String marker, String message) {
        TypeError error = assertThrows(TypeError.class, () -> check(source));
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
        assertTrue(error.getMessage().contains("line " + line + ", column " + column));
    }

    @Test
    void acceptsClassForwardReferencesObjectsAndCollections() {
        check("class A { int read(B b) { return b.value; } } "
                + "class B { int value; List items; Set seen; "
                + "int put(int n) { this.value = n; this.items.append(n); "
                + "this.seen.add(n); return this.items.get(0) + this.seen.size(); } } "
                + "main(int x) { B b = new B(); A a = new A(); "
                + "return b.put(x) + a.read(b); }");
    }

    @Test
    void acceptsScopesShadowingAllOperatorsAndSetContains() {
        check("main(int x) { int y = x; { bool y = true; "
                + "if (y && !false) { Set s = new Set(); s.add(x); "
                + "if (s.contains(x)) { skip; } else { skip; } } else { skip; } } "
                + "while (y > 0) { y = y - 1; } "
                + "bool ok = (x == 0) || (x != 1) && (x <= 2) && (x >= 0) "
                + "&& (x < 3) && (x > -1) && (true == false) && (true != false); "
                + "if (ok) { return (x + 2 * 3) / 2 % 4; } else { return -x; } }");
    }

    @Test
    void rejectsUnknownAndDuplicateDeclarations() {
        rejects("main(int x) { Ghost g = x; return x; }", "Ghost", "Unknown class");
        rejects("class C {} class C {} main(int x) { return x; }", "class C {} main", "Duplicate class");
        rejects("class C { int f; bool f; } main(int x) { return x; }", "bool f", "Duplicate field");
        rejects("class C { int m() { return 1; } int m() { return 2; } } "
                + "main(int x) { return x; }", "int m() { return 2", "Duplicate method");
        rejects("class C { C next; } main(int x) { return x; }", "C next", "Class-typed field");
        rejects("main(int x) { int x = 1; return x; }", "int x =", "Duplicate variable");
        rejects("main(int x) { int y = 1; int y = 2; return y; }", "int y = 2", "Duplicate variable");
        rejects("main(int x) { return missing; }", "missing", "Unknown variable");
        rejects("main(int x) { return new Missing().size(); }", "new Missing", "Unknown class");
        rejects("class C { int m(int x, bool x) { return 1; } } main(int y) { return y; }",
                "bool x", "Duplicate variable");
    }

    @Test
    void rejectsWrongOperatorsAssignmentsAndConditions() {
        rejects("main(int x) { return x + true; }", "true", "arithmetic operand");
        rejects("main(int x) { return !x; }", "!x", "Unary !");
        rejects("main(int x) { return -false; }", "-false", "Unary -");
        rejects("main(int x) { return x && true; }", "x &&", "logical operand");
        rejects("main(int x) { return true < false; }", "true <", "comparison operand");
        rejects("main(int x) { return x == true; }", "==", "Equality requires");
        rejects("main(int x) { return new List() == new List(); }", "==", "Equality requires");
        rejects("main(int x) { bool b = x; return x; }", "bool b", "Initializer");
        rejects("main(int x) { x = true; return x; }", "x = true", "Assignment");
        rejects("main(int x) { if (x + 1) { return 1; } else { return 2; } }",
                "+", "if condition");
        rejects("main(int x) { while (x + 1) { skip; } return x; }",
                "+", "while condition");
    }

    @Test
    void rejectsBadFieldsCallsAndThisInMain() {
        rejects("class C { int f; } main(int x) { C c = new C(); return c.nope; }",
                "nope", "Unknown field");
        rejects("main(int x) { return x.f; }", "f;", "Field access requires");
        rejects("class C { int f; } main(int x) { C c = new C(); c.f = true; return x; }",
                "c.f =", "Assignment to field");
        rejects("class C { int m(int n) { return n; } } "
                + "main(int x) { C c = new C(); return c.nope(); }", "nope", "Unknown method");
        rejects("class C { int m(int n) { return n; } } "
                + "main(int x) { C c = new C(); return c.m(); }", "m();", "expects 1 argument");
        rejects("class C { int m(int n) { return n; } } "
                + "main(int x) { C c = new C(); return c.m(true); }", "true", "Argument 1");
        rejects("main(int x) { List a = new List(); a.append(true); return x; }", "true", "Argument 1");
        rejects("main(int x) { return new Set().get(0); }", "get", "Unknown method");
        rejects("main(int x) { return new List().size(x); }", "size", "expects 0 argument");
        rejects("main(int x) { return x.size(); }", "size", "Method call requires");
        rejects("main(int x) { return this.f; }", "this", "this is only valid");
    }

    @Test
    void rejectsWrongReturnsAndMissingReturnPaths() {
        rejects("main(int x) { return true; }", "return", "return value");
        rejects("class C { bool m() { return 1; } } main(int x) { return x; }",
                "return 1", "return value");
        rejects("main(int x) { skip; }", "{", "must return");
        rejects("main(int x) { if (true) { return x; } else { skip; } }",
                "{ if", "must return");
        rejects("main(int x) { while (true) { return x; } }", "{ while", "must return");
        check("main(int x) { while (false) { skip; } return x; }");
    }
}
