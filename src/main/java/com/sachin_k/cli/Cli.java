package com.sachin_k.cli;

import com.sachin_k.ast.Program;
import com.sachin_k.error.LexError;
import com.sachin_k.error.ParseError;
import com.sachin_k.error.RuntimeError;
import com.sachin_k.error.TypeError;
import com.sachin_k.interp.Interpreter;
import com.sachin_k.lexer.Lexer;
import com.sachin_k.parser.Parser;
import com.sachin_k.types.TypeChecker;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;

/**
 * Command line: read a .oimp file, parse integer inputs, run lexer, parser, type checker and
 * interpreter, print the result, and map errors to exit codes.
 */
public final class Cli {
    /** Stack size of the interpreter thread; deeper recursion is reported as a runtime error. */
    private static final long STACK_BYTES = 256L * 1024 * 1024;

    private Cli() { }

    /** Runs O-IMP with the given command-line arguments and returns the process exit code. */
    public static int run(String[] args) {
        if (args.length < 2) {
            return inputError("Usage: java -jar target/objective-imp.jar <file.oimp> <n1> [n2 ...]");
        }
        if (!args[0].endsWith(".oimp")) {
            return inputError("Source file must have the .oimp extension: " + args[0]);
        }

        List<Long> inputs = new ArrayList<>();
        for (int i = 1; i < args.length; i++) {
            try {
                long value = Long.parseLong(args[i]);
                if (value < 0 || !args[i].matches("[0-9]+")) {
                    return inputError("Input " + i + " must be a natural number in 0..9223372036854775807");
                }
                inputs.add(value);
            } catch (NumberFormatException error) {
                return inputError("Input " + i + " must be a natural number in 0..9223372036854775807");
            }
        }

        // The parser, checker and evaluator are recursive, so they need more than the default stack.
        FutureTask<Integer> task = new FutureTask<>(() -> execute(args[0], inputs));
        new Thread(null, task, "oimp", STACK_BYTES).start();
        try {
            return task.get();
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            System.err.println("Runtime error: Interrupted");
            return 5;
        } catch (ExecutionException error) {
            throw new IllegalStateException("Interpreter failed", error.getCause());
        }
    }

    /** Reads, parses, checks and runs one source file, returning the exit code. */
    private static int execute(String file, List<Long> inputs) {
        boolean parsed = false;
        try {
            String source = Files.readString(Path.of(file), StandardCharsets.UTF_8);
            // Some Windows editors start UTF-8 files with a byte-order mark; it is not source text.
            if (source.startsWith("﻿")) source = source.substring(1);
            Program program = new Parser(new Lexer(source).tokenize()).parseProgram();
            parsed = true;
            // Type errors take priority over input-count errors, as in Interpreter.run.
            new TypeChecker().check(program);
            if (inputs.size() != program.mainParams().size()) {
                return inputError("main expects " + program.mainParams().size()
                        + " input(s), found " + inputs.size());
            }
            long result = new Interpreter().run(program, inputs);
            System.out.println(result);
            return 0;
        } catch (StackOverflowError error) {
            if (!parsed) {
                System.err.println("Parse error: Program is nested too deeply");
                return 3;
            }
            System.err.println("Runtime error: Stack exhausted (calls are nested too deeply)");
            return 5;
        } catch (LexError error) {
            System.err.println("Lex error: " + error.getMessage());
            return 2;
        } catch (ParseError error) {
            System.err.println("Parse error: " + error.getMessage());
            return 3;
        } catch (TypeError error) {
            System.err.println("Type error: " + error.getMessage());
            return 4;
        } catch (RuntimeError error) {
            System.err.println("Runtime error: " + error.getMessage());
            return 5;
        } catch (IOException | SecurityException error) {
            return inputError("Cannot read source file '" + file + "': " + error.getMessage());
        } catch (java.nio.file.InvalidPathException error) {
            return inputError("Invalid source path: " + file);
        }
    }

    private static int inputError(String message) {
        System.err.println(message);
        return 1;
    }
}
