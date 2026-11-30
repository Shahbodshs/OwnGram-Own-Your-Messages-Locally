package org.telegram.friendsgram;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

public final class SharedMediaSmokeTest {
    public static void main(String[] args) throws Exception {
        SecureRandom random = new SecureRandom();
        byte[] key = new byte[32];
        random.nextBytes(key);
        SharedContentCipher sender = new SharedContentCipher(key);
        SharedContentCipher receiver = new SharedContentCipher(key);
        random.nextBytes(key);
        SharedContentCipher wrongKey = new SharedContentCipher(key);
        Arrays.fill(key, (byte) 0);

        byte[] payload = new byte[2 * 1024 * 1024 + 123];
        random.nextBytes(payload);
        byte[] thumbnail = "private thumbnail bytes".getBytes(StandardCharsets.UTF_8);
        byte[] waveform = new byte[]{1, 2, 3};
        String name = "private-نام.pdf";
        String caption = "Private caption متن 🌿";

        for (int kind = SharedMediaCipher.PHOTO; kind <= SharedMediaCipher.FILE; kind++) {
            byte[] binding = SharedMediaCipher.newBinding();
            ByteArrayOutputStream encrypted = new ByteArrayOutputStream();
            check(SharedMediaCipher.encrypt(sender, new ByteArrayInputStream(payload), encrypted, binding) == payload.length,
                    "plaintext length");
            byte[] ciphertext = encrypted.toByteArray();
            check(!Arrays.equals(payload, ciphertext), "encrypted file");
            SharedMediaCipher.Metadata metadata = new SharedMediaCipher.Metadata(binding, kind, payload.length,
                    ciphertext.length, 1024, 768, 6, false, true, name, "application/pdf", caption, thumbnail, waveform);
            String message = SharedMediaCipher.encode(sender, metadata);
            check(message.startsWith("FGM1:") && message.length() <= 4000 && !message.contains(name)
                    && !message.contains(caption), "opaque wire metadata");
            SharedMediaCipher.Metadata decoded = SharedMediaCipher.decode(receiver, message);
            check(decoded.kind == kind && decoded.name.equals(name) && decoded.caption.equals(caption)
                    && Arrays.equals(decoded.thumbnail, thumbnail) && Arrays.equals(decoded.waveform, waveform),
                    "metadata round trip");
            check(Arrays.equals(decrypt(receiver, ciphertext, decoded), payload), "large attachment round trip");
            String edit = SharedMediaCipher.encode(sender, metadata.withCaption("edited متن"));
            SharedMediaCipher.Metadata edited = SharedMediaCipher.decode(receiver, edit);
            check(edited.caption.equals("edited متن") && Arrays.equals(decrypt(receiver, ciphertext, edited), payload),
                    "caption edit preserves file binding");
            rejects(() -> SharedMediaCipher.decode(wrongKey, message));
            rejects(() -> decrypt(wrongKey, ciphertext, decoded));
            SharedMediaCipher.Metadata differentBinding = new SharedMediaCipher.Metadata(SharedMediaCipher.newBinding(),
                    kind, metadata.fileSize, metadata.encryptedSize, 1024, 768, 6, false, true, name,
                    "application/pdf", caption, thumbnail, waveform);
            rejects(() -> decrypt(receiver, ciphertext, differentBinding));
            rejects(() -> decrypt(receiver, Arrays.copyOf(ciphertext, ciphertext.length - 1), decoded));
            for (int offset : new int[]{0, 1024, ciphertext.length / 2, ciphertext.length - 1}) {
                byte[] modified = ciphertext.clone();
                modified[offset] ^= 1;
                rejects(() -> decrypt(receiver, modified, decoded));
            }
            byte[] changedMetadata = Base64.getDecoder().decode(message.substring(5));
            changedMetadata[changedMetadata.length - 1] ^= 1;
            rejects(() -> SharedMediaCipher.decode(receiver, "FGM1:" + Base64.getEncoder().encodeToString(changedMetadata)));
            rejects(() -> SharedMediaCipher.encode(sender, metadata.withCaption("x".repeat(4000))));
        }

        byte[] emptyBinding = SharedMediaCipher.newBinding();
        ByteArrayOutputStream empty = new ByteArrayOutputStream();
        SharedMediaCipher.encrypt(sender, new ByteArrayInputStream(new byte[0]), empty, emptyBinding);
        SharedMediaCipher.Metadata emptyMetadata = new SharedMediaCipher.Metadata(emptyBinding, SharedMediaCipher.FILE, 0,
                empty.size(), 0, 0, 0, false, false, "empty.bin", "application/octet-stream", "", new byte[0], new byte[0]);
        check(decrypt(receiver, empty.toByteArray(), emptyMetadata).length == 0, "empty file round trip");
        System.out.println("PASS: photo, video, voice and file envelopes, encrypted captions/thumbnails, multi-segment streaming, binding, and tamper rejection.");
    }

    private static byte[] decrypt(SharedContentCipher cipher, byte[] ciphertext, SharedMediaCipher.Metadata metadata)
            throws Exception {
        ByteArrayOutputStream plaintext = new ByteArrayOutputStream();
        SharedMediaCipher.decrypt(cipher, new ByteArrayInputStream(ciphertext), plaintext, metadata);
        return plaintext.toByteArray();
    }

    private static void check(boolean ok, String message) {
        if (!ok) {
            throw new AssertionError(message);
        }
    }

    private static void rejects(CheckedCall operation) throws Exception {
        try {
            operation.run();
            throw new AssertionError("Accepted an invalid attachment");
        } catch (Exception expected) {
            // Negative test.
        }
    }

    private interface CheckedCall {
        void run() throws Exception;
    }
}
