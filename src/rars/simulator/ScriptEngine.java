package rars.simulator;

import rars.AssemblyException;
import rars.Globals;
import rars.Settings;
import rars.SimulationException;
import rars.api.Options;
import rars.api.Program;
import rars.riscv.InstructionSet;
import rars.riscv.hardware.AddressErrorException;
import rars.riscv.hardware.ControlAndStatusRegisterFile;
import rars.riscv.hardware.FloatingPointRegisterFile;
import rars.riscv.hardware.Memory;
import rars.riscv.hardware.Register;
import rars.riscv.hardware.RegisterFile;
import rars.riscv.hardware.VectorRegister;
import rars.riscv.hardware.VectorRegisterFile;
import rars.util.Binary;

import javax.swing.*;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Extensible embedded scripting engine for RARS-VECT.
 * Supports interactive CLI console execution, sourcing script files,
 * replayable command logging, and both GUI and headless execution.
 */
public final class ScriptEngine {
    private static final ScriptEngine INSTANCE = new ScriptEngine();
    private static final int MAX_SOURCE_DEPTH = 16;
    private static final int MAX_LOOP_ITERATIONS = 100_000;

    private static final class BreakLoopSignal extends RuntimeException {
        BreakLoopSignal() { super(null, null, false, false); }
    }

    private static final class ContinueLoopSignal extends RuntimeException {
        ContinueLoopSignal() { super(null, null, false, false); }
    }

    private enum BlockKind { IF, WHILE, FOREACH }

    private static final class IfBranch {
        final String condition; // null for else
        final List<String> lines = new ArrayList<>();
        IfBranch(String condition) { this.condition = condition; }
    }

    private static final class BlockFrame {
        final BlockKind kind;
        final String header;
        final List<IfBranch> branches = new ArrayList<>();
        final List<String> lines = new ArrayList<>();
        int nestedDepth = 0;

        BlockFrame(BlockKind kind, String header) {
            this.kind = kind;
            this.header = header;
            if (kind == BlockKind.IF) {
                branches.add(new IfBranch(header));
            }
        }

        void startNewBranch(String cond) {
            branches.add(new IfBranch(cond));
        }

        void addLine(String line) {
            if (kind == BlockKind.IF) {
                branches.get(branches.size() - 1).lines.add(line);
            } else {
                lines.add(line);
            }
        }
    }

    public interface ScriptCommand {
        String getUsage();
        String getDescription();
        void execute(String args, ScriptContext ctx) throws Exception;
    }

    public interface ScriptListener {
        void onOutput(String line);
        void onLogUpdated();
    }

    public static final class ScriptContext {
        private final File baseDir;
        private final int depth;

        ScriptContext(File baseDir, int depth) {
            this.baseDir = baseDir;
            this.depth = depth;
        }

        public File resolveFile(String path) {
            File f = new File(path);
            if (!f.isAbsolute() && baseDir != null) {
                File rel = new File(baseDir, path);
                if (rel.exists()) {
                    return rel;
                }
            }
            return f;
        }
    }

    private final Map<String, ScriptCommand> commands = new LinkedHashMap<>();
    private final List<String> replayLog = new ArrayList<>();
    private final List<ScriptListener> listeners = new ArrayList<>();

    private final Set<Integer> headlessBreakpoints = new TreeSet<>();
    private final Map<Integer, BreakpointCondition> headlessConditions = new HashMap<>();
    private final Map<String, String> variables = new LinkedHashMap<>();
    private final Deque<BlockFrame> interactiveBlockStack = new ArrayDeque<>();
    private Program headlessProgram;
    private String loadedFilePath;
    private boolean headlessAssembled = false;

    private ScriptEngine() {
        BreakpointCondition.setCapabilityResolver(this::queryCapability);
        BreakpointCondition.setBreakpointHitsResolver(this::queryBreakpointHits);
        BreakpointCondition.setSymbolResolver(this::lookupSymbolAddress);
        registerBuiltins();
    }

    public static ScriptEngine getInstance() {
        return INSTANCE;
    }

    Program getHeadlessProgram() {
        return headlessProgram;
    }

    public void registerCommand(String name, ScriptCommand cmd) {
        commands.put(name.toLowerCase(), cmd);
    }

    public synchronized void addListener(ScriptListener listener) {
        if (listener != null && !listeners.contains(listener)) {
            listeners.add(listener);
        }
    }

    public synchronized void removeListener(ScriptListener listener) {
        listeners.remove(listener);
    }

    public synchronized String getReplayLogText() {
        StringBuilder sb = new StringBuilder();
        for (String line : replayLog) {
            sb.append(line).append('\n');
        }
        return sb.toString();
    }

    public synchronized void clearLog() {
        replayLog.clear();
        for (ScriptListener l : listeners) {
            l.onLogUpdated();
        }
    }

    public void saveLog(File target) throws IOException {
        try (PrintWriter pw = new PrintWriter(target, StandardCharsets.UTF_8)) {
            pw.print(getReplayLogText());
        }
    }

    private synchronized void emitOutput(String text) {
        for (String line : text.split("\n", -1)) {
            replayLog.add(line.isEmpty() ? "#" : "# " + line);
            for (ScriptListener l : listeners) {
                l.onOutput(line);
            }
        }
    }

    private synchronized void recordCommand(String rawLine) {
        replayLog.add(rawLine);
        for (ScriptListener l : listeners) {
            l.onOutput("> " + rawLine);
        }
    }

    public boolean executeLine(String rawLine) {
        return executeLine(rawLine, new ScriptContext(new File(System.getProperty("user.dir")), 0), interactiveBlockStack, true);
    }

    private boolean executeLine(String rawLine, ScriptContext ctx, Deque<BlockFrame> blockStack, boolean record) {
        if (rawLine == null) {
            return true;
        }
        String trimmed = rawLine.trim();
        if (trimmed.isEmpty() || trimmed.startsWith("#")) {
            return true;
        }
        if (record) {
            recordCommand(trimmed);
        }

        int space = -1;
        for (int i = 0; i < trimmed.length(); i++) {
            if (Character.isWhitespace(trimmed.charAt(i))) {
                space = i;
                break;
            }
        }
        String cmdName = (space < 0 ? trimmed : trimmed.substring(0, space)).toLowerCase();
        String rawArgs = (space < 0 ? "" : trimmed.substring(space + 1).trim());

        if (!blockStack.isEmpty()) {
            BlockFrame top = blockStack.peek();
            if (top.nestedDepth == 0) {
                if (top.kind == BlockKind.IF) {
                    if ("elif".equals(cmdName)) {
                        if (rawArgs.isEmpty()) {
                            emitOutput("ERROR: 'elif' requires a condition.");
                            blockStack.pop();
                            return false;
                        }
                        top.startNewBranch(rawArgs);
                        return true;
                    }
                    if ("else".equals(cmdName)) {
                        top.startNewBranch(null);
                        return true;
                    }
                    if ("endif".equals(cmdName)) {
                        blockStack.pop();
                        return executeIfBlock(top, ctx);
                    }
                } else if (top.kind == BlockKind.WHILE && "endwhile".equals(cmdName)) {
                    blockStack.pop();
                    return executeWhileBlock(top, ctx);
                } else if (top.kind == BlockKind.FOREACH && "endforeach".equals(cmdName)) {
                    blockStack.pop();
                    return executeForeachBlock(top, ctx);
                }
            }
            if ("if".equals(cmdName) || "while".equals(cmdName) || "foreach".equals(cmdName)) {
                top.nestedDepth++;
            } else if ("endif".equals(cmdName) || "endwhile".equals(cmdName) || "endforeach".equals(cmdName)) {
                if (top.nestedDepth == 0) {
                    emitOutput("ERROR: Unexpected '" + cmdName + "' inside '" + top.kind.name().toLowerCase() + "' block.");
                    blockStack.pop();
                    return false;
                }
                top.nestedDepth--;
            }
            top.addLine(trimmed);
            return true;
        }

        if ("if".equals(cmdName)) {
            if (rawArgs.isEmpty()) {
                emitOutput("ERROR: 'if' requires a condition.");
                return false;
            }
            blockStack.push(new BlockFrame(BlockKind.IF, rawArgs));
            return true;
        }
        if ("while".equals(cmdName)) {
            if (rawArgs.isEmpty()) {
                emitOutput("ERROR: 'while' requires a condition.");
                return false;
            }
            blockStack.push(new BlockFrame(BlockKind.WHILE, rawArgs));
            return true;
        }
        if ("foreach".equals(cmdName)) {
            if (rawArgs.isEmpty()) {
                emitOutput("ERROR: Usage: foreach <var> in <regs|fregs|vregs|csrs|allregs|start..end|items...>");
                return false;
            }
            blockStack.push(new BlockFrame(BlockKind.FOREACH, rawArgs));
            return true;
        }
        if ("elif".equals(cmdName) || "else".equals(cmdName) || "endif".equals(cmdName)
                || "endwhile".equals(cmdName) || "endforeach".equals(cmdName)) {
            emitOutput("ERROR: Unexpected '" + cmdName + "' outside of block.");
            return false;
        }

        String args = expandArgsForCommand(cmdName, rawArgs);

        // Support print/x, print/d, print/u, print/b or p/x etc.
        String lookup = cmdName;
        if (cmdName.startsWith("print/") || cmdName.startsWith("p/")) {
            String fmt = cmdName.substring(cmdName.indexOf('/'));
            lookup = "print";
            args = fmt + (args.isEmpty() ? "" : " " + args);
        } else if ("p".equals(cmdName)) {
            lookup = "print";
        } else if ("b".equals(cmdName)) {
            lookup = "break";
        } else if ("r".equals(cmdName)) {
            lookup = "run";
        } else if ("s".equals(cmdName)) {
            lookup = "step";
        }

        ScriptCommand cmd = commands.get(lookup);
        if (cmd == null) {
            emitOutput("ERROR: Unknown command '" + cmdName + "'. Type 'help' for available commands.");
            return false;
        }
        try {
            cmd.execute(args, ctx);
            return true;
        } catch (BreakLoopSignal | ContinueLoopSignal sig) {
            if (record) {
                emitOutput("ERROR: '" + cmdName + "' used outside of a loop.");
                return false;
            }
            throw sig;
        } catch (Exception e) {
            emitOutput("ERROR: " + (e.getMessage() != null ? e.getMessage() : e.toString()));
            return false;
        }
    }

    public boolean sourceFile(File file) {
        return sourceFile(file, 0);
    }

    private boolean sourceFile(File file, int depth) {
        if (depth > MAX_SOURCE_DEPTH) {
            emitOutput("ERROR: Maximum 'source' nesting depth (" + MAX_SOURCE_DEPTH + ") exceeded.");
            return false;
        }
        if (!file.isFile()) {
            emitOutput("ERROR: Script file not found: " + file.getPath());
            return false;
        }
        ScriptContext childCtx = new ScriptContext(file.getParentFile(), depth + 1);
        Deque<BlockFrame> fileBlocks = new ArrayDeque<>();
        try (BufferedReader br = new BufferedReader(new FileReader(file, StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                if (!executeLine(line, childCtx, fileBlocks, true)) {
                    return false;
                }
            }
            if (!fileBlocks.isEmpty()) {
                emitOutput("ERROR: Unclosed '" + fileBlocks.peek().kind.name().toLowerCase() + "' block in " + file.getPath());
                return false;
            }
            return true;
        } catch (IOException e) {
            emitOutput("ERROR: Failed to read script " + file.getPath() + ": " + e.getMessage());
            return false;
        }
    }

    // --- Built-in commands ---

    private void registerBuiltins() {
        registerCommand("help", new ScriptCommand() {
            @Override public String getUsage() { return "help [command]"; }
            @Override public String getDescription() { return "List available commands or show usage for one command."; }
            @Override public void execute(String args, ScriptContext ctx) {
                if (!args.isEmpty()) {
                    ScriptCommand c = commands.get(args.toLowerCase());
                    if (c == null) {
                        emitOutput("Unknown command: " + args);
                    } else {
                        emitOutput(c.getUsage() + " -- " + c.getDescription());
                    }
                    return;
                }
                StringBuilder sb = new StringBuilder("Available commands:");
                for (Map.Entry<String, ScriptCommand> e : commands.entrySet()) {
                    sb.append('\n').append(String.format("  %-36s %s", e.getValue().getUsage(), e.getValue().getDescription()));
                }
                emitOutput(sb.toString());
            }
        });

        registerCommand("load", new ScriptCommand() {
            @Override public String getUsage() { return "load <file>"; }
            @Override public String getDescription() { return "Load an assembly source file."; }
            @Override public void execute(String args, ScriptContext ctx) throws Exception {
                if (args.isEmpty()) {
                    throw new IllegalArgumentException("Usage: load <file>");
                }
                File f = ctx.resolveFile(stripQuotes(args));
                if (!f.isFile()) {
                    throw new IOException("File not found: " + f.getPath());
                }
                String path = f.getCanonicalPath();
                if (Globals.getGui() != null) {
                    runOnEdt(() -> Globals.getGui().getEditor().open(new ArrayList<>(Collections.singletonList(path))));
                }
                loadedFilePath = path;
                headlessAssembled = false;
                headlessBreakpoints.clear();
                headlessConditions.clear();
                emitOutput("Loaded " + path);
            }
        });

        registerCommand("assemble", new ScriptCommand() {
            @Override public String getUsage() { return "assemble"; }
            @Override public String getDescription() { return "Assemble the currently loaded program."; }
            @Override public void execute(String args, ScriptContext ctx) throws Exception {
                if (Globals.getGui() != null) {
                    final boolean[] ok = {false};
                    runOnEdt(() -> {
                        Globals.getGui().runScriptAssemble();
                        ok[0] = rars.venus.FileStatus.isAssembled();
                    });
                    if (!ok[0]) {
                        throw new IllegalStateException("Assembly failed (see Messages tab).");
                    }
                    emitOutput("Assembled successfully.");
                } else {
                    if (loadedFilePath == null) {
                        throw new IllegalStateException("No program loaded. Use 'load <file>' first.");
                    }
                    Options opt = new Options();
                    opt.startAtMain = Globals.getSettings().getBooleanSetting(Settings.Bool.START_AT_MAIN);
                    opt.selfModifyingCode = Globals.getSettings().getBooleanSetting(Settings.Bool.SELF_MODIFYING_CODE_ENABLED);
                    opt.pseudo = Globals.getSettings().getBooleanSetting(Settings.Bool.EXTENDED_ASSEMBLER_ENABLED);
                    headlessProgram = new Program(opt);
                    headlessProgram.assemble(loadedFilePath);
                    headlessProgram.setup(null, "");
                    headlessAssembled = true;
                    emitOutput("Assembled " + loadedFilePath + " (entry " + Binary.intToHexString(headlessProgram.getStartPC()) + ").");
                }
            }
        });

        registerCommand("break", new ScriptCommand() {
            @Override public String getUsage() { return "break <addr|label> [if <cond>] [count <N>]"; }
            @Override public String getDescription() { return "Set an unconditional or conditional breakpoint with optional hit count N."; }
            @Override public void execute(String args, ScriptContext ctx) throws Exception {
                if (args.isEmpty()) {
                    throw new IllegalArgumentException("Usage: break <addr|label> [if <cond>] [count <N>]");
                }
                String rest = args.trim();
                int count = 1;
                String condExpr = "";

                int countIdx = indexOfKeyword(rest, "count");
                if (countIdx >= 0) {
                    String countPart = rest.substring(countIdx + 5).trim();
                    int sp = countPart.indexOf(' ');
                    String numStr = (sp < 0) ? countPart : countPart.substring(0, sp);
                    count = Binary.stringToInt(numStr);
                    String tail = (sp < 0) ? "" : countPart.substring(sp + 1).trim();
                    rest = (rest.substring(0, countIdx).trim() + " " + tail).trim();
                }

                int ifIdx = indexOfKeyword(rest, "if");
                String targetStr;
                if (ifIdx >= 0) {
                    targetStr = rest.substring(0, ifIdx).trim();
                    condExpr = rest.substring(ifIdx + 2).trim();
                } else {
                    targetStr = rest.trim();
                }
                if (targetStr.isEmpty()) {
                    throw new IllegalArgumentException("Missing breakpoint address or label.");
                }
                int addr = resolveAddress(targetStr);
                BreakpointCondition cond = new BreakpointCondition(condExpr, count);

                if (Globals.getGui() != null) {
                    runOnEdt(() -> Globals.getGui().getMainPane().getExecutePane().getTextSegmentWindow()
                            .setBreakpointFromScript(addr, cond));
                } else {
                    headlessBreakpoints.add(addr);
                    if (cond.isTrivial()) {
                        headlessConditions.remove(addr);
                    } else {
                        headlessConditions.put(addr, cond);
                    }
                }
                emitOutput("Breakpoint set at " + Binary.intToHexString(addr)
                        + (cond.isTrivial() ? "" : " [" + cond.formatSummary() + "]"));
            }
        });

        registerCommand("unbreak", new ScriptCommand() {
            @Override public String getUsage() { return "unbreak <addr|label>"; }
            @Override public String getDescription() { return "Remove breakpoint at the given address or label."; }
            @Override public void execute(String args, ScriptContext ctx) throws Exception {
                if (args.isEmpty()) {
                    throw new IllegalArgumentException("Usage: unbreak <addr|label>");
                }
                int addr = resolveAddress(args.trim());
                if (Globals.getGui() != null) {
                    runOnEdt(() -> Globals.getGui().getMainPane().getExecutePane().getTextSegmentWindow()
                            .removeBreakpointFromScript(addr));
                } else {
                    headlessBreakpoints.remove(addr);
                    headlessConditions.remove(addr);
                }
                emitOutput("Removed breakpoint at " + Binary.intToHexString(addr));
            }
        });

        registerCommand("clearbreaks", new ScriptCommand() {
            @Override public String getUsage() { return "clearbreaks"; }
            @Override public String getDescription() { return "Remove all breakpoints."; }
            @Override public void execute(String args, ScriptContext ctx) throws Exception {
                if (Globals.getGui() != null) {
                    runOnEdt(() -> Globals.getGui().getMainPane().getExecutePane().getTextSegmentWindow()
                            .clearAllBreakpoints());
                } else {
                    headlessBreakpoints.clear();
                    headlessConditions.clear();
                }
                emitOutput("Cleared all breakpoints.");
            }
        });

        ScriptCommand listBreaksCmd = new ScriptCommand() {
            @Override public String getUsage() { return "breaks [addr|label]"; }
            @Override public String getDescription() { return "List active breakpoints with conditions and current/total hit counts."; }
            @Override public void execute(String args, ScriptContext ctx) throws Exception {
                Map<Integer, BreakpointCondition> active = getActiveBreakpointsMap();
                String target = args.trim();
                if (!target.isEmpty()) {
                    int addr = resolveAddress(target);
                    if (!active.containsKey(addr)) {
                        emitOutput("No breakpoint at " + Binary.intToHexString(addr));
                        return;
                    }
                    emitOutput(formatBreakpointLine(addr, active.get(addr)));
                    return;
                }
                if (active.isEmpty()) {
                    emitOutput("No breakpoints set.");
                    return;
                }
                StringBuilder sb = new StringBuilder("Breakpoints:");
                for (Map.Entry<Integer, BreakpointCondition> e : active.entrySet()) {
                    sb.append('\n').append("  ").append(formatBreakpointLine(e.getKey(), e.getValue()));
                }
                emitOutput(sb.toString());
            }
        };
        registerCommand("breaks", listBreaksCmd);
        registerCommand("listbreaks", listBreaksCmd);

        registerCommand("breakhits", new ScriptCommand() {
            @Override public String getUsage() { return "breakhits <addr|label> [reset]"; }
            @Override public String getDescription() { return "Query or reset the current hit count of a breakpoint."; }
            @Override public void execute(String args, ScriptContext ctx) throws Exception {
                String[] parts = args.trim().split("\\s+");
                if (parts.length == 0 || parts[0].isEmpty()) {
                    throw new IllegalArgumentException("Usage: breakhits <addr|label> [reset]");
                }
                int addr = resolveAddress(parts[0]);
                Map<Integer, BreakpointCondition> active = getActiveBreakpointsMap();
                if (!active.containsKey(addr)) {
                    throw new IllegalArgumentException("No breakpoint at " + Binary.intToHexString(addr));
                }
                BreakpointCondition cond = active.get(addr);
                if (parts.length >= 2 && "reset".equalsIgnoreCase(parts[1])) {
                    if (cond != null) {
                        cond.resetHits();
                    }
                    emitOutput("Reset hit count for breakpoint at " + Binary.intToHexString(addr));
                    return;
                }
                int cur = (cond != null) ? cond.getCurrentHits() : 0;
                int target = (cond != null) ? cond.getHitCount() : 1;
                int total = (cond != null) ? cond.getTotalHits() : 0;
                emitOutput(Binary.intToHexString(addr) + ": current=" + cur + "/" + target + ", total=" + total);
            }
        });

        registerCommand("resetbreaks", new ScriptCommand() {
            @Override public String getUsage() { return "resetbreaks"; }
            @Override public String getDescription() { return "Reset hit counters on all active breakpoints without removing them."; }
            @Override public void execute(String args, ScriptContext ctx) throws Exception {
                Map<Integer, BreakpointCondition> active = getActiveBreakpointsMap();
                for (BreakpointCondition c : active.values()) {
                    if (c != null) {
                        c.resetHits();
                    }
                }
                emitOutput("Reset hit counters for " + active.size() + " breakpoint(s).");
            }
        });

        registerCommand("run", new ScriptCommand() {
            @Override public String getUsage() { return "run [maxSteps]"; }
            @Override public String getDescription() { return "Run the assembled program until exit or breakpoint."; }
            @Override public void execute(String args, ScriptContext ctx) throws Exception {
                int maxSteps = args.isEmpty() ? 0 : Binary.stringToInt(args.trim());
                Simulator.Reason reason = runSimulation(maxSteps);
                emitOutput("Stopped: " + reason + " at PC=" + Binary.intToHexString(RegisterFile.getProgramCounter()));
            }
        });

        registerCommand("step", new ScriptCommand() {
            @Override public String getUsage() { return "step [N]"; }
            @Override public String getDescription() { return "Step N instructions (default 1)."; }
            @Override public void execute(String args, ScriptContext ctx) throws Exception {
                int steps = args.isEmpty() ? 1 : Binary.stringToInt(args.trim());
                if (steps < 1) {
                    throw new IllegalArgumentException("Step count must be >= 1");
                }
                Simulator.Reason reason = runSimulation(steps);
                emitOutput("Stepped (" + reason + ") to PC=" + Binary.intToHexString(RegisterFile.getProgramCounter()));
            }
        });

        registerCommand("reset", new ScriptCommand() {
            @Override public String getUsage() { return "reset"; }
            @Override public String getDescription() { return "Reset registers and memory."; }
            @Override public void execute(String args, ScriptContext ctx) throws Exception {
                if (Globals.getGui() != null) {
                    runOnEdt(() -> Globals.getGui().runScriptReset());
                } else if (headlessAssembled && headlessProgram != null) {
                    headlessProgram.setup(null, "");
                    for (BreakpointCondition c : headlessConditions.values()) {
                        c.resetHits();
                    }
                } else {
                    RegisterFile.resetRegisters();
                    FloatingPointRegisterFile.resetRegisters();
                    ControlAndStatusRegisterFile.resetRegisters();
                }
                emitOutput("Reset complete.");
            }
        });

        registerCommand("reg", new ScriptCommand() {
            @Override public String getUsage() { return "reg <name|all>"; }
            @Override public String getDescription() { return "Display one register or all integer registers."; }
            @Override public void execute(String args, ScriptContext ctx) {
                String target = args.trim();
                if (target.isEmpty() || "all".equalsIgnoreCase(target)) {
                    StringBuilder sb = new StringBuilder();
                    Register[] regs = RegisterFile.getRegisters();
                    for (int i = 0; i < regs.length; i++) {
                        if (i > 0 && i % 4 == 0) sb.append('\n');
                        int v = (int) regs[i].getValueNoNotify();
                        sb.append(String.format("%-4s=%s (%d)  ", regs[i].getName(), Binary.intToHexString(v), v));
                    }
                    sb.append(String.format("\n%-4s=%s", "pc", Binary.intToHexString(RegisterFile.getProgramCounter())));
                    emitOutput(sb.toString());
                    return;
                }
                String lower = (target.startsWith("$") ? target.substring(1) : target).toLowerCase();
                if ("pc".equals(lower)) {
                    int pc = RegisterFile.getProgramCounter();
                    emitOutput("pc = " + Binary.intToHexString(pc) + " (" + pc + ")");
                    return;
                }
                Register r = RegisterFile.getRegister(lower);
                if (r == null) r = ControlAndStatusRegisterFile.getRegister(lower);
                if (r != null) {
                    int v = (int) r.getValueNoNotify();
                    emitOutput(r.getName() + " = " + Binary.intToHexString(v) + " (" + v + ")");
                    return;
                }
                Register fr = FloatingPointRegisterFile.getRegister(lower);
                if (fr != null) {
                    long bits64 = fr.getValueNoNotify();
                    int bits32 = (int) bits64;
                    float f32 = Float.intBitsToFloat(bits32);
                    double f64 = Double.longBitsToDouble(bits64);
                    emitOutput(String.format("%s = 0x%016x (f32=%s, f64=%s)",
                            fr.getName(), bits64, Float.toString(f32), Double.toString(f64)));
                    return;
                }
                VectorRegister vr = VectorRegisterFile.getRegister(lower);
                if (vr != null) {
                    byte[] bytes = vr.getBytesNoNotify();
                    StringBuilder sb = new StringBuilder(vr.getName()).append(" = [");
                    for (int i = 0; i < bytes.length; i += 4) {
                        if (i > 0) sb.append(", ");
                        int w = ((bytes[i] & 0xFF))
                                | ((i + 1 < bytes.length ? (bytes[i + 1] & 0xFF) : 0) << 8)
                                | ((i + 2 < bytes.length ? (bytes[i + 2] & 0xFF) : 0) << 16)
                                | ((i + 3 < bytes.length ? (bytes[i + 3] & 0xFF) : 0) << 24);
                        sb.append(Binary.intToHexString(w));
                    }
                    sb.append(']');
                    emitOutput(sb.toString());
                    return;
                }
                throw new IllegalArgumentException("Unknown register: " + target);
            }
        });

        registerCommand("mem", new ScriptCommand() {
            @Override public String getUsage() { return "mem <addr|label> [count]"; }
            @Override public String getDescription() { return "Examine count 32-bit words in memory (default 1)."; }
            @Override public void execute(String args, ScriptContext ctx) throws Exception {
                dumpMemory(args, 4);
            }
        });

        registerCommand("mem8", new ScriptCommand() {
            @Override public String getUsage() { return "mem8 <addr|label> [count]"; }
            @Override public String getDescription() { return "Examine count bytes in memory (default 1)."; }
            @Override public void execute(String args, ScriptContext ctx) throws Exception {
                dumpMemory(args, 1);
            }
        });

        registerCommand("mem16", new ScriptCommand() {
            @Override public String getUsage() { return "mem16 <addr|label> [count]"; }
            @Override public String getDescription() { return "Examine count 16-bit halfwords in memory (default 1)."; }
            @Override public void execute(String args, ScriptContext ctx) throws Exception {
                dumpMemory(args, 2);
            }
        });

        registerCommand("print", new ScriptCommand() {
            @Override public String getUsage() { return "print[/x|/d|/u|/b|/f|/fx|/f64|/fx64] <expr|\"text\">"; }
            @Override public String getDescription() { return "Print a string, register, memory dereference, or expression (incl. IEEE-754 float/hex)."; }
            @Override public void execute(String args, ScriptContext ctx) throws Exception {
                String rest = args.trim();
                String fmt = "";
                if (rest.startsWith("/")) {
                    int sp = -1;
                    for (int i = 1; i < rest.length(); i++) {
                        if (Character.isWhitespace(rest.charAt(i))) {
                            sp = i;
                            break;
                        }
                    }
                    fmt = (sp < 0 ? rest.substring(1) : rest.substring(1, sp)).toLowerCase();
                    if (fmt.isEmpty()) {
                        throw new IllegalArgumentException("Invalid format specifier in print");
                    }
                    rest = (sp < 0) ? "" : rest.substring(sp + 1).trim();
                }
                if (rest.isEmpty()) {
                    throw new IllegalArgumentException("Usage: print[/x|/d|/u|/b|/f|/fx|/f64|/fx64] <expr|\"text\">");
                }
                if (rest.startsWith("\"") && rest.endsWith("\"") && rest.length() >= 2) {
                    emitOutput(rest.substring(1, rest.length() - 1));
                    return;
                }
                if ("f64".equals(fmt) || "fx64".equals(fmt)) {
                    long bits64 = evalFpBits64(rest);
                    if ("fx64".equals(fmt)) {
                        emitOutput(String.format("0x%016x", bits64));
                    } else {
                        emitOutput(Double.longBitsToDouble(bits64) + String.format(" (0x%016x)", bits64));
                    }
                    return;
                }
                BreakpointCondition.EvalResult res = evalResultWithActiveMemory(rest);
                int val = res.value;
                switch (fmt) {
                    case "d":
                        emitOutput(Integer.toString(val));
                        break;
                    case "u":
                        emitOutput(Integer.toUnsignedString(val));
                        break;
                    case "b":
                        emitOutput("0b" + Binary.intToBinaryString(val));
                        break;
                    case "f":
                    case "f32":
                        emitOutput(Float.intBitsToFloat(val) + " (" + Binary.intToHexString(val) + ")");
                        break;
                    case "fx":
                    case "fx32":
                        emitOutput(Binary.intToHexString(val));
                        break;
                    case "x":
                        emitOutput(Binary.intToHexString(val) + " (" + val + ")");
                        break;
                    default:
                        if (!fmt.isEmpty()) {
                            throw new IllegalArgumentException("Unknown print format '/" + fmt + "'");
                        }
                        if (res.unsigned) {
                            emitOutput(Integer.toUnsignedString(val) + "u (" + Binary.intToHexString(val) + ")");
                        } else {
                            emitOutput(Binary.intToHexString(val) + " (" + val + ")");
                        }
                        break;
                }
            }
        });

        registerCommand("source", new ScriptCommand() {
            @Override public String getUsage() { return "source <file>"; }
            @Override public String getDescription() { return "Load and execute commands from a script file."; }
            @Override public void execute(String args, ScriptContext ctx) throws Exception {
                if (args.isEmpty()) {
                    throw new IllegalArgumentException("Usage: source <file>");
                }
                File f = ctx.resolveFile(stripQuotes(args));
                if (!sourceFile(f, ctx.depth)) {
                    throw new IllegalStateException("Aborted sourcing " + f.getPath());
                }
            }
        });

        ScriptCommand btCmd = new ScriptCommand() {
            @Override public String getUsage() { return "bt"; }
            @Override public String getDescription() { return "Display the current call stack backtrace."; }
            @Override public void execute(String args, ScriptContext ctx) {
                CallStack cs = CallStack.getInstance();
                List<CallStack.Frame> frames = cs.getFramesTopDown();
                StringBuilder sb = new StringBuilder("Call stack (depth=" + frames.size() + "):");
                for (int k = 0; k < frames.size(); k++) {
                    CallStack.Frame f = frames.get(k);
                    sb.append('\n').append(String.format("  #%d: %s (entry=%s, ra=%s, sp=%s, size=%d B)",
                            k, f.getFunctionName(),
                            Binary.intToHexString(f.getEntryPC()),
                            f.getReturnPC() == 0 ? "-" : Binary.intToHexString(f.getReturnPC()),
                            Binary.intToHexString(f.getSpAtEntry()),
                            cs.getFrameSize(k)));
                }
                emitOutput(sb.toString());
            }
        };
        registerCommand("bt", btCmd);
        registerCommand("backtrace", btCmd);

        registerCommand("frame", new ScriptCommand() {
            @Override public String getUsage() { return "frame [k]"; }
            @Override public String getDescription() { return "Inspect call stack frame k (default 0 = innermost) and its stack words."; }
            @Override public void execute(String args, ScriptContext ctx) throws Exception {
                int k = args.isEmpty() ? 0 : Binary.stringToInt(args.trim());
                CallStack cs = CallStack.getInstance();
                CallStack.Frame f = cs.getFrame(k);
                int low = cs.getFrameSpLow(k);
                int high = f.getSpAtEntry();
                int size = cs.getFrameSize(k);
                StringBuilder sb = new StringBuilder();
                sb.append(String.format("Frame #%d: %s  entry=%s  callsite=%s  ra=%s  sp=%s..%s (%d B)  fp=%s",
                        k, f.getFunctionName(),
                        Binary.intToHexString(f.getEntryPC()),
                        f.getCallSitePC() == 0 ? "-" : Binary.intToHexString(f.getCallSitePC()),
                        f.getReturnPC() == 0 ? "-" : Binary.intToHexString(f.getReturnPC()),
                        Binary.intToHexString(low), Binary.intToHexString(high), size,
                        Binary.intToHexString(f.getFpAtEntry())));
                Memory mem = activeMemory();
                int words = Math.min(size / 4, 32);
                for (int i = 0; i < words; i++) {
                    int addr = (low & ~3) + i * 4;
                    int val = mem.getWordNoNotify(addr);
                    sb.append('\n').append(String.format("  %s (+0x%02x): %s (%d)",
                            Binary.intToHexString(addr), i * 4, Binary.intToHexString(val), val));
                }
                emitOutput(sb.toString());
            }
        });

        registerCommand("stack", new ScriptCommand() {
            @Override public String getUsage() { return "stack [count]"; }
            @Override public String getDescription() { return "Display call frames and count 32-bit stack words from sp (default up to 32)."; }
            @Override public void execute(String args, ScriptContext ctx) throws Exception {
                CallStack cs = CallStack.getInstance();
                List<CallStack.Frame> frames = cs.getFramesTopDown();
                int sp = (int) RegisterFile.getRegisters()[RegisterFile.STACK_POINTER_REGISTER].getValueNoNotify();
                int maxWords = args.isEmpty() ? 32 : Binary.stringToInt(args.trim());
                if (maxWords < 1) {
                    throw new IllegalArgumentException("Word count must be >= 1");
                }
                Map<Integer, String> marks = new HashMap<>();
                StringBuilder sb = new StringBuilder("Call frames:");
                for (int k = 0; k < frames.size(); k++) {
                    CallStack.Frame f = frames.get(k);
                    sb.append('\n').append(String.format("  #%d: %s (sp=%s, size=%d B)",
                            k, f.getFunctionName(), Binary.intToHexString(f.getSpAtEntry()), cs.getFrameSize(k)));
                    marks.merge(f.getSpAtEntry(), "#" + k + " base", (a, b) -> a + ", " + b);
                }
                sb.append("\nStack memory (sp=").append(Binary.intToHexString(sp)).append("):");
                Memory mem = activeMemory();
                int alignedSp = sp & ~3;
                for (int i = 0; i < maxWords; i++) {
                    int addr = alignedSp + i * 4;
                    try {
                        int val = mem.getWordNoNotify(addr);
                        String mark = marks.get(addr);
                        String note = (i == 0 ? "<- sp" : "");
                        if (mark != null) {
                            note = note.isEmpty() ? mark : note + "; " + mark;
                        }
                        sb.append('\n').append(String.format("  %s (+0x%02x): %s (%d)%s",
                                Binary.intToHexString(addr), i * 4, Binary.intToHexString(val), val,
                                note.isEmpty() ? "" : "  " + note));
                    } catch (AddressErrorException e) {
                        break;
                    }
                }
                emitOutput(sb.toString());
            }
        });

        registerCommand("set", new ScriptCommand() {
            @Override public String getUsage() { return "set <var> [=] <expr|\"text\">"; }
            @Override public String getDescription() { return "Assign a variable to an evaluated integer expression or string."; }
            @Override public void execute(String args, ScriptContext ctx) throws Exception {
                if (args.isEmpty()) {
                    throw new IllegalArgumentException("Usage: set <var> [=] <expr|\"text\">");
                }
                String rest = args.trim();
                int eq = rest.indexOf('=');
                String name;
                String rhs;
                if (eq > 0 && !rest.substring(0, eq).trim().contains(" ")) {
                    name = rest.substring(0, eq).trim();
                    rhs = rest.substring(eq + 1).trim();
                } else {
                    int sp = -1;
                    for (int i = 0; i < rest.length(); i++) {
                        if (Character.isWhitespace(rest.charAt(i))) {
                            sp = i;
                            break;
                        }
                    }
                    if (sp <= 0) {
                        throw new IllegalArgumentException("Usage: set <var> [=] <expr|\"text\">");
                    }
                    name = rest.substring(0, sp).trim();
                    rhs = rest.substring(sp + 1).trim();
                }
                if (!isValidVarName(name)) {
                    throw new IllegalArgumentException("Invalid variable name: '" + name + "'");
                }
                String expandedRhs = expandVariables(rhs);
                if (expandedRhs.startsWith("\"") && expandedRhs.endsWith("\"") && expandedRhs.length() >= 2) {
                    variables.put(name, stripQuotes(expandedRhs));
                } else {
                    BreakpointCondition.EvalResult res = evalResultWithActiveMemory(expandedRhs);
                    variables.put(name, res.unsigned
                            ? (Integer.toUnsignedString(res.value) + "u")
                            : Integer.toString(res.value));
                }
            }
        });

        registerCommand("unset", new ScriptCommand() {
            @Override public String getUsage() { return "unset <var>"; }
            @Override public String getDescription() { return "Remove a script variable."; }
            @Override public void execute(String args, ScriptContext ctx) {
                String name = args.trim();
                if (name.isEmpty()) {
                    throw new IllegalArgumentException("Usage: unset <var>");
                }
                variables.remove(name);
            }
        });

        registerCommand("caps", new ScriptCommand() {
            @Override public String getUsage() { return "caps"; }
            @Override public String getDescription() { return "Display simulator capabilities and active extensions."; }
            @Override public void execute(String args, ScriptContext ctx) {
                emitOutput(formatCapabilities());
            }
        });

        registerCommand("cap", new ScriptCommand() {
            @Override public String getUsage() { return "cap <name>"; }
            @Override public String getDescription() { return "Query a single simulator capability (e.g. fp, p, rv64, rvv, vlen, elen, smc, pseudo)."; }
            @Override public void execute(String args, ScriptContext ctx) {
                String name = args.trim();
                if (name.isEmpty()) {
                    throw new IllegalArgumentException("Usage: cap <name>");
                }
                int val = queryCapability(name);
                emitOutput(name.toLowerCase() + " = " + val);
            }
        });

        registerCommand("breakloop", new ScriptCommand() {
            @Override public String getUsage() { return "breakloop"; }
            @Override public String getDescription() { return "Exit the innermost while/foreach loop."; }
            @Override public void execute(String args, ScriptContext ctx) {
                throw new BreakLoopSignal();
            }
        });

        registerCommand("continue", new ScriptCommand() {
            @Override public String getUsage() { return "continue"; }
            @Override public String getDescription() { return "Skip to the next iteration of the innermost while/foreach loop."; }
            @Override public void execute(String args, ScriptContext ctx) {
                throw new ContinueLoopSignal();
            }
        });

        registerCommand("setreg", new ScriptCommand() {
            @Override public String getUsage() { return "setreg <reg> <expr|float|0xIEEE754>"; }
            @Override public String getDescription() { return "Write an integer, CSR, or IEEE-754 floating-point register."; }
            @Override public void execute(String args, ScriptContext ctx) throws Exception {
                String rest = args.trim();
                int sp = -1;
                for (int i = 0; i < rest.length(); i++) {
                    if (Character.isWhitespace(rest.charAt(i))) {
                        sp = i;
                        break;
                    }
                }
                if (sp <= 0) {
                    throw new IllegalArgumentException("Usage: setreg <reg> <expr|float|0xIEEE754>");
                }
                String regName = rest.substring(0, sp).trim();
                String valExpr = rest.substring(sp + 1).trim();
                String lower = (regName.startsWith("$") ? regName.substring(1) : regName).toLowerCase();
                Register fr = FloatingPointRegisterFile.getRegister(lower);
                if (fr != null) {
                    boolean is64BitInput = isExplicit64BitFpLiteral(valExpr);
                    if (is64BitInput) {
                        long bits64 = evalFpBits64(valExpr);
                        fr.setValue(bits64);
                        emitOutput(String.format("%s = 0x%016x (f64=%s)", fr.getName(), bits64, Double.longBitsToDouble(bits64)));
                    } else {
                        int bits32 = evalWithActiveMemory(valExpr);
                        long nanBoxed = 0xFFFFFFFF_00000000L | (bits32 & 0xFFFFFFFFL);
                        fr.setValue(nanBoxed);
                        emitOutput(String.format("%s = %s (f32=%s)", fr.getName(), Binary.intToHexString(bits32), Float.intBitsToFloat(bits32)));
                    }
                    return;
                }
                int val = evalWithActiveMemory(valExpr);
                Register r = RegisterFile.getRegister(lower);
                if (r == null) r = ControlAndStatusRegisterFile.getRegister(lower);
                if (r == null) {
                    throw new IllegalArgumentException("Unknown or read-only register: " + regName);
                }
                r.setValue(val);
                emitOutput(r.getName() + " = " + Binary.intToHexString(val) + " (" + val + ")");
            }
        });

        registerCommand("setmem", new ScriptCommand() {
            @Override public String getUsage() { return "setmem <addr|label> <expr|float|0xIEEE754>"; }
            @Override public String getDescription() { return "Write a 32-bit word (or IEEE-754 float bits) to memory."; }
            @Override public void execute(String args, ScriptContext ctx) throws Exception {
                String rest = args.trim();
                int sp = -1;
                for (int i = 0; i < rest.length(); i++) {
                    if (Character.isWhitespace(rest.charAt(i))) {
                        sp = i;
                        break;
                    }
                }
                if (sp <= 0) {
                    throw new IllegalArgumentException("Usage: setmem <addr|label> <expr|float|0xIEEE754>");
                }
                int addr = resolveAddress(rest.substring(0, sp).trim());
                int val = evalWithActiveMemory(rest.substring(sp + 1).trim());
                activeMemory().setWord(addr, val);
                emitOutput(Binary.intToHexString(addr) + " := " + Binary.intToHexString(val) + " (" + val + ")");
            }
        });

        registerCommand("setmem64", new ScriptCommand() {
            @Override public String getUsage() { return "setmem64 <addr|label> <double|0xIEEE754_64>"; }
            @Override public String getDescription() { return "Write a 64-bit IEEE-754 doubleword to memory (little-endian)."; }
            @Override public void execute(String args, ScriptContext ctx) throws Exception {
                String rest = args.trim();
                int sp = -1;
                for (int i = 0; i < rest.length(); i++) {
                    if (Character.isWhitespace(rest.charAt(i))) {
                        sp = i;
                        break;
                    }
                }
                if (sp <= 0) {
                    throw new IllegalArgumentException("Usage: setmem64 <addr|label> <double|0xIEEE754_64>");
                }
                int addr = resolveAddress(rest.substring(0, sp).trim());
                long bits64 = evalFpBits64(rest.substring(sp + 1).trim());
                Memory mem = activeMemory();
                mem.setWord(addr, (int) bits64);
                mem.setWord(addr + 4, (int) (bits64 >>> 32));
                emitOutput(String.format("%s := 0x%016x (f64=%s)",
                        Binary.intToHexString(addr), bits64, Double.longBitsToDouble(bits64)));
            }
        });
    }

    private Simulator.Reason runSimulation(int maxSteps) throws Exception {
        if (Globals.getGui() != null) {
            if (!rars.venus.FileStatus.isAssembled()) {
                throw new IllegalStateException("Program is not assembled.");
            }
            int[] bps = Globals.getGui().getMainPane().getExecutePane().getTextSegmentWindow().getSortedBreakPointsArray();
            Simulator.getInstance().setBreakpointConditions(
                    Globals.getGui().getMainPane().getExecutePane().getTextSegmentWindow().getBreakpointConditions());
            Simulator.Reason reason = Simulator.getInstance().simulate(
                    RegisterFile.getProgramCounter(), maxSteps, bps);
            runOnEdt(() -> Globals.getGui().refreshAfterScriptRun(reason));
            return reason;
        } else {
            if (!headlessAssembled || headlessProgram == null) {
                throw new IllegalStateException("No assembled program. Use 'load' and 'assemble' first.");
            }
            int[] bps = null;
            if (!headlessBreakpoints.isEmpty()) {
                bps = new int[headlessBreakpoints.size()];
                int idx = 0;
                for (int a : headlessBreakpoints) bps[idx++] = a;
            }
            Simulator.getInstance().setBreakpointConditions(headlessConditions);
            Options opt = new Options();
            opt.maxSteps = maxSteps;
            // Temporarily update maxSteps via Simulator directly with headlessProgram's memory
            Memory tmpMem = Memory.swapInstance(headlessProgram.getMemory());
            try {
                return Simulator.getInstance().simulate(RegisterFile.getProgramCounter(), maxSteps, bps);
            } finally {
                Memory.swapInstance(tmpMem);
            }
        }
    }

    private void dumpMemory(String args, int width) throws Exception {
        String[] parts = args.trim().split("\\s+");
        if (parts.length == 0 || parts[0].isEmpty()) {
            throw new IllegalArgumentException("Missing memory address or label.");
        }
        int baseAddr = resolveAddress(parts[0]);
        int count = (parts.length >= 2) ? Binary.stringToInt(parts[1]) : 1;
        if (count < 1) {
            throw new IllegalArgumentException("Count must be >= 1");
        }
        Memory mem = activeMemory();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < count; i++) {
            int addr = baseAddr + i * width;
            if (i > 0) sb.append('\n');
            if (width == 4) {
                int w = mem.getWordNoNotify(addr);
                sb.append(String.format("%s: %s (%d)", Binary.intToHexString(addr), Binary.intToHexString(w), w));
            } else if (width == 2) {
                int h = (mem.getWordNoNotify(addr & ~3) >>> ((addr & 2) * 8)) & 0xFFFF;
                sb.append(String.format("%s: 0x%04x (%d)", Binary.intToHexString(addr), h, (short) h));
            } else {
                int b = (mem.getWordNoNotify(addr & ~3) >>> ((addr & 3) * 8)) & 0xFF;
                sb.append(String.format("%s: 0x%02x (%d)", Binary.intToHexString(addr), b, (byte) b));
            }
        }
        emitOutput(sb.toString());
    }

    private BreakpointCondition.EvalResult evalResultWithActiveMemory(String expr) throws AddressErrorException {
        if (Globals.getGui() == null && headlessProgram != null) {
            Memory tmp = Memory.swapInstance(headlessProgram.getMemory());
            try {
                return BreakpointCondition.evalValueResult(expr);
            } finally {
                Memory.swapInstance(tmp);
            }
        }
        return BreakpointCondition.evalValueResult(expr);
    }

    private int evalWithActiveMemory(String expr) throws AddressErrorException {
        return evalResultWithActiveMemory(expr).value;
    }

    private static boolean isExplicit64BitFpLiteral(String expr) {
        String s = expr.trim();
        if (s.startsWith("0x") || s.startsWith("0X")) {
            return s.length() > 10; // > 8 hex digits -> 64-bit
        }
        return (s.endsWith("d") || s.endsWith("D"))
                && (s.indexOf('.') >= 0 || s.indexOf('e') >= 0 || s.indexOf('E') >= 0);
    }

    private long evalFpBits64(String expr) throws AddressErrorException {
        String s = expr.trim();
        String lower = (s.startsWith("$") ? s.substring(1) : s).toLowerCase();
        Register fr = FloatingPointRegisterFile.getRegister(lower);
        if (fr != null) {
            return fr.getValueNoNotify();
        }
        if (s.startsWith("0x") || s.startsWith("0X")) {
            return Binary.stringToLong(s);
        }
        if ((s.endsWith("d") || s.endsWith("D"))
                && (s.indexOf('.') >= 0 || s.indexOf('e') >= 0 || s.indexOf('E') >= 0)) {
            return Double.doubleToRawLongBits(Double.parseDouble(s.substring(0, s.length() - 1)));
        }
        if ((s.indexOf('.') >= 0 || s.indexOf('e') >= 0 || s.indexOf('E') >= 0)
                && !s.endsWith("f") && !s.endsWith("F")
                && (Character.isDigit(s.charAt(0)) || s.charAt(0) == '-' || s.charAt(0) == '.')) {
            return Double.doubleToRawLongBits(Double.parseDouble(s));
        }
        int bits32 = evalWithActiveMemory(s);
        return bits32 & 0xFFFFFFFFL;
    }

    private Memory activeMemory() {
        if (Globals.getGui() == null && headlessProgram != null) {
            return headlessProgram.getMemory();
        }
        return Globals.memory;
    }

    private Integer lookupSymbolAddress(String target) {
        int symAddr = Globals.symbolTable.getAddressLocalOrGlobal(target);
        if (symAddr != rars.assembler.SymbolTable.NOT_FOUND) {
            return symAddr;
        }
        if (Globals.program != null) {
            symAddr = Globals.program.getLocalSymbolTable().getAddressLocalOrGlobal(target);
            if (symAddr != rars.assembler.SymbolTable.NOT_FOUND) {
                return symAddr;
            }
        }
        if (headlessProgram != null && headlessProgram.getAssembledPrograms() != null) {
            for (rars.RISCVprogram p : headlessProgram.getAssembledPrograms()) {
                symAddr = p.getLocalSymbolTable().getAddressLocalOrGlobal(target);
                if (symAddr != rars.assembler.SymbolTable.NOT_FOUND) {
                    return symAddr;
                }
            }
        }
        return null;
    }

    private int resolveAddress(String target) {
        try {
            return Binary.stringToInt(target);
        } catch (NumberFormatException ignored) {
        }
        Integer symAddr = lookupSymbolAddress(target);
        if (symAddr != null) {
            return symAddr;
        }
        try {
            return evalWithActiveMemory(target);
        } catch (Exception e) {
            throw new IllegalArgumentException("Cannot resolve address or label: '" + target + "'");
        }
    }

    private static int indexOfKeyword(String s, String kw) {
        String lower = s.toLowerCase();
        String target = " " + kw + " ";
        int idx = lower.indexOf(target);
        return idx >= 0 ? idx + 1 : -1;
    }

    private static String stripQuotes(String s) {
        if (s.length() >= 2 && s.startsWith("\"") && s.endsWith("\"")) {
            return s.substring(1, s.length() - 1);
        }
        return s;
    }

    private static void runOnEdt(Runnable r) throws Exception {
        if (SwingUtilities.isEventDispatchThread()) {
            r.run();
        } else {
            SwingUtilities.invokeAndWait(r);
        }
    }

    private static boolean isValidVarName(String name) {
        if (name == null || name.isEmpty()) {
            return false;
        }
        char c0 = name.charAt(0);
        if (!Character.isLetter(c0) && c0 != '_') {
            return false;
        }
        for (int i = 1; i < name.length(); i++) {
            char c = name.charAt(i);
            if (!Character.isLetterOrDigit(c) && c != '_') {
                return false;
            }
        }
        return true;
    }

    private String expandArgsForCommand(String cmdName, String rawArgs) {
        if ("set".equals(cmdName) || "unset".equals(cmdName)) {
            return rawArgs;
        }
        return expandVariables(rawArgs);
    }

    private String expandVariables(String input) {
        if (input == null || input.indexOf('$') < 0 || variables.isEmpty()) {
            return input;
        }
        StringBuilder out = new StringBuilder(input.length());
        int i = 0;
        while (i < input.length()) {
            char c = input.charAt(i);
            if (c == '$' && i + 1 < input.length()) {
                if (input.charAt(i + 1) == '{') {
                    int close = input.indexOf('}', i + 2);
                    if (close > i + 2) {
                        String key = input.substring(i + 2, close);
                        if (variables.containsKey(key)) {
                            out.append(variables.get(key));
                            i = close + 1;
                            continue;
                        }
                    }
                } else {
                    int j = i + 1;
                    char c1 = input.charAt(j);
                    if (Character.isLetter(c1) || c1 == '_') {
                        j++;
                        while (j < input.length()) {
                            char cj = input.charAt(j);
                            if (Character.isLetterOrDigit(cj) || cj == '_') {
                                j++;
                            } else {
                                break;
                            }
                        }
                        String key = input.substring(i + 1, j);
                        if (variables.containsKey(key)) {
                            out.append(variables.get(key));
                            i = j;
                            continue;
                        }
                    }
                }
            }
            out.append(c);
            i++;
        }
        return out.toString();
    }

    private boolean evalConditionWithActiveMemory(String expr) {
        String expanded = expandVariables(expr);
        if (Globals.getGui() == null && headlessProgram != null) {
            Memory tmp = Memory.swapInstance(headlessProgram.getMemory());
            try {
                return BreakpointCondition.evalCondition(expanded);
            } finally {
                Memory.swapInstance(tmp);
            }
        }
        return BreakpointCondition.evalCondition(expanded);
    }

    private boolean executeIfBlock(BlockFrame frame, ScriptContext ctx) {
        try {
            for (IfBranch br : frame.branches) {
                if (br.condition == null || evalConditionWithActiveMemory(br.condition)) {
                    return executeBlockBody(br.lines, ctx);
                }
            }
            return true;
        } catch (BreakLoopSignal | ContinueLoopSignal sig) {
            throw sig;
        } catch (Exception e) {
            emitOutput("ERROR: " + (e.getMessage() != null ? e.getMessage() : e.toString()));
            return false;
        }
    }

    private boolean executeWhileBlock(BlockFrame frame, ScriptContext ctx) {
        int iter = 0;
        try {
            while (evalConditionWithActiveMemory(frame.header)) {
                if (++iter > MAX_LOOP_ITERATIONS) {
                    emitOutput("ERROR: 'while' loop exceeded maximum iterations (" + MAX_LOOP_ITERATIONS + ").");
                    return false;
                }
                try {
                    if (!executeBlockBody(frame.lines, ctx)) {
                        return false;
                    }
                } catch (ContinueLoopSignal ignored) {
                    // proceed to next iteration
                } catch (BreakLoopSignal ignored) {
                    break;
                }
            }
            return true;
        } catch (Exception e) {
            emitOutput("ERROR: " + (e.getMessage() != null ? e.getMessage() : e.toString()));
            return false;
        }
    }

    private boolean executeForeachBlock(BlockFrame frame, ScriptContext ctx) {
        String header = frame.header.trim();
        int inIdx = indexOfKeyword(header, "in");
        if (inIdx < 0) {
            emitOutput("ERROR: Usage: foreach <var> in <regs|fregs|vregs|csrs|allregs|start..end|items...>");
            return false;
        }
        String varName = header.substring(0, inIdx).trim();
        String itemsSpec = expandVariables(header.substring(inIdx + 2).trim());
        if (!isValidVarName(varName)) {
            emitOutput("ERROR: Invalid loop variable name: '" + varName + "'");
            return false;
        }
        List<String> items;
        try {
            items = resolveForeachItems(itemsSpec);
        } catch (Exception e) {
            emitOutput("ERROR: " + (e.getMessage() != null ? e.getMessage() : e.toString()));
            return false;
        }
        boolean hadPrev = variables.containsKey(varName);
        String prevVal = variables.get(varName);
        try {
            for (String item : items) {
                variables.put(varName, item);
                try {
                    if (!executeBlockBody(frame.lines, ctx)) {
                        return false;
                    }
                } catch (ContinueLoopSignal ignored) {
                    // next item
                } catch (BreakLoopSignal ignored) {
                    break;
                }
            }
            return true;
        } finally {
            if (hadPrev) {
                variables.put(varName, prevVal);
            } else {
                variables.remove(varName);
            }
        }
    }

    private boolean executeBlockBody(List<String> lines, ScriptContext ctx) {
        Deque<BlockFrame> localBlocks = new ArrayDeque<>();
        for (String line : lines) {
            if (!executeLine(line, ctx, localBlocks, false)) {
                return false;
            }
        }
        if (!localBlocks.isEmpty()) {
            emitOutput("ERROR: Unclosed '" + localBlocks.peek().kind.name().toLowerCase() + "' block.");
            return false;
        }
        return true;
    }

    private List<String> resolveForeachItems(String spec) {
        List<String> items = new ArrayList<>();
        if (spec.isEmpty()) {
            return items;
        }
        String lower = spec.toLowerCase();
        if ("regs".equals(lower) || "xregs".equals(lower)) {
            for (Register r : RegisterFile.getRegisters()) items.add(r.getName());
            return items;
        }
        if ("fregs".equals(lower)) {
            for (Register r : FloatingPointRegisterFile.getRegisters()) items.add(r.getName());
            return items;
        }
        if ("vregs".equals(lower)) {
            for (VectorRegister r : VectorRegisterFile.getRegisters()) items.add(r.getName());
            return items;
        }
        if ("csrs".equals(lower)) {
            for (Register r : ControlAndStatusRegisterFile.getRegisters()) items.add(r.getName());
            return items;
        }
        if ("frames".equals(lower)) {
            int depth = CallStack.getInstance().getDepth();
            for (int k = 0; k < depth; k++) items.add(Integer.toString(k));
            return items;
        }
        if ("allregs".equals(lower)) {
            for (Register r : RegisterFile.getRegisters()) items.add(r.getName());
            for (Register r : FloatingPointRegisterFile.getRegisters()) items.add(r.getName());
            for (VectorRegister r : VectorRegisterFile.getRegisters()) items.add(r.getName());
            for (Register r : ControlAndStatusRegisterFile.getRegisters()) items.add(r.getName());
            return items;
        }
        int dots = spec.indexOf("..");
        if (dots > 0 && !spec.contains(" ")) {
            int start = Binary.stringToInt(spec.substring(0, dots).trim());
            int end = Binary.stringToInt(spec.substring(dots + 2).trim());
            int step = (start <= end) ? 1 : -1;
            int count = Math.abs(end - start) + 1;
            if (count > MAX_LOOP_ITERATIONS) {
                throw new IllegalArgumentException("Range too large: " + spec);
            }
            for (int v = start; ; v += step) {
                items.add(Integer.toString(v));
                if (v == end) break;
            }
            return items;
        }
        for (String tok : spec.split("\\s+")) {
            if (!tok.isEmpty()) {
                items.add(tok);
            }
        }
        return items;
    }

    public int queryCapability(String name) {
        if (name == null) {
            throw new IllegalArgumentException("Empty capability name");
        }
        String key = name.trim().toLowerCase();
        switch (key) {
            case "rv64":
                return InstructionSet.rv64 ? 1 : 0;
            case "fp":
            case "float":
            case "double":
            case "f":
            case "d":
                return 1;
            case "p":
            case "simd":
            case "packed_simd":
                return Globals.getSettings().getBooleanSetting(Settings.Bool.P_EXTENSION_ENABLED) ? 1 : 0;
            case "rvv":
            case "v":
            case "vector":
                return 1;
            case "vlen":
                return VectorRegisterFile.getVlen();
            case "elen":
                return VectorRegisterFile.ELEN;
            case "pseudo":
            case "extended_assembler":
                return Globals.getSettings().getBooleanSetting(Settings.Bool.EXTENDED_ASSEMBLER_ENABLED) ? 1 : 0;
            case "smc":
            case "self_modifying_code":
                return Globals.getSettings().getBooleanSetting(Settings.Bool.SELF_MODIFYING_CODE_ENABLED) ? 1 : 0;
            case "start_at_main":
                return Globals.getSettings().getBooleanSetting(Settings.Bool.START_AT_MAIN) ? 1 : 0;
            case "gui":
                return Globals.getGui() != null ? 1 : 0;
            case "assembled":
                return (Globals.getGui() != null ? rars.venus.FileStatus.isAssembled() : headlessAssembled) ? 1 : 0;
            default:
                throw new IllegalArgumentException("Unknown capability: '" + name + "'");
        }
    }

    private String formatCapabilities() {
        return "Simulator capabilities:\n"
                + "  rv64                 = " + (queryCapability("rv64") != 0) + "\n"
                + "  fp (F/D)             = " + (queryCapability("fp") != 0) + "\n"
                + "  p (packed_simd)      = " + (queryCapability("p") != 0) + "\n"
                + "  rvv (Zve32f)         = " + (queryCapability("rvv") != 0)
                + " (VLEN=" + VectorRegisterFile.getVlen() + ", ELEN=" + VectorRegisterFile.ELEN + ")\n"
                + "  pseudo               = " + (queryCapability("pseudo") != 0) + "\n"
                + "  smc                  = " + (queryCapability("smc") != 0) + "\n"
                + "  start_at_main        = " + (queryCapability("start_at_main") != 0) + "\n"
                + "  gui                  = " + (queryCapability("gui") != 0) + "\n"
                + "  assembled            = " + (queryCapability("assembled") != 0);
    }

    private Map<Integer, BreakpointCondition> getActiveBreakpointsMap() {
        Map<Integer, BreakpointCondition> result = new TreeMap<>();
        if (Globals.getGui() != null) {
            rars.venus.TextSegmentWindow tsw = Globals.getGui().getMainPane().getExecutePane().getTextSegmentWindow();
            int[] bps = tsw.getSortedBreakPointsArray();
            Map<Integer, BreakpointCondition> conds = tsw.getBreakpointConditions();
            if (bps != null) {
                for (int addr : bps) {
                    result.put(addr, conds.get(addr));
                }
            }
        } else {
            for (int addr : headlessBreakpoints) {
                result.put(addr, headlessConditions.get(addr));
            }
        }
        return result;
    }

    private String formatBreakpointLine(int addr, BreakpointCondition cond) {
        StringBuilder sb = new StringBuilder(Binary.intToHexString(addr));
        if (cond == null) {
            sb.append(" [unconditional, hits=0/1, total=0]");
        } else {
            sb.append(" [");
            sb.append(cond.getExpression().isEmpty() ? "unconditional" : "if " + cond.getExpression());
            sb.append(", hits=").append(cond.getCurrentHits()).append('/').append(cond.getHitCount());
            sb.append(", total=").append(cond.getTotalHits()).append(']');
        }
        return sb.toString();
    }

    private int queryBreakpointHits(String target) {
        int addr = resolveAddress(target);
        Map<Integer, BreakpointCondition> active = getActiveBreakpointsMap();
        if (!active.containsKey(addr)) {
            throw new IllegalArgumentException("No breakpoint at " + Binary.intToHexString(addr));
        }
        BreakpointCondition cond = active.get(addr);
        return cond != null ? cond.getCurrentHits() : 0;
    }
}
