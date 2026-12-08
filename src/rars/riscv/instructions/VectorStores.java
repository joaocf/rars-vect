package rars.riscv.instructions;

import rars.ProgramStatement;
import rars.SimulationException;
import rars.riscv.BasicInstruction;
import rars.riscv.BasicInstructionFormat;
import rars.riscv.hardware.AddressErrorException;
import rars.riscv.hardware.RegisterFile;
import rars.riscv.hardware.VectorRegisterFile;

/**
 * RVV 1.0 Vector Store instructions (Zve32x: e8, e16, e32).
 */
public final class VectorStores {
    private VectorStores() {
    }

    // --- Unit-stride stores ---
    public static class VSE8_V extends VectorStoreBase {
        public VSE8_V() { this(false); }
        protected VSE8_V(boolean masked) {
            super(masked ? "vse8.v v1, (t0), v0.t" : "vse8.v v1, (t0)",
                    "Unit-stride 8-bit vector store",
                    masked ? "000000 0 00000 sssss 000 fffff 0100111" : "000000 1 00000 sssss 000 fffff 0100111",
                    8, VectorLoadBase.Mode.UNIT_STRIDE);
        }
        public static class Masked extends VSE8_V { public Masked() { super(true); } }
    }

    public static class VSE16_V extends VectorStoreBase {
        public VSE16_V() { this(false); }
        protected VSE16_V(boolean masked) {
            super(masked ? "vse16.v v1, (t0), v0.t" : "vse16.v v1, (t0)",
                    "Unit-stride 16-bit vector store",
                    masked ? "000000 0 00000 sssss 101 fffff 0100111" : "000000 1 00000 sssss 101 fffff 0100111",
                    16, VectorLoadBase.Mode.UNIT_STRIDE);
        }
        public static class Masked extends VSE16_V { public Masked() { super(true); } }
    }

    public static class VSE32_V extends VectorStoreBase {
        public VSE32_V() { this(false); }
        protected VSE32_V(boolean masked) {
            super(masked ? "vse32.v v1, (t0), v0.t" : "vse32.v v1, (t0)",
                    "Unit-stride 32-bit vector store",
                    masked ? "000000 0 00000 sssss 110 fffff 0100111" : "000000 1 00000 sssss 110 fffff 0100111",
                    32, VectorLoadBase.Mode.UNIT_STRIDE);
        }
        public static class Masked extends VSE32_V { public Masked() { super(true); } }
    }

    // --- Mask store ---
    public static class VSM_V extends BasicInstruction {
        public VSM_V() {
            super("vsm.v v1, (t0)", "Unit-stride vector mask store",
                    BasicInstructionFormat.S_FORMAT,
                    "000000 1 01011 sssss 000 fffff 0100111");
        }

        @Override
        public void simulate(ProgramStatement statement) throws SimulationException {
            int[] ops = statement.getOperands();
            int vs3 = ops[0];
            int baseAddr = RegisterFile.getValue(ops[1]);
            int vl = VectorRegisterFile.getVl();
            int vstart = VectorRegisterFile.getVstart();
            int numBytes = (vl + 7) / 8;
            int startByte = vstart / 8;
            if (startByte >= numBytes) {
                VectorRegisterFile.clearVstart();
                return;
            }
            try {
                for (int b = startByte; b < numBytes; b++) {
                    long val = VectorRegisterFile.getElementUnsigned(vs3, b, 8);
                    VectorMemoryHelper.writeElement(baseAddr + b, 8, val);
                }
            } catch (AddressErrorException e) {
                throw new SimulationException(statement, e);
            }
            VectorRegisterFile.clearVstart();
        }
    }

    // --- Strided stores ---
    public static class VSSE8_V extends VectorStoreBase {
        public VSSE8_V() { this(false); }
        protected VSSE8_V(boolean masked) {
            super(masked ? "vsse8.v v1, (t0), t1, v0.t" : "vsse8.v v1, (t0), t1",
                    "Strided 8-bit vector store",
                    masked ? "000010 0 ttttt sssss 000 fffff 0100111" : "000010 1 ttttt sssss 000 fffff 0100111",
                    8, VectorLoadBase.Mode.STRIDED);
        }
        public static class Masked extends VSSE8_V { public Masked() { super(true); } }
    }

    public static class VSSE16_V extends VectorStoreBase {
        public VSSE16_V() { this(false); }
        protected VSSE16_V(boolean masked) {
            super(masked ? "vsse16.v v1, (t0), t1, v0.t" : "vsse16.v v1, (t0), t1",
                    "Strided 16-bit vector store",
                    masked ? "000010 0 ttttt sssss 101 fffff 0100111" : "000010 1 ttttt sssss 101 fffff 0100111",
                    16, VectorLoadBase.Mode.STRIDED);
        }
        public static class Masked extends VSSE16_V { public Masked() { super(true); } }
    }

    public static class VSSE32_V extends VectorStoreBase {
        public VSSE32_V() { this(false); }
        protected VSSE32_V(boolean masked) {
            super(masked ? "vsse32.v v1, (t0), t1, v0.t" : "vsse32.v v1, (t0), t1",
                    "Strided 32-bit vector store",
                    masked ? "000010 0 ttttt sssss 110 fffff 0100111" : "000010 1 ttttt sssss 110 fffff 0100111",
                    32, VectorLoadBase.Mode.STRIDED);
        }
        public static class Masked extends VSSE32_V { public Masked() { super(true); } }
    }

    // --- Indexed unordered stores ---
    public static class VSUXEI8_V extends VectorStoreBase {
        public VSUXEI8_V() { this(false); }
        protected VSUXEI8_V(boolean masked) {
            super(masked ? "vsuxei8.v v1, (t0), v2, v0.t" : "vsuxei8.v v1, (t0), v2",
                    "Indexed unordered 8-bit-index vector store",
                    masked ? "000001 0 ttttt sssss 000 fffff 0100111" : "000001 1 ttttt sssss 000 fffff 0100111",
                    8, VectorLoadBase.Mode.INDEXED);
        }
        public static class Masked extends VSUXEI8_V { public Masked() { super(true); } }
    }

    public static class VSUXEI16_V extends VectorStoreBase {
        public VSUXEI16_V() { this(false); }
        protected VSUXEI16_V(boolean masked) {
            super(masked ? "vsuxei16.v v1, (t0), v2, v0.t" : "vsuxei16.v v1, (t0), v2",
                    "Indexed unordered 16-bit-index vector store",
                    masked ? "000001 0 ttttt sssss 101 fffff 0100111" : "000001 1 ttttt sssss 101 fffff 0100111",
                    16, VectorLoadBase.Mode.INDEXED);
        }
        public static class Masked extends VSUXEI16_V { public Masked() { super(true); } }
    }

    public static class VSUXEI32_V extends VectorStoreBase {
        public VSUXEI32_V() { this(false); }
        protected VSUXEI32_V(boolean masked) {
            super(masked ? "vsuxei32.v v1, (t0), v2, v0.t" : "vsuxei32.v v1, (t0), v2",
                    "Indexed unordered 32-bit-index vector store",
                    masked ? "000001 0 ttttt sssss 110 fffff 0100111" : "000001 1 ttttt sssss 110 fffff 0100111",
                    32, VectorLoadBase.Mode.INDEXED);
        }
        public static class Masked extends VSUXEI32_V { public Masked() { super(true); } }
    }

    // --- Indexed ordered stores ---
    public static class VSOXEI8_V extends VectorStoreBase {
        public VSOXEI8_V() { this(false); }
        protected VSOXEI8_V(boolean masked) {
            super(masked ? "vsoxei8.v v1, (t0), v2, v0.t" : "vsoxei8.v v1, (t0), v2",
                    "Indexed ordered 8-bit-index vector store",
                    masked ? "000011 0 ttttt sssss 000 fffff 0100111" : "000011 1 ttttt sssss 000 fffff 0100111",
                    8, VectorLoadBase.Mode.INDEXED);
        }
        public static class Masked extends VSOXEI8_V { public Masked() { super(true); } }
    }

    public static class VSOXEI16_V extends VectorStoreBase {
        public VSOXEI16_V() { this(false); }
        protected VSOXEI16_V(boolean masked) {
            super(masked ? "vsoxei16.v v1, (t0), v2, v0.t" : "vsoxei16.v v1, (t0), v2",
                    "Indexed ordered 16-bit-index vector store",
                    masked ? "000011 0 ttttt sssss 101 fffff 0100111" : "000011 1 ttttt sssss 101 fffff 0100111",
                    16, VectorLoadBase.Mode.INDEXED);
        }
        public static class Masked extends VSOXEI16_V { public Masked() { super(true); } }
    }

    public static class VSOXEI32_V extends VectorStoreBase {
        public VSOXEI32_V() { this(false); }
        protected VSOXEI32_V(boolean masked) {
            super(masked ? "vsoxei32.v v1, (t0), v2, v0.t" : "vsoxei32.v v1, (t0), v2",
                    "Indexed ordered 32-bit-index vector store",
                    masked ? "000011 0 ttttt sssss 110 fffff 0100111" : "000011 1 ttttt sssss 110 fffff 0100111",
                    32, VectorLoadBase.Mode.INDEXED);
        }
        public static class Masked extends VSOXEI32_V { public Masked() { super(true); } }
    }

    // --- Whole-register stores ---
    public abstract static class WholeRegStore extends BasicInstruction {
        private final int nRegs;

        protected WholeRegStore(String example, String mask, int nRegs) {
            super(example, "Whole vector register store (" + nRegs + " regs)",
                    BasicInstructionFormat.S_FORMAT, mask);
            this.nRegs = nRegs;
        }

        @Override
        public void simulate(ProgramStatement statement) throws SimulationException {
            int[] ops = statement.getOperands();
            int vs3 = ops[0];
            int baseAddr = RegisterFile.getValue(ops[1]);
            int totalBytes = nRegs * VectorRegisterFile.getVlenBytes();
            int vstart = VectorRegisterFile.getVstart();
            if (vstart >= totalBytes) {
                VectorRegisterFile.clearVstart();
                return;
            }
            try {
                for (int i = vstart; i < totalBytes; i++) {
                    long val = VectorRegisterFile.getElementUnsigned(vs3, i, 8);
                    VectorMemoryHelper.writeElement(baseAddr + i, 8, val);
                }
            } catch (AddressErrorException e) {
                throw new SimulationException(statement, e);
            }
            VectorRegisterFile.clearVstart();
        }
    }

    public static class VS1R_V extends WholeRegStore {
        public VS1R_V() { super("vs1r.v v1, (t0)", "000000 1 01000 sssss 000 fffff 0100111", 1); }
    }
    public static class VS2R_V extends WholeRegStore {
        public VS2R_V() { super("vs2r.v v2, (t0)", "001000 1 01000 sssss 000 fffff 0100111", 2); }
    }
    public static class VS4R_V extends WholeRegStore {
        public VS4R_V() { super("vs4r.v v4, (t0)", "011000 1 01000 sssss 000 fffff 0100111", 4); }
    }
    public static class VS8R_V extends WholeRegStore {
        public VS8R_V() { super("vs8r.v v8, (t0)", "111000 1 01000 sssss 000 fffff 0100111", 8); }
    }
}
