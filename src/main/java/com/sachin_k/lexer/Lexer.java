package com.sachin_k.lexer;

import com.sachin_k.SourcePos;
import com.sachin_k.error.LexError;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Source text to token stream. */
public class Lexer {
    private final String source;
    private int offset;
    private int line = 1;
    private int column = 1;

    public Lexer(String source) {
        this.source = Objects.requireNonNull(source);
    }

    /** Scans the source once and returns tokens ending with exactly one EOF. */
    public List<Token> tokenize() {
        List<Token> tokens = new ArrayList<>();
        while (!atEnd()) {
            char current = peek();
            if (Character.isWhitespace(current)) {
                advance();
            } else if (current == '/' && peekNext() == '/') {
                skipComment();
            } else if (isLetter(current) || current == '_') {
                tokens.add(scanIdentifier());
            } else if (isDigit(current)) {
                tokens.add(scanInteger());
            } else {
                tokens.add(scanSymbol());
            }
        }
        tokens.add(new Token(TokenType.EOF, "", position()));
        return List.copyOf(tokens);
    }

    private Token scanIdentifier() {
        SourcePos start = position();
        int first = offset;
        do {
            advance();
        } while (!atEnd() && (isLetter(peek()) || isDigit(peek()) || peek() == '_'));
        String text = source.substring(first, offset);
        TokenType type = switch (text) {
            case "class" -> TokenType.CLASS;
            case "main" -> TokenType.MAIN;
            case "int" -> TokenType.INT;
            case "bool" -> TokenType.BOOL;
            case "List" -> TokenType.LIST;
            case "Set" -> TokenType.SET;
            case "new" -> TokenType.NEW;
            case "this" -> TokenType.THIS;
            case "if" -> TokenType.IF;
            case "else" -> TokenType.ELSE;
            case "while" -> TokenType.WHILE;
            case "return" -> TokenType.RETURN;
            case "true" -> TokenType.TRUE;
            case "false" -> TokenType.FALSE;
            case "skip" -> TokenType.SKIP;
            default -> TokenType.IDENTIFIER;
        };
        return new Token(type, text, start);
    }

    private Token scanInteger() {
        SourcePos start = position();
        int first = offset;
        do {
            advance();
        } while (!atEnd() && isDigit(peek()));
        String text = source.substring(first, offset);
        try {
            Long.parseLong(text);
        } catch (NumberFormatException ex) {
            throw new LexError("Integer literal exceeds 9223372036854775807", start);
        }
        return new Token(TokenType.INTEGER, text, start);
    }

    private Token scanSymbol() {
        SourcePos start = position();
        int first = offset;
        char current = advance();
        TokenType type = switch (current) {
            case '(' -> TokenType.LEFT_PAREN;
            case ')' -> TokenType.RIGHT_PAREN;
            case '{' -> TokenType.LEFT_BRACE;
            case '}' -> TokenType.RIGHT_BRACE;
            case ',' -> TokenType.COMMA;
            case ';' -> TokenType.SEMICOLON;
            case '.' -> TokenType.DOT;
            case '+' -> TokenType.PLUS;
            case '-' -> TokenType.MINUS;
            case '*' -> TokenType.STAR;
            case '/' -> TokenType.SLASH;
            case '%' -> TokenType.PERCENT;
            case '=' -> match('=') ? TokenType.EQUAL_EQUAL : TokenType.ASSIGN;
            case '!' -> match('=') ? TokenType.BANG_EQUAL : TokenType.BANG;
            case '<' -> match('=') ? TokenType.LESS_EQUAL : TokenType.LESS;
            case '>' -> match('=') ? TokenType.GREATER_EQUAL : TokenType.GREATER;
            case '&' -> match('&') ? TokenType.AND_AND : invalid(current, start);
            case '|' -> match('|') ? TokenType.OR_OR : invalid(current, start);
            default -> invalid(current, start);
        };
        return new Token(type, source.substring(first, offset), start);
    }

    private TokenType invalid(char character, SourcePos pos) {
        throw new LexError("Unexpected character '" + character + "'", pos);
    }

    private void skipComment() {
        while (!atEnd() && peek() != '\r' && peek() != '\n') {
            advance();
        }
    }

    private boolean match(char expected) {
        if (atEnd() || peek() != expected) {
            return false;
        }
        advance();
        return true;
    }

    private char advance() {
        char current = source.charAt(offset++);
        if (current == '\r') {
            if (!atEnd() && peek() == '\n') {
                offset++;
            }
            line++;
            column = 1;
        } else if (current == '\n') {
            line++;
            column = 1;
        } else {
            column++;
        }
        return current;
    }

    private char peek() {
        return source.charAt(offset);
    }

    private char peekNext() {
        return offset + 1 < source.length() ? source.charAt(offset + 1) : '\0';
    }

    private boolean atEnd() {
        return offset >= source.length();
    }

    private SourcePos position() {
        return new SourcePos(line, column);
    }

    private static boolean isLetter(char character) {
        return character >= 'a' && character <= 'z'
                || character >= 'A' && character <= 'Z';
    }

    private static boolean isDigit(char character) {
        return character >= '0' && character <= '9';
    }
}
