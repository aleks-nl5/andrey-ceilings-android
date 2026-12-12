package com.libellaro.admin.issuer;

import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.interfaces.ECPublicKey;
import java.util.Arrays;
import java.util.Base64;
import java.util.UUID;

/** Admin/PC-only issuance and registry validation for the unchanged D1 wire format. */
public final class IssuerLicense {
    private static final byte[] DOMAIN = "LIBELLARO-LICENSE-V1\u0000".getBytes(StandardCharsets.US_ASCII);
    private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder DECODER = Base64.getUrlDecoder();
    private static final int REQUEST_LENGTH = 127;
    private static final int MAX_TOKEN_LENGTH = 512;

    private IssuerLicense() {}

    /** A validated public device request, not proof of possession or remote attestation. */
    public record Request(String value, String fingerprint) {}

    /** An untrusted data carrier when read from storage; verify before restore/re-export. */
    public record Issued(UUID id, String issuerFingerprint, String deviceFingerprint,
                         String request, String token) {}

    private static byte[] hash(byte[] bytes) throws GeneralSecurityException {
        return MessageDigest.getInstance("SHA-256").digest(bytes);
    }

    private static String encode(byte[] bytes) { return ENCODER.encodeToString(bytes); }

    private static byte[] decode(String value) {
        if (value.isEmpty()) throw new IllegalArgumentException("Empty base64url");
        byte[] bytes = DECODER.decode(value);
        if (!encode(bytes).equals(value)) throw new IllegalArgumentException("Noncanonical base64url");
        return bytes;
    }

    private static ECPublicKey requestKey(String value) throws GeneralSecurityException {
        if (value == null || value.length() != REQUEST_LENGTH || !value.startsWith("LBR1."))
            throw new IllegalArgumentException("Invalid LBR1 request");
        return IssuerKey.parsePublic(decode(value.substring(5)));
    }

    public static Request parseRequest(String value) throws GeneralSecurityException {
        return new Request(value, encode(hash(requestKey(value).getEncoded())));
    }

    private static byte[] payload(ECPublicKey issuer, ECPublicKey device, UUID id)
            throws GeneralSecurityException {
        return ByteBuffer.allocate(DOMAIN.length + 80).put(DOMAIN)
                .put(hash(issuer.getEncoded())).put(hash(device.getEncoded()))
                .putLong(id.getMostSignificantBits()).putLong(id.getLeastSignificantBits()).array();
    }

    /** Package-private: no raw signing API and no caller-chosen UUID. */
    static Issued issue(ECPublicKey issuer, PrivateKey key, String request)
            throws GeneralSecurityException {
        ECPublicKey device = requestKey(request);
        UUID id = UUID.randomUUID();
        byte[] data = payload(issuer, device, id);
        Signature signer = Signature.getInstance("SHA256withECDSA");
        signer.initSign(key);
        signer.update(data);
        byte[] signature = signer.sign();
        Issued result = new Issued(id, encode(hash(issuer.getEncoded())),
                encode(hash(device.getEncoded())), request,
                "LBL1." + encode(data) + "." + encode(signature));
        if (!verify(encode(issuer.getEncoded()), result))
            throw new GeneralSecurityException("Issued license failed verification");
        return result;
    }

    /** Validate strict DER as in D1; JCA alone performs cryptographic verification. */
    private static boolean canonicalSignature(byte[] sig, BigInteger order) {
        if (sig.length < 8 || sig.length > 72 || sig[0] != 0x30
                || (sig[1] & 255) != sig.length - 2) return false;
        int pos = 2;
        for (int i = 0; i < 2; i++) {
            if (pos + 2 > sig.length || sig[pos++] != 2) return false;
            int n = sig[pos++] & 255;
            if (n < 1 || n > 33 || pos + n > sig.length || sig[pos] < 0
                    || (n > 1 && sig[pos] == 0 && sig[pos + 1] >= 0)) return false;
            BigInteger v = new BigInteger(1, Arrays.copyOfRange(sig, pos, pos + n));
            if (v.signum() == 0 || v.compareTo(order) >= 0) return false;
            pos += n;
        }
        return pos == sig.length;
    }

    /** Validate a stored record against separately trusted issuer SPKI, without unlocking the key. */
    public static boolean verify(String trustedIssuerSpki, Issued record) {
        try {
            if (trustedIssuerSpki == null || trustedIssuerSpki.length() != 122
                    || record == null || record.id() == null || record.token() == null
                    || record.token().length() > MAX_TOKEN_LENGTH) return false;
            ECPublicKey issuer = IssuerKey.parsePublic(decode(trustedIssuerSpki));
            ECPublicKey device = requestKey(record.request());
            if (!encode(hash(issuer.getEncoded())).equals(record.issuerFingerprint())
                    || !encode(hash(device.getEncoded())).equals(record.deviceFingerprint())) return false;
            String[] parts = record.token().split("\\.", -1);
            if (parts.length != 3 || !parts[0].equals("LBL1")) return false;
            byte[] data = decode(parts[1]);
            byte[] sig = decode(parts[2]);
            if (!MessageDigest.isEqual(data, payload(issuer, device, record.id()))
                    || !canonicalSignature(sig, issuer.getParams().getOrder())) return false;
            Signature verifier = Signature.getInstance("SHA256withECDSA");
            verifier.initVerify(issuer);
            verifier.update(data);
            return verifier.verify(sig);
        } catch (GeneralSecurityException | IllegalArgumentException failure) {
            return false;
        }
    }
}
