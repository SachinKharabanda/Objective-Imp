package com.sachin_k.error;

import com.sachin_k.SourcePos;

/** Raised by the type checker before execution. */
public class TypeError extends OimpException {
    public TypeError(String message, SourcePos pos) { super(message, pos); }
}
