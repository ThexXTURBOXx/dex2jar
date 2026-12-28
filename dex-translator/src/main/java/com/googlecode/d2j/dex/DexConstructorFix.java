package com.googlecode.d2j.dex;

import com.googlecode.d2j.DexConstants;
import com.googlecode.d2j.DexLabel;
import com.googlecode.d2j.Method;
import com.googlecode.d2j.node.DexClassNode;
import com.googlecode.d2j.node.DexCodeNode;
import com.googlecode.d2j.node.DexFileNode;
import com.googlecode.d2j.node.DexMethodNode;
import com.googlecode.d2j.node.TryCatchNode;
import com.googlecode.d2j.node.insn.BaseSwitchStmtNode;
import com.googlecode.d2j.node.insn.ConstStmtNode;
import com.googlecode.d2j.node.insn.DexLabelStmtNode;
import com.googlecode.d2j.node.insn.DexStmtNode;
import com.googlecode.d2j.node.insn.JumpStmtNode;
import com.googlecode.d2j.node.insn.MethodStmtNode;
import com.googlecode.d2j.node.insn.Stmt0RNode;
import com.googlecode.d2j.node.insn.Stmt2RNode;
import com.googlecode.d2j.node.insn.TypeStmtNode;
import com.googlecode.d2j.reader.Op;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * ART lets an object be initialized by the constructor of any superclass, the JVM only by one of its own class. The same
 * goes for constructors, which can skip superclasses on ART. R8 makes use of both to remove trivial constructors.
 * <p>
 * Redirects such calls to added constructors, which only forward to the one that was called originally.
 */
public final class DexConstructorFix {

    private static final String INIT = "<init>";

    private static final String THIS = "this";

    private final Map<String, DexClassNode> classes = new HashMap<>();

    private final Map<Method, DexMethodNode> declared = new HashMap<>();

    /** Added constructors and the ones they forward to */
    private final Map<Method, Method> forwarders = new HashMap<>();

    private DexConstructorFix() {
    }

    public static void fix(DexFileNode dex) {
        if (dex.clzs != null) {
            new DexConstructorFix().fix(dex.clzs);
        }
    }

    private void fix(List<DexClassNode> clzs) {
        for (DexClassNode clz : clzs) {
            classes.put(clz.className, clz);
            if (clz.methods != null) {
                clz.methods.stream().filter(method -> INIT.equals(method.method.getName()))
                        .forEach(method -> declared.put(method.method, method));
            }
        }
        for (DexClassNode clz : clzs) {
            // constructors are added to the list meanwhile
            for (int i = 0, size = clz.methods == null ? 0 : clz.methods.size(); i < size; i++) {
                DexMethodNode method = clz.methods.get(i);
                if (method.codeNode != null) {
                    fix(clz, method);
                }
            }
        }
    }

    private void fix(DexClassNode clz, DexMethodNode method) {
        List<DexStmtNode> stmts = method.codeNode.stmts;
        int nullRegister = method.codeNode.totalRegister;
        boolean needsNull = false;
        ReceiverFinder receivers = null;
        for (int i = 0; i < stmts.size(); i++) {
            DexStmtNode stmt = stmts.get(i);
            if (stmt.op != Op.INVOKE_DIRECT && stmt.op != Op.INVOKE_DIRECT_RANGE) {
                continue;
            }
            MethodStmtNode call = (MethodStmtNode) stmt;
            if (!INIT.equals(call.method.getName())) {
                continue;
            }
            if (receivers == null) {
                receivers = new ReceiverFinder(method);
            }
            String type = receivers.find(i, call.args[0]);
            Method called = resolve(call.method);
            if (THIS.equals(type)) {
                type = clz.className.equals(called.getOwner()) ? clz.className : clz.superClass;
            }
            if (type == null || type.equals(call.method.getOwner()) && called == call.method) {
                continue;
            }
            Method target = type.equals(called.getOwner()) ? called : forward(type, called);
            int[] args = Arrays.copyOf(call.args, call.args.length + target.getParameterTypes().length
                    - called.getParameterTypes().length);
            if (args.length > call.args.length) {
                Arrays.fill(args, call.args.length, args.length, nullRegister);
                needsNull = true;
            }
            stmts.set(i, new MethodStmtNode(call.op, args, target));
        }
        if (needsNull) {
            addNullRegister(method);
        }
    }

    /** Constructors can be inherited on ART */
    private Method resolve(Method called) {
        Method method = called;
        for (int i = classes.size(); i > 0 && !declared.containsKey(method); i--) {
            DexClassNode clz = classes.get(method.getOwner());
            if (clz == null || clz.superClass == null) {
                break;
            }
            method = new Method(clz.superClass, INIT, called.getProto());
        }
        return method;
    }

    /** @return constructor of {@code type} which runs {@code called} and no other constructor body */
    private Method forward(String type, Method called) {
        if (type.equals(called.getOwner())) {
            makeAccessible(declared.get(called));
            return called;
        }
        Method forwarder = new Method(type, INIT, called.getProto());
        DexClassNode clz = classes.get(type);
        if (clz == null || clz.superClass == null) {
            return forwarder;
        }
        while (declared.containsKey(forwarder) || !called.equals(forwarders.getOrDefault(forwarder, called))) {
            // already used for something else, add another parameter to tell them apart
            String[] params = Stream.concat(Arrays.stream(forwarder.getParameterTypes()), Stream.of(called.getOwner()))
                    .toArray(String[]::new);
            forwarder = new Method(type, INIT, params, "V");
        }
        if (forwarders.putIfAbsent(forwarder, called) == null) {
            DexMethodNode node = new DexMethodNode(
                    DexConstants.ACC_PUBLIC | DexConstants.ACC_SYNTHETIC | DexConstants.ACC_CONSTRUCTOR, forwarder);
            node.codeNode = forwardingCode(forwarder, forward(clz.superClass, called), called);
            if (clz.methods == null) {
                clz.methods = new ArrayList<>();
            }
            clz.methods.add(node);
        }
        return forwarder;
    }

    private static DexCodeNode forwardingCode(Method forwarder, Method target, Method called) {
        // v0 = null, v1 = this, followed by the parameters
        int forwarded = 1 + registerCount(called.getParameterTypes());
        int[] args = Arrays.copyOf(IntStream.rangeClosed(1, forwarded).toArray(),
                forwarded + target.getParameterTypes().length - called.getParameterTypes().length);
        DexCodeNode code = new DexCodeNode();
        code.totalRegister = 2 + registerCount(forwarder.getParameterTypes());
        code.stmts.add(new ConstStmtNode(Op.CONST_4, 0, 0));
        code.stmts.add(new MethodStmtNode(Op.INVOKE_DIRECT_RANGE, args, target));
        code.stmts.add(new Stmt0RNode(Op.RETURN_VOID));
        return code;
    }

    /** Parameters are passed in the last registers, so they have to be moved back to where the code expects them */
    private static void addNullRegister(DexMethodNode method) {
        List<DexStmtNode> stmts = new ArrayList<>();
        int register = firstRegister(method);
        if ((method.access & DexConstants.ACC_STATIC) == 0) {
            stmts.add(new Stmt2RNode(Op.MOVE_OBJECT_16, register, ++register));
        }
        for (String type : method.method.getParameterTypes()) {
            Op op = isWide(type) ? Op.MOVE_WIDE_16 : type.length() > 1 ? Op.MOVE_OBJECT_16 : Op.MOVE_16;
            stmts.add(new Stmt2RNode(op, register, register + 1));
            register += isWide(type) ? 2 : 1;
        }
        stmts.add(new ConstStmtNode(Op.CONST_4, method.codeNode.totalRegister++, 0));
        method.codeNode.stmts.addAll(0, stmts);
    }

    /** The class of the original caller might be in another package */
    private static void makeAccessible(DexMethodNode constructor) {
        if (constructor != null && (constructor.access & (DexConstants.ACC_PUBLIC | DexConstants.ACC_PROTECTED)) == 0) {
            constructor.access = constructor.access & ~DexConstants.ACC_PRIVATE | DexConstants.ACC_PROTECTED;
        }
    }

    private static int firstRegister(DexMethodNode method) {
        return method.codeNode.totalRegister - registerCount(method.method.getParameterTypes())
                - ((method.access & DexConstants.ACC_STATIC) == 0 ? 1 : 0);
    }

    private static int registerCount(String[] types) {
        return types.length + (int) Arrays.stream(types).filter(DexConstructorFix::isWide).count();
    }

    private static boolean isWide(String type) {
        return "J".equals(type) || "D".equals(type);
    }

    /**
     * Follows the register of a constructor call back to the {@code new-instance}.
     * <p>
     * ART only accepts the call if it is the same object on every path, so finding it on one of them is enough.
     */
    private static final class ReceiverFinder {

        private final DexCodeNode code;

        private final int thisRegister;

        private final Deque<int[]> todo = new ArrayDeque<>();

        private final Set<Long> visited = new HashSet<>();

        /** Where a label is reached from, apart from the statement before it */
        private Map<DexLabel, List<Integer>> origins;

        ReceiverFinder(DexMethodNode method) {
            code = method.codeNode;
            thisRegister = INIT.equals(method.method.getName()) ? firstRegister(method) : -1;
        }

        /** @return the type of the object, {@link #THIS} or null if unknown */
        String find(int call, int register) {
            todo.clear();
            visited.clear();
            for (int[] next = {call, register}; next != null; next = todo.poll()) {
                String type = follow(next[0], next[1]);
                if (type != null) {
                    return type;
                }
            }
            return null;
        }

        private String follow(int index, int register) {
            for (int i = index - 1; i >= 0; i--) {
                DexStmtNode stmt = code.stmts.get(i);
                if (stmt.op == null) {
                    if (!visited.add((long) i << 32 | register)) {
                        return null;
                    }
                    for (int origin : getOrigins(((DexLabelStmtNode) stmt).label)) {
                        todo.add(new int[]{origin, register});
                    }
                } else if (!stmt.op.canContinue()) {
                    return null;
                } else if (stmt.op == Op.NEW_INSTANCE) {
                    if (((TypeStmtNode) stmt).a == register) {
                        return ((TypeStmtNode) stmt).type;
                    }
                } else if (stmt.op == Op.MOVE_OBJECT || stmt.op == Op.MOVE_OBJECT_FROM16
                        || stmt.op == Op.MOVE_OBJECT_16) {
                    if (((Stmt2RNode) stmt).a == register) {
                        register = ((Stmt2RNode) stmt).b;
                    }
                }
            }
            return register == thisRegister ? THIS : null;
        }

        private List<Integer> getOrigins(DexLabel label) {
            if (origins == null) {
                origins = new HashMap<>();
                Map<DexLabel, Integer> labels = new HashMap<>();
                for (int i = 0; i < code.stmts.size(); i++) {
                    DexStmtNode stmt = code.stmts.get(i);
                    if (stmt instanceof DexLabelStmtNode) {
                        labels.put(((DexLabelStmtNode) stmt).label, i);
                    } else if (stmt instanceof JumpStmtNode) {
                        addOrigin(((JumpStmtNode) stmt).label, i);
                    } else if (stmt instanceof BaseSwitchStmtNode) {
                        int origin = i;
                        Arrays.stream(((BaseSwitchStmtNode) stmt).labels).forEach(target -> addOrigin(target, origin));
                    }
                }
                if (code.tryStmts != null) {
                    for (TryCatchNode tryStmt : code.tryStmts) {
                        Integer start = labels.get(tryStmt.start);
                        if (start != null) {
                            Arrays.stream(tryStmt.handler).forEach(handler -> addOrigin(handler, start + 1));
                        }
                    }
                }
            }
            return origins.getOrDefault(label, Collections.emptyList());
        }

        private void addOrigin(DexLabel label, int index) {
            origins.computeIfAbsent(label, k -> new ArrayList<>()).add(index);
        }

    }

}
