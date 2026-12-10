package rars.simulator;

import rars.Globals;
import rars.RISCVprogram;
import rars.assembler.SymbolTable;
import rars.riscv.BasicInstruction;
import rars.riscv.hardware.MemoryConfigurations;
import rars.riscv.hardware.RegisterFile;
import rars.util.Binary;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Tracks the runtime RISC-V call stack (frames created by jal/jalr link calls
 * and popped on jalr returns) for both the GUI Stack view and the scripting engine.
 */
public final class CallStack {
    private static final CallStack INSTANCE = new CallStack();

    public static final class Frame {
        private final String functionName;
        private final int entryPC;
        private final int callSitePC;
        private final int returnPC;
        private final int spAtEntry;
        private final int fpAtEntry;

        Frame(String functionName, int entryPC, int callSitePC, int returnPC, int spAtEntry, int fpAtEntry) {
            this.functionName = functionName;
            this.entryPC = entryPC;
            this.callSitePC = callSitePC;
            this.returnPC = returnPC;
            this.spAtEntry = spAtEntry;
            this.fpAtEntry = fpAtEntry;
        }

        public String getFunctionName() {
            return functionName;
        }

        public int getEntryPC() {
            return entryPC;
        }

        public int getCallSitePC() {
            return callSitePC;
        }

        public int getReturnPC() {
            return returnPC;
        }

        public int getSpAtEntry() {
            return spAtEntry;
        }

        public int getFpAtEntry() {
            return fpAtEntry;
        }
    }

    // Stored bottom-up: index 0 is root frame, last element is innermost/current frame.
    private final List<Frame> frames = new ArrayList<>();
    private int initialSP = MemoryConfigurations.getDefaultStackPointer();

    private CallStack() {
    }

    public static CallStack getInstance() {
        return INSTANCE;
    }

    public synchronized void reset(int initialPC, int sp) {
        frames.clear();
        this.initialSP = sp;
        int fp = (int) RegisterFile.getRegisters()[8].getValueNoNotify();
        frames.add(new Frame(resolveSymbol(initialPC), initialPC, 0, 0, sp, fp));
    }

    public synchronized void ensureInitialized() {
        if (frames.isEmpty()) {
            int pc = RegisterFile.getProgramCounter();
            int sp = (int) RegisterFile.getRegisters()[RegisterFile.STACK_POINTER_REGISTER].getValueNoNotify();
            reset(pc, sp);
        }
    }

    public synchronized void onInstructionExecuted(int pc, rars.ProgramStatement stmt, BasicInstruction instr) {
        if (instr == null || stmt == null) {
            return;
        }
        String name = instr.getName();
        if (!"jal".equals(name) && !"jalr".equals(name)) {
            return;
        }
        ensureInitialized();
        int[] ops = stmt.getOperands();
        if (ops == null || ops.length < 2) {
            return;
        }
        int rd = ops[0];
        int targetPC = RegisterFile.getProgramCounter();
        int sp = (int) RegisterFile.getRegisters()[RegisterFile.STACK_POINTER_REGISTER].getValueNoNotify();
        int fp = (int) RegisterFile.getRegisters()[8].getValueNoNotify();

        if (rd == 1 || rd == 5) {
            // Link call (jal ra/t0, ... or jalr ra/t0, ...)
            frames.add(new Frame(resolveSymbol(targetPC), targetPC, pc, pc + 4, sp, fp));
        } else if ("jalr".equals(name) && rd == 0 && (ops[1] == 1 || ops[1] == 5)) {
            // Return (jalr zero, ra/t0, imm)
            if (frames.size() > 1) {
                int matchIdx = -1;
                for (int i = frames.size() - 1; i >= 1; i--) {
                    if (frames.get(i).returnPC == targetPC) {
                        matchIdx = i;
                        break;
                    }
                }
                if (matchIdx >= 1) {
                    while (frames.size() > matchIdx) {
                        frames.remove(frames.size() - 1);
                    }
                } else {
                    frames.remove(frames.size() - 1);
                }
            }
        }
    }

    public synchronized int getInitialSP() {
        return initialSP;
    }

    public synchronized int getDepth() {
        ensureInitialized();
        return frames.size();
    }

    /**
     * Returns frames ordered top-down (index 0 = innermost/current frame, last = root).
     */
    public synchronized List<Frame> getFramesTopDown() {
        ensureInitialized();
        List<Frame> out = new ArrayList<>(frames.size());
        for (int i = frames.size() - 1; i >= 0; i--) {
            out.add(frames.get(i));
        }
        return Collections.unmodifiableList(out);
    }

    /**
     * Returns frame at top-down index k (0 = innermost/current frame).
     */
    public synchronized Frame getFrame(int k) {
        ensureInitialized();
        if (k < 0 || k >= frames.size()) {
            throw new IllegalArgumentException("Stack frame index out of range: " + k + " (depth=" + frames.size() + ")");
        }
        return frames.get(frames.size() - 1 - k);
    }

    /**
     * Returns the lower SP bound of frame k (current SP for k=0, or child frame's spAtEntry for k>0).
     */
    public synchronized int getFrameSpLow(int k) {
        ensureInitialized();
        if (k < 0 || k >= frames.size()) {
            throw new IllegalArgumentException("Stack frame index out of range: " + k);
        }
        if (k == 0) {
            return (int) RegisterFile.getRegisters()[RegisterFile.STACK_POINTER_REGISTER].getValueNoNotify();
        }
        // Child frame is at top-down index k - 1 -> bottom-up index (frames.size() - k)
        return frames.get(frames.size() - k).getSpAtEntry();
    }

    public synchronized int getFrameSize(int k) {
        Frame f = getFrame(k);
        int low = getFrameSpLow(k);
        int diff = f.getSpAtEntry() - low;
        return Math.max(0, diff);
    }

    private static String resolveSymbol(int addr) {
        if (Globals.symbolTable != null) {
            rars.assembler.Symbol sym = Globals.symbolTable.getSymbolGivenAddress(Integer.toString(addr));
            if (sym != null && !sym.getName().isEmpty()) {
                return sym.getName();
            }
        }
        if (Globals.program != null && Globals.program.getLocalSymbolTable() != null) {
            rars.assembler.Symbol sym = Globals.program.getLocalSymbolTable().getSymbolGivenAddress(Integer.toString(addr));
            if (sym != null && !sym.getName().isEmpty()) {
                return sym.getName();
            }
        }
        rars.api.Program hp = ScriptEngine.getInstance().getHeadlessProgram();
        if (hp != null && hp.getAssembledPrograms() != null) {
            for (RISCVprogram p : hp.getAssembledPrograms()) {
                SymbolTable st = p.getLocalSymbolTable();
                if (st != null) {
                    rars.assembler.Symbol sym = st.getSymbolGivenAddress(Integer.toString(addr));
                    if (sym != null && !sym.getName().isEmpty()) {
                        return sym.getName();
                    }
                }
            }
        }
        return Binary.intToHexString(addr);
    }
}
