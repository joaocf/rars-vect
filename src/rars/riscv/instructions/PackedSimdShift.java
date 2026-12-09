package rars.riscv.instructions;

import rars.riscv.hardware.ControlAndStatusRegisterFile;
import rars.riscv.instructions.PackedSimdBase.PackedAlu3;
import rars.riscv.instructions.PackedSimdBase.PackedLoadImm;
import rars.riscv.instructions.PackedSimdBase.PackedShiftImm;
import rars.riscv.instructions.PackedSimdBase.PackedUnary2;

/**
 * RISC-V Packed SIMD (P) extension: load immediate, shifts, saturating shifts,
 * saturation/clipping, sign-extension, and pair interleave instructions.
 */
public final class PackedSimdShift {
    private PackedSimdShift() {
    }

    private static long replicatePattern(long elem, int elemWidth, boolean pair) {
        int lanes = (pair ? 64 : 32) / elemWidth;
        long mask = (1L << elemWidth) - 1L;
        long v = elem & mask;
        long res = 0L;
        for (int i = 0; i < lanes; i++) {
            res |= v << (i * elemWidth);
        }
        return res;
    }

    // --- Load Immediate ---
    public static class PLI_B extends PackedLoadImm {
        public PLI_B() { super("pli.b a0, 100", "Packed load byte immediate", "10110100ssssssss0010fffff0011011", false); }
        @Override protected long computeValue(int imm) { return replicatePattern(imm, 8, false); }
    }
    public static class PLI_DB extends PackedLoadImm {
        public PLI_DB() { super("pli.db a0, 100", "Packed pair load byte immediate", "00110100ssssssss0010ffff00011011", true); }
        @Override protected long computeValue(int imm) { return replicatePattern(imm, 8, true); }
    }
    public static class PLI_H extends PackedLoadImm {
        public PLI_H() { super("pli.h a0, 100", "Packed load 10-bit signed immediate to halfwords", "1011000ssssssssss010fffff0011011", false); }
        @Override protected long computeValue(int imm) { return replicatePattern(PackedSimdBase.signExtend(imm, 10), 16, false); }
    }
    public static class PLI_DH extends PackedLoadImm {
        public PLI_DH() { super("pli.dh a0, 100", "Packed pair load 10-bit signed immediate to halfwords", "0011000ssssssssss010ffff00011011", true); }
        @Override protected long computeValue(int imm) { return replicatePattern(PackedSimdBase.signExtend(imm, 10), 16, true); }
    }
    public static class PLUI_H extends PackedLoadImm {
        public PLUI_H() { super("plui.h a0, 100", "Packed load upper 10-bit immediate to halfwords", "1111000ssssssssss010fffff0011011", false); }
        @Override protected long computeValue(int imm) { return replicatePattern((imm & 0x3FFL) << 6, 16, false); }
    }
    public static class PLUI_DH extends PackedLoadImm {
        public PLUI_DH() { super("plui.dh a0, 100", "Packed pair load upper 10-bit immediate to halfwords", "0111000ssssssssss010ffff00011011", true); }
        @Override protected long computeValue(int imm) { return replicatePattern((imm & 0x3FFL) << 6, 16, true); }
    }

    // --- Shift Immediate ---
    private abstract static class SlliOp extends PackedShiftImm {
        SlliOp(String ex, String desc, String mask, int w, boolean p, int immMask) { super(ex, desc, mask, w, p, p, immMask); }
        @Override protected long computeLane(long a, int imm) { return a << imm; }
    }
    private abstract static class SrliOp extends PackedShiftImm {
        SrliOp(String ex, String desc, String mask, int w, boolean p, int immMask) { super(ex, desc, mask, w, p, p, immMask); }
        @Override protected long computeLane(long a, int imm) { return PackedSimdBase.zeroExtend(a, elemWidth) >>> imm; }
    }
    private abstract static class SraiOp extends PackedShiftImm {
        SraiOp(String ex, String desc, String mask, int w, boolean p, int immMask) { super(ex, desc, mask, w, p, p, immMask); }
        @Override protected long computeLane(long a, int imm) { return PackedSimdBase.signExtend(a, elemWidth) >> imm; }
    }

    public static class PSLLI_B extends SlliOp { public PSLLI_B() { super("pslli.b t0, t1, 1", "Packed 8-bit shift left logical imm", "100000001tttsssss010fffff0011011", 8, false, 0x7); } }
    public static class PSLLI_H extends SlliOp { public PSLLI_H() { super("pslli.h t0, t1, 1", "Packed 16-bit shift left logical imm", "10000001ttttsssss010fffff0011011", 16, false, 0xF); } }
    public static class PSLLI_DB extends SlliOp { public PSLLI_DB() { super("pslli.db a0, a2, 1", "Packed 8-bit pair shift left logical imm", "000000001tttssss0110ffff00011011", 8, true, 0x7); } }
    public static class PSLLI_DH extends SlliOp { public PSLLI_DH() { super("pslli.dh a0, a2, 1", "Packed 16-bit pair shift left logical imm", "00000001ttttssss0110ffff00011011", 16, true, 0xF); } }
    public static class PSLLI_DW extends SlliOp { public PSLLI_DW() { super("pslli.dw a0, a2, 1", "Packed 32-bit pair shift left logical imm", "0000001tttttssss0110ffff00011011", 32, true, 0x1F); } }

    public static class PSRLI_B extends SrliOp { public PSRLI_B() { super("psrli.b t0, t1, 1", "Packed 8-bit shift right logical imm", "100000001tttsssss100fffff0011011", 8, false, 0x7); } }
    public static class PSRLI_H extends SrliOp { public PSRLI_H() { super("psrli.h t0, t1, 1", "Packed 16-bit shift right logical imm", "10000001ttttsssss100fffff0011011", 16, false, 0xF); } }
    public static class PSRLI_DB extends SrliOp { public PSRLI_DB() { super("psrli.db a0, a2, 1", "Packed 8-bit pair shift right logical imm", "000000001tttssss1110ffff00011011", 8, true, 0x7); } }
    public static class PSRLI_DH extends SrliOp { public PSRLI_DH() { super("psrli.dh a0, a2, 1", "Packed 16-bit pair shift right logical imm", "00000001ttttssss1110ffff00011011", 16, true, 0xF); } }
    public static class PSRLI_DW extends SrliOp { public PSRLI_DW() { super("psrli.dw a0, a2, 1", "Packed 32-bit pair shift right logical imm", "0000001tttttssss1110ffff00011011", 32, true, 0x1F); } }

    public static class PSRAI_B extends SraiOp { public PSRAI_B() { super("psrai.b t0, t1, 1", "Packed 8-bit shift right arithmetic imm", "110000001tttsssss100fffff0011011", 8, false, 0x7); } }
    public static class PSRAI_H extends SraiOp { public PSRAI_H() { super("psrai.h t0, t1, 1", "Packed 16-bit shift right arithmetic imm", "11000001ttttsssss100fffff0011011", 16, false, 0xF); } }
    public static class PSRAI_DB extends SraiOp { public PSRAI_DB() { super("psrai.db a0, a2, 1", "Packed 8-bit pair shift right arithmetic imm", "010000001tttssss1110ffff00011011", 8, true, 0x7); } }
    public static class PSRAI_DH extends SraiOp { public PSRAI_DH() { super("psrai.dh a0, a2, 1", "Packed 16-bit pair shift right arithmetic imm", "01000001ttttssss1110ffff00011011", 16, true, 0xF); } }
    public static class PSRAI_DW extends SraiOp { public PSRAI_DW() { super("psrai.dw a0, a2, 1", "Packed 32-bit pair shift right arithmetic imm", "0100001tttttssss1110ffff00011011", 32, true, 0x1F); } }

    // --- Shift by Scalar Register ---
    private abstract static class SllScalarOp extends PackedAlu3 {
        SllScalarOp(String ex, String desc, String mask, int w, boolean p) { super(ex, desc, mask, w, p, p, false, true); }
        @Override protected long computeLane(long a, long b) { return a << (b & (elemWidth - 1)); }
    }
    private abstract static class SrlScalarOp extends PackedAlu3 {
        SrlScalarOp(String ex, String desc, String mask, int w, boolean p) { super(ex, desc, mask, w, p, p, false, true); }
        @Override protected long computeLane(long a, long b) { return PackedSimdBase.zeroExtend(a, elemWidth) >>> (b & (elemWidth - 1)); }
    }
    private abstract static class SraScalarOp extends PackedAlu3 {
        SraScalarOp(String ex, String desc, String mask, int w, boolean p) { super(ex, desc, mask, w, p, p, false, true); }
        @Override protected long computeLane(long a, long b) { return PackedSimdBase.signExtend(a, elemWidth) >> (b & (elemWidth - 1)); }
    }
    private abstract static class SshaScalarOp extends PackedAlu3 {
        SshaScalarOp(String ex, String desc, String mask, int w, boolean p) { super(ex, desc, mask, w, p, p, false, true); }
        @Override protected long computeLane(long a, long b) {
            int sshamt = (byte) (b & 0xFF);
            long sa = PackedSimdBase.signExtend(a, elemWidth);
            if (sshamt < 0) {
                int rsh = -sshamt;
                return (rsh >= elemWidth) ? (sa < 0 ? -1L : 0L) : (sa >> rsh);
            }
            if (sshamt >= elemWidth) {
                if (sa == 0) {
                    return 0L;
                }
                ControlAndStatusRegisterFile.orRegister("vxsat", 1);
                return sa < 0 ? -(1L << (elemWidth - 1)) : ((1L << (elemWidth - 1)) - 1L);
            }
            return PackedSimdBase.satSigned(sa << sshamt, elemWidth);
        }
    }

    public static class PSLL_BS extends SllScalarOp { public PSLL_BS() { super("psll.bs t0, t1, t2", "Packed 8-bit shift left by scalar", "1000110tttttsssss010fffff0011011", 8, false); } }
    public static class PSLL_HS extends SllScalarOp { public PSLL_HS() { super("psll.hs t0, t1, t2", "Packed 16-bit shift left by scalar", "1000100tttttsssss010fffff0011011", 16, false); } }
    public static class PSLL_DBS extends SllScalarOp { public PSLL_DBS() { super("psll.dbs a0, a2, a4", "Packed 8-bit pair shift left by scalar", "0000110tttttssss0110ffff00011011", 8, true); } }
    public static class PSLL_DHS extends SllScalarOp { public PSLL_DHS() { super("psll.dhs a0, a2, a4", "Packed 16-bit pair shift left by scalar", "0000100tttttssss0110ffff00011011", 16, true); } }
    public static class PSLL_DWS extends SllScalarOp { public PSLL_DWS() { super("psll.dws a0, a2, a4", "Packed 32-bit pair shift left by scalar", "0000101tttttssss0110ffff00011011", 32, true); } }

    public static class PSRL_BS extends SrlScalarOp { public PSRL_BS() { super("psrl.bs t0, t1, t2", "Packed 8-bit shift right logical by scalar", "1000110tttttsssss100fffff0011011", 8, false); } }
    public static class PSRL_HS extends SrlScalarOp { public PSRL_HS() { super("psrl.hs t0, t1, t2", "Packed 16-bit shift right logical by scalar", "1000100tttttsssss100fffff0011011", 16, false); } }
    public static class PSRL_DBS extends SrlScalarOp { public PSRL_DBS() { super("psrl.dbs a0, a2, a4", "Packed 8-bit pair shift right logical by scalar", "0000110tttttssss1110ffff00011011", 8, true); } }
    public static class PSRL_DHS extends SrlScalarOp { public PSRL_DHS() { super("psrl.dhs a0, a2, a4", "Packed 16-bit pair shift right logical by scalar", "0000100tttttssss1110ffff00011011", 16, true); } }
    public static class PSRL_DWS extends SrlScalarOp { public PSRL_DWS() { super("psrl.dws a0, a2, a4", "Packed 32-bit pair shift right logical by scalar", "0000101tttttssss1110ffff00011011", 32, true); } }

    public static class PSRA_BS extends SraScalarOp { public PSRA_BS() { super("psra.bs t0, t1, t2", "Packed 8-bit shift right arithmetic by scalar", "1100110tttttsssss100fffff0011011", 8, false); } }
    public static class PSRA_HS extends SraScalarOp { public PSRA_HS() { super("psra.hs t0, t1, t2", "Packed 16-bit shift right arithmetic by scalar", "1100100tttttsssss100fffff0011011", 16, false); } }
    public static class PSRA_DBS extends SraScalarOp { public PSRA_DBS() { super("psra.dbs a0, a2, a4", "Packed 8-bit pair shift right arithmetic by scalar", "0100110tttttssss1110ffff00011011", 8, true); } }
    public static class PSRA_DHS extends SraScalarOp { public PSRA_DHS() { super("psra.dhs a0, a2, a4", "Packed 16-bit pair shift right arithmetic by scalar", "0100100tttttssss1110ffff00011011", 16, true); } }
    public static class PSRA_DWS extends SraScalarOp { public PSRA_DWS() { super("psra.dws a0, a2, a4", "Packed 32-bit pair shift right arithmetic by scalar", "0100101tttttssss1110ffff00011011", 32, true); } }

    public static class PSSHA_HS extends SshaScalarOp { public PSSHA_HS() { super("pssha.hs t0, t1, t2", "Packed 16-bit saturating signed shift arithmetic", "1110100tttttsssss010fffff0011011", 16, false); } }
    public static class PSSHA_DHS extends SshaScalarOp { public PSSHA_DHS() { super("pssha.dhs a0, a2, a4", "Packed 16-bit pair saturating signed shift arithmetic", "0110100tttttssss0110ffff00011011", 16, true); } }
    public static class PSSHA_DWS extends SshaScalarOp { public PSSHA_DWS() { super("pssha.dws a0, a2, a4", "Packed 32-bit pair saturating signed shift arithmetic", "0110101tttttssss0110ffff00011011", 32, true); } }

    // --- Saturation / Clipping ---
    private abstract static class PsatiOp extends PackedShiftImm {
        PsatiOp(String ex, String desc, String mask, int w, boolean p, int immMask) { super(ex, desc, mask, w, p, p, immMask); }
        @Override protected long computeLane(long a, int n) {
            long sa = PackedSimdBase.signExtend(a, elemWidth);
            long minVal = -(1L << n);
            long maxVal = (1L << n) - 1L;
            if (sa < minVal) {
                ControlAndStatusRegisterFile.orRegister("vxsat", 1);
                return minVal;
            }
            if (sa > maxVal) {
                ControlAndStatusRegisterFile.orRegister("vxsat", 1);
                return maxVal;
            }
            return sa;
        }
    }
    public static class PSATI_H extends PsatiOp { public PSATI_H() { super("psati.h t0, t1, 7", "Packed 16-bit signed saturate to (n+1)-bit", "11100001ttttsssss100fffff0011011", 16, false, 0xF); } }
    public static class PSATI_DH extends PsatiOp { public PSATI_DH() { super("psati.dh a0, a2, 7", "Packed 16-bit pair signed saturate to (n+1)-bit", "01100001ttttssss1110ffff00011011", 16, true, 0xF); } }
    public static class PSATI_DW extends PsatiOp { public PSATI_DW() { super("psati.dw a0, a2, 15", "Packed 32-bit pair signed saturate to (n+1)-bit", "0110001tttttssss1110ffff00011011", 32, true, 0x1F); } }

    // --- Sign Extension ---
    public static class PSEXT_H_B extends PackedUnary2 {
        public PSEXT_H_B() { super("psext.h.b t0, t1", "Packed sign-extend even bytes to halfwords", "111000000100sssss010fffff0011011", false, false); }
        @Override protected long compute(long v1) {
            long res = 0L;
            for (int i = 0; i < 2; i++) {
                long b = PackedSimdBase.signExtend((v1 >>> (16 * i)) & 0xFFL, 8);
                res |= (b & 0xFFFFL) << (16 * i);
            }
            return res;
        }
    }
    public static class PSEXT_DH_B extends PackedUnary2 {
        public PSEXT_DH_B() { super("psext.dh.b a0, a2", "Packed pair sign-extend even bytes to halfwords", "011000000100ssss0110ffff00011011", true, true); }
        @Override protected long compute(long v1) {
            long res = 0L;
            for (int i = 0; i < 4; i++) {
                long b = PackedSimdBase.signExtend((v1 >>> (16 * i)) & 0xFFL, 8);
                res |= (b & 0xFFFFL) << (16 * i);
            }
            return res;
        }
    }
    public static class PSEXT_DW_B extends PackedUnary2 {
        public PSEXT_DW_B() { super("psext.dw.b a0, a2", "Packed pair sign-extend byte 0/4 to words", "011000100100ssss0110ffff00011011", true, true); }
        @Override protected long compute(long v1) {
            long w0 = PackedSimdBase.signExtend(v1 & 0xFFL, 8) & 0xFFFFFFFFL;
            long w1 = PackedSimdBase.signExtend((v1 >>> 32) & 0xFFL, 8) & 0xFFFFFFFFL;
            return (w1 << 32) | w0;
        }
    }
    public static class PSEXT_DW_H extends PackedUnary2 {
        public PSEXT_DW_H() { super("psext.dw.h a0, a2", "Packed pair sign-extend halfword 0/2 to words", "011000100101ssss0110ffff00011011", true, true); }
        @Override protected long compute(long v1) {
            long w0 = PackedSimdBase.signExtend(v1 & 0xFFFFL, 16) & 0xFFFFFFFFL;
            long w1 = PackedSimdBase.signExtend((v1 >>> 32) & 0xFFFFL, 16) & 0xFFFFFFFFL;
            return (w1 << 32) | w0;
        }
    }

    // --- Pair Interleave ---
    private abstract static class PairInterleaveOp extends PackedAlu3 {
        private final boolean oddSecond;
        PairInterleaveOp(String ex, String desc, String mask, int w, boolean p, boolean oddSecond) {
            super(ex, desc, mask, w * 2, p, p, p, false);
            this.oddSecond = oddSecond;
        }
        @Override protected long computeLane(long a, long b) {
            int subW = elemWidth / 2;
            long subMask = (1L << subW) - 1L;
            long lo = a & subMask;
            long hi = oddSecond ? ((b >>> subW) & subMask) : (b & subMask);
            return (hi << subW) | lo;
        }
    }
    public static class PPAIRE_B extends PairInterleaveOp { public PPAIRE_B() { super("ppaire.b t0, t1, t2", "Pack even bytes from rs1 and rs2", "1000000tttttsssss100fffff0111011", 8, false, false); } }
    public static class PPAIRE_DB extends PairInterleaveOp { public PPAIRE_DB() { super("ppaire.db a0, a2, a4", "Pack even bytes from register pairs", "1000000tttt0ssss1110ffff00011011", 8, true, false); } }
    public static class PPAIRE_DH extends PairInterleaveOp { public PPAIRE_DH() { super("ppaire.dh a0, a2, a4", "Pack even halfwords from register pairs", "1000001tttt0ssss1110ffff00011011", 16, true, false); } }
    public static class PPAIREO_B extends PairInterleaveOp { public PPAIREO_B() { super("ppaireo.b t0, t1, t2", "Pack even bytes of rs1 with odd bytes of rs2", "1001000tttttsssss100fffff0111011", 8, false, true); } }
    public static class PPAIREO_H extends PairInterleaveOp { public PPAIREO_H() { super("ppaireo.h t0, t1, t2", "Pack even halfword of rs1 with odd halfword of rs2", "1001001tttttsssss100fffff0111011", 16, false, true); } }
    public static class PPAIREO_DB extends PairInterleaveOp { public PPAIREO_DB() { super("ppaireo.db a0, a2, a4", "Pack even bytes of rs1_p with odd bytes of rs2_p", "1001000tttt0ssss1110ffff00011011", 8, true, true); } }
    public static class PPAIREO_DH extends PairInterleaveOp { public PPAIREO_DH() { super("ppaireo.dh a0, a2, a4", "Pack even halfwords of rs1_p with odd halfwords of rs2_p", "1001001tttt0ssss1110ffff00011011", 16, true, true); } }
}
