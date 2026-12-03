package com.sachin_k.interp;

import com.sachin_k.SourcePos;
import com.sachin_k.ast.ClassDecl;
import com.sachin_k.ast.MethodDecl;
import com.sachin_k.ast.Param;
import com.sachin_k.ast.Program;
import com.sachin_k.ast.expr.*;
import com.sachin_k.ast.stmt.*;
import com.sachin_k.error.RuntimeError;
import com.sachin_k.types.TypeChecker;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Big-step evaluator. The heap persists through expressions and calls. */
public final class Interpreter {
    private final Map<String, ClassDecl> classes = new HashMap<>();
    private Heap heap;

    /** Type-check, bind natural-number inputs, and return main's natural-number result. */
    public long run(Program program, List<Long> inputs) {
        // P-Run: the program must type-check; inputs bind to main's parameters; the result must be >= 0.
        new TypeChecker().check(program);
        if (inputs.size() != program.mainParams().size()) {
            throw new RuntimeError("main expects " + program.mainParams().size()
                    + " input(s), found " + inputs.size(), program.pos());
        }
        for (Long input : inputs) {
            if (input == null || input < 0) {
                throw new RuntimeError("Inputs must be natural numbers", program.pos());
            }
        }
        classes.clear();
        for (ClassDecl declaration : program.classes()) classes.put(declaration.name(), declaration);
        heap = new Heap();
        Environment main = new Environment();
        main.enterScope();
        for (int i = 0; i < inputs.size(); i++) {
            Param parameter = program.mainParams().get(i);
            main.declare(parameter.name(), new IntValue(inputs.get(i)), parameter.pos());
        }
        // S-Seq-Return: main's braces share its parameter scope.
        ReturnSignal signal = execStatements(program.mainBody().statements(), main, null);
        if (!(signal instanceof ReturnSignal.Returned returned)
                || !(returned.value() instanceof IntValue result)) {
            throw new RuntimeError("main did not return an int", program.mainBody().pos());
        }
        if (result.value() < 0) {
            throw new RuntimeError("main result must be a natural number", program.mainBody().pos());
        }
        return result.value();
    }

    private Value eval(Expr expression, Environment env, AddressValue thisAddress) {
        return switch (expression) {
            // E-Int
            case IntLit literal -> new IntValue(literal.value());
            // E-Bool
            case BoolLit literal -> new BoolValue(literal.value());
            // E-Var
            case Var variable -> env.lookup(variable.name(), variable.pos());
            // E-This
            case This ignored -> thisAddress;
            // E-New-List
            case NewList list -> heap.allocateList(list.pos());
            // E-New-Set
            case NewSet set -> heap.allocateSet(set.pos());
            // E-New-Object
            case NewObject object -> heap.allocateInstance(classes.get(object.className()));
            // E-Unary-Neg, E-Unary-Not
            case Unary unary -> evalUnary(unary, env, thisAddress);
            // E-Add and the other binary rules
            case Binary binary -> evalBinary(binary, env, thisAddress);
            // E-Field
            case FieldAccess field -> {
                AddressValue receiver = (AddressValue) eval(field.receiver(), env, thisAddress);
                InstanceObject object = (InstanceObject) heap.read(receiver, field.pos());
                yield object.fields().get(field.field());
            }
            // E-Call and the built-in List/Set call rules
            case MethodCall call -> evalCall(call, env, thisAddress);
        };
    }

    private Value evalUnary(Unary unary, Environment env, AddressValue thisAddress) {
        Value operand = eval(unary.operand(), env, thisAddress);
        return switch (unary.operator()) {
            // E-Unary-Neg
            case "-" -> new IntValue(checked(() -> Math.negateExact(((IntValue) operand).value()), unary.pos()));
            // E-Unary-Not
            case "!" -> new BoolValue(!((BoolValue) operand).value());
            default -> throw new IllegalStateException("Unchecked unary operator: " + unary.operator());
        };
    }

    private Value evalBinary(Binary binary, Environment env, AddressValue thisAddress) {
        Value left = eval(binary.left(), env, thisAddress);
        if (binary.operator().equals("&&")) {
            // E-And-False, E-And-True
            if (!((BoolValue) left).value()) return new BoolValue(false);
            return new BoolValue(((BoolValue) eval(binary.right(), env, thisAddress)).value());
        }
        if (binary.operator().equals("||")) {
            // E-Or-True, E-Or-False
            if (((BoolValue) left).value()) return new BoolValue(true);
            return new BoolValue(((BoolValue) eval(binary.right(), env, thisAddress)).value());
        }
        Value right = eval(binary.right(), env, thisAddress);
        return switch (binary.operator()) {
            // E-Add
            case "+" -> new IntValue(checked(() -> Math.addExact(intOf(left), intOf(right)), binary.pos()));
            // E-Sub
            case "-" -> new IntValue(checked(() -> Math.subtractExact(intOf(left), intOf(right)), binary.pos()));
            // E-Mul
            case "*" -> new IntValue(checked(() -> Math.multiplyExact(intOf(left), intOf(right)), binary.pos()));
            // E-Div
            case "/" -> new IntValue(divide(intOf(left), intOf(right), binary.pos()));
            // E-Mod
            case "%" -> new IntValue(remainder(intOf(left), intOf(right), binary.pos()));
            // E-Lt, E-Le, E-Gt, E-Ge
            case "<" -> new BoolValue(intOf(left) < intOf(right));
            case "<=" -> new BoolValue(intOf(left) <= intOf(right));
            case ">" -> new BoolValue(intOf(left) > intOf(right));
            case ">=" -> new BoolValue(intOf(left) >= intOf(right));
            // E-Eq, E-Ne: the type checker permits only primitive equality.
            case "==" -> new BoolValue(left.equals(right));
            case "!=" -> new BoolValue(!left.equals(right));
            default -> throw new IllegalStateException("Unchecked binary operator: " + binary.operator());
        };
    }

    private static long intOf(Value value) { return ((IntValue) value).value(); }

    private static long checked(java.util.function.LongSupplier operation, SourcePos pos) {
        try { return operation.getAsLong(); }
        catch (ArithmeticException error) { throw new RuntimeError("Arithmetic overflow", pos); }
    }

    private static long divide(long left, long right, SourcePos pos) {
        if (right == 0) throw new RuntimeError("Division by zero", pos);
        if (left == Long.MIN_VALUE && right == -1) throw new RuntimeError("Arithmetic overflow", pos);
        return left / right;
    }

    private static long remainder(long left, long right, SourcePos pos) {
        if (right == 0) throw new RuntimeError("Remainder by zero", pos);
        return left % right;
    }

    private Value evalCall(MethodCall call, Environment caller, AddressValue thisAddress) {
        // E-Call: receiver, then each argument, left to right.
        AddressValue receiver = (AddressValue) eval(call.receiver(), caller, thisAddress);
        List<Value> arguments = new ArrayList<>();
        for (Expr argument : call.arguments()) arguments.add(eval(argument, caller, thisAddress));
        HeapObject object = heap.read(receiver, call.pos());
        return switch (object) {
            case InstanceObject instance -> callClassMethod(instance, receiver, call, arguments);
            case ListObject list -> callList(list, receiver, call, arguments);
            case SetObject set -> callSet(set, receiver, call, arguments);
        };
    }

    private Value callClassMethod(InstanceObject instance, AddressValue receiver,
                                  MethodCall call, List<Value> arguments) {
        // E-Call: a fresh callee environment; the caller's heap is shared.
        ClassDecl declaration = classes.get(instance.className());
        MethodDecl method = declaration.methods().stream()
                .filter(candidate -> candidate.name().equals(call.name())).findFirst().orElseThrow();
        Environment callee = new Environment();
        callee.enterScope();
        for (int i = 0; i < arguments.size(); i++) {
            callee.declare(method.params().get(i).name(), arguments.get(i), method.params().get(i).pos());
        }
        ReturnSignal signal = execStatements(method.body().statements(), callee, receiver);
        if (signal instanceof ReturnSignal.Returned returned) return returned.value();
        throw new RuntimeError("Method '" + call.name() + "' did not return", call.pos());
    }

    private Value callList(ListObject list, AddressValue receiver,
                           MethodCall call, List<Value> arguments) {
        return switch (call.name()) {
            // E-List-Append
            case "append" -> {
                heap.replace(receiver, list.withAppended(intOf(arguments.getFirst())), call.pos());
                yield receiver;
            }
            // E-List-Get
            case "get" -> {
                long index = intOf(arguments.getFirst());
                if (index < 0 || index >= list.elements().size()) {
                    throw new RuntimeError("List index out of range: " + index, call.pos());
                }
                yield new IntValue(list.elements().get((int) index));
            }
            // E-List-Size
            case "size" -> new IntValue(list.elements().size());
            default -> throw new IllegalStateException("Unchecked List method: " + call.name());
        };
    }

    private Value callSet(SetObject set, AddressValue receiver,
                          MethodCall call, List<Value> arguments) {
        return switch (call.name()) {
            // E-Set-Add
            case "add" -> {
                heap.replace(receiver, set.withAdded(intOf(arguments.getFirst())), call.pos());
                yield receiver;
            }
            // E-Set-Contains
            case "contains" -> new BoolValue(set.elements().contains(intOf(arguments.getFirst())));
            // E-Set-Size
            case "size" -> new IntValue(set.elements().size());
            default -> throw new IllegalStateException("Unchecked Set method: " + call.name());
        };
    }

    private ReturnSignal execStatements(List<Stmt> statements, Environment env, AddressValue thisAddress) {
        // S-Seq-Empty, S-Seq-Normal, S-Seq-Return
        for (Stmt statement : statements) {
            ReturnSignal signal = exec(statement, env, thisAddress);
            if (signal instanceof ReturnSignal.Returned) return signal;
        }
        return new ReturnSignal.Normal();
    }

    private ReturnSignal execBlock(Block block, Environment env, AddressValue thisAddress) {
        // S-Block
        env.enterScope();
        try { return execStatements(block.statements(), env, thisAddress); }
        finally { env.leaveScope(); }
    }

    private ReturnSignal exec(Stmt statement, Environment env, AddressValue thisAddress) {
        return switch (statement) {
            // S-Skip
            case Skip ignored -> new ReturnSignal.Normal();
            // S-Decl
            case VarDecl declaration -> {
                env.declare(declaration.name(), eval(declaration.initializer(), env, thisAddress),
                        declaration.pos());
                yield new ReturnSignal.Normal();
            }
            // S-Assign
            case Assign assignment -> {
                env.assign(assignment.name(), eval(assignment.value(), env, thisAddress),
                        assignment.pos());
                yield new ReturnSignal.Normal();
            }
            // S-Field-Assign
            case FieldAssign assignment -> {
                AddressValue receiver = (AddressValue) eval(assignment.receiver(), env, thisAddress);
                Value value = eval(assignment.value(), env, thisAddress);
                InstanceObject current = (InstanceObject) heap.read(receiver, assignment.pos());
                heap.replace(receiver, current.withField(assignment.field(), value), assignment.pos());
                yield new ReturnSignal.Normal();
            }
            // S-Block
            case Block block -> execBlock(block, env, thisAddress);
            // S-If-True, S-If-False
            case If conditional -> ((BoolValue) eval(conditional.condition(), env, thisAddress)).value()
                    ? execBlock(conditional.thenBranch(), env, thisAddress)
                    : execBlock(conditional.elseBranch(), env, thisAddress);
            // S-While-False, S-While-True, S-While-Return
            case While loop -> {
                while (((BoolValue) eval(loop.condition(), env, thisAddress)).value()) {
                    ReturnSignal signal = execBlock(loop.body(), env, thisAddress);
                    if (signal instanceof ReturnSignal.Returned) yield signal;
                }
                yield new ReturnSignal.Normal();
            }
            // S-Return
            case Return returned -> new ReturnSignal.Returned(eval(returned.value(), env, thisAddress));
            // S-Expr
            case ExprStmt expression -> {
                eval(expression.expression(), env, thisAddress);
                yield new ReturnSignal.Normal();
            }
        };
    }
}
