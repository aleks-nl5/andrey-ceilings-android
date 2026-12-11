package com.libellaro.admin.cli;

import com.libellaro.admin.issuer.*;
import java.nio.file.*;
import java.util.*;

public final class RegistryTest {
    private static final String REQUEST="LBR1.MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEXsvk0aYzCkTI9--VHUvxZebGtyHvramF-0FmG8bn_WyHNGQMSZj_fjdLBs4aZKLs2CqwNjhPuD2aebEnon1QMg";
    interface Action{void run()throws Exception;}
    static void reject(Action action)throws Exception{
        try{action.run();}catch(Exception expected){return;}throw new AssertionError("Unexpected success");
    }
    static void check(boolean value){if(!value)throw new AssertionError("Registry invariant");}
    public static void main(String[] args)throws Exception{
        Path dir=Files.createTempDirectory("lb-registry-");
        Path file=dir.resolve("local.lbreg"),backup=dir.resolve("backup.lbreg"),restored=dir.resolve("restore.lbreg");
        char[] password="Disposable-2026-password".toCharArray(),wrong="Wrong-password-2026".toCharArray();
        try(IssuerKey key=IssuerKey.generate()){
            byte[] issuer=key.exportEncrypted(password);
            try(PcRegistry store=new PcRegistry(file)){
                store.init(issuer,password);
                reject(()->store.init(issuer,password));
                reject(()->{try(PcRegistry ignored=new PcRegistry(file)){}});
                var first=store.issue(REQUEST,"Test Customer",null,password);
                check(store.issue(REQUEST,"Test Customer",null,password).equals(first));
                reject(()->store.issue(REQUEST,"Other customer",null,password));
                reject(()->store.issue(REQUEST,"Test Customer",null,wrong));
                var second=store.issue(REQUEST,"Test Customer",first.license().id(),password);
                check(!first.license().id().equals(second.license().id()));
                reject(()->store.issue(REQUEST,"Test Customer",first.license().id(),password));
                check(store.load(password).rows().equals(List.of(first,second)));
                store.backup(backup,password);
                reject(()->store.backup(backup,password));
                byte[] data=Files.readAllBytes(backup),changed=data.clone();changed[changed.length-1]^=1;
                reject(()->RegistryBackup.open(changed,password));
                reject(()->RegistryBackup.open(data,wrong));
                reject(()->RegistryBackup.open(Arrays.copyOf(data,data.length+1),password));
                reject(()->RegistryBackup.open(issuer,password));
                reject(()->RegistryBackup.seal(new RegistryBackup.Snapshot(issuer,List.of(first,first)),password));
                try(PcRegistry target=new PcRegistry(restored)){
                    reject(()->target.restore(changed,password));
                    check(!Files.exists(restored));
                    target.restore(data,password);
                    check(target.load(password).rows().equals(List.of(first,second)));
                    reject(()->target.restore(data,password));
                }
            }
            try(PcRegistry reopened=new PcRegistry(file)){check(reopened.load(password).rows().size()==2);}
            System.out.println("D2B PC registry/backup tests PASS");
        }finally{
            Arrays.fill(password,'\0');Arrays.fill(wrong,'\0');
            try(var paths=Files.list(dir)){for(Path p:paths.toList())Files.deleteIfExists(p);}
            Files.deleteIfExists(dir);
        }
    }
}
