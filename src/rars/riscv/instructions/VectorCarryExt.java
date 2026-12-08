package rars.riscv.instructions;

import rars.ProgramStatement;
import rars.SimulationException;
import rars.riscv.BasicInstruction;
import rars.riscv.BasicInstructionFormat;
import rars.riscv.hardware.RegisterFile;
import rars.riscv.hardware.VectorRegisterFile;

/**
 * RVV 1.0 Vector Carry/Borrow (vadc, vmadc, vsbc, vmsbc) and Integer Extension (vzext, vsext) instructions.
 */
public final class VectorCarryExt {
    private VectorCarryExt() {
    }

    // --- Carry / Borrow ---
    public abstract static class CarryBorrow extends BasicInstruction {
        private final VectorArithBase.SrcType srcType;
        private final boolean isSub;
        private final boolean isMaskOut;
        private final boolean hasCarryIn;

        protected CarryBorrow(String example, String desc, String mask,
                              VectorArithBase.SrcType srcType, boolean isSub, boolean isMaskOut, boolean hasCarryIn) {
            super(example, desc, srcType == VectorArithBase.SrcType.VI ? BasicInstructionFormat.I_FORMAT : BasicInstructionFormat.R_FORMAT, mask);
            this.srcType = srcType;
            this.isSub = isSub;
            this.isMaskOut = isMaskOut;
            this.hasCarryIn = hasCarryIn;
        }

        @Override
        public void simulate(ProgramStatement statement) throws SimulationException {
            VectorMemoryHelper.checkValidVtype(statement);
            int[] ops = statement.getOperands();
            if (hasCarryIn && ops.length > 3 && ops[3] != 0) {
                throw new SimulationException(statement, "Carry-in register must be v0");
            }
            int vd = ops[0], vs2 = ops[1], src1 = ops[2];
            int vl = VectorRegisterFile.getVl();
            int vstart = VectorRegisterFile.getVstart();
            if (vstart >= vl) { VectorRegisterFile.clearVstart(); return; }
            int sew = VectorRegisterFile.getSew();
            int numRegs = isMaskOut ? 1 : VectorRegisterFile.getNumRegsInGroup();
            VectorRegisterFile.saveGroupForBackStep(vd, numRegs);

            long scalar = (srcType == VectorArithBase.SrcType.VX)
                    ? VectorArithBase.maskSew(RegisterFile.getValue(src1), sew)
                    : (srcType == VectorArithBase.SrcType.VI)
                    ? VectorArithBase.maskSew((src1 << 27) >> 27, sew) : 0;
            long sewMask = (1L << sew) - 1;

            for (int i = vstart; i < vl; i++) {
                long a = VectorRegisterFile.getElementUnsigned(vs2, i, sew);
                long b = (srcType == VectorArithBase.SrcType.VV)
                        ? VectorRegisterFile.getElementUnsigned(src1, i, sew) : scalar;
                long c = (hasCarryIn && VectorRegisterFile.getMaskBit(0, i)) ? 1L : 0L;
                if (isSub) {
                    long diff = a - b - c;
                    if (isMaskOut) {
                        VectorRegisterFile.setMaskBit(vd, i, a < b + c);
                    } else {
                        VectorRegisterFile.setElement(vd, i, sew, diff & sewMask);
                    }
                } else {
                    long sum = a + b + c;
                    if (isMaskOut) {
                        VectorRegisterFile.setMaskBit(vd, i, (sum >>> sew) != 0);
                    } else {
                        VectorRegisterFile.setElement(vd, i, sew, sum & sewMask);
                    }
                }
            }
            VectorRegisterFile.notifyWrite(vd, numRegs);
            VectorRegisterFile.clearVstart();
        }
    }

    public static class VADC_VVM extends CarryBorrow {
        public VADC_VVM() { super("vadc.vvm v1, v2, v3, v0", "Vector add-with-carry (vvm)", "010000 0 sssss ttttt 000 fffff 1010111", VectorArithBase.SrcType.VV, false, false, true); }
    }
    public static class VADC_VXM extends CarryBorrow {
        public VADC_VXM() { super("vadc.vxm v1, v2, t0, v0", "Vector add-with-carry (vxm)", "010000 0 sssss ttttt 100 fffff 1010111", VectorArithBase.SrcType.VX, false, false, true); }
    }
    public static class VADC_VIM extends CarryBorrow {
        public VADC_VIM() { super("vadc.vim v1, v2, -1, v0", "Vector add-with-carry (vim)", "010000 0 sssss ttttt 011 fffff 1010111", VectorArithBase.SrcType.VI, false, false, true); }
    }
    public static class VMADC_VVM extends CarryBorrow {
        public VMADC_VVM() { super("vmadc.vvm v1, v2, v3, v0", "Vector carry-out with carry-in (vvm)", "010001 0 sssss ttttt 000 fffff 1010111", VectorArithBase.SrcType.VV, false, true, true); }
    }
    public static class VMADC_VXM extends CarryBorrow {
        public VMADC_VXM() { super("vmadc.vxm v1, v2, t0, v0", "Vector carry-out with carry-in (vxm)", "010001 0 sssss ttttt 100 fffff 1010111", VectorArithBase.SrcType.VX, false, true, true); }
    }
    public static class VMADC_VIM extends CarryBorrow {
        public VMADC_VIM() { super("vmadc.vim v1, v2, -1, v0", "Vector carry-out with carry-in (vim)", "010001 0 sssss ttttt 011 fffff 1010111", VectorArithBase.SrcType.VI, false, true, true); }
    }
    public static class VMADC_VV extends CarryBorrow {
        public VMADC_VV() { super("vmadc.vv v1, v2, v3", "Vector carry-out (vv)", "010001 1 sssss ttttt 000 fffff 1010111", VectorArithBase.SrcType.VV, false, true, false); }
    }
    public static class VMADC_VX extends CarryBorrow {
        public VMADC_VX() { super("vmadc.vx v1, v2, t0", "Vector carry-out (vx)", "010001 1 sssss ttttt 100 fffff 1010111", VectorArithBase.SrcType.VX, false, true, false); }
    }
    public static class VMADC_VI extends CarryBorrow {
        public VMADC_VI() { super("vmadc.vi v1, v2, -1", "Vector carry-out (vi)", "010001 1 sssss ttttt 011 fffff 1010111", VectorArithBase.SrcType.VI, false, true, false); }
    }
    public static class VSBC_VVM extends CarryBorrow {
        public VSBC_VVM() { super("vsbc.vvm v1, v2, v3, v0", "Vector subtract-with-borrow (vvm)", "010010 0 sssss ttttt 000 fffff 1010111", VectorArithBase.SrcType.VV, true, false, true); }
    }
    public static class VSBC_VXM extends CarryBorrow {
        public VSBC_VXM() { super("vsbc.vxm v1, v2, t0, v0", "Vector subtract-with-borrow (vxm)", "010010 0 sssss ttttt 100 fffff 1010111", VectorArithBase.SrcType.VX, true, false, true); }
    }
    public static class VMSBC_VVM extends CarryBorrow {
        public VMSBC_VVM() { super("vmsbc.vvm v1, v2, v3, v0", "Vector borrow-out with borrow-in (vvm)", "010011 0 sssss ttttt 000 fffff 1010111", VectorArithBase.SrcType.VV, true, true, true); }
    }
    public static class VMSBC_VXM extends CarryBorrow {
        public VMSBC_VXM() { super("vmsbc.vxm v1, v2, t0, v0", "Vector borrow-out with borrow-in (vxm)", "010011 0 sssss ttttt 100 fffff 1010111", VectorArithBase.SrcType.VX, true, true, true); }
    }
    public static class VMSBC_VV extends CarryBorrow {
        public VMSBC_VV() { super("vmsbc.vv v1, v2, v3", "Vector borrow-out (vv)", "010011 1 sssss ttttt 000 fffff 1010111", VectorArithBase.SrcType.VV, true, true, false); }
    }
    public static class VMSBC_VX extends CarryBorrow {
        public VMSBC_VX() { super("vmsbc.vx v1, v2, t0", "Vector borrow-out (vx)", "010011 1 sssss ttttt 100 fffff 1010111", VectorArithBase.SrcType.VX, true, true, false); }
    }

    // --- Integer Zero / Sign Extension ---
    public abstract static class IntExt extends BasicInstruction {
        private final int factor;
        private final boolean isSigned;

        protected IntExt(String example, String desc, String mask, int factor, boolean isSigned) {
            super(example, desc, BasicInstructionFormat.R_FORMAT, mask);
            this.factor = factor;
            this.isSigned = isSigned;
        }

        @Override
        public void simulate(ProgramStatement statement) throws SimulationException {
            VectorMemoryHelper.checkValidVtype(statement);
            int sew = VectorRegisterFile.getSew();
            int srcSew = sew / factor;
            if (srcSew < 8) {
                throw new SimulationException(statement, "Vector extension requires SEW / " + factor + " >= 8");
            }
            int[] ops = statement.getOperands();
            int vd = ops[0], vs2 = ops[1];
            boolean masked = VectorMemoryHelper.isMasked(statement);
            int vl = VectorRegisterFile.getVl();
            int vstart = VectorRegisterFile.getVstart();
            if (vstart >= vl) { VectorRegisterFile.clearVstart(); return; }
            int numRegs = VectorRegisterFile.getNumRegsInGroup();
            VectorRegisterFile.saveGroupForBackStep(vd, numRegs);

            for (int i = vstart; i < vl; i++) {
                if (masked && !VectorRegisterFile.getMaskBit(0, i)) continue;
                long val = isSigned ? VectorRegisterFile.getElementSigned(vs2, i, srcSew)
                        : VectorRegisterFile.getElementUnsigned(vs2, i, srcSew);
                VectorRegisterFile.setElement(vd, i, sew, val);
            }
            VectorRegisterFile.notifyWrite(vd, numRegs);
            VectorRegisterFile.clearVstart();
        }
    }

    public static class VZEXT_VF2 extends IntExt {
        public VZEXT_VF2() { this(false); }
        protected VZEXT_VF2(boolean m) {
            super(m ? "vzext.vf2 v1, v2, v0.t" : "vzext.vf2 v1, v2", "Vector zero-extend vf2",
                    m ? "010010 0 sssss 00110 010 fffff 1010111" : "010010 1 sssss 00110 010 fffff 1010111", 2, false);
        }
        public static class Masked extends VZEXT_VF2 { public Masked() { super(true); } }
    }

    public static class VSEXT_VF2 extends IntExt {
        public VSEXT_VF2() { this(false); }
        protected VSEXT_VF2(boolean m) {
            super(m ? "vsext.vf2 v1, v2, v0.t" : "vsext.vf2 v1, v2", "Vector sign-extend vf2",
                    m ? "010010 0 sssss 00111 010 fffff 1010111" : "010010 1 sssss 00111 010 fffff 1010111", 2, true);
        }
        public static class Masked extends VSEXT_VF2 { public Masked() { super(true); } }
    }

    public static class VZEXT_VF4 extends IntExt {
        public VZEXT_VF4() { this(false); }
        protected VZEXT_VF4(boolean m) {
            super(m ? "vzext.vf4 v1, v2, v0.t" : "vzext.vf4 v1, v2", "Vector zero-extend vf4",
                    m ? "010010 0 sssss 00100 010 fffff 1010111" : "010010 1 sssss 00100 010 fffff 1010111", 4, false);
        }
        public static class Masked extends VZEXT_VF4 { public Masked() { super(true); } }
    }

    public static class VSEXT_VF4 extends IntExt {
        public VSEXT_VF4() { this(false); }
        protected VSEXT_VF4(boolean m) {
            super(m ? "vsext.vf4 v1, v2, v0.t" : "vsext.vf4 v1, v2", "Vector sign-extend vf4",
                    m ? "010010 0 sssss 00101 010 fffff 1010111" : "010010 1 sssss 00101 010 fffff 1010111", 4, true);
        }
        public static class Masked extends VSEXT_VF4 { public Masked() { super(true); } }
    }
}
