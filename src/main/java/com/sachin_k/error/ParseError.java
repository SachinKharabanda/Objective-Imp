package com.sachin_k.error;

import com.sachin_k.SourcePos;

/** Raised by the parser on a syntax error. */
public class ParseError extends OimpException {
    public ParseError(String message, SourcePos pos) {
        super(message, pos);
    }
}
