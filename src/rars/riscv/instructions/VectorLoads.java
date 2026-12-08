package rars.riscv.instructions;

import rars.ProgramStatement;
import rars.SimulationException;
import rars.riscv.BasicInstruction;
import rars.riscv.BasicInstructionFormat;
import rars.riscv.hardware.AddressErrorException;
import rars.riscv.hardware.RegisterFile;
import rars.riscv.hardware.VectorRegisterFile;

/**
 * RVV 1.0 Vector Load instructions (Zve32x: e8, e16, e32).
 */
public final class VectorLoads {
    private VectorLoads() {
    }

    // --- Unit-stride loads ---
    public static class VLE8_V extends VectorLoadBase {
        public VLE8_V() { this(false); }
        protected VLE8_V(boolean masked) {
            super(masked ? "vle8.v v1, (t0), v0.t" : "vle8.v v1, (t0)",
                    "Unit-stride 8-bit vector load",
                    masked ? "000000 0 00000 sssss 000 fffff 0000111" : "000000 1 00000 sssss 000 fffff 0000111",
                    8, Mode.UNIT_STRIDE);
        }
        public static class Masked extends VLE8_V { public Masked() { super(true); } }
    }

    public static class VLE16_V extends VectorLoadBase {
        public VLE16_V() { this(false); }
        protected VLE16_V(boolean masked) {
            super(masked ? "vle16.v v1, (t0), v0.t" : "vle16.v v1, (t0)",
                    "Unit-stride 16-bit vector load",
                    masked ? "000000 0 00000 sssss 101 fffff 0000111" : "000000 1 00000 sssss 101 fffff 0000111",
                    16, Mode.UNIT_STRIDE);
        }
        public static class Masked extends VLE16_V { public Masked() { super(true); } }
    }

    public static class VLE32_V extends VectorLoadBase {
        public VLE32_V() { this(false); }
        protected VLE32_V(boolean masked) {
            super(masked ? "vle32.v v1, (t0), v0.t" : "vle32.v v1, (t0)",
                    "Unit-stride 32-bit vector load",
                    masked ? "000000 0 00000 sssss 110 fffff 0000111" : "000000 1 00000 sssss 110 fffff 0000111",
                    32, Mode.UNIT_STRIDE);
        }
        public static class Masked extends VLE32_V { public Masked() { super(true); } }
    }

    // --- Fault-only-first unit-stride loads ---
    public abstract static class FaultOnlyFirstLoad extends BasicInstruction {
        private final int eew;

        protected FaultOnlyFirstLoad(String example, String description, String mask, int eew) {
            super(example, description, BasicInstructionFormat.I_FORMAT, mask);
            this.eew = eew;
        }

        @Override
        public void simulate(ProgramStatement statement) throws SimulationException {
            VectorMemoryHelper.checkValidVtype(statement);
            int[] ops = statement.getOperands();
            int vd = ops[0], baseAddr = RegisterFile.getValue(ops[1]);
            boolean masked = VectorMemoryHelper.isMasked(statement);
            int vl = VectorRegisterFile.getVl();
            int vstart = VectorRegisterFile.getVstart();
            if (vstart >= vl) {
                VectorRegisterFile.clearVstart();
                return;
            }
            int numRegs = VectorMemoryHelper.numRegsForEew(eew);
            VectorRegisterFile.saveGroupForBackStep(vd, numRegs);
            int step = eew >>> 3;
            for (int i = vstart; i < vl; i++) {
                if (masked && !VectorRegisterFile.getMaskBit(0, i)) continue;
                try {
                    long val = VectorMemoryHelper.readElement(baseAddr + i * step, eew);
                    VectorRegisterFile.setElement(vd, i, eew, val);
                } catch (AddressErrorException e) {
                    if (i == vstart) {
                        throw new SimulationException(statement, e);
                    }
                    rars.riscv.hardware.ControlAndStatusRegisterFile.updateRegisterBackdoor("vl", i & 0xFFFFFFFFL);
                    break;
                }
            }
            VectorRegisterFile.notifyWrite(vd, numRegs);
            VectorRegisterFile.clearVstart();
        }
    }

    public static class VLE8FF_V extends FaultOnlyFirstLoad {
        public VLE8FF_V() { this(false); }
        protected VLE8FF_V(boolean m) {
            super(m ? "vle8ff.v v1, (t0), v0.t" : "vle8ff.v v1, (t0)", "Fault-only-first 8-bit vector load",
                    m ? "000000 0 10000 sssss 000 fffff 0000111" : "000000 1 10000 sssss 000 fffff 0000111", 8);
        }
        public static class Masked extends VLE8FF_V { public Masked() { super(true); } }
    }

    public static class VLE16FF_V extends FaultOnlyFirstLoad {
        public VLE16FF_V() { this(false); }
        protected VLE16FF_V(boolean m) {
            super(m ? "vle16ff.v v1, (t0), v0.t" : "vle16ff.v v1, (t0)", "Fault-only-first 16-bit vector load",
                    m ? "000000 0 10000 sssss 101 fffff 0000111" : "000000 1 10000 sssss 101 fffff 0000111", 16);
        }
        public static class Masked extends VLE16FF_V { public Masked() { super(true); } }
    }

    public static class VLE32FF_V extends FaultOnlyFirstLoad {
        public VLE32FF_V() { this(false); }
        protected VLE32FF_V(boolean m) {
            super(m ? "vle32ff.v v1, (t0), v0.t" : "vle32ff.v v1, (t0)", "Fault-only-first 32-bit vector load",
                    m ? "000000 0 10000 sssss 110 fffff 0000111" : "000000 1 10000 sssss 110 fffff 0000111", 32);
        }
        public static class Masked extends VLE32FF_V { public Masked() { super(true); } }
    }

    // --- Mask load ---
    public static class VLM_V extends BasicInstruction {
        public VLM_V() {
            super("vlm.v v1, (t0)", "Unit-stride vector mask load",
                    BasicInstructionFormat.I_FORMAT,
                    "000000 1 01011 sssss 000 fffff 0000111");
        }

        @Override
        public void simulate(ProgramStatement statement) throws SimulationException {
            int[] ops = statement.getOperands();
            int vd = ops[0];
            int baseAddr = RegisterFile.getValue(ops[1]);
            int vl = VectorRegisterFile.getVl();
            int vstart = VectorRegisterFile.getVstart();
            int numBytes = (vl + 7) / 8;
            int startByte = vstart / 8;
            if (startByte >= numBytes) {
                VectorRegisterFile.clearVstart();
                return;
            }
            VectorRegisterFile.saveForBackStep(vd);
            try {
                for (int b = startByte; b < numBytes; b++) {
                    long val = VectorMemoryHelper.readElement(baseAddr + b, 8);
                    VectorRegisterFile.setElement(vd, b, 8, val);
                }
            } catch (AddressErrorException e) {
                throw new SimulationException(statement, e);
            }
            VectorRegisterFile.notifyWrite(vd, 1);
            VectorRegisterFile.clearVstart();
        }
    }

    // --- Strided loads ---
    public static class VLSE8_V extends VectorLoadBase {
        public VLSE8_V() { this(false); }
        protected VLSE8_V(boolean masked) {
            super(masked ? "vlse8.v v1, (t0), t1, v0.t" : "vlse8.v v1, (t0), t1",
                    "Strided 8-bit vector load",
                    masked ? "000010 0 ttttt sssss 000 fffff 0000111" : "000010 1 ttttt sssss 000 fffff 0000111",
                    8, Mode.STRIDED);
        }
        public static class Masked extends VLSE8_V { public Masked() { super(true); } }
    }

    public static class VLSE16_V extends VectorLoadBase {
        public VLSE16_V() { this(false); }
        protected VLSE16_V(boolean masked) {
            super(masked ? "vlse16.v v1, (t0), t1, v0.t" : "vlse16.v v1, (t0), t1",
                    "Strided 16-bit vector load",
                    masked ? "000010 0 ttttt sssss 101 fffff 0000111" : "000010 1 ttttt sssss 101 fffff 0000111",
                    16, Mode.STRIDED);
        }
        public static class Masked extends VLSE16_V { public Masked() { super(true); } }
    }

    public static class VLSE32_V extends VectorLoadBase {
        public VLSE32_V() { this(false); }
        protected VLSE32_V(boolean masked) {
            super(masked ? "vlse32.v v1, (t0), t1, v0.t" : "vlse32.v v1, (t0), t1",
                    "Strided 32-bit vector load",
                    masked ? "000010 0 ttttt sssss 110 fffff 0000111" : "000010 1 ttttt sssss 110 fffff 0000111",
                    32, Mode.STRIDED);
        }
        public static class Masked extends VLSE32_V { public Masked() { super(true); } }
    }

    // --- Indexed unordered loads ---
    public static class VLUXEI8_V extends VectorLoadBase {
        public VLUXEI8_V() { this(false); }
        protected VLUXEI8_V(boolean masked) {
            super(masked ? "vluxei8.v v1, (t0), v2, v0.t" : "vluxei8.v v1, (t0), v2",
                    "Indexed unordered 8-bit-index vector load",
                    masked ? "000001 0 ttttt sssss 000 fffff 0000111" : "000001 1 ttttt sssss 000 fffff 0000111",
                    8, Mode.INDEXED);
        }
        public static class Masked extends VLUXEI8_V { public Masked() { super(true); } }
    }

    public static class VLUXEI16_V extends VectorLoadBase {
        public VLUXEI16_V() { this(false); }
        protected VLUXEI16_V(boolean masked) {
            super(masked ? "vluxei16.v v1, (t0), v2, v0.t" : "vluxei16.v v1, (t0), v2",
                    "Indexed unordered 16-bit-index vector load",
                    masked ? "000001 0 ttttt sssss 101 fffff 0000111" : "000001 1 ttttt sssss 101 fffff 0000111",
                    16, Mode.INDEXED);
        }
        public static class Masked extends VLUXEI16_V { public Masked() { super(true); } }
    }

    public static class VLUXEI32_V extends VectorLoadBase {
        public VLUXEI32_V() { this(false); }
        protected VLUXEI32_V(boolean masked) {
            super(masked ? "vluxei32.v v1, (t0), v2, v0.t" : "vluxei32.v v1, (t0), v2",
                    "Indexed unordered 32-bit-index vector load",
                    masked ? "000001 0 ttttt sssss 110 fffff 0000111" : "000001 1 ttttt sssss 110 fffff 0000111",
                    32, Mode.INDEXED);
        }
        public static class Masked extends VLUXEI32_V { public Masked() { super(true); } }
    }

    // --- Indexed ordered loads ---
    public static class VLOXEI8_V extends VectorLoadBase {
        public VLOXEI8_V() { this(false); }
        protected VLOXEI8_V(boolean masked) {
            super(masked ? "vloxei8.v v1, (t0), v2, v0.t" : "vloxei8.v v1, (t0), v2",
                    "Indexed ordered 8-bit-index vector load",
                    masked ? "000011 0 ttttt sssss 000 fffff 0000111" : "000011 1 ttttt sssss 000 fffff 0000111",
                    8, Mode.INDEXED);
        }
        public static class Masked extends VLOXEI8_V { public Masked() { super(true); } }
    }

    public static class VLOXEI16_V extends VectorLoadBase {
        public VLOXEI16_V() { this(false); }
        protected VLOXEI16_V(boolean masked) {
            super(masked ? "vloxei16.v v1, (t0), v2, v0.t" : "vloxei16.v v1, (t0), v2",
                    "Indexed ordered 16-bit-index vector load",
                    masked ? "000011 0 ttttt sssss 101 fffff 0000111" : "000011 1 ttttt sssss 101 fffff 0000111",
                    16, Mode.INDEXED);
        }
        public static class Masked extends VLOXEI16_V { public Masked() { super(true); } }
    }

    public static class VLOXEI32_V extends VectorLoadBase {
        public VLOXEI32_V() { this(false); }
        protected VLOXEI32_V(boolean masked) {
            super(masked ? "vloxei32.v v1, (t0), v2, v0.t" : "vloxei32.v v1, (t0), v2",
                    "Indexed ordered 32-bit-index vector load",
                    masked ? "000011 0 ttttt sssss 110 fffff 0000111" : "000011 1 ttttt sssss 110 fffff 0000111",
                    32, Mode.INDEXED);
        }
        public static class Masked extends VLOXEI32_V { public Masked() { super(true); } }
    }

    // --- Whole-register loads ---
    public abstract static class WholeRegLoad extends BasicInstruction {
        private final int nRegs;
        private final int eew;

        protected WholeRegLoad(String example, String mask, int nRegs, int eew) {
            super(example, "Whole vector register load (" + nRegs + " regs, e" + eew + ")",
                    BasicInstructionFormat.I_FORMAT, mask);
            this.nRegs = nRegs;
            this.eew = eew;
        }

        @Override
        public void simulate(ProgramStatement statement) throws SimulationException {
            int[] ops = statement.getOperands();
            int vd = ops[0];
            int baseAddr = RegisterFile.getValue(ops[1]);
            int totalElems = nRegs * (VectorRegisterFile.getVlen() / eew);
            int vstart = VectorRegisterFile.getVstart();
            if (vstart >= totalElems) {
                VectorRegisterFile.clearVstart();
                return;
            }
            VectorRegisterFile.saveGroupForBackStep(vd, nRegs);
            int step = eew >>> 3;
            try {
                for (int i = vstart; i < totalElems; i++) {
                    long val = VectorMemoryHelper.readElement(baseAddr + i * step, eew);
                    VectorRegisterFile.setElement(vd, i, eew, val);
                }
            } catch (AddressErrorException e) {
                throw new SimulationException(statement, e);
            }
            VectorRegisterFile.notifyWrite(vd, nRegs);
            VectorRegisterFile.clearVstart();
        }
    }

    public static class VL1RE8_V extends WholeRegLoad {
        public VL1RE8_V() { super("vl1re8.v v1, (t0)", "000000 1 01000 sssss 000 fffff 0000111", 1, 8); }
    }
    public static class VL2RE8_V extends WholeRegLoad {
        public VL2RE8_V() { super("vl2re8.v v2, (t0)", "001000 1 01000 sssss 000 fffff 0000111", 2, 8); }
    }
    public static class VL4RE8_V extends WholeRegLoad {
        public VL4RE8_V() { super("vl4re8.v v4, (t0)", "011000 1 01000 sssss 000 fffff 0000111", 4, 8); }
    }
    public static class VL8RE8_V extends WholeRegLoad {
        public VL8RE8_V() { super("vl8re8.v v8, (t0)", "111000 1 01000 sssss 000 fffff 0000111", 8, 8); }
    }
    public static class VL1RE16_V extends WholeRegLoad {
        public VL1RE16_V() { super("vl1re16.v v1, (t0)", "000000 1 01000 sssss 101 fffff 0000111", 1, 16); }
    }
    public static class VL2RE16_V extends WholeRegLoad {
        public VL2RE16_V() { super("vl2re16.v v2, (t0)", "001000 1 01000 sssss 101 fffff 0000111", 2, 16); }
    }
    public static class VL4RE16_V extends WholeRegLoad {
        public VL4RE16_V() { super("vl4re16.v v4, (t0)", "011000 1 01000 sssss 101 fffff 0000111", 4, 16); }
    }
    public static class VL8RE16_V extends WholeRegLoad {
        public VL8RE16_V() { super("vl8re16.v v8, (t0)", "111000 1 01000 sssss 101 fffff 0000111", 8, 16); }
    }
    public static class VL1RE32_V extends WholeRegLoad {
        public VL1RE32_V() { super("vl1re32.v v1, (t0)", "000000 1 01000 sssss 110 fffff 0000111", 1, 32); }
    }
    public static class VL2RE32_V extends WholeRegLoad {
        public VL2RE32_V() { super("vl2re32.v v2, (t0)", "001000 1 01000 sssss 110 fffff 0000111", 2, 32); }
    }
    public static class VL4RE32_V extends WholeRegLoad {
        public VL4RE32_V() { super("vl4re32.v v4, (t0)", "011000 1 01000 sssss 110 fffff 0000111", 4, 32); }
    }
    public static class VL8RE32_V extends WholeRegLoad {
        public VL8RE32_V() { super("vl8re32.v v8, (t0)", "111000 1 01000 sssss 110 fffff 0000111", 8, 32); }
    }
}
