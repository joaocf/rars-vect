package rars.venus.util;

import rars.Globals;
import rars.util.Binary;
import rars.venus.NumberDisplayBaseChooser;

import javax.swing.*;
import java.util.function.Consumer;

/**
 * Display format options for register and data-segment values.
 */
public enum ValueFormat {
    GLOBAL("Default (Global)"),
    HEX("Hexadecimal"),
    SIGNED_DEC("Signed Decimal"),
    UNSIGNED_DEC("Unsigned Decimal"),
    BINARY("Binary"),
    ASCII("ASCII"),
    FLOAT("Float");

    private final String label;

    ValueFormat(String label) {
        this.label = label;
    }

    @Override
    public String toString() {
        return label;
    }

    public static ValueFormat[] windowFormats() {
        return new ValueFormat[]{GLOBAL, HEX, SIGNED_DEC, UNSIGNED_DEC, BINARY, ASCII};
    }

    public static ValueFormat[] windowFormatsWithFloat() {
        return new ValueFormat[]{GLOBAL, HEX, SIGNED_DEC, UNSIGNED_DEC, BINARY, ASCII, FLOAT};
    }

    public static ValueFormat[] overrideFormats() {
        return new ValueFormat[]{HEX, SIGNED_DEC, UNSIGNED_DEC, BINARY, ASCII};
    }

    public static ValueFormat[] overrideFormatsWithFloat() {
        return new ValueFormat[]{HEX, SIGNED_DEC, UNSIGNED_DEC, BINARY, ASCII, FLOAT};
    }

    /**
     * Format a 32-bit integer according to the requested format (falling back to globalBase when GLOBAL).
     */
    public static String formatInt32(int value, ValueFormat fmt, int globalBase) {
        ValueFormat effective = resolve(fmt, globalBase, false);
        switch (effective) {
            case HEX:
                return Binary.intToHexString(value);
            case UNSIGNED_DEC:
                return Integer.toUnsignedString(value);
            case BINARY:
                return "0b" + Binary.intToBinaryString(value);
            case ASCII:
                return Binary.intToAscii(value);
            case FLOAT:
                return Float.toString(Float.intBitsToFloat(value));
            case SIGNED_DEC:
            default:
                return Integer.toString(value);
        }
    }

    /**
     * Format a 64-bit integer according to the requested format (falling back to globalBase when GLOBAL).
     */
    public static String formatInt64(long value, ValueFormat fmt, int globalBase) {
        ValueFormat effective = resolve(fmt, globalBase, false);
        switch (effective) {
            case HEX:
                return Binary.longToHexString(value);
            case UNSIGNED_DEC:
                return Long.toUnsignedString(value);
            case BINARY:
                return "0b" + Binary.intToBinaryString((int) (value >>> 32)) + Binary.intToBinaryString((int) value);
            case ASCII:
                return Binary.intToAscii((int) (value >>> 32)) + Binary.intToAscii((int) value);
            case FLOAT:
                return Double.toString(Double.longBitsToDouble(value));
            case SIGNED_DEC:
            default:
                return Long.toString(value);
        }
    }

    /**
     * Format a floating-point register (NaN-boxed 32-bit float or 64-bit double).
     */
    public static String formatFloatRegister(long value, ValueFormat fmt, int globalBase) {
        boolean isSingle = (value & 0xFFFFFFFF_00000000L) == 0xFFFFFFFF_00000000L;
        if (fmt == null || fmt == GLOBAL) {
            if (isSingle) {
                return NumberDisplayBaseChooser.formatFloatNumber((int) value, globalBase);
            }
            return NumberDisplayBaseChooser.formatDoubleNumber(value, globalBase);
        }
        if (fmt == FLOAT) {
            if (isSingle) {
                return Float.toString(Float.intBitsToFloat((int) value));
            }
            return Double.toString(Double.longBitsToDouble(value));
        }
        return isSingle ? formatInt32((int) value, fmt, globalBase) : formatInt64(value, fmt, globalBase);
    }

    /**
     * Format an arbitrary-width byte/halfword/word/doubleword element (used by VectorWindow).
     */
    public static String formatElement(long rawValue, int bitWidth, ValueFormat fmt) {
        long mask = (bitWidth >= 64) ? -1L : ((1L << bitWidth) - 1L);
        long uval = rawValue & mask;
        switch (fmt) {
            case HEX:
                return String.format("0x%0" + (bitWidth / 4) + "x", uval);
            case SIGNED_DEC: {
                int shift = 64 - bitWidth;
                long sval = (rawValue << shift) >> shift;
                return Long.toString(sval);
            }
            case UNSIGNED_DEC:
                return Long.toUnsignedString(uval);
            case BINARY:
                if (bitWidth == 64) {
                    return "0b" + Binary.intToBinaryString((int) (uval >>> 32)) + Binary.intToBinaryString((int) uval);
                }
                return "0b" + Binary.intToBinaryString((int) uval, bitWidth);
            case ASCII: {
                int numBytes = bitWidth / 8;
                StringBuilder sb = new StringBuilder(numBytes * 2);
                for (int b = numBytes - 1; b >= 0; b--) {
                    int byteVal = (int) ((uval >>> (b * 8)) & 0xFF);
                    sb.append((byteVal < Globals.ASCII_TABLE.length)
                            ? Globals.ASCII_TABLE[byteVal]
                            : Globals.ASCII_NON_PRINT);
                }
                return sb.toString();
            }
            case FLOAT:
                if (bitWidth == 32) {
                    return Float.toString(Float.intBitsToFloat((int) uval));
                } else if (bitWidth == 64) {
                    return Double.toString(Double.longBitsToDouble(uval));
                } else {
                    return String.format("0x%0" + (bitWidth / 4) + "x", uval);
                }
            default:
                return Long.toString(uval);
        }
    }

    private static ValueFormat resolve(ValueFormat fmt, int globalBase, boolean defaultFloat) {
        if (fmt != null && fmt != GLOBAL) {
            return fmt;
        }
        if (globalBase == NumberDisplayBaseChooser.HEXADECIMAL) {
            return HEX;
        }
        if (globalBase == NumberDisplayBaseChooser.ASCII) {
            return ASCII;
        }
        return defaultFloat ? FLOAT : SIGNED_DEC;
    }

    /**
     * Adds a "Format Value As" submenu (and "Clear All Format Overrides" if hasOverrides) to a JPopupMenu.
     */
    public static void addFormatMenuItems(JPopupMenu popup,
                                          ValueFormat currentOverride,
                                          ValueFormat[] choices,
                                          Consumer<ValueFormat> onSelect,
                                          boolean hasAnyOverrides,
                                          Runnable onClearAll) {
        popup.addSeparator();
        JMenu formatMenu = new JMenu("Format Value As");
        ButtonGroup group = new ButtonGroup();

        JRadioButtonMenuItem defaultItem = new JRadioButtonMenuItem("Default (Window)", currentOverride == null);
        defaultItem.addActionListener(e -> onSelect.accept(null));
        group.add(defaultItem);
        formatMenu.add(defaultItem);
        formatMenu.addSeparator();

        for (ValueFormat choice : choices) {
            JRadioButtonMenuItem item = new JRadioButtonMenuItem(choice.toString(), currentOverride == choice);
            item.addActionListener(e -> onSelect.accept(choice));
            group.add(item);
            formatMenu.add(item);
        }
        popup.add(formatMenu);

        if (hasAnyOverrides && onClearAll != null) {
            JMenuItem clearAllItem = new JMenuItem("Clear All Format Overrides");
            clearAllItem.addActionListener(e -> onClearAll.run());
            popup.add(clearAllItem);
        }
    }
}
