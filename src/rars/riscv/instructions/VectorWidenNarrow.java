package rars.riscv.instructions;

import rars.ProgramStatement;
import rars.SimulationException;
import rars.riscv.BasicInstruction;
import rars.riscv.BasicInstructionFormat;
import rars.riscv.hardware.ControlAndStatusRegisterFile;
import rars.riscv.hardware.RegisterFile;
import rars.riscv.hardware.VectorRegisterFile;

/**
 * RVV 1.0 Vector Widening, Narrowing, and Fixed-Point Saturating/Averaging instructions.
 */
public final class VectorWidenNarrow {
    private VectorWidenNarrow() {
    }

    private static int checkWidenSew(ProgramStatement statement) throws SimulationException {
        VectorMemoryHelper.checkValidVtype(statement);
        int sew = VectorRegisterFile.getSew();
        if (sew * 2 > VectorRegisterFile.ELEN) {
            throw new SimulationException(statement, "Widening/narrowing instruction requires 2*SEW <= ELEN");
        }
        return sew;
    }

    // --- Widening Add / Sub ---
    public abstract static class WidenAddSub extends BasicInstruction {
        private final boolean isVx;
        private final boolean isWideVs2;
        private final boolean isSigned;
        private final boolean isSub;

        protected WidenAddSub(String example, String desc, String mask,
                              boolean isVx, boolean isWideVs2, boolean isSigned, boolean isSub) {
            super(example, desc, BasicInstructionFormat.R_FORMAT, mask);
            this.isVx = isVx;
            this.isWideVs2 = isWideVs2;
            this.isSigned = isSigned;
            this.isSub = isSub;
        }

        @Override
        public void simulate(ProgramStatement statement) throws SimulationException {
            int sew = checkWidenSew(statement);
            int wsew = sew * 2;
            int[] ops = statement.getOperands();
            int vd = ops[0], vs2 = ops[1], src1 = ops[2];
            boolean masked = VectorMemoryHelper.isMasked(statement);
            int vl = VectorRegisterFile.getVl();
            int vstart = VectorRegisterFile.getVstart();
            if (vstart >= vl) { VectorRegisterFile.clearVstart(); return; }
            int numDstRegs = Math.max(1, VectorRegisterFile.getLmulTimes8() * 2 / 8);
            VectorRegisterFile.saveGroupForBackStep(vd, numDstRegs);

            long scalar = isVx ? (isSigned ? VectorArithBase.signExtend(RegisterFile.getValue(src1), sew)
                    : VectorArithBase.maskSew(RegisterFile.getValue(src1), sew)) : 0;

            for (int i = vstart; i < vl; i++) {
                if (masked && !VectorRegisterFile.getMaskBit(0, i)) continue;
                int aSew = isWideVs2 ? wsew : sew;
                long a = isSigned ? VectorRegisterFile.getElementSigned(vs2, i, aSew)
                        : VectorRegisterFile.getElementUnsigned(vs2, i, aSew);
                long b = isVx ? scalar : (isSigned ? VectorRegisterFile.getElementSigned(src1, i, sew)
                        : VectorRegisterFile.getElementUnsigned(src1, i, sew));
                long res = isSub ? (a - b) : (a + b);
                VectorRegisterFile.setElement(vd, i, wsew, res);
            }
            VectorRegisterFile.notifyWrite(vd, numDstRegs);
            VectorRegisterFile.clearVstart();
        }
    }

    public static class VWADDU_VV extends WidenAddSub {
        public VWADDU_VV() { this(false); }
        protected VWADDU_VV(boolean m) {
            super(m ? "vwaddu.vv v2, v4, v6, v0.t" : "vwaddu.vv v2, v4, v6", "Widening unsigned add (vv)",
                    m ? "110000 0 sssss ttttt 010 fffff 1010111" : "110000 1 sssss ttttt 010 fffff 1010111", false, false, false, false);
        }
        public static class Masked extends VWADDU_VV { public Masked() { super(true); } }
    }
    public static class VWADDU_VX extends WidenAddSub {
        public VWADDU_VX() { this(false); }
        protected VWADDU_VX(boolean m) {
            super(m ? "vwaddu.vx v2, v4, t0, v0.t" : "vwaddu.vx v2, v4, t0", "Widening unsigned add (vx)",
                    m ? "110000 0 sssss ttttt 110 fffff 1010111" : "110000 1 sssss ttttt 110 fffff 1010111", true, false, false, false);
        }
        public static class Masked extends VWADDU_VX { public Masked() { super(true); } }
    }
    public static class VWADD_VV extends WidenAddSub {
        public VWADD_VV() { this(false); }
        protected VWADD_VV(boolean m) {
            super(m ? "vwadd.vv v2, v4, v6, v0.t" : "vwadd.vv v2, v4, v6", "Widening signed add (vv)",
                    m ? "110001 0 sssss ttttt 010 fffff 1010111" : "110001 1 sssss ttttt 010 fffff 1010111", false, false, true, false);
        }
        public static class Masked extends VWADD_VV { public Masked() { super(true); } }
    }
    public static class VWADD_VX extends WidenAddSub {
        public VWADD_VX() { this(false); }
        protected VWADD_VX(boolean m) {
            super(m ? "vwadd.vx v2, v4, t0, v0.t" : "vwadd.vx v2, v4, t0", "Widening signed add (vx)",
                    m ? "110001 0 sssss ttttt 110 fffff 1010111" : "110001 1 sssss ttttt 110 fffff 1010111", true, false, true, false);
        }
        public static class Masked extends VWADD_VX { public Masked() { super(true); } }
    }
    public static class VWSUBU_VV extends WidenAddSub {
        public VWSUBU_VV() { this(false); }
        protected VWSUBU_VV(boolean m) {
            super(m ? "vwsubu.vv v2, v4, v6, v0.t" : "vwsubu.vv v2, v4, v6", "Widening unsigned subtract (vv)",
                    m ? "110010 0 sssss ttttt 010 fffff 1010111" : "110010 1 sssss ttttt 010 fffff 1010111", false, false, false, true);
        }
        public static class Masked extends VWSUBU_VV { public Masked() { super(true); } }
    }
    public static class VWSUBU_VX extends WidenAddSub {
        public VWSUBU_VX() { this(false); }
        protected VWSUBU_VX(boolean m) {
            super(m ? "vwsubu.vx v2, v4, t0, v0.t" : "vwsubu.vx v2, v4, t0", "Widening unsigned subtract (vx)",
                    m ? "110010 0 sssss ttttt 110 fffff 1010111" : "110010 1 sssss ttttt 110 fffff 1010111", true, false, false, true);
        }
        public static class Masked extends VWSUBU_VX { public Masked() { super(true); } }
    }
    public static class VWSUB_VV extends WidenAddSub {
        public VWSUB_VV() { this(false); }
        protected VWSUB_VV(boolean m) {
            super(m ? "vwsub.vv v2, v4, v6, v0.t" : "vwsub.vv v2, v4, v6", "Widening signed subtract (vv)",
                    m ? "110011 0 sssss ttttt 010 fffff 1010111" : "110011 1 sssss ttttt 010 fffff 1010111", false, false, true, true);
        }
        public static class Masked extends VWSUB_VV { public Masked() { super(true); } }
    }
    public static class VWSUB_VX extends WidenAddSub {
        public VWSUB_VX() { this(false); }
        protected VWSUB_VX(boolean m) {
            super(m ? "vwsub.vx v2, v4, t0, v0.t" : "vwsub.vx v2, v4, t0", "Widening signed subtract (vx)",
                    m ? "110011 0 sssss ttttt 110 fffff 1010111" : "110011 1 sssss ttttt 110 fffff 1010111", true, false, true, true);
        }
        public static class Masked extends VWSUB_VX { public Masked() { super(true); } }
    }
    public static class VWADDU_WV extends WidenAddSub {
        public VWADDU_WV() { this(false); }
        protected VWADDU_WV(boolean m) {
            super(m ? "vwaddu.wv v2, v4, v6, v0.t" : "vwaddu.wv v2, v4, v6", "Widening unsigned add (wv)",
                    m ? "110100 0 sssss ttttt 010 fffff 1010111" : "110100 1 sssss ttttt 010 fffff 1010111", false, true, false, false);
        }
        public static class Masked extends VWADDU_WV { public Masked() { super(true); } }
    }
    public static class VWADDU_WX extends WidenAddSub {
        public VWADDU_WX() { this(false); }
        protected VWADDU_WX(boolean m) {
            super(m ? "vwaddu.wx v2, v4, t0, v0.t" : "vwaddu.wx v2, v4, t0", "Widening unsigned add (wx)",
                    m ? "110100 0 sssss ttttt 110 fffff 1010111" : "110100 1 sssss ttttt 110 fffff 1010111", true, true, false, false);
        }
        public static class Masked extends VWADDU_WX { public Masked() { super(true); } }
    }
    public static class VWADD_WV extends WidenAddSub {
        public VWADD_WV() { this(false); }
        protected VWADD_WV(boolean m) {
            super(m ? "vwadd.wv v2, v4, v6, v0.t" : "vwadd.wv v2, v4, v6", "Widening signed add (wv)",
                    m ? "110101 0 sssss ttttt 010 fffff 1010111" : "110101 1 sssss ttttt 010 fffff 1010111", false, true, true, false);
        }
        public static class Masked extends VWADD_WV { public Masked() { super(true); } }
    }
    public static class VWADD_WX extends WidenAddSub {
        public VWADD_WX() { this(false); }
        protected VWADD_WX(boolean m) {
            super(m ? "vwadd.wx v2, v4, t0, v0.t" : "vwadd.wx v2, v4, t0", "Widening signed add (wx)",
                    m ? "110101 0 sssss ttttt 110 fffff 1010111" : "110101 1 sssss ttttt 110 fffff 1010111", true, true, true, false);
        }
        public static class Masked extends VWADD_WX { public Masked() { super(true); } }
    }
    public static class VWSUBU_WV extends WidenAddSub {
        public VWSUBU_WV() { this(false); }
        protected VWSUBU_WV(boolean m) {
            super(m ? "vwsubu.wv v2, v4, v6, v0.t" : "vwsubu.wv v2, v4, v6", "Widening unsigned subtract (wv)",
                    m ? "110110 0 sssss ttttt 010 fffff 1010111" : "110110 1 sssss ttttt 010 fffff 1010111", false, true, false, true);
        }
        public static class Masked extends VWSUBU_WV { public Masked() { super(true); } }
    }
    public static class VWSUBU_WX extends WidenAddSub {
        public VWSUBU_WX() { this(false); }
        protected VWSUBU_WX(boolean m) {
            super(m ? "vwsubu.wx v2, v4, t0, v0.t" : "vwsubu.wx v2, v4, t0", "Widening unsigned subtract (wx)",
                    m ? "110110 0 sssss ttttt 110 fffff 1010111" : "110110 1 sssss ttttt 110 fffff 1010111", true, true, false, true);
        }
        public static class Masked extends VWSUBU_WX { public Masked() { super(true); } }
    }
    public static class VWSUB_WV extends WidenAddSub {
        public VWSUB_WV() { this(false); }
        protected VWSUB_WV(boolean m) {
            super(m ? "vwsub.wv v2, v4, v6, v0.t" : "vwsub.wv v2, v4, v6", "Widening signed subtract (wv)",
                    m ? "110111 0 sssss ttttt 010 fffff 1010111" : "110111 1 sssss ttttt 010 fffff 1010111", false, true, true, true);
        }
        public static class Masked extends VWSUB_WV { public Masked() { super(true); } }
    }
    public static class VWSUB_WX extends WidenAddSub {
        public VWSUB_WX() { this(false); }
        protected VWSUB_WX(boolean m) {
            super(m ? "vwsub.wx v2, v4, t0, v0.t" : "vwsub.wx v2, v4, t0", "Widening signed subtract (wx)",
                    m ? "110111 0 sssss ttttt 110 fffff 1010111" : "110111 1 sssss ttttt 110 fffff 1010111", true, true, true, true);
        }
        public static class Masked extends VWSUB_WX { public Masked() { super(true); } }
    }

    // --- Widening Multiply & MAC ---
    public abstract static class WidenMul extends BasicInstruction {
        private final boolean isVx;
        private final boolean aSigned; // vs2
        private final boolean bSigned; // src1
        private final boolean isMac;

        protected WidenMul(String example, String desc, String mask,
                           boolean isVx, boolean aSigned, boolean bSigned, boolean isMac) {
            super(example, desc, BasicInstructionFormat.R_FORMAT, mask);
            this.isVx = isVx;
            this.aSigned = aSigned;
            this.bSigned = bSigned;
            this.isMac = isMac;
        }

        @Override
        public void simulate(ProgramStatement statement) throws SimulationException {
            int sew = checkWidenSew(statement);
            int wsew = sew * 2;
            int[] ops = statement.getOperands();
            int vd = ops[0];
            int vs2 = isMac ? ops[2] : ops[1];
            int src1 = isMac ? ops[1] : ops[2];
            boolean masked = VectorMemoryHelper.isMasked(statement);
            int vl = VectorRegisterFile.getVl();
            int vstart = VectorRegisterFile.getVstart();
            if (vstart >= vl) { VectorRegisterFile.clearVstart(); return; }
            int numDstRegs = Math.max(1, VectorRegisterFile.getLmulTimes8() * 2 / 8);
            VectorRegisterFile.saveGroupForBackStep(vd, numDstRegs);

            long scalar = isVx ? (bSigned ? VectorArithBase.signExtend(RegisterFile.getValue(src1), sew)
                    : VectorArithBase.maskSew(RegisterFile.getValue(src1), sew)) : 0;

            for (int i = vstart; i < vl; i++) {
                if (masked && !VectorRegisterFile.getMaskBit(0, i)) continue;
                long a = aSigned ? VectorRegisterFile.getElementSigned(vs2, i, sew)
                        : VectorRegisterFile.getElementUnsigned(vs2, i, sew);
                long b = isVx ? scalar : (bSigned ? VectorRegisterFile.getElementSigned(src1, i, sew)
                        : VectorRegisterFile.getElementUnsigned(src1, i, sew));
                long prod = a * b;
                if (isMac) {
                    prod += VectorRegisterFile.getElementUnsigned(vd, i, wsew);
                }
                VectorRegisterFile.setElement(vd, i, wsew, prod);
            }
            VectorRegisterFile.notifyWrite(vd, numDstRegs);
            VectorRegisterFile.clearVstart();
        }
    }

    public static class VWMULU_VV extends WidenMul {
        public VWMULU_VV() { this(false); }
        protected VWMULU_VV(boolean m) {
            super(m ? "vwmulu.vv v2, v4, v6, v0.t" : "vwmulu.vv v2, v4, v6", "Widening unsigned mul (vv)",
                    m ? "111000 0 sssss ttttt 010 fffff 1010111" : "111000 1 sssss ttttt 010 fffff 1010111", false, false, false, false);
        }
        public static class Masked extends VWMULU_VV { public Masked() { super(true); } }
    }
    public static class VWMULU_VX extends WidenMul {
        public VWMULU_VX() { this(false); }
        protected VWMULU_VX(boolean m) {
            super(m ? "vwmulu.vx v2, v4, t0, v0.t" : "vwmulu.vx v2, v4, t0", "Widening unsigned mul (vx)",
                    m ? "111000 0 sssss ttttt 110 fffff 1010111" : "111000 1 sssss ttttt 110 fffff 1010111", true, false, false, false);
        }
        public static class Masked extends VWMULU_VX { public Masked() { super(true); } }
    }
    public static class VWMULSU_VV extends WidenMul {
        public VWMULSU_VV() { this(false); }
        protected VWMULSU_VV(boolean m) {
            super(m ? "vwmulsu.vv v2, v4, v6, v0.t" : "vwmulsu.vv v2, v4, v6", "Widening signed-unsigned mul (vv)",
                    m ? "111010 0 sssss ttttt 010 fffff 1010111" : "111010 1 sssss ttttt 010 fffff 1010111", false, true, false, false);
        }
        public static class Masked extends VWMULSU_VV { public Masked() { super(true); } }
    }
    public static class VWMULSU_VX extends WidenMul {
        public VWMULSU_VX() { this(false); }
        protected VWMULSU_VX(boolean m) {
            super(m ? "vwmulsu.vx v2, v4, t0, v0.t" : "vwmulsu.vx v2, v4, t0", "Widening signed-unsigned mul (vx)",
                    m ? "111010 0 sssss ttttt 110 fffff 1010111" : "111010 1 sssss ttttt 110 fffff 1010111", true, true, false, false);
        }
        public static class Masked extends VWMULSU_VX { public Masked() { super(true); } }
    }
    public static class VWMUL_VV extends WidenMul {
        public VWMUL_VV() { this(false); }
        protected VWMUL_VV(boolean m) {
            super(m ? "vwmul.vv v2, v4, v6, v0.t" : "vwmul.vv v2, v4, v6", "Widening signed mul (vv)",
                    m ? "111011 0 sssss ttttt 010 fffff 1010111" : "111011 1 sssss ttttt 010 fffff 1010111", false, true, true, false);
        }
        public static class Masked extends VWMUL_VV { public Masked() { super(true); } }
    }
    public static class VWMUL_VX extends WidenMul {
        public VWMUL_VX() { this(false); }
        protected VWMUL_VX(boolean m) {
            super(m ? "vwmul.vx v2, v4, t0, v0.t" : "vwmul.vx v2, v4, t0", "Widening signed mul (vx)",
                    m ? "111011 0 sssss ttttt 110 fffff 1010111" : "111011 1 sssss ttttt 110 fffff 1010111", true, true, true, false);
        }
        public static class Masked extends VWMUL_VX { public Masked() { super(true); } }
    }
    public static class VWMACCU_VV extends WidenMul {
        public VWMACCU_VV() { this(false); }
        protected VWMACCU_VV(boolean m) {
            super(m ? "vwmaccu.vv v2, v4, v6, v0.t" : "vwmaccu.vv v2, v4, v6", "Widening unsigned MAC (vv)",
                    m ? "111100 0 ttttt sssss 010 fffff 1010111" : "111100 1 ttttt sssss 010 fffff 1010111", false, false, false, true);
        }
        public static class Masked extends VWMACCU_VV { public Masked() { super(true); } }
    }
    public static class VWMACCU_VX extends WidenMul {
        public VWMACCU_VX() { this(false); }
        protected VWMACCU_VX(boolean m) {
            super(m ? "vwmaccu.vx v2, t0, v4, v0.t" : "vwmaccu.vx v2, t0, v4", "Widening unsigned MAC (vx)",
                    m ? "111100 0 ttttt sssss 110 fffff 1010111" : "111100 1 ttttt sssss 110 fffff 1010111", true, false, false, true);
        }
        public static class Masked extends VWMACCU_VX { public Masked() { super(true); } }
    }
    public static class VWMACC_VV extends WidenMul {
        public VWMACC_VV() { this(false); }
        protected VWMACC_VV(boolean m) {
            super(m ? "vwmacc.vv v2, v4, v6, v0.t" : "vwmacc.vv v2, v4, v6", "Widening signed MAC (vv)",
                    m ? "111101 0 ttttt sssss 010 fffff 1010111" : "111101 1 ttttt sssss 010 fffff 1010111", false, true, true, true);
        }
        public static class Masked extends VWMACC_VV { public Masked() { super(true); } }
    }
    public static class VWMACC_VX extends WidenMul {
        public VWMACC_VX() { this(false); }
        protected VWMACC_VX(boolean m) {
            super(m ? "vwmacc.vx v2, t0, v4, v0.t" : "vwmacc.vx v2, t0, v4", "Widening signed MAC (vx)",
                    m ? "111101 0 ttttt sssss 110 fffff 1010111" : "111101 1 ttttt sssss 110 fffff 1010111", true, true, true, true);
        }
        public static class Masked extends VWMACC_VX { public Masked() { super(true); } }
    }
    public static class VWMACCSU_VV extends WidenMul {
        public VWMACCSU_VV() { this(false); }
        protected VWMACCSU_VV(boolean m) {
            super(m ? "vwmaccsu.vv v2, v4, v6, v0.t" : "vwmaccsu.vv v2, v4, v6", "Widening signed-unsigned MAC (vv)",
                    m ? "111111 0 ttttt sssss 010 fffff 1010111" : "111111 1 ttttt sssss 010 fffff 1010111", false, false, true, true);
        }
        public static class Masked extends VWMACCSU_VV { public Masked() { super(true); } }
    }
    public static class VWMACCSU_VX extends WidenMul {
        public VWMACCSU_VX() { this(false); }
        protected VWMACCSU_VX(boolean m) {
            super(m ? "vwmaccsu.vx v2, t0, v4, v0.t" : "vwmaccsu.vx v2, t0, v4", "Widening signed-unsigned MAC (vx)",
                    m ? "111111 0 ttttt sssss 110 fffff 1010111" : "111111 1 ttttt sssss 110 fffff 1010111", true, false, true, true);
        }
        public static class Masked extends VWMACCSU_VX { public Masked() { super(true); } }
    }
    public static class VWMACCUS_VX extends WidenMul {
        public VWMACCUS_VX() { this(false); }
        protected VWMACCUS_VX(boolean m) {
            super(m ? "vwmaccus.vx v2, t0, v4, v0.t" : "vwmaccus.vx v2, t0, v4", "Widening unsigned-signed MAC (vx)",
                    m ? "111110 0 ttttt sssss 110 fffff 1010111" : "111110 1 ttttt sssss 110 fffff 1010111", true, true, false, true);
        }
        public static class Masked extends VWMACCUS_VX { public Masked() { super(true); } }
    }

    // --- Narrowing Shifts ---
    public abstract static class NarrowShift extends BasicInstruction {
        private final VectorArithBase.SrcType srcType;
        private final boolean isSigned;

        protected NarrowShift(String example, String desc, String mask, VectorArithBase.SrcType srcType, boolean isSigned) {
            super(example, desc, srcType == VectorArithBase.SrcType.VI ? BasicInstructionFormat.I_FORMAT : BasicInstructionFormat.R_FORMAT, mask);
            this.srcType = srcType;
            this.isSigned = isSigned;
        }

        @Override
        public void simulate(ProgramStatement statement) throws SimulationException {
            int sew = checkWidenSew(statement);
            int wsew = sew * 2;
            int[] ops = statement.getOperands();
            int vd = ops[0], vs2 = ops[1], src1 = ops[2];
            boolean masked = VectorMemoryHelper.isMasked(statement);
            int vl = VectorRegisterFile.getVl();
            int vstart = VectorRegisterFile.getVstart();
            if (vstart >= vl) { VectorRegisterFile.clearVstart(); return; }
            int numRegs = VectorRegisterFile.getNumRegsInGroup();
            VectorRegisterFile.saveGroupForBackStep(vd, numRegs);

            int shiftMask = wsew - 1;
            int scalarShift = (srcType == VectorArithBase.SrcType.VX) ? (RegisterFile.getValue(src1) & shiftMask)
                    : (srcType == VectorArithBase.SrcType.VI) ? (src1 & shiftMask) : 0;

            for (int i = vstart; i < vl; i++) {
                if (masked && !VectorRegisterFile.getMaskBit(0, i)) continue;
                long a = isSigned ? VectorRegisterFile.getElementSigned(vs2, i, wsew)
                        : VectorRegisterFile.getElementUnsigned(vs2, i, wsew);
                int sh = (srcType == VectorArithBase.SrcType.VV)
                        ? (int) (VectorRegisterFile.getElementUnsigned(src1, i, sew) & shiftMask)
                        : scalarShift;
                long res = isSigned ? (a >> sh) : (a >>> sh);
                VectorRegisterFile.setElement(vd, i, sew, res);
            }
            VectorRegisterFile.notifyWrite(vd, numRegs);
            VectorRegisterFile.clearVstart();
        }
    }

    public static class VNSRL_WV extends NarrowShift {
        public VNSRL_WV() { this(false); }
        protected VNSRL_WV(boolean m) {
            super(m ? "vnsrl.wv v1, v2, v3, v0.t" : "vnsrl.wv v1, v2, v3", "Narrowing logical shift right (wv)",
                    m ? "101100 0 sssss ttttt 000 fffff 1010111" : "101100 1 sssss ttttt 000 fffff 1010111", VectorArithBase.SrcType.VV, false);
        }
        public static class Masked extends VNSRL_WV { public Masked() { super(true); } }
    }
    public static class VNSRL_WX extends NarrowShift {
        public VNSRL_WX() { this(false); }
        protected VNSRL_WX(boolean m) {
            super(m ? "vnsrl.wx v1, v2, t0, v0.t" : "vnsrl.wx v1, v2, t0", "Narrowing logical shift right (wx)",
                    m ? "101100 0 sssss ttttt 100 fffff 1010111" : "101100 1 sssss ttttt 100 fffff 1010111", VectorArithBase.SrcType.VX, false);
        }
        public static class Masked extends VNSRL_WX { public Masked() { super(true); } }
    }
    public static class VNSRL_WI extends NarrowShift {
        public VNSRL_WI() { this(false); }
        protected VNSRL_WI(boolean m) {
            super(m ? "vnsrl.wi v1, v2, 4, v0.t" : "vnsrl.wi v1, v2, 4", "Narrowing logical shift right (wi)",
                    m ? "101100 0 sssss ttttt 011 fffff 1010111" : "101100 1 sssss ttttt 011 fffff 1010111", VectorArithBase.SrcType.VI, false);
        }
        public static class Masked extends VNSRL_WI { public Masked() { super(true); } }
    }
    public static class VNSRA_WV extends NarrowShift {
        public VNSRA_WV() { this(false); }
        protected VNSRA_WV(boolean m) {
            super(m ? "vnsra.wv v1, v2, v3, v0.t" : "vnsra.wv v1, v2, v3", "Narrowing arithmetic shift right (wv)",
                    m ? "101101 0 sssss ttttt 000 fffff 1010111" : "101101 1 sssss ttttt 000 fffff 1010111", VectorArithBase.SrcType.VV, true);
        }
        public static class Masked extends VNSRA_WV { public Masked() { super(true); } }
    }
    public static class VNSRA_WX extends NarrowShift {
        public VNSRA_WX() { this(false); }
        protected VNSRA_WX(boolean m) {
            super(m ? "vnsra.wx v1, v2, t0, v0.t" : "vnsra.wx v1, v2, t0", "Narrowing arithmetic shift right (wx)",
                    m ? "101101 0 sssss ttttt 100 fffff 1010111" : "101101 1 sssss ttttt 100 fffff 1010111", VectorArithBase.SrcType.VX, true);
        }
        public static class Masked extends VNSRA_WX { public Masked() { super(true); } }
    }
    public static class VNSRA_WI extends NarrowShift {
        public VNSRA_WI() { this(false); }
        protected VNSRA_WI(boolean m) {
            super(m ? "vnsra.wi v1, v2, 4, v0.t" : "vnsra.wi v1, v2, 4", "Narrowing arithmetic shift right (wi)",
                    m ? "101101 0 sssss ttttt 011 fffff 1010111" : "101101 1 sssss ttttt 011 fffff 1010111", VectorArithBase.SrcType.VI, true);
        }
        public static class Masked extends VNSRA_WI { public Masked() { super(true); } }
    }

    // --- Saturating & Averaging Fixed-Point ---
    private static long satUnsignedAdd(long a, long b, int sew) {
        long max = (1L << sew) - 1;
        long sum = a + b;
        if (sum > max) {
            ControlAndStatusRegisterFile.orRegister("vxsat", 1);
            return max;
        }
        return sum;
    }

    private static long satSignedAdd(long a, long b, int sew) {
        long min = -(1L << (sew - 1));
        long max = (1L << (sew - 1)) - 1;
        long sum = a + b;
        if (sum > max) { ControlAndStatusRegisterFile.orRegister("vxsat", 1); return max; }
        if (sum < min) { ControlAndStatusRegisterFile.orRegister("vxsat", 1); return min; }
        return sum;
    }

    private static long satUnsignedSub(long a, long b, int sew) {
        if (a < b) {
            ControlAndStatusRegisterFile.orRegister("vxsat", 1);
            return 0;
        }
        return a - b;
    }

    private static long satSignedSub(long a, long b, int sew) {
        long min = -(1L << (sew - 1));
        long max = (1L << (sew - 1)) - 1;
        long diff = a - b;
        if (diff > max) { ControlAndStatusRegisterFile.orRegister("vxsat", 1); return max; }
        if (diff < min) { ControlAndStatusRegisterFile.orRegister("vxsat", 1); return min; }
        return diff;
    }

    private static long avgRound(long sum) {
        int vxrm = (int) ControlAndStatusRegisterFile.getValueNoNotify("vxrm");
        int d0 = (int) (sum & 1);
        int d1 = (int) ((sum >>> 1) & 1);
        int inc;
        switch (vxrm & 0x3) {
            case 0: inc = d0; break;            // rnu
            case 1: inc = d0 & d1; break;       // rne
            case 2: inc = 0; break;             // rdn
            case 3: inc = (d0 != 0 && d1 == 0) ? 1 : 0; break; // rod
            default: inc = 0;
        }
        return (sum >> 1) + inc;
    }

    public static class VSADDU_VV extends VectorArithBase.IntArith {
        public VSADDU_VV() { this(false); }
        protected VSADDU_VV(boolean m) {
            super(m ? "vsaddu.vv v1, v2, v3, v0.t" : "vsaddu.vv v1, v2, v3", "Saturating unsigned add (vv)",
                    m ? "100000 0 sssss ttttt 000 fffff 1010111" : "100000 1 sssss ttttt 000 fffff 1010111", VectorArithBase.SrcType.VV, false, false);
        }
        @Override protected long compute(long a, long b, int sew) { return satUnsignedAdd(a, b, sew); }
        public static class Masked extends VSADDU_VV { public Masked() { super(true); } }
    }
    public static class VSADDU_VX extends VectorArithBase.IntArith {
        public VSADDU_VX() { this(false); }
        protected VSADDU_VX(boolean m) {
            super(m ? "vsaddu.vx v1, v2, t0, v0.t" : "vsaddu.vx v1, v2, t0", "Saturating unsigned add (vx)",
                    m ? "100000 0 sssss ttttt 100 fffff 1010111" : "100000 1 sssss ttttt 100 fffff 1010111", VectorArithBase.SrcType.VX, false, false);
        }
        @Override protected long compute(long a, long b, int sew) { return satUnsignedAdd(a, b, sew); }
        public static class Masked extends VSADDU_VX { public Masked() { super(true); } }
    }
    public static class VSADDU_VI extends VectorArithBase.IntArith {
        public VSADDU_VI() { this(false); }
        protected VSADDU_VI(boolean m) {
            super(m ? "vsaddu.vi v1, v2, -1, v0.t" : "vsaddu.vi v1, v2, -1", "Saturating unsigned add (vi)",
                    m ? "100000 0 sssss ttttt 011 fffff 1010111" : "100000 1 sssss ttttt 011 fffff 1010111", VectorArithBase.SrcType.VI, false, false);
        }
        @Override protected long compute(long a, long b, int sew) { return satUnsignedAdd(a, b, sew); }
        public static class Masked extends VSADDU_VI { public Masked() { super(true); } }
    }
    public static class VSADD_VV extends VectorArithBase.IntArith {
        public VSADD_VV() { this(false); }
        protected VSADD_VV(boolean m) {
            super(m ? "vsadd.vv v1, v2, v3, v0.t" : "vsadd.vv v1, v2, v3", "Saturating signed add (vv)",
                    m ? "100001 0 sssss ttttt 000 fffff 1010111" : "100001 1 sssss ttttt 000 fffff 1010111", VectorArithBase.SrcType.VV, false, true);
        }
        @Override protected long compute(long a, long b, int sew) { return satSignedAdd(a, b, sew); }
        public static class Masked extends VSADD_VV { public Masked() { super(true); } }
    }
    public static class VSADD_VX extends VectorArithBase.IntArith {
        public VSADD_VX() { this(false); }
        protected VSADD_VX(boolean m) {
            super(m ? "vsadd.vx v1, v2, t0, v0.t" : "vsadd.vx v1, v2, t0", "Saturating signed add (vx)",
                    m ? "100001 0 sssss ttttt 100 fffff 1010111" : "100001 1 sssss ttttt 100 fffff 1010111", VectorArithBase.SrcType.VX, false, true);
        }
        @Override protected long compute(long a, long b, int sew) { return satSignedAdd(a, b, sew); }
        public static class Masked extends VSADD_VX { public Masked() { super(true); } }
    }
    public static class VSADD_VI extends VectorArithBase.IntArith {
        public VSADD_VI() { this(false); }
        protected VSADD_VI(boolean m) {
            super(m ? "vsadd.vi v1, v2, -1, v0.t" : "vsadd.vi v1, v2, -1", "Saturating signed add (vi)",
                    m ? "100001 0 sssss ttttt 011 fffff 1010111" : "100001 1 sssss ttttt 011 fffff 1010111", VectorArithBase.SrcType.VI, false, true);
        }
        @Override protected long compute(long a, long b, int sew) { return satSignedAdd(a, b, sew); }
        public static class Masked extends VSADD_VI { public Masked() { super(true); } }
    }
    public static class VSSUBU_VV extends VectorArithBase.IntArith {
        public VSSUBU_VV() { this(false); }
        protected VSSUBU_VV(boolean m) {
            super(m ? "vssubu.vv v1, v2, v3, v0.t" : "vssubu.vv v1, v2, v3", "Saturating unsigned subtract (vv)",
                    m ? "100010 0 sssss ttttt 000 fffff 1010111" : "100010 1 sssss ttttt 000 fffff 1010111", VectorArithBase.SrcType.VV, false, false);
        }
        @Override protected long compute(long a, long b, int sew) { return satUnsignedSub(a, b, sew); }
        public static class Masked extends VSSUBU_VV { public Masked() { super(true); } }
    }
    public static class VSSUBU_VX extends VectorArithBase.IntArith {
        public VSSUBU_VX() { this(false); }
        protected VSSUBU_VX(boolean m) {
            super(m ? "vssubu.vx v1, v2, t0, v0.t" : "vssubu.vx v1, v2, t0", "Saturating unsigned subtract (vx)",
                    m ? "100010 0 sssss ttttt 100 fffff 1010111" : "100010 1 sssss ttttt 100 fffff 1010111", VectorArithBase.SrcType.VX, false, false);
        }
        @Override protected long compute(long a, long b, int sew) { return satUnsignedSub(a, b, sew); }
        public static class Masked extends VSSUBU_VX { public Masked() { super(true); } }
    }
    public static class VSSUB_VV extends VectorArithBase.IntArith {
        public VSSUB_VV() { this(false); }
        protected VSSUB_VV(boolean m) {
            super(m ? "vssub.vv v1, v2, v3, v0.t" : "vssub.vv v1, v2, v3", "Saturating signed subtract (vv)",
                    m ? "100011 0 sssss ttttt 000 fffff 1010111" : "100011 1 sssss ttttt 000 fffff 1010111", VectorArithBase.SrcType.VV, false, true);
        }
        @Override protected long compute(long a, long b, int sew) { return satSignedSub(a, b, sew); }
        public static class Masked extends VSSUB_VV { public Masked() { super(true); } }
    }
    public static class VSSUB_VX extends VectorArithBase.IntArith {
        public VSSUB_VX() { this(false); }
        protected VSSUB_VX(boolean m) {
            super(m ? "vssub.vx v1, v2, t0, v0.t" : "vssub.vx v1, v2, t0", "Saturating signed subtract (vx)",
                    m ? "100011 0 sssss ttttt 100 fffff 1010111" : "100011 1 sssss ttttt 100 fffff 1010111", VectorArithBase.SrcType.VX, false, true);
        }
        @Override protected long compute(long a, long b, int sew) { return satSignedSub(a, b, sew); }
        public static class Masked extends VSSUB_VX { public Masked() { super(true); } }
    }
    public static class VAADDU_VV extends VectorArithBase.IntArith {
        public VAADDU_VV() { this(false); }
        protected VAADDU_VV(boolean m) {
            super(m ? "vaaddu.vv v1, v2, v3, v0.t" : "vaaddu.vv v1, v2, v3", "Averaging unsigned add (vv)",
                    m ? "001000 0 sssss ttttt 010 fffff 1010111" : "001000 1 sssss ttttt 010 fffff 1010111", VectorArithBase.SrcType.VV, false, false);
        }
        @Override protected long compute(long a, long b, int sew) { return avgRound(a + b); }
        public static class Masked extends VAADDU_VV { public Masked() { super(true); } }
    }
    public static class VAADDU_VX extends VectorArithBase.IntArith {
        public VAADDU_VX() { this(false); }
        protected VAADDU_VX(boolean m) {
            super(m ? "vaaddu.vx v1, v2, t0, v0.t" : "vaaddu.vx v1, v2, t0", "Averaging unsigned add (vx)",
                    m ? "001000 0 sssss ttttt 110 fffff 1010111" : "001000 1 sssss ttttt 110 fffff 1010111", VectorArithBase.SrcType.VX, false, false);
        }
        @Override protected long compute(long a, long b, int sew) { return avgRound(a + b); }
        public static class Masked extends VAADDU_VX { public Masked() { super(true); } }
    }
    public static class VAADD_VV extends VectorArithBase.IntArith {
        public VAADD_VV() { this(false); }
        protected VAADD_VV(boolean m) {
            super(m ? "vaadd.vv v1, v2, v3, v0.t" : "vaadd.vv v1, v2, v3", "Averaging signed add (vv)",
                    m ? "001001 0 sssss ttttt 010 fffff 1010111" : "001001 1 sssss ttttt 010 fffff 1010111", VectorArithBase.SrcType.VV, false, true);
        }
        @Override protected long compute(long a, long b, int sew) { return avgRound(a + b); }
        public static class Masked extends VAADD_VV { public Masked() { super(true); } }
    }
    public static class VAADD_VX extends VectorArithBase.IntArith {
        public VAADD_VX() { this(false); }
        protected VAADD_VX(boolean m) {
            super(m ? "vaadd.vx v1, v2, t0, v0.t" : "vaadd.vx v1, v2, t0", "Averaging signed add (vx)",
                    m ? "001001 0 sssss ttttt 110 fffff 1010111" : "001001 1 sssss ttttt 110 fffff 1010111", VectorArithBase.SrcType.VX, false, true);
        }
        @Override protected long compute(long a, long b, int sew) { return avgRound(a + b); }
        public static class Masked extends VAADD_VX { public Masked() { super(true); } }
    }
    public static class VASUBU_VV extends VectorArithBase.IntArith {
        public VASUBU_VV() { this(false); }
        protected VASUBU_VV(boolean m) {
            super(m ? "vasubu.vv v1, v2, v3, v0.t" : "vasubu.vv v1, v2, v3", "Averaging unsigned subtract (vv)",
                    m ? "001010 0 sssss ttttt 010 fffff 1010111" : "001010 1 sssss ttttt 010 fffff 1010111", VectorArithBase.SrcType.VV, false, false);
        }
        @Override protected long compute(long a, long b, int sew) { return avgRound(a - b); }
        public static class Masked extends VASUBU_VV { public Masked() { super(true); } }
    }
    public static class VASUBU_VX extends VectorArithBase.IntArith {
        public VASUBU_VX() { this(false); }
        protected VASUBU_VX(boolean m) {
            super(m ? "vasubu.vx v1, v2, t0, v0.t" : "vasubu.vx v1, v2, t0", "Averaging unsigned subtract (vx)",
                    m ? "001010 0 sssss ttttt 110 fffff 1010111" : "001010 1 sssss ttttt 110 fffff 1010111", VectorArithBase.SrcType.VX, false, false);
        }
        @Override protected long compute(long a, long b, int sew) { return avgRound(a - b); }
        public static class Masked extends VASUBU_VX { public Masked() { super(true); } }
    }
    public static class VASUB_VV extends VectorArithBase.IntArith {
        public VASUB_VV() { this(false); }
        protected VASUB_VV(boolean m) {
            super(m ? "vasub.vv v1, v2, v3, v0.t" : "vasub.vv v1, v2, v3", "Averaging signed subtract (vv)",
                    m ? "001011 0 sssss ttttt 010 fffff 1010111" : "001011 1 sssss ttttt 010 fffff 1010111", VectorArithBase.SrcType.VV, false, true);
        }
        @Override protected long compute(long a, long b, int sew) { return avgRound(a - b); }
        public static class Masked extends VASUB_VV { public Masked() { super(true); } }
    }
    public static class VASUB_VX extends VectorArithBase.IntArith {
        public VASUB_VX() { this(false); }
        protected VASUB_VX(boolean m) {
            super(m ? "vasub.vx v1, v2, t0, v0.t" : "vasub.vx v1, v2, t0", "Averaging signed subtract (vx)",
                    m ? "001011 0 sssss ttttt 110 fffff 1010111" : "001011 1 sssss ttttt 110 fffff 1010111", VectorArithBase.SrcType.VX, false, true);
        }
        @Override protected long compute(long a, long b, int sew) { return avgRound(a - b); }
        public static class Masked extends VASUB_VX { public Masked() { super(true); } }
    }

    // --- Fixed-point Fractional Multiply, Scaling Shift, and Narrowing Clip ---
    private static long roundOffBits(long val, int sh, boolean isSigned) {
        if (sh == 0) return val;
        int vxrm = (int) ControlAndStatusRegisterFile.getValueNoNotify("vxrm") & 0x3;
        long dMinus1 = (val >>> (sh - 1)) & 1L;
        long d = (val >>> sh) & 1L;
        long lowMask = (sh >= 2) ? ((1L << (sh - 1)) - 1L) : 0L;
        long lowNonZero = (val & lowMask) != 0 ? 1L : 0L;
        long inc;
        switch (vxrm) {
            case 0: inc = dMinus1; break; // rnu
            case 1: inc = dMinus1 & ((lowNonZero != 0 || d != 0) ? 1L : 0L); break; // rne
            case 2: inc = 0; break; // rdn
            case 3: inc = (d == 0 && (dMinus1 != 0 || lowNonZero != 0)) ? 1L : 0L; break; // rod
            default: inc = 0;
        }
        return (isSigned ? (val >> sh) : (val >>> sh)) + inc;
    }

    public abstract static class SatFracMul extends VectorArithBase.IntArith {
        protected SatFracMul(String example, String desc, String mask, VectorArithBase.SrcType st) {
            super(example, desc, mask, st, false, true);
        }
        @Override protected long compute(long a, long b, int sew) {
            long min = -(1L << (sew - 1));
            long max = (1L << (sew - 1)) - 1;
            if (a == min && b == min) {
                ControlAndStatusRegisterFile.orRegister("vxsat", 1);
                return max;
            }
            return roundOffBits(a * b, sew - 1, true);
        }
    }

    public static class VSMUL_VV extends SatFracMul {
        public VSMUL_VV() { this(false); }
        protected VSMUL_VV(boolean m) {
            super(m ? "vsmul.vv v1, v2, v3, v0.t" : "vsmul.vv v1, v2, v3", "Saturating fractional mul (vv)",
                    m ? "100111 0 sssss ttttt 000 fffff 1010111" : "100111 1 sssss ttttt 000 fffff 1010111", VectorArithBase.SrcType.VV);
        }
        public static class Masked extends VSMUL_VV { public Masked() { super(true); } }
    }
    public static class VSMUL_VX extends SatFracMul {
        public VSMUL_VX() { this(false); }
        protected VSMUL_VX(boolean m) {
            super(m ? "vsmul.vx v1, v2, t0, v0.t" : "vsmul.vx v1, v2, t0", "Saturating fractional mul (vx)",
                    m ? "100111 0 sssss ttttt 100 fffff 1010111" : "100111 1 sssss ttttt 100 fffff 1010111", VectorArithBase.SrcType.VX);
        }
        public static class Masked extends VSMUL_VX { public Masked() { super(true); } }
    }

    public abstract static class ScalingShift extends VectorArithBase.IntArith {
        private final boolean signedShift;
        protected ScalingShift(String example, String desc, String mask, VectorArithBase.SrcType st, boolean signedShift) {
            super(example, desc, mask, st, false, signedShift);
            this.signedShift = signedShift;
        }
        @Override protected long compute(long a, long b, int sew) {
            int sh = (int) (b & VectorArithBase.shiftMask(sew));
            return roundOffBits(a, sh, signedShift);
        }
    }

    public static class VSSRL_VV extends ScalingShift {
        public VSSRL_VV() { this(false); }
        protected VSSRL_VV(boolean m) {
            super(m ? "vssrl.vv v1, v2, v3, v0.t" : "vssrl.vv v1, v2, v3", "Scaling shift right logical (vv)",
                    m ? "101010 0 sssss ttttt 000 fffff 1010111" : "101010 1 sssss ttttt 000 fffff 1010111", VectorArithBase.SrcType.VV, false);
        }
        public static class Masked extends VSSRL_VV { public Masked() { super(true); } }
    }
    public static class VSSRL_VX extends ScalingShift {
        public VSSRL_VX() { this(false); }
        protected VSSRL_VX(boolean m) {
            super(m ? "vssrl.vx v1, v2, t0, v0.t" : "vssrl.vx v1, v2, t0", "Scaling shift right logical (vx)",
                    m ? "101010 0 sssss ttttt 100 fffff 1010111" : "101010 1 sssss ttttt 100 fffff 1010111", VectorArithBase.SrcType.VX, false);
        }
        public static class Masked extends VSSRL_VX { public Masked() { super(true); } }
    }
    public static class VSSRL_VI extends ScalingShift {
        public VSSRL_VI() { this(false); }
        protected VSSRL_VI(boolean m) {
            super(m ? "vssrl.vi v1, v2, 4, v0.t" : "vssrl.vi v1, v2, 4", "Scaling shift right logical (vi)",
                    m ? "101010 0 sssss ttttt 011 fffff 1010111" : "101010 1 sssss ttttt 011 fffff 1010111", VectorArithBase.SrcType.VI, false);
        }
        public static class Masked extends VSSRL_VI { public Masked() { super(true); } }
    }
    public static class VSSRA_VV extends ScalingShift {
        public VSSRA_VV() { this(false); }
        protected VSSRA_VV(boolean m) {
            super(m ? "vssra.vv v1, v2, v3, v0.t" : "vssra.vv v1, v2, v3", "Scaling shift right arithmetic (vv)",
                    m ? "101011 0 sssss ttttt 000 fffff 1010111" : "101011 1 sssss ttttt 000 fffff 1010111", VectorArithBase.SrcType.VV, true);
        }
        public static class Masked extends VSSRA_VV { public Masked() { super(true); } }
    }
    public static class VSSRA_VX extends ScalingShift {
        public VSSRA_VX() { this(false); }
        protected VSSRA_VX(boolean m) {
            super(m ? "vssra.vx v1, v2, t0, v0.t" : "vssra.vx v1, v2, t0", "Scaling shift right arithmetic (vx)",
                    m ? "101011 0 sssss ttttt 100 fffff 1010111" : "101011 1 sssss ttttt 100 fffff 1010111", VectorArithBase.SrcType.VX, true);
        }
        public static class Masked extends VSSRA_VX { public Masked() { super(true); } }
    }
    public static class VSSRA_VI extends ScalingShift {
        public VSSRA_VI() { this(false); }
        protected VSSRA_VI(boolean m) {
            super(m ? "vssra.vi v1, v2, 4, v0.t" : "vssra.vi v1, v2, 4", "Scaling shift right arithmetic (vi)",
                    m ? "101011 0 sssss ttttt 011 fffff 1010111" : "101011 1 sssss ttttt 011 fffff 1010111", VectorArithBase.SrcType.VI, true);
        }
        public static class Masked extends VSSRA_VI { public Masked() { super(true); } }
    }

    public abstract static class NarrowClip extends BasicInstruction {
        private final VectorArithBase.SrcType srcType;
        private final boolean isSigned;

        protected NarrowClip(String example, String desc, String mask, VectorArithBase.SrcType srcType, boolean isSigned) {
            super(example, desc, srcType == VectorArithBase.SrcType.VI ? BasicInstructionFormat.I_FORMAT : BasicInstructionFormat.R_FORMAT, mask);
            this.srcType = srcType;
            this.isSigned = isSigned;
        }

        @Override
        public void simulate(ProgramStatement statement) throws SimulationException {
            int sew = checkWidenSew(statement);
            int wsew = sew * 2;
            int[] ops = statement.getOperands();
            int vd = ops[0], vs2 = ops[1], src1 = ops[2];
            boolean masked = VectorMemoryHelper.isMasked(statement);
            int vl = VectorRegisterFile.getVl();
            int vstart = VectorRegisterFile.getVstart();
            if (vstart >= vl) { VectorRegisterFile.clearVstart(); return; }
            int numRegs = VectorRegisterFile.getNumRegsInGroup();
            VectorRegisterFile.saveGroupForBackStep(vd, numRegs);

            int shiftMask = wsew - 1;
            int scalarShift = (srcType == VectorArithBase.SrcType.VX) ? (RegisterFile.getValue(src1) & shiftMask)
                    : (srcType == VectorArithBase.SrcType.VI) ? (src1 & shiftMask) : 0;
            long min = isSigned ? -(1L << (sew - 1)) : 0L;
            long max = isSigned ? ((1L << (sew - 1)) - 1) : ((1L << sew) - 1);

            for (int i = vstart; i < vl; i++) {
                if (masked && !VectorRegisterFile.getMaskBit(0, i)) continue;
                long a = isSigned ? VectorRegisterFile.getElementSigned(vs2, i, wsew)
                        : VectorRegisterFile.getElementUnsigned(vs2, i, wsew);
                int sh = (srcType == VectorArithBase.SrcType.VV)
                        ? (int) (VectorRegisterFile.getElementUnsigned(src1, i, sew) & shiftMask)
                        : scalarShift;
                long rounded = roundOffBits(a, sh, isSigned);
                if (rounded > max) { ControlAndStatusRegisterFile.orRegister("vxsat", 1); rounded = max; }
                else if (rounded < min) { ControlAndStatusRegisterFile.orRegister("vxsat", 1); rounded = min; }
                VectorRegisterFile.setElement(vd, i, sew, rounded);
            }
            VectorRegisterFile.notifyWrite(vd, numRegs);
            VectorRegisterFile.clearVstart();
        }
    }

    public static class VNCLIPU_WV extends NarrowClip {
        public VNCLIPU_WV() { this(false); }
        protected VNCLIPU_WV(boolean m) {
            super(m ? "vnclipu.wv v1, v2, v3, v0.t" : "vnclipu.wv v1, v2, v3", "Narrowing unsigned clip (wv)",
                    m ? "101110 0 sssss ttttt 000 fffff 1010111" : "101110 1 sssss ttttt 000 fffff 1010111", VectorArithBase.SrcType.VV, false);
        }
        public static class Masked extends VNCLIPU_WV { public Masked() { super(true); } }
    }
    public static class VNCLIPU_WX extends NarrowClip {
        public VNCLIPU_WX() { this(false); }
        protected VNCLIPU_WX(boolean m) {
            super(m ? "vnclipu.wx v1, v2, t0, v0.t" : "vnclipu.wx v1, v2, t0", "Narrowing unsigned clip (wx)",
                    m ? "101110 0 sssss ttttt 100 fffff 1010111" : "101110 1 sssss ttttt 100 fffff 1010111", VectorArithBase.SrcType.VX, false);
        }
        public static class Masked extends VNCLIPU_WX { public Masked() { super(true); } }
    }
    public static class VNCLIPU_WI extends NarrowClip {
        public VNCLIPU_WI() { this(false); }
        protected VNCLIPU_WI(boolean m) {
            super(m ? "vnclipu.wi v1, v2, 4, v0.t" : "vnclipu.wi v1, v2, 4", "Narrowing unsigned clip (wi)",
                    m ? "101110 0 sssss ttttt 011 fffff 1010111" : "101110 1 sssss ttttt 011 fffff 1010111", VectorArithBase.SrcType.VI, false);
        }
        public static class Masked extends VNCLIPU_WI { public Masked() { super(true); } }
    }
    public static class VNCLIP_WV extends NarrowClip {
        public VNCLIP_WV() { this(false); }
        protected VNCLIP_WV(boolean m) {
            super(m ? "vnclip.wv v1, v2, v3, v0.t" : "vnclip.wv v1, v2, v3", "Narrowing signed clip (wv)",
                    m ? "101111 0 sssss ttttt 000 fffff 1010111" : "101111 1 sssss ttttt 000 fffff 1010111", VectorArithBase.SrcType.VV, true);
        }
        public static class Masked extends VNCLIP_WV { public Masked() { super(true); } }
    }
    public static class VNCLIP_WX extends NarrowClip {
        public VNCLIP_WX() { this(false); }
        protected VNCLIP_WX(boolean m) {
            super(m ? "vnclip.wx v1, v2, t0, v0.t" : "vnclip.wx v1, v2, t0", "Narrowing signed clip (wx)",
                    m ? "101111 0 sssss ttttt 100 fffff 1010111" : "101111 1 sssss ttttt 100 fffff 1010111", VectorArithBase.SrcType.VX, true);
        }
        public static class Masked extends VNCLIP_WX { public Masked() { super(true); } }
    }
    public static class VNCLIP_WI extends NarrowClip {
        public VNCLIP_WI() { this(false); }
        protected VNCLIP_WI(boolean m) {
            super(m ? "vnclip.wi v1, v2, 4, v0.t" : "vnclip.wi v1, v2, 4", "Narrowing signed clip (wi)",
                    m ? "101111 0 sssss ttttt 011 fffff 1010111" : "101111 1 sssss ttttt 011 fffff 1010111", VectorArithBase.SrcType.VI, true);
        }
        public static class Masked extends VNCLIP_WI { public Masked() { super(true); } }
    }
}
