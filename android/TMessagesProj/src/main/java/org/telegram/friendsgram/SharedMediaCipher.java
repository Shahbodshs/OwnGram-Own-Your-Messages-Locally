package org.telegram.friendsgram;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

public final class SharedMediaCipher {
    public static final String PREFIX = "FGM1:";
    public static final int PHOTO = 1, VIDEO = 2, VOICE = 3, FILE = 4;
    public static final int MAX_THUMBNAIL_BYTES = 1100;
    private static final int MAX_WIRE_CAPTION = 4000;
    private static final int MAX_METADATA_BYTES = 2938;
    private static final long MAX_FILE_BYTES = 2_000_000_000L;
    private static final byte[] METADATA_CONTEXT = "FriendsGram/media-metadata/v1".getBytes(StandardCharsets.US_ASCII);
    private static final String FILE_CONTEXT = "FriendsGram/media-file/v1/";
    private static final SecureRandom RANDOM = new SecureRandom();

    public static final class Metadata {
        public final byte[] binding;
        public final int kind;
        public final long fileSize;
        public final long encryptedSize;
        public final int width;
        public final int height;
        public final double duration;
        public final boolean roundVideo;
        public final boolean spoiler;
        public final String name;
        public final String mime;
        public final String caption;
        public final byte[] thumbnail;
        public final byte[] waveform;

        public Metadata(byte[] binding, int kind, long fileSize, long encryptedSize, int width, int height,
                        double duration, boolean roundVideo, boolean spoiler, String name, String mime,
                        String caption, byte[] thumbnail, byte[] waveform) {
            this.binding = binding.clone();
            this.kind = kind;
            this.fileSize = fileSize;
            this.encryptedSize = encryptedSize;
            this.width = width;
            this.height = height;
            this.duration = duration;
            this.roundVideo = roundVideo;
            this.spoiler = spoiler;
            this.name = name;
            this.mime = mime;
            this.caption = caption;
            this.thumbnail = thumbnail.clone();
            this.waveform = waveform.clone();
        }

        public String cacheId() {
            return Base64.getUrlEncoder().withoutPadding().encodeToString(binding);
        }

        Metadata withCaption(String updated) {
            return new Metadata(binding, kind, fileSize, encryptedSize, width, height, duration, roundVideo,
                    spoiler, name, mime, updated, thumbnail, waveform);
        }
    }

    private SharedMediaCipher() {}

    public static boolean isEnvelope(String value) {
        return value != null && value.startsWith(PREFIX);
    }

    static byte[] newBinding() {
        byte[] binding = new byte[16];
        RANDOM.nextBytes(binding);
        return binding;
    }

    static String encode(SharedContentCipher cipher, Metadata metadata) throws IOException, GeneralSecurityException {
        validate(metadata);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream output = new DataOutputStream(bytes)) {
            output.write(metadata.binding);
            output.writeByte(metadata.kind);
            output.writeInt((int) metadata.fileSize);
            output.writeInt((int) metadata.encryptedSize);
            output.writeInt(metadata.width);
            output.writeInt(metadata.height);
            output.writeDouble(metadata.duration);
            output.writeBoolean(metadata.roundVideo);
            output.writeBoolean(metadata.spoiler);
            output.writeUTF(metadata.name);
            output.writeUTF(metadata.mime);
            output.writeUTF(metadata.caption);
            writeBytes(output, metadata.thumbnail);
            writeBytes(output, metadata.waveform);
        }
        if (bytes.size() > MAX_METADATA_BYTES) {
            throw new IllegalArgumentException("The encrypted attachment caption is too long. Shorten it and try again.");
        }
        String value = PREFIX + Base64.getEncoder().encodeToString(cipher.seal(bytes.toByteArray(), METADATA_CONTEXT));
        if (value.length() > MAX_WIRE_CAPTION) {
            throw new GeneralSecurityException("Encrypted media metadata exceeds the server limit.");
        }
        return value;
    }

    static Metadata decode(SharedContentCipher cipher, String value) throws IOException, GeneralSecurityException {
        if (!isEnvelope(value) || value.length() > MAX_WIRE_CAPTION) {
            throw new GeneralSecurityException("Invalid encrypted attachment metadata.");
        }
        byte[] ciphertext = Base64.getDecoder().decode(value.substring(PREFIX.length()));
        byte[] bytes = cipher.open(ciphertext, METADATA_CONTEXT, MAX_METADATA_BYTES);
        try (DataInputStream input = new DataInputStream(new ByteArrayInputStream(bytes))) {
            byte[] binding = new byte[16];
            input.readFully(binding);
            Metadata metadata = new Metadata(binding, input.readUnsignedByte(), input.readInt(), input.readInt(),
                    input.readInt(), input.readInt(), input.readDouble(), input.readBoolean(), input.readBoolean(),
                    input.readUTF(), input.readUTF(), input.readUTF(),
                    readBytes(input, MAX_THUMBNAIL_BYTES), readBytes(input, 128));
            if (input.read() != -1) {
                throw new IOException("Unexpected data after attachment metadata.");
            }
            return validate(metadata);
        }
    }

    private static Metadata validate(Metadata metadata) throws GeneralSecurityException {
        if (metadata.binding.length != 16 || metadata.kind < PHOTO || metadata.kind > FILE ||
                metadata.fileSize < 0 || metadata.fileSize > MAX_FILE_BYTES ||
                metadata.encryptedSize <= metadata.fileSize || metadata.encryptedSize > Integer.MAX_VALUE ||
                metadata.width < 0 || metadata.width > 32768 || metadata.height < 0 || metadata.height > 32768 ||
                Double.isNaN(metadata.duration) || Double.isInfinite(metadata.duration) || metadata.duration < 0 ||
                metadata.name.length() > 240 || metadata.mime.length() > 100 ||
                metadata.thumbnail.length > MAX_THUMBNAIL_BYTES || metadata.waveform.length > 128) {
            throw new GeneralSecurityException("Invalid encrypted attachment metadata.");
        }
        return metadata;
    }

    static long encrypt(SharedContentCipher cipher, InputStream input, OutputStream output, byte[] binding)
            throws GeneralSecurityException, IOException {
        try (OutputStream encrypting = cipher.encryptingStream(output, fileContext(binding))) {
            return copyBounded(input, encrypting, MAX_FILE_BYTES);
        }
    }

    static void decrypt(SharedContentCipher cipher, InputStream input, OutputStream output, Metadata metadata)
            throws GeneralSecurityException, IOException {
        try (InputStream decrypting = cipher.decryptingStream(input, fileContext(metadata.binding))) {
            if (copyBounded(decrypting, output, metadata.fileSize) != metadata.fileSize) {
                throw new IOException("Encrypted attachment size check failed.");
            }
        }
    }

    private static byte[] fileContext(byte[] binding) {
        return (FILE_CONTEXT + Base64.getUrlEncoder().withoutPadding().encodeToString(binding)).getBytes(StandardCharsets.US_ASCII);
    }

    private static long copyBounded(InputStream input, OutputStream output, long maximum) throws IOException {
        byte[] buffer = new byte[64 * 1024];
        long copied = 0;
        int count;
        while ((count = input.read(buffer)) != -1) {
            copied += count;
            if (copied > maximum) {
                throw new IOException("Attachment exceeds its size limit.");
            }
            output.write(buffer, 0, count);
        }
        return copied;
    }

    private static void writeBytes(DataOutputStream output, byte[] value) throws IOException {
        output.writeShort(value.length);
        output.write(value);
    }

    private static byte[] readBytes(DataInputStream input, int maximum) throws IOException {
        int size = input.readUnsignedShort();
        if (size > maximum) {
            throw new IOException("Invalid media metadata field length.");
        }
        byte[] value = new byte[size];
        input.readFully(value);
        return value;
    }
}
