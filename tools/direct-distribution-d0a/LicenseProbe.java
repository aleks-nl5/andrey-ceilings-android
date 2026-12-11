import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.spec.*;
import java.util.*;

// Disposable D0A test protocol, NOT a production license verifier or issuer.
public class LicenseProbe {
    static final byte[] DOMAIN = "LIBELLARO-D0A-LICENSE-V1\0".getBytes(StandardCharsets.US_ASCII);
    static final Base64.Encoder ENC = Base64.getUrlEncoder().withoutPadding();
    static final Base64.Decoder DEC = Base64.getUrlDecoder();
    static byte[] hash(byte[] bytes) throws Exception { return MessageDigest.getInstance("SHA-256").digest(bytes); }
    static String b64(byte[] bytes) { return ENC.encodeToString(bytes); }
    static byte[] decode(String s) {
        byte[] bytes = DEC.decode(s);
        if (!b64(bytes).equals(s)) throw new IllegalArgumentException("noncanonical base64");
        return bytes;
    }
    static KeyPair key() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(new ECGenParameterSpec("secp256r1"));
        return generator.generateKeyPair();
    }
    static byte[] payload(byte[] issuer, byte[] device, byte[] id) throws Exception {
        if (id.length != 16) throw new IllegalArgumentException("id");
        return java.nio.ByteBuffer.allocate(DOMAIN.length + 80).put(DOMAIN)
                .put(hash(issuer)).put(hash(device)).put(id).array();
    }
    static byte[] sign(PrivateKey key, byte[] data) throws Exception {
        Signature s = Signature.getInstance("SHA256withECDSA");
        s.initSign(key); s.update(data); return s.sign();
    }
    static boolean verify(PublicKey key, byte[] data, byte[] signature) throws Exception {
        Signature s = Signature.getInstance("SHA256withECDSA");
        s.initVerify(key); s.update(data); return s.verify(signature);
    }
    static boolean license(String token, byte[] issuer, byte[] device) {
        try {
            if (token.length() > 512) return false;
            String[] parts = token.split("\\.", -1);
            if (parts.length != 3 || !parts[0].equals("D0A1")) return false;
            byte[] data = decode(parts[1]), sig = decode(parts[2]);
            if (data.length != DOMAIN.length + 80 || sig.length < 8 || sig.length > 72) return false;
            if (!MessageDigest.isEqual(data, payload(issuer, device, Arrays.copyOfRange(data, data.length - 16, data.length)))) return false;
            PublicKey pub = KeyFactory.getInstance("EC").generatePublic(new X509EncodedKeySpec(issuer));
            return verify(pub, data, sig);
        } catch (Exception e) { return false; }
    }
    public static void main(String[] args) throws Exception {
        if (args.length == 1 && args[0].equals("emit")) {
            KeyPair issuer = key(), device = key();
            byte[] i = issuer.getPublic().getEncoded(), d = device.getPublic().getEncoded();
            byte[] id = new byte[16], challenge = new byte[32];
            SecureRandom rng = new SecureRandom(); rng.nextBytes(id); rng.nextBytes(challenge);
            byte[] proof = sign(device.getPrivate(), challenge);
            if (!verify(device.getPublic(), challenge, proof) || verify(issuer.getPublic(), challenge, proof)) throw new AssertionError("possession");
            byte[] data = payload(i, d, id);
            String token = "D0A1." + b64(data) + "." + b64(sign(issuer.getPrivate(), data));
            if (!license(token, i, d)) throw new AssertionError("self verify");
            System.out.println(b64(i)); System.out.println(b64(d)); System.out.println(token);
        } else if (args.length == 4 && args[0].equals("verify")) {
            System.out.println(license(args[3], decode(args[1]), decode(args[2])) ? "VALID" : "INVALID");
        } else throw new IllegalArgumentException("test only");
    }
}
