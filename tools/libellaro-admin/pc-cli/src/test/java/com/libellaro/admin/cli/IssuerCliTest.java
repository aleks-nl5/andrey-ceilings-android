package com.libellaro.admin.cli;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.FileAlreadyExistsException;
import java.util.Arrays;

public final class IssuerCliTest {
    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("libellaro-cli-test-");
        Path file = dir.resolve("test.lbissuer");
        try {
            byte[] original = {1, 2, 3};
            IssuerCli.publishNew(file, original);
            if (!Arrays.equals(original, Files.readAllBytes(file))) throw new AssertionError("Publication");
            try {
                IssuerCli.publishNew(file, new byte[]{4, 5, 6});
                throw new AssertionError("Existing destination replaced");
            } catch (FileAlreadyExistsException expected) {}
            if (!Arrays.equals(original, Files.readAllBytes(file))) throw new AssertionError("Existing file changed");
            try (var files = Files.list(dir)) {
                if (files.count() != 1) throw new AssertionError("Temporary file leak");
            }
            System.out.println("D2A CLI publication: 3 checks PASS");
        } finally {
            Files.deleteIfExists(file);
            Files.deleteIfExists(dir);
        }
    }
}
