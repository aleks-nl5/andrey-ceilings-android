package com.libellaro.admin.cli;

import com.libellaro.admin.issuer.*;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.security.GeneralSecurityException;
import java.util.*;

/** Single-owner PC candidate: encrypted bounded snapshot; OS file lock + atomic publication.
 * No database driver, shared network folder or concurrent independent writers.
 */
final class PcRegistry implements AutoCloseable{
    private final Path file;
    private final FileChannel lockChannel;
    private final java.nio.channels.FileLock lock;
    PcRegistry(Path path)throws IOException{
        Path parent=path.toAbsolutePath().normalize().getParent().toRealPath();
        file=parent.resolve(path.getFileName().toString());
        if(Files.isSymbolicLink(file)||Files.isSymbolicLink(lockPath()))throw new IOException("Symlinks not supported");
        lockChannel=FileChannel.open(lockPath(),StandardOpenOption.CREATE,StandardOpenOption.WRITE,LinkOption.NOFOLLOW_LINKS);
        java.nio.channels.FileLock acquired=null;
        try{acquired=lockChannel.tryLock();if(acquired==null)throw new IOException("Registry busy");}
        finally{if(acquired==null)lockChannel.close();}
        lock=acquired;
    }
    private Path lockPath(){return file.resolveSibling(file.getFileName()+".lock");}
    @Override public void close()throws IOException{try{lock.release();}finally{lockChannel.close();}}
    private byte[] raw()throws IOException{
        try(InputStream in=Files.newInputStream(file,LinkOption.NOFOLLOW_LINKS)){return RegistryBackup.read(in);}
    }
    RegistryBackup.Snapshot load(char[] password)throws Exception{return RegistryBackup.open(raw(),password);}
    void init(byte[] issuer,char[] password)throws Exception{
        if(Files.exists(file,LinkOption.NOFOLLOW_LINKS))throw new IOException("Registry already exists");
        IssuerCli.publishNew(file,RegistryBackup.seal(new RegistryBackup.Snapshot(issuer,List.of()),password));
    }
    void restore(byte[] data,char[] password)throws Exception{
        RegistryBackup.open(data,password);IssuerCli.publishNew(file,data);
    }
    void backup(Path target,char[] password)throws Exception{
        byte[] data=raw();RegistryBackup.open(data,password);IssuerCli.publishNew(target,data);
    }
    RegistryBackup.Row issue(String request,String name,UUID previous,char[] password)throws Exception{
        RegistryBackup.Snapshot current=load(password);
        name=RegistryBackup.label(name);
        IssuerLicense.Request parsed=IssuerLicense.parseRequest(request);
        RegistryBackup.Row prior=null;
        UUID customer=null;
        for(RegistryBackup.Row row:current.rows()){
            if(row.customer().equals(name))customer=row.customerId();
            if(row.license().deviceFingerprint().equals(parsed.fingerprint()))prior=row;
        }
        if(prior!=null&&(!prior.customer().equals(name)||!prior.license().request().equals(request)))
            throw new GeneralSecurityException("Device belongs to another customer");
        if(previous==null&&prior!=null)return prior;
        if(previous!=null&&(prior==null||!previous.equals(prior.license().id())))
            throw new GeneralSecurityException("Reload history; previous license changed");
        if(current.rows().size()>=RegistryBackup.MAX_RECORDS)throw new IOException("Registry capacity reached");
        try(IssuerKey key=IssuerKey.importEncrypted(current.encryptedIssuer(),password)){
            long seq=current.rows().isEmpty()?1:Math.addExact(current.rows().get(current.rows().size()-1).sequence(),1);
            RegistryBackup.Row result=new RegistryBackup.Row(customer==null?UUID.randomUUID():customer,name,
                    key.issue(request),System.currentTimeMillis(),seq);
            List<RegistryBackup.Row> rows=new ArrayList<>(current.rows());rows.add(result);
            replace(RegistryBackup.seal(new RegistryBackup.Snapshot(current.encryptedIssuer(),rows),password));
            return result;
        }
    }
    private void replace(byte[] encrypted)throws IOException{
        Path temp=Files.createTempFile(file.getParent(),".registry-",".tmp");
        try{
            try(FileChannel channel=FileChannel.open(temp,StandardOpenOption.WRITE)){
                ByteBuffer buffer=ByteBuffer.wrap(encrypted);
                while(buffer.hasRemaining())channel.write(buffer);
                channel.force(true);
            }
            // No fallback to a non-atomic overwrite. Directory fsync not portable.
            Files.move(temp,file,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
        }finally{Files.deleteIfExists(temp);}
    }
}
