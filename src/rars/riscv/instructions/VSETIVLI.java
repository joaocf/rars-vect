package rars.riscv.instructions;

import rars.ProgramStatement;
import rars.SimulationException;
import rars.riscv.BasicInstruction;
import rars.riscv.BasicInstructionFormat;

public class VSETIVLI extends BasicInstruction {
    public VSETIVLI() {
        super("vsetivli t0, 4, e32, m1, ta, ma",
                "Set vector length and type using immediate AVL and vtypei",
                BasicInstructionFormat.I_FORMAT,
                "11 tttttttttt sssss 111 fffff 1010111");
    }

    @Override
    public void simulate(ProgramStatement statement) throws SimulationException {
        int[] ops = statement.getOperands();
        VectorConfigHelper.executeVsetvl(ops[0], 0, true, ops[1], ops[2]);
    }
}
