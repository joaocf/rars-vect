import rars.Globals;
import rars.Settings;
import rars.riscv.InstructionSet;
import rars.simulator.ScriptEngine;

import java.io.File;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Comprehensive standalone test suite for the RARS-VECT embedded scripting language.
 *
 * NOTE: This suite is intentionally separate from Test.java and should only be run
 * when the grammar or semantics of the scripting language change:
 *   ./test/run-scripting-tests.sh
 */
public class ScriptingTest {
    private static int passed = 0;

    private static void assertTrue(boolean cond, String msg) {
        if (!cond) {
            throw new AssertionError("ASSERTION FAILED: " + msg);
        }
        passed++;
    }

    private static void assertContains(String haystack, String needle, String msg) {
        if (!haystack.contains(needle)) {
            throw new AssertionError("ASSERTION FAILED (" + msg + "): expected to contain '" + needle + "' in:\n" + haystack);
        }
        passed++;
    }

    private static String runLines(ScriptEngine engine, List<String> outputs, String... lines) {
        outputs.clear();
        for (String line : lines) {
            if (!engine.executeLine(line)) {
                throw new AssertionError("Command failed: " + line + "\nOutputs:\n" + String.join("\n", outputs));
            }
        }
        return String.join("\n", outputs);
    }

    public static void main(String[] args) throws Exception {
        Globals.initialize();
        Globals.getSettings().setBooleanSettingNonPersistent(Settings.Bool.RV64_ENABLED, false);
        InstructionSet.rv64 = false;
        Globals.instructionSet.populate();

        ScriptEngine engine = ScriptEngine.getInstance();
        List<String> outputs = new ArrayList<>();
        ScriptEngine.ScriptListener listener = new ScriptEngine.ScriptListener() {
            @Override public void onOutput(String line) { outputs.add(line); }
            @Override public void onLogUpdated() {}
        };
        engine.addListener(listener);

        try {
            // Create a comprehensive test assembly program with data, loops, and nested calls
            File asmFile = File.createTempFile("rars_script_suite_", ".s");
            asmFile.deleteOnExit();
            try (PrintWriter pw = new PrintWriter(asmFile, StandardCharsets.UTF_8)) {
                pw.println(".data");
                pw.println("bytes_val: .byte -5, 0xFE, 0x34, 0x12");
                pw.println("words_val: .word 0x12345678, -42, 0x80000001");
                pw.println(".text");
                pw.println(".globl main");
                pw.println("main:");
                pw.println("    li t0, 10");
                pw.println("    li t1, -1");
                pw.println("    la t2, bytes_val");
                pw.println("    la t3, words_val");
                pw.println("    li a0, 100");
                pw.println("    jal ra, outer");
                pw.println("after_outer:");
                pw.println("    li a7, 93");
                pw.println("    li a0, 0");
                pw.println("    ecall");
                pw.println("outer:");
                pw.println("    addi sp, sp, -16");
                pw.println("    sw ra, 12(sp)");
                pw.println("    sw a0, 8(sp)");
                pw.println("    li a0, 200");
                pw.println("    jal ra, inner");
                pw.println("    lw ra, 12(sp)");
                pw.println("    addi sp, sp, 16");
                pw.println("    ret");
                pw.println("inner:");
                pw.println("    addi sp, sp, -8");
                pw.println("    sw ra, 4(sp)");
                pw.println("    sw a0, 0(sp)");
                pw.println("    li t4, 0");
                pw.println("inner_loop:");
                pw.println("    addi t4, t4, 1");
                pw.println("    li t5, 4");
                pw.println("    blt t4, t5, inner_loop");
                pw.println("    lw ra, 4(sp)");
                pw.println("    addi sp, sp, 8");
                pw.println("    ret");
            }

            // 1. Lexical, comments, blanks, load & assemble, case-insensitivity
            engine.clearLog();
            String out = runLines(engine, outputs,
                    "",
                    "   # full-line comment",
                    "load \"" + asmFile.getAbsolutePath() + "\"",
                    "ASSEMBLE",
                    "HELP print");
            assertContains(out, "Loaded ", "load");
            assertContains(out, "Assembled ", "assemble");
            assertContains(out, "print[/x|/d|/u|/b|/f|/fx|/f64|/fx64]", "help print");

            // 2. Variables, literals (dec, hex, bin), print formats, unset
            out = runLines(engine, outputs,
                    "set a = 0b1010",
                    "set b 0x14",
                    "set sum = $a + $b",
                    "set label = \"var-ok\"",
                    "p/d ${sum}",
                    "P/U -1",
                    "print/b 0b101",
                    "print/x 0x2a",
                    "print \"$label\"",
                    "unset a",
                    "unset b",
                    "unset sum",
                    "unset label");
            assertContains(out, "30", "var sum");
            assertContains(out, "4294967295", "print/u -1");
            assertContains(out, "0b00000000000000000000000000000101", "print/b");
            assertContains(out, "0x0000002a (42)", "print/x");
            assertContains(out, "var-ok", "string var");

            // 3. Capabilities (caps, cap, cap(...) in expressions)
            out = runLines(engine, outputs,
                    "caps",
                    "cap fp",
                    "cap p",
                    "cap rv64",
                    "cap vlen",
                    "if cap(fp) && !cap(p) && !cap(rv64) && cap(vlen) >= 32",
                    "  print \"caps-ok\"",
                    "endif");
            assertContains(out, "fp = 1", "cap fp");
            assertContains(out, "p = 0", "cap p");
            assertContains(out, "rv64 = 0", "cap rv64");
            assertContains(out, "caps-ok", "cap() in if");

            // 4. Conditionals: if / elif / else / endif, nested if, signed & unsigned ops
            out = runLines(engine, outputs,
                    "set x = 5",
                    "if $x < 0",
                    "  print \"neg\"",
                    "elif $x == 5",
                    "  if $x",
                    "    print \"truthy-5\"",
                    "  endif",
                    "else",
                    "  print \"other\"",
                    "endif",
                    "if -1 >u 1 && -1 < 1",
                    "  print \"signed-unsigned-ok\"",
                    "endif",
                    "unset x");
            assertContains(out, "truthy-5", "nested if/elif");
            assertContains(out, "signed-unsigned-ok", "signed vs unsigned");

            // 5. Loops: while, continue, breakloop, nested while, foreach ranges & lists
            out = runLines(engine, outputs,
                    "set outer_i = 0",
                    "set acc = 0",
                    "while $outer_i < 4",
                    "  set outer_i = $outer_i + 1",
                    "  if $outer_i == 2",
                    "    continue",
                    "  endif",
                    "  set inner_j = 0",
                    "  while $inner_j < 10",
                    "    set inner_j = $inner_j + 1",
                    "    if $inner_j == 3",
                    "      breakloop",
                    "    endif",
                    "    set acc = $acc + 1",
                    "  endwhile",
                    "endwhile",
                    "print/d $acc",
                    "foreach r in 3..1",
                    "  print/d $r",
                    "endforeach",
                    "foreach r in zero sp",
                    "  reg $r",
                    "endforeach",
                    "unset outer_i",
                    "unset inner_j",
                    "unset acc");
            assertContains(out, "\n6\n", "nested while/continue/breakloop");
            assertContains(out, "zero = 0x00000000 (0)", "foreach list");

            // 6. Breakpoints, hit counts, memory & register inspection, stack & frames
            out = runLines(engine, outputs,
                    "b inner_loop if t4 > 0 count 3",
                    "step 15",
                    "breaks",
                    "breaks inner_loop",
                    "breakhits inner_loop",
                    "if breakhits(inner_loop) >= 1",
                    "  print \"bp-hits-nonzero\"",
                    "endif",
                    "run 100",
                    "breakhits inner_loop",
                    "resetbreaks",
                    "if breakhits(inner_loop) == 0",
                    "  print \"bp-reset-ok\"",
                    "endif",
                    "unbreak inner_loop",
                    "clearbreaks");
            assertContains(out, "bp-hits-nonzero", "breakhits()");
            assertContains(out, "total=3", "break count 3 total");
            assertContains(out, "bp-reset-ok", "resetbreaks");

            // Verify memory dereferences and mem/mem8/mem16
            out = runLines(engine, outputs,
                    "mem words_val 2",
                    "mem8 bytes_val 2",
                    "mem16 bytes_val 2",
                    "print/d mem8[bytes_val]",
                    "print/d mem8u[bytes_val]",
                    "print/d mem16[bytes_val + 2]",
                    "print/x *(words_val)");
            assertContains(out, "-5", "mem8 signed");
            assertContains(out, "251", "mem8u unsigned");
            assertContains(out, "4660", "mem16");
            assertContains(out, "0x12345678", "*(words_val)");

            // Verify stack & call frames (main -> outer -> inner)
            out = runLines(engine, outputs,
                    "bt",
                    "stack 8",
                    "frame 0",
                    "frame 1",
                    "if framedepth == 3 && frame[0].size == 8 && frame[1].size == 16 && stack[0] == 200 && frame[0][0] == 200 && frame[1][8] == 100",
                    "  print \"frames-ok\"",
                    "endif",
                    "foreach f in frames",
                    "  print/x frame[$f].pc",
                    "  print/x frame[$f].ra",
                    "  print/x frame[$f].sp",
                    "  print/d frame[$f].size",
                    "endforeach");
            assertContains(out, "Call stack (depth=3)", "bt depth=3");
            assertContains(out, "inner", "frame inner");
            assertContains(out, "outer", "frame outer");
            assertContains(out, "main", "frame main");
            assertContains(out, "frames-ok", "frame & stack expressions");

            // Verify return unwinds frames cleanly
            out = runLines(engine, outputs,
                    "break after_outer",
                    "run 100",
                    "if framedepth == 1",
                    "  print \"unwind-ok\"",
                    "endif");
            assertContains(out, "unwind-ok", "frame unwind after ret");

            // 7. Register collections (regs, fregs, vregs, csrs)
            out = runLines(engine, outputs,
                    "foreach r in regs",
                    "  if $r != 0",
                    "    reg $r",
                    "  endif",
                    "endforeach",
                    "foreach r in fregs",
                    "  reg $r",
                    "endforeach",
                    "foreach r in vregs",
                    "  reg $r",
                    "endforeach");
            assertContains(out, "ft11 =", "fregs");
            assertContains(out, "v31 =", "vregs");

            // 8. Nested source (relative path) & replayable log
            File subDir = new File(asmFile.getParentFile(), "rars_sub_scripts");
            subDir.mkdirs();
            subDir.deleteOnExit();
            File childScript = new File(subDir, "child.rars");
            childScript.deleteOnExit();
            File parentScript = new File(asmFile.getParentFile(), "parent.rars");
            parentScript.deleteOnExit();
            try (PrintWriter pw = new PrintWriter(childScript, StandardCharsets.UTF_8)) {
                pw.println("# child script");
                pw.println("print \"from-child\"");
            }
            try (PrintWriter pw = new PrintWriter(parentScript, StandardCharsets.UTF_8)) {
                pw.println("source rars_sub_scripts/child.rars");
                pw.println("print \"from-parent\"");
            }
            outputs.clear();
            assertTrue(engine.sourceFile(parentScript), "nested source");
            String srcOut = String.join("\n", outputs);
            assertContains(srcOut, "from-child", "child script output");
            assertContains(srcOut, "from-parent", "parent script output");

            // Replay saved log
            File logFile = File.createTempFile("rars_full_replay_", ".rars");
            logFile.deleteOnExit();
            engine.saveLog(logFile);
            outputs.clear();
            engine.clearLog();
            assertTrue(engine.sourceFile(logFile), "replay saved log");

            // 9. Unsigned decimal vs signed decimal & IEEE-754 FP hex read/write
            out = runLines(engine, outputs,
                    "set uval = 3000000000u",
                    "print $uval",
                    "if $uval > 0 && 0x80000000 > 1u && -1 > 10u",
                    "  print \"unsigned-cmp-ok\"",
                    "endif",
                    "unset uval",
                    "setreg ft0 0x3fc00000",
                    "reg ft0",
                    "print/f ft0",
                    "print/fx ft0",
                    "setreg ft1 1.5f",
                    "print/fx ft1",
                    "setreg ft2 0x400921fb54442d18",
                    "print/f64 ft2",
                    "print/fx64 ft2",
                    "setmem words_val 0xc0400000",
                    "print/f mem[words_val]",
                    "setmem64 words_val 0x4000000000000000",
                    "mem words_val 2");
            assertContains(out, "3000000000u (0xb2d05e00)", "unsigned decimal print");
            assertContains(out, "unsigned-cmp-ok", "unsigned comparison");
            assertContains(out, "1.5 (0x3fc00000)", "print/f ft0");
            assertContains(out, "0x3fc00000", "print/fx ft1");
            assertContains(out, "3.141592653589793 (0x400921fb54442d18)", "print/f64 ft2");
            assertContains(out, "-3.0 (0xc0400000)", "setmem + print/f");
            assertContains(out, "0x40000000", "setmem64 high word");

            // 10. Error cases (must return false cleanly without crashing)
            assertTrue(!engine.executeLine("unknowncmd"), "unknown command fails cleanly");
            assertTrue(!engine.executeLine("breakloop"), "breakloop outside loop fails");
            assertTrue(!engine.executeLine("endif"), "stray endif fails");
            assertTrue(!engine.executeLine("cap nonexistent"), "unknown capability fails");
            assertTrue(!engine.executeLine("print 3000000000"), "unmarked >INT_MAX decimal rejected");
            assertTrue(!engine.executeLine("print -5u"), "negative unsigned literal rejected");

            System.out.println("ScriptingTest: ALL " + passed + " assertions passed.");
        } finally {
            engine.removeListener(listener);
            engine.clearLog();
        }
    }
}
