package rars.util;

import rars.Globals;
import rars.ProgramStatement;
import rars.RISCVprogram;
import rars.assembler.Symbol;
import rars.riscv.hardware.AddressErrorException;
import rars.riscv.hardware.Memory;

import java.io.File;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.Comparator;

/**
 * Generates a formatted assembly listing (assembled code, symbol tables, and initialized data segment).
 */
public final class AssemblyListing {
    private AssemblyListing() {
    }

    public static void write(PrintStream out, ArrayList<RISCVprogram> programs, int startPC, Memory memory) {
        out.println("=== RARS-VECT Assembly Listing ===");
        out.println("Entry Point: " + Binary.intToHexString(startPC));
        if (programs != null && !programs.isEmpty()) {
            StringBuilder files = new StringBuilder();
            for (int i = 0; i < programs.size(); i++) {
                if (i > 0) {
                    files.append(", ");
                }
                files.append(programs.get(i).getFilename());
            }
            out.println("Files: " + files);
        }
        out.println();

        // 1. Assembled code (.text)
        out.println("--- Assembled Code (.text) ---");
        ArrayList<ProgramStatement> statements = new ArrayList<>();
        if (programs != null) {
            for (RISCVprogram prog : programs) {
                ArrayList<ProgramStatement> machineList = prog.getMachineList();
                if (machineList != null) {
                    statements.addAll(machineList);
                }
            }
        }
        statements.sort(Comparator.comparingInt(ProgramStatement::getAddress));
        if (statements.isEmpty()) {
            out.println("(none)");
        } else {
            out.println(String.format("%-10s  %-10s  %-28s  %s", "Address", "Code", "Basic", "Source"));
            for (ProgramStatement stmt : statements) {
                String addr = Binary.intToHexString(stmt.getAddress());
                String code = Binary.intToHexString(stmt.getBinaryStatement());
                String basic = stmt.getPrintableBasicAssemblyStatement();
                if (basic == null) {
                    basic = "";
                }
                String srcFile = stmt.getSourceFile() != null ? new File(stmt.getSourceFile()).getName() : "";
                String srcLine = stmt.getSource() != null ? stmt.getSource().trim() : "";
                out.println(String.format("%-10s  %-10s  %-28s  %s:%d: %s",
                        addr, code, basic, srcFile, stmt.getSourceLine(), srcLine));
            }
            int firstAddr = statements.get(0).getAddress();
            int lastAddr = statements.get(statements.size() - 1).getAddress();
            out.println(String.format("Total: %d instruction(s), %d byte(s) (%s - %s)",
                    statements.size(), statements.size() * 4,
                    Binary.intToHexString(firstAddr), Binary.intToHexString(lastAddr)));
        }
        out.println();

        // 2. Symbol tables
        out.println("--- Global Symbols ---");
        ArrayList<Symbol> globals = Globals.symbolTable.getAllSymbols();
        globals.sort(Comparator.comparingInt(Symbol::getAddress).thenComparing(Symbol::getName));
        if (globals.isEmpty()) {
            out.println("(none)");
        } else {
            out.println(String.format("%-10s  %-6s  %s", "Address", "Seg", "Symbol"));
            for (Symbol sym : globals) {
                out.println(String.format("%-10s  %-6s  %s",
                        Binary.intToHexString(sym.getAddress()),
                        sym.getType() ? "DATA" : "TEXT",
                        sym.getName()));
            }
        }
        if (programs != null) {
            boolean printedLocalHeader = false;
            for (RISCVprogram prog : programs) {
                ArrayList<Symbol> locals = prog.getLocalSymbolTable().getAllSymbols();
                if (!locals.isEmpty()) {
                    if (!printedLocalHeader) {
                        out.println();
                        out.println("--- Local Symbols ---");
                        out.println(String.format("%-10s  %-6s  %-24s  %s", "Address", "Seg", "Symbol", "File"));
                        printedLocalHeader = true;
                    }
                    locals.sort(Comparator.comparingInt(Symbol::getAddress).thenComparing(Symbol::getName));
                    String fileName = prog.getFilename() != null ? new File(prog.getFilename()).getName() : "";
                    for (Symbol sym : locals) {
                        out.println(String.format("%-10s  %-6s  %-24s  %s",
                                Binary.intToHexString(sym.getAddress()),
                                sym.getType() ? "DATA" : "TEXT",
                                sym.getName(),
                                fileName));
                    }
                }
            }
        }
        out.println();

        // 3. Data segment
        out.println("--- Data Segment (.data) ---");
        Integer[] dataBounds = MemoryDump.getSegmentBounds(".data");
        if (dataBounds != null && memory != null) {
            try {
                int firstNull = memory.getAddressOfFirstNull(dataBounds[0], dataBounds[1]);
                int highAddr = firstNull - Memory.WORD_LENGTH_BYTES;
                while (Integer.compareUnsigned(highAddr, dataBounds[0]) >= 0
                        && memory.getWordNoNotify(highAddr) == 0) {
                    highAddr -= Memory.WORD_LENGTH_BYTES;
                }
                if (Integer.compareUnsigned(highAddr, dataBounds[0]) < 0) {
                    out.println("(empty / all zero)");
                } else {
                    out.println(String.format("%-10s  %-10s  %-12s  %s", "Address", "Hex", "Signed", "ASCII"));
                    for (int addr = dataBounds[0]; Integer.compareUnsigned(addr, highAddr) <= 0; addr += Memory.WORD_LENGTH_BYTES) {
                        int word = memory.getWordNoNotify(addr);
                        out.println(String.format("%-10s  %-10s  %-12d  %s",
                                Binary.intToHexString(addr),
                                Binary.intToHexString(word),
                                word,
                                Binary.intToAscii(word)));
                    }
                }
            } catch (AddressErrorException e) {
                out.println("(unavailable: " + e.getMessage() + ")");
            }
        } else {
            out.println("(unavailable)");
        }
    }
}
