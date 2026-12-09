package rars.riscv.instructions;

import rars.riscv.instructions.PackedSimdBase.PackedAlu3;
import rars.riscv.instructions.PackedSimdBase.PackedUnary2;

/**
 * RISC-V Packed SIMD (P) extension: packed integer add, sub, saturating, averaging,
 * absolute difference, min/max, and comparison instructions (RV32 + RV32 register pairs).
 */
public final class PackedSimdArith {
    private PackedSimdArith() {
    }

    private abstract static class AddOp extends PackedAlu3 {
        AddOp(String ex, String desc, String mask, int w, boolean p, boolean sc) { super(ex, desc, mask, w, p, p, p && !sc, sc); }
        @Override protected long computeLane(long a, long b) { return a + b; }
    }

    private abstract static class SubOp extends PackedAlu3 {
        SubOp(String ex, String desc, String mask, int w, boolean p) { super(ex, desc, mask, w, p, p, p, false); }
        @Override protected long computeLane(long a, long b) { return a - b; }
    }

    private abstract static class SatAddOp extends PackedAlu3 {
        private final boolean signed;
        SatAddOp(String ex, String desc, String mask, int w, boolean p, boolean signed) {
            super(ex, desc, mask, w, p, p, p, false);
            this.signed = signed;
        }
        @Override protected long computeLane(long a, long b) {
            if (signed) {
                long s = PackedSimdBase.signExtend(a, elemWidth) + PackedSimdBase.signExtend(b, elemWidth);
                return PackedSimdBase.satSigned(s, elemWidth);
            }
            long s = PackedSimdBase.zeroExtend(a, elemWidth) + PackedSimdBase.zeroExtend(b, elemWidth);
            return PackedSimdBase.satUnsigned(s, elemWidth);
        }
    }

    private abstract static class SatSubOp extends PackedAlu3 {
        private final boolean signed;
        SatSubOp(String ex, String desc, String mask, int w, boolean p, boolean signed) {
            super(ex, desc, mask, w, p, p, p, false);
            this.signed = signed;
        }
        @Override protected long computeLane(long a, long b) {
            if (signed) {
                long d = PackedSimdBase.signExtend(a, elemWidth) - PackedSimdBase.signExtend(b, elemWidth);
                return PackedSimdBase.satSigned(d, elemWidth);
            }
            long d = PackedSimdBase.zeroExtend(a, elemWidth) - PackedSimdBase.zeroExtend(b, elemWidth);
            return PackedSimdBase.satUnsigned(d, elemWidth);
        }
    }

    private abstract static class AvgAddOp extends PackedAlu3 {
        private final boolean signed;
        AvgAddOp(String ex, String desc, String mask, int w, boolean p, boolean signed) {
            super(ex, desc, mask, w, p, p, p, false);
            this.signed = signed;
        }
        @Override protected long computeLane(long a, long b) {
            if (signed) {
                return (PackedSimdBase.signExtend(a, elemWidth) + PackedSimdBase.signExtend(b, elemWidth)) >> 1;
            }
            return (PackedSimdBase.zeroExtend(a, elemWidth) + PackedSimdBase.zeroExtend(b, elemWidth)) >>> 1;
        }
    }

    private abstract static class AvgSubOp extends PackedAlu3 {
        private final boolean signed;
        AvgSubOp(String ex, String desc, String mask, int w, boolean p, boolean signed) {
            super(ex, desc, mask, w, p, p, p, false);
            this.signed = signed;
        }
        @Override protected long computeLane(long a, long b) {
            if (signed) {
                return (PackedSimdBase.signExtend(a, elemWidth) - PackedSimdBase.signExtend(b, elemWidth)) >> 1;
            }
            return (PackedSimdBase.zeroExtend(a, elemWidth) - PackedSimdBase.zeroExtend(b, elemWidth)) >>> 1;
        }
    }

    private abstract static class AbdOp extends PackedAlu3 {
        private final boolean signed;
        AbdOp(String ex, String desc, String mask, int w, boolean p, boolean signed) {
            super(ex, desc, mask, w, p, p, p, false);
            this.signed = signed;
        }
        @Override protected long computeLane(long a, long b) {
            long va = signed ? PackedSimdBase.signExtend(a, elemWidth) : PackedSimdBase.zeroExtend(a, elemWidth);
            long vb = signed ? PackedSimdBase.signExtend(b, elemWidth) : PackedSimdBase.zeroExtend(b, elemWidth);
            return Math.abs(va - vb);
        }
    }

    private abstract static class MinMaxOp extends PackedAlu3 {
        private final boolean signed;
        private final boolean isMax;
        MinMaxOp(String ex, String desc, String mask, int w, boolean p, boolean signed, boolean isMax) {
            super(ex, desc, mask, w, p, p, p, false);
            this.signed = signed;
            this.isMax = isMax;
        }
        @Override protected long computeLane(long a, long b) {
            long va = signed ? PackedSimdBase.signExtend(a, elemWidth) : PackedSimdBase.zeroExtend(a, elemWidth);
            long vb = signed ? PackedSimdBase.signExtend(b, elemWidth) : PackedSimdBase.zeroExtend(b, elemWidth);
            if (!signed && elemWidth == 64) {
                int cmp = Long.compareUnsigned(va, vb);
                return isMax ? (cmp >= 0 ? va : vb) : (cmp <= 0 ? va : vb);
            }
            return isMax ? Math.max(va, vb) : Math.min(va, vb);
        }
    }

    private abstract static class CmpOp extends PackedAlu3 {
        private final int mode; // 0=eq, 1=slt, 2=sltu
        CmpOp(String ex, String desc, String mask, int w, boolean p, int mode) {
            super(ex, desc, mask, w, p, p, p, false);
            this.mode = mode;
        }
        @Override protected long computeLane(long a, long b) {
            boolean cond;
            if (mode == 0) {
                cond = a == b;
            } else if (mode == 1) {
                cond = PackedSimdBase.signExtend(a, elemWidth) < PackedSimdBase.signExtend(b, elemWidth);
            } else {
                cond = PackedSimdBase.zeroExtend(a, elemWidth) < PackedSimdBase.zeroExtend(b, elemWidth);
            }
            return cond ? -1L : 0L;
        }
    }

    // --- Basic Packed Add ---
    public static class PADD_B extends AddOp { public PADD_B() { super("padd.b t0, t1, t2", "Packed 8-bit add", "1000010tttttsssss000fffff0111011", 8, false, false); } }
    public static class PADD_H extends AddOp { public PADD_H() { super("padd.h t0, t1, t2", "Packed 16-bit add", "1000000tttttsssss000fffff0111011", 16, false, false); } }
    public static class PADD_BS extends AddOp { public PADD_BS() { super("padd.bs t0, t1, t2", "Packed 8-bit add scalar", "1001110tttttsssss010fffff0011011", 8, false, true); } }
    public static class PADD_HS extends AddOp { public PADD_HS() { super("padd.hs t0, t1, t2", "Packed 16-bit add scalar", "1001100tttttsssss010fffff0011011", 16, false, true); } }
    public static class PADD_DB extends AddOp { public PADD_DB() { super("padd.db a0, a2, a4", "Packed 8-bit pair add", "1000010tttt0ssss0110ffff00011011", 8, true, false); } }
    public static class PADD_DH extends AddOp { public PADD_DH() { super("padd.dh a0, a2, a4", "Packed 16-bit pair add", "1000000tttt0ssss0110ffff00011011", 16, true, false); } }
    public static class PADD_DW extends AddOp { public PADD_DW() { super("padd.dw a0, a2, a4", "Packed 32-bit pair add", "1000001tttt0ssss0110ffff00011011", 32, true, false); } }
    public static class PADD_DBS extends AddOp { public PADD_DBS() { super("padd.dbs a0, a2, a4", "Packed 8-bit pair add scalar", "0001110tttttssss0110ffff00011011", 8, true, true); } }
    public static class PADD_DHS extends AddOp { public PADD_DHS() { super("padd.dhs a0, a2, a4", "Packed 16-bit pair add scalar", "0001100tttttssss0110ffff00011011", 16, true, true); } }
    public static class PADD_DWS extends AddOp { public PADD_DWS() { super("padd.dws a0, a2, a4", "Packed 32-bit pair add scalar", "0001101tttttssss0110ffff00011011", 32, true, true); } }

    // --- Basic Packed Subtract & Double-wide Scalar Add/Sub ---
    public static class PSUB_B extends SubOp { public PSUB_B() { super("psub.b t0, t1, t2", "Packed 8-bit subtract", "1100010tttttsssss000fffff0111011", 8, false); } }
    public static class PSUB_H extends SubOp { public PSUB_H() { super("psub.h t0, t1, t2", "Packed 16-bit subtract", "1100000tttttsssss000fffff0111011", 16, false); } }
    public static class PSUB_DB extends SubOp { public PSUB_DB() { super("psub.db a0, a2, a4", "Packed 8-bit pair subtract", "1100010tttt0ssss0110ffff00011011", 8, true); } }
    public static class PSUB_DH extends SubOp { public PSUB_DH() { super("psub.dh a0, a2, a4", "Packed 16-bit pair subtract", "1100000tttt0ssss0110ffff00011011", 16, true); } }
    public static class PSUB_DW extends SubOp { public PSUB_DW() { super("psub.dw a0, a2, a4", "Packed 32-bit pair subtract", "1100001tttt0ssss0110ffff00011011", 32, true); } }
    public static class ADDD extends AddOp { public ADDD() { super("addd a0, a2, a4", "Double-wide 64-bit pair add", "1000011tttt0ssss0110ffff00011011", 64, true, false); } }
    public static class SUBD extends SubOp { public SUBD() { super("subd a0, a2, a4", "Double-wide 64-bit pair subtract", "1100011tttt0ssss0110ffff00011011", 64, true); } }

    // --- Saturating Add / Sub ---
    public static class PSADD_B extends SatAddOp { public PSADD_B() { super("psadd.b t0, t1, t2", "Packed 8-bit signed saturating add", "1001010tttttsssss000fffff0111011", 8, false, true); } }
    public static class PSADD_H extends SatAddOp { public PSADD_H() { super("psadd.h t0, t1, t2", "Packed 16-bit signed saturating add", "1001000tttttsssss000fffff0111011", 16, false, true); } }
    public static class PSADD_DB extends SatAddOp { public PSADD_DB() { super("psadd.db a0, a2, a4", "Packed 8-bit pair signed saturating add", "1001010tttt0ssss0110ffff00011011", 8, true, true); } }
    public static class PSADD_DH extends SatAddOp { public PSADD_DH() { super("psadd.dh a0, a2, a4", "Packed 16-bit pair signed saturating add", "1001000tttt0ssss0110ffff00011011", 16, true, true); } }
    public static class PSADD_DW extends SatAddOp { public PSADD_DW() { super("psadd.dw a0, a2, a4", "Packed 32-bit pair signed saturating add", "1001001tttt0ssss0110ffff00011011", 32, true, true); } }
    public static class PSADDU_B extends SatAddOp { public PSADDU_B() { super("psaddu.b t0, t1, t2", "Packed 8-bit unsigned saturating add", "1011010tttttsssss000fffff0111011", 8, false, false); } }
    public static class PSADDU_H extends SatAddOp { public PSADDU_H() { super("psaddu.h t0, t1, t2", "Packed 16-bit unsigned saturating add", "1011000tttttsssss000fffff0111011", 16, false, false); } }
    public static class PSADDU_DB extends SatAddOp { public PSADDU_DB() { super("psaddu.db a0, a2, a4", "Packed 8-bit pair unsigned saturating add", "1011010tttt0ssss0110ffff00011011", 8, true, false); } }
    public static class PSADDU_DH extends SatAddOp { public PSADDU_DH() { super("psaddu.dh a0, a2, a4", "Packed 16-bit pair unsigned saturating add", "1011000tttt0ssss0110ffff00011011", 16, true, false); } }
    public static class PSADDU_DW extends SatAddOp { public PSADDU_DW() { super("psaddu.dw a0, a2, a4", "Packed 32-bit pair unsigned saturating add", "1011001tttt0ssss0110ffff00011011", 32, true, false); } }

    public static class PSSUB_B extends SatSubOp { public PSSUB_B() { super("pssub.b t0, t1, t2", "Packed 8-bit signed saturating subtract", "1101010tttttsssss000fffff0111011", 8, false, true); } }
    public static class PSSUB_H extends SatSubOp { public PSSUB_H() { super("pssub.h t0, t1, t2", "Packed 16-bit signed saturating subtract", "1101000tttttsssss000fffff0111011", 16, false, true); } }
    public static class PSSUB_DB extends SatSubOp { public PSSUB_DB() { super("pssub.db a0, a2, a4", "Packed 8-bit pair signed saturating subtract", "1101010tttt0ssss0110ffff00011011", 8, true, true); } }
    public static class PSSUB_DH extends SatSubOp { public PSSUB_DH() { super("pssub.dh a0, a2, a4", "Packed 16-bit pair signed saturating subtract", "1101000tttt0ssss0110ffff00011011", 16, true, true); } }
    public static class PSSUB_DW extends SatSubOp { public PSSUB_DW() { super("pssub.dw a0, a2, a4", "Packed 32-bit pair signed saturating subtract", "1101001tttt0ssss0110ffff00011011", 32, true, true); } }
    public static class PSSUBU_B extends SatSubOp { public PSSUBU_B() { super("pssubu.b t0, t1, t2", "Packed 8-bit unsigned saturating subtract", "1111010tttttsssss000fffff0111011", 8, false, false); } }
    public static class PSSUBU_H extends SatSubOp { public PSSUBU_H() { super("pssubu.h t0, t1, t2", "Packed 16-bit unsigned saturating subtract", "1111000tttttsssss000fffff0111011", 16, false, false); } }
    public static class PSSUBU_DB extends SatSubOp { public PSSUBU_DB() { super("pssubu.db a0, a2, a4", "Packed 8-bit pair unsigned saturating subtract", "1111010tttt0ssss0110ffff00011011", 8, true, false); } }
    public static class PSSUBU_DH extends SatSubOp { public PSSUBU_DH() { super("pssubu.dh a0, a2, a4", "Packed 16-bit pair unsigned saturating subtract", "1111000tttt0ssss0110ffff00011011", 16, true, false); } }
    public static class PSSUBU_DW extends SatSubOp { public PSSUBU_DW() { super("pssubu.dw a0, a2, a4", "Packed 32-bit pair unsigned saturating subtract", "1111001tttt0ssss0110ffff00011011", 32, true, false); } }

    // --- Averaging Add / Sub ---
    public static class PAADD_B extends AvgAddOp { public PAADD_B() { super("paadd.b t0, t1, t2", "Packed 8-bit signed averaging add", "1001110tttttsssss000fffff0111011", 8, false, true); } }
    public static class PAADD_H extends AvgAddOp { public PAADD_H() { super("paadd.h t0, t1, t2", "Packed 16-bit signed averaging add", "1001100tttttsssss000fffff0111011", 16, false, true); } }
    public static class PAADD_DB extends AvgAddOp { public PAADD_DB() { super("paadd.db a0, a2, a4", "Packed 8-bit pair signed averaging add", "1001110tttt0ssss0110ffff00011011", 8, true, true); } }
    public static class PAADD_DH extends AvgAddOp { public PAADD_DH() { super("paadd.dh a0, a2, a4", "Packed 16-bit pair signed averaging add", "1001100tttt0ssss0110ffff00011011", 16, true, true); } }
    public static class PAADD_DW extends AvgAddOp { public PAADD_DW() { super("paadd.dw a0, a2, a4", "Packed 32-bit pair signed averaging add", "1001101tttt0ssss0110ffff00011011", 32, true, true); } }
    public static class PAADDU_B extends AvgAddOp { public PAADDU_B() { super("paaddu.b t0, t1, t2", "Packed 8-bit unsigned averaging add", "1011110tttttsssss000fffff0111011", 8, false, false); } }
    public static class PAADDU_H extends AvgAddOp { public PAADDU_H() { super("paaddu.h t0, t1, t2", "Packed 16-bit unsigned averaging add", "1011100tttttsssss000fffff0111011", 16, false, false); } }
    public static class PAADDU_DB extends AvgAddOp { public PAADDU_DB() { super("paaddu.db a0, a2, a4", "Packed 8-bit pair unsigned averaging add", "1011110tttt0ssss0110ffff00011011", 8, true, false); } }
    public static class PAADDU_DH extends AvgAddOp { public PAADDU_DH() { super("paaddu.dh a0, a2, a4", "Packed 16-bit pair unsigned averaging add", "1011100tttt0ssss0110ffff00011011", 16, true, false); } }
    public static class PAADDU_DW extends AvgAddOp { public PAADDU_DW() { super("paaddu.dw a0, a2, a4", "Packed 32-bit pair unsigned averaging add", "1011101tttt0ssss0110ffff00011011", 32, true, false); } }

    public static class PASUB_B extends AvgSubOp { public PASUB_B() { super("pasub.b t0, t1, t2", "Packed 8-bit signed averaging subtract", "1101110tttttsssss000fffff0111011", 8, false, true); } }
    public static class PASUB_H extends AvgSubOp { public PASUB_H() { super("pasub.h t0, t1, t2", "Packed 16-bit signed averaging subtract", "1101100tttttsssss000fffff0111011", 16, false, true); } }
    public static class PASUB_DB extends AvgSubOp { public PASUB_DB() { super("pasub.db a0, a2, a4", "Packed 8-bit pair signed averaging subtract", "1101110tttt0ssss0110ffff00011011", 8, true, true); } }
    public static class PASUB_DH extends AvgSubOp { public PASUB_DH() { super("pasub.dh a0, a2, a4", "Packed 16-bit pair signed averaging subtract", "1101100tttt0ssss0110ffff00011011", 16, true, true); } }
    public static class PASUB_DW extends AvgSubOp { public PASUB_DW() { super("pasub.dw a0, a2, a4", "Packed 32-bit pair signed averaging subtract", "1101101tttt0ssss0110ffff00011011", 32, true, true); } }
    public static class PASUBU_B extends AvgSubOp { public PASUBU_B() { super("pasubu.b t0, t1, t2", "Packed 8-bit unsigned averaging subtract", "1111110tttttsssss000fffff0111011", 8, false, false); } }
    public static class PASUBU_H extends AvgSubOp { public PASUBU_H() { super("pasubu.h t0, t1, t2", "Packed 16-bit unsigned averaging subtract", "1111100tttttsssss000fffff0111011", 16, false, false); } }
    public static class PASUBU_DB extends AvgSubOp { public PASUBU_DB() { super("pasubu.db a0, a2, a4", "Packed 8-bit pair unsigned averaging subtract", "1111110tttt0ssss0110ffff00011011", 8, true, false); } }
    public static class PASUBU_DH extends AvgSubOp { public PASUBU_DH() { super("pasubu.dh a0, a2, a4", "Packed 16-bit pair unsigned averaging subtract", "1111100tttt0ssss0110ffff00011011", 16, true, false); } }
    public static class PASUBU_DW extends AvgSubOp { public PASUBU_DW() { super("pasubu.dw a0, a2, a4", "Packed 32-bit pair unsigned averaging subtract", "1111101tttt0ssss0110ffff00011011", 32, true, false); } }

    // --- Absolute Difference & Saturating Absolute ---
    public static class PABD_B extends AbdOp { public PABD_B() { super("pabd.b t0, t1, t2", "Packed 8-bit signed absolute difference", "1100110tttttsssss000fffff0111011", 8, false, true); } }
    public static class PABD_H extends AbdOp { public PABD_H() { super("pabd.h t0, t1, t2", "Packed 16-bit signed absolute difference", "1100100tttttsssss000fffff0111011", 16, false, true); } }
    public static class PABD_DB extends AbdOp { public PABD_DB() { super("pabd.db a0, a2, a4", "Packed 8-bit pair signed absolute difference", "1100110tttt0ssss0110ffff00011011", 8, true, true); } }
    public static class PABD_DH extends AbdOp { public PABD_DH() { super("pabd.dh a0, a2, a4", "Packed 16-bit pair signed absolute difference", "1100100tttt0ssss0110ffff00011011", 16, true, true); } }
    public static class PABDU_B extends AbdOp { public PABDU_B() { super("pabdu.b t0, t1, t2", "Packed 8-bit unsigned absolute difference", "1110110tttttsssss000fffff0111011", 8, false, false); } }
    public static class PABDU_H extends AbdOp { public PABDU_H() { super("pabdu.h t0, t1, t2", "Packed 16-bit unsigned absolute difference", "1110100tttttsssss000fffff0111011", 16, false, false); } }
    public static class PABDU_DB extends AbdOp { public PABDU_DB() { super("pabdu.db a0, a2, a4", "Packed 8-bit pair unsigned absolute difference", "1110110tttt0ssss0110ffff00011011", 8, true, false); } }
    public static class PABDU_DH extends AbdOp { public PABDU_DH() { super("pabdu.dh a0, a2, a4", "Packed 16-bit pair unsigned absolute difference", "1110100tttt0ssss0110ffff00011011", 16, true, false); } }

    private abstract static class SatAbsOp extends PackedUnary2 {
        private final int elemWidth;
        SatAbsOp(String ex, String desc, String mask, int w, boolean p) { super(ex, desc, mask, p, p); this.elemWidth = w; }
        @Override protected long compute(long v1) {
            int lanes = (rdPair ? 64 : 32) / elemWidth;
            long mask = (1L << elemWidth) - 1L;
            long res = 0L;
            for (int i = 0; i < lanes; i++) {
                long s = PackedSimdBase.signExtend((v1 >>> (i * elemWidth)) & mask, elemWidth);
                long abs = PackedSimdBase.satSigned(s < 0 ? -s : s, elemWidth);
                res |= (abs & mask) << (i * elemWidth);
            }
            return res;
        }
    }
    public static class PSABS_B extends SatAbsOp { public PSABS_B() { super("psabs.b t0, t1", "Packed 8-bit saturating absolute value", "111001000111sssss010fffff0011011", 8, false); } }
    public static class PSABS_H extends SatAbsOp { public PSABS_H() { super("psabs.h t0, t1", "Packed 16-bit saturating absolute value", "111000000111sssss010fffff0011011", 16, false); } }
    public static class PSABS_DB extends SatAbsOp { public PSABS_DB() { super("psabs.db a0, a2", "Packed 8-bit pair saturating absolute value", "011001000111ssss0110ffff00011011", 8, true); } }
    public static class PSABS_DH extends SatAbsOp { public PSABS_DH() { super("psabs.dh a0, a2", "Packed 16-bit pair saturating absolute value", "011000000111ssss0110ffff00011011", 16, true); } }

    // --- Min / Max ---
    public static class PMIN_B extends MinMaxOp { public PMIN_B() { super("pmin.b t0, t1, t2", "Packed 8-bit signed min", "1110010tttttsssss110fffff0111011", 8, false, true, false); } }
    public static class PMIN_H extends MinMaxOp { public PMIN_H() { super("pmin.h t0, t1, t2", "Packed 16-bit signed min", "1110000tttttsssss110fffff0111011", 16, false, true, false); } }
    public static class PMIN_DB extends MinMaxOp { public PMIN_DB() { super("pmin.db a0, a2, a4", "Packed 8-bit pair signed min", "1110010tttt1ssss1110ffff00011011", 8, true, true, false); } }
    public static class PMIN_DH extends MinMaxOp { public PMIN_DH() { super("pmin.dh a0, a2, a4", "Packed 16-bit pair signed min", "1110000tttt1ssss1110ffff00011011", 16, true, true, false); } }
    public static class PMIN_DW extends MinMaxOp { public PMIN_DW() { super("pmin.dw a0, a2, a4", "Packed 32-bit pair signed min", "1110001tttt1ssss1110ffff00011011", 32, true, true, false); } }
    public static class PMINU_B extends MinMaxOp { public PMINU_B() { super("pminu.b t0, t1, t2", "Packed 8-bit unsigned min", "1110110tttttsssss110fffff0111011", 8, false, false, false); } }
    public static class PMINU_H extends MinMaxOp { public PMINU_H() { super("pminu.h t0, t1, t2", "Packed 16-bit unsigned min", "1110100tttttsssss110fffff0111011", 16, false, false, false); } }
    public static class PMINU_DB extends MinMaxOp { public PMINU_DB() { super("pminu.db a0, a2, a4", "Packed 8-bit pair unsigned min", "1110110tttt1ssss1110ffff00011011", 8, true, false, false); } }
    public static class PMINU_DH extends MinMaxOp { public PMINU_DH() { super("pminu.dh a0, a2, a4", "Packed 16-bit pair unsigned min", "1110100tttt1ssss1110ffff00011011", 16, true, false, false); } }
    public static class PMINU_DW extends MinMaxOp { public PMINU_DW() { super("pminu.dw a0, a2, a4", "Packed 32-bit pair unsigned min", "1110101tttt1ssss1110ffff00011011", 32, true, false, false); } }

    public static class PMAX_B extends MinMaxOp { public PMAX_B() { super("pmax.b t0, t1, t2", "Packed 8-bit signed max", "1111010tttttsssss110fffff0111011", 8, false, true, true); } }
    public static class PMAX_H extends MinMaxOp { public PMAX_H() { super("pmax.h t0, t1, t2", "Packed 16-bit signed max", "1111000tttttsssss110fffff0111011", 16, false, true, true); } }
    public static class PMAX_DB extends MinMaxOp { public PMAX_DB() { super("pmax.db a0, a2, a4", "Packed 8-bit pair signed max", "1111010tttt1ssss1110ffff00011011", 8, true, true, true); } }
    public static class PMAX_DH extends MinMaxOp { public PMAX_DH() { super("pmax.dh a0, a2, a4", "Packed 16-bit pair signed max", "1111000tttt1ssss1110ffff00011011", 16, true, true, true); } }
    public static class PMAX_DW extends MinMaxOp { public PMAX_DW() { super("pmax.dw a0, a2, a4", "Packed 32-bit pair signed max", "1111001tttt1ssss1110ffff00011011", 32, true, true, true); } }
    public static class PMAXU_B extends MinMaxOp { public PMAXU_B() { super("pmaxu.b t0, t1, t2", "Packed 8-bit unsigned max", "1111110tttttsssss110fffff0111011", 8, false, false, true); } }
    public static class PMAXU_H extends MinMaxOp { public PMAXU_H() { super("pmaxu.h t0, t1, t2", "Packed 16-bit unsigned max", "1111100tttttsssss110fffff0111011", 16, false, false, true); } }
    public static class PMAXU_DB extends MinMaxOp { public PMAXU_DB() { super("pmaxu.db a0, a2, a4", "Packed 8-bit pair unsigned max", "1111110tttt1ssss1110ffff00011011", 8, true, false, true); } }
    public static class PMAXU_DH extends MinMaxOp { public PMAXU_DH() { super("pmaxu.dh a0, a2, a4", "Packed 16-bit pair unsigned max", "1111100tttt1ssss1110ffff00011011", 16, true, false, true); } }
    public static class PMAXU_DW extends MinMaxOp { public PMAXU_DW() { super("pmaxu.dw a0, a2, a4", "Packed 32-bit pair unsigned max", "1111101tttt1ssss1110ffff00011011", 32, true, false, true); } }

    // --- Comparisons (set lane to all-1s or 0) ---
    public static class PMSEQ_B extends CmpOp { public PMSEQ_B() { super("pmseq.b t0, t1, t2", "Packed 8-bit compare equal", "1100010tttttsssss110fffff0111011", 8, false, 0); } }
    public static class PMSEQ_H extends CmpOp { public PMSEQ_H() { super("pmseq.h t0, t1, t2", "Packed 16-bit compare equal", "1100000tttttsssss110fffff0111011", 16, false, 0); } }
    public static class PMSEQ_DB extends CmpOp { public PMSEQ_DB() { super("pmseq.db a0, a2, a4", "Packed 8-bit pair compare equal", "1100010tttt1ssss1110ffff00011011", 8, true, 0); } }
    public static class PMSEQ_DH extends CmpOp { public PMSEQ_DH() { super("pmseq.dh a0, a2, a4", "Packed 16-bit pair compare equal", "1100000tttt1ssss1110ffff00011011", 16, true, 0); } }
    public static class PMSEQ_DW extends CmpOp { public PMSEQ_DW() { super("pmseq.dw a0, a2, a4", "Packed 32-bit pair compare equal", "1100001tttt1ssss1110ffff00011011", 32, true, 0); } }

    public static class PMSLT_B extends CmpOp { public PMSLT_B() { super("pmslt.b t0, t1, t2", "Packed 8-bit signed compare less-than", "1101010tttttsssss110fffff0111011", 8, false, 1); } }
    public static class PMSLT_H extends CmpOp { public PMSLT_H() { super("pmslt.h t0, t1, t2", "Packed 16-bit signed compare less-than", "1101000tttttsssss110fffff0111011", 16, false, 1); } }
    public static class PMSLT_DB extends CmpOp { public PMSLT_DB() { super("pmslt.db a0, a2, a4", "Packed 8-bit pair signed compare less-than", "1101010tttt1ssss1110ffff00011011", 8, true, 1); } }
    public static class PMSLT_DH extends CmpOp { public PMSLT_DH() { super("pmslt.dh a0, a2, a4", "Packed 16-bit pair signed compare less-than", "1101000tttt1ssss1110ffff00011011", 16, true, 1); } }
    public static class PMSLT_DW extends CmpOp { public PMSLT_DW() { super("pmslt.dw a0, a2, a4", "Packed 32-bit pair signed compare less-than", "1101001tttt1ssss1110ffff00011011", 32, true, 1); } }

    public static class PMSLTU_B extends CmpOp { public PMSLTU_B() { super("pmsltu.b t0, t1, t2", "Packed 8-bit unsigned compare less-than", "1101110tttttsssss110fffff0111011", 8, false, 2); } }
    public static class PMSLTU_H extends CmpOp { public PMSLTU_H() { super("pmsltu.h t0, t1, t2", "Packed 16-bit unsigned compare less-than", "1101100tttttsssss110fffff0111011", 16, false, 2); } }
    public static class PMSLTU_DB extends CmpOp { public PMSLTU_DB() { super("pmsltu.db a0, a2, a4", "Packed 8-bit pair unsigned compare less-than", "1101110tttt1ssss1110ffff00011011", 8, true, 2); } }
    public static class PMSLTU_DH extends CmpOp { public PMSLTU_DH() { super("pmsltu.dh a0, a2, a4", "Packed 16-bit pair unsigned compare less-than", "1101100tttt1ssss1110ffff00011011", 16, true, 2); } }
    public static class PMSLTU_DW extends CmpOp { public PMSLTU_DW() { super("pmsltu.dw a0, a2, a4", "Packed 32-bit pair unsigned compare less-than", "1101101tttt1ssss1110ffff00011011", 32, true, 2); } }
}
