package com.sachin_k.lexer;

import com.sachin_k.SourcePos;

/** A lexeme with its type and source position. */
public record Token(TokenType type, String text, SourcePos pos) {
}
