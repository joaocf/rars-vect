package rars.simulator;

import rars.AssemblyException;
import rars.Globals;
import rars.Settings;
import rars.SimulationException;
import rars.api.Options;
import rars.api.Program;
import rars.riscv.hardware.AddressErrorException;
import rars.riscv.hardware.ControlAndStatusRegisterFile;
import rars.riscv.hardware.FloatingPointRegisterFile;
import rars.riscv.hardware.Memory;
import rars.riscv.hardware.Register;
import rars.riscv.hardware.RegisterFile;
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
    private Program headlessProgram;
    private String loadedFilePath;
    private boolean headlessAssembled = false;

    private ScriptEngine() {
        registerBuiltins();
    }

    public static ScriptEngine getInstance() {
        return INSTANCE;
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
        return executeLine(rawLine, new ScriptContext(new File(System.getProperty("user.dir")), 0));
    }

    private boolean executeLine(String rawLine, ScriptContext ctx) {
        if (rawLine == null) {
            return true;
        }
        String trimmed = rawLine.trim();
        if (trimmed.isEmpty() || trimmed.startsWith("#")) {
            return true;
        }
        recordCommand(trimmed);

        int space = -1;
        for (int i = 0; i < trimmed.length(); i++) {
            if (Character.isWhitespace(trimmed.charAt(i))) {
                space = i;
                break;
            }
        }
        String cmdName = (space < 0 ? trimmed : trimmed.substring(0, space)).toLowerCase();
        String args = (space < 0 ? "" : trimmed.substring(space + 1).trim());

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
        try (BufferedReader br = new BufferedReader(new FileReader(file, StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                if (!executeLine(line, childCtx)) {
                    return false;
                }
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
                if (r == null) r = FloatingPointRegisterFile.getRegister(lower);
                if (r == null) {
                    throw new IllegalArgumentException("Unknown register: " + target);
                }
                int v = (int) r.getValueNoNotify();
                emitOutput(r.getName() + " = " + Binary.intToHexString(v) + " (" + v + ")");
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
            @Override public String getUsage() { return "print[/x|/d|/u|/b] <expr|\"text\">"; }
            @Override public String getDescription() { return "Print a string literal, register, memory dereference, or expression."; }
            @Override public void execute(String args, ScriptContext ctx) throws Exception {
                String rest = args.trim();
                char fmt = 'x';
                if (rest.startsWith("/")) {
                    if (rest.length() < 2) {
                        throw new IllegalArgumentException("Invalid format specifier in print");
                    }
                    fmt = Character.toLowerCase(rest.charAt(1));
                    int sp = rest.indexOf(' ');
                    rest = (sp < 0) ? "" : rest.substring(sp + 1).trim();
                }
                if (rest.isEmpty()) {
                    throw new IllegalArgumentException("Usage: print[/x|/d|/u|/b] <expr|\"text\">");
                }
                if (rest.startsWith("\"") && rest.endsWith("\"") && rest.length() >= 2) {
                    emitOutput(rest.substring(1, rest.length() - 1));
                    return;
                }
                int val = evalWithActiveMemory(rest);
                switch (fmt) {
                    case 'd':
                        emitOutput(Integer.toString(val));
                        break;
                    case 'u':
                        emitOutput(Integer.toUnsignedString(val));
                        break;
                    case 'b':
                        emitOutput("0b" + Binary.intToBinaryString(val));
                        break;
                    case 'x':
                    default:
                        emitOutput(Binary.intToHexString(val) + " (" + val + ")");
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

    private int evalWithActiveMemory(String expr) throws AddressErrorException {
        if (Globals.getGui() == null && headlessProgram != null) {
            Memory tmp = Memory.swapInstance(headlessProgram.getMemory());
            try {
                return BreakpointCondition.evalValue(expr);
            } finally {
                Memory.swapInstance(tmp);
            }
        }
        return BreakpointCondition.evalValue(expr);
    }

    private Memory activeMemory() {
        if (Globals.getGui() == null && headlessProgram != null) {
            return headlessProgram.getMemory();
        }
        return Globals.memory;
    }

    private int resolveAddress(String target) {
        try {
            return Binary.stringToInt(target);
        } catch (NumberFormatException ignored) {
        }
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
}
