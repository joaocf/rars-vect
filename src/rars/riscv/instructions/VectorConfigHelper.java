package rars.riscv.instructions;

import rars.riscv.hardware.ControlAndStatusRegisterFile;
import rars.riscv.hardware.RegisterFile;
import rars.riscv.hardware.VectorRegisterFile;

/**
 * Shared RVV configuration logic for vsetvli, vsetivli, and vsetvl.
 */
public final class VectorConfigHelper {
    private VectorConfigHelper() {
    }

    public static void executeVsetvl(int rd, int rs1, boolean isImm, int uimm5, int vtypeVal) {
        int vlmul = vtypeVal & 0x7;
        int vsew = (vtypeVal >>> 3) & 0x7;
        int reserved = vtypeVal & ~0xFF;

        int lmul8 = decodeLmulTimes8(vlmul);
        int sew = (vsew <= 2) ? (8 << vsew) : 0; // ELEN = 32: only e8, e16, e32 supported

        boolean illegal = (reserved != 0) || (lmul8 == 0) || (sew == 0)
                || (sew * 8 / lmul8 > VectorRegisterFile.ELEN);

        if (illegal) {
            setVill(rd);
            return;
        }

        int vlmax = VectorRegisterFile.getVlmax(sew, lmul8);
        int newVl;

        if (!isImm && rs1 == 0 && rd == 0) {
            // Keep existing vl if vtype was valid and VLMAX is unchanged
            if (VectorRegisterFile.isVill() || vlmax != VectorRegisterFile.getVlmax()) {
                setVill(rd);
                return;
            }
            newVl = VectorRegisterFile.getVl();
        } else {
            long avl;
            if (isImm) {
                avl = uimm5 & 0x1FL;
            } else if (rs1 != 0) {
                avl = Integer.toUnsignedLong(RegisterFile.getValue(rs1));
            } else {
                avl = 0xFFFFFFFFL; // rs1 == x0, rd != x0 -> AVL = max -> vl = VLMAX
            }
            newVl = (int) Math.min(avl, vlmax);
        }

        ControlAndStatusRegisterFile.updateRegisterBackdoor("vtype", vtypeVal & 0xFFL);
        ControlAndStatusRegisterFile.updateRegisterBackdoor("vl", newVl & 0xFFFFFFFFL);
        VectorRegisterFile.clearVstart();
        if (rd != 0) {
            RegisterFile.updateRegister(rd, newVl);
        }
    }

    private static void setVill(int rd) {
        ControlAndStatusRegisterFile.updateRegisterBackdoor("vtype", 0x80000000L);
        ControlAndStatusRegisterFile.updateRegisterBackdoor("vl", 0L);
        VectorRegisterFile.clearVstart();
        if (rd != 0) {
            RegisterFile.updateRegister(rd, 0);
        }
    }

    private static int decodeLmulTimes8(int vlmul) {
        switch (vlmul) {
            case 0: return 8;
            case 1: return 16;
            case 2: return 32;
            case 3: return 64;
            case 5: return 4;
            case 6: return 2;
            case 7: return 1;
            default: return 0;
        }
    }
}
