package rars.riscv.instructions;

import rars.ProgramStatement;
import rars.SimulationException;
import rars.riscv.BasicInstruction;
import rars.riscv.BasicInstructionFormat;

public class VSETVLI extends BasicInstruction {
    public VSETVLI() {
        super("vsetvli t0, t1, e32, m1, ta, ma",
                "Set vector length and type using immediate vtypei",
                BasicInstructionFormat.I_FORMAT,
                "0 ttttttttttt sssss 111 fffff 1010111");
    }

    @Override
    public void simulate(ProgramStatement statement) throws SimulationException {
        int[] ops = statement.getOperands();
        VectorConfigHelper.executeVsetvl(ops[0], ops[1], false, 0, ops[2]);
    }
}
