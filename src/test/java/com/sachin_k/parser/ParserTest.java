package com.sachin_k.parser;

import com.sachin_k.SourcePos;
import com.sachin_k.ast.Program;
import com.sachin_k.ast.expr.Binary;
import com.sachin_k.ast.expr.Expr;
import com.sachin_k.ast.expr.FieldAccess;
import com.sachin_k.ast.expr.IntLit;
import com.sachin_k.ast.expr.MethodCall;
import com.sachin_k.ast.expr.NewList;
import com.sachin_k.ast.expr.NewSet;
import com.sachin_k.ast.expr.Unary;
import com.sachin_k.ast.expr.Var;
import com.sachin_k.ast.stmt.Assign;
import com.sachin_k.ast.stmt.Block;
import com.sachin_k.ast.stmt.ExprStmt;
import com.sachin_k.ast.stmt.FieldAssign;
import com.sachin_k.ast.stmt.If;
import com.sachin_k.ast.stmt.Return;
import com.sachin_k.ast.stmt.Skip;
import com.sachin_k.ast.stmt.VarDecl;
import com.sachin_k.ast.stmt.While;
import com.sachin_k.error.ParseError;
import com.sachin_k.lexer.Lexer;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ParserTest {
    private static Program parse(String source) {
        return new Parser(new Lexer(source).tokenize()).parseProgram();
    }

    private static Expr returned(String expression) {
        Program program = parse("main(int x){ return " + expression + "; }");
        return ((Return) program.mainBody().statements().getFirst()).value();
    }

    @Test
    void parsesMinimalMainAndEmptyBlock() {
        Program program = parse("// start\nmain(int x, int y) {}");

        assertTrue(program.classes().isEmpty());
        assertEquals(List.of("x", "y"), program.mainParams().stream().map(p -> p.name()).toList());
        assertEquals(List.of("int", "int"), program.mainParams().stream()
                .map(p -> p.type().name()).toList());
        assertEquals(new SourcePos(2, 1), program.pos());
        assertEquals(new SourcePos(2, 20), program.mainBody().pos());
        assertTrue(program.mainBody().statements().isEmpty());
    }

    @Test
    void parsesClassFieldsMethodsParametersAndObjectUse() {
        String source = "class Counter {\n"
                + "  int count;\n"
                + "  int bump(int n, bool ok) { this.count = this.count + n; return this.count; }\n"
                + "}\n"
                + "main(int x) { Counter c = new Counter(); return c.bump(x, true); }";
        Program program = parse(source);

        assertEquals(new SourcePos(1, 1), program.pos());
        assertEquals("Counter", program.classes().getFirst().name());
        assertEquals("count", program.classes().getFirst().fields().getFirst().name());
        var method = program.classes().getFirst().methods().getFirst();
        assertEquals("bump", method.name());
        assertEquals(List.of("n", "ok"), method.params().stream().map(p -> p.name()).toList());
        assertInstanceOf(FieldAssign.class, method.body().statements().getFirst());
        assertInstanceOf(Return.class, method.body().statements().getLast());
        assertInstanceOf(VarDecl.class, program.mainBody().statements().getFirst());
        MethodCall call = assertInstanceOf(MethodCall.class,
                ((Return) program.mainBody().statements().getLast()).value());
        assertEquals("bump", call.name());
        assertEquals(2, call.arguments().size());
        assertInstanceOf(Var.class, call.receiver());
    }

    @Test
    void parsesEveryStatementAndKeepsSourceOrderInsideBlocks() {
        String source = "main(int x) {\n"
                + " skip; int y = 0; y = x; this.f = y;\n"
                + " if (true) { skip; } else {}\n"
                + " while (false) { skip; }\n"
                + " y.size(); { bool b = true; } return y;\n"
                + "}";
        List<?> statements = parse(source).mainBody().statements();

        assertEquals(9, statements.size());
        assertInstanceOf(Skip.class, statements.get(0));
        assertInstanceOf(VarDecl.class, statements.get(1));
        assertInstanceOf(Assign.class, statements.get(2));
        assertInstanceOf(FieldAssign.class, statements.get(3));
        If conditional = assertInstanceOf(If.class, statements.get(4));
        assertEquals(1, conditional.thenBranch().statements().size());
        assertTrue(conditional.elseBranch().statements().isEmpty());
        assertInstanceOf(While.class, statements.get(5));
        assertInstanceOf(ExprStmt.class, statements.get(6));
        assertInstanceOf(Block.class, statements.get(7));
        assertInstanceOf(Return.class, statements.get(8));
    }

    @Test
    void disambiguatesClassTypedDeclarationsFromExpressions() {
        Program program = parse("main(int x){ Widget w = new Widget(); w.value = x; w.run(x); return x; }");
        List<?> statements = program.mainBody().statements();

        VarDecl declaration = assertInstanceOf(VarDecl.class, statements.get(0));
        assertEquals("Widget", declaration.type().name());
        assertInstanceOf(FieldAssign.class, statements.get(1));
        assertInstanceOf(ExprStmt.class, statements.get(2));
    }

    @Test
    void appliesPrecedenceAssociativityAndOperatorPositions() {
        Binary subtract = assertInstanceOf(Binary.class, returned("10 - 3 - 2"));
        assertEquals("-", subtract.operator());
        assertEquals("-", assertInstanceOf(Binary.class, subtract.left()).operator());
        assertInstanceOf(IntLit.class, subtract.right());

        Binary disjunction = assertInstanceOf(Binary.class,
                returned("1 + 2 * 3 == 7 && !false || true"));
        assertEquals("||", disjunction.operator());
        Binary conjunction = assertInstanceOf(Binary.class, disjunction.left());
        assertEquals("&&", conjunction.operator());
        assertInstanceOf(Unary.class, conjunction.right());
        Binary equality = assertInstanceOf(Binary.class, conjunction.left());
        assertEquals("==", equality.operator());
        Binary addition = assertInstanceOf(Binary.class, equality.left());
        assertEquals("+", addition.operator());
        assertEquals("*", assertInstanceOf(Binary.class, addition.right()).operator());

        String source = "main(int x){ return -x.f + 1; }";
        Binary sum = assertInstanceOf(Binary.class,
                ((Return) parse(source).mainBody().statements().getFirst()).value());
        assertEquals(new SourcePos(1, source.indexOf('+') + 1), sum.pos());
        Unary negative = assertInstanceOf(Unary.class, sum.left());
        assertEquals(new SourcePos(1, source.indexOf('-') + 1), negative.pos());
        FieldAccess field = assertInstanceOf(FieldAccess.class, negative.operand());
        assertEquals(new SourcePos(1, source.indexOf('f') + 1), field.pos());
    }

    @Test
    void parsesDottedClassListAndSetCallsAsMethodCalls() {
        MethodCall get = assertInstanceOf(MethodCall.class,
                returned("new List().append(x).get(0)"));
        assertEquals("get", get.name());
        MethodCall append = assertInstanceOf(MethodCall.class, get.receiver());
        assertEquals("append", append.name());
        assertInstanceOf(NewList.class, append.receiver());
        assertEquals(1, get.arguments().size());

        MethodCall contains = assertInstanceOf(MethodCall.class,
                returned("new Set().add(x).contains(x)"));
        assertEquals("contains", contains.name());
        assertInstanceOf(NewSet.class,
                assertInstanceOf(MethodCall.class, contains.receiver()).receiver());
        FieldAccess field = assertInstanceOf(FieldAccess.class, returned("x.make().field"));
        assertInstanceOf(MethodCall.class, field.receiver());
        assertEquals("field", field.field());
    }

    @Test
    void rejectsMalformedProgramAndStatementsAtOffendingTokens() {
        assertParseError("main(){}", new SourcePos(1, 6), "at least one");
        assertParseError("main(bool x){}", new SourcePos(1, 6), "type int");
        assertParseError("main(int x) {\n return x\n}", new SourcePos(3, 1), "';'");
        assertParseError("main(int x){ int y; }", new SourcePos(1, 19), "initializer");
        assertParseError("main(int x){ if(true) skip; else {} }",
                new SourcePos(1, 23), "'{'");
        assertParseError("main(int x){ if(true){} }",
                new SourcePos(1, 25), "else");
        assertParseError("main(int x){ x + 1 = 2; }",
                new SourcePos(1, 20), "Assignment target");
        assertParseError("main(int x){ return x < 2 < 3; }",
                new SourcePos(1, 27), "Relational operators");
        assertParseError("main(int x){} main(int y){}",
                new SourcePos(1, 15), "end of file");
    }

    @Test
    void rejectsBadClassLayoutAndAcceptsParenthesizedRelationalExpressions() {
        assertParseError("class C { int m(){} int f; } main(int x){}",
                new SourcePos(1, 21), "Fields must appear before methods");
        assertInstanceOf(Binary.class, returned("(x < 2) < 3"));
    }

    private static void assertParseError(String source, SourcePos pos, String message) {
        ParseError error = assertThrows(ParseError.class, () -> parse(source));
        assertEquals(pos, error.pos());
        assertTrue(error.getMessage().contains(message));
        assertTrue(error.getMessage().contains("line " + pos.line()
                + ", column " + pos.column()));
    }
}
