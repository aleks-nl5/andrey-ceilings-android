package com.libellaro.admin.issuer;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigInteger;
import java.security.AlgorithmParameters;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.SecureRandom;
import java.security.Signature;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECFieldFp;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.ECParameterSpec;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Arrays;
import java.util.Base64;

/**
 * Admin/PC-only issuer session. The issuer is exportable by design, unlike
 * the Android client device key. The only export is password-encrypted.
 * Keep sessions short; caller owns and clears password arrays. Close is
 * best effort and does NOT guarantee provider/VM memory zeroization.
 */
public final class IssuerKey implements AutoCloseable {
    private static final SecureRandom RANDOM = new SecureRandom();
    private final ECPublicKey publicKey;
    private PrivateKey privateKey;

    private IssuerKey(ECPublicKey publicKey, PrivateKey privateKey) {
        this.publicKey = publicKey;
        this.privateKey = privateKey;
    }

    private static ECParameterSpec curve() throws GeneralSecurityException {
        AlgorithmParameters parameters = AlgorithmParameters.getInstance("EC");
        parameters.init(new ECGenParameterSpec("secp256r1"));
        return parameters.getParameterSpec(ECParameterSpec.class);
    }

    private static boolean p256(ECParameterSpec actual, ECParameterSpec expected) {
        return actual != null && actual.getCurve().equals(expected.getCurve())
                && actual.getGenerator().equals(expected.getGenerator())
                && actual.getOrder().equals(expected.getOrder())
                && actual.getCofactor() == expected.getCofactor();
    }

    static ECPublicKey parsePublic(byte[] spki) throws GeneralSecurityException {
        if (spki.length != IssuerEnvelope.PUBLIC_BYTES)
            throw new GeneralSecurityException("Invalid P-256 public key length");
        java.security.PublicKey parsed = KeyFactory.getInstance("EC").generatePublic(new X509EncodedKeySpec(spki));
        ECParameterSpec expected = curve();
        if (!(parsed instanceof ECPublicKey) || !Arrays.equals(parsed.getEncoded(), spki))
            throw new GeneralSecurityException("Noncanonical public key");
        ECPublicKey key = (ECPublicKey) parsed;
        if (!p256(key.getParams(), expected)) throw new GeneralSecurityException("Wrong curve");
        BigInteger p = ((ECFieldFp) expected.getCurve().getField()).getP();
        BigInteger x = key.getW().getAffineX(), y = key.getW().getAffineY();
        if (x == null || y == null || x.signum() < 0 || x.compareTo(p) >= 0
                || y.signum() < 0 || y.compareTo(p) >= 0
                || !y.multiply(y).mod(p).equals(x.pow(3).add(expected.getCurve().getA().multiply(x))
                        .add(expected.getCurve().getB()).mod(p)))
            throw new GeneralSecurityException("Invalid EC public point");
        return key;
    }

    private static IssuerKey checked(byte[] spki, PrivateKey privateKey) throws GeneralSecurityException {
        ECPublicKey publicKey = parsePublic(spki);
        ECParameterSpec expected = curve();
        if (!(privateKey instanceof ECPrivateKey))
            throw new GeneralSecurityException("Wrong private key type");
        ECPrivateKey ec = (ECPrivateKey) privateKey;
        if (!p256(ec.getParams(), expected) || ec.getS().signum() <= 0
                || ec.getS().compareTo(expected.getOrder()) >= 0)
            throw new GeneralSecurityException("Invalid P-256 private key");
        byte[] nonce = new byte[32];
        RANDOM.nextBytes(nonce);
        byte[] domain = "LIBELLARO-ISSUER-POSSESSION-V1\u0000".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        Signature signature = Signature.getInstance("SHA256withECDSA");
        signature.initSign(privateKey);
        signature.update(domain);
        signature.update(nonce);
        byte[] proof = signature.sign();
        signature.initVerify(publicKey);
        signature.update(domain);
        signature.update(nonce);
        if (!signature.verify(proof)) throw new GeneralSecurityException("Issuer key pair mismatch");
        return new IssuerKey(publicKey, privateKey);
    }

    /** Explicit generation only; no automatic replacement or persistence. */
    public static IssuerKey generate() throws GeneralSecurityException {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(new ECGenParameterSpec("secp256r1"), RANDOM);
        KeyPair pair = generator.generateKeyPair();
        boolean success = false;
        try {
            IssuerKey result = checked(pair.getPublic().getEncoded(), pair.getPrivate());
            success = true;
            return result;
        } finally {
            if (!success) destroy(pair.getPrivate());
        }
    }

    public static IssuerKey importEncrypted(byte[] envelope, char[] password) throws GeneralSecurityException {
        byte[] payload = IssuerEnvelope.open(envelope, password);
        byte[] privateBytes = null;
        PrivateKey decoded = null;
        boolean success = false;
        try {
            byte[] spki = Arrays.copyOfRange(payload, 0, IssuerEnvelope.PUBLIC_BYTES);
            privateBytes = Arrays.copyOfRange(payload, IssuerEnvelope.PUBLIC_BYTES, payload.length);
            decoded = KeyFactory.getInstance("EC").generatePrivate(new PKCS8EncodedKeySpec(privateBytes));
            IssuerKey result = checked(spki, decoded);
            success = true;
            return result;
        } finally {
            Arrays.fill(payload, (byte) 0);
            if (privateBytes != null) Arrays.fill(privateBytes, (byte) 0);
            if (!success && decoded != null) destroy(decoded);
        }
    }

    public static IssuerKey importEncrypted(InputStream stream, char[] password)
            throws IOException, GeneralSecurityException {
        // Caller closes the stream. Never trust a provider-reported file size.
        return importEncrypted(IssuerEnvelope.readBounded(stream), password);
    }

    public synchronized byte[] exportEncrypted(char[] password) throws GeneralSecurityException {
        PrivateKey key = requireOpen();
        byte[] privateBytes = key.getEncoded();
        byte[] payload = null;
        try {
            if (privateBytes == null || privateBytes.length == 0 || privateBytes.length > IssuerEnvelope.MAX_PRIVATE_BYTES)
                throw new GeneralSecurityException("Issuer private key encoding unavailable");
            payload = new byte[IssuerEnvelope.PUBLIC_BYTES + privateBytes.length];
            System.arraycopy(publicKey.getEncoded(), 0, payload, 0, IssuerEnvelope.PUBLIC_BYTES);
            System.arraycopy(privateBytes, 0, payload, IssuerEnvelope.PUBLIC_BYTES, privateBytes.length);
            return IssuerEnvelope.seal(payload, password);
        } finally {
            if (privateBytes != null) Arrays.fill(privateBytes, (byte) 0);
            if (payload != null) Arrays.fill(payload, (byte) 0);
        }
    }

    /** Sign only a validated LBR1 device request; caller must commit history before export. */
    public synchronized IssuerLicense.Issued issue(String request) throws GeneralSecurityException {
        return IssuerLicense.issue(publicKey, requireOpen(), request);
    }

    public String publicSpki() {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(publicKey.getEncoded());
    }

    public String fingerprint() throws GeneralSecurityException {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(
                MessageDigest.getInstance("SHA-256").digest(publicKey.getEncoded()));
    }

    private PrivateKey requireOpen() {
        if (privateKey == null) throw new IllegalStateException("Issuer is locked");
        return privateKey;
    }

    private static void destroy(PrivateKey key) {
        try {
            key.destroy();
        } catch (Exception ignored) {
            // Provider may not implement destruction. No claim of guaranteed erasure.
        }
    }

    @Override public synchronized void close() {
        PrivateKey key = privateKey;
        privateKey = null;
        if (key != null) destroy(key);
    }
}
