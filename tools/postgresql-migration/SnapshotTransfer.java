import java.nio.file.*;
import java.io.*;
import java.math.*;
import java.sql.*;
import java.time.*;
import java.util.*;
import java.util.stream.*;
public class SnapshotTransfer {
    record Table(String name, String schema, String columns, String keys) {
        String target() { return schema + ".\"" + name + "\""; }
        List<String> cols() { return List.of(columns.split(",")); }
        String selected(String quote) { return cols().stream().map(c -> quote+c+quote).collect(Collectors.joining(",")); }
    }
    static final List<Table> TABLES = List.of(
        new Table("users","public","id,name,email,email_verified_at,password,avatar,preferences,otp,otp_expires_at,remember_token,created_at,updated_at","id"),
        new Table("notes","public","id,user_id,title,content,color,is_pinned,pinned_at,password,is_protected,version,created_at,updated_at,deleted_at","id"),
        new Table("labels","public","id,user_id,name","id"),
        new Table("note_labels","public","note_id,label_id,user_id","note_id,label_id,user_id"),
        new Table("note_shares","public","id,note_id,sender_id,receiver_id,permission,created_at,updated_at,deleted_at","id"),
        new Table("note_attachments","public","id,note_id,file_url,attachment_kind,original_name,file_type,file_size,created_at,updated_at,deleted_at","id"),
        new Table("sync_queue","public","id,user_id,action,entity_id,payload,created_at","id"),
        new Table("cache","migration_archive","key,value,expiration","key"),
        new Table("cache_locks","migration_archive","key,owner,expiration","key"),
        new Table("failed_jobs","migration_archive","id,uuid,connection,queue,payload,exception,failed_at","id"),
        new Table("flyway_schema_history","migration_archive","installed_rank,version,description,type,script,checksum,installed_by,installed_on,execution_time,success","installed_rank"),
        new Table("job_batches","migration_archive","id,name,total_jobs,pending_jobs,failed_jobs,failed_job_ids,options,cancelled_at,created_at,finished_at","id"),
        new Table("jobs","migration_archive","id,queue,payload,attempts,reserved_at,available_at,created_at","id"),
        new Table("migrations","migration_archive","id,migration,batch","id"),
        new Table("password_reset_tokens","migration_archive","email,token,created_at","email"),
        new Table("personal_access_tokens","migration_archive","id,tokenable_type,tokenable_id,name,token,abilities,last_used_at,expires_at,created_at,updated_at","id"),
        new Table("sessions","migration_archive","id,user_id,ip_address,user_agent,payload,last_activity","id")
    );
    static String category = "configuration";
    static String table = null;
    static void require(boolean ok, String code) { if (!ok) throw new IllegalArgumentException(code); }
    static void exec(Connection c, String sql) throws SQLException { try (Statement s=c.createStatement()) { s.execute(sql); } }
    static Connection connect(Properties p, String prefix) throws SQLException {
        String url = p.getProperty(prefix+".url", "");
        require(!url.contains("password=") && !url.contains("user=") && !url.contains("@"), "url");
        return DriverManager.getConnection(url,p.getProperty(prefix+".user"),p.getProperty(prefix+".password"));
    }
    public static void main(String[] args) {
        try {
            require(args.length==2 && Set.of("import","validate").contains(args[0]), "usage");
            Properties p=new Properties();
            try (Reader r=Files.newBufferedReader(Path.of(args[1]))) { p.load(r); }
            require("true".equals(p.getProperty("isolatedSnapshot")), "snapshot_acknowledgement");
            require("true".equals(p.getProperty("targetWritersStopped")), "writer_acknowledgement");
            category="connection";
            try (Connection source=connect(p,"source"); Connection target=connect(p,"target")) {
                exec(source,"SET SESSION time_zone='+00:00'");
                source.setReadOnly(true); source.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ); source.setAutoCommit(false);
                exec(target,"SET TIME ZONE 'UTC'"); target.setAutoCommit(false);
                category="schema";
                Set<String> inventory = new HashSet<>();
                try (Statement s = source.createStatement(); ResultSet r = s.executeQuery("SELECT TABLE_NAME FROM information_schema.TABLES WHERE TABLE_SCHEMA=DATABASE() AND TABLE_TYPE='BASE TABLE'")) {
                    while (r.next()) inventory.add(r.getString(1));
                }
                require(inventory.equals(TABLES.stream().map(Table::name).collect(Collectors.toSet())), "table_inventory");
                for (Table t:TABLES) { table=t.name(); checkShape(source,target,t); }
                if (args[0].equals("validate")) for (Table t:TABLES) exec(target,"LOCK TABLE "+t.target()+" IN SHARE MODE");
                if (args[0].equals("import")) {
                    category="nonempty_target";
                    for (Table t:TABLES) { table=t.name(); exec(target,"LOCK TABLE "+t.target()+" IN ACCESS EXCLUSIVE MODE");
                        try(Statement s=target.createStatement(); ResultSet r=s.executeQuery("SELECT count(*) FROM "+t.target())) { r.next(); require(r.getLong(1)==0,"nonempty"); }
                    }
                    category="range_or_insert";
                    for (Table t:TABLES) { table=t.name(); copy(source,target,t); }
                }
                category="row_comparison";
                List<String> results=new ArrayList<>();
                for (Table t:TABLES) {
                    table=t.name();
                    Map<List<Object>,List<Object>> a=rows(source,target,t,true), b=rows(target,target,t,false);
                    require(a.equals(b),"row_mismatch");
                    results.add("{\"table\":\""+t.name()+"\",\"rows\":"+a.size()+",\"columns\":"+t.cols().size()+"}");
                }
                category="sequence";
                for (Table t:TABLES) { table=t.name(); sequence(source,target,t,args[0].equals("import")); }
                target.commit(); source.rollback();
                System.out.println("{\"status\":\"PASS\",\"tables\":["+String.join(",",results)+"],\"allColumnsCompared\":true,\"sequencesVerified\":true,\"sourceSnapshotIsolation\":\"REPEATABLE_READ\",\"timeZone\":\"UTC\"}");
            }
        } catch (Exception e) {
            String state=e instanceof SQLException s ? s.getSQLState() : null;
            System.out.println("{\"status\":\"FAIL\",\"category\":\""+category+"\",\"table\":"+(table==null?"null":"\""+table+"\"")+",\"sqlState\":"+(state==null?"null":"\""+state.replaceAll("[^A-Z0-9]","")+"\"")+"}");
            System.exit(1);
        }
    }
    static void checkShape(Connection source,Connection target,Table t) throws SQLException {
        Set<String> sourceCols=new HashSet<>(), targetCols=new HashSet<>();
        try (PreparedStatement s=source.prepareStatement("SELECT COLUMN_NAME FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME=?")) {
            s.setString(1,t.name()); try(ResultSet r=s.executeQuery()) { while(r.next()) sourceCols.add(r.getString(1)); }
        }
        try (PreparedStatement s=target.prepareStatement("SELECT column_name FROM information_schema.columns WHERE table_schema=? AND table_name=?")) {
            s.setString(1,t.schema()); s.setString(2,t.name()); try(ResultSet r=s.executeQuery()) { while(r.next()) targetCols.add(r.getString(1)); }
        }
        require(sourceCols.equals(new HashSet<>(t.cols())) && targetCols.equals(sourceCols),"column_inventory");
    }
    static Map<String,String> types(Connection target,Table t) throws SQLException {
        Map<String,String> m=new HashMap<>();
        try(PreparedStatement s=target.prepareStatement("SELECT column_name,data_type FROM information_schema.columns WHERE table_schema=? AND table_name=?")) {
            s.setString(1,t.schema()); s.setString(2,t.name()); try(ResultSet r=s.executeQuery()) { while(r.next()) m.put(r.getString(1),r.getString(2)); }
        } return m;
    }
    static Object value(ResultSet r,int i,String type,Table t,String col,Connection target) throws SQLException {
        String raw=r.getString(i); if(raw==null)return null;
        if (type.equals("boolean")) { require(Set.of("0","1","f","t").contains(raw),"boolean_range"); return raw.equals("1")||raw.equals("t"); }
        if(Set.of("bigint","integer","smallint").contains(type)) {
            BigInteger n=new BigInteger(raw);
            BigInteger limit=BigInteger.valueOf(type.equals("smallint")?Short.MAX_VALUE:type.equals("integer")?Integer.MAX_VALUE:Long.MAX_VALUE);
            require(n.compareTo(limit)<=0 && n.compareTo(limit.negate().subtract(BigInteger.ONE))>=0,"numeric_range");
            if(t.name().equals("notes")&&col.equals("version")) require(n.signum()>=0&&n.compareTo(BigInteger.valueOf(Integer.MAX_VALUE))<=0,"java_version_overflow");
            return n;
        }
        if(type.startsWith("timestamp")) return r.getObject(i,LocalDateTime.class);
        if(type.equals("json")||type.equals("jsonb")) {
            try(PreparedStatement s=target.prepareStatement("SELECT CAST(CAST(? AS jsonb) AS text)")) { s.setString(1,raw); try(ResultSet j=s.executeQuery()) { j.next(); return j.getString(1); } }
        }
        return raw;
    }
    static void copy(Connection source,Connection target,Table t) throws SQLException {
        Map<String,String> types=types(target,t);
        String placeholders=t.cols().stream().map(c->Set.of("json","jsonb").contains(types.get(c))?"CAST(? AS "+types.get(c)+")":"?").collect(Collectors.joining(","));
        try(Statement s=source.createStatement(); ResultSet r=s.executeQuery("SELECT "+t.selected("`")+" FROM `"+t.name()+"`");
            PreparedStatement insert=target.prepareStatement("INSERT INTO "+t.target()+" ("+t.selected("\"")+") VALUES ("+placeholders+")")) {
            while(r.next()) {
                for(int i=0;i<t.cols().size();i++) {
                    String col=t.cols().get(i), type=types.get(col); Object v=value(r,i+1,type,t,col,target);
                    if(v instanceof BigInteger n) insert.setBigDecimal(i+1,new BigDecimal(n));
                    else if(Set.of("json","jsonb").contains(type)) insert.setString(i+1,r.getString(i+1));
                    else insert.setObject(i+1,v);
                } insert.executeUpdate();
            }
        }
    }
    static Map<List<Object>,List<Object>> rows(Connection c,Connection target,Table t,boolean mysql) throws SQLException {
        Map<String,String> types=types(target,t); Map<List<Object>,List<Object>> rows=new HashMap<>();
        String q=mysql?"`":"\"";
        try(Statement s=c.createStatement(); ResultSet r=s.executeQuery("SELECT "+t.selected(q)+" FROM "+(mysql?"`"+t.name()+"`":t.target()))) {
            while(r.next()) {
                List<Object> row=new ArrayList<>(),key=new ArrayList<>();
                for(int i=0;i<t.cols().size();i++) row.add(value(r,i+1,types.get(t.cols().get(i)),t,t.cols().get(i),target));
                for(String k:t.keys().split(","))key.add(row.get(t.cols().indexOf(k)));
                require(rows.put(key,row)==null,"duplicate_key");
            }
        } return rows;
    }
    static void sequence(Connection source,Connection target,Table t,boolean importing) throws SQLException {
        BigInteger next;
        try(PreparedStatement s=source.prepareStatement("SELECT AUTO_INCREMENT FROM information_schema.TABLES WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME=?")) {
            s.setString(1,t.name()); try(ResultSet r=s.executeQuery()) { require(r.next(),"source_table"); String n=r.getString(1); if(n==null)return; next=new BigInteger(n); }
        }
        require(next.signum()>0 && next.compareTo(BigInteger.valueOf(Long.MAX_VALUE))<=0,"sequence_range");
        String seq;
        try(PreparedStatement s=target.prepareStatement("SELECT pg_get_serial_sequence(?, 'id')")) { s.setString(1,t.target()); try(ResultSet r=s.executeQuery()) { r.next(); seq=r.getString(1); require(seq!=null,"identity_missing"); } }
        // ALTER SEQUENCE is transactional; setval would survive a failed import rollback.
        require(seq.matches("[a-zA-Z0-9_]+\\.[a-zA-Z0-9_]+"),"sequence_name");
        if(importing) exec(target,"ALTER SEQUENCE "+seq+" RESTART WITH "+next);
        try(Statement s=target.createStatement(); ResultSet r=s.executeQuery("SELECT last_value,is_called FROM "+seq)) {
            r.next(); BigInteger actual=new BigInteger(r.getString(1)).add(r.getBoolean(2)?BigInteger.ONE:BigInteger.ZERO);
            require(actual.equals(next),"sequence_mismatch");
        }
    }
}
