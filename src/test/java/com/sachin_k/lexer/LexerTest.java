package com.sachin_k.lexer;

import com.sachin_k.SourcePos;
import com.sachin_k.error.LexError;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LexerTest {
    @Test
    void distinguishesKeywordsFromIdentifiers() {
        String source = "class main int bool List Set new this if else while "
                + "return true false skip className Main int2 _this list";
        List<Token> tokens = new Lexer(source).tokenize();

        assertEquals(List.of(
                TokenType.CLASS, TokenType.MAIN, TokenType.INT, TokenType.BOOL,
                TokenType.LIST, TokenType.SET, TokenType.NEW, TokenType.THIS,
                TokenType.IF, TokenType.ELSE, TokenType.WHILE, TokenType.RETURN,
                TokenType.TRUE, TokenType.FALSE, TokenType.SKIP,
                TokenType.IDENTIFIER, TokenType.IDENTIFIER, TokenType.IDENTIFIER,
                TokenType.IDENTIFIER, TokenType.IDENTIFIER, TokenType.EOF),
                tokens.stream().map(Token::type).toList());
        assertEquals("className", tokens.get(15).text());
        assertEquals("_this", tokens.get(18).text());
    }

    @Test
    void skipsCommentsAndTracksLinesColumnsAndEof() {
        List<Token> tokens = new Lexer("  x // comment\r\n\ty\n// another\rz").tokenize();

        assertEquals(List.of(
                new Token(TokenType.IDENTIFIER, "x", new SourcePos(1, 3)),
                new Token(TokenType.IDENTIFIER, "y", new SourcePos(2, 2)),
                new Token(TokenType.IDENTIFIER, "z", new SourcePos(4, 1)),
                new Token(TokenType.EOF, "", new SourcePos(4, 2))), tokens);
        assertEquals(List.of(new Token(TokenType.EOF, "", new SourcePos(1, 1))),
                new Lexer("").tokenize());
        assertEquals(List.of(new Token(TokenType.EOF, "", new SourcePos(1, 8))),
                new Lexer("// note").tokenize());
    }

    @Test
    void recognizesEveryOperatorWithLongestMatchAndOriginalText() {
        String source = "== != <= >= && || = ! < > + - * / %";
        List<Token> tokens = new Lexer(source).tokenize();

        assertEquals(List.of(
                TokenType.EQUAL_EQUAL, TokenType.BANG_EQUAL,
                TokenType.LESS_EQUAL, TokenType.GREATER_EQUAL,
                TokenType.AND_AND, TokenType.OR_OR, TokenType.ASSIGN,
                TokenType.BANG, TokenType.LESS, TokenType.GREATER,
                TokenType.PLUS, TokenType.MINUS, TokenType.STAR,
                TokenType.SLASH, TokenType.PERCENT, TokenType.EOF),
                tokens.stream().map(Token::type).toList());
        assertEquals(List.of("==", "!=", "<=", ">=", "&&", "||", "=", "!",
                "<", ">", "+", "-", "*", "/", "%", ""),
                tokens.stream().map(Token::text).toList());
        assertEquals(new SourcePos(1, 1), tokens.getFirst().pos());
        assertEquals(new SourcePos(1, source.length() + 1), tokens.getLast().pos());
    }

    @Test
    void acceptsLargestLiteralAndKeepsUnaryMinusSeparate() {
        List<Token> tokens = new Lexer("-9223372036854775807").tokenize();

        assertEquals(List.of(
                new Token(TokenType.MINUS, "-", new SourcePos(1, 1)),
                new Token(TokenType.INTEGER, "9223372036854775807", new SourcePos(1, 2)),
                new Token(TokenType.EOF, "", new SourcePos(1, 21))), tokens);
    }

    @Test
    void reportsOversizedLiteralAndIllegalCharactersAtTheirStart() {
        assertLexError("x\n  9223372036854775808", new SourcePos(2, 3), "Integer literal");
        assertLexError("x @", new SourcePos(1, 3), "Unexpected character");
        assertLexError("x &", new SourcePos(1, 3), "Unexpected character");
        assertLexError("x |", new SourcePos(1, 3), "Unexpected character");
    }

    private static void assertLexError(String source, SourcePos pos, String message) {
        LexError error = assertThrows(LexError.class, () -> new Lexer(source).tokenize());
        assertEquals(pos, error.pos());
        assertTrue(error.getMessage().contains(message));
        assertTrue(error.getMessage().contains("line " + pos.line()
                + ", column " + pos.column()));
    }
}
