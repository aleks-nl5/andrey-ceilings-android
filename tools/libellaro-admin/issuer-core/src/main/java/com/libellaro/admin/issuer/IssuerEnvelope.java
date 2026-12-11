package com.libellaro.admin.issuer;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * D2A candidate. Dedicated issuer envelope using the existing business backup
 * design principles, not the business backup format or key material.
 * No disk access, third-party crypto, or caller-selected KDF parameters.
 */
final class IssuerEnvelope {
    private static final byte[] MAGIC = "LBISSUE1".getBytes(StandardCharsets.US_ASCII);
    static final int ITERATIONS = 600_000;
    static final int PUBLIC_BYTES = 91;
    static final int MAX_PRIVATE_BYTES = 1024;
    private static final int MAX_PAYLOAD = PUBLIC_BYTES + MAX_PRIVATE_BYTES;
    static final int HEADER_BYTES = 44;
    private static final int TAG_BYTES = 16;
    static final int MAX_FILE_BYTES = HEADER_BYTES + MAX_PAYLOAD + TAG_BYTES;
    private static final SecureRandom RANDOM = new SecureRandom();

    private IssuerEnvelope() {}

    static byte[] readBounded(InputStream input) throws IOException {
        return readBounded(input, MAX_FILE_BYTES);
    }

    static byte[] readBounded(InputStream input, int limit) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[256];
        while (true) {
            int n = input.read(buffer, 0, Math.min(buffer.length, limit + 1 - out.size()));
            if (n < 0) break;
            if (n == 0) {
                int value = input.read();
                if (value < 0) break;
                out.write(value);
            } else {
                out.write(buffer, 0, n);
            }
            if (out.size() > limit) throw new IOException("Issuer file too large");
        }
        return out.toByteArray();
    }

    private static void validatePassword(char[] password) {
        if (password == null || password.length > 256)
            throw new IllegalArgumentException("Invalid password length");
        int count = 0;
        for (int i = 0; i < password.length; i++) {
            char c = password[i];
            if (Character.isISOControl(c)) throw new IllegalArgumentException("Invalid password character");
            if (Character.isHighSurrogate(c)) {
                if (++i >= password.length || !Character.isLowSurrogate(password[i]))
                    throw new IllegalArgumentException("Invalid Unicode password");
            } else if (Character.isLowSurrogate(c)) {
                throw new IllegalArgumentException("Invalid Unicode password");
            }
            count++;
        }
        if (count < 12 || count > 128) throw new IllegalArgumentException("Password length must be 12–128 characters");
    }

    private static byte[] derive(char[] password, byte[] salt) throws GeneralSecurityException {
        validatePassword(password);
        PBEKeySpec spec = new PBEKeySpec(password, salt, ITERATIONS, 256);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } finally {
            spec.clearPassword();
        }
    }

    private static boolean validSize(int size) {
        return size > PUBLIC_BYTES && size <= MAX_PAYLOAD;
    }

    static byte[] seal(byte[] payload, char[] password) throws GeneralSecurityException {
        if (!validSize(payload.length)) throw new IllegalArgumentException("Invalid issuer payload length");
        return sealPayload(payload,password,MAGIC);
    }

    static byte[] sealPayload(byte[] payload,char[] password,byte[] magic) throws GeneralSecurityException {
        byte[] salt = new byte[16], nonce = new byte[12];
        RANDOM.nextBytes(salt);
        RANDOM.nextBytes(nonce);
        byte[] header = ByteBuffer.allocate(HEADER_BYTES).put(magic)
                .putInt(ITERATIONS).putInt(payload.length).put(salt).put(nonce).array();
        byte[] key = derive(password, salt);
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, nonce));
            cipher.updateAAD(header);
            byte[] encrypted = cipher.doFinal(payload);
            if (encrypted.length != payload.length + TAG_BYTES)
                throw new GeneralSecurityException("Unexpected GCM result");
            return ByteBuffer.allocate(header.length + encrypted.length).put(header).put(encrypted).array();
        } finally {
            Arrays.fill(key, (byte) 0);
        }
    }

    static byte[] open(byte[] envelope, char[] password) throws GeneralSecurityException {
        return openPayload(envelope,password,MAGIC,PUBLIC_BYTES+1,MAX_PAYLOAD);
    }

    static byte[] openPayload(byte[] envelope,char[] password,byte[] expectedMagic,int minimum,int maximum) throws GeneralSecurityException {
        if (envelope.length < HEADER_BYTES + minimum + TAG_BYTES || envelope.length > HEADER_BYTES + maximum + TAG_BYTES)
            throw new IllegalArgumentException("Invalid issuer file length");
        ByteBuffer header = ByteBuffer.wrap(envelope, 0, HEADER_BYTES);
        byte[] magic = new byte[8];
        header.get(magic);
        if (!Arrays.equals(magic, expectedMagic) || header.getInt() != ITERATIONS)
            throw new IllegalArgumentException("Unsupported issuer file format");
        int size = header.getInt();
        if (size < minimum || size > maximum || envelope.length != HEADER_BYTES + size + TAG_BYTES)
            throw new IllegalArgumentException("Invalid issuer payload length");
        byte[] salt = new byte[16], nonce = new byte[12];
        header.get(salt).get(nonce);
        // All lengths and KDF parameters have been checked before expensive work.
        byte[] key = derive(password, salt);
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, nonce));
            cipher.updateAAD(envelope, 0, HEADER_BYTES);
            byte[] plaintext = cipher.doFinal(envelope, HEADER_BYTES, size + TAG_BYTES);
            if (plaintext.length != size) {
                Arrays.fill(plaintext, (byte) 0);
                throw new GeneralSecurityException("Unexpected plaintext length");
            }
            return plaintext;
        } finally {
            Arrays.fill(key, (byte) 0);
        }
    }
}
