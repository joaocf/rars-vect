package rars.riscv.hardware;

import java.util.Arrays;
import rars.util.Observable;

/**
 * Represents a single RISC-V Vector register (v0-v31) of length VLEN bits.
 * Elements are stored in little-endian byte order.
 */
public class VectorRegister extends Observable {
    private final String name;
    private final int number;
    private byte[] data;

    public VectorRegister(String name, int number, int vlenBytes) {
        this.name = name;
        this.number = number;
        this.data = new byte[vlenBytes];
    }

    public String getName() {
        return name;
    }

    public int getNumber() {
        return number;
    }

    public synchronized byte[] getBytes() {
        notifyAnyObservers(AccessNotice.READ);
        return Arrays.copyOf(data, data.length);
    }

    public synchronized byte[] getBytesNoNotify() {
        return Arrays.copyOf(data, data.length);
    }

    public synchronized byte[] setBytes(byte[] newData) {
        byte[] old = Arrays.copyOf(data, data.length);
        int len = Math.min(data.length, newData.length);
        System.arraycopy(newData, 0, data, 0, len);
        if (len < data.length) {
            Arrays.fill(data, len, data.length, (byte) 0);
        }
        notifyAnyObservers(AccessNotice.WRITE);
        return old;
    }

    public synchronized byte[] setBytesBackdoor(byte[] newData) {
        byte[] old = Arrays.copyOf(data, data.length);
        int len = Math.min(data.length, newData.length);
        System.arraycopy(newData, 0, data, 0, len);
        if (len < data.length) {
            Arrays.fill(data, len, data.length, (byte) 0);
        }
        return old;
    }

    public synchronized void resetValue() {
        Arrays.fill(data, (byte) 0);
    }

    public synchronized void resize(int vlenBytes) {
        this.data = new byte[vlenBytes];
    }

    public synchronized long getElementUnsigned(int index, int sew) {
        int byteIndex = index * (sew >>> 3);
        switch (sew) {
            case 8:
                return data[byteIndex] & 0xFFL;
            case 16:
                return (data[byteIndex] & 0xFFL)
                        | ((data[byteIndex + 1] & 0xFFL) << 8);
            case 32:
                return (data[byteIndex] & 0xFFL)
                        | ((data[byteIndex + 1] & 0xFFL) << 8)
                        | ((data[byteIndex + 2] & 0xFFL) << 16)
                        | ((data[byteIndex + 3] & 0xFFL) << 24);
            default:
                throw new IllegalArgumentException("Unsupported SEW: " + sew);
        }
    }

    public synchronized long getElementSigned(int index, int sew) {
        long u = getElementUnsigned(index, sew);
        switch (sew) {
            case 8:
                return (byte) u;
            case 16:
                return (short) u;
            case 32:
                return (int) u;
            default:
                throw new IllegalArgumentException("Unsupported SEW: " + sew);
        }
    }

    public synchronized void setElement(int index, int sew, long value) {
        int byteIndex = index * (sew >>> 3);
        switch (sew) {
            case 8:
                data[byteIndex] = (byte) (value & 0xFFL);
                break;
            case 16:
                data[byteIndex] = (byte) (value & 0xFFL);
                data[byteIndex + 1] = (byte) ((value >>> 8) & 0xFFL);
                break;
            case 32:
                data[byteIndex] = (byte) (value & 0xFFL);
                data[byteIndex + 1] = (byte) ((value >>> 8) & 0xFFL);
                data[byteIndex + 2] = (byte) ((value >>> 16) & 0xFFL);
                data[byteIndex + 3] = (byte) ((value >>> 24) & 0xFFL);
                break;
            default:
                throw new IllegalArgumentException("Unsupported SEW: " + sew);
        }
    }

    public synchronized boolean getMaskBit(int index) {
        return ((data[index >>> 3] >>> (index & 7)) & 1) != 0;
    }

    public synchronized void setMaskBit(int index, boolean value) {
        int byteIdx = index >>> 3;
        int bitMask = 1 << (index & 7);
        if (value) {
            data[byteIdx] |= (byte) bitMask;
        } else {
            data[byteIdx] &= (byte) ~bitMask;
        }
    }

    public synchronized void notifyWrite() {
        notifyAnyObservers(AccessNotice.WRITE);
    }

    private void notifyAnyObservers(int type) {
        if (this.countObservers() > 0) {
            this.setChanged();
            this.notifyObservers(new RegisterAccessNotice(type, this.name));
        }
    }
}
