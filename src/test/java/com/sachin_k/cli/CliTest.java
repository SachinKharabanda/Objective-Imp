package com.sachin_k.cli;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CliTest {
    private record Result(int exit, String output, String error) { }

    private static Result run(String... args) {
        PrintStream originalOut = System.out;
        PrintStream originalErr = System.err;
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ByteArrayOutputStream error = new ByteArrayOutputStream();
        try (PrintStream out = new PrintStream(output, true, StandardCharsets.UTF_8);
             PrintStream err = new PrintStream(error, true, StandardCharsets.UTF_8)) {
            System.setOut(out);
            System.setErr(err);
            int exit = Cli.run(args);
            return new Result(exit, output.toString(StandardCharsets.UTF_8),
                    error.toString(StandardCharsets.UTF_8));
        } finally {
            System.setOut(originalOut);
            System.setErr(originalErr);
        }
    }

    @Test
    void goldenProgramsProduceExactlyOneNaturalNumber() throws Exception {
        for (String name : List.of("add", "half", "factorial", "fibonacci", "gradebook")) {
            Path program = Path.of("programs", name + ".oimp");
            for (String row : Files.readAllLines(Path.of("programs", "expected", name + ".txt"))) {
                String[] parts = row.split("\\|", -1);
                List<String> args = new ArrayList<>();
                args.add(program.toString());
                args.addAll(Arrays.asList(parts[0].split(" ")));
                Result result = run(args.toArray(String[]::new));
                assertEquals(0, result.exit(), name + " input " + parts[0] + ": " + result.error());
                assertEquals(parts[1] + System.lineSeparator(), result.output(), name + " input " + parts[0]);
                assertEquals("", result.error(), name + " input " + parts[0]);
            }
        }
    }

    @Test
    void validatesInputCountRangeAndFileBeforeExecution() {
        String add = "programs/add.oimp";
        for (String[] args : List.of(
                new String[] {}, new String[] {add}, new String[] {add, "1"},
                new String[] {add, "1", "2", "3"}, new String[] {add, "-1", "2"},
                new String[] {add, "9223372036854775808", "2"},
                new String[] {add, "1.5", "2"}, new String[] {add, "+1", "2"},
                new String[] {"programs/missing.oimp", "1"},
                new String[] {"programs/add.txt", "1", "2"})) {
            Result result = run(args);
            assertEquals(1, result.exit(), Arrays.toString(args));
            assertEquals("", result.output());
            assertTrue(!result.error().isBlank(), Arrays.toString(args));
        }
    }

    @Test
    void typeErrorsTakePriorityOverInputCountErrors() {
        // type_append_bool.oimp declares one parameter; two inputs would be a count error (exit 1).
        Result result = run("programs/invalid/type_append_bool.oimp", "1", "2");
        assertEquals(4, result.exit());
        assertTrue(result.error().contains("Type error"), result.error());
    }

    @Test
    void mapsLanguageErrorsToDistinctExitCodesAndPositions() {
        String[][] cases = {
                {"programs/invalid/parse_missing_semicolon.oimp", "3", "Parse error", "line 4"},
                {"programs/invalid/type_append_bool.oimp", "4", "Type error", "line 4"},
                {"programs/invalid/runtime_divide_zero.oimp", "5", "Runtime error", "line 3"},
                {"programs/invalid/runtime_bad_index.oimp", "5", "Runtime error", "line 3"}
        };
        for (String[] test : cases) {
            Result result = run(test[0], "1");
            assertEquals(Integer.parseInt(test[1]), result.exit(), test[0]);
            assertEquals("", result.output(), test[0]);
            assertTrue(result.error().contains(test[2]), result.error());
            assertTrue(result.error().contains(test[3]), result.error());
            assertTrue(result.error().contains("column"), result.error());
        }
    }

    @Test
    void reportsStackExhaustionInsteadOfCrashing() throws Exception {
        Path source = Files.createTempFile(Path.of("target"), "oimp-cli-", ".oimp");
        try {
            Files.writeString(source, "class R { int count(int n) { if (n == 0) { return 0; } "
                    + "else { return 1 + this.count(n - 1); } } } "
                    + "main(int n) { R r = new R(); return r.count(n); }");
            Result deep = run(source.toString(), "20000");
            assertEquals(0, deep.exit(), deep.error());
            assertEquals("20000" + System.lineSeparator(), deep.output());

            Files.writeString(source, "class R { int forever(int n) { return this.forever(n); } } "
                    + "main(int n) { return new R().forever(n); }");
            Result endless = run(source.toString(), "0");
            assertEquals(5, endless.exit());
            assertEquals("", endless.output());
            assertTrue(endless.error().contains("Runtime error: Stack exhausted"), endless.error());
        } finally {
            Files.deleteIfExists(source);
        }
    }

    @Test
    void ignoresLeadingByteOrderMark() throws Exception {
        Path source = Files.createTempFile(Path.of("target"), "oimp-cli-", ".oimp");
        try {
            Files.writeString(source, "﻿main(int x) { return x; }");
            Result result = run(source.toString(), "7");
            assertEquals(0, result.exit(), result.error());
            assertEquals("7" + System.lineSeparator(), result.output());
        } finally {
            Files.deleteIfExists(source);
        }
    }

    @Test
    void lexTypeAndRuntimeErrorsAreClassified() throws Exception {
        Path source = Files.createTempFile(Path.of("target"), "oimp-cli-", ".oimp");
        try {
            Files.writeString(source, "main(int x) { return @; }");
            Result lex = run(source.toString(), "0");
            assertEquals(2, lex.exit());
            assertTrue(lex.error().contains("Lex error"));
            assertTrue(lex.error().contains("line 1, column 22"));

            Files.writeString(source, "main(int x) { return true + (1 / 0); }");
            Result type = run(source.toString(), "0");
            assertEquals(4, type.exit());
            assertTrue(type.error().contains("Type error"));

            Files.writeString(source, "main(int x) { return 9223372036854775807 + x; }");
            Result overflow = run(source.toString(), "1");
            assertEquals(5, overflow.exit());
            assertTrue(overflow.error().contains("overflow"));

            Files.writeString(source, "main(int x) { return x - 2; }");
            Result negativeResult = run(source.toString(), "1");
            assertEquals(5, negativeResult.exit());
            assertTrue(negativeResult.error().contains("natural number"));
        } finally {
            Files.deleteIfExists(source);
        }
    }
}
