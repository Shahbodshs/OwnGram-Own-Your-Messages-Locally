import java.nio.file.Files;
import java.nio.file.Path;

import org.telegram.friendsgram.ServerRsaKey;

public final class ServerRsaKeySmokeTest {
    public static void main(String[] args) throws Exception {
        ServerRsaKey pkcs1 = ServerRsaKey.parse(Files.readString(Path.of(args[0])));
        ServerRsaKey spki = ServerRsaKey.parse(Files.readString(Path.of(args[1])));
        ServerRsaKey withBom = ServerRsaKey.parse("\uFEFF" + spki.pem.replace("\n", "\r\n"));
        if (!pkcs1.pem.equals(spki.pem) || pkcs1.fingerprint != spki.fingerprint
                || !withBom.pem.equals(pkcs1.pem) || withBom.fingerprint != pkcs1.fingerprint
                || pkcs1.fingerprint != Long.parseUnsignedLong(args[2])) {
            throw new AssertionError("RSA format or fingerprint mismatch");
        }
        for (String pem : new String[]{"", "-----BEGIN " + "PRIVATE KEY-----\nAA==\n-----END PRIVATE KEY-----",
                pkcs1.pem + "extra", pkcs1.pem.replaceFirst("M", "!")}) {
            try {
                ServerRsaKey.parse(pem);
                throw new AssertionError("Accepted invalid or private PEM");
            } catch (IllegalArgumentException expected) {
                // Only canonical public keys are accepted.
            }
        }
        System.out.println("PASS: both public PEM formats, pinned fingerprint, and private/malformed PEM rejection.");
    }
}
