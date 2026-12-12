package com.libellaro.admin;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import net.zetetic.database.sqlcipher.SQLiteDatabase;
import net.zetetic.database.sqlcipher.SQLiteOpenHelper;
import java.util.Arrays;
import com.libellaro.admin.issuer.IssuerKey;
import com.libellaro.admin.issuer.IssuerLicense;
import com.libellaro.admin.issuer.RegistryBackup;
import java.security.GeneralSecurityException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Local TEST registry. SQLCipher owns encryption, locking and transactions.
 * The private issuer key remains independently encrypted as LBISSUE1.
 * Keep using disposable data until production approval.
 */
final class AdminRegistry extends SQLiteOpenHelper implements AutoCloseable {
    private final byte[] databaseKey;
    private static final int VERSION = 1;
    private static final String RECORDS = "SELECT l.id,i.spki,i.fingerprint,d.fingerprint,d.request,l.token,c.label,l.issued_at,l.seq,c.id,NOT EXISTS (SELECT 1 FROM licenses newer WHERE newer.device=l.device AND newer.seq>l.seq) "
            + "FROM licenses l JOIN devices d ON d.fingerprint=l.device "
            + "JOIN customers c ON c.id=d.customer JOIN issuer i ON i.id=l.issuer ";
    record Entry(IssuerLicense.Issued license, String customer, long issuedAt, long sequence, boolean latest) {}
    enum Problem { NO_KEY, PASSWORD, CUSTOMER_CONFLICT, STALE, CAPACITY, OCCUPIED, INVALID_REQUEST, INVALID_CUSTOMER }
    static final class Rejected extends GeneralSecurityException {
        final Problem problem;
        Rejected(Problem problem){super(problem.name());this.problem=problem;}
    }
    private record Custody(String spki, String fingerprint, byte[] encrypted) {}

    AdminRegistry(Context context) throws Exception {
        this(context.getApplicationContext(), RegistryDatabaseKey.open(context.getApplicationContext()));
    }

    private AdminRegistry(Context context, byte[] key) {
        // Explicit corruption handler: preserve original files; never use
        // SQLCipher's default delete-and-recreate corruption recovery.
        super(context, RegistryDatabaseKey.NAME, key, null, VERSION, 0,
                (db, failure) -> { throw failure; }, null, false);
        databaseKey = key;
    }

    @Override public synchronized void close() {
        try { super.close(); }
        finally { Arrays.fill(databaseKey, (byte)0); }
    }

    @Override public void onConfigure(SQLiteDatabase db) {
        try (Cursor c = db.rawQuery("PRAGMA cipher_version", (String[])null)) {
            if (!c.moveToFirst() || c.getString(0) == null || c.getString(0).isEmpty())
                throw new IllegalStateException("Encrypted registry driver unavailable");
        }
        db.setForeignKeyConstraintsEnabled(true);
        db.execSQL("PRAGMA temp_store=MEMORY");
        // Durable rollback-journal transactions. No custom journal/file protocol.
        db.execSQL("PRAGMA synchronous=FULL");
    }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE issuer(id INTEGER PRIMARY KEY CHECK(id=1), "
                + "spki TEXT NOT NULL CHECK(length(spki)=122), fingerprint TEXT NOT NULL CHECK(length(fingerprint)=43), "
                + "encrypted BLOB NOT NULL CHECK(length(encrypted) BETWEEN 152 AND 1175))");
        db.execSQL("CREATE TABLE customers(id TEXT PRIMARY KEY NOT NULL, "
                + "label TEXT NOT NULL UNIQUE CHECK(length(label) BETWEEN 1 AND 120))");
        db.execSQL("CREATE TABLE devices(fingerprint TEXT PRIMARY KEY NOT NULL CHECK(length(fingerprint)=43), "
                + "request TEXT NOT NULL UNIQUE CHECK(length(request)=127), "
                + "customer TEXT NOT NULL REFERENCES customers(id) ON DELETE RESTRICT)");
        db.execSQL("CREATE TABLE licenses(seq INTEGER PRIMARY KEY AUTOINCREMENT, id TEXT NOT NULL UNIQUE, "
                + "issuer INTEGER NOT NULL REFERENCES issuer(id) ON DELETE RESTRICT CHECK(issuer=1), "
                + "device TEXT NOT NULL REFERENCES devices(fingerprint) ON DELETE RESTRICT, "
                + "token TEXT NOT NULL CHECK(length(token) BETWEEN 1 AND 512), issued_at INTEGER NOT NULL)");
        db.execSQL("CREATE INDEX license_device_history ON licenses(device,seq)");
    }

    @Override public void onUpgrade(SQLiteDatabase db, int from, int to) {
        throw new IllegalStateException("Unsupported registry migration");
    }

    boolean hasIssuer(){
        try(Cursor c=getReadableDatabase().rawQuery("SELECT 1 FROM issuer WHERE id=1",null)){return c.moveToFirst();}
    }

    /** Return existing encrypted envelope only after confirming local key password. */
    byte[] exportIssuer(char[] password)throws GeneralSecurityException{
        Custody local=custody(getReadableDatabase());
        try(IssuerKey ignored=unlock(local,password)){return local.encrypted().clone();}
    }

    static String label(String value) {
        if (value == null || value.length() > 120 || value.trim().isEmpty())
            throw new IllegalArgumentException("Invalid customer label");
        for (int i=0; i<value.length(); i++) {
            char c=value.charAt(i);
            if (Character.isISOControl(c)) throw new IllegalArgumentException("Invalid customer label");
            if (Character.isHighSurrogate(c)) {
                if (++i>=value.length() || !Character.isLowSurrogate(value.charAt(i)))
                    throw new IllegalArgumentException("Invalid customer label");
            } else if (Character.isLowSurrogate(c)) throw new IllegalArgumentException("Invalid customer label");
        }
        return value.trim();
    }

    /** Explicit one-time custody setup. Wrong password or occupied store never replaces data. */
    String provision(byte[] encrypted, char[] password) throws GeneralSecurityException {
        byte[] snapshot = encrypted.clone();
        try (IssuerKey key = IssuerKey.importEncrypted(snapshot, password)) {
            SQLiteDatabase db = getWritableDatabase();
            db.beginTransaction();
            try {
                ContentValues row = new ContentValues();
                row.put("id",1);
                row.put("spki",key.publicSpki());
                row.put("fingerprint",key.fingerprint());
                row.put("encrypted",snapshot);
                db.insertOrThrow("issuer",null,row);
                db.setTransactionSuccessful();
            } finally { db.endTransaction(); }
            return key.fingerprint();
        }
    }

    private static Custody custody(SQLiteDatabase db) throws GeneralSecurityException {
        try (Cursor c=db.rawQuery("SELECT spki,fingerprint,encrypted FROM issuer WHERE id=1",null)) {
            if (!c.moveToFirst()) throw new Rejected(Problem.NO_KEY);
            return new Custody(c.getString(0),c.getString(1),c.getBlob(2));
        }
    }

    private static IssuerKey unlock(Custody local, char[] password) throws GeneralSecurityException {
        IssuerKey key;
        try{key=IssuerKey.importEncrypted(local.encrypted(),password);}
        catch(GeneralSecurityException|IllegalArgumentException failure){throw new Rejected(Problem.PASSWORD);}
        boolean success=false;
        try {
            if (!key.publicSpki().equals(local.spki()) || !key.fingerprint().equals(local.fingerprint()))
                throw new GeneralSecurityException("Local custody mismatch");
            success=true;
            return key;
        } finally { if (!success) key.close(); }
    }

    private static Entry entry(Cursor c, String trustedSpki) throws GeneralSecurityException {
        if (!trustedSpki.equals(c.getString(1))) throw new GeneralSecurityException("Unexpected issuer");
        IssuerLicense.Issued record=new IssuerLicense.Issued(UUID.fromString(c.getString(0)),
                c.getString(2),c.getString(3),c.getString(4),c.getString(5));
        if (!IssuerLicense.verify(trustedSpki,record)) throw new GeneralSecurityException("Invalid history");
        return new Entry(record,c.getString(6),c.getLong(7),c.getLong(8),c.getInt(10)!=0);
    }

    private static Entry latest(SQLiteDatabase db,String device,String spki) throws GeneralSecurityException {
        try (Cursor c=db.rawQuery(RECORDS+"WHERE l.device=? ORDER BY l.seq DESC LIMIT 1",new String[]{device})) {
            return c.moveToFirst()?entry(c,spki):null;
        }
    }

    /**
     * Normal issue is idempotent for a known device; explicit reissue is bound
     * to the exact previous license ID (stale retries are rejected after commit).
     * A token is returned only after endTransaction has completed successfully.
     */
    Entry issue(String request, String customer, UUID reissuePrevious, char[] password)
            throws GeneralSecurityException {
        IssuerLicense.Request parsed;
        try{parsed=IssuerLicense.parseRequest(request);}
        catch(GeneralSecurityException|IllegalArgumentException failure){throw new Rejected(Problem.INVALID_REQUEST);}
        String name;
        try{name=label(customer);}
        catch(IllegalArgumentException failure){throw new Rejected(Problem.INVALID_CUSTOMER);}
        SQLiteDatabase db=getWritableDatabase();
        Custody local=custody(db);
        // KDF outside write transaction. The issuer row is immutable through this API.
        try (IssuerKey key=unlock(local,password)) {
            db.beginTransaction();
            Entry result;
            try {
                Custody current=custody(db);
                if (!local.spki().equals(current.spki()) || !local.fingerprint().equals(current.fingerprint())
                        || !java.security.MessageDigest.isEqual(local.encrypted(),current.encrypted()))
                    throw new GeneralSecurityException("Custody changed");
                String device=parsed.fingerprint();
                Entry prior=latest(db,device,local.spki());
                if (prior!=null && (!prior.customer().equals(name) || !prior.license().request().equals(request)))
                    throw new Rejected(Problem.CUSTOMER_CONFLICT);
                if (reissuePrevious!=null && prior==null)
                    throw new Rejected(Problem.STALE);
                if (prior!=null && (reissuePrevious==null || !prior.license().id().equals(reissuePrevious))) {
                    // A stale reissue confirmation must never sign a second new license.
                    if (reissuePrevious!=null) throw new Rejected(Problem.STALE);
                    result=prior;
                } else {
                    if (prior==null) {
                        String customerId;
                        try (Cursor c=db.rawQuery("SELECT id FROM customers WHERE label=?",new String[]{name})) {
                            customerId=c.moveToFirst()?c.getString(0):null;
                        }
                        if (customerId==null) {
                            customerId=UUID.randomUUID().toString();
                            ContentValues row=new ContentValues();
                            row.put("id",customerId); row.put("label",name);
                            db.insertOrThrow("customers",null,row);
                        }
                        ContentValues row=new ContentValues();
                        row.put("fingerprint",device); row.put("request",request); row.put("customer",customerId);
                        db.insertOrThrow("devices",null,row);
                    }
                    try(Cursor count=db.rawQuery("SELECT count(*) FROM licenses",null)){
                        if(!count.moveToFirst()||count.getLong(0)>=RegistryBackup.MAX_RECORDS)
                            throw new Rejected(Problem.CAPACITY);
                    }
                    IssuerLicense.Issued license=key.issue(request);
                    long now=System.currentTimeMillis();
                    if(now<0)throw new GeneralSecurityException("Invalid local clock");
                    ContentValues row=new ContentValues();
                    row.put("id",license.id().toString()); row.put("issuer",1);
                    row.put("device",device); row.put("token",license.token()); row.put("issued_at",now);
                    long seq=db.insertOrThrow("licenses",null,row);
                    result=new Entry(license,name,now,seq,true);
                }
                db.setTransactionSuccessful();
            } finally { db.endTransaction(); }
            return result;
        }
    }

    /** Bounded history page; every record checked against the unlocked local issuer. */
    List<Entry> history(String customer, long before, char[] password) throws GeneralSecurityException {
        String name=customer==null||customer.isEmpty()?null:label(customer);
        SQLiteDatabase db=getReadableDatabase();
        Custody local=custody(db);
        try (IssuerKey key=unlock(local,password)) {
            List<Entry> result=new ArrayList<>();
            String where=name==null?"WHERE l.seq<? ":"WHERE l.seq<? AND c.label=? ";
            String[] args=name==null?new String[]{Long.toString(before)}:new String[]{Long.toString(before),name};
            try (Cursor c=db.rawQuery(RECORDS+where+"ORDER BY l.seq DESC LIMIT 100",args)) {
                while(c.moveToNext()) result.add(entry(c,key.publicSpki()));
            }
            return java.util.Collections.unmodifiableList(new ArrayList<>(result));
        }
    }
    /** Consistent logical snapshot, never copy an open SQLite DB/WAL file. */
    byte[] backup(char[] password)throws java.io.IOException,GeneralSecurityException{
        SQLiteDatabase db=getReadableDatabase();
        db.beginTransaction();
        RegistryBackup.Snapshot snapshot;
        try{
            Custody local=custody(db);
            try(IssuerKey ignored=unlock(local,password)){} // password before expensive history verification
            List<RegistryBackup.Row> rows=new ArrayList<>();
            try(Cursor c=db.rawQuery(RECORDS+"ORDER BY l.seq LIMIT "+(RegistryBackup.MAX_RECORDS+1),null)){
                while(c.moveToNext()){
                    Entry value=entry(c,local.spki());
                    rows.add(new RegistryBackup.Row(UUID.fromString(c.getString(9)),value.customer(),
                            value.license(),value.issuedAt(),value.sequence()));
                }
            }
            snapshot=new RegistryBackup.Snapshot(local.encrypted(),rows);
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
        return RegistryBackup.seal(snapshot,password);
    }

    /** Empty-only restore. Validate/authenticate before opening write transaction. */
    void restore(byte[] encrypted,char[] password)throws java.io.IOException,GeneralSecurityException{
        if(hasIssuer())throw new Rejected(Problem.OCCUPIED);
        RegistryBackup.Snapshot snapshot=RegistryBackup.open(encrypted,password);
        try(IssuerKey key=IssuerKey.importEncrypted(snapshot.encryptedIssuer(),password)){
            SQLiteDatabase db=getWritableDatabase();
            db.beginTransaction();
            try{
                for(String table:new String[]{"issuer","customers","devices","licenses"}){
                    try(Cursor c=db.rawQuery("SELECT 1 FROM "+table+" LIMIT 1",null)){
                        if(c.moveToFirst())throw new Rejected(Problem.OCCUPIED);
                    }
                }
                ContentValues issuer=new ContentValues();
                issuer.put("id",1);issuer.put("spki",key.publicSpki());issuer.put("fingerprint",key.fingerprint());
                issuer.put("encrypted",snapshot.encryptedIssuer());db.insertOrThrow("issuer",null,issuer);
                java.util.Set<UUID> customers=new java.util.HashSet<>();
                java.util.Set<String> devices=new java.util.HashSet<>();
                for(RegistryBackup.Row row:snapshot.rows()){
                    IssuerLicense.Issued license=row.license();
                    if(customers.add(row.customerId())){
                        ContentValues customer=new ContentValues();customer.put("id",row.customerId().toString());
                        customer.put("label",row.customer());db.insertOrThrow("customers",null,customer);
                    }
                    if(devices.add(license.deviceFingerprint())){
                        ContentValues device=new ContentValues();device.put("fingerprint",license.deviceFingerprint());
                        device.put("request",license.request());device.put("customer",row.customerId().toString());
                        db.insertOrThrow("devices",null,device);
                    }
                    ContentValues record=new ContentValues();record.put("seq",row.sequence());record.put("id",license.id().toString());
                    record.put("issuer",1);record.put("device",license.deviceFingerprint());record.put("token",license.token());
                    record.put("issued_at",row.issuedAt());db.insertOrThrow("licenses",null,record);
                }
                db.setTransactionSuccessful();
            }finally{db.endTransaction();}
        }
    }
}
