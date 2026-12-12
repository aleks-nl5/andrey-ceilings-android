package com.libellaro.admin.issuer;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.*;

/** Portable authenticated logical snapshot. One issuer, no concurrent multiwriter/merge. */
public final class RegistryBackup {
    private static final byte[] MAGIC="LBREGIS1".getBytes(StandardCharsets.US_ASCII);
    public static final int MAX_RECORDS=10_000;
    private static final int MAX_PAYLOAD=12*1024*1024;
    public static final int MAX_FILE_BYTES=MAX_PAYLOAD+60;
    private RegistryBackup(){}
    public record Row(UUID customerId,String customer,IssuerLicense.Issued license,long issuedAt,long sequence){}
    public record Snapshot(byte[] encryptedIssuer,List<Row> rows){
        public Snapshot{encryptedIssuer=encryptedIssuer.clone();rows=Collections.unmodifiableList(new ArrayList<>(rows));}
        @Override public byte[] encryptedIssuer(){return encryptedIssuer.clone();}
    }

    public static String label(String value){
        if(value==null||value.length()>120||value.trim().isEmpty())throw new IllegalArgumentException("Invalid label");
        for(int i=0;i<value.length();i++){
            char c=value.charAt(i);
            if(Character.isISOControl(c))throw new IllegalArgumentException("Invalid label");
            if(Character.isHighSurrogate(c)){
                if(++i>=value.length()||!Character.isLowSurrogate(value.charAt(i)))throw new IllegalArgumentException("Invalid Unicode");
            }else if(Character.isLowSurrogate(c))throw new IllegalArgumentException("Invalid Unicode");
        }
        return value.trim();
    }
    public static byte[] read(InputStream input)throws IOException{
        return IssuerEnvelope.readBounded(input,MAX_FILE_BYTES);
    }
    public static byte[] readIssuer(InputStream input)throws IOException{
        return IssuerEnvelope.readBounded(input);
    }
    /** Validates every record with the issuer recovered from the password-protected key. */
    public static void validate(Snapshot s,char[] password)throws GeneralSecurityException{
        if(s.rows().size()>MAX_RECORDS)throw new GeneralSecurityException("Registry too large");
        try(IssuerKey key=IssuerKey.importEncrypted(s.encryptedIssuer(),password)){
            Map<UUID,String> customers=new HashMap<>();
            Map<String,UUID> labels=new HashMap<>();
            Map<String,Row> devices=new HashMap<>();
            Set<UUID> ids=new HashSet<>();
            long sequence=0;
            for(Row row:s.rows()){
                if(row.customerId()==null||!label(row.customer()).equals(row.customer())
                        ||row.sequence()<=sequence||row.sequence()==Long.MAX_VALUE
                        ||row.issuedAt()<0||!ids.add(row.license().id())
                        ||!IssuerLicense.verify(key.publicSpki(),row.license()))
                    throw new GeneralSecurityException("Invalid registry row");
                String old=customers.putIfAbsent(row.customerId(),row.customer());
                UUID oldId=labels.putIfAbsent(row.customer(),row.customerId());
                Row prior=devices.putIfAbsent(row.license().deviceFingerprint(),row);
                if((old!=null&&!old.equals(row.customer()))||(oldId!=null&&!oldId.equals(row.customerId()))
                        ||(prior!=null&&(!prior.customerId().equals(row.customerId())
                        ||!prior.license().request().equals(row.license().request()))))
                    throw new GeneralSecurityException("Conflicting registry identity");
                sequence=row.sequence();
            }
        }
    }
    /** Same password as local issuer; outer envelope authenticates all history and metadata. */
    public static byte[] seal(Snapshot s,char[] password)throws IOException,GeneralSecurityException{
        validate(s,password);
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        try(DataOutputStream out=new DataOutputStream(bytes)){
            byte[] issuer=s.encryptedIssuer();
            out.writeInt(issuer.length);out.write(issuer);out.writeInt(s.rows().size());
            for(Row row:s.rows()){
                writeUuid(out,row.customerId());out.writeUTF(row.customer());out.writeLong(row.sequence());out.writeLong(row.issuedAt());
                IssuerLicense.Issued l=row.license();
                writeUuid(out,l.id());out.writeUTF(l.issuerFingerprint());out.writeUTF(l.deviceFingerprint());
                out.writeUTF(l.request());out.writeUTF(l.token());
            }
        }
        byte[] payload=bytes.toByteArray();
        try{
            if(payload.length>MAX_PAYLOAD)throw new IOException("Registry too large");
            return IssuerEnvelope.sealPayload(payload,password,MAGIC);
        }finally{Arrays.fill(payload,(byte)0);}
    }
    public static Snapshot open(byte[] encrypted,char[] password)throws IOException,GeneralSecurityException{
        byte[] payload=IssuerEnvelope.openPayload(encrypted,password,MAGIC,160,MAX_PAYLOAD);
        try(DataInputStream in=new DataInputStream(new ByteArrayInputStream(payload))){
            int size=in.readInt();
            if(size<152||size>1175)throw new IOException("Invalid key size");
            byte[] issuer=new byte[size];in.readFully(issuer);
            int count=in.readInt();
            if(count<0||count>MAX_RECORDS)throw new IOException("Invalid record count");
            List<Row> rows=new ArrayList<>(count);
            for(int i=0;i<count;i++){
                UUID customerId=readUuid(in);String customer=in.readUTF();long seq=in.readLong(),at=in.readLong();
                IssuerLicense.Issued license=new IssuerLicense.Issued(readUuid(in),in.readUTF(),in.readUTF(),in.readUTF(),in.readUTF());
                rows.add(new Row(customerId,customer,license,at,seq));
            }
            if(in.read()!=-1)throw new IOException("Trailing registry bytes");
            Snapshot result=new Snapshot(issuer,rows);
            validate(result,password);
            return result;
        }finally{Arrays.fill(payload,(byte)0);}
    }
    private static void writeUuid(DataOutputStream out,UUID id)throws IOException{
        out.writeLong(id.getMostSignificantBits());out.writeLong(id.getLeastSignificantBits());
    }
    private static UUID readUuid(DataInputStream in)throws IOException{return new UUID(in.readLong(),in.readLong());}
}
