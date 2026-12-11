package com.libellaro.admin.cli;

import com.libellaro.admin.issuer.IssuerKey;
import java.io.Console;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.GeneralSecurityException;
import java.util.Arrays;

/** D2A custody candidate only. Do not use real issuer keys before acceptance. */
public final class IssuerCli {
    private IssuerCli() {}

    public static void main(String[] args) {
        if (args.length == 1 && args[0].equals("help")) {
            usage();
            return;
        }
        if (args.length != 2 || !(args[0].equals("create-test") || args[0].equals("inspect"))) {
            usage();
            System.exit(2);
            return;
        }
        Console console = System.console();
        if (console == null) {
            System.err.println("An interactive console is required. Passwords are never accepted as arguments.");
            System.exit(2);
            return;
        }
        char[] password = null, confirmation = null;
        int exitCode = 0;
        try {
            Path file = Path.of(args[1]).toAbsolutePath().normalize();
            if (args[0].equals("create-test")) {
                if (Files.exists(file, java.nio.file.LinkOption.NOFOLLOW_LINKS))
                    throw new IOException("Destination exists");
                console.printf("DISPOSABLE TEST KEY ONLY. Never use as production issuer.%n");
                password = console.readPassword("New password: ");
                confirmation = console.readPassword("Confirm password: ");
                if (password == null || confirmation == null || !Arrays.equals(password, confirmation))
                    throw new IllegalArgumentException("Password confirmation failed");
                try (IssuerKey key = IssuerKey.generate()) {
                    byte[] encrypted = key.exportEncrypted(password);
                    try (IssuerKey check = IssuerKey.importEncrypted(encrypted, password)) {
                        if (!key.publicSpki().equals(check.publicSpki()))
                            throw new GeneralSecurityException("Export verification failed");
                    }
                    publishNew(file, encrypted);
                    printPublic(key);
                }
            } else {
                password = console.readPassword("File password: ");
                if (password == null) throw new IllegalArgumentException("Cancelled");
                try (InputStream input = Files.newInputStream(file);
                     IssuerKey key = IssuerKey.importEncrypted(input, password)) {
                    printPublic(key);
                }
            }
        } catch (Exception failure) {
            // Do not print exception details, paths, key bytes or passwords.
            System.err.println("Operation failed. Check password, file, format and destination permissions. No existing file is replaced.");
            exitCode = 1;
        } finally {
            if (password != null) Arrays.fill(password, '\0');
            if (confirmation != null) Arrays.fill(confirmation, '\0');
        }
        if (exitCode != 0) System.exit(exitCode);
    }

    private static void usage() {
        System.out.println("Libellaro Admin custody TEST — Java 21");
        System.out.println("java -jar libellaro-admin-cli-test.jar create-test <new-file.lbissuer>");
        System.out.println("java -jar libellaro-admin-cli-test.jar inspect <file.lbissuer>");
        System.out.println("No license issuance or production key provisioning.");
    }

    private static void printPublic(IssuerKey key) throws GeneralSecurityException {
        System.out.println("Public SPKI: " + key.publicSpki());
        System.out.println("Fingerprint: " + key.fingerprint());
    }

    /**
     * Publish a completely written, synced encrypted file without replacing an
     * existing destination. Same-directory hard link is intentionally required;
     * do not fall back to a potentially replacing move. No directory fsync
     * guarantee on every OS; caller still needs a separately verified backup.
     */
    static void publishNew(Path target, byte[] ciphertext) throws IOException {
        Path parent = target.getParent();
        Path temp = Files.createTempFile(parent, ".issuer-", ".tmp");
        try {
            try (FileChannel out = FileChannel.open(temp, StandardOpenOption.WRITE)) {
                ByteBuffer buffer = ByteBuffer.wrap(ciphertext);
                while (buffer.hasRemaining()) out.write(buffer);
                out.force(true);
            }
            Files.createLink(target, temp);
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
