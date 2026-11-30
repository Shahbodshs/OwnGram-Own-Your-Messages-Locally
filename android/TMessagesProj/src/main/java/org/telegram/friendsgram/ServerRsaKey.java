package org.telegram.friendsgram;

import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ServerRsaKey {
    public static final String PEM = "rsa_public_pem";
    private static final Pattern PUBLIC_PEM = Pattern.compile(
            "\\A-----BEGIN (RSA PUBLIC KEY|PUBLIC KEY)-----\\s+([A-Za-z0-9+/=\\s]+)-----END \\1-----\\z");
    private static final byte[] RSA_ALGORITHM = {
            0x30, 0x0d, 0x06, 0x09, 0x2a, (byte) 0x86, 0x48, (byte) 0x86,
            (byte) 0xf7, 0x0d, 0x01, 0x01, 0x01, 0x05, 0x00
    };

    public final String pem;
    public final long fingerprint;

    private ServerRsaKey(String pem, long fingerprint) {
        this.pem = pem;
        this.fingerprint = fingerprint;
    }

    public static ServerRsaKey parse(String value) {
        if (value.length() > 8192) {
            throw new IllegalArgumentException("Public key PEM is too large.");
        }
        try {
            String pem = value.trim();
            if (pem.startsWith("\uFEFF")) pem = pem.substring(1).trim();
            Matcher match = PUBLIC_PEM.matcher(pem);
            if (!match.matches()) {
                throw new IllegalArgumentException();
            }
            byte[] der = Base64.getDecoder().decode(match.group(2).replaceAll("\\s", ""));
            if ("RSA PUBLIC KEY".equals(match.group(1))) {
                der = tlv(0x30, concat(RSA_ALGORITHM, tlv(3, concat(new byte[1], der))));
            }
            RSAPublicKey key = (RSAPublicKey) KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(der));
            BigInteger exponent = key.getPublicExponent();
            if (key.getModulus().bitLength() != 2048 || !key.getModulus().testBit(0)
                    || !BigInteger.valueOf(65537).equals(exponent)) {
                throw new IllegalArgumentException();
            }
            byte[] signedModulus = key.getModulus().toByteArray();
            byte[] modulus = java.util.Arrays.copyOfRange(signedModulus, 1, signedModulus.length);
            byte[] pkcs1 = tlv(0x30, concat(tlv(2, signedModulus), tlv(2, exponent.toByteArray())));
            if (!java.util.Arrays.equals(der, tlv(0x30, concat(RSA_ALGORITHM, tlv(3, concat(new byte[1], pkcs1)))))) {
                throw new IllegalArgumentException();
            }
            byte[] tl = ByteBuffer.allocate(264).put(new byte[]{(byte) 254, 0, 1, 0})
                    .put(modulus).put(new byte[]{3, 1, 0, 1}).array();
            byte[] hash = MessageDigest.getInstance("SHA-1").digest(tl);
            long fingerprint = ByteBuffer.wrap(hash, 12, 8).order(ByteOrder.LITTLE_ENDIAN).getLong();
            return new ServerRsaKey("-----BEGIN RSA PUBLIC KEY-----\n"
                    + Base64.getMimeEncoder(64, new byte[]{10}).encodeToString(pkcs1)
                    + "\n-----END RSA PUBLIC KEY-----\n", fingerprint);
        } catch (Exception invalid) {
            throw new IllegalArgumentException("Use a valid 2048-bit RSA public-key PEM with exponent 65537.");
        }
    }

    private static byte[] tlv(int tag, byte[] value) {
        int n = value.length;
        byte[] prefix = n < 128 ? new byte[]{(byte) tag, (byte) n}
                : n < 256 ? new byte[]{(byte) tag, (byte) 0x81, (byte) n}
                : new byte[]{(byte) tag, (byte) 0x82, (byte) (n >> 8), (byte) n};
        return concat(prefix, value);
    }

    private static byte[] concat(byte[] left, byte[] right) {
        byte[] result = java.util.Arrays.copyOf(left, left.length + right.length);
        System.arraycopy(right, 0, result, left.length, right.length);
        return result;
    }
}
