package rars.riscv.instructions;

import rars.riscv.hardware.ControlAndStatusRegisterFile;
import rars.riscv.instructions.PackedSimdBase.PackedAlu3;

/**
 * RISC-V Packed SIMD (P) extension: packed multiply, multiply-high, Q-format multiply,
 * cross-element multiply, and horizontal multiply-add instructions.
 */
public final class PackedSimdMul {
    private PackedSimdMul() {
    }

    // --- Halfword Multiply High & Q-format ---
    public static class PMULH_H extends PackedAlu3 {
        public PMULH_H() { super("pmulh.h t0, t1, t2", "Packed 16-bit signed multiply high", "1000000tttttsssss111fffff0111011", 16, false, false, false, false); }
        @Override protected long computeLane(long a, long b) {
            return (PackedSimdBase.signExtend(a, 16) * PackedSimdBase.signExtend(b, 16)) >> 16;
        }
    }

    public static class PMULHU_H extends PackedAlu3 {
        public PMULHU_H() { super("pmulhu.h t0, t1, t2", "Packed 16-bit unsigned multiply high", "1001000tttttsssss111fffff0111011", 16, false, false, false, false); }
        @Override protected long computeLane(long a, long b) {
            return ((a & 0xFFFFL) * (b & 0xFFFFL)) >>> 16;
        }
    }

    public static class PMULHR_H extends PackedAlu3 {
        public PMULHR_H() { super("pmulhr.h t0, t1, t2", "Packed 16-bit signed rounding multiply high", "1000010tttttsssss111fffff0111011", 16, false, false, false, false); }
        @Override protected long computeLane(long a, long b) {
            long prod = PackedSimdBase.signExtend(a, 16) * PackedSimdBase.signExtend(b, 16);
            return PackedSimdBase.roundShiftRightSigned(prod, 16);
        }
    }

    public static class PMULQ_H extends PackedAlu3 {
        public PMULQ_H() { super("pmulq.h t0, t1, t2", "Packed 16-bit Q15 saturating multiply", "1101000tttttsssss111fffff0111011", 16, false, false, false, false); }
        @Override protected long computeLane(long a, long b) {
            if ((a & 0xFFFFL) == 0x8000L && (b & 0xFFFFL) == 0x8000L) {
                ControlAndStatusRegisterFile.orRegister("vxsat", 1);
                return 0x7FFFL;
            }
            return (PackedSimdBase.signExtend(a, 16) * PackedSimdBase.signExtend(b, 16)) >> 15;
        }
    }

    public static class PMULQR_H extends PackedAlu3 {
        public PMULQR_H() { super("pmulqr.h t0, t1, t2", "Packed 16-bit Q15 rounding saturating multiply", "1101010tttttsssss111fffff0111011", 16, false, false, false, false); }
        @Override protected long computeLane(long a, long b) {
            if ((a & 0xFFFFL) == 0x8000L && (b & 0xFFFFL) == 0x8000L) {
                ControlAndStatusRegisterFile.orRegister("vxsat", 1);
                return 0x7FFFL;
            }
            long prod = PackedSimdBase.signExtend(a, 16) * PackedSimdBase.signExtend(b, 16);
            return PackedSimdBase.roundShiftRightSigned(prod, 15);
        }
    }

    // --- Cross-element Byte->Halfword Multiply ---
    private abstract static class MulHB extends PackedAlu3 {
        private final int selA;
        private final int selB;
        MulHB(String ex, String desc, String mask, int selA, int selB) {
            super(ex, desc, mask, 16, false, false, false, false);
            this.selA = selA;
            this.selB = selB;
        }
        @Override protected long computeLane(long a, long b) {
            long ba = PackedSimdBase.signExtend((a >>> (8 * selA)) & 0xFFL, 8);
            long bb = PackedSimdBase.signExtend((b >>> (8 * selB)) & 0xFFL, 8);
            return ba * bb;
        }
    }
    public static class PMUL_H_B00 extends MulHB { public PMUL_H_B00() { super("pmul.h.b00 t0, t1, t2", "Packed 8x8->16 multiply (even x even)", "1000000tttttsssss011fffff0111011", 0, 0); } }
    public static class PMUL_H_B01 extends MulHB { public PMUL_H_B01() { super("pmul.h.b01 t0, t1, t2", "Packed 8x8->16 multiply (even x odd)", "1001000tttttsssss001fffff0111011", 0, 1); } }
    public static class PMUL_H_B11 extends MulHB { public PMUL_H_B11() { super("pmul.h.b11 t0, t1, t2", "Packed 8x8->16 multiply (odd x odd)", "1001000tttttsssss011fffff0111011", 1, 1); } }

    // --- Horizontal Multiply-Add ---
    public static class PM2ADD_H extends PackedAlu3 {
        public PM2ADD_H() { super("pm2add.h t0, t1, t2", "Packed 2x16-bit signed multiply-add to 32-bit", "1000000tttttsssss101fffff0111011", 32, false, false, false, false); }
        @Override protected long computeLane(long a, long b) {
            long a0 = PackedSimdBase.signExtend(a & 0xFFFFL, 16);
            long a1 = PackedSimdBase.signExtend((a >>> 16) & 0xFFFFL, 16);
            long b0 = PackedSimdBase.signExtend(b & 0xFFFFL, 16);
            long b1 = PackedSimdBase.signExtend((b >>> 16) & 0xFFFFL, 16);
            return a0 * b0 + a1 * b1;
        }
    }

    public static class PM2ADD_HX extends PackedAlu3 {
        public PM2ADD_HX() { super("pm2add.hx t0, t1, t2", "Packed 2x16-bit signed crossed multiply-add to 32-bit", "1001000tttttsssss101fffff0111011", 32, false, false, false, false); }
        @Override protected long computeLane(long a, long b) {
            long a0 = PackedSimdBase.signExtend(a & 0xFFFFL, 16);
            long a1 = PackedSimdBase.signExtend((a >>> 16) & 0xFFFFL, 16);
            long b0 = PackedSimdBase.signExtend(b & 0xFFFFL, 16);
            long b1 = PackedSimdBase.signExtend((b >>> 16) & 0xFFFFL, 16);
            return a0 * b1 + a1 * b0;
        }
    }

    public static class PM4ADD_B extends PackedAlu3 {
        public PM4ADD_B() { super("pm4add.b t0, t1, t2", "Packed 4x8-bit signed multiply-add to 32-bit", "1000010tttttsssss101fffff0111011", 32, false, false, false, false); }
        @Override protected long computeLane(long a, long b) {
            long sum = 0L;
            for (int i = 0; i < 4; i++) {
                long ai = PackedSimdBase.signExtend((a >>> (8 * i)) & 0xFFL, 8);
                long bi = PackedSimdBase.signExtend((b >>> (8 * i)) & 0xFFL, 8);
                sum += ai * bi;
            }
            return sum;
        }
    }
}
