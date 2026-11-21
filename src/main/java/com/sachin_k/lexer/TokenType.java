package com.sachin_k.lexer;

/** Token kinds (keywords, operators, literals, identifiers). */
public enum TokenType {
    IDENTIFIER, INTEGER,

    CLASS, MAIN, INT, BOOL, LIST, SET, NEW, THIS,
    IF, ELSE, WHILE, RETURN, TRUE, FALSE, SKIP,

    LEFT_PAREN, RIGHT_PAREN, LEFT_BRACE, RIGHT_BRACE,
    COMMA, SEMICOLON, DOT,

    PLUS, MINUS, STAR, SLASH, PERCENT,
    ASSIGN, EQUAL_EQUAL, BANG_EQUAL,
    LESS, LESS_EQUAL, GREATER, GREATER_EQUAL,
    BANG, AND_AND, OR_OR,

    EOF
}
