package rars.riscv.instructions;

import jsoftfloat.Environment;
import jsoftfloat.types.Float32;
import rars.ProgramStatement;
import rars.SimulationException;
import rars.riscv.BasicInstruction;
import rars.riscv.BasicInstructionFormat;
import rars.riscv.hardware.FloatingPointRegisterFile;
import rars.riscv.hardware.VectorRegisterFile;

import java.math.BigInteger;

/**
 * RVV 1.0 Vector Floating-Point instructions (Zve32f: SEW=32).
 */
public final class VectorFloatArith {
    private VectorFloatArith() {
    }

    private static void checkZve32f(ProgramStatement statement) throws SimulationException {
        VectorMemoryHelper.checkValidVtype(statement);
        if (VectorRegisterFile.getSew() != 32) {
            throw new SimulationException(statement, "Vector FP instructions require SEW=32 in Zve32f");
        }
    }

    private static Float32 f32(long bits) {
        return new Float32((int) bits);
    }

    private static int negateBits(int bits) {
        return bits ^ 0x80000000;
    }

    // --- Base classes ---
    public abstract static class FloatBinOp extends BasicInstruction {
        protected final boolean isVf;
        protected final boolean isCompare;

        protected FloatBinOp(String example, String description, String mask, boolean isVf, boolean isCompare) {
            super(example, description, BasicInstructionFormat.R_FORMAT, mask);
            this.isVf = isVf;
            this.isCompare = isCompare;
        }

        protected abstract long compute(Float32 vs2Val, Float32 src1Val, Environment e);

        @Override
        public void simulate(ProgramStatement statement) throws SimulationException {
            checkZve32f(statement);
            int[] ops = statement.getOperands();
            int vd = ops[0], vs2 = ops[1], src1Op = ops[2];
            boolean masked = VectorMemoryHelper.isMasked(statement);

            int vl = VectorRegisterFile.getVl();
            int vstart = VectorRegisterFile.getVstart();
            if (vstart >= vl) { VectorRegisterFile.clearVstart(); return; }

            int numRegs = isCompare ? 1 : VectorRegisterFile.getNumRegsInGroup();
            VectorRegisterFile.saveGroupForBackStep(vd, numRegs);

            Environment e = new Environment();
            e.mode = Floating.getRoundingMode(7, statement);
            Float32 scalar = isVf ? new Float32(FloatingPointRegisterFile.getValue(src1Op)) : null;

            for (int i = vstart; i < vl; i++) {
                if (masked && !VectorRegisterFile.getMaskBit(0, i)) {
                    continue;
                }
                Float32 a = f32(VectorRegisterFile.getElementUnsigned(vs2, i, 32));
                Float32 b = isVf ? scalar : f32(VectorRegisterFile.getElementUnsigned(src1Op, i, 32));
                long res = compute(a, b, e);
                if (isCompare) {
                    VectorRegisterFile.setMaskBit(vd, i, res != 0);
                } else {
                    VectorRegisterFile.setElement(vd, i, 32, res & 0xFFFFFFFFL);
                }
            }
            Floating.setfflags(e);
            VectorRegisterFile.notifyWrite(vd, numRegs);
            VectorRegisterFile.clearVstart();
        }
    }

    public abstract static class FloatMacOp extends BasicInstruction {
        protected final boolean isVf;

        protected FloatMacOp(String example, String description, String mask, boolean isVf) {
            super(example, description, BasicInstructionFormat.R_FORMAT, mask);
            this.isVf = isVf;
        }

        protected abstract Float32 compute(Float32 s1, Float32 s2, Float32 d, Environment e);

        @Override
        public void simulate(ProgramStatement statement) throws SimulationException {
            checkZve32f(statement);
            int[] ops = statement.getOperands();
            int vd = ops[0], src1Op = ops[1], vs2 = ops[2];
            boolean masked = VectorMemoryHelper.isMasked(statement);

            int vl = VectorRegisterFile.getVl();
            int vstart = VectorRegisterFile.getVstart();
            if (vstart >= vl) { VectorRegisterFile.clearVstart(); return; }

            int numRegs = VectorRegisterFile.getNumRegsInGroup();
            VectorRegisterFile.saveGroupForBackStep(vd, numRegs);

            Environment e = new Environment();
            e.mode = Floating.getRoundingMode(7, statement);
            Float32 scalar = isVf ? new Float32(FloatingPointRegisterFile.getValue(src1Op)) : null;

            for (int i = vstart; i < vl; i++) {
                if (masked && !VectorRegisterFile.getMaskBit(0, i)) {
                    continue;
                }
                Float32 s1 = isVf ? scalar : f32(VectorRegisterFile.getElementUnsigned(src1Op, i, 32));
                Float32 s2 = f32(VectorRegisterFile.getElementUnsigned(vs2, i, 32));
                Float32 d = f32(VectorRegisterFile.getElementUnsigned(vd, i, 32));
                Float32 res = compute(s1, s2, d, e);
                VectorRegisterFile.setElement(vd, i, 32, res.bits & 0xFFFFFFFFL);
            }
            Floating.setfflags(e);
            VectorRegisterFile.notifyWrite(vd, numRegs);
            VectorRegisterFile.clearVstart();
        }
    }

    public abstract static class FloatUnaryOp extends BasicInstruction {
        protected FloatUnaryOp(String example, String description, String mask) {
            super(example, description, BasicInstructionFormat.R_FORMAT, mask);
        }

        protected abstract int compute(Float32 vs2Val, Environment e);

        @Override
        public void simulate(ProgramStatement statement) throws SimulationException {
            checkZve32f(statement);
            int[] ops = statement.getOperands();
            int vd = ops[0], vs2 = ops[1];
            boolean masked = VectorMemoryHelper.isMasked(statement);

            int vl = VectorRegisterFile.getVl();
            int vstart = VectorRegisterFile.getVstart();
            if (vstart >= vl) { VectorRegisterFile.clearVstart(); return; }

            int numRegs = VectorRegisterFile.getNumRegsInGroup();
            VectorRegisterFile.saveGroupForBackStep(vd, numRegs);

            Environment e = new Environment();
            e.mode = Floating.getRoundingMode(7, statement);
            for (int i = vstart; i < vl; i++) {
                if (masked && !VectorRegisterFile.getMaskBit(0, i)) {
                    continue;
                }
                int res = compute(f32(VectorRegisterFile.getElementUnsigned(vs2, i, 32)), e);
                VectorRegisterFile.setElement(vd, i, 32, res & 0xFFFFFFFFL);
            }
            Floating.setfflags(e);
            VectorRegisterFile.notifyWrite(vd, numRegs);
            VectorRegisterFile.clearVstart();
        }
    }

    // --- Add / Sub / Mul / Div ---
    public static class VFADD_VV extends FloatBinOp {
        public VFADD_VV() { this(false); }
        protected VFADD_VV(boolean m) {
            super(m ? "vfadd.vv v1, v2, v3, v0.t" : "vfadd.vv v1, v2, v3", "Vector FP add (vv)",
                    m ? "000000 0 sssss ttttt 001 fffff 1010111" : "000000 1 sssss ttttt 001 fffff 1010111", false, false);
        }
        @Override protected long compute(Float32 a, Float32 b, Environment e) { return jsoftfloat.operations.Arithmetic.add(a, b, e).bits; }
        public static class Masked extends VFADD_VV { public Masked() { super(true); } }
    }

    public static class VFADD_VF extends FloatBinOp {
        public VFADD_VF() { this(false); }
        protected VFADD_VF(boolean m) {
            super(m ? "vfadd.vf v1, v2, f0, v0.t" : "vfadd.vf v1, v2, f0", "Vector FP add (vf)",
                    m ? "000000 0 sssss ttttt 101 fffff 1010111" : "000000 1 sssss ttttt 101 fffff 1010111", true, false);
        }
        @Override protected long compute(Float32 a, Float32 b, Environment e) { return jsoftfloat.operations.Arithmetic.add(a, b, e).bits; }
        public static class Masked extends VFADD_VF { public Masked() { super(true); } }
    }

    public static class VFSUB_VV extends FloatBinOp {
        public VFSUB_VV() { this(false); }
        protected VFSUB_VV(boolean m) {
            super(m ? "vfsub.vv v1, v2, v3, v0.t" : "vfsub.vv v1, v2, v3", "Vector FP subtract (vv)",
                    m ? "000010 0 sssss ttttt 001 fffff 1010111" : "000010 1 sssss ttttt 001 fffff 1010111", false, false);
        }
        @Override protected long compute(Float32 a, Float32 b, Environment e) { return jsoftfloat.operations.Arithmetic.subtraction(a, b, e).bits; }
        public static class Masked extends VFSUB_VV { public Masked() { super(true); } }
    }

    public static class VFSUB_VF extends FloatBinOp {
        public VFSUB_VF() { this(false); }
        protected VFSUB_VF(boolean m) {
            super(m ? "vfsub.vf v1, v2, f0, v0.t" : "vfsub.vf v1, v2, f0", "Vector FP subtract (vf)",
                    m ? "000010 0 sssss ttttt 101 fffff 1010111" : "000010 1 sssss ttttt 101 fffff 1010111", true, false);
        }
        @Override protected long compute(Float32 a, Float32 b, Environment e) { return jsoftfloat.operations.Arithmetic.subtraction(a, b, e).bits; }
        public static class Masked extends VFSUB_VF { public Masked() { super(true); } }
    }

    public static class VFRSUB_VF extends FloatBinOp {
        public VFRSUB_VF() { this(false); }
        protected VFRSUB_VF(boolean m) {
            super(m ? "vfrsub.vf v1, v2, f0, v0.t" : "vfrsub.vf v1, v2, f0", "Vector FP reverse subtract (vf)",
                    m ? "100111 0 sssss ttttt 101 fffff 1010111" : "100111 1 sssss ttttt 101 fffff 1010111", true, false);
        }
        @Override protected long compute(Float32 a, Float32 b, Environment e) { return jsoftfloat.operations.Arithmetic.subtraction(b, a, e).bits; }
        public static class Masked extends VFRSUB_VF { public Masked() { super(true); } }
    }

    public static class VFMUL_VV extends FloatBinOp {
        public VFMUL_VV() { this(false); }
        protected VFMUL_VV(boolean m) {
            super(m ? "vfmul.vv v1, v2, v3, v0.t" : "vfmul.vv v1, v2, v3", "Vector FP multiply (vv)",
                    m ? "100100 0 sssss ttttt 001 fffff 1010111" : "100100 1 sssss ttttt 001 fffff 1010111", false, false);
        }
        @Override protected long compute(Float32 a, Float32 b, Environment e) { return jsoftfloat.operations.Arithmetic.multiplication(a, b, e).bits; }
        public static class Masked extends VFMUL_VV { public Masked() { super(true); } }
    }

    public static class VFMUL_VF extends FloatBinOp {
        public VFMUL_VF() { this(false); }
        protected VFMUL_VF(boolean m) {
            super(m ? "vfmul.vf v1, v2, f0, v0.t" : "vfmul.vf v1, v2, f0", "Vector FP multiply (vf)",
                    m ? "100100 0 sssss ttttt 101 fffff 1010111" : "100100 1 sssss ttttt 101 fffff 1010111", true, false);
        }
        @Override protected long compute(Float32 a, Float32 b, Environment e) { return jsoftfloat.operations.Arithmetic.multiplication(a, b, e).bits; }
        public static class Masked extends VFMUL_VF { public Masked() { super(true); } }
    }

    public static class VFDIV_VV extends FloatBinOp {
        public VFDIV_VV() { this(false); }
        protected VFDIV_VV(boolean m) {
            super(m ? "vfdiv.vv v1, v2, v3, v0.t" : "vfdiv.vv v1, v2, v3", "Vector FP divide (vv)",
                    m ? "100000 0 sssss ttttt 001 fffff 1010111" : "100000 1 sssss ttttt 001 fffff 1010111", false, false);
        }
        @Override protected long compute(Float32 a, Float32 b, Environment e) { return jsoftfloat.operations.Arithmetic.division(a, b, e).bits; }
        public static class Masked extends VFDIV_VV { public Masked() { super(true); } }
    }

    public static class VFDIV_VF extends FloatBinOp {
        public VFDIV_VF() { this(false); }
        protected VFDIV_VF(boolean m) {
            super(m ? "vfdiv.vf v1, v2, f0, v0.t" : "vfdiv.vf v1, v2, f0", "Vector FP divide (vf)",
                    m ? "100000 0 sssss ttttt 101 fffff 1010111" : "100000 1 sssss ttttt 101 fffff 1010111", true, false);
        }
        @Override protected long compute(Float32 a, Float32 b, Environment e) { return jsoftfloat.operations.Arithmetic.division(a, b, e).bits; }
        public static class Masked extends VFDIV_VF { public Masked() { super(true); } }
    }

    public static class VFRDIV_VF extends FloatBinOp {
        public VFRDIV_VF() { this(false); }
        protected VFRDIV_VF(boolean m) {
            super(m ? "vfrdiv.vf v1, v2, f0, v0.t" : "vfrdiv.vf v1, v2, f0", "Vector FP reverse divide (vf)",
                    m ? "100001 0 sssss ttttt 101 fffff 1010111" : "100001 1 sssss ttttt 101 fffff 1010111", true, false);
        }
        @Override protected long compute(Float32 a, Float32 b, Environment e) { return jsoftfloat.operations.Arithmetic.division(b, a, e).bits; }
        public static class Masked extends VFRDIV_VF { public Masked() { super(true); } }
    }

    // --- Min / Max / Sign-inject ---
    private static int fpMin(Float32 a, Float32 b, Environment e) {
        if (a.isNaN() && b.isNaN()) return 0x7FC00000;
        if (a.isNaN()) return b.bits;
        if (b.isNaN()) return a.bits;
        float fa = Float.intBitsToFloat(a.bits);
        float fb = Float.intBitsToFloat(b.bits);
        if (fa == 0.0f && fb == 0.0f) return ((a.bits | b.bits) & 0x80000000) != 0 ? 0x80000000 : 0;
        return fa < fb ? a.bits : b.bits;
    }

    private static int fpMax(Float32 a, Float32 b, Environment e) {
        if (a.isNaN() && b.isNaN()) return 0x7FC00000;
        if (a.isNaN()) return b.bits;
        if (b.isNaN()) return a.bits;
        float fa = Float.intBitsToFloat(a.bits);
        float fb = Float.intBitsToFloat(b.bits);
        if (fa == 0.0f && fb == 0.0f) return ((a.bits & b.bits) & 0x80000000) != 0 ? 0x80000000 : 0;
        return fa > fb ? a.bits : b.bits;
    }

    public static class VFMIN_VV extends FloatBinOp {
        public VFMIN_VV() { this(false); }
        protected VFMIN_VV(boolean m) {
            super(m ? "vfmin.vv v1, v2, v3, v0.t" : "vfmin.vv v1, v2, v3", "Vector FP minimum (vv)",
                    m ? "000100 0 sssss ttttt 001 fffff 1010111" : "000100 1 sssss ttttt 001 fffff 1010111", false, false);
        }
        @Override protected long compute(Float32 a, Float32 b, Environment e) { return fpMin(a, b, e); }
        public static class Masked extends VFMIN_VV { public Masked() { super(true); } }
    }

    public static class VFMIN_VF extends FloatBinOp {
        public VFMIN_VF() { this(false); }
        protected VFMIN_VF(boolean m) {
            super(m ? "vfmin.vf v1, v2, f0, v0.t" : "vfmin.vf v1, v2, f0", "Vector FP minimum (vf)",
                    m ? "000100 0 sssss ttttt 101 fffff 1010111" : "000100 1 sssss ttttt 101 fffff 1010111", true, false);
        }
        @Override protected long compute(Float32 a, Float32 b, Environment e) { return fpMin(a, b, e); }
        public static class Masked extends VFMIN_VF { public Masked() { super(true); } }
    }

    public static class VFMAX_VV extends FloatBinOp {
        public VFMAX_VV() { this(false); }
        protected VFMAX_VV(boolean m) {
            super(m ? "vfmax.vv v1, v2, v3, v0.t" : "vfmax.vv v1, v2, v3", "Vector FP maximum (vv)",
                    m ? "000110 0 sssss ttttt 001 fffff 1010111" : "000110 1 sssss ttttt 001 fffff 1010111", false, false);
        }
        @Override protected long compute(Float32 a, Float32 b, Environment e) { return fpMax(a, b, e); }
        public static class Masked extends VFMAX_VV { public Masked() { super(true); } }
    }

    public static class VFMAX_VF extends FloatBinOp {
        public VFMAX_VF() { this(false); }
        protected VFMAX_VF(boolean m) {
            super(m ? "vfmax.vf v1, v2, f0, v0.t" : "vfmax.vf v1, v2, f0", "Vector FP maximum (vf)",
                    m ? "000110 0 sssss ttttt 101 fffff 1010111" : "000110 1 sssss ttttt 101 fffff 1010111", true, false);
        }
        @Override protected long compute(Float32 a, Float32 b, Environment e) { return fpMax(a, b, e); }
        public static class Masked extends VFMAX_VF { public Masked() { super(true); } }
    }

    public static class VFSGNJ_VV extends FloatBinOp {
        public VFSGNJ_VV() { this(false); }
        protected VFSGNJ_VV(boolean m) {
            super(m ? "vfsgnj.vv v1, v2, v3, v0.t" : "vfsgnj.vv v1, v2, v3", "Vector FP sign-inject (vv)",
                    m ? "001000 0 sssss ttttt 001 fffff 1010111" : "001000 1 sssss ttttt 001 fffff 1010111", false, false);
        }
        @Override protected long compute(Float32 a, Float32 b, Environment e) { return (a.bits & 0x7FFFFFFF) | (b.bits & 0x80000000); }
        public static class Masked extends VFSGNJ_VV { public Masked() { super(true); } }
    }

    public static class VFSGNJ_VF extends FloatBinOp {
        public VFSGNJ_VF() { this(false); }
        protected VFSGNJ_VF(boolean m) {
            super(m ? "vfsgnj.vf v1, v2, f0, v0.t" : "vfsgnj.vf v1, v2, f0", "Vector FP sign-inject (vf)",
                    m ? "001000 0 sssss ttttt 101 fffff 1010111" : "001000 1 sssss ttttt 101 fffff 1010111", true, false);
        }
        @Override protected long compute(Float32 a, Float32 b, Environment e) { return (a.bits & 0x7FFFFFFF) | (b.bits & 0x80000000); }
        public static class Masked extends VFSGNJ_VF { public Masked() { super(true); } }
    }

    public static class VFSGNJN_VV extends FloatBinOp {
        public VFSGNJN_VV() { this(false); }
        protected VFSGNJN_VV(boolean m) {
            super(m ? "vfsgnjn.vv v1, v2, v3, v0.t" : "vfsgnjn.vv v1, v2, v3", "Vector FP sign-inject negated (vv)",
                    m ? "001001 0 sssss ttttt 001 fffff 1010111" : "001001 1 sssss ttttt 001 fffff 1010111", false, false);
        }
        @Override protected long compute(Float32 a, Float32 b, Environment e) { return (a.bits & 0x7FFFFFFF) | (~b.bits & 0x80000000); }
        public static class Masked extends VFSGNJN_VV { public Masked() { super(true); } }
    }

    public static class VFSGNJN_VF extends FloatBinOp {
        public VFSGNJN_VF() { this(false); }
        protected VFSGNJN_VF(boolean m) {
            super(m ? "vfsgnjn.vf v1, v2, f0, v0.t" : "vfsgnjn.vf v1, v2, f0", "Vector FP sign-inject negated (vf)",
                    m ? "001001 0 sssss ttttt 101 fffff 1010111" : "001001 1 sssss ttttt 101 fffff 1010111", true, false);
        }
        @Override protected long compute(Float32 a, Float32 b, Environment e) { return (a.bits & 0x7FFFFFFF) | (~b.bits & 0x80000000); }
        public static class Masked extends VFSGNJN_VF { public Masked() { super(true); } }
    }

    public static class VFSGNJX_VV extends FloatBinOp {
        public VFSGNJX_VV() { this(false); }
        protected VFSGNJX_VV(boolean m) {
            super(m ? "vfsgnjx.vv v1, v2, v3, v0.t" : "vfsgnjx.vv v1, v2, v3", "Vector FP sign-inject XOR (vv)",
                    m ? "001010 0 sssss ttttt 001 fffff 1010111" : "001010 1 sssss ttttt 001 fffff 1010111", false, false);
        }
        @Override protected long compute(Float32 a, Float32 b, Environment e) { return a.bits ^ (b.bits & 0x80000000); }
        public static class Masked extends VFSGNJX_VV { public Masked() { super(true); } }
    }

    public static class VFSGNJX_VF extends FloatBinOp {
        public VFSGNJX_VF() { this(false); }
        protected VFSGNJX_VF(boolean m) {
            super(m ? "vfsgnjx.vf v1, v2, f0, v0.t" : "vfsgnjx.vf v1, v2, f0", "Vector FP sign-inject XOR (vf)",
                    m ? "001010 0 sssss ttttt 101 fffff 1010111" : "001010 1 sssss ttttt 101 fffff 1010111", true, false);
        }
        @Override protected long compute(Float32 a, Float32 b, Environment e) { return a.bits ^ (b.bits & 0x80000000); }
        public static class Masked extends VFSGNJX_VF { public Masked() { super(true); } }
    }

    // --- FMA ---
    public static class VFMACC_VV extends FloatMacOp {
        public VFMACC_VV() { this(false); }
        protected VFMACC_VV(boolean m) {
            super(m ? "vfmacc.vv v1, v2, v3, v0.t" : "vfmacc.vv v1, v2, v3", "Vector FP multiply-accumulate (vv)",
                    m ? "101100 0 ttttt sssss 001 fffff 1010111" : "101100 1 ttttt sssss 001 fffff 1010111", false);
        }
        @Override protected Float32 compute(Float32 s1, Float32 s2, Float32 d, Environment e) {
            return jsoftfloat.operations.Arithmetic.fusedMultiplyAdd(s1, s2, d, e);
        }
        public static class Masked extends VFMACC_VV { public Masked() { super(true); } }
    }

    public static class VFMACC_VF extends FloatMacOp {
        public VFMACC_VF() { this(false); }
        protected VFMACC_VF(boolean m) {
            super(m ? "vfmacc.vf v1, f0, v2, v0.t" : "vfmacc.vf v1, f0, v2", "Vector FP multiply-accumulate (vf)",
                    m ? "101100 0 ttttt sssss 101 fffff 1010111" : "101100 1 ttttt sssss 101 fffff 1010111", true);
        }
        @Override protected Float32 compute(Float32 s1, Float32 s2, Float32 d, Environment e) {
            return jsoftfloat.operations.Arithmetic.fusedMultiplyAdd(s1, s2, d, e);
        }
        public static class Masked extends VFMACC_VF { public Masked() { super(true); } }
    }

    public static class VFNMACC_VV extends FloatMacOp {
        public VFNMACC_VV() { this(false); }
        protected VFNMACC_VV(boolean m) {
            super(m ? "vfnmacc.vv v1, v2, v3, v0.t" : "vfnmacc.vv v1, v2, v3", "Vector FP negated multiply-accumulate (vv)",
                    m ? "101101 0 ttttt sssss 001 fffff 1010111" : "101101 1 ttttt sssss 001 fffff 1010111", false);
        }
        @Override protected Float32 compute(Float32 s1, Float32 s2, Float32 d, Environment e) {
            return jsoftfloat.operations.Arithmetic.fusedMultiplyAdd(new Float32(negateBits(s1.bits)), s2, new Float32(negateBits(d.bits)), e);
        }
        public static class Masked extends VFNMACC_VV { public Masked() { super(true); } }
    }

    public static class VFNMACC_VF extends FloatMacOp {
        public VFNMACC_VF() { this(false); }
        protected VFNMACC_VF(boolean m) {
            super(m ? "vfnmacc.vf v1, f0, v2, v0.t" : "vfnmacc.vf v1, f0, v2", "Vector FP negated multiply-accumulate (vf)",
                    m ? "101101 0 ttttt sssss 101 fffff 1010111" : "101101 1 ttttt sssss 101 fffff 1010111", true);
        }
        @Override protected Float32 compute(Float32 s1, Float32 s2, Float32 d, Environment e) {
            return jsoftfloat.operations.Arithmetic.fusedMultiplyAdd(new Float32(negateBits(s1.bits)), s2, new Float32(negateBits(d.bits)), e);
        }
        public static class Masked extends VFNMACC_VF { public Masked() { super(true); } }
    }

    public static class VFMSAC_VV extends FloatMacOp {
        public VFMSAC_VV() { this(false); }
        protected VFMSAC_VV(boolean m) {
            super(m ? "vfmsac.vv v1, v2, v3, v0.t" : "vfmsac.vv v1, v2, v3", "Vector FP multiply-subtract-accumulate (vv)",
                    m ? "101110 0 ttttt sssss 001 fffff 1010111" : "101110 1 ttttt sssss 001 fffff 1010111", false);
        }
        @Override protected Float32 compute(Float32 s1, Float32 s2, Float32 d, Environment e) {
            return jsoftfloat.operations.Arithmetic.fusedMultiplyAdd(s1, s2, new Float32(negateBits(d.bits)), e);
        }
        public static class Masked extends VFMSAC_VV { public Masked() { super(true); } }
    }

    public static class VFMSAC_VF extends FloatMacOp {
        public VFMSAC_VF() { this(false); }
        protected VFMSAC_VF(boolean m) {
            super(m ? "vfmsac.vf v1, f0, v2, v0.t" : "vfmsac.vf v1, f0, v2", "Vector FP multiply-subtract-accumulate (vf)",
                    m ? "101110 0 ttttt sssss 101 fffff 1010111" : "101110 1 ttttt sssss 101 fffff 1010111", true);
        }
        @Override protected Float32 compute(Float32 s1, Float32 s2, Float32 d, Environment e) {
            return jsoftfloat.operations.Arithmetic.fusedMultiplyAdd(s1, s2, new Float32(negateBits(d.bits)), e);
        }
        public static class Masked extends VFMSAC_VF { public Masked() { super(true); } }
    }

    public static class VFNMSAC_VV extends FloatMacOp {
        public VFNMSAC_VV() { this(false); }
        protected VFNMSAC_VV(boolean m) {
            super(m ? "vfnmsac.vv v1, v2, v3, v0.t" : "vfnmsac.vv v1, v2, v3", "Vector FP negated multiply-subtract-accumulate (vv)",
                    m ? "101111 0 ttttt sssss 001 fffff 1010111" : "101111 1 ttttt sssss 001 fffff 1010111", false);
        }
        @Override protected Float32 compute(Float32 s1, Float32 s2, Float32 d, Environment e) {
            return jsoftfloat.operations.Arithmetic.fusedMultiplyAdd(new Float32(negateBits(s1.bits)), s2, d, e);
        }
        public static class Masked extends VFNMSAC_VV { public Masked() { super(true); } }
    }

    public static class VFNMSAC_VF extends FloatMacOp {
        public VFNMSAC_VF() { this(false); }
        protected VFNMSAC_VF(boolean m) {
            super(m ? "vfnmsac.vf v1, f0, v2, v0.t" : "vfnmsac.vf v1, f0, v2", "Vector FP negated multiply-subtract-accumulate (vf)",
                    m ? "101111 0 ttttt sssss 101 fffff 1010111" : "101111 1 ttttt sssss 101 fffff 1010111", true);
        }
        @Override protected Float32 compute(Float32 s1, Float32 s2, Float32 d, Environment e) {
            return jsoftfloat.operations.Arithmetic.fusedMultiplyAdd(new Float32(negateBits(s1.bits)), s2, d, e);
        }
        public static class Masked extends VFNMSAC_VF { public Masked() { super(true); } }
    }

    public static class VFMADD_VV extends FloatMacOp {
        public VFMADD_VV() { this(false); }
        protected VFMADD_VV(boolean m) {
            super(m ? "vfmadd.vv v1, v2, v3, v0.t" : "vfmadd.vv v1, v2, v3", "Vector FP multiply-add (vv)",
                    m ? "101000 0 ttttt sssss 001 fffff 1010111" : "101000 1 ttttt sssss 001 fffff 1010111", false);
        }
        @Override protected Float32 compute(Float32 s1, Float32 s2, Float32 d, Environment e) {
            return jsoftfloat.operations.Arithmetic.fusedMultiplyAdd(s1, d, s2, e);
        }
        public static class Masked extends VFMADD_VV { public Masked() { super(true); } }
    }

    public static class VFMADD_VF extends FloatMacOp {
        public VFMADD_VF() { this(false); }
        protected VFMADD_VF(boolean m) {
            super(m ? "vfmadd.vf v1, f0, v2, v0.t" : "vfmadd.vf v1, f0, v2", "Vector FP multiply-add (vf)",
                    m ? "101000 0 ttttt sssss 101 fffff 1010111" : "101000 1 ttttt sssss 101 fffff 1010111", true);
        }
        @Override protected Float32 compute(Float32 s1, Float32 s2, Float32 d, Environment e) {
            return jsoftfloat.operations.Arithmetic.fusedMultiplyAdd(s1, d, s2, e);
        }
        public static class Masked extends VFMADD_VF { public Masked() { super(true); } }
    }

    public static class VFNMADD_VV extends FloatMacOp {
        public VFNMADD_VV() { this(false); }
        protected VFNMADD_VV(boolean m) {
            super(m ? "vfnmadd.vv v1, v2, v3, v0.t" : "vfnmadd.vv v1, v2, v3", "Vector FP negated multiply-add (vv)",
                    m ? "101001 0 ttttt sssss 001 fffff 1010111" : "101001 1 ttttt sssss 001 fffff 1010111", false);
        }
        @Override protected Float32 compute(Float32 s1, Float32 s2, Float32 d, Environment e) {
            return jsoftfloat.operations.Arithmetic.fusedMultiplyAdd(new Float32(negateBits(s1.bits)), d, new Float32(negateBits(s2.bits)), e);
        }
        public static class Masked extends VFNMADD_VV { public Masked() { super(true); } }
    }

    public static class VFNMADD_VF extends FloatMacOp {
        public VFNMADD_VF() { this(false); }
        protected VFNMADD_VF(boolean m) {
            super(m ? "vfnmadd.vf v1, f0, v2, v0.t" : "vfnmadd.vf v1, f0, v2", "Vector FP negated multiply-add (vf)",
                    m ? "101001 0 ttttt sssss 101 fffff 1010111" : "101001 1 ttttt sssss 101 fffff 1010111", true);
        }
        @Override protected Float32 compute(Float32 s1, Float32 s2, Float32 d, Environment e) {
            return jsoftfloat.operations.Arithmetic.fusedMultiplyAdd(new Float32(negateBits(s1.bits)), d, new Float32(negateBits(s2.bits)), e);
        }
        public static class Masked extends VFNMADD_VF { public Masked() { super(true); } }
    }

    public static class VFMSUB_VV extends FloatMacOp {
        public VFMSUB_VV() { this(false); }
        protected VFMSUB_VV(boolean m) {
            super(m ? "vfmsub.vv v1, v2, v3, v0.t" : "vfmsub.vv v1, v2, v3", "Vector FP multiply-subtract (vv)",
                    m ? "101010 0 ttttt sssss 001 fffff 1010111" : "101010 1 ttttt sssss 001 fffff 1010111", false);
        }
        @Override protected Float32 compute(Float32 s1, Float32 s2, Float32 d, Environment e) {
            return jsoftfloat.operations.Arithmetic.fusedMultiplyAdd(s1, d, new Float32(negateBits(s2.bits)), e);
        }
        public static class Masked extends VFMSUB_VV { public Masked() { super(true); } }
    }

    public static class VFMSUB_VF extends FloatMacOp {
        public VFMSUB_VF() { this(false); }
        protected VFMSUB_VF(boolean m) {
            super(m ? "vfmsub.vf v1, f0, v2, v0.t" : "vfmsub.vf v1, f0, v2", "Vector FP multiply-subtract (vf)",
                    m ? "101010 0 ttttt sssss 101 fffff 1010111" : "101010 1 ttttt sssss 101 fffff 1010111", true);
        }
        @Override protected Float32 compute(Float32 s1, Float32 s2, Float32 d, Environment e) {
            return jsoftfloat.operations.Arithmetic.fusedMultiplyAdd(s1, d, new Float32(negateBits(s2.bits)), e);
        }
        public static class Masked extends VFMSUB_VF { public Masked() { super(true); } }
    }

    public static class VFNMSUB_VV extends FloatMacOp {
        public VFNMSUB_VV() { this(false); }
        protected VFNMSUB_VV(boolean m) {
            super(m ? "vfnmsub.vv v1, v2, v3, v0.t" : "vfnmsub.vv v1, v2, v3", "Vector FP negated multiply-subtract (vv)",
                    m ? "101011 0 ttttt sssss 001 fffff 1010111" : "101011 1 ttttt sssss 001 fffff 1010111", false);
        }
        @Override protected Float32 compute(Float32 s1, Float32 s2, Float32 d, Environment e) {
            return jsoftfloat.operations.Arithmetic.fusedMultiplyAdd(new Float32(negateBits(s1.bits)), d, s2, e);
        }
        public static class Masked extends VFNMSUB_VV { public Masked() { super(true); } }
    }

    public static class VFNMSUB_VF extends FloatMacOp {
        public VFNMSUB_VF() { this(false); }
        protected VFNMSUB_VF(boolean m) {
            super(m ? "vfnmsub.vf v1, f0, v2, v0.t" : "vfnmsub.vf v1, f0, v2", "Vector FP negated multiply-subtract (vf)",
                    m ? "101011 0 ttttt sssss 101 fffff 1010111" : "101011 1 ttttt sssss 101 fffff 1010111", true);
        }
        @Override protected Float32 compute(Float32 s1, Float32 s2, Float32 d, Environment e) {
            return jsoftfloat.operations.Arithmetic.fusedMultiplyAdd(new Float32(negateBits(s1.bits)), d, s2, e);
        }
        public static class Masked extends VFNMSUB_VF { public Masked() { super(true); } }
    }

    // --- Comparisons ---
    public static class VMFEQ_VV extends FloatBinOp {
        public VMFEQ_VV() { this(false); }
        protected VMFEQ_VV(boolean m) {
            super(m ? "vmfeq.vv v1, v2, v3, v0.t" : "vmfeq.vv v1, v2, v3", "Vector FP compare equal (vv)",
                    m ? "011000 0 sssss ttttt 001 fffff 1010111" : "011000 1 sssss ttttt 001 fffff 1010111", false, true);
        }
        @Override protected long compute(Float32 a, Float32 b, Environment e) { return (!a.isNaN() && !b.isNaN() && Float.intBitsToFloat(a.bits) == Float.intBitsToFloat(b.bits)) ? 1 : 0; }
        public static class Masked extends VMFEQ_VV { public Masked() { super(true); } }
    }

    public static class VMFEQ_VF extends FloatBinOp {
        public VMFEQ_VF() { this(false); }
        protected VMFEQ_VF(boolean m) {
            super(m ? "vmfeq.vf v1, v2, f0, v0.t" : "vmfeq.vf v1, v2, f0", "Vector FP compare equal (vf)",
                    m ? "011000 0 sssss ttttt 101 fffff 1010111" : "011000 1 sssss ttttt 101 fffff 1010111", true, true);
        }
        @Override protected long compute(Float32 a, Float32 b, Environment e) { return (!a.isNaN() && !b.isNaN() && Float.intBitsToFloat(a.bits) == Float.intBitsToFloat(b.bits)) ? 1 : 0; }
        public static class Masked extends VMFEQ_VF { public Masked() { super(true); } }
    }

    public static class VMFNE_VV extends FloatBinOp {
        public VMFNE_VV() { this(false); }
        protected VMFNE_VV(boolean m) {
            super(m ? "vmfne.vv v1, v2, v3, v0.t" : "vmfne.vv v1, v2, v3", "Vector FP compare not equal (vv)",
                    m ? "011100 0 sssss ttttt 001 fffff 1010111" : "011100 1 sssss ttttt 001 fffff 1010111", false, true);
        }
        @Override protected long compute(Float32 a, Float32 b, Environment e) { return (a.isNaN() || b.isNaN() || Float.intBitsToFloat(a.bits) != Float.intBitsToFloat(b.bits)) ? 1 : 0; }
        public static class Masked extends VMFNE_VV { public Masked() { super(true); } }
    }

    public static class VMFNE_VF extends FloatBinOp {
        public VMFNE_VF() { this(false); }
        protected VMFNE_VF(boolean m) {
            super(m ? "vmfne.vf v1, v2, f0, v0.t" : "vmfne.vf v1, v2, f0", "Vector FP compare not equal (vf)",
                    m ? "011100 0 sssss ttttt 101 fffff 1010111" : "011100 1 sssss ttttt 101 fffff 1010111", true, true);
        }
        @Override protected long compute(Float32 a, Float32 b, Environment e) { return (a.isNaN() || b.isNaN() || Float.intBitsToFloat(a.bits) != Float.intBitsToFloat(b.bits)) ? 1 : 0; }
        public static class Masked extends VMFNE_VF { public Masked() { super(true); } }
    }

    public static class VMFLT_VV extends FloatBinOp {
        public VMFLT_VV() { this(false); }
        protected VMFLT_VV(boolean m) {
            super(m ? "vmflt.vv v1, v2, v3, v0.t" : "vmflt.vv v1, v2, v3", "Vector FP compare less than (vv)",
                    m ? "011011 0 sssss ttttt 001 fffff 1010111" : "011011 1 sssss ttttt 001 fffff 1010111", false, true);
        }
        @Override protected long compute(Float32 a, Float32 b, Environment e) { return (!a.isNaN() && !b.isNaN() && Float.intBitsToFloat(a.bits) < Float.intBitsToFloat(b.bits)) ? 1 : 0; }
        public static class Masked extends VMFLT_VV { public Masked() { super(true); } }
    }

    public static class VMFLT_VF extends FloatBinOp {
        public VMFLT_VF() { this(false); }
        protected VMFLT_VF(boolean m) {
            super(m ? "vmflt.vf v1, v2, f0, v0.t" : "vmflt.vf v1, v2, f0", "Vector FP compare less than (vf)",
                    m ? "011011 0 sssss ttttt 101 fffff 1010111" : "011011 1 sssss ttttt 101 fffff 1010111", true, true);
        }
        @Override protected long compute(Float32 a, Float32 b, Environment e) { return (!a.isNaN() && !b.isNaN() && Float.intBitsToFloat(a.bits) < Float.intBitsToFloat(b.bits)) ? 1 : 0; }
        public static class Masked extends VMFLT_VF { public Masked() { super(true); } }
    }

    public static class VMFLE_VV extends FloatBinOp {
        public VMFLE_VV() { this(false); }
        protected VMFLE_VV(boolean m) {
            super(m ? "vmfle.vv v1, v2, v3, v0.t" : "vmfle.vv v1, v2, v3", "Vector FP compare less or equal (vv)",
                    m ? "011001 0 sssss ttttt 001 fffff 1010111" : "011001 1 sssss ttttt 001 fffff 1010111", false, true);
        }
        @Override protected long compute(Float32 a, Float32 b, Environment e) { return (!a.isNaN() && !b.isNaN() && Float.intBitsToFloat(a.bits) <= Float.intBitsToFloat(b.bits)) ? 1 : 0; }
        public static class Masked extends VMFLE_VV { public Masked() { super(true); } }
    }

    public static class VMFLE_VF extends FloatBinOp {
        public VMFLE_VF() { this(false); }
        protected VMFLE_VF(boolean m) {
            super(m ? "vmfle.vf v1, v2, f0, v0.t" : "vmfle.vf v1, v2, f0", "Vector FP compare less or equal (vf)",
                    m ? "011001 0 sssss ttttt 101 fffff 1010111" : "011001 1 sssss ttttt 101 fffff 1010111", true, true);
        }
        @Override protected long compute(Float32 a, Float32 b, Environment e) { return (!a.isNaN() && !b.isNaN() && Float.intBitsToFloat(a.bits) <= Float.intBitsToFloat(b.bits)) ? 1 : 0; }
        public static class Masked extends VMFLE_VF { public Masked() { super(true); } }
    }

    public static class VMFGT_VF extends FloatBinOp {
        public VMFGT_VF() { this(false); }
        protected VMFGT_VF(boolean m) {
            super(m ? "vmfgt.vf v1, v2, f0, v0.t" : "vmfgt.vf v1, v2, f0", "Vector FP compare greater than (vf)",
                    m ? "011101 0 sssss ttttt 101 fffff 1010111" : "011101 1 sssss ttttt 101 fffff 1010111", true, true);
        }
        @Override protected long compute(Float32 a, Float32 b, Environment e) { return (!a.isNaN() && !b.isNaN() && Float.intBitsToFloat(a.bits) > Float.intBitsToFloat(b.bits)) ? 1 : 0; }
        public static class Masked extends VMFGT_VF { public Masked() { super(true); } }
    }

    public static class VMFGE_VF extends FloatBinOp {
        public VMFGE_VF() { this(false); }
        protected VMFGE_VF(boolean m) {
            super(m ? "vmfge.vf v1, v2, f0, v0.t" : "vmfge.vf v1, v2, f0", "Vector FP compare greater or equal (vf)",
                    m ? "011111 0 sssss ttttt 101 fffff 1010111" : "011111 1 sssss ttttt 101 fffff 1010111", true, true);
        }
        @Override protected long compute(Float32 a, Float32 b, Environment e) { return (!a.isNaN() && !b.isNaN() && Float.intBitsToFloat(a.bits) >= Float.intBitsToFloat(b.bits)) ? 1 : 0; }
        public static class Masked extends VMFGE_VF { public Masked() { super(true); } }
    }

    // --- Unary: sqrt, class, conversions ---
    public static class VFSQRT_V extends FloatUnaryOp {
        public VFSQRT_V() { this(false); }
        protected VFSQRT_V(boolean m) {
            super(m ? "vfsqrt.v v1, v2, v0.t" : "vfsqrt.v v1, v2", "Vector FP square root",
                    m ? "010011 0 sssss 00000 001 fffff 1010111" : "010011 1 sssss 00000 001 fffff 1010111");
        }
        @Override protected int compute(Float32 a, Environment e) { return jsoftfloat.operations.Arithmetic.squareRoot(a, e).bits; }
        public static class Masked extends VFSQRT_V { public Masked() { super(true); } }
    }

    public static class VFCLASS_V extends FloatUnaryOp {
        public VFCLASS_V() { this(false); }
        protected VFCLASS_V(boolean m) {
            super(m ? "vfclass.v v1, v2, v0.t" : "vfclass.v v1, v2", "Vector FP classify",
                    m ? "010011 0 sssss 10000 001 fffff 1010111" : "010011 1 sssss 10000 001 fffff 1010111");
        }
        @Override protected int compute(Float32 a, Environment e) {
            int bits = a.bits;
            boolean neg = (bits & 0x80000000) != 0;
            int exp = (bits >>> 23) & 0xFF;
            int frac = bits & 0x7FFFFF;
            if (exp == 0xFF) {
                if (frac == 0) return neg ? 1 : (1 << 7);
                return (frac & 0x400000) != 0 ? (1 << 9) : (1 << 8);
            }
            if (exp == 0) {
                if (frac == 0) return neg ? (1 << 3) : (1 << 4);
                return neg ? (1 << 2) : (1 << 5);
            }
            return neg ? (1 << 1) : (1 << 6);
        }
        public static class Masked extends VFCLASS_V { public Masked() { super(true); } }
    }

    public static class VFCVT_XU_F_V extends FloatUnaryOp {
        public VFCVT_XU_F_V() { this(false); }
        protected VFCVT_XU_F_V(boolean m) {
            super(m ? "vfcvt.xu.f.v v1, v2, v0.t" : "vfcvt.xu.f.v v1, v2", "Convert float vector to unsigned int",
                    m ? "010010 0 sssss 00000 001 fffff 1010111" : "010010 1 sssss 00000 001 fffff 1010111");
        }
        @Override protected int compute(Float32 a, Environment e) { return jsoftfloat.operations.Conversions.convertToUnsignedInt(a, e, false); }
        public static class Masked extends VFCVT_XU_F_V { public Masked() { super(true); } }
    }

    public static class VFCVT_X_F_V extends FloatUnaryOp {
        public VFCVT_X_F_V() { this(false); }
        protected VFCVT_X_F_V(boolean m) {
            super(m ? "vfcvt.x.f.v v1, v2, v0.t" : "vfcvt.x.f.v v1, v2", "Convert float vector to signed int",
                    m ? "010010 0 sssss 00001 001 fffff 1010111" : "010010 1 sssss 00001 001 fffff 1010111");
        }
        @Override protected int compute(Float32 a, Environment e) { return jsoftfloat.operations.Conversions.convertToInt(a, e, false); }
        public static class Masked extends VFCVT_X_F_V { public Masked() { super(true); } }
    }

    public static class VFCVT_F_XU_V extends FloatUnaryOp {
        public VFCVT_F_XU_V() { this(false); }
        protected VFCVT_F_XU_V(boolean m) {
            super(m ? "vfcvt.f.xu.v v1, v2, v0.t" : "vfcvt.f.xu.v v1, v2", "Convert unsigned int vector to float",
                    m ? "010010 0 sssss 00010 001 fffff 1010111" : "010010 1 sssss 00010 001 fffff 1010111");
        }
        @Override protected int compute(Float32 a, Environment e) {
            return jsoftfloat.operations.Conversions.convertFromInt(BigInteger.valueOf(Integer.toUnsignedLong(a.bits)), e, new Float32(0)).bits;
        }
        public static class Masked extends VFCVT_F_XU_V { public Masked() { super(true); } }
    }

    public static class VFCVT_F_X_V extends FloatUnaryOp {
        public VFCVT_F_X_V() { this(false); }
        protected VFCVT_F_X_V(boolean m) {
            super(m ? "vfcvt.f.x.v v1, v2, v0.t" : "vfcvt.f.x.v v1, v2", "Convert signed int vector to float",
                    m ? "010010 0 sssss 00011 001 fffff 1010111" : "010010 1 sssss 00011 001 fffff 1010111");
        }
        @Override protected int compute(Float32 a, Environment e) {
            return jsoftfloat.operations.Conversions.convertFromInt(BigInteger.valueOf(a.bits), e, new Float32(0)).bits;
        }
        public static class Masked extends VFCVT_F_X_V { public Masked() { super(true); } }
    }

    public static class VFCVT_RTZ_XU_F_V extends FloatUnaryOp {
        public VFCVT_RTZ_XU_F_V() { this(false); }
        protected VFCVT_RTZ_XU_F_V(boolean m) {
            super(m ? "vfcvt.rtz.xu.f.v v1, v2, v0.t" : "vfcvt.rtz.xu.f.v v1, v2", "Convert float vector to unsigned int (rtz)",
                    m ? "010010 0 sssss 00110 001 fffff 1010111" : "010010 1 sssss 00110 001 fffff 1010111");
        }
        @Override protected int compute(Float32 a, Environment e) {
            e.mode = jsoftfloat.RoundingMode.zero;
            return jsoftfloat.operations.Conversions.convertToUnsignedInt(a, e, false);
        }
        public static class Masked extends VFCVT_RTZ_XU_F_V { public Masked() { super(true); } }
    }

    public static class VFCVT_RTZ_X_F_V extends FloatUnaryOp {
        public VFCVT_RTZ_X_F_V() { this(false); }
        protected VFCVT_RTZ_X_F_V(boolean m) {
            super(m ? "vfcvt.rtz.x.f.v v1, v2, v0.t" : "vfcvt.rtz.x.f.v v1, v2", "Convert float vector to signed int (rtz)",
                    m ? "010010 0 sssss 00111 001 fffff 1010111" : "010010 1 sssss 00111 001 fffff 1010111");
        }
        @Override protected int compute(Float32 a, Environment e) {
            e.mode = jsoftfloat.RoundingMode.zero;
            return jsoftfloat.operations.Conversions.convertToInt(a, e, false);
        }
        public static class Masked extends VFCVT_RTZ_X_F_V { public Masked() { super(true); } }
    }

    public static class VFRSQRT7_V extends FloatUnaryOp {
        public VFRSQRT7_V() { this(false); }
        protected VFRSQRT7_V(boolean m) {
            super(m ? "vfrsqrt7.v v1, v2, v0.t" : "vfrsqrt7.v v1, v2", "Vector FP reciprocal sqrt 7-bit estimate",
                    m ? "010011 0 sssss 00100 001 fffff 1010111" : "010011 1 sssss 00100 001 fffff 1010111");
        }
        @Override protected int compute(Float32 a, Environment e) {
            if (a.isNaN()) {
                if (a.isSignalling()) e.flags.add(jsoftfloat.Flags.invalid);
                return 0x7FC00000;
            }
            float f = Float.intBitsToFloat(a.bits);
            if (f == 0.0f) {
                e.flags.add(jsoftfloat.Flags.divByZero);
                return (a.bits & 0x80000000) | 0x7F800000;
            }
            if (f < 0.0f) {
                e.flags.add(jsoftfloat.Flags.invalid);
                return 0x7FC00000;
            }
            if (Float.isInfinite(f)) return 0;
            return Float.floatToRawIntBits((float) (1.0 / Math.sqrt(f)));
        }
        public static class Masked extends VFRSQRT7_V { public Masked() { super(true); } }
    }

    public static class VFREC7_V extends FloatUnaryOp {
        public VFREC7_V() { this(false); }
        protected VFREC7_V(boolean m) {
            super(m ? "vfrec7.v v1, v2, v0.t" : "vfrec7.v v1, v2", "Vector FP reciprocal 7-bit estimate",
                    m ? "010011 0 sssss 00101 001 fffff 1010111" : "010011 1 sssss 00101 001 fffff 1010111");
        }
        @Override protected int compute(Float32 a, Environment e) {
            if (a.isNaN()) {
                if (a.isSignalling()) e.flags.add(jsoftfloat.Flags.invalid);
                return 0x7FC00000;
            }
            float f = Float.intBitsToFloat(a.bits);
            if (f == 0.0f) {
                e.flags.add(jsoftfloat.Flags.divByZero);
                return (a.bits & 0x80000000) | 0x7F800000;
            }
            if (Float.isInfinite(f)) return a.bits & 0x80000000;
            return Float.floatToRawIntBits(1.0f / f);
        }
        public static class Masked extends VFREC7_V { public Masked() { super(true); } }
    }

    // --- Moves & Merge ---
    public static class VFMV_F_S extends BasicInstruction {
        public VFMV_F_S() {
            super("vfmv.f.s f0, v1", "Move vector element 0 to FP scalar register",
                    BasicInstructionFormat.R_FORMAT, "010000 1 sssss 00000 001 fffff 1010111");
        }
        @Override public void simulate(ProgramStatement statement) throws SimulationException {
            checkZve32f(statement);
            int[] ops = statement.getOperands();
            int val = (int) VectorRegisterFile.getElementUnsigned(ops[1], 0, 32);
            FloatingPointRegisterFile.updateRegister(ops[0], val);
            VectorRegisterFile.clearVstart();
        }
    }

    public static class VFMV_S_F extends BasicInstruction {
        public VFMV_S_F() {
            super("vfmv.s.f v1, f0", "Move FP scalar register to vector element 0",
                    BasicInstructionFormat.R_FORMAT, "010000 1 00000 sssss 101 fffff 1010111");
        }
        @Override public void simulate(ProgramStatement statement) throws SimulationException {
            checkZve32f(statement);
            int[] ops = statement.getOperands();
            int vl = VectorRegisterFile.getVl();
            int vstart = VectorRegisterFile.getVstart();
            if (vl > 0 && vstart == 0) {
                VectorRegisterFile.saveForBackStep(ops[0]);
                VectorRegisterFile.setElement(ops[0], 0, 32, FloatingPointRegisterFile.getValue(ops[1]) & 0xFFFFFFFFL);
                VectorRegisterFile.notifyWrite(ops[0], 1);
            }
            VectorRegisterFile.clearVstart();
        }
    }

    public static class VFMV_V_F extends BasicInstruction {
        public VFMV_V_F() {
            super("vfmv.v.f v1, f0", "FP scalar-to-vector splat",
                    BasicInstructionFormat.R_FORMAT, "010111 1 00000 sssss 101 fffff 1010111");
        }
        @Override public void simulate(ProgramStatement statement) throws SimulationException {
            checkZve32f(statement);
            int[] ops = statement.getOperands();
            int vd = ops[0];
            long val = FloatingPointRegisterFile.getValue(ops[1]) & 0xFFFFFFFFL;
            int vl = VectorRegisterFile.getVl();
            int vstart = VectorRegisterFile.getVstart();
            if (vstart >= vl) { VectorRegisterFile.clearVstart(); return; }
            int numRegs = VectorRegisterFile.getNumRegsInGroup();
            VectorRegisterFile.saveGroupForBackStep(vd, numRegs);
            for (int i = vstart; i < vl; i++) {
                VectorRegisterFile.setElement(vd, i, 32, val);
            }
            VectorRegisterFile.notifyWrite(vd, numRegs);
            VectorRegisterFile.clearVstart();
        }
    }

    public static class VFMERGE_VFM extends BasicInstruction {
        public VFMERGE_VFM() {
            super("vfmerge.vfm v1, v2, f0, v0", "Vector FP merge (vfm)",
                    BasicInstructionFormat.R_FORMAT, "010111 0 sssss ttttt 101 fffff 1010111");
        }
        @Override public void simulate(ProgramStatement statement) throws SimulationException {
            checkZve32f(statement);
            int[] ops = statement.getOperands();
            if (ops[3] != 0) throw new SimulationException(statement, "vfmerge mask register must be v0");
            int vd = ops[0], vs2 = ops[1];
            long scalar = FloatingPointRegisterFile.getValue(ops[2]) & 0xFFFFFFFFL;
            int vl = VectorRegisterFile.getVl();
            int vstart = VectorRegisterFile.getVstart();
            if (vstart >= vl) { VectorRegisterFile.clearVstart(); return; }
            int numRegs = VectorRegisterFile.getNumRegsInGroup();
            VectorRegisterFile.saveGroupForBackStep(vd, numRegs);
            for (int i = vstart; i < vl; i++) {
                long val = VectorRegisterFile.getMaskBit(0, i) ? scalar : VectorRegisterFile.getElementUnsigned(vs2, i, 32);
                VectorRegisterFile.setElement(vd, i, 32, val);
            }
            VectorRegisterFile.notifyWrite(vd, numRegs);
            VectorRegisterFile.clearVstart();
        }
    }
}
