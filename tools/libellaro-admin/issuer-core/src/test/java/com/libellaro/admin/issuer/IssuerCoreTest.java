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

    // Independent D1 public device fixture (scalar 3); no user request.
    private static final String DEVICE_REQUEST = "LBR1.MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEXsvk0aYzCkTI9--VHUvxZebGtyHvramF-0FmG8bn_WyHNGQMSZj_fjdLBs4aZKLs2CqwNjhPuD2aebEnon1QMg";

    private static void testIssuance(IssuerKey key) throws Exception {
        String fingerprint = "K5hbrfG6yCk_a5LowKzBE5vFpey7-Xpicdzw1PbGivY";
        check(IssuerLicense.parseRequest(DEVICE_REQUEST).fingerprint().equals(fingerprint), "D1 request fingerprint");
        IssuerLicense.Issued license = key.issue(DEVICE_REQUEST);
        check(license.request().equals(DEVICE_REQUEST) && license.deviceFingerprint().equals(fingerprint)
                && license.issuerFingerprint().equals(key.fingerprint()), "Registry identity");
        check(license.id().version() == 4 && license.id().variant() == 2, "Random UUID");
        check(license.token().length() <= 512, "Bounded license");
        String[] parts = license.token().split("\\.", -1);
        byte[] data = Base64.getUrlDecoder().decode(parts[1]);
        byte[] signature = Base64.getUrlDecoder().decode(parts[2]);
        byte[] issuerSpki = Base64.getUrlDecoder().decode(key.publicSpki());
        byte[] deviceSpki = Base64.getUrlDecoder().decode(DEVICE_REQUEST.substring(5));
        java.security.MessageDigest sha = java.security.MessageDigest.getInstance("SHA-256");
        byte[] domain = "LIBELLARO-LICENSE-V1\u0000".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        byte[] expected = ByteBuffer.allocate(domain.length + 80).put(domain)
                .put(sha.digest(issuerSpki)).put(sha.digest(deviceSpki))
                .putLong(license.id().getMostSignificantBits()).putLong(license.id().getLeastSignificantBits()).array();
        check(parts.length == 3 && parts[0].equals("LBL1") && Arrays.equals(expected, data), "Independent D1 binary layout");
        java.security.Signature verifier = java.security.Signature.getInstance("SHA256withECDSA");
        verifier.initVerify(java.security.KeyFactory.getInstance("EC").generatePublic(new java.security.spec.X509EncodedKeySpec(issuerSpki)));
        verifier.update(expected);
        check(verifier.verify(signature), "Independent JCA verification");
        check(IssuerLicense.verify(key.publicSpki(), license), "Stored record verifies");
        check(!key.issue(DEVICE_REQUEST).id().equals(license.id()), "Explicit new issuance ID");
        check(!IssuerLicense.verify(key.publicSpki(), new IssuerLicense.Issued(
                java.util.UUID.randomUUID(), license.issuerFingerprint(), fingerprint, DEVICE_REQUEST, license.token())), "Wrong record ID");
        check(!IssuerLicense.verify(key.publicSpki(), new IssuerLicense.Issued(
                license.id(), license.issuerFingerprint(), fingerprint, DEVICE_REQUEST, license.token() + "=")), "Noncanonical signature");
        byte[] changed = flip(data, data.length - 1);
        check(!IssuerLicense.verify(key.publicSpki(), new IssuerLicense.Issued(
                license.id(), license.issuerFingerprint(), fingerprint, DEVICE_REQUEST,
                "LBL1." + Base64.getUrlEncoder().withoutPadding().encodeToString(changed) + "." + parts[2])), "Altered payload");
        check(!IssuerLicense.verify(key.publicSpki(), new IssuerLicense.Issued(
                license.id(), license.issuerFingerprint(), fingerprint, DEVICE_REQUEST,
                "LBL1." + parts[1] + "." + Base64.getUrlEncoder().withoutPadding().encodeToString(flip(signature, signature.length - 1)))), "Altered signature");
        try (IssuerKey other = IssuerKey.generate()) {
            check(!IssuerLicense.verify(other.publicSpki(), license), "Foreign issuer");
            String foreign = "LBR1." + other.publicSpki();
            check(!IssuerLicense.verify(key.publicSpki(), new IssuerLicense.Issued(
                    license.id(), license.issuerFingerprint(), IssuerLicense.parseRequest(foreign).fingerprint(),
                    foreign, license.token())), "Foreign device");
        }
        byte[] badPoint = deviceSpki.clone();
        Arrays.fill(badPoint, 27, badPoint.length, (byte) 0);
        String invalidPoint = "LBR1." + Base64.getUrlEncoder().withoutPadding().encodeToString(badPoint);
        for (String invalid : new String[]{null, "", " " + DEVICE_REQUEST, DEVICE_REQUEST + "=",
                DEVICE_REQUEST.replace("LBR1", "LBL1"), DEVICE_REQUEST.substring(0, 126) + "h",
                "x".repeat(513), invalidPoint}) {
            rejects(() -> key.issue(invalid), "Invalid request");
        }
    }

    public static void main(String[] args) throws Exception {
        char[] password = "Disposable test password 2026".toCharArray();
        char[] wrong = "Incorrect test password 2026".toCharArray();
        char[] unicode = "Fixture-ключ-2026".toCharArray();
        try {
            char[] acceptancePassword="Acceptance-Test-2026".toCharArray();
            try(IssuerKey acceptance=IssuerKey.importEncrypted(Base64.getUrlDecoder().decode("TEJJU1NVRTEACSfAAAAA5VTVnRmVjZADD6IYuBX_URNIfR-P5rNCuZKTThgYP9B3xWh_NCrbp1iMKjOPmgdJTtzmgvwGPC75rRmqa4zeuWa0VolzbGf0q2nAJqhzkUYqTkcrDDQskI8nN4X6lt2jODaS7Q7z04QLZfXxxi1CVWmMc11eNWwwfSa9_iVNdu1uYtIpU62pSRl0hqPgxaiHwWtIXLAnfwoFGdKR9FyBhza5IH_Z000bzpi1KXzhh7ifm7rFwX77InBNsDud0z8UEzzWeF9VGxz0Qx7QdLySo_yJB50S_W1dlHGxA-EWHjM7OZb7vjBZ8JBi4ud4i2du5kppkylyTAdlgladI6mhSeU4Xs_mxZbJT41wbmF8vlJ_NQ"),acceptancePassword)){
                check(acceptance.fingerprint().equals("XNJS-wzokyQ2-vjM0QQJgbie5K1rn-niorfnGqyyfNM"),"D1 disposable acceptance issuer");
                check(acceptance.publicSpki().equals("MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEaxfR8uEsQkf4vOblY6RA8ncDfYEt6zOg9KE5RdiYwpZP40Li_hp_m47n60p8D54WK84zV2sxXs7LtkBoN79R9Q"),"D1 pinned fixture matches");
                testIssuance(acceptance);
            }finally{Arrays.fill(acceptancePassword,'\0');}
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
                testIssuance(key);
                key.close();
                rejects(() -> key.exportEncrypted(password), "Closed issuer session");
                rejects(() -> key.issue(DEVICE_REQUEST), "Closed issuer cannot issue");
            }
            System.out.println("D2A issuer core: " + passed + " checks PASS");
        } finally {
            Arrays.fill(password, '\0');
            Arrays.fill(wrong, '\0');
            Arrays.fill(unicode, '\0');
        }
    }
}
