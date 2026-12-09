package rars.venus.util;

import rars.riscv.hardware.Register;
import rars.venus.NumberDisplayBaseChooser;

import javax.swing.*;
import java.util.function.Consumer;

/**
 * Packed SIMD lane display modes for integer registers in RegistersWindow.
 */
public enum LaneMode {
    SCALAR("Scalar"),
    PACK_4X8("4 x 8-bit"),
    PACK_2X16("2 x 16-bit"),
    PAIR_8X8("Pair 8 x 8-bit"),
    PAIR_4X16("Pair 4 x 16-bit"),
    PAIR_2X32("Pair 2 x 32-bit");

    private final String label;

    LaneMode(String label) {
        this.label = label;
    }

    @Override
    public String toString() {
        return label;
    }

    public boolean isPair() {
        return this == PAIR_8X8 || this == PAIR_4X16 || this == PAIR_2X32;
    }

    /**
     * Formats a register (or even/odd register pair) as packed SIMD lanes.
     * Returns null when SCALAR (caller handles standard scalar formatting).
     */
    public static String formatLanes(Register[] regs, int row, LaneMode lane, ValueFormat fmt, int globalBase) {
        if (lane == null || lane == SCALAR || regs[row].getNumber() == -1) {
            return null;
        }
        ValueFormat resolvedFmt = resolveFormat(fmt, globalBase);
        int elemWidth;
        int count;
        long rawBits;

        switch (lane) {
            case PACK_4X8:
                elemWidth = 8;
                count = 4;
                rawBits = regs[row].getValue() & 0xFFFFFFFFL;
                break;
            case PACK_2X16:
                elemWidth = 16;
                count = 2;
                rawBits = regs[row].getValue() & 0xFFFFFFFFL;
                break;
            case PAIR_8X8:
            case PAIR_4X16:
            case PAIR_2X32: {
                int baseIdx = row & ~1;
                if (baseIdx + 1 >= regs.length || regs[baseIdx + 1].getNumber() == -1) {
                    return null;
                }
                long lo = regs[baseIdx].getValue() & 0xFFFFFFFFL;
                long hi = regs[baseIdx + 1].getValue() & 0xFFFFFFFFL;
                rawBits = (hi << 32) | lo;
                if (lane == PAIR_8X8) {
                    elemWidth = 8;
                    count = 8;
                } else if (lane == PAIR_4X16) {
                    elemWidth = 16;
                    count = 4;
                } else {
                    elemWidth = 32;
                    count = 2;
                }
                break;
            }
            default:
                return null;
        }

        long mask = (elemWidth >= 64) ? -1L : ((1L << elemWidth) - 1L);
        StringBuilder sb = new StringBuilder("[");
        for (int i = count - 1; i >= 0; i--) {
            if (i < count - 1) {
                sb.append(", ");
            }
            long elem = (rawBits >>> (i * elemWidth)) & mask;
            sb.append(ValueFormat.formatElement(elem, elemWidth, resolvedFmt));
        }
        sb.append("]");
        return sb.toString();
    }

    private static ValueFormat resolveFormat(ValueFormat fmt, int globalBase) {
        if (fmt != null && fmt != ValueFormat.GLOBAL) {
            return fmt;
        }
        if (globalBase == NumberDisplayBaseChooser.HEXADECIMAL) {
            return ValueFormat.HEX;
        }
        if (globalBase == NumberDisplayBaseChooser.ASCII) {
            return ValueFormat.ASCII;
        }
        return ValueFormat.SIGNED_DEC;
    }

    /**
     * Adds a "Display Lanes As" submenu to a JPopupMenu.
     */
    public static void addLaneMenuItems(JPopupMenu popup,
                                        LaneMode currentOverride,
                                        boolean allowPair,
                                        Consumer<LaneMode> onSelect,
                                        boolean hasAnyOverrides,
                                        Runnable onClearAll) {
        JMenu laneMenu = new JMenu("Display Lanes As");
        ButtonGroup group = new ButtonGroup();

        JRadioButtonMenuItem defaultItem = new JRadioButtonMenuItem("Default (Window)", currentOverride == null);
        defaultItem.addActionListener(e -> onSelect.accept(null));
        group.add(defaultItem);
        laneMenu.add(defaultItem);
        laneMenu.addSeparator();

        for (LaneMode mode : values()) {
            if (mode.isPair() && !allowPair) {
                continue;
            }
            JRadioButtonMenuItem item = new JRadioButtonMenuItem(mode.toString(), currentOverride == mode);
            item.addActionListener(e -> onSelect.accept(mode));
            group.add(item);
            laneMenu.add(item);
        }
        popup.add(laneMenu);

        if (hasAnyOverrides && onClearAll != null) {
            JMenuItem clearAllItem = new JMenuItem("Clear All Lane Overrides");
            clearAllItem.addActionListener(e -> onClearAll.run());
            popup.add(clearAllItem);
        }
    }
}
