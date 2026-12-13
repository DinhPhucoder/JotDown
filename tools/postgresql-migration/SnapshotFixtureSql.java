import java.nio.file.*;
import java.io.*;
import java.sql.*;
import java.util.*;
public class SnapshotFixtureSql {
 public static void main(String[] args) throws Exception {
  Properties p=new Properties();try(Reader r=Files.newBufferedReader(Path.of(args[0]))){p.load(r);}
  String side=args[1],url=p.getProperty(side+".url");
  if(!Set.of("source","target").contains(side) || !url.matches("jdbc:(mysql|postgresql)://(127\\.0\\.0\\.1|localhost):[0-9]+/jotdown_ticket09_fixture(?:\\?.*)?"))throw new IllegalArgumentException("fixture database required");
  try(Connection c=DriverManager.getConnection(url,p.getProperty(side+".user"),p.getProperty(side+".password"));Statement s=c.createStatement()){
   String sql=Files.readString(Path.of(args[2]));
   if(side.equals("target"))s.execute(sql);
   else for(String part:sql.split(";"))if(!part.isBlank())s.execute(part);
  }
 }
}
