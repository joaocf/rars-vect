import rars.*;
import rars.api.Options;
import rars.api.Program;
import rars.riscv.*;
import rars.simulator.Simulator;

import java.io.*;
import java.util.ArrayList;
import java.util.Iterator;

public class Test {
    public static void main(String[] args){
        Globals.initialize();
        Globals.getSettings().setBooleanSettingNonPersistent(Settings.Bool.RV64_ENABLED,false);
        InstructionSet.rv64 = false;
        Globals.instructionSet.populate();
        Options opt = new Options();
        opt.startAtMain = true;
        opt.maxSteps = 1000;
        Program p = new Program(opt);
        File[] tests = new File("./test").listFiles(), riscv_tests = new File("./test/riscv-tests").listFiles(), riscv_tests_64 = new File("./test/riscv-tests-64").listFiles();
        if(tests == null){
            System.out.println("./test doesn't exist");
            return;
        }
        StringBuilder total = new StringBuilder("\n");
        for(File test : tests){
            if(test.isFile() && test.getName().endsWith(".s")){
                String errors = run(test.getPath(),p);
                if(errors.equals("")) {
                    System.out.print('.');
                }else{
                    System.out.print('X');
                    total.append(errors).append('\n');
                }
            }
        }
        if(riscv_tests == null){
            System.out.println("./test/riscv-tests doesn't exist");
            return;
        }
        for(File test : riscv_tests){
            if(test.isFile() && test.getName().endsWith(".s")){
                String errors = run(test.getPath(),p);
                if(errors.equals("")) {
                    System.out.print('.');
                }else{
                    System.out.print('X');
                    total.append(errors).append('\n');
                }
            }
        }


        if(riscv_tests_64 == null){
            System.out.println("./test/riscv-tests-64 doesn't exist");
            return;
        }
        Globals.getSettings().setBooleanSettingNonPersistent(Settings.Bool.RV64_ENABLED,true);
        InstructionSet.rv64 = true;
        Globals.instructionSet.populate();
        for(File test : riscv_tests_64){
            if(test.isFile() && test.getName().toLowerCase().endsWith(".s")){
                String errors = run(test.getPath(),p);
                if(errors.equals("")) {
                    System.out.print('.');
                }else{
                    System.out.print('X');
                    total.append(errors).append('\n');
                }
            }
        }
        System.out.println(total);
        checkBinary();
        checkPseudo();
        checkTextAccessError();
        checkInstructionTrace();
        checkPackedSimd();
        checkConditionalBreakpoints();
        checkScripting();
        checkLocalLabels();
    }

    public static void checkLocalLabels() {
        try {
            File tmp = File.createTempFile("rars_local_labels_", ".s");
            tmp.deleteOnExit();
            try (PrintWriter pw = new PrintWriter(tmp)) {
                pw.println(".data");
                pw.println(".unique_data: .word 7");
                pw.println(".text");
                pw.println(".globl main");
                pw.println("main:");
                pw.println("    li a0, 0");
                pw.println("    li t0, 3");
                pw.println("1:");
                pw.println("    addi a0, a0, 1");
                pw.println("    addi t0, t0, -1");
                pw.println("    bnez t0, 1b");
                pw.println("    beqz t0, 1f");
                pw.println("    addi a0, a0, 100");
                pw.println("1:");
                pw.println("    jal ra, func_a");
                pw.println("    jal ra, func_b");
                pw.println("    lw t1, .unique_data");
                pw.println("    add a0, a0, t1");
                pw.println("    li a7, 93");
                pw.println("    ecall");
                pw.println("func_a:");
                pw.println("    li t0, 2");
                pw.println(".loop:");
                pw.println("    addi a0, a0, 10");
                pw.println("    addi t0, t0, -1");
                pw.println("    bnez t0, .loop");
                pw.println("    beqz zero, .done");
                pw.println("    addi a0, a0, 100");
                pw.println(".done:");
                pw.println("    ret");
                pw.println("func_b:");
                pw.println("    li t0, 2");
                pw.println(".loop:");
                pw.println("    addi a0, a0, 100");
                pw.println("    addi t0, t0, -1");
                pw.println("    bnez t0, .loop");
                pw.println("    beqz zero, .done");
                pw.println("    addi a0, a0, 1000");
                pw.println(".done:");
                pw.println("    ret");
            }
            Options opt = new Options();
            opt.startAtMain = true;
            opt.maxSteps = 1000;
            Program p = new Program(opt);
            p.assemble(tmp.getAbsolutePath());
            p.setup(null, "");
            Simulator.Reason r = p.simulate();
            int res = p.getRegisterValue("a0");
            // 3 (from 1b) + 2*10 (func_a) + 2*100 (func_b) + 7 (.unique_data) = 230
            if (r != Simulator.Reason.NORMAL_TERMINATION || res != 230) {
                System.out.println("Local labels test failed: reason=" + r + ", a0=" + res);
                System.exit(1);
            }
        } catch (Exception e) {
            e.printStackTrace();
            System.exit(1);
        }
    }

    public static void checkScripting() {
        try {
            rars.simulator.ScriptEngine engine = rars.simulator.ScriptEngine.getInstance();
            engine.clearLog();
            java.util.List<String> outputs = new java.util.ArrayList<>();
            rars.simulator.ScriptEngine.ScriptListener listener = new rars.simulator.ScriptEngine.ScriptListener() {
                @Override public void onOutput(String line) { outputs.add(line); }
                @Override public void onLogUpdated() {}
            };
            engine.addListener(listener);
            try {
                boolean ok = engine.executeLine("load examples/rvv/vec_add.s")
                        && engine.executeLine("assemble")
                        && engine.executeLine("break loop count 1")
                        && engine.executeLine("run")
                        && engine.executeLine("print/d t0")
                        && engine.executeLine("mem arr_a 2")
                        && engine.executeLine("caps")
                        && engine.executeLine("cap fp")
                        && engine.executeLine("if cap(fp) && !cap(p)")
                        && engine.executeLine("  print \"fp-yes-p-no\"")
                        && engine.executeLine("elif cap(p)")
                        && engine.executeLine("  print \"p-yes\"")
                        && engine.executeLine("else")
                        && engine.executeLine("  print \"other\"")
                        && engine.executeLine("endif")
                        && engine.executeLine("set sum = 0")
                        && engine.executeLine("set i = 0")
                        && engine.executeLine("while $i < 5")
                        && engine.executeLine("  set i = $i + 1")
                        && engine.executeLine("  if $i == 2")
                        && engine.executeLine("    continue")
                        && engine.executeLine("  endif")
                        && engine.executeLine("  if $i == 5")
                        && engine.executeLine("    breakloop")
                        && engine.executeLine("  endif")
                        && engine.executeLine("  set sum = $sum + $i")
                        && engine.executeLine("endwhile")
                        && engine.executeLine("print/d $sum")
                        && engine.executeLine("foreach r in regs")
                        && engine.executeLine("  if $r != 0")
                        && engine.executeLine("    reg $r")
                        && engine.executeLine("  endif")
                        && engine.executeLine("endforeach")
                        && engine.executeLine("foreach v in vregs")
                        && engine.executeLine("  reg $v")
                        && engine.executeLine("endforeach")
                        && engine.executeLine("unset sum")
                        && engine.executeLine("unset i")
                        && engine.executeLine("clearbreaks")
                        && engine.executeLine("reset")
                        && engine.executeLine("break loop if t0 > 0 count 2")
                        && engine.executeLine("step 8")
                        && engine.executeLine("breaks")
                        && engine.executeLine("breakhits loop")
                        && engine.executeLine("if breakhits(loop) == 1")
                        && engine.executeLine("  print \"hits-1\"")
                        && engine.executeLine("endif")
                        && engine.executeLine("run 50")
                        && engine.executeLine("breakhits loop")
                        && engine.executeLine("resetbreaks")
                        && engine.executeLine("if breakhits(loop) == 0")
                        && engine.executeLine("  print \"hits-reset\"")
                        && engine.executeLine("endif")
                        && engine.executeLine("print \"script-ok\"");
                if (!ok) {
                    System.out.println("Scripting test failed:\n" + String.join("\n", outputs));
                    System.exit(1);
                }
                String joined = String.join("\n", outputs);
                if (!joined.contains("6") || !joined.contains("script-ok") || !joined.contains("0x0000000a")
                        || !joined.contains("fp = 1") || !joined.contains("fp-yes-p-no")
                        || !joined.contains("8") || !joined.contains("t0 = 0x00000006")
                        || !joined.contains("current=1/2, total=1")
                        || !joined.contains("current=0/2, total=2")
                        || !joined.contains("hits-1") || !joined.contains("hits-reset")) {
                    System.out.println("Scripting test output mismatch:\n" + joined);
                    System.exit(1);
                }

                // Verify replayable log can be saved and re-sourced
                java.io.File tmpScript = java.io.File.createTempFile("rars_replay_", ".rars");
                tmpScript.deleteOnExit();
                engine.saveLog(tmpScript);
                outputs.clear();
                engine.clearLog();
                if (!engine.sourceFile(tmpScript)) {
                    System.out.println("Scripting replay test failed:\n" + String.join("\n", outputs));
                    System.exit(1);
                }

                // Verify stack inspection and stack frame scripting access
                java.io.File stackAsm = java.io.File.createTempFile("rars_stack_", ".s");
                stackAsm.deleteOnExit();
                try (java.io.PrintWriter pw = new java.io.PrintWriter(stackAsm)) {
                    pw.println(".text");
                    pw.println(".globl main");
                    pw.println("main:");
                    pw.println("    li a0, 42");
                    pw.println("    jal ra, helper");
                    pw.println("    li a7, 93");
                    pw.println("    ecall");
                    pw.println("helper:");
                    pw.println("    addi sp, sp, -8");
                    pw.println("    sw ra, 4(sp)");
                    pw.println("    sw a0, 0(sp)");
                    pw.println("helper_body:");
                    pw.println("    lw ra, 4(sp)");
                    pw.println("    addi sp, sp, 8");
                    pw.println("    ret");
                }
                outputs.clear();
                engine.clearLog();
                boolean stackOk = engine.executeLine("load \"" + stackAsm.getAbsolutePath() + "\"")
                        && engine.executeLine("assemble")
                        && engine.executeLine("break helper_body")
                        && engine.executeLine("run")
                        && engine.executeLine("bt")
                        && engine.executeLine("stack 4")
                        && engine.executeLine("frame 0")
                        && engine.executeLine("if framedepth == 2 && frame[0].size == 8 && stack[0] == 42 && frame[0][0] == 42")
                        && engine.executeLine("  print \"stack-expr-ok\"")
                        && engine.executeLine("endif")
                        && engine.executeLine("foreach f in frames")
                        && engine.executeLine("  print/x frame[$f].pc")
                        && engine.executeLine("endforeach");
                String stackOut = String.join("\n", outputs);
                if (!stackOk || !stackOut.contains("Call stack (depth=2)")
                        || !stackOut.contains("helper") || !stackOut.contains("stack-expr-ok")) {
                    System.out.println("Scripting stack test failed:\n" + stackOut);
                    System.exit(1);
                }
            } finally {
                engine.removeListener(listener);
                engine.clearLog();
            }
        } catch (Exception e) {
            e.printStackTrace();
            System.exit(1);
        }
    }

    public static void checkConditionalBreakpoints() {
        boolean prevRv64 = Globals.getSettings().getBooleanSetting(Settings.Bool.RV64_ENABLED);
        try {
            Globals.getSettings().setBooleanSettingNonPersistent(Settings.Bool.RV64_ENABLED, false);
            InstructionSet.rv64 = false;
            Globals.instructionSet.populate();

            Options opt = new Options();
            opt.startAtMain = true;
            opt.maxSteps = 500;
            Program p = new Program(opt);

            // Loop incrementing t0 from 0 to 5, storing 42 at mem[arr + 4] on t0 == 3
            String src = String.join("\n",
                ".data",
                "arr: .word 0x0000AB00, 0",
                ".text",
                ".globl main, loop, skip_store",
                "main:",
                "    li t0, 0",
                "    li t2, 5",
                "    la a0, arr",
                "loop:",
                "    addi t0, t0, 1",
                "    li t3, 3",
                "    bne t0, t3, skip_store",
                "    li t4, 42",
                "    sw t4, 4(a0)",
                "skip_store:",
                "    blt t0, t2, loop",
                "    li a7, 93",
                "    li a0, 0",
                "    ecall"
            );

            // 1. Hit-count N = 3 at 'loop'
            p.assembleString(src);
            p.setup(null, "");
            int loopAddr = Globals.symbolTable.getAddressLocalOrGlobal("loop");
            java.util.Map<Integer, rars.simulator.BreakpointCondition> conds = new java.util.HashMap<>();
            conds.put(loopAddr, new rars.simulator.BreakpointCondition("", 3));
            Simulator.getInstance().setBreakpointConditions(conds);
            Simulator.Reason r1 = p.simulate(new int[]{loopAddr});
            if (r1 != Simulator.Reason.BREAKPOINT || p.getRegisterValue("t0") != 2) {
                System.out.println("Conditional breakpoint hit-count test failed: reason=" + r1
                        + " t0=" + p.getRegisterValue("t0"));
                System.exit(1);
            }

            // 2. Register + Memory condition: mem[a0 + 4] == 42 && mem8u[a0 + 1] == 0xAB, hitCount = 1
            p.assembleString(src);
            p.setup(null, "");
            int skipStoreAddr = Globals.symbolTable.getAddressLocalOrGlobal("skip_store");
            conds.clear();
            conds.put(skipStoreAddr, new rars.simulator.BreakpointCondition("mem[a0+4] == 42 && mem8u[a0+1] == 0xAB && t0 >= 3", 1));
            Simulator.getInstance().setBreakpointConditions(conds);
            Simulator.Reason r2 = p.simulate(new int[]{skipStoreAddr});
            if (r2 != Simulator.Reason.BREAKPOINT || p.getRegisterValue("t0") != 3) {
                System.out.println("Conditional breakpoint memory/reg test failed: reason=" + r2
                        + " t0=" + p.getRegisterValue("t0"));
                System.exit(1);
            }
        } catch (Exception e) {
            e.printStackTrace();
            System.exit(1);
        } finally {
            Simulator.getInstance().setBreakpointConditions(null);
            Globals.getSettings().setBooleanSettingNonPersistent(Settings.Bool.RV64_ENABLED, prevRv64);
            InstructionSet.rv64 = prevRv64;
            Globals.instructionSet.populate();
        }
    }

    public static void checkPackedSimd() {
        boolean prevPExt = Globals.getSettings().getBooleanSetting(Settings.Bool.P_EXTENSION_ENABLED);
        boolean prevRv64 = Globals.getSettings().getBooleanSetting(Settings.Bool.RV64_ENABLED);
        try {
            Globals.getSettings().setBooleanSettingNonPersistent(Settings.Bool.RV64_ENABLED, false);
            InstructionSet.rv64 = false;
            // 1. Verify P-extension instructions are rejected when disabled
            Globals.getSettings().setBooleanSettingNonPersistent(Settings.Bool.P_EXTENSION_ENABLED, false);
            InstructionSet.pExt = false;
            Globals.instructionSet.populate();
            Options opt = new Options();
            opt.startAtMain = true;
            opt.maxSteps = 200;
            Program disabledProg = new Program(opt);
            boolean threwWhenDisabled = false;
            try {
                disabledProg.assembleString("main:\n padd.b t0, t1, t2\n li a7, 93\n li a0, 0\n ecall");
            } catch (AssemblyException expected) {
                threwWhenDisabled = true;
            }
            if (!threwWhenDisabled) {
                System.out.println("Packed SIMD test failed: padd.b assembled when P_EXTENSION_ENABLED=false");
                System.exit(1);
            }

            // 1b. Verify .option arch, +p / -p and .attribute arch enable P per-file even when P_EXTENSION_ENABLED=false
            Program optArchProg = new Program(opt);
            optArchProg.assembleString(".option arch, +p\nmain:\n pli.b t0, 0x10\n padd.b t1, t0, t0\n li a7, 93\n li a0, 0\n ecall");
            optArchProg.setup(null, "");
            optArchProg.simulate();
            if (optArchProg.getRegisterValue("t1") != 0x20202020) {
                System.out.println("Packed SIMD test failed: .option arch, +p did not execute properly");
                System.exit(1);
            }

            Program attrArchProg = new Program(opt);
            attrArchProg.assembleString(".attribute arch, \"rv32imfdp\"\nmain:\n pli.b t0, 0x03\n padd.b t1, t0, t0\n li a7, 93\n li a0, 0\n ecall");
            attrArchProg.setup(null, "");
            attrArchProg.simulate();
            if (attrArchProg.getRegisterValue("t1") != 0x06060606) {
                System.out.println("Packed SIMD test failed: .attribute arch did not execute properly");
                System.exit(1);
            }

            Program optOffProg = new Program(opt);
            boolean threwAfterMinusP = false;
            try {
                optOffProg.assembleString(".option arch, +p\nmain:\n .option arch, -p\n padd.b t0, t1, t2");
            } catch (AssemblyException expected) {
                threwAfterMinusP = true;
            }
            if (!threwAfterMinusP) {
                System.out.println("Packed SIMD test failed: .option arch, -p did not disable P");
                System.exit(1);
            }

            // 1c. Verify RVV directives (.option arch, +v, +p / -v and .attribute arch "rv32imfd_zve32f_p")
            Program vpProg = new Program(opt);
            vpProg.assembleString(".option arch, +v, +p\nmain:\n pli.b t0, 0x02\n vsetvli t1, zero, e32, m1, ta, ma\n li a7, 93\n li a0, 0\n ecall");
            vpProg.setup(null, "");
            vpProg.simulate();

            Program attrVpProg = new Program(opt);
            attrVpProg.assembleString(".attribute arch, \"rv32imfd_zve32f_p\"\nmain:\n pli.b t0, 0x04\n vsetvli t1, zero, e32, m1, ta, ma\n li a7, 93\n li a0, 0\n ecall");
            attrVpProg.setup(null, "");
            attrVpProg.simulate();

            Program optMinusVProg = new Program(opt);
            boolean threwAfterMinusV = false;
            try {
                optMinusVProg.assembleString(".option arch, -v\nmain:\n vsetvli t0, zero, e32, m1, ta, ma");
            } catch (AssemblyException expected) {
                threwAfterMinusV = true;
            }
            if (!threwAfterMinusV) {
                System.out.println("RVV directive test failed: .option arch, -v did not disable RVV");
                System.exit(1);
            }

            // 1d. Verify .option push/pop, zve32x vs zve32f, -m/-f/-d, and .option relax/norelax
            Program pushPopProg = new Program(opt);
            pushPopProg.assembleString(
                ".option relax\n.option pic\n.option norvc\n" +
                ".option push\n.option arch, +p\nmain:\n pli.b t0, 0x05\n.option pop\n" +
                " li a7, 93\n li a0, 0\n ecall");
            pushPopProg.setup(null, "");
            pushPopProg.simulate();

            Program popRestoresProg = new Program(opt);
            boolean threwAfterPop = false;
            try {
                popRestoresProg.assembleString(".option push\n.option arch, +p\n.option pop\nmain:\n padd.b t0, t1, t2");
            } catch (AssemblyException expected) {
                threwAfterPop = true;
            }
            if (!threwAfterPop) {
                System.out.println("Directive test failed: .option pop did not restore P disabled state");
                System.exit(1);
            }

            Program zve32xProg = new Program(opt);
            boolean threwVfUnderZve32x = false;
            try {
                zve32xProg.assembleString(".option arch, +zve32x\nmain:\n vfadd.vv v1, v2, v3");
            } catch (AssemblyException expected) {
                threwVfUnderZve32x = true;
            }
            if (!threwVfUnderZve32x) {
                System.out.println("Directive test failed: vfadd.vv assembled under +zve32x");
                System.exit(1);
            }

            Program minusMProg = new Program(opt);
            boolean threwMulUnderMinusM = false;
            try {
                minusMProg.assembleString(".option arch, -m\nmain:\n mul t0, t1, t2");
            } catch (AssemblyException expected) {
                threwMulUnderMinusM = true;
            }
            if (!threwMulUnderMinusM) {
                System.out.println("Directive test failed: mul assembled under -m");
                System.exit(1);
            }

            // 1e. Verify 0b / 0B binary integer literals
            Program binLitProg = new Program(opt);
            binLitProg.assembleString(
                ".option arch, +p\n" +
                ".data\n" +
                "bword: .word 0b11110000101001010000111101011010\n" +
                ".text\n" +
                "main:\n" +
                "    li t0, 0b101010\n" +
                "    addi t1, zero, -0B101\n" +
                "    pli.b t2, 0B00010001\n" +
                "    lw t3, bword\n" +
                "    li a7, 93\n" +
                "    li a0, 0\n" +
                "    ecall");
            binLitProg.setup(null, "");
            binLitProg.simulate();
            if (binLitProg.getRegisterValue("t0") != 42 ||
                binLitProg.getRegisterValue("t1") != -5 ||
                binLitProg.getRegisterValue("t2") != 0x11111111 ||
                binLitProg.getRegisterValue("t3") != 0xF0A50F5A) {
                System.out.println("Binary literal test failed: unexpected register value");
                System.exit(1);
            }
            if (rars.util.Binary.stringToLong("0b1000000000000000000000000000000000000000000000000000000000000001") != 0x8000000000000001L) {
                System.out.println("Binary literal test failed: 64-bit 0b literal mismatch");
                System.exit(1);
            }
            if (!"0b00000000000000000000000000101010".equals(rars.venus.util.ValueFormat.formatInt32(42, rars.venus.util.ValueFormat.BINARY, 16)) ||
                !"0b00001010".equals(rars.venus.util.ValueFormat.formatElement(10, 8, rars.venus.util.ValueFormat.BINARY))) {
                System.out.println("Binary display format test failed");
                System.exit(1);
            }

            // 2. Enable P extension and test scalar, pair, saturation/vxsat, mul, and RVV coexistence
            Globals.getSettings().setBooleanSettingNonPersistent(Settings.Bool.P_EXTENSION_ENABLED, true);
            InstructionSet.pExt = true;
            Globals.instructionSet.populate();

            // Verify odd register pair is rejected at assembly time
            Program oddRegProg = new Program(opt);
            boolean threwOddReg = false;
            try {
                oddRegProg.assembleString("main:\n padd.db t1, t2, t4\n li a7, 93\n li a0, 0\n ecall");
            } catch (AssemblyException expected) {
                threwOddReg = true;
            }
            if (!threwOddReg) {
                System.out.println("Packed SIMD test failed: padd.db accepted odd register pair");
                System.exit(1);
            }

            Program p = new Program(opt);
            String src = String.join("\n",
                "main:",
                "    pli.b t0, 0x10",          // t0 = 0x10101010
                "    pli.b t1, 0x05",          // t1 = 0x05050505
                "    padd.b t2, t0, t1",       // t2 = 0x15151515
                "    psub.b t3, t0, t1",       // t3 = 0x0b0b0b0b
                "    padd.bs t4, t0, t1",      // t4 = 0x15151515
                "    pli.h t5, 0x70",          // t5 = 0x00700070
                "    pslli.h t5, t5, 8",       // t5 = 0x70007000
                "    psadd.h t6, t5, t5",      // t6 = 0x7fff7fff, vxsat = 1
                "    csrr s0, vxsat",          // s0 = 1
                "    pli.h a1, -1",            // a1 = 0xffffffff
                "    pslli.h a1, a1, 15",      // a1 = 0x80008000
                "    pmulq.h a2, a1, a1",      // a2 = 0x7fff7fff
                "    li a3, 0x00020003",       // {2, 3}
                "    li a4, 0x00040005",       // {4, 5}
                "    pm2add.h a5, a3, a4",     // a5 = 2*4 + 3*5 = 23
                "    pli.db s2, 1",            // s2:s3 = 0x01010101_01010101
                "    pli.db s4, 2",            // s4:s5 = 0x02020202_02020202
                "    padd.db s6, s2, s4",      // s6:s7 = 0x03030303_03030303
                "    vsetvli s1, zero, e32, m1, ta, ma",
                "    vmv.v.i v1, 7",
                "    vadd.vx v2, v1, a5",      // v2[0] = 30
                "    vmv.x.s a6, v2",          // a6 = 30
                "    li a7, 93",
                "    li a0, 0",
                "    ecall"
            );
            p.assembleString(src);
            p.setup(null, "");
            p.simulate();
            if (p.getRegisterValue("t2") != 0x15151515 ||
                p.getRegisterValue("t3") != 0x0b0b0b0b ||
                p.getRegisterValue("t4") != 0x15151515 ||
                p.getRegisterValue("t6") != 0x7fff7fff ||
                p.getRegisterValue("s0") != 1 ||
                p.getRegisterValue("a2") != 0x7fff7fff ||
                p.getRegisterValue("a5") != 23 ||
                p.getRegisterValue("s6") != 0x03030303 ||
                p.getRegisterValue("s7") != 0x03030303 ||
                p.getRegisterValue("a6") != 30) {
                System.out.println("Packed SIMD test failed: unexpected register result");
                System.exit(1);
            }
        } catch (AssemblyException ae) {
            System.out.println(ae.errors().generateErrorAndWarningReport());
            System.exit(1);
        } catch (Exception e) {
            e.printStackTrace();
            System.exit(1);
        } finally {
            Globals.getSettings().setBooleanSettingNonPersistent(Settings.Bool.RV64_ENABLED, prevRv64);
            InstructionSet.rv64 = prevRv64;
            Globals.getSettings().setBooleanSettingNonPersistent(Settings.Bool.P_EXTENSION_ENABLED, prevPExt);
            InstructionSet.pExt = prevPExt;
            Globals.instructionSet.populate();
        }
    }

    public static void checkInstructionTrace() {
        boolean prevEnabled = Globals.getSettings().getBooleanSetting(Settings.Bool.TRACE_ENABLED);
        boolean prevMemOnly = Globals.getSettings().getBooleanSetting(Settings.Bool.TRACE_MEMORY_ONLY);
        boolean prevCombined = Globals.getSettings().getBooleanSetting(Settings.Bool.TRACE_ID_COMBINED);
        int prevMax = Globals.getSettings().getTraceMaxLines();
        try {
            Globals.getSettings().setBooleanSettingNonPersistent(Settings.Bool.TRACE_ENABLED, true);
            Globals.getSettings().setBooleanSettingNonPersistent(Settings.Bool.TRACE_MEMORY_ONLY, false);
            Globals.getSettings().setBooleanSettingNonPersistent(Settings.Bool.TRACE_ID_COMBINED, false);
            Globals.getSettings().setTraceMaxLines(3);
            Options opt = new Options();
            opt.startAtMain = true;
            opt.maxSteps = 100;
            Program p = new Program(opt);
            p.assembleString("main: li t0, 1\n li t1, 2\n add t2, t0, t1\n li a7, 93\n li a0, 42\n ecall");
            p.setup(null, "");
            p.simulate();
            rars.simulator.InstructionTrace trace = rars.simulator.InstructionTrace.getInstance();
            if (trace.getEntryCount() != 3 || trace.getTotalCount() < 5 || trace.getDroppedCount() != trace.getTotalCount() - 3) {
                System.out.println("Error in checkInstructionTrace: count=" + trace.getEntryCount()
                        + " total=" + trace.getTotalCount() + " dropped=" + trace.getDroppedCount());
            }

            Globals.getSettings().setBooleanSettingNonPersistent(Settings.Bool.TRACE_MEMORY_ONLY, true);
            Globals.getSettings().setTraceMaxLines(100);
            p.assembleString(".data\nx: .word 7\n.text\nmain: la t0, x\n lw t1, 0(t0)\n sw t1, 0(t0)\n li a7, 93\n li a0, 42\n ecall");
            p.setup(null, "");
            p.simulate();
            String memText = trace.getTraceText();
            if (trace.getEntryCount() != 2 || !memText.contains("READ") || !memText.contains("WRITE")) {
                System.out.println("Error in checkInstructionTrace (memory-only): count=" + trace.getEntryCount() + "\n" + memText);
            }

            Globals.getSettings().setBooleanSettingNonPersistent(Settings.Bool.TRACE_MEMORY_ONLY, false);
            Globals.getSettings().setBooleanSettingNonPersistent(Settings.Bool.TRACE_ID_COMBINED, true);
            trace.clear();
            p.assembleString(".data\nx: .word 7\n.text\nmain: la t0, x\n lw t1, 0(t0)\n sw t1, 0(t0)\n li a7, 93\n li a0, 42\n ecall");
            p.setup(null, "");
            p.simulate();
            String idText = trace.getTraceText();
            if (!idText.contains("# SRC 0x00400000") || !idText.contains("FETCH  addr=0x00400000  len=4")
                    || !idText.contains("READ ") || !idText.contains("WRITE")) {
                System.out.println("Error in checkInstructionTrace (combined I+D):\n" + idText);
            }
        } catch (Exception e) {
            System.out.println("Unexpected error in checkInstructionTrace: " + e);
        } finally {
            Globals.getSettings().setBooleanSettingNonPersistent(Settings.Bool.TRACE_ENABLED, prevEnabled);
            Globals.getSettings().setBooleanSettingNonPersistent(Settings.Bool.TRACE_MEMORY_ONLY, prevMemOnly);
            Globals.getSettings().setBooleanSettingNonPersistent(Settings.Bool.TRACE_ID_COMBINED, prevCombined);
            Globals.getSettings().setTraceMaxLines(prevMax);
            rars.simulator.InstructionTrace.getInstance().clear();
        }
    }

    public static void checkTextAccessError() {
        Options opt = new Options();
        opt.startAtMain = true;
        opt.maxSteps = 100;
        Program p = new Program(opt);
        String[] programs = {
                "main: la t0, main\n lw t1, 0(t0)\n li a7, 93\n li a0, 0\n ecall",
                "main: la t0, main\n sw zero, 0(t0)\n li a7, 93\n li a0, 0\n ecall",
                "main: vsetivli t0, 4, e32, m1, ta, ma\n la t0, main\n vle32.v v1, (t0)\n li a7, 93\n li a0, 0\n ecall"
        };
        for (String prog : programs) {
            try {
                p.assembleString(prog);
                p.setup(null, "");
                p.simulate();
                System.out.println("Error: text segment access did not fail for: " + prog);
            } catch (SimulationException expected) {
                // Expected: LOAD_ACCESS_FAULT / STORE_ACCESS_FAULT
            } catch (Exception e) {
                System.out.println("Unexpected error in checkTextAccessError: " + e);
            }
        }
    }
    public static String run(String path, Program p){
        int[] errorlines = null;
        String stdin = "", stdout = "", stderr ="";
        // TODO: better config system
        // This is just a temporary solution that should work for the tests I want to write
        try {
            BufferedReader br = new BufferedReader(new FileReader(path));
            String line = br.readLine();
            while(line.startsWith("#")){
                if (line.startsWith("#error on lines:")) {
                    String[] linenumbers = line.replaceFirst("#error on lines:", "").split(",");
                    errorlines = new int[linenumbers.length];
                    for(int i = 0; i < linenumbers.length; i++){
                        errorlines[i] = Integer.parseInt(linenumbers[i].trim());
                    }
                } else if (line.startsWith("stdin:")) {
                    stdin = line.replaceFirst("#stdin:", "").replaceAll("\\\\n","\n");
                } else if (line.startsWith("#stdout:")) {
                    stdout = line.replaceFirst("#stdout:", "").replaceAll("\\\\n","\n");
                } else if (line.startsWith("#stderr:")) {
                    stderr = line.replaceFirst("#stderr:", "").replaceAll("\\\\n","\n");
                }
                line = br.readLine();
            }
        }catch(FileNotFoundException fe){
            return "Could not find " + path;
        }catch(IOException io){
            return "Error reading " + path;
        }
        try {
            p.assemble(path);
            if(errorlines != null){
                return "Expected asssembly error, but successfully assembled " + path;
            }
            p.setup(null,stdin);
            Simulator.Reason r = p.simulate();
            if(r != Simulator.Reason.NORMAL_TERMINATION){
                return "Ended abnormally while executing " + path;
            }else{
                if(p.getExitCode() != 42) {
                    return "Final exit code was wrong for " + path;
                }
                if(!p.getSTDOUT().equals(stdout)){
                    return "STDOUT was wrong for " + path + "\n Expected \""+stdout+"\" got \""+p.getSTDOUT()+"\"";
                }
                if(!p.getSTDERR().equals(stderr)){
                    return "STDERR was wrong for " + path;
                }
                return "";
            }
        } catch (AssemblyException ae){
            if(errorlines == null) {
                return "Failed to assemble " + path;
            }
            if(ae.errors().errorCount() != errorlines.length){
                return "Mismatched number of assembly errors in" + path;
            }
            Iterator<ErrorMessage> errors = ae.errors().getErrorMessages().iterator();
            for(int number : errorlines){
                ErrorMessage error = errors.next();
                while(error.isWarning()) error = errors.next();
                if(error.getLine() != number){
                    return "Expected error on line " + number + ". Found error on line " + error.getLine()+" in " + path;
                }
            }
            return "";
        } catch (SimulationException se){
            return "Crashed while executing " + path;
        }
    }

    public static void checkBinary(){
        Options opt = new Options();
        opt.startAtMain = true;
        opt.maxSteps = 500;
        opt.selfModifyingCode = true;
        Program p = new Program(opt);
        Globals.getSettings().setBooleanSettingNonPersistent(Settings.Bool.SELF_MODIFYING_CODE_ENABLED, true);

        ArrayList<Instruction> insts = Globals.instructionSet.getInstructionList();
        for(Instruction inst : insts){
            if(inst instanceof BasicInstruction){
                BasicInstruction binst = (BasicInstruction) inst;
                if(binst.getInstructionFormat() == BasicInstructionFormat.B_FORMAT ||
                        binst.getInstructionFormat() == BasicInstructionFormat.J_FORMAT)
                    continue;

                String program = inst.getExampleFormat();
                String srcProgram = (inst instanceof rars.riscv.instructions.PackedSimdInstruction)
                        ? ".option arch, +p\n" + program
                        : program;
                try {
                    p.assembleString(srcProgram);
                    p.setup(null,"");
                    ProgramStatement assembled = p.getMemory().getStatement(0x400000);
                    int word = assembled.getBinaryStatement();
                    ProgramStatement ps = new ProgramStatement(word,0x400000);
                    if (ps.getInstruction() == null) {
                        System.out.println("Error 1 on: " + program);
                        continue;
                    }
                    if (ps.getPrintableBasicAssemblyStatement().contains("invalid")) {
                        System.out.println("Error 2 on: " + program);
                        continue;
                    }
                    String decompiled = ps.getPrintableBasicAssemblyStatement();

                    p.assembleString(srcProgram);
                    p.setup(null,"");
                    int word2 = p.getMemory().getStatement(0x400000).getBinaryStatement();
                    if (word != word2) {
                        System.out.println("Error 3 on: " + program);
                    }


                    if(!ps.getInstruction().equals(binst)){
                        System.out.println("Error 4 on: " + program);
                    }

/*
                    if (assembled.getInstruction() == null) {
                        System.out.println("Error 5 on: " + program);
                        continue;
                    }
                    if (assembled.getOperands().length != ps.getOperands().length){
                        System.out.println("Error 6 on: " + program);
                        continue;
                    }
                    for (int i = 0; i < assembled.getOperands().length; i++){
                        if(assembled.getOperand(i) != ps.getOperand(i)){
                            System.out.println("Error 7 on: " + program);
                        }
                    }*/

                    /*
                    // Not currently used
                    // Do a bit of trial and error to test out variations
                    decompiled = decompiled.replaceAll("x6","t1").replaceAll("x7","t2").replaceAll("x28","t3").trim();
                    String spaced_out = decompiled.replaceAll(",",", ");
                    if(!program.equals(decompiled) && !program.equals(spaced_out)){
                        Globals.getSettings().setBooleanSetting(Settings.Bool.DISPLAY_VALUES_IN_HEX,false);
                        decompiled = ps.getPrintableBasicAssemblyStatement();
                        String decompiled2 = decompiled.replaceAll("x6","t1").replaceAll("x7","t2").replaceAll("x28","t3").trim();
                        String spaced_out2 = decompiled2.replaceAll(",",", ");
                        if(!program.equals(decompiled2) && !program.equals(spaced_out2)) {
                            System.out.println("Error 5 on: " + program;
                        }

                        Globals.getSettings().setBooleanSetting(Settings.Bool.DISPLAY_VALUES_IN_HEX,true);
                    }
                    */
                } catch (Exception e) {
                    System.out.println("Error 5 on: " + program);
                }
            }
        }
    }
    public static void checkPseudo(){
        Options opt = new Options();
        opt.startAtMain = true;
        opt.maxSteps = 500;
        opt.selfModifyingCode = true;
        Program p = new Program(opt);
        Globals.getSettings().setBooleanSettingNonPersistent(Settings.Bool.SELF_MODIFYING_CODE_ENABLED, true);

        ArrayList<Instruction> insts = Globals.instructionSet.getInstructionList();
        int skips = 0;
        for(Instruction inst : insts){
            if(inst instanceof ExtendedInstruction){
                String program = "label:"+inst.getExampleFormat();
                try {
                    p.assembleString(program);
                    p.setup(null,"");
                    int first = p.getMemory().getStatement(0x400000).getBinaryStatement();
                    ProgramStatement secondStmt = p.getMemory().getStatement(0x400004);
                    int second = secondStmt == null ? 0 : secondStmt.getBinaryStatement();
                    ProgramStatement ps = new ProgramStatement(first,0x400000);
                    if (ps.getInstruction() == null) {
                        System.out.println("Error 11 on: " + program);
                        continue;
                    }
                    if (ps.getPrintableBasicAssemblyStatement().contains("invalid")) {
                        System.out.println("Error 12 on: " + program);
                        continue;
                    }
                    if(program.contains("t0") || program.contains("t1") ||program.contains("t2") ||program.contains("f1") ||program.contains("v1")) {
                        // TODO: test that each register individually is meaningful and test every register.
                        // Currently this covers all instructions and is an alert if I made a trivial mistake.
                        String register_substitute = program.replaceAll("t0", "x0").replaceAll("t1", "x0").replaceAll("t2", "x0").replaceAll("f1", "f0").replaceAll("v1", "v0");
                        p.assembleString(register_substitute);
                        p.setup(null, "");
                        int word1 = p.getMemory().getStatement(0x400000).getBinaryStatement();
                        ProgramStatement word2Stmt = p.getMemory().getStatement(0x400004);
                        int word2 = word2Stmt == null ? 0 : word2Stmt.getBinaryStatement();
                        if (word1 == first && word2 == second) {
                            System.out.println("Error 13 on: " + program);
                        }
                    }else{
                        skips++;
                    }
                } catch (Exception e) {
                    System.out.println("Error 14 on: " + program);
                }
            }
        }
        // 12 was the value when this test was written, if instructions are added that intentionally
        // don't have those registers in them add to the register list above or add to the count.
        // Updated to 10: because fsrmi and fsflagsi were removed
        if(skips != 10) System.out.println("Unexpected number of psuedo-instructions skipped.");
    }
}
