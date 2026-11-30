package org.telegram.friendsgram;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashSet;
import java.util.Set;

public final class SharedKeySmokeTest {
    public static void main(String[] args) throws Exception {
        // Ephemeral test keys stay in memory and are never printed.
        SecureRandom random = new SecureRandom();
        byte[] key = new byte[32];
        byte[] otherKey = new byte[32];
        random.nextBytes(key);
        random.nextBytes(otherKey);
        String encoded = Base64.getEncoder().encodeToString(key);
        check(Arrays.equals(key, SharedContentCipher.decodeKey(encoded)), "Base64 import");
        check(Arrays.equals(key, SharedContentCipher.decodeKey(encoded.substring(0, 43))), "unpadded Base64");
        fails(() -> SharedContentCipher.decodeKey("correct horse battery staple"));
        SharedContentCipher sender = new SharedContentCipher(key);
        SharedContentCipher receiver = new SharedContentCipher(key);
        SharedContentCipher wrongRecipient = new SharedContentCipher(otherKey);
        String message = "سلام تهران — Hello 🌿";
        String ciphertext = sender.encryptText(message);
        check(SharedContentCipher.isEnvelope(ciphertext) && !ciphertext.contains(message), "opaque envelope");
        check(receiver.decryptText(ciphertext).equals(message), "Unicode round trip");
        check(new SharedContentCipher(key).decryptText(ciphertext).equals(message), "cipher recreated");
        fails(() -> wrongRecipient.decryptText(ciphertext));
        fails(() -> receiver.decryptText(message));
        fails(() -> receiver.decryptText(ciphertext.substring(0, ciphertext.length() - 4)));
        byte[] damaged = Base64.getDecoder().decode(ciphertext.substring(4));
        damaged[damaged.length - 1] ^= 1;
        fails(() -> receiver.decryptText("FG1:" + Base64.getEncoder().encodeToString(damaged)));

        String boundary = new String(new char[3013]).replace('\0', 'x');
        check(sender.encryptText(boundary).length() <= 4096, "wire size");
        String extended = boundary.repeat(4);
        String compressed = sender.encryptText(extended);
        check(compressed.startsWith("FGZ1:") && compressed.length() <= 4096
                && receiver.decryptText(compressed).equals(extended), "compressed text");
        fails(() -> wrongRecipient.decryptText(compressed));
        fails(() -> sender.encryptText(boundary.repeat(6)));
        StringBuilder incompressible = new StringBuilder();
        for (int i = 0; i < 8200; i++) {
            incompressible.append((char) (32 + random.nextInt(94)));
        }
        fails(() -> sender.encryptText(incompressible.toString()));
        check(message.getBytes(StandardCharsets.UTF_8).length > message.length(), "UTF-8 sample");

        Set<String> headers = new HashSet<>();
        for (int device = 0; device < 8; device++) {
            SharedContentCipher writer = new SharedContentCipher(key);
            for (int i = 0; i < 128; i++) {
                byte[] wire = Base64.getDecoder().decode(writer.encryptText(message).substring(4));
                int headerLength = wire[0] & 255;
                check(headerLength == 40, "Tink AES-256 streaming header");
                check(headers.add(Base64.getEncoder().encodeToString(Arrays.copyOf(wire, headerLength))),
                        "repeated salt and nonce prefix");
            }
        }
        Arrays.fill(key, (byte) 0);
        Arrays.fill(otherKey, (byte) 0);
        System.out.println("PASS: shared key parsing, Unicode, compression and text limits, wrong keys, tampering, and 1024 distinct Tink headers.");
    }

    private static void fails(CheckedCall operation) throws Exception {
        try {
            operation.run();
            throw new AssertionError("Rejected input was accepted");
        } catch (Exception expected) {
            // Negative test.
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    @FunctionalInterface
    private interface CheckedCall {
        void run() throws Exception;
    }
}
