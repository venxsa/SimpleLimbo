package org.simplelimbo.protocol.io;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufOutputStream;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

public final class PacketByteBuf {
    private static final int NBT_STRING = 8;

    private final ByteBuf buffer;

    public PacketByteBuf(ByteBuf buffer) {
        this.buffer = buffer;
    }

    public static int varIntSize(int value) {
        int size = 1;
        while ((value & ~0x7F) != 0) {
            value >>>= 7;
            size++;
        }
        return size;
    }

    public int readVarInt() {
        int value = 0;
        for (int shift = 0; shift < 35; shift += 7) {
            byte current = buffer.readByte();
            value |= (current & 0x7F) << shift;
            if ((current & 0x80) == 0) {
                return value;
            }
        }
        throw new IllegalArgumentException("VarInt is too long");
    }

    public void writeVarInt(int value) {
        while ((value & ~0x7F) != 0) {
            buffer.writeByte(value & 0x7F | 0x80);
            value >>>= 7;
        }
        buffer.writeByte(value);
    }

    public String readString(int maxLength) {
        int length = readVarInt();
        if (length < 0 || length > maxLength * 3 || length > buffer.readableBytes()) {
            throw new IllegalArgumentException("Invalid string length " + length);
        }
        String value = buffer.readCharSequence(length, StandardCharsets.UTF_8).toString();
        if (value.length() > maxLength) {
            throw new IllegalArgumentException("String is too long");
        }
        return value;
    }

    public void writeString(String value) {
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        writeVarInt(bytes.length);
        buffer.writeBytes(bytes);
    }

    public void writeTextComponent(String text) {
        buffer.writeByte(NBT_STRING);
        try (ByteBufOutputStream out = new ByteBufOutputStream(buffer)) {
            out.writeUTF(text);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public UUID readUuid() {
        return new UUID(buffer.readLong(), buffer.readLong());
    }

    public void writeUuid(UUID uuid) {
        buffer.writeLong(uuid.getMostSignificantBits());
        buffer.writeLong(uuid.getLeastSignificantBits());
    }

    public int readUnsignedShort() {
        return buffer.readUnsignedShort();
    }

    public boolean readBoolean() {
        return buffer.readBoolean();
    }

    public int readableBytes() {
        return buffer.readableBytes();
    }

    public byte[] readRemainingBytes() {
        byte[] bytes = new byte[buffer.readableBytes()];
        buffer.readBytes(bytes);
        return bytes;
    }

    public int readInt() {
        return buffer.readInt();
    }

    public long readLong() {
        return buffer.readLong();
    }

    public void writeBytes(byte[] bytes) {
        buffer.writeBytes(bytes);
    }

    public void writeByte(int value) {
        buffer.writeByte(value);
    }

    public void writeBoolean(boolean value) {
        buffer.writeBoolean(value);
    }

    public void writeShort(int value) {
        buffer.writeShort(value);
    }

    public void writeInt(int value) {
        buffer.writeInt(value);
    }

    public void writeLong(long value) {
        buffer.writeLong(value);
    }

    public void writeFloat(float value) {
        buffer.writeFloat(value);
    }

    public void writeDouble(double value) {
        buffer.writeDouble(value);
    }
}
