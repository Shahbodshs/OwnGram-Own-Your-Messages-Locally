package org.telegram.friendsgram;

import com.google.crypto.tink.InsecureSecretKeyAccess;
import com.google.crypto.tink.KeysetHandle;
import com.google.crypto.tink.StreamingAead;
import com.google.crypto.tink.streamingaead.AesGcmHkdfStreamingKey;
import com.google.crypto.tink.streamingaead.AesGcmHkdfStreamingParameters;
import com.google.crypto.tink.streamingaead.StreamingAeadConfig;
import com.google.crypto.tink.util.SecretBytes;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Arrays;
import java.util.Base64;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;

public final class SharedContentCipher {
    public static final String PREFIX = "FG1:";
    private static final String COMPRESSED_PREFIX = "FGZ1:";
    public static final int KEY_BYTES = 32;
    // Keep the ASCII envelope under the Community message length limit.
    private static final int MAX_TEXT_BYTES = 16 * 1024;
    private static final byte[] TEXT_CONTEXT = "FriendsGram/text/v1".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] COMPRESSED_TEXT_CONTEXT = "FriendsGram/compressed-text/v1".getBytes(StandardCharsets.US_ASCII);

    private final StreamingAead streaming;

    public SharedContentCipher(byte[] sharedSecret) throws GeneralSecurityException {
        if (sharedSecret.length != KEY_BYTES) {
            throw new GeneralSecurityException("Encryption Key must contain 32 bytes.");
        }
        StreamingAeadConfig.register();
        AesGcmHkdfStreamingParameters parameters = new AesGcmHkdfStreamingParameters.Builder()
                .setKeySizeBytes(KEY_BYTES)
                .setDerivedAesGcmKeySizeBytes(KEY_BYTES)
                .setHkdfHashType(AesGcmHkdfStreamingParameters.HashType.SHA256)
                .setCiphertextSegmentSizeBytes(4096)
                .build();
        AesGcmHkdfStreamingKey key = AesGcmHkdfStreamingKey.create(parameters,
                SecretBytes.copyFrom(sharedSecret, InsecureSecretKeyAccess.get()));
        streaming = KeysetHandle.newBuilder()
                .addEntry(KeysetHandle.importKey(key).withFixedId(1).makePrimary())
                .build().getPrimitive(StreamingAead.class);
    }

    static byte[] decodeKey(String encoded) {
        String value = encoded.trim();
        if (!value.matches("[A-Za-z0-9+/]{43}=?")) {
            throw new IllegalArgumentException("Enter a Base64 Encryption Key containing 32 bytes.");
        }
        byte[] bytes = Base64.getDecoder().decode(value);
        String canonical = Base64.getEncoder().withoutPadding().encodeToString(bytes);
        if (bytes.length != KEY_BYTES || (!canonical.equals(value) && !(canonical + "=").equals(value))) {
            Arrays.fill(bytes, (byte) 0);
            throw new IllegalArgumentException("Enter a canonical Base64 Encryption Key containing 32 bytes.");
        }
        return bytes;
    }

    String encryptText(String text) throws Exception {
        byte[] utf8 = text.getBytes(StandardCharsets.UTF_8);
        if (utf8.length > MAX_TEXT_BYTES) {
            throw textTooLong();
        }
        if (utf8.length <= 3013) {
            return PREFIX + Base64.getEncoder().encodeToString(seal(utf8, TEXT_CONTEXT));
        }
        ByteArrayOutputStream compressed = new ByteArrayOutputStream();
        try (DeflaterOutputStream output = new DeflaterOutputStream(compressed)) {
            output.write(utf8);
        }
        if (compressed.size() > 3010) {
            throw textTooLong();
        }
        return COMPRESSED_PREFIX + Base64.getEncoder().encodeToString(seal(compressed.toByteArray(), COMPRESSED_TEXT_CONTEXT));
    }

    String decryptText(String wireText) throws Exception {
        if (!isEnvelope(wireText) || wireText.length() > 4096) {
            throw new GeneralSecurityException("Invalid encrypted message format.");
        }
        boolean compressed = wireText.startsWith(COMPRESSED_PREFIX);
        byte[] bytes = Base64.getDecoder().decode(wireText.substring(compressed ? COMPRESSED_PREFIX.length() : PREFIX.length()));
        byte[] plaintext = open(bytes, compressed ? COMPRESSED_TEXT_CONTEXT : TEXT_CONTEXT, MAX_TEXT_BYTES);
        if (compressed) {
            try (InputStream input = new InflaterInputStream(new ByteArrayInputStream(plaintext))) {
                plaintext = readBounded(input, MAX_TEXT_BYTES);
            }
        }
        return StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(plaintext)).toString();
    }

    private static IllegalArgumentException textTooLong() {
        return new IllegalArgumentException("This encrypted message exceeds the server limit. Split it into shorter messages.");
    }

    byte[] seal(byte[] plaintext, byte[] associatedData) throws IOException, GeneralSecurityException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        try (OutputStream output = encryptingStream(buffer, associatedData)) {
            output.write(plaintext);
        }
        return buffer.toByteArray();
    }

    byte[] open(byte[] ciphertext, byte[] associatedData, int maximum) throws IOException, GeneralSecurityException {
        try (InputStream input = decryptingStream(new ByteArrayInputStream(ciphertext), associatedData)) {
            return readBounded(input, maximum);
        }
    }

    private static byte[] readBounded(InputStream input, int maximum) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        byte[] chunk = new byte[1024];
        int count;
        while ((count = input.read(chunk)) != -1) {
            if (bytes.size() + count > maximum) {
                throw new IOException("Encrypted content exceeds the size limit.");
            }
            bytes.write(chunk, 0, count);
        }
        return bytes.toByteArray();
    }

    OutputStream encryptingStream(OutputStream output, byte[] associatedData) throws IOException, GeneralSecurityException {
        return streaming.newEncryptingStream(output, associatedData);
    }

    InputStream decryptingStream(InputStream input, byte[] associatedData) throws IOException, GeneralSecurityException {
        return streaming.newDecryptingStream(input, associatedData);
    }

    public static boolean isEnvelope(String text) {
        return text != null && (text.startsWith(PREFIX) || text.startsWith(COMPRESSED_PREFIX));
    }
}
