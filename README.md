# Objective-Imp (O-IMP)

Objective-Imp is a small, statically typed imperative language with classes, shared object references, and built-in `List` and `Set` types. Its Java interpreter lexes, parses, and type-checks source before evaluation.

## Build and run

Requires JDK 21 or later and Maven 3.9. From this directory:

```sh
mvn -q package
java -jar target/objective-imp.jar programs/add.oimp 3 4
```

The command prints `7`. General form:

```text
java -jar target/objective-imp.jar <file.oimp> <n1> [n2 ...]
```

The number of inputs must match the `int` parameters of `main`, in order. Each input is a decimal natural number from `0` through `9223372036854775807`. Success prints exactly one natural number on standard output. Errors go to standard error and return a non-zero exit code.

| Exit code | Meaning |
|---|---|
| 0 | Successful result |
| 1 | Command-line input or source-file error |
| 2 | Lexical error |
| 3 | Parse error |
| 4 | Static type error |
| 5 | Runtime error |

Run tests with `mvn -q test`. The `programs/expected/*.txt` files contain golden cases in `inputs|output` format. `programs/invalid/` contains rejected source files.

## Example programs

```sh
java -jar target/objective-imp.jar programs/add.oimp 3 4        # 7
java -jar target/objective-imp.jar programs/half.oimp 7         # 3
java -jar target/objective-imp.jar programs/factorial.oimp 5    # 120
java -jar target/objective-imp.jar programs/fibonacci.oimp 7    # 13
java -jar target/objective-imp.jar programs/gradebook.oimp 3 4  # 12
```

`half`, `factorial`, and `fibonacci` compute their results with O-IMP loops. `gradebook` uses a class, methods, aliased references, a `List` of grades, and a `Set` of distinct grades. Its result is the sum of three recorded grades plus the number of distinct grades. The two variables in `main` refer to the same gradebook object.

## Language at a glance

```text
class Counter {
    int count;
    int add(int amount) {
        this.count = this.count + amount;
        return this.count;
    }
}

main(int x) {
    Counter counter = new Counter();
    return counter.add(x);
}
```

A file has zero or more classes followed by exactly one `main(int x1, ...)` with at least one parameter. Every local declaration has an initializer. Class fields come before methods; `int`, `bool`, `List`, and `Set` fields receive `0`, `false`, or separate fresh empty collections. Class-typed fields are excluded. Methods have a non-void return type and must return on every terminating path. Inside methods, field access uses `this.field`.

Statements include declarations, assignments, field assignments, expression statements, `skip;`, `return`, nested blocks, `if (...) { ... } else { ... }`, and `while (...) { ... }`. The `else` branch and braces are required. Nested blocks can shadow names; assignment updates the nearest visible binding. `//` starts a line comment.

Expressions use `+ - * / %`, comparisons, primitive `==` and `!=`, `&&`, `||`, unary `-` and `!`, object creation, fields, and dotted calls. The parser applies the usual precedence and left associativity; `&&` and `||` short-circuit. Receivers, operands, and arguments evaluate left to right. Equality accepts two `int` values or two `bool` values, but not object references.

`List` holds integers and supports `append(int): List`, `get(int): int` (zero-based), and `size(): int`. `Set` holds integers and supports `add(int): Set`, `contains(int): bool`, and `size(): int`. `append` and `add` mutate and return the same reference; `Set.add` ignores duplicates. Object and collection references can be shared, so changes through one alias are visible through another.

## Numeric and runtime limits

O-IMP `int` is a signed 64-bit Java `long`. Source literals and CLI inputs are non-negative, but unary minus allows negative intermediate values. Arithmetic is checked: overflow, division or remainder by zero, and an out-of-range `List.get` index are runtime errors. Division truncates toward zero and remainder has the dividend's sign. A negative final `main` result is a runtime error.

`20!` and `F₉₂` fit in the numeric range; larger factorial or Fibonacci values overflow. The sample `half` program uses repeated subtraction, so very large inputs take proportionally many loop iterations.

The interpreter is recursive and runs on a thread with a 256 MB stack. A simple recursive method can make over 100,000 nested calls; unbounded or much deeper recursion ends in a runtime error (exit code 5), and a source file nested too deeply to parse is a parse error (exit code 3). `append` and `add` copy the collection they update, so building a collection of `n` elements takes time proportional to `n²`. Source files are read as UTF-8, with or without a byte-order mark.

There is no inheritance, null, generics, interfaces, or reference equality.
