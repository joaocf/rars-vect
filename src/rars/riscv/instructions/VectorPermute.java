package rars.riscv.instructions;

import rars.ProgramStatement;
import rars.SimulationException;
import rars.riscv.BasicInstruction;
import rars.riscv.BasicInstructionFormat;
import rars.riscv.hardware.FloatingPointRegisterFile;
import rars.riscv.hardware.RegisterFile;
import rars.riscv.hardware.VectorRegisterFile;

/**
 * RVV 1.0 Vector Slide, Gather, Compress, and Whole-Register Move instructions.
 */
public final class VectorPermute {
    private VectorPermute() {
    }

    // --- Slide Up / Down ---
    private static void simulateSlideUp(ProgramStatement statement, boolean isImm) throws SimulationException {
        VectorMemoryHelper.checkValidVtype(statement);
        int[] ops = statement.getOperands();
        int vd = ops[0], vs2 = ops[1];
        long offset = isImm ? (ops[2] & 0x1FL) : Integer.toUnsignedLong(RegisterFile.getValue(ops[2]));
        boolean masked = VectorMemoryHelper.isMasked(statement);
        int vl = VectorRegisterFile.getVl();
        int vstart = VectorRegisterFile.getVstart();
        int sew = VectorRegisterFile.getSew();
        int numRegs = VectorRegisterFile.getNumRegsInGroup();
        VectorRegisterFile.saveGroupForBackStep(vd, numRegs);
        int start = (int) Math.max(vstart, Math.min(offset, vl));
        for (int i = vl - 1; i >= start; i--) {
            if (masked && !VectorRegisterFile.getMaskBit(0, i)) continue;
            long val = VectorRegisterFile.getElementUnsigned(vs2, i - (int) offset, sew);
            VectorRegisterFile.setElement(vd, i, sew, val);
        }
        VectorRegisterFile.notifyWrite(vd, numRegs);
        VectorRegisterFile.clearVstart();
    }

    private static void simulateSlideDown(ProgramStatement statement, boolean isImm) throws SimulationException {
        VectorMemoryHelper.checkValidVtype(statement);
        int[] ops = statement.getOperands();
        int vd = ops[0], vs2 = ops[1];
        long offset = isImm ? (ops[2] & 0x1FL) : Integer.toUnsignedLong(RegisterFile.getValue(ops[2]));
        boolean masked = VectorMemoryHelper.isMasked(statement);
        int vl = VectorRegisterFile.getVl();
        int vlmax = VectorRegisterFile.getVlmax();
        int vstart = VectorRegisterFile.getVstart();
        int sew = VectorRegisterFile.getSew();
        int numRegs = VectorRegisterFile.getNumRegsInGroup();
        VectorRegisterFile.saveGroupForBackStep(vd, numRegs);
        for (int i = vstart; i < vl; i++) {
            if (masked && !VectorRegisterFile.getMaskBit(0, i)) continue;
            long srcIdx = i + offset;
            long val = (srcIdx < vlmax) ? VectorRegisterFile.getElementUnsigned(vs2, (int) srcIdx, sew) : 0;
            VectorRegisterFile.setElement(vd, i, sew, val);
        }
        VectorRegisterFile.notifyWrite(vd, numRegs);
        VectorRegisterFile.clearVstart();
    }

    public static class VSLIDEUP_VX extends BasicInstruction {
        public VSLIDEUP_VX() { this(false); }
        protected VSLIDEUP_VX(boolean m) {
            super(m ? "vslideup.vx v1, v2, t0, v0.t" : "vslideup.vx v1, v2, t0", "Vector slide up (vx)",
                    BasicInstructionFormat.R_FORMAT,
                    m ? "001110 0 sssss ttttt 100 fffff 1010111" : "001110 1 sssss ttttt 100 fffff 1010111");
        }
        @Override public void simulate(ProgramStatement s) throws SimulationException { simulateSlideUp(s, false); }
        public static class Masked extends VSLIDEUP_VX { public Masked() { super(true); } }
    }

    public static class VSLIDEUP_VI extends BasicInstruction {
        public VSLIDEUP_VI() { this(false); }
        protected VSLIDEUP_VI(boolean m) {
            super(m ? "vslideup.vi v1, v2, 1, v0.t" : "vslideup.vi v1, v2, 1", "Vector slide up (vi)",
                    BasicInstructionFormat.I_FORMAT,
                    m ? "001110 0 sssss ttttt 011 fffff 1010111" : "001110 1 sssss ttttt 011 fffff 1010111");
        }
        @Override public void simulate(ProgramStatement s) throws SimulationException { simulateSlideUp(s, true); }
        public static class Masked extends VSLIDEUP_VI { public Masked() { super(true); } }
    }

    public static class VSLIDEDOWN_VX extends BasicInstruction {
        public VSLIDEDOWN_VX() { this(false); }
        protected VSLIDEDOWN_VX(boolean m) {
            super(m ? "vslidedown.vx v1, v2, t0, v0.t" : "vslidedown.vx v1, v2, t0", "Vector slide down (vx)",
                    BasicInstructionFormat.R_FORMAT,
                    m ? "001111 0 sssss ttttt 100 fffff 1010111" : "001111 1 sssss ttttt 100 fffff 1010111");
        }
        @Override public void simulate(ProgramStatement s) throws SimulationException { simulateSlideDown(s, false); }
        public static class Masked extends VSLIDEDOWN_VX { public Masked() { super(true); } }
    }

    public static class VSLIDEDOWN_VI extends BasicInstruction {
        public VSLIDEDOWN_VI() { this(false); }
        protected VSLIDEDOWN_VI(boolean m) {
            super(m ? "vslidedown.vi v1, v2, 1, v0.t" : "vslidedown.vi v1, v2, 1", "Vector slide down (vi)",
                    BasicInstructionFormat.I_FORMAT,
                    m ? "001111 0 sssss ttttt 011 fffff 1010111" : "001111 1 sssss ttttt 011 fffff 1010111");
        }
        @Override public void simulate(ProgramStatement s) throws SimulationException { simulateSlideDown(s, true); }
        public static class Masked extends VSLIDEDOWN_VI { public Masked() { super(true); } }
    }

    // --- Slide1Up / Slide1Down (integer and FP) ---
    private static void simulateSlide1Up(ProgramStatement statement, long fillVal) throws SimulationException {
        VectorMemoryHelper.checkValidVtype(statement);
        int[] ops = statement.getOperands();
        int vd = ops[0], vs2 = ops[1];
        boolean masked = VectorMemoryHelper.isMasked(statement);
        int vl = VectorRegisterFile.getVl();
        int vstart = VectorRegisterFile.getVstart();
        if (vstart >= vl) { VectorRegisterFile.clearVstart(); return; }
        int sew = VectorRegisterFile.getSew();
        int numRegs = VectorRegisterFile.getNumRegsInGroup();
        VectorRegisterFile.saveGroupForBackStep(vd, numRegs);
        for (int i = vl - 1; i >= vstart; i--) {
            if (masked && !VectorRegisterFile.getMaskBit(0, i)) continue;
            long val = (i == 0) ? fillVal : VectorRegisterFile.getElementUnsigned(vs2, i - 1, sew);
            VectorRegisterFile.setElement(vd, i, sew, val);
        }
        VectorRegisterFile.notifyWrite(vd, numRegs);
        VectorRegisterFile.clearVstart();
    }

    private static void simulateSlide1Down(ProgramStatement statement, long fillVal) throws SimulationException {
        VectorMemoryHelper.checkValidVtype(statement);
        int[] ops = statement.getOperands();
        int vd = ops[0], vs2 = ops[1];
        boolean masked = VectorMemoryHelper.isMasked(statement);
        int vl = VectorRegisterFile.getVl();
        int vstart = VectorRegisterFile.getVstart();
        if (vstart >= vl) { VectorRegisterFile.clearVstart(); return; }
        int sew = VectorRegisterFile.getSew();
        int numRegs = VectorRegisterFile.getNumRegsInGroup();
        VectorRegisterFile.saveGroupForBackStep(vd, numRegs);
        for (int i = vstart; i < vl; i++) {
            if (masked && !VectorRegisterFile.getMaskBit(0, i)) continue;
            long val = (i == vl - 1) ? fillVal : VectorRegisterFile.getElementUnsigned(vs2, i + 1, sew);
            VectorRegisterFile.setElement(vd, i, sew, val);
        }
        VectorRegisterFile.notifyWrite(vd, numRegs);
        VectorRegisterFile.clearVstart();
    }

    public static class VSLIDE1UP_VX extends BasicInstruction {
        public VSLIDE1UP_VX() { this(false); }
        protected VSLIDE1UP_VX(boolean m) {
            super(m ? "vslide1up.vx v1, v2, t0, v0.t" : "vslide1up.vx v1, v2, t0", "Vector slide-by-1 up (vx)",
                    BasicInstructionFormat.R_FORMAT,
                    m ? "001110 0 sssss ttttt 110 fffff 1010111" : "001110 1 sssss ttttt 110 fffff 1010111");
        }
        @Override public void simulate(ProgramStatement s) throws SimulationException {
            simulateSlide1Up(s, RegisterFile.getValue(s.getOperands()[2]));
        }
        public static class Masked extends VSLIDE1UP_VX { public Masked() { super(true); } }
    }

    public static class VSLIDE1DOWN_VX extends BasicInstruction {
        public VSLIDE1DOWN_VX() { this(false); }
        protected VSLIDE1DOWN_VX(boolean m) {
            super(m ? "vslide1down.vx v1, v2, t0, v0.t" : "vslide1down.vx v1, v2, t0", "Vector slide-by-1 down (vx)",
                    BasicInstructionFormat.R_FORMAT,
                    m ? "001111 0 sssss ttttt 110 fffff 1010111" : "001111 1 sssss ttttt 110 fffff 1010111");
        }
        @Override public void simulate(ProgramStatement s) throws SimulationException {
            simulateSlide1Down(s, RegisterFile.getValue(s.getOperands()[2]));
        }
        public static class Masked extends VSLIDE1DOWN_VX { public Masked() { super(true); } }
    }

    public static class VFSLIDE1UP_VF extends BasicInstruction {
        public VFSLIDE1UP_VF() { this(false); }
        protected VFSLIDE1UP_VF(boolean m) {
            super(m ? "vfslide1up.vf v1, v2, f0, v0.t" : "vfslide1up.vf v1, v2, f0", "Vector FP slide-by-1 up (vf)",
                    BasicInstructionFormat.R_FORMAT,
                    m ? "001110 0 sssss ttttt 101 fffff 1010111" : "001110 1 sssss ttttt 101 fffff 1010111");
        }
        @Override public void simulate(ProgramStatement s) throws SimulationException {
            simulateSlide1Up(s, FloatingPointRegisterFile.getValue(s.getOperands()[2]) & 0xFFFFFFFFL);
        }
        public static class Masked extends VFSLIDE1UP_VF { public Masked() { super(true); } }
    }

    public static class VFSLIDE1DOWN_VF extends BasicInstruction {
        public VFSLIDE1DOWN_VF() { this(false); }
        protected VFSLIDE1DOWN_VF(boolean m) {
            super(m ? "vfslide1down.vf v1, v2, f0, v0.t" : "vfslide1down.vf v1, v2, f0", "Vector FP slide-by-1 down (vf)",
                    BasicInstructionFormat.R_FORMAT,
                    m ? "001111 0 sssss ttttt 101 fffff 1010111" : "001111 1 sssss ttttt 101 fffff 1010111");
        }
        @Override public void simulate(ProgramStatement s) throws SimulationException {
            simulateSlide1Down(s, FloatingPointRegisterFile.getValue(s.getOperands()[2]) & 0xFFFFFFFFL);
        }
        public static class Masked extends VFSLIDE1DOWN_VF { public Masked() { super(true); } }
    }

    // --- Gather ---
    private static void simulateGather(ProgramStatement statement, VectorArithBase.SrcType srcType, int idxSew) throws SimulationException {
        VectorMemoryHelper.checkValidVtype(statement);
        int[] ops = statement.getOperands();
        int vd = ops[0], vs2 = ops[1], src1 = ops[2];
        boolean masked = VectorMemoryHelper.isMasked(statement);
        int vl = VectorRegisterFile.getVl();
        int vlmax = VectorRegisterFile.getVlmax();
        int vstart = VectorRegisterFile.getVstart();
        if (vstart >= vl) { VectorRegisterFile.clearVstart(); return; }
        int sew = VectorRegisterFile.getSew();
        int numRegs = VectorRegisterFile.getNumRegsInGroup();
        VectorRegisterFile.saveGroupForBackStep(vd, numRegs);

        long scalarIdx = (srcType == VectorArithBase.SrcType.VX) ? Integer.toUnsignedLong(RegisterFile.getValue(src1))
                : (srcType == VectorArithBase.SrcType.VI) ? (src1 & 0x1FL) : 0;

        for (int i = vstart; i < vl; i++) {
            if (masked && !VectorRegisterFile.getMaskBit(0, i)) continue;
            long idx = (srcType == VectorArithBase.SrcType.VV)
                    ? VectorRegisterFile.getElementUnsigned(src1, i, idxSew)
                    : scalarIdx;
            long val = (idx < vlmax) ? VectorRegisterFile.getElementUnsigned(vs2, (int) idx, sew) : 0;
            VectorRegisterFile.setElement(vd, i, sew, val);
        }
        VectorRegisterFile.notifyWrite(vd, numRegs);
        VectorRegisterFile.clearVstart();
    }

    public static class VRGATHER_VV extends BasicInstruction {
        public VRGATHER_VV() { this(false); }
        protected VRGATHER_VV(boolean m) {
            super(m ? "vrgather.vv v1, v2, v3, v0.t" : "vrgather.vv v1, v2, v3", "Vector register gather (vv)",
                    BasicInstructionFormat.R_FORMAT,
                    m ? "001100 0 sssss ttttt 000 fffff 1010111" : "001100 1 sssss ttttt 000 fffff 1010111");
        }
        @Override public void simulate(ProgramStatement s) throws SimulationException {
            simulateGather(s, VectorArithBase.SrcType.VV, VectorRegisterFile.getSew());
        }
        public static class Masked extends VRGATHER_VV { public Masked() { super(true); } }
    }

    public static class VRGATHER_VX extends BasicInstruction {
        public VRGATHER_VX() { this(false); }
        protected VRGATHER_VX(boolean m) {
            super(m ? "vrgather.vx v1, v2, t0, v0.t" : "vrgather.vx v1, v2, t0", "Vector register gather (vx)",
                    BasicInstructionFormat.R_FORMAT,
                    m ? "001100 0 sssss ttttt 100 fffff 1010111" : "001100 1 sssss ttttt 100 fffff 1010111");
        }
        @Override public void simulate(ProgramStatement s) throws SimulationException {
            simulateGather(s, VectorArithBase.SrcType.VX, 32);
        }
        public static class Masked extends VRGATHER_VX { public Masked() { super(true); } }
    }

    public static class VRGATHER_VI extends BasicInstruction {
        public VRGATHER_VI() { this(false); }
        protected VRGATHER_VI(boolean m) {
            super(m ? "vrgather.vi v1, v2, 1, v0.t" : "vrgather.vi v1, v2, 1", "Vector register gather (vi)",
                    BasicInstructionFormat.I_FORMAT,
                    m ? "001100 0 sssss ttttt 011 fffff 1010111" : "001100 1 sssss ttttt 011 fffff 1010111");
        }
        @Override public void simulate(ProgramStatement s) throws SimulationException {
            simulateGather(s, VectorArithBase.SrcType.VI, 32);
        }
        public static class Masked extends VRGATHER_VI { public Masked() { super(true); } }
    }

    public static class VRGATHEREI16_VV extends BasicInstruction {
        public VRGATHEREI16_VV() { this(false); }
        protected VRGATHEREI16_VV(boolean m) {
            super(m ? "vrgatherei16.vv v1, v2, v3, v0.t" : "vrgatherei16.vv v1, v2, v3", "Vector register gather 16-bit index (vv)",
                    BasicInstructionFormat.R_FORMAT,
                    m ? "001110 0 sssss ttttt 000 fffff 1010111" : "001110 1 sssss ttttt 000 fffff 1010111");
        }
        @Override public void simulate(ProgramStatement s) throws SimulationException {
            simulateGather(s, VectorArithBase.SrcType.VV, 16);
        }
        public static class Masked extends VRGATHEREI16_VV { public Masked() { super(true); } }
    }

    // --- Compress ---
    public static class VCOMPRESS_VM extends BasicInstruction {
        public VCOMPRESS_VM() {
            super("vcompress.vm v1, v2, v3", "Vector compress under mask",
                    BasicInstructionFormat.R_FORMAT,
                    "010111 1 sssss ttttt 010 fffff 1010111");
        }
        @Override public void simulate(ProgramStatement statement) throws SimulationException {
            VectorMemoryHelper.checkValidVtype(statement);
            int[] ops = statement.getOperands();
            int vd = ops[0], vs2 = ops[1], vs1 = ops[2];
            int vl = VectorRegisterFile.getVl();
            int sew = VectorRegisterFile.getSew();
            int numRegs = VectorRegisterFile.getNumRegsInGroup();
            VectorRegisterFile.saveGroupForBackStep(vd, numRegs);
            int dstIdx = 0;
            for (int i = 0; i < vl; i++) {
                if (VectorRegisterFile.getMaskBit(vs1, i)) {
                    long val = VectorRegisterFile.getElementUnsigned(vs2, i, sew);
                    VectorRegisterFile.setElement(vd, dstIdx++, sew, val);
                }
            }
            VectorRegisterFile.notifyWrite(vd, numRegs);
            VectorRegisterFile.clearVstart();
        }
    }

    // --- Whole-register moves ---
    public abstract static class WholeRegMove extends BasicInstruction {
        private final int nRegs;
        protected WholeRegMove(String example, String mask, int nRegs) {
            super(example, "Whole vector register move (" + nRegs + " regs)", BasicInstructionFormat.R_FORMAT, mask);
            this.nRegs = nRegs;
        }
        @Override public void simulate(ProgramStatement statement) throws SimulationException {
            int[] ops = statement.getOperands();
            int vd = ops[0], vs2 = ops[1];
            VectorRegisterFile.saveGroupForBackStep(vd, nRegs);
            for (int r = 0; r < nRegs; r++) {
                VectorRegisterFile.getRegister(vd + r).setBytes(VectorRegisterFile.getRegister(vs2 + r).getBytesNoNotify());
            }
            VectorRegisterFile.clearVstart();
        }
    }

    public static class VMV1R_V extends WholeRegMove {
        public VMV1R_V() { super("vmv1r.v v1, v2", "100111 1 sssss 00000 011 fffff 1010111", 1); }
    }
    public static class VMV2R_V extends WholeRegMove {
        public VMV2R_V() { super("vmv2r.v v2, v4", "100111 1 sssss 00001 011 fffff 1010111", 2); }
    }
    public static class VMV4R_V extends WholeRegMove {
        public VMV4R_V() { super("vmv4r.v v4, v8", "100111 1 sssss 00011 011 fffff 1010111", 4); }
    }
    public static class VMV8R_V extends WholeRegMove {
        public VMV8R_V() { super("vmv8r.v v8, v16", "100111 1 sssss 00111 011 fffff 1010111", 8); }
    }
}
