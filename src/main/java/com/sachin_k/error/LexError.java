package com.sachin_k.error;

import com.sachin_k.SourcePos;

/** Raised by the lexer on an illegal character or malformed token. */
public class LexError extends OimpException {
    public LexError(String message, SourcePos pos) {
        super(message, pos);
    }
}
