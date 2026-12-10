package rars.venus.registers;

import rars.Globals;
import rars.riscv.hardware.AddressErrorException;
import rars.riscv.hardware.Memory;
import rars.riscv.hardware.RegisterFile;
import rars.simulator.CallStack;
import rars.util.Binary;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Displays the current RISC-V call stack frames and stack memory words
 * relative to the stack pointer (sp).
 */
public class StackWindow extends JPanel {
    private static final Font MONO = new Font("Monospaced", Font.PLAIN, 12);

    private final DefaultTableModel framesModel;
    private final DefaultTableModel memoryModel;
    private final JLabel statusLabel;
    private final JComboBox<Integer> depthSelector;

    public StackWindow() {
        super(new BorderLayout(4, 4));

        JPanel topBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        statusLabel = new JLabel("sp = 0x00000000  depth = 1");
        statusLabel.setFont(MONO);
        depthSelector = new JComboBox<>(new Integer[]{16, 32, 64, 128});
        depthSelector.setSelectedItem(32);
        depthSelector.addActionListener(e -> updateStack());
        JButton refreshBtn = new JButton("Refresh");
        refreshBtn.addActionListener(e -> updateStack());
        topBar.add(statusLabel);
        topBar.add(new JLabel("Words:"));
        topBar.add(depthSelector);
        topBar.add(refreshBtn);
        add(topBar, BorderLayout.NORTH);

        framesModel = new DefaultTableModel(
                new String[]{"#", "Function", "Entry PC", "Return PC", "Entry SP", "Size"}, 0) {
            @Override
            public boolean isCellEditable(int row, int col) {
                return false;
            }
        };
        JTable framesTable = new JTable(framesModel);
        framesTable.setFont(MONO);
        framesTable.getTableHeader().setReorderingAllowed(false);

        memoryModel = new DefaultTableModel(
                new String[]{"Address", "Offset", "Hex", "Dec", "Note"}, 0) {
            @Override
            public boolean isCellEditable(int row, int col) {
                return false;
            }
        };
        JTable memoryTable = new JTable(memoryModel);
        memoryTable.setFont(MONO);
        memoryTable.getTableHeader().setReorderingAllowed(false);

        JPanel framesPanel = new JPanel(new BorderLayout());
        framesPanel.setBorder(BorderFactory.createTitledBorder("Call Frames"));
        framesPanel.add(new JScrollPane(framesTable), BorderLayout.CENTER);

        JPanel memPanel = new JPanel(new BorderLayout());
        memPanel.setBorder(BorderFactory.createTitledBorder("Stack Memory"));
        memPanel.add(new JScrollPane(memoryTable), BorderLayout.CENTER);

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, framesPanel, memPanel);
        split.setResizeWeight(0.35);
        add(split, BorderLayout.CENTER);

        updateStack();
    }

    public void updateStack() {
        CallStack cs = CallStack.getInstance();
        List<CallStack.Frame> frames = cs.getFramesTopDown();
        int sp = (int) RegisterFile.getRegisters()[RegisterFile.STACK_POINTER_REGISTER].getValueNoNotify();
        statusLabel.setText("sp=" + Binary.intToHexString(sp) + "  frames=" + frames.size());

        framesModel.setRowCount(0);
        Map<Integer, String> frameMarks = new HashMap<>();
        for (int k = 0; k < frames.size(); k++) {
            CallStack.Frame f = frames.get(k);
            int size = cs.getFrameSize(k);
            framesModel.addRow(new Object[]{
                    k,
                    f.getFunctionName(),
                    Binary.intToHexString(f.getEntryPC()),
                    f.getReturnPC() == 0 ? "-" : Binary.intToHexString(f.getReturnPC()),
                    Binary.intToHexString(f.getSpAtEntry()),
                    size + " B"
            });
            frameMarks.merge(f.getSpAtEntry(), "#" + k + " base (" + f.getFunctionName() + ")",
                    (a, b) -> a + ", " + b);
        }

        memoryModel.setRowCount(0);
        int maxWords = (Integer) depthSelector.getSelectedItem();
        int alignedSp = sp & ~3;
        Memory mem = Globals.memory;
        if (mem == null) {
            return;
        }
        for (int i = 0; i < maxWords; i++) {
            int addr = alignedSp + i * 4;
            try {
                int val = mem.getWordNoNotify(addr);
                StringBuilder note = new StringBuilder();
                if (i == 0) {
                    note.append("<- sp");
                }
                String mark = frameMarks.get(addr);
                if (mark != null) {
                    if (note.length() > 0) note.append("; ");
                    note.append(mark);
                }
                memoryModel.addRow(new Object[]{
                        Binary.intToHexString(addr),
                        String.format("+0x%02x", i * 4),
                        Binary.intToHexString(val),
                        val,
                        note.toString()
                });
            } catch (AddressErrorException e) {
                break;
            }
        }
    }
}
