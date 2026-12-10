package rars.simulator;

import rars.Globals;
import rars.ProgramStatement;
import rars.riscv.hardware.AccessNotice;
import rars.riscv.hardware.Memory;
import rars.util.Binary;
import rars.util.Observable;

import java.io.File;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Bounded ring-buffer logger for executed RISC-V instructions.
 */
public class InstructionTrace extends Observable {
    private static final InstructionTrace INSTANCE = new InstructionTrace();

    private final Deque<String> entries = new ArrayDeque<>();
    private final List<String> srcHeaders = new ArrayList<>();
    private final Set<Integer> emittedSrcPcs = new HashSet<>();
    private long totalCount = 0;
    private long droppedCount = 0;
    private volatile boolean active = false;

    private InstructionTrace() {
    }

    public static InstructionTrace getInstance() {
        return INSTANCE;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public boolean isActive() {
        return active;
    }

    public synchronized void record(int pc, ProgramStatement statement) {
        String hexPc = Binary.intToHexString(pc);
        String hexCode = Binary.intToHexString(statement.getBinaryStatement());
        String asm = statement.getBasicAssemblyStatement();
        appendEntry(String.format("%6d  %s  %s  %s", totalCount + 1, hexPc, hexCode, asm != null ? asm : ""));
    }

    public synchronized void recordFetch(int pc, ProgramStatement statement) {
        if (emittedSrcPcs.add(pc)) {
            String file = statement.getSourceFile() != null ? new File(statement.getSourceFile()).getName() : "";
            int line = statement.getSourceLine();
            String src = statement.getSource() != null ? statement.getSource().trim() : "";
            srcHeaders.add(String.format("# SRC %s %s:%d  %s",
                    Binary.intToHexString(pc), file, line, src));
        }
        String hexPc = Binary.intToHexString(pc);
        String hexCode = Binary.intToHexString(statement.getBinaryStatement());
        String asm = statement.getBasicAssemblyStatement();
        appendEntry(String.format("%6d  FETCH  addr=%s  len=4  val=%s  %s",
                totalCount + 1, hexPc, hexCode, asm != null ? asm : ""));
    }

    public synchronized void recordMemoryAccess(int accessType, int address, int length, int value) {
        if (!active || Memory.inTextSegment(address)) {
            return;
        }
        String op = (accessType == AccessNotice.READ) ? "READ " : "WRITE";
        appendEntry(String.format("%6d  %s  addr=%s  len=%d  val=%s",
                totalCount + 1, op, Binary.intToHexString(address), length, Binary.intToHexString(value)));
    }

    private void appendEntry(String entry) {
        int maxLines = Math.max(1, Globals.getSettings().getTraceMaxLines());
        totalCount++;
        while (entries.size() >= maxLines) {
            entries.removeFirst();
            droppedCount++;
        }
        entries.addLast(entry);
    }

    public synchronized void clear() {
        entries.clear();
        srcHeaders.clear();
        emittedSrcPcs.clear();
        totalCount = 0;
        droppedCount = 0;
        setChanged();
        notifyObservers();
    }

    public synchronized void notifyUpdated() {
        setChanged();
        notifyObservers();
    }

    public synchronized String getTraceText() {
        if (entries.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (String hdr : srcHeaders) {
            sb.append(hdr).append('\n');
        }
        if (droppedCount > 0) {
            sb.append("[... ").append(droppedCount).append(" earlier trace entries truncated ...]\n");
        }
        for (String line : entries) {
            sb.append(line).append('\n');
        }
        return sb.toString();
    }

    public synchronized int getEntryCount() {
        return entries.size();
    }

    public synchronized long getTotalCount() {
        return totalCount;
    }

    public synchronized long getDroppedCount() {
        return droppedCount;
    }
}
