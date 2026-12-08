package rars.riscv.instructions;

import jsoftfloat.Environment;
import jsoftfloat.types.Float32;
import rars.ProgramStatement;
import rars.SimulationException;
import rars.riscv.BasicInstruction;
import rars.riscv.BasicInstructionFormat;
import rars.riscv.hardware.VectorRegisterFile;

/**
 * RVV 1.0 Vector Integer and Floating-Point Reduction instructions.
 */
public final class VectorReductions {
    private VectorReductions() {
    }

    public abstract static class IntRed extends BasicInstruction {
        protected final boolean isSigned;

        protected IntRed(String example, String description, String mask, boolean isSigned) {
            super(example, description, BasicInstructionFormat.R_FORMAT, mask);
            this.isSigned = isSigned;
        }

        protected abstract long reduce(long acc, long elem);

        @Override
        public void simulate(ProgramStatement statement) throws SimulationException {
            VectorMemoryHelper.checkValidVtype(statement);
            int[] ops = statement.getOperands();
            int vd = ops[0], vs2 = ops[1], vs1 = ops[2];
            boolean masked = VectorMemoryHelper.isMasked(statement);
            int vl = VectorRegisterFile.getVl();
            if (vl == 0) {
                VectorRegisterFile.clearVstart();
                return;
            }
            int sew = VectorRegisterFile.getSew();
            VectorRegisterFile.saveForBackStep(vd);

            long acc = isSigned
                    ? VectorRegisterFile.getElementSigned(vs1, 0, sew)
                    : VectorRegisterFile.getElementUnsigned(vs1, 0, sew);

            for (int i = 0; i < vl; i++) {
                if (masked && !VectorRegisterFile.getMaskBit(0, i)) {
                    continue;
                }
                long elem = isSigned
                        ? VectorRegisterFile.getElementSigned(vs2, i, sew)
                        : VectorRegisterFile.getElementUnsigned(vs2, i, sew);
                acc = reduce(acc, elem);
                if (isSigned) {
                    acc = VectorArithBase.signExtend(acc, sew);
                } else {
                    acc = VectorArithBase.maskSew(acc, sew);
                }
            }
            VectorRegisterFile.setElement(vd, 0, sew, acc);
            VectorRegisterFile.notifyWrite(vd, 1);
            VectorRegisterFile.clearVstart();
        }
    }

    public static class VREDSUM_VS extends IntRed {
        public VREDSUM_VS() { this(false); }
        protected VREDSUM_VS(boolean m) {
            super(m ? "vredsum.vs v1, v2, v3, v0.t" : "vredsum.vs v1, v2, v3", "Vector integer sum reduction",
                    m ? "000000 0 sssss ttttt 010 fffff 1010111" : "000000 1 sssss ttttt 010 fffff 1010111", true);
        }
        @Override protected long reduce(long acc, long elem) { return acc + elem; }
        public static class Masked extends VREDSUM_VS { public Masked() { super(true); } }
    }

    public static class VREDAND_VS extends IntRed {
        public VREDAND_VS() { this(false); }
        protected VREDAND_VS(boolean m) {
            super(m ? "vredand.vs v1, v2, v3, v0.t" : "vredand.vs v1, v2, v3", "Vector integer AND reduction",
                    m ? "000001 0 sssss ttttt 010 fffff 1010111" : "000001 1 sssss ttttt 010 fffff 1010111", false);
        }
        @Override protected long reduce(long acc, long elem) { return acc & elem; }
        public static class Masked extends VREDAND_VS { public Masked() { super(true); } }
    }

    public static class VREDOR_VS extends IntRed {
        public VREDOR_VS() { this(false); }
        protected VREDOR_VS(boolean m) {
            super(m ? "vredor.vs v1, v2, v3, v0.t" : "vredor.vs v1, v2, v3", "Vector integer OR reduction",
                    m ? "000010 0 sssss ttttt 010 fffff 1010111" : "000010 1 sssss ttttt 010 fffff 1010111", false);
        }
        @Override protected long reduce(long acc, long elem) { return acc | elem; }
        public static class Masked extends VREDOR_VS { public Masked() { super(true); } }
    }

    public static class VREDXOR_VS extends IntRed {
        public VREDXOR_VS() { this(false); }
        protected VREDXOR_VS(boolean m) {
            super(m ? "vredxor.vs v1, v2, v3, v0.t" : "vredxor.vs v1, v2, v3", "Vector integer XOR reduction",
                    m ? "000011 0 sssss ttttt 010 fffff 1010111" : "000011 1 sssss ttttt 010 fffff 1010111", false);
        }
        @Override protected long reduce(long acc, long elem) { return acc ^ elem; }
        public static class Masked extends VREDXOR_VS { public Masked() { super(true); } }
    }

    public static class VREDMINU_VS extends IntRed {
        public VREDMINU_VS() { this(false); }
        protected VREDMINU_VS(boolean m) {
            super(m ? "vredminu.vs v1, v2, v3, v0.t" : "vredminu.vs v1, v2, v3", "Vector unsigned min reduction",
                    m ? "000100 0 sssss ttttt 010 fffff 1010111" : "000100 1 sssss ttttt 010 fffff 1010111", false);
        }
        @Override protected long reduce(long acc, long elem) { return Math.min(acc, elem); }
        public static class Masked extends VREDMINU_VS { public Masked() { super(true); } }
    }

    public static class VREDMIN_VS extends IntRed {
        public VREDMIN_VS() { this(false); }
        protected VREDMIN_VS(boolean m) {
            super(m ? "vredmin.vs v1, v2, v3, v0.t" : "vredmin.vs v1, v2, v3", "Vector signed min reduction",
                    m ? "000101 0 sssss ttttt 010 fffff 1010111" : "000101 1 sssss ttttt 010 fffff 1010111", true);
        }
        @Override protected long reduce(long acc, long elem) { return Math.min(acc, elem); }
        public static class Masked extends VREDMIN_VS { public Masked() { super(true); } }
    }

    public static class VREDMAXU_VS extends IntRed {
        public VREDMAXU_VS() { this(false); }
        protected VREDMAXU_VS(boolean m) {
            super(m ? "vredmaxu.vs v1, v2, v3, v0.t" : "vredmaxu.vs v1, v2, v3", "Vector unsigned max reduction",
                    m ? "000110 0 sssss ttttt 010 fffff 1010111" : "000110 1 sssss ttttt 010 fffff 1010111", false);
        }
        @Override protected long reduce(long acc, long elem) { return Math.max(acc, elem); }
        public static class Masked extends VREDMAXU_VS { public Masked() { super(true); } }
    }

    public static class VREDMAX_VS extends IntRed {
        public VREDMAX_VS() { this(false); }
        protected VREDMAX_VS(boolean m) {
            super(m ? "vredmax.vs v1, v2, v3, v0.t" : "vredmax.vs v1, v2, v3", "Vector signed max reduction",
                    m ? "000111 0 sssss ttttt 010 fffff 1010111" : "000111 1 sssss ttttt 010 fffff 1010111", true);
        }
        @Override protected long reduce(long acc, long elem) { return Math.max(acc, elem); }
        public static class Masked extends VREDMAX_VS { public Masked() { super(true); } }
    }

    // --- Widening Integer Sum Reductions ---
    public abstract static class WidenIntRed extends BasicInstruction {
        private final boolean isSigned;

        protected WidenIntRed(String example, String desc, String mask, boolean isSigned) {
            super(example, desc, BasicInstructionFormat.R_FORMAT, mask);
            this.isSigned = isSigned;
        }

        @Override
        public void simulate(ProgramStatement statement) throws SimulationException {
            VectorMemoryHelper.checkValidVtype(statement);
            int sew = VectorRegisterFile.getSew();
            int wsew = sew * 2;
            if (wsew > VectorRegisterFile.ELEN) {
                throw new SimulationException(statement, "Widening reduction requires 2*SEW <= ELEN");
            }
            int[] ops = statement.getOperands();
            int vd = ops[0], vs2 = ops[1], vs1 = ops[2];
            boolean masked = VectorMemoryHelper.isMasked(statement);
            int vl = VectorRegisterFile.getVl();
            if (vl == 0) { VectorRegisterFile.clearVstart(); return; }
            VectorRegisterFile.saveForBackStep(vd);

            long acc = isSigned
                    ? VectorRegisterFile.getElementSigned(vs1, 0, wsew)
                    : VectorRegisterFile.getElementUnsigned(vs1, 0, wsew);
            for (int i = 0; i < vl; i++) {
                if (masked && !VectorRegisterFile.getMaskBit(0, i)) continue;
                long elem = isSigned
                        ? VectorRegisterFile.getElementSigned(vs2, i, sew)
                        : VectorRegisterFile.getElementUnsigned(vs2, i, sew);
                acc += elem;
            }
            VectorRegisterFile.setElement(vd, 0, wsew, acc);
            VectorRegisterFile.notifyWrite(vd, 1);
            VectorRegisterFile.clearVstart();
        }
    }

    public static class VWREDSUMU_VS extends WidenIntRed {
        public VWREDSUMU_VS() { this(false); }
        protected VWREDSUMU_VS(boolean m) {
            super(m ? "vwredsumu.vs v1, v2, v3, v0.t" : "vwredsumu.vs v1, v2, v3", "Widening unsigned sum reduction",
                    m ? "110000 0 sssss ttttt 000 fffff 1010111" : "110000 1 sssss ttttt 000 fffff 1010111", false);
        }
        public static class Masked extends VWREDSUMU_VS { public Masked() { super(true); } }
    }

    public static class VWREDSUM_VS extends WidenIntRed {
        public VWREDSUM_VS() { this(false); }
        protected VWREDSUM_VS(boolean m) {
            super(m ? "vwredsum.vs v1, v2, v3, v0.t" : "vwredsum.vs v1, v2, v3", "Widening signed sum reduction",
                    m ? "110001 0 sssss ttttt 000 fffff 1010111" : "110001 1 sssss ttttt 000 fffff 1010111", true);
        }
        public static class Masked extends VWREDSUM_VS { public Masked() { super(true); } }
    }

    // --- Floating-Point Reductions ---
    public abstract static class FloatRed extends BasicInstruction {
        protected FloatRed(String example, String description, String mask) {
            super(example, description, BasicInstructionFormat.R_FORMAT, mask);
        }

        protected abstract Float32 reduce(Float32 acc, Float32 elem, Environment e);

        @Override
        public void simulate(ProgramStatement statement) throws SimulationException {
            VectorMemoryHelper.checkValidVtype(statement);
            if (VectorRegisterFile.getSew() != 32) {
                throw new SimulationException(statement, "Vector FP reductions require SEW=32 in Zve32f");
            }
            int[] ops = statement.getOperands();
            int vd = ops[0], vs2 = ops[1], vs1 = ops[2];
            boolean masked = VectorMemoryHelper.isMasked(statement);
            int vl = VectorRegisterFile.getVl();
            if (vl == 0) {
                VectorRegisterFile.clearVstart();
                return;
            }
            VectorRegisterFile.saveForBackStep(vd);
            Environment e = new Environment();
            e.mode = Floating.getRoundingMode(7, statement);
            Float32 acc = new Float32((int) VectorRegisterFile.getElementUnsigned(vs1, 0, 32));
            for (int i = 0; i < vl; i++) {
                if (masked && !VectorRegisterFile.getMaskBit(0, i)) {
                    continue;
                }
                Float32 elem = new Float32((int) VectorRegisterFile.getElementUnsigned(vs2, i, 32));
                acc = reduce(acc, elem, e);
            }
            Floating.setfflags(e);
            VectorRegisterFile.setElement(vd, 0, 32, acc.bits & 0xFFFFFFFFL);
            VectorRegisterFile.notifyWrite(vd, 1);
            VectorRegisterFile.clearVstart();
        }
    }

    public static class VFREDUSUM_VS extends FloatRed {
        public VFREDUSUM_VS() { this(false); }
        protected VFREDUSUM_VS(boolean m) {
            super(m ? "vfredusum.vs v1, v2, v3, v0.t" : "vfredusum.vs v1, v2, v3", "Vector FP unordered sum reduction",
                    m ? "000001 0 sssss ttttt 001 fffff 1010111" : "000001 1 sssss ttttt 001 fffff 1010111");
        }
        @Override protected Float32 reduce(Float32 acc, Float32 elem, Environment e) { return jsoftfloat.operations.Arithmetic.add(acc, elem, e); }
        public static class Masked extends VFREDUSUM_VS { public Masked() { super(true); } }
    }

    public static class VFREDOSUM_VS extends FloatRed {
        public VFREDOSUM_VS() { this(false); }
        protected VFREDOSUM_VS(boolean m) {
            super(m ? "vfredosum.vs v1, v2, v3, v0.t" : "vfredosum.vs v1, v2, v3", "Vector FP ordered sum reduction",
                    m ? "000011 0 sssss ttttt 001 fffff 1010111" : "000011 1 sssss ttttt 001 fffff 1010111");
        }
        @Override protected Float32 reduce(Float32 acc, Float32 elem, Environment e) { return jsoftfloat.operations.Arithmetic.add(acc, elem, e); }
        public static class Masked extends VFREDOSUM_VS { public Masked() { super(true); } }
    }

    public static class VFREDMIN_VS extends FloatRed {
        public VFREDMIN_VS() { this(false); }
        protected VFREDMIN_VS(boolean m) {
            super(m ? "vfredmin.vs v1, v2, v3, v0.t" : "vfredmin.vs v1, v2, v3", "Vector FP min reduction",
                    m ? "000101 0 sssss ttttt 001 fffff 1010111" : "000101 1 sssss ttttt 001 fffff 1010111");
        }
        @Override protected Float32 reduce(Float32 a, Float32 b, Environment e) {
            if (a.isNaN() && b.isNaN()) return new Float32(0x7FC00000);
            if (a.isNaN()) return b;
            if (b.isNaN()) return a;
            float fa = Float.intBitsToFloat(a.bits), fb = Float.intBitsToFloat(b.bits);
            if (fa == 0.0f && fb == 0.0f) return ((a.bits | b.bits) & 0x80000000) != 0 ? new Float32(0x80000000) : new Float32(0);
            return fa < fb ? a : b;
        }
        public static class Masked extends VFREDMIN_VS { public Masked() { super(true); } }
    }

    public static class VFREDMAX_VS extends FloatRed {
        public VFREDMAX_VS() { this(false); }
        protected VFREDMAX_VS(boolean m) {
            super(m ? "vfredmax.vs v1, v2, v3, v0.t" : "vfredmax.vs v1, v2, v3", "Vector FP max reduction",
                    m ? "000111 0 sssss ttttt 001 fffff 1010111" : "000111 1 sssss ttttt 001 fffff 1010111");
        }
        @Override protected Float32 reduce(Float32 a, Float32 b, Environment e) {
            if (a.isNaN() && b.isNaN()) return new Float32(0x7FC00000);
            if (a.isNaN()) return b;
            if (b.isNaN()) return a;
            float fa = Float.intBitsToFloat(a.bits), fb = Float.intBitsToFloat(b.bits);
            if (fa == 0.0f && fb == 0.0f) return ((a.bits & b.bits) & 0x80000000) != 0 ? new Float32(0x80000000) : new Float32(0);
            return fa > fb ? a : b;
        }
        public static class Masked extends VFREDMAX_VS { public Masked() { super(true); } }
    }
}
