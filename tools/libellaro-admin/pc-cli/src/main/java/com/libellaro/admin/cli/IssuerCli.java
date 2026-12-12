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
        if(args.length>0&&java.util.Set.of("registry-init","registry-issue","registry-reissue","registry-history","registry-export","registry-backup","registry-restore").contains(args[0])){
            registry(args);return;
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
        System.out.println("TEST registry: registry-init <registry.lbreg> <key.lbissuer>");
        System.out.println("registry-issue <registry.lbreg>; registry-reissue <registry.lbreg> <previous-uuid>");
        System.out.println("registry-history <registry.lbreg>; registry-export <registry.lbreg> <uuid> <new.lic>");
        System.out.println("registry-backup <registry.lbreg> <new.lbreg>; registry-restore <new.lbreg> <backup.lbreg>");
        System.out.println("No production key provisioning. Local filesystem only.");
    }

    private static void registry(String[] args){
        String command=args[0];
        int expected=switch(command){
            case "registry-issue","registry-history"->2;
            case "registry-export"->4;
            default->3;
        };
        Console console=System.console();
        if(args.length!=expected||console==null){usage();System.exit(2);return;}
        char[] password=console.readPassword("Local issuer password: ");
        int code=0;
        try{
            if(password==null)throw new IllegalArgumentException("Cancelled");
            try(PcRegistry store=new PcRegistry(Path.of(args[1]))){
                switch(command){
                    case "registry-init"->{
                        try(InputStream in=Files.newInputStream(Path.of(args[2]))){
                            store.init(com.libellaro.admin.issuer.RegistryBackup.readIssuer(in),password);
                        }
                    }
                    case "registry-restore"->{
                        try(InputStream in=Files.newInputStream(Path.of(args[2]))){
                            store.restore(com.libellaro.admin.issuer.RegistryBackup.read(in),password);
                        }
                    }
                    case "registry-backup"->store.backup(Path.of(args[2]).toAbsolutePath().normalize(),password);
                    case "registry-issue","registry-reissue"->{
                        String customer=console.readLine("Disposable customer label: ");
                        String request=console.readLine("LBR1 request: ");
                        java.util.UUID previous=command.equals("registry-reissue")?java.util.UUID.fromString(args[2]):null;
                        if(previous!=null&&!"YES".equals(console.readLine("Previous license remains valid. Type YES: ")))
                            throw new IllegalArgumentException("Cancelled");
                        var row=store.issue(request,customer,previous,password);
                        System.out.println("Committed ID: "+row.license().id());
                        System.out.println(row.license().token());
                    }
                    case "registry-history"->{
                        for(var row:store.load(password).rows())
                            System.out.println(row.license().id()+" | "+row.customer()+" | "+row.license().deviceFingerprint()+" | "+java.time.Instant.ofEpochMilli(row.issuedAt()));
                    }
                    case "registry-export"->{
                        java.util.UUID id=java.util.UUID.fromString(args[2]);
                        var row=store.load(password).rows().stream().filter(x->x.license().id().equals(id)).findFirst().orElseThrow();
                        publishNew(Path.of(args[3]).toAbsolutePath().normalize(),row.license().token().getBytes(java.nio.charset.StandardCharsets.US_ASCII));
                    }
                    default->throw new IllegalArgumentException();
                }
            }
            System.out.println("TEST operation complete.");
        }catch(Exception failure){
            System.err.println("Operation failed. Check password, format, destination and registry history. No non-atomic overwrite attempted.");
            code=1;
        }finally{if(password!=null)Arrays.fill(password,'\0');}
        if(code!=0)System.exit(code);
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
