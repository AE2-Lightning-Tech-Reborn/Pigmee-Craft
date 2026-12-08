package com.moakiee.pigmeecraft.workstation;

import java.io.ByteArrayOutputStream;
import java.util.UUID;

/** One ordered transfer; reserves memory only for bytes that have arrived. */
public final class PigmeeSnapshotAssembly {
    private UUID transfer;
    private int kind, length, next;
    private ByteArrayOutputStream bytes;
    public byte[] accept(PigmeeSnapshotPacket part) {
        if (part.index() == 0) {
            clear(); transfer = part.transfer(); kind = part.kind(); length = part.length(); bytes = new ByteArrayOutputStream(Math.min(length, PigmeeSnapshotPacket.PART_BYTES));
        }
        if (bytes == null || !part.transfer().equals(transfer) || part.kind() != kind || part.length() != length || part.index() != next) {
            clear(); return null;
        }
        bytes.writeBytes(part.data()); next++;
        if (bytes.size() < length) return null;
        byte[] result = bytes.toByteArray(); clear(); return result;
    }
    public void clear() { transfer = null; bytes = null; length = next = 0; }
    public int retainedBytes() { return bytes == null ? 0 : bytes.size(); }
}
