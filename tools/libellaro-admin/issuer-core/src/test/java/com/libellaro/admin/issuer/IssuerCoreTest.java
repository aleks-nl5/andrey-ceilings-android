package com.libellaro.admin.issuer;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;
import java.security.KeyPairGenerator;
import java.security.spec.ECGenParameterSpec;
import java.util.Arrays;
import java.util.Base64;

/** Disposable test keys only. No test trust, passwords or issuer code in client APK. */
public final class IssuerCoreTest {
    private static int passed;
    @FunctionalInterface interface Operation { void run() throws Exception; }
    private static void check(boolean value, String name) {
        if (!value) throw new AssertionError(name);
        passed++;
    }

    private static void rejects(Operation operation, String name) throws Exception {
        try {
            operation.run();
        } catch (GeneralSecurityException | IllegalArgumentException | IllegalStateException | IOException expected) {
            passed++;
            return;
        }
        throw new AssertionError("Unexpected acceptance: " + name);
    }

    private static byte[] flip(byte[] source, int index) {
        byte[] copy = source.clone();
        copy[index] ^= 1;
        return copy;
    }

    public static void main(String[] args) throws Exception {
        char[] password = "Disposable test password 2026".toCharArray();
        char[] wrong = "Incorrect test password 2026".toCharArray();
        char[] unicode = "Fixture-ключ-2026".toCharArray();
        try {
            // Independently generated Python hashlib.pbkdf2_hmac + cryptography AESGCM,
            // P-256 scalar 4, public fixed salt/nonce for this fixture ONLY.
            byte[] fixture = Base64.getUrlDecoder().decode("TEJJU1NVRTEACSfAAAAA5QABAgMEBQYHCAkKCwwNDg8QERITFBUWFxgZGhtbXOHUlmsND-ogIYlzTejfoWKDdzA-K_rDm0bjRRJ3Cj0FiO0bbp0QZ96fLrZIXjUrbukxrGLLn9SeWniBNrXY1gfO7ZYbOuxgcCzRnXXE3cHXFAZ50zoF9zBZ-pALPIkYUlgpr9e8gVFKz0qs4gM3GHthQtjIT09lBcmYcRxxF1wF7vfbCVSHhzk4h7Hb5UJKQhY5f23Vvzjk72SFYoJPPEsZv3Xegx26HH0cpV4bUmMj42P_HrPxRecXgsmKh8tooBMttBOPm1z_1NcYGImsBnQmBZjYEwc4y_-y_FCeonjnZ2KMc2fbM_pkQuGE-JQIhP48Aw");
            try (IssuerKey key = IssuerKey.importEncrypted(fixture, unicode)) {
                check(key.publicSpki().equals("MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE4lNKNTLQj7ugLd5lnuYr0AMf4tt4VZbvUJMCRGsDCFLg8VdaTGM8xxnf7l_ahi12TvyWw_MO4AVcQsI_GE7Yxg"), "Independent Python SPKI");
                check(key.fingerprint().equals("Pqs_ulAmth0AfL9BG5DzyI_4nPCoCIy7_D6qyoZ91mM"), "Independent fingerprint");
                try (IssuerKey roundtrip = IssuerKey.importEncrypted(key.exportEncrypted(unicode), unicode)) {
                    check(key.publicSpki().equals(roundtrip.publicSpki()), "Unicode round trip");
                }
            }

            try (IssuerKey key = IssuerKey.generate()) {
                byte[] encrypted = key.exportEncrypted(password);
                check(encrypted.length <= IssuerEnvelope.MAX_FILE_BYTES, "Bounded file");
                check(!Arrays.equals(encrypted, key.exportEncrypted(password)), "Random salt and nonce");
                try (IssuerKey imported = IssuerKey.importEncrypted(new ByteArrayInputStream(encrypted), password)) {
                    check(key.publicSpki().equals(imported.publicSpki()), "Import preserves identity");
                    check(key.fingerprint().equals(imported.fingerprint()), "Fingerprint stable");
                }
                rejects(() -> { try (IssuerKey ignored = IssuerKey.importEncrypted(encrypted, wrong)) {} }, "Wrong password");
                for (int index : new int[]{0, 8, 12, 16, 32, 44, encrypted.length - 1}) {
                    rejects(() -> { try (IssuerKey ignored = IssuerKey.importEncrypted(flip(encrypted, index), password)) {} }, "Header/body mutation " + index);
                }
                byte[] hugeKdf = encrypted.clone();
                ByteBuffer.wrap(hugeKdf).putInt(8, Integer.MAX_VALUE);
                rejects(() -> { try (IssuerKey ignored = IssuerKey.importEncrypted(hugeKdf, password)) {} }, "Unbounded KDF");
                rejects(() -> { try (IssuerKey ignored = IssuerKey.importEncrypted(Arrays.copyOf(encrypted, encrypted.length - 1), password)) {} }, "Truncated");
                rejects(() -> { try (IssuerKey ignored = IssuerKey.importEncrypted(Arrays.copyOf(encrypted, encrypted.length + 1), password)) {} }, "Trailing bytes");
                rejects(() -> { try (IssuerKey ignored = IssuerKey.importEncrypted(new ByteArrayInputStream(new byte[IssuerEnvelope.MAX_FILE_BYTES + 1]), password)) {} }, "Oversized stream");
                rejects(() -> key.exportEncrypted("short".toCharArray()), "Weak length");
                rejects(() -> key.exportEncrypted(new char[257]), "Oversized password");
                rejects(() -> key.exportEncrypted("test-password-\uD800".toCharArray()), "Invalid Unicode");

                // Build authenticated but invalid key-pair payloads. Encryption alone
                // is not enough to prove the matching public/private pair.
                KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
                generator.initialize(new ECGenParameterSpec("secp256r1"));
                byte[] pub = Base64.getUrlDecoder().decode(key.publicSpki());
                for (String curve : new String[]{"secp256r1", "secp384r1"}) {
                    generator.initialize(new ECGenParameterSpec(curve));
                    java.security.PrivateKey foreign = generator.generateKeyPair().getPrivate();
                    byte[] priv = foreign.getEncoded();
                    byte[] payload = ByteBuffer.allocate(pub.length + priv.length).put(pub).put(priv).array();
                    try {
                        byte[] sealed = IssuerEnvelope.seal(payload, password);
                        rejects(() -> { try (IssuerKey ignored = IssuerKey.importEncrypted(sealed, password)) {} }, "Mismatched or non-P256 key");
                    } finally {
                        Arrays.fill(priv, (byte) 0);
                        Arrays.fill(payload, (byte) 0);
                        try { foreign.destroy(); } catch (Exception ignored) {}
                    }
                }
                key.close();
                rejects(() -> key.exportEncrypted(password), "Closed issuer session");
            }
            System.out.println("D2A issuer core: " + passed + " checks PASS");
        } finally {
            Arrays.fill(password, '\0');
            Arrays.fill(wrong, '\0');
            Arrays.fill(unicode, '\0');
        }
    }
}
