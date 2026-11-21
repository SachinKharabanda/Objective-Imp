package com.sachin_k.ast;

import com.sachin_k.SourcePos;
import com.sachin_k.ast.stmt.Block;
import java.util.List;

/** Class declarations followed by the main entry. */
public record Program(List<ClassDecl> classes, List<Param> mainParams,
                      Block mainBody, SourcePos pos) implements Node {
    public Program {
        classes = List.copyOf(classes);
        mainParams = List.copyOf(mainParams);
    }
}
