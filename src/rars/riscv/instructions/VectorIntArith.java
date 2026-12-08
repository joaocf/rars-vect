package rars.riscv.instructions;

import rars.riscv.instructions.VectorArithBase.IntArith;
import rars.riscv.instructions.VectorArithBase.IntMac;
import rars.riscv.instructions.VectorArithBase.SrcType;

/**
 * RVV 1.0 Vector Integer Arithmetic, Logic, Shift, Compare, Mul/Div, and MAC instructions.
 */
public final class VectorIntArith {
    private VectorIntArith() {
    }

    // --- Addition & Subtraction ---
    public static class VADD_VV extends IntArith {
        public VADD_VV() { this(false); }
        protected VADD_VV(boolean m) {
            super(m ? "vadd.vv v1, v2, v3, v0.t" : "vadd.vv v1, v2, v3", "Vector integer add (vv)",
                    m ? "000000 0 sssss ttttt 000 fffff 1010111" : "000000 1 sssss ttttt 000 fffff 1010111",
                    SrcType.VV, false, true);
        }
        @Override protected long compute(long a, long b, int sew) { return a + b; }
        public static class Masked extends VADD_VV { public Masked() { super(true); } }
    }

    public static class VADD_VX extends IntArith {
        public VADD_VX() { this(false); }
        protected VADD_VX(boolean m) {
            super(m ? "vadd.vx v1, v2, t0, v0.t" : "vadd.vx v1, v2, t0", "Vector integer add (vx)",
                    m ? "000000 0 sssss ttttt 100 fffff 1010111" : "000000 1 sssss ttttt 100 fffff 1010111",
                    SrcType.VX, false, true);
        }
        @Override protected long compute(long a, long b, int sew) { return a + b; }
        public static class Masked extends VADD_VX { public Masked() { super(true); } }
    }

    public static class VADD_VI extends IntArith {
        public VADD_VI() { this(false); }
        protected VADD_VI(boolean m) {
            super(m ? "vadd.vi v1, v2, -1, v0.t" : "vadd.vi v1, v2, -1", "Vector integer add (vi)",
                    m ? "000000 0 sssss ttttt 011 fffff 1010111" : "000000 1 sssss ttttt 011 fffff 1010111",
                    SrcType.VI, false, true);
        }
        @Override protected long compute(long a, long b, int sew) { return a + b; }
        public static class Masked extends VADD_VI { public Masked() { super(true); } }
    }

    public static class VSUB_VV extends IntArith {
        public VSUB_VV() { this(false); }
        protected VSUB_VV(boolean m) {
            super(m ? "vsub.vv v1, v2, v3, v0.t" : "vsub.vv v1, v2, v3", "Vector integer subtract (vv)",
                    m ? "000010 0 sssss ttttt 000 fffff 1010111" : "000010 1 sssss ttttt 000 fffff 1010111",
                    SrcType.VV, false, true);
        }
        @Override protected long compute(long a, long b, int sew) { return a - b; }
        public static class Masked extends VSUB_VV { public Masked() { super(true); } }
    }

    public static class VSUB_VX extends IntArith {
        public VSUB_VX() { this(false); }
        protected VSUB_VX(boolean m) {
            super(m ? "vsub.vx v1, v2, t0, v0.t" : "vsub.vx v1, v2, t0", "Vector integer subtract (vx)",
                    m ? "000010 0 sssss ttttt 100 fffff 1010111" : "000010 1 sssss ttttt 100 fffff 1010111",
                    SrcType.VX, false, true);
        }
        @Override protected long compute(long a, long b, int sew) { return a - b; }
        public static class Masked extends VSUB_VX { public Masked() { super(true); } }
    }

    public static class VRSUB_VX extends IntArith {
        public VRSUB_VX() { this(false); }
        protected VRSUB_VX(boolean m) {
            super(m ? "vrsub.vx v1, v2, t0, v0.t" : "vrsub.vx v1, v2, t0", "Vector integer reverse subtract (vx)",
                    m ? "000011 0 sssss ttttt 100 fffff 1010111" : "000011 1 sssss ttttt 100 fffff 1010111",
                    SrcType.VX, false, true);
        }
        @Override protected long compute(long a, long b, int sew) { return b - a; }
        public static class Masked extends VRSUB_VX { public Masked() { super(true); } }
    }

    public static class VRSUB_VI extends IntArith {
        public VRSUB_VI() { this(false); }
        protected VRSUB_VI(boolean m) {
            super(m ? "vrsub.vi v1, v2, -1, v0.t" : "vrsub.vi v1, v2, -1", "Vector integer reverse subtract (vi)",
                    m ? "000011 0 sssss ttttt 011 fffff 1010111" : "000011 1 sssss ttttt 011 fffff 1010111",
                    SrcType.VI, false, true);
        }
        @Override protected long compute(long a, long b, int sew) { return b - a; }
        public static class Masked extends VRSUB_VI { public Masked() { super(true); } }
    }

    // --- Bitwise Logical ---
    public static class VAND_VV extends IntArith {
        public VAND_VV() { this(false); }
        protected VAND_VV(boolean m) {
            super(m ? "vand.vv v1, v2, v3, v0.t" : "vand.vv v1, v2, v3", "Vector bitwise AND (vv)",
                    m ? "001001 0 sssss ttttt 000 fffff 1010111" : "001001 1 sssss ttttt 000 fffff 1010111",
                    SrcType.VV, false, false);
        }
        @Override protected long compute(long a, long b, int sew) { return a & b; }
        public static class Masked extends VAND_VV { public Masked() { super(true); } }
    }

    public static class VAND_VX extends IntArith {
        public VAND_VX() { this(false); }
        protected VAND_VX(boolean m) {
            super(m ? "vand.vx v1, v2, t0, v0.t" : "vand.vx v1, v2, t0", "Vector bitwise AND (vx)",
                    m ? "001001 0 sssss ttttt 100 fffff 1010111" : "001001 1 sssss ttttt 100 fffff 1010111",
                    SrcType.VX, false, false);
        }
        @Override protected long compute(long a, long b, int sew) { return a & b; }
        public static class Masked extends VAND_VX { public Masked() { super(true); } }
    }

    public static class VAND_VI extends IntArith {
        public VAND_VI() { this(false); }
        protected VAND_VI(boolean m) {
            super(m ? "vand.vi v1, v2, -1, v0.t" : "vand.vi v1, v2, -1", "Vector bitwise AND (vi)",
                    m ? "001001 0 sssss ttttt 011 fffff 1010111" : "001001 1 sssss ttttt 011 fffff 1010111",
                    SrcType.VI, false, false);
        }
        @Override protected long compute(long a, long b, int sew) { return a & b; }
        public static class Masked extends VAND_VI { public Masked() { super(true); } }
    }

    public static class VOR_VV extends IntArith {
        public VOR_VV() { this(false); }
        protected VOR_VV(boolean m) {
            super(m ? "vor.vv v1, v2, v3, v0.t" : "vor.vv v1, v2, v3", "Vector bitwise OR (vv)",
                    m ? "001010 0 sssss ttttt 000 fffff 1010111" : "001010 1 sssss ttttt 000 fffff 1010111",
                    SrcType.VV, false, false);
        }
        @Override protected long compute(long a, long b, int sew) { return a | b; }
        public static class Masked extends VOR_VV { public Masked() { super(true); } }
    }

    public static class VOR_VX extends IntArith {
        public VOR_VX() { this(false); }
        protected VOR_VX(boolean m) {
            super(m ? "vor.vx v1, v2, t0, v0.t" : "vor.vx v1, v2, t0", "Vector bitwise OR (vx)",
                    m ? "001010 0 sssss ttttt 100 fffff 1010111" : "001010 1 sssss ttttt 100 fffff 1010111",
                    SrcType.VX, false, false);
        }
        @Override protected long compute(long a, long b, int sew) { return a | b; }
        public static class Masked extends VOR_VX { public Masked() { super(true); } }
    }

    public static class VOR_VI extends IntArith {
        public VOR_VI() { this(false); }
        protected VOR_VI(boolean m) {
            super(m ? "vor.vi v1, v2, -1, v0.t" : "vor.vi v1, v2, -1", "Vector bitwise OR (vi)",
                    m ? "001010 0 sssss ttttt 011 fffff 1010111" : "001010 1 sssss ttttt 011 fffff 1010111",
                    SrcType.VI, false, false);
        }
        @Override protected long compute(long a, long b, int sew) { return a | b; }
        public static class Masked extends VOR_VI { public Masked() { super(true); } }
    }

    public static class VXOR_VV extends IntArith {
        public VXOR_VV() { this(false); }
        protected VXOR_VV(boolean m) {
            super(m ? "vxor.vv v1, v2, v3, v0.t" : "vxor.vv v1, v2, v3", "Vector bitwise XOR (vv)",
                    m ? "001011 0 sssss ttttt 000 fffff 1010111" : "001011 1 sssss ttttt 000 fffff 1010111",
                    SrcType.VV, false, false);
        }
        @Override protected long compute(long a, long b, int sew) { return a ^ b; }
        public static class Masked extends VXOR_VV { public Masked() { super(true); } }
    }

    public static class VXOR_VX extends IntArith {
        public VXOR_VX() { this(false); }
        protected VXOR_VX(boolean m) {
            super(m ? "vxor.vx v1, v2, t0, v0.t" : "vxor.vx v1, v2, t0", "Vector bitwise XOR (vx)",
                    m ? "001011 0 sssss ttttt 100 fffff 1010111" : "001011 1 sssss ttttt 100 fffff 1010111",
                    SrcType.VX, false, false);
        }
        @Override protected long compute(long a, long b, int sew) { return a ^ b; }
        public static class Masked extends VXOR_VX { public Masked() { super(true); } }
    }

    public static class VXOR_VI extends IntArith {
        public VXOR_VI() { this(false); }
        protected VXOR_VI(boolean m) {
            super(m ? "vxor.vi v1, v2, -1, v0.t" : "vxor.vi v1, v2, -1", "Vector bitwise XOR (vi)",
                    m ? "001011 0 sssss ttttt 011 fffff 1010111" : "001011 1 sssss ttttt 011 fffff 1010111",
                    SrcType.VI, false, false);
        }
        @Override protected long compute(long a, long b, int sew) { return a ^ b; }
        public static class Masked extends VXOR_VI { public Masked() { super(true); } }
    }

    // --- Shifts ---
    public static class VSLL_VV extends IntArith {
        public VSLL_VV() { this(false); }
        protected VSLL_VV(boolean m) {
            super(m ? "vsll.vv v1, v2, v3, v0.t" : "vsll.vv v1, v2, v3", "Vector shift left logical (vv)",
                    m ? "100101 0 sssss ttttt 000 fffff 1010111" : "100101 1 sssss ttttt 000 fffff 1010111",
                    SrcType.VV, false, false);
        }
        @Override protected long compute(long a, long b, int sew) { return a << (b & VectorArithBase.shiftMask(sew)); }
        public static class Masked extends VSLL_VV { public Masked() { super(true); } }
    }

    public static class VSLL_VX extends IntArith {
        public VSLL_VX() { this(false); }
        protected VSLL_VX(boolean m) {
            super(m ? "vsll.vx v1, v2, t0, v0.t" : "vsll.vx v1, v2, t0", "Vector shift left logical (vx)",
                    m ? "100101 0 sssss ttttt 100 fffff 1010111" : "100101 1 sssss ttttt 100 fffff 1010111",
                    SrcType.VX, false, false);
        }
        @Override protected long compute(long a, long b, int sew) { return a << (b & VectorArithBase.shiftMask(sew)); }
        public static class Masked extends VSLL_VX { public Masked() { super(true); } }
    }

    public static class VSLL_VI extends IntArith {
        public VSLL_VI() { this(false); }
        protected VSLL_VI(boolean m) {
            super(m ? "vsll.vi v1, v2, 4, v0.t" : "vsll.vi v1, v2, 4", "Vector shift left logical (vi)",
                    m ? "100101 0 sssss ttttt 011 fffff 1010111" : "100101 1 sssss ttttt 011 fffff 1010111",
                    SrcType.VI, false, false);
        }
        @Override protected long compute(long a, long b, int sew) { return a << (b & VectorArithBase.shiftMask(sew)); }
        public static class Masked extends VSLL_VI { public Masked() { super(true); } }
    }

    public static class VSRL_VV extends IntArith {
        public VSRL_VV() { this(false); }
        protected VSRL_VV(boolean m) {
            super(m ? "vsrl.vv v1, v2, v3, v0.t" : "vsrl.vv v1, v2, v3", "Vector shift right logical (vv)",
                    m ? "101000 0 sssss ttttt 000 fffff 1010111" : "101000 1 sssss ttttt 000 fffff 1010111",
                    SrcType.VV, false, false);
        }
        @Override protected long compute(long a, long b, int sew) { return a >>> (b & VectorArithBase.shiftMask(sew)); }
        public static class Masked extends VSRL_VV { public Masked() { super(true); } }
    }

    public static class VSRL_VX extends IntArith {
        public VSRL_VX() { this(false); }
        protected VSRL_VX(boolean m) {
            super(m ? "vsrl.vx v1, v2, t0, v0.t" : "vsrl.vx v1, v2, t0", "Vector shift right logical (vx)",
                    m ? "101000 0 sssss ttttt 100 fffff 1010111" : "101000 1 sssss ttttt 100 fffff 1010111",
                    SrcType.VX, false, false);
        }
        @Override protected long compute(long a, long b, int sew) { return a >>> (b & VectorArithBase.shiftMask(sew)); }
        public static class Masked extends VSRL_VX { public Masked() { super(true); } }
    }

    public static class VSRL_VI extends IntArith {
        public VSRL_VI() { this(false); }
        protected VSRL_VI(boolean m) {
            super(m ? "vsrl.vi v1, v2, 4, v0.t" : "vsrl.vi v1, v2, 4", "Vector shift right logical (vi)",
                    m ? "101000 0 sssss ttttt 011 fffff 1010111" : "101000 1 sssss ttttt 011 fffff 1010111",
                    SrcType.VI, false, false);
        }
        @Override protected long compute(long a, long b, int sew) { return a >>> (b & VectorArithBase.shiftMask(sew)); }
        public static class Masked extends VSRL_VI { public Masked() { super(true); } }
    }

    public static class VSRA_VV extends IntArith {
        public VSRA_VV() { this(false); }
        protected VSRA_VV(boolean m) {
            super(m ? "vsra.vv v1, v2, v3, v0.t" : "vsra.vv v1, v2, v3", "Vector shift right arithmetic (vv)",
                    m ? "101001 0 sssss ttttt 000 fffff 1010111" : "101001 1 sssss ttttt 000 fffff 1010111",
                    SrcType.VV, false, true);
        }
        @Override protected long compute(long a, long b, int sew) { return a >> (b & VectorArithBase.shiftMask(sew)); }
        public static class Masked extends VSRA_VV { public Masked() { super(true); } }
    }

    public static class VSRA_VX extends IntArith {
        public VSRA_VX() { this(false); }
        protected VSRA_VX(boolean m) {
            super(m ? "vsra.vx v1, v2, t0, v0.t" : "vsra.vx v1, v2, t0", "Vector shift right arithmetic (vx)",
                    m ? "101001 0 sssss ttttt 100 fffff 1010111" : "101001 1 sssss ttttt 100 fffff 1010111",
                    SrcType.VX, false, true);
        }
        @Override protected long compute(long a, long b, int sew) { return a >> (b & VectorArithBase.shiftMask(sew)); }
        public static class Masked extends VSRA_VX { public Masked() { super(true); } }
    }

    public static class VSRA_VI extends IntArith {
        public VSRA_VI() { this(false); }
        protected VSRA_VI(boolean m) {
            super(m ? "vsra.vi v1, v2, 4, v0.t" : "vsra.vi v1, v2, 4", "Vector shift right arithmetic (vi)",
                    m ? "101001 0 sssss ttttt 011 fffff 1010111" : "101001 1 sssss ttttt 011 fffff 1010111",
                    SrcType.VI, false, true);
        }
        @Override protected long compute(long a, long b, int sew) { return a >> (b & VectorArithBase.shiftMask(sew)); }
        public static class Masked extends VSRA_VI { public Masked() { super(true); } }
    }

    // --- Min / Max ---
    public static class VMINU_VV extends IntArith {
        public VMINU_VV() { this(false); }
        protected VMINU_VV(boolean m) {
            super(m ? "vminu.vv v1, v2, v3, v0.t" : "vminu.vv v1, v2, v3", "Vector unsigned minimum (vv)",
                    m ? "000100 0 sssss ttttt 000 fffff 1010111" : "000100 1 sssss ttttt 000 fffff 1010111",
                    SrcType.VV, false, false);
        }
        @Override protected long compute(long a, long b, int sew) { return Math.min(a, b); }
        public static class Masked extends VMINU_VV { public Masked() { super(true); } }
    }

    public static class VMINU_VX extends IntArith {
        public VMINU_VX() { this(false); }
        protected VMINU_VX(boolean m) {
            super(m ? "vminu.vx v1, v2, t0, v0.t" : "vminu.vx v1, v2, t0", "Vector unsigned minimum (vx)",
                    m ? "000100 0 sssss ttttt 100 fffff 1010111" : "000100 1 sssss ttttt 100 fffff 1010111",
                    SrcType.VX, false, false);
        }
        @Override protected long compute(long a, long b, int sew) { return Math.min(a, b); }
        public static class Masked extends VMINU_VX { public Masked() { super(true); } }
    }

    public static class VMIN_VV extends IntArith {
        public VMIN_VV() { this(false); }
        protected VMIN_VV(boolean m) {
            super(m ? "vmin.vv v1, v2, v3, v0.t" : "vmin.vv v1, v2, v3", "Vector signed minimum (vv)",
                    m ? "000101 0 sssss ttttt 000 fffff 1010111" : "000101 1 sssss ttttt 000 fffff 1010111",
                    SrcType.VV, false, true);
        }
        @Override protected long compute(long a, long b, int sew) { return Math.min(a, b); }
        public static class Masked extends VMIN_VV { public Masked() { super(true); } }
    }

    public static class VMIN_VX extends IntArith {
        public VMIN_VX() { this(false); }
        protected VMIN_VX(boolean m) {
            super(m ? "vmin.vx v1, v2, t0, v0.t" : "vmin.vx v1, v2, t0", "Vector signed minimum (vx)",
                    m ? "000101 0 sssss ttttt 100 fffff 1010111" : "000101 1 sssss ttttt 100 fffff 1010111",
                    SrcType.VX, false, true);
        }
        @Override protected long compute(long a, long b, int sew) { return Math.min(a, b); }
        public static class Masked extends VMIN_VX { public Masked() { super(true); } }
    }

    public static class VMAXU_VV extends IntArith {
        public VMAXU_VV() { this(false); }
        protected VMAXU_VV(boolean m) {
            super(m ? "vmaxu.vv v1, v2, v3, v0.t" : "vmaxu.vv v1, v2, v3", "Vector unsigned maximum (vv)",
                    m ? "000110 0 sssss ttttt 000 fffff 1010111" : "000110 1 sssss ttttt 000 fffff 1010111",
                    SrcType.VV, false, false);
        }
        @Override protected long compute(long a, long b, int sew) { return Math.max(a, b); }
        public static class Masked extends VMAXU_VV { public Masked() { super(true); } }
    }

    public static class VMAXU_VX extends IntArith {
        public VMAXU_VX() { this(false); }
        protected VMAXU_VX(boolean m) {
            super(m ? "vmaxu.vx v1, v2, t0, v0.t" : "vmaxu.vx v1, v2, t0", "Vector unsigned maximum (vx)",
                    m ? "000110 0 sssss ttttt 100 fffff 1010111" : "000110 1 sssss ttttt 100 fffff 1010111",
                    SrcType.VX, false, false);
        }
        @Override protected long compute(long a, long b, int sew) { return Math.max(a, b); }
        public static class Masked extends VMAXU_VX { public Masked() { super(true); } }
    }

    public static class VMAX_VV extends IntArith {
        public VMAX_VV() { this(false); }
        protected VMAX_VV(boolean m) {
            super(m ? "vmax.vv v1, v2, v3, v0.t" : "vmax.vv v1, v2, v3", "Vector signed maximum (vv)",
                    m ? "000111 0 sssss ttttt 000 fffff 1010111" : "000111 1 sssss ttttt 000 fffff 1010111",
                    SrcType.VV, false, true);
        }
        @Override protected long compute(long a, long b, int sew) { return Math.max(a, b); }
        public static class Masked extends VMAX_VV { public Masked() { super(true); } }
    }

    public static class VMAX_VX extends IntArith {
        public VMAX_VX() { this(false); }
        protected VMAX_VX(boolean m) {
            super(m ? "vmax.vx v1, v2, t0, v0.t" : "vmax.vx v1, v2, t0", "Vector signed maximum (vx)",
                    m ? "000111 0 sssss ttttt 100 fffff 1010111" : "000111 1 sssss ttttt 100 fffff 1010111",
                    SrcType.VX, false, true);
        }
        @Override protected long compute(long a, long b, int sew) { return Math.max(a, b); }
        public static class Masked extends VMAX_VX { public Masked() { super(true); } }
    }

    // --- Comparisons ---
    public static class VMSEQ_VV extends IntArith {
        public VMSEQ_VV() { this(false); }
        protected VMSEQ_VV(boolean m) {
            super(m ? "vmseq.vv v1, v2, v3, v0.t" : "vmseq.vv v1, v2, v3", "Vector compare equal (vv)",
                    m ? "011000 0 sssss ttttt 000 fffff 1010111" : "011000 1 sssss ttttt 000 fffff 1010111",
                    SrcType.VV, true, false);
        }
        @Override protected long compute(long a, long b, int sew) { return a == b ? 1 : 0; }
        public static class Masked extends VMSEQ_VV { public Masked() { super(true); } }
    }

    public static class VMSEQ_VX extends IntArith {
        public VMSEQ_VX() { this(false); }
        protected VMSEQ_VX(boolean m) {
            super(m ? "vmseq.vx v1, v2, t0, v0.t" : "vmseq.vx v1, v2, t0", "Vector compare equal (vx)",
                    m ? "011000 0 sssss ttttt 100 fffff 1010111" : "011000 1 sssss ttttt 100 fffff 1010111",
                    SrcType.VX, true, false);
        }
        @Override protected long compute(long a, long b, int sew) { return a == b ? 1 : 0; }
        public static class Masked extends VMSEQ_VX { public Masked() { super(true); } }
    }

    public static class VMSEQ_VI extends IntArith {
        public VMSEQ_VI() { this(false); }
        protected VMSEQ_VI(boolean m) {
            super(m ? "vmseq.vi v1, v2, -1, v0.t" : "vmseq.vi v1, v2, -1", "Vector compare equal (vi)",
                    m ? "011000 0 sssss ttttt 011 fffff 1010111" : "011000 1 sssss ttttt 011 fffff 1010111",
                    SrcType.VI, true, false);
        }
        @Override protected long compute(long a, long b, int sew) { return a == b ? 1 : 0; }
        public static class Masked extends VMSEQ_VI { public Masked() { super(true); } }
    }

    public static class VMSNE_VV extends IntArith {
        public VMSNE_VV() { this(false); }
        protected VMSNE_VV(boolean m) {
            super(m ? "vmsne.vv v1, v2, v3, v0.t" : "vmsne.vv v1, v2, v3", "Vector compare not equal (vv)",
                    m ? "011001 0 sssss ttttt 000 fffff 1010111" : "011001 1 sssss ttttt 000 fffff 1010111",
                    SrcType.VV, true, false);
        }
        @Override protected long compute(long a, long b, int sew) { return a != b ? 1 : 0; }
        public static class Masked extends VMSNE_VV { public Masked() { super(true); } }
    }

    public static class VMSNE_VX extends IntArith {
        public VMSNE_VX() { this(false); }
        protected VMSNE_VX(boolean m) {
            super(m ? "vmsne.vx v1, v2, t0, v0.t" : "vmsne.vx v1, v2, t0", "Vector compare not equal (vx)",
                    m ? "011001 0 sssss ttttt 100 fffff 1010111" : "011001 1 sssss ttttt 100 fffff 1010111",
                    SrcType.VX, true, false);
        }
        @Override protected long compute(long a, long b, int sew) { return a != b ? 1 : 0; }
        public static class Masked extends VMSNE_VX { public Masked() { super(true); } }
    }

    public static class VMSNE_VI extends IntArith {
        public VMSNE_VI() { this(false); }
        protected VMSNE_VI(boolean m) {
            super(m ? "vmsne.vi v1, v2, -1, v0.t" : "vmsne.vi v1, v2, -1", "Vector compare not equal (vi)",
                    m ? "011001 0 sssss ttttt 011 fffff 1010111" : "011001 1 sssss ttttt 011 fffff 1010111",
                    SrcType.VI, true, false);
        }
        @Override protected long compute(long a, long b, int sew) { return a != b ? 1 : 0; }
        public static class Masked extends VMSNE_VI { public Masked() { super(true); } }
    }

    public static class VMSLTU_VV extends IntArith {
        public VMSLTU_VV() { this(false); }
        protected VMSLTU_VV(boolean m) {
            super(m ? "vmsltu.vv v1, v2, v3, v0.t" : "vmsltu.vv v1, v2, v3", "Vector compare unsigned less than (vv)",
                    m ? "011010 0 sssss ttttt 000 fffff 1010111" : "011010 1 sssss ttttt 000 fffff 1010111",
                    SrcType.VV, true, false);
        }
        @Override protected long compute(long a, long b, int sew) { return a < b ? 1 : 0; }
        public static class Masked extends VMSLTU_VV { public Masked() { super(true); } }
    }

    public static class VMSLTU_VX extends IntArith {
        public VMSLTU_VX() { this(false); }
        protected VMSLTU_VX(boolean m) {
            super(m ? "vmsltu.vx v1, v2, t0, v0.t" : "vmsltu.vx v1, v2, t0", "Vector compare unsigned less than (vx)",
                    m ? "011010 0 sssss ttttt 100 fffff 1010111" : "011010 1 sssss ttttt 100 fffff 1010111",
                    SrcType.VX, true, false);
        }
        @Override protected long compute(long a, long b, int sew) { return a < b ? 1 : 0; }
        public static class Masked extends VMSLTU_VX { public Masked() { super(true); } }
    }

    public static class VMSLT_VV extends IntArith {
        public VMSLT_VV() { this(false); }
        protected VMSLT_VV(boolean m) {
            super(m ? "vmslt.vv v1, v2, v3, v0.t" : "vmslt.vv v1, v2, v3", "Vector compare signed less than (vv)",
                    m ? "011011 0 sssss ttttt 000 fffff 1010111" : "011011 1 sssss ttttt 000 fffff 1010111",
                    SrcType.VV, true, true);
        }
        @Override protected long compute(long a, long b, int sew) { return a < b ? 1 : 0; }
        public static class Masked extends VMSLT_VV { public Masked() { super(true); } }
    }

    public static class VMSLT_VX extends IntArith {
        public VMSLT_VX() { this(false); }
        protected VMSLT_VX(boolean m) {
            super(m ? "vmslt.vx v1, v2, t0, v0.t" : "vmslt.vx v1, v2, t0", "Vector compare signed less than (vx)",
                    m ? "011011 0 sssss ttttt 100 fffff 1010111" : "011011 1 sssss ttttt 100 fffff 1010111",
                    SrcType.VX, true, true);
        }
        @Override protected long compute(long a, long b, int sew) { return a < b ? 1 : 0; }
        public static class Masked extends VMSLT_VX { public Masked() { super(true); } }
    }

    public static class VMSLEU_VV extends IntArith {
        public VMSLEU_VV() { this(false); }
        protected VMSLEU_VV(boolean m) {
            super(m ? "vmsleu.vv v1, v2, v3, v0.t" : "vmsleu.vv v1, v2, v3", "Vector compare unsigned less or equal (vv)",
                    m ? "011100 0 sssss ttttt 000 fffff 1010111" : "011100 1 sssss ttttt 000 fffff 1010111",
                    SrcType.VV, true, false);
        }
        @Override protected long compute(long a, long b, int sew) { return a <= b ? 1 : 0; }
        public static class Masked extends VMSLEU_VV { public Masked() { super(true); } }
    }

    public static class VMSLEU_VX extends IntArith {
        public VMSLEU_VX() { this(false); }
        protected VMSLEU_VX(boolean m) {
            super(m ? "vmsleu.vx v1, v2, t0, v0.t" : "vmsleu.vx v1, v2, t0", "Vector compare unsigned less or equal (vx)",
                    m ? "011100 0 sssss ttttt 100 fffff 1010111" : "011100 1 sssss ttttt 100 fffff 1010111",
                    SrcType.VX, true, false);
        }
        @Override protected long compute(long a, long b, int sew) { return a <= b ? 1 : 0; }
        public static class Masked extends VMSLEU_VX { public Masked() { super(true); } }
    }

    public static class VMSLEU_VI extends IntArith {
        public VMSLEU_VI() { this(false); }
        protected VMSLEU_VI(boolean m) {
            super(m ? "vmsleu.vi v1, v2, -1, v0.t" : "vmsleu.vi v1, v2, -1", "Vector compare unsigned less or equal (vi)",
                    m ? "011100 0 sssss ttttt 011 fffff 1010111" : "011100 1 sssss ttttt 011 fffff 1010111",
                    SrcType.VI, true, false);
        }
        @Override protected long compute(long a, long b, int sew) { return a <= b ? 1 : 0; }
        public static class Masked extends VMSLEU_VI { public Masked() { super(true); } }
    }

    public static class VMSLE_VV extends IntArith {
        public VMSLE_VV() { this(false); }
        protected VMSLE_VV(boolean m) {
            super(m ? "vmsle.vv v1, v2, v3, v0.t" : "vmsle.vv v1, v2, v3", "Vector compare signed less or equal (vv)",
                    m ? "011101 0 sssss ttttt 000 fffff 1010111" : "011101 1 sssss ttttt 000 fffff 1010111",
                    SrcType.VV, true, true);
        }
        @Override protected long compute(long a, long b, int sew) { return a <= b ? 1 : 0; }
        public static class Masked extends VMSLE_VV { public Masked() { super(true); } }
    }

    public static class VMSLE_VX extends IntArith {
        public VMSLE_VX() { this(false); }
        protected VMSLE_VX(boolean m) {
            super(m ? "vmsle.vx v1, v2, t0, v0.t" : "vmsle.vx v1, v2, t0", "Vector compare signed less or equal (vx)",
                    m ? "011101 0 sssss ttttt 100 fffff 1010111" : "011101 1 sssss ttttt 100 fffff 1010111",
                    SrcType.VX, true, true);
        }
        @Override protected long compute(long a, long b, int sew) { return a <= b ? 1 : 0; }
        public static class Masked extends VMSLE_VX { public Masked() { super(true); } }
    }

    public static class VMSLE_VI extends IntArith {
        public VMSLE_VI() { this(false); }
        protected VMSLE_VI(boolean m) {
            super(m ? "vmsle.vi v1, v2, -1, v0.t" : "vmsle.vi v1, v2, -1", "Vector compare signed less or equal (vi)",
                    m ? "011101 0 sssss ttttt 011 fffff 1010111" : "011101 1 sssss ttttt 011 fffff 1010111",
                    SrcType.VI, true, true);
        }
        @Override protected long compute(long a, long b, int sew) { return a <= b ? 1 : 0; }
        public static class Masked extends VMSLE_VI { public Masked() { super(true); } }
    }

    public static class VMSGTU_VX extends IntArith {
        public VMSGTU_VX() { this(false); }
        protected VMSGTU_VX(boolean m) {
            super(m ? "vmsgtu.vx v1, v2, t0, v0.t" : "vmsgtu.vx v1, v2, t0", "Vector compare unsigned greater than (vx)",
                    m ? "011110 0 sssss ttttt 100 fffff 1010111" : "011110 1 sssss ttttt 100 fffff 1010111",
                    SrcType.VX, true, false);
        }
        @Override protected long compute(long a, long b, int sew) { return a > b ? 1 : 0; }
        public static class Masked extends VMSGTU_VX { public Masked() { super(true); } }
    }

    public static class VMSGTU_VI extends IntArith {
        public VMSGTU_VI() { this(false); }
        protected VMSGTU_VI(boolean m) {
            super(m ? "vmsgtu.vi v1, v2, -1, v0.t" : "vmsgtu.vi v1, v2, -1", "Vector compare unsigned greater than (vi)",
                    m ? "011110 0 sssss ttttt 011 fffff 1010111" : "011110 1 sssss ttttt 011 fffff 1010111",
                    SrcType.VI, true, false);
        }
        @Override protected long compute(long a, long b, int sew) { return a > b ? 1 : 0; }
        public static class Masked extends VMSGTU_VI { public Masked() { super(true); } }
    }

    public static class VMSGT_VX extends IntArith {
        public VMSGT_VX() { this(false); }
        protected VMSGT_VX(boolean m) {
            super(m ? "vmsgt.vx v1, v2, t0, v0.t" : "vmsgt.vx v1, v2, t0", "Vector compare signed greater than (vx)",
                    m ? "011111 0 sssss ttttt 100 fffff 1010111" : "011111 1 sssss ttttt 100 fffff 1010111",
                    SrcType.VX, true, true);
        }
        @Override protected long compute(long a, long b, int sew) { return a > b ? 1 : 0; }
        public static class Masked extends VMSGT_VX { public Masked() { super(true); } }
    }

    public static class VMSGT_VI extends IntArith {
        public VMSGT_VI() { this(false); }
        protected VMSGT_VI(boolean m) {
            super(m ? "vmsgt.vi v1, v2, -1, v0.t" : "vmsgt.vi v1, v2, -1", "Vector compare signed greater than (vi)",
                    m ? "011111 0 sssss ttttt 011 fffff 1010111" : "011111 1 sssss ttttt 011 fffff 1010111",
                    SrcType.VI, true, true);
        }
        @Override protected long compute(long a, long b, int sew) { return a > b ? 1 : 0; }
        public static class Masked extends VMSGT_VI { public Masked() { super(true); } }
    }

    // --- Multiply & Divide (OPMVV / OPMVX) ---
    public static class VMUL_VV extends IntArith {
        public VMUL_VV() { this(false); }
        protected VMUL_VV(boolean m) {
            super(m ? "vmul.vv v1, v2, v3, v0.t" : "vmul.vv v1, v2, v3", "Vector signed multiply low (vv)",
                    m ? "100101 0 sssss ttttt 010 fffff 1010111" : "100101 1 sssss ttttt 010 fffff 1010111",
                    SrcType.VV, false, true);
        }
        @Override protected long compute(long a, long b, int sew) { return a * b; }
        public static class Masked extends VMUL_VV { public Masked() { super(true); } }
    }

    public static class VMUL_VX extends IntArith {
        public VMUL_VX() { this(false); }
        protected VMUL_VX(boolean m) {
            super(m ? "vmul.vx v1, v2, t0, v0.t" : "vmul.vx v1, v2, t0", "Vector signed multiply low (vx)",
                    m ? "100101 0 sssss ttttt 110 fffff 1010111" : "100101 1 sssss ttttt 110 fffff 1010111",
                    SrcType.VX, false, true);
        }
        @Override protected long compute(long a, long b, int sew) { return a * b; }
        public static class Masked extends VMUL_VX { public Masked() { super(true); } }
    }

    public static class VMULH_VV extends IntArith {
        public VMULH_VV() { this(false); }
        protected VMULH_VV(boolean m) {
            super(m ? "vmulh.vv v1, v2, v3, v0.t" : "vmulh.vv v1, v2, v3", "Vector signed multiply high (vv)",
                    m ? "100111 0 sssss ttttt 010 fffff 1010111" : "100111 1 sssss ttttt 010 fffff 1010111",
                    SrcType.VV, false, true);
        }
        @Override protected long compute(long a, long b, int sew) { return (a * b) >> sew; }
        public static class Masked extends VMULH_VV { public Masked() { super(true); } }
    }

    public static class VMULH_VX extends IntArith {
        public VMULH_VX() { this(false); }
        protected VMULH_VX(boolean m) {
            super(m ? "vmulh.vx v1, v2, t0, v0.t" : "vmulh.vx v1, v2, t0", "Vector signed multiply high (vx)",
                    m ? "100111 0 sssss ttttt 110 fffff 1010111" : "100111 1 sssss ttttt 110 fffff 1010111",
                    SrcType.VX, false, true);
        }
        @Override protected long compute(long a, long b, int sew) { return (a * b) >> sew; }
        public static class Masked extends VMULH_VX { public Masked() { super(true); } }
    }

    public static class VMULHU_VV extends IntArith {
        public VMULHU_VV() { this(false); }
        protected VMULHU_VV(boolean m) {
            super(m ? "vmulhu.vv v1, v2, v3, v0.t" : "vmulhu.vv v1, v2, v3", "Vector unsigned multiply high (vv)",
                    m ? "100100 0 sssss ttttt 010 fffff 1010111" : "100100 1 sssss ttttt 010 fffff 1010111",
                    SrcType.VV, false, false);
        }
        @Override protected long compute(long a, long b, int sew) { return (a * b) >>> sew; }
        public static class Masked extends VMULHU_VV { public Masked() { super(true); } }
    }

    public static class VMULHU_VX extends IntArith {
        public VMULHU_VX() { this(false); }
        protected VMULHU_VX(boolean m) {
            super(m ? "vmulhu.vx v1, v2, t0, v0.t" : "vmulhu.vx v1, v2, t0", "Vector unsigned multiply high (vx)",
                    m ? "100100 0 sssss ttttt 110 fffff 1010111" : "100100 1 sssss ttttt 110 fffff 1010111",
                    SrcType.VX, false, false);
        }
        @Override protected long compute(long a, long b, int sew) { return (a * b) >>> sew; }
        public static class Masked extends VMULHU_VX { public Masked() { super(true); } }
    }

    public static class VMULHSU_VV extends IntArith {
        public VMULHSU_VV() { this(false); }
        protected VMULHSU_VV(boolean m) {
            super(m ? "vmulhsu.vv v1, v2, v3, v0.t" : "vmulhsu.vv v1, v2, v3", "Vector signed-unsigned multiply high (vv)",
                    m ? "100110 0 sssss ttttt 010 fffff 1010111" : "100110 1 sssss ttttt 010 fffff 1010111",
                    SrcType.VV, false, true);
        }
        @Override protected long compute(long a, long b, int sew) {
            long ub = VectorArithBase.maskSew(b, sew);
            return (a * ub) >> sew;
        }
        public static class Masked extends VMULHSU_VV { public Masked() { super(true); } }
    }

    public static class VMULHSU_VX extends IntArith {
        public VMULHSU_VX() { this(false); }
        protected VMULHSU_VX(boolean m) {
            super(m ? "vmulhsu.vx v1, v2, t0, v0.t" : "vmulhsu.vx v1, v2, t0", "Vector signed-unsigned multiply high (vx)",
                    m ? "100110 0 sssss ttttt 110 fffff 1010111" : "100110 1 sssss ttttt 110 fffff 1010111",
                    SrcType.VX, false, true);
        }
        @Override protected long compute(long a, long b, int sew) {
            long ub = VectorArithBase.maskSew(b, sew);
            return (a * ub) >> sew;
        }
        public static class Masked extends VMULHSU_VX { public Masked() { super(true); } }
    }

    public static class VDIVU_VV extends IntArith {
        public VDIVU_VV() { this(false); }
        protected VDIVU_VV(boolean m) {
            super(m ? "vdivu.vv v1, v2, v3, v0.t" : "vdivu.vv v1, v2, v3", "Vector unsigned divide (vv)",
                    m ? "100000 0 sssss ttttt 010 fffff 1010111" : "100000 1 sssss ttttt 010 fffff 1010111",
                    SrcType.VV, false, false);
        }
        @Override protected long compute(long a, long b, int sew) { return b == 0 ? -1L : (a / b); }
        public static class Masked extends VDIVU_VV { public Masked() { super(true); } }
    }

    public static class VDIVU_VX extends IntArith {
        public VDIVU_VX() { this(false); }
        protected VDIVU_VX(boolean m) {
            super(m ? "vdivu.vx v1, v2, t0, v0.t" : "vdivu.vx v1, v2, t0", "Vector unsigned divide (vx)",
                    m ? "100000 0 sssss ttttt 110 fffff 1010111" : "100000 1 sssss ttttt 110 fffff 1010111",
                    SrcType.VX, false, false);
        }
        @Override protected long compute(long a, long b, int sew) { return b == 0 ? -1L : (a / b); }
        public static class Masked extends VDIVU_VX { public Masked() { super(true); } }
    }

    public static class VDIV_VV extends IntArith {
        public VDIV_VV() { this(false); }
        protected VDIV_VV(boolean m) {
            super(m ? "vdiv.vv v1, v2, v3, v0.t" : "vdiv.vv v1, v2, v3", "Vector signed divide (vv)",
                    m ? "100001 0 sssss ttttt 010 fffff 1010111" : "100001 1 sssss ttttt 010 fffff 1010111",
                    SrcType.VV, false, true);
        }
        @Override protected long compute(long a, long b, int sew) { return b == 0 ? -1L : (a / b); }
        public static class Masked extends VDIV_VV { public Masked() { super(true); } }
    }

    public static class VDIV_VX extends IntArith {
        public VDIV_VX() { this(false); }
        protected VDIV_VX(boolean m) {
            super(m ? "vdiv.vx v1, v2, t0, v0.t" : "vdiv.vx v1, v2, t0", "Vector signed divide (vx)",
                    m ? "100001 0 sssss ttttt 110 fffff 1010111" : "100001 1 sssss ttttt 110 fffff 1010111",
                    SrcType.VX, false, true);
        }
        @Override protected long compute(long a, long b, int sew) { return b == 0 ? -1L : (a / b); }
        public static class Masked extends VDIV_VX { public Masked() { super(true); } }
    }

    public static class VREMU_VV extends IntArith {
        public VREMU_VV() { this(false); }
        protected VREMU_VV(boolean m) {
            super(m ? "vremu.vv v1, v2, v3, v0.t" : "vremu.vv v1, v2, v3", "Vector unsigned remainder (vv)",
                    m ? "100010 0 sssss ttttt 010 fffff 1010111" : "100010 1 sssss ttttt 010 fffff 1010111",
                    SrcType.VV, false, false);
        }
        @Override protected long compute(long a, long b, int sew) { return b == 0 ? a : (a % b); }
        public static class Masked extends VREMU_VV { public Masked() { super(true); } }
    }

    public static class VREMU_VX extends IntArith {
        public VREMU_VX() { this(false); }
        protected VREMU_VX(boolean m) {
            super(m ? "vremu.vx v1, v2, t0, v0.t" : "vremu.vx v1, v2, t0", "Vector unsigned remainder (vx)",
                    m ? "100010 0 sssss ttttt 110 fffff 1010111" : "100010 1 sssss ttttt 110 fffff 1010111",
                    SrcType.VX, false, false);
        }
        @Override protected long compute(long a, long b, int sew) { return b == 0 ? a : (a % b); }
        public static class Masked extends VREMU_VX { public Masked() { super(true); } }
    }

    public static class VREM_VV extends IntArith {
        public VREM_VV() { this(false); }
        protected VREM_VV(boolean m) {
            super(m ? "vrem.vv v1, v2, v3, v0.t" : "vrem.vv v1, v2, v3", "Vector signed remainder (vv)",
                    m ? "100011 0 sssss ttttt 010 fffff 1010111" : "100011 1 sssss ttttt 010 fffff 1010111",
                    SrcType.VV, false, true);
        }
        @Override protected long compute(long a, long b, int sew) { return b == 0 ? a : (a % b); }
        public static class Masked extends VREM_VV { public Masked() { super(true); } }
    }

    public static class VREM_VX extends IntArith {
        public VREM_VX() { this(false); }
        protected VREM_VX(boolean m) {
            super(m ? "vrem.vx v1, v2, t0, v0.t" : "vrem.vx v1, v2, t0", "Vector signed remainder (vx)",
                    m ? "100011 0 sssss ttttt 110 fffff 1010111" : "100011 1 sssss ttttt 110 fffff 1010111",
                    SrcType.VX, false, true);
        }
        @Override protected long compute(long a, long b, int sew) { return b == 0 ? a : (a % b); }
        public static class Masked extends VREM_VX { public Masked() { super(true); } }
    }

    // --- Multiply-Accumulate (OPMVV / OPMVX) ---
    public static class VMACC_VV extends IntMac {
        public VMACC_VV() { this(false); }
        protected VMACC_VV(boolean m) {
            super(m ? "vmacc.vv v1, v2, v3, v0.t" : "vmacc.vv v1, v2, v3", "Vector multiply-accumulate (vv)",
                    m ? "101101 0 ttttt sssss 010 fffff 1010111" : "101101 1 ttttt sssss 010 fffff 1010111", false);
        }
        @Override protected long compute(long s1, long s2, long d, int sew) { return (s1 * s2) + d; }
        public static class Masked extends VMACC_VV { public Masked() { super(true); } }
    }

    public static class VMACC_VX extends IntMac {
        public VMACC_VX() { this(false); }
        protected VMACC_VX(boolean m) {
            super(m ? "vmacc.vx v1, t0, v2, v0.t" : "vmacc.vx v1, t0, v2", "Vector multiply-accumulate (vx)",
                    m ? "101101 0 ttttt sssss 110 fffff 1010111" : "101101 1 ttttt sssss 110 fffff 1010111", true);
        }
        @Override protected long compute(long s1, long s2, long d, int sew) { return (s1 * s2) + d; }
        public static class Masked extends VMACC_VX { public Masked() { super(true); } }
    }

    public static class VNMSAC_VV extends IntMac {
        public VNMSAC_VV() { this(false); }
        protected VNMSAC_VV(boolean m) {
            super(m ? "vnmsac.vv v1, v2, v3, v0.t" : "vnmsac.vv v1, v2, v3", "Vector negative multiply-subtract-accumulate (vv)",
                    m ? "101111 0 ttttt sssss 010 fffff 1010111" : "101111 1 ttttt sssss 010 fffff 1010111", false);
        }
        @Override protected long compute(long s1, long s2, long d, int sew) { return -(s1 * s2) + d; }
        public static class Masked extends VNMSAC_VV { public Masked() { super(true); } }
    }

    public static class VNMSAC_VX extends IntMac {
        public VNMSAC_VX() { this(false); }
        protected VNMSAC_VX(boolean m) {
            super(m ? "vnmsac.vx v1, t0, v2, v0.t" : "vnmsac.vx v1, t0, v2", "Vector negative multiply-subtract-accumulate (vx)",
                    m ? "101111 0 ttttt sssss 110 fffff 1010111" : "101111 1 ttttt sssss 110 fffff 1010111", true);
        }
        @Override protected long compute(long s1, long s2, long d, int sew) { return -(s1 * s2) + d; }
        public static class Masked extends VNMSAC_VX { public Masked() { super(true); } }
    }

    public static class VMADD_VV extends IntMac {
        public VMADD_VV() { this(false); }
        protected VMADD_VV(boolean m) {
            super(m ? "vmadd.vv v1, v2, v3, v0.t" : "vmadd.vv v1, v2, v3", "Vector multiply-add (vv)",
                    m ? "101001 0 ttttt sssss 010 fffff 1010111" : "101001 1 ttttt sssss 010 fffff 1010111", false);
        }
        @Override protected long compute(long s1, long s2, long d, int sew) { return (s1 * d) + s2; }
        public static class Masked extends VMADD_VV { public Masked() { super(true); } }
    }

    public static class VMADD_VX extends IntMac {
        public VMADD_VX() { this(false); }
        protected VMADD_VX(boolean m) {
            super(m ? "vmadd.vx v1, t0, v2, v0.t" : "vmadd.vx v1, t0, v2", "Vector multiply-add (vx)",
                    m ? "101001 0 ttttt sssss 110 fffff 1010111" : "101001 1 ttttt sssss 110 fffff 1010111", true);
        }
        @Override protected long compute(long s1, long s2, long d, int sew) { return (s1 * d) + s2; }
        public static class Masked extends VMADD_VX { public Masked() { super(true); } }
    }

    public static class VNMSUB_VV extends IntMac {
        public VNMSUB_VV() { this(false); }
        protected VNMSUB_VV(boolean m) {
            super(m ? "vnmsub.vv v1, v2, v3, v0.t" : "vnmsub.vv v1, v2, v3", "Vector negative multiply-subtract (vv)",
                    m ? "101011 0 ttttt sssss 010 fffff 1010111" : "101011 1 ttttt sssss 010 fffff 1010111", false);
        }
        @Override protected long compute(long s1, long s2, long d, int sew) { return -(s1 * d) + s2; }
        public static class Masked extends VNMSUB_VV { public Masked() { super(true); } }
    }

    public static class VNMSUB_VX extends IntMac {
        public VNMSUB_VX() { this(false); }
        protected VNMSUB_VX(boolean m) {
            super(m ? "vnmsub.vx v1, t0, v2, v0.t" : "vnmsub.vx v1, t0, v2", "Vector negative multiply-subtract (vx)",
                    m ? "101011 0 ttttt sssss 110 fffff 1010111" : "101011 1 ttttt sssss 110 fffff 1010111", true);
        }
        @Override protected long compute(long s1, long s2, long d, int sew) { return -(s1 * d) + s2; }
        public static class Masked extends VNMSUB_VX { public Masked() { super(true); } }
    }
}
