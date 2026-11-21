package com.sachin_k.error;

import com.sachin_k.SourcePos;

/** Raised during execution, with the source position of the failing operation. */
public class RuntimeError extends OimpException {
    public RuntimeError(String message, SourcePos pos) { super(message, pos); }
}
