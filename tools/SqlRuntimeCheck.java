import java.nio.file.*;
import java.sql.*;
import java.util.*;
import java.util.regex.*;
public class SqlRuntimeCheck {
  static String decode(String s) { return s.replace("\\\\","\\").replace("\\\"","\""); }
  static List<String> extract(Path p,String expression) throws Exception {
    var result=new ArrayList<String>(); var m=Pattern.compile(expression).matcher(Files.readString(p));
    while(m.find()) result.add(decode(m.group(1))); return result;
  }
  static void require(boolean condition,String text) { if(!condition) throw new AssertionError(text); }
  public static void main(String[] args) throws Exception {
    Class.forName("org.sqlite.JDBC");
    var base=Path.of(args[0]);
    try(var c=DriverManager.getConnection("jdbc:sqlite::memory:")) {
      var ddl=extract(base.resolve("FlowDatabase_Impl.java"),"SQLite.execSQL\\(connection, \"((?:[^\"\\\\]|\\\\.)*)\"\\)");
      int count=0;
      for(var sql:ddl) if(sql.startsWith("CREATE")) { c.createStatement().execute(sql); count++; }
      require(count>=15,"Room schema was not extracted");
      c.createStatement().execute("INSERT INTO `Group` VALUES('a','FILM','1','FR | Action',1),('a','FILM','2','EN | Movies',0)");
      c.createStatement().execute("INSERT INTO GroupPref VALUES('a','FILM','1','Mes films',NULL,17,1)");
      c.createStatement().execute("INSERT INTO Content VALUES('a','FILM','10','1','Film français','','mp4',100,2024,8.2,0),('a','FILM','20','2','Film hidden','','mp4',200,2025,9.0,0)");
      c.createStatement().execute("INSERT INTO content_search(`key`,title) VALUES('a:FILM:10','Film français'),('a:FILM:20','Film hidden')");
      var queries=extract(base.resolve("FlowDao_Impl.java"),"final String _sql = \"((?:[^\"\\\\]|\\\\.)*)\";");
      var fts=queries.stream().filter(s->s.contains("f.title MATCH")).findFirst().orElseThrow();
      try(var p=c.prepareStatement(fts)) { p.setString(1,"a"); p.setString(2,"\"franç*\""); var r=p.executeQuery(); require(r.next() && r.getString("id").equals("10"),"Visible FTS prefix result missing"); require(!r.next(),"Hidden group leaked into FTS search"); }
      try(var p=c.prepareStatement(fts)) { p.setString(1,"a"); p.setString(2,"\"TV\"*"); require(!p.executeQuery().next(),"Metadata polluted search"); }
      var groups=queries.stream().filter(s->s.contains("COALESCE(p.alias")).findFirst().orElseThrow();
      try(var p=c.prepareStatement(groups)) { p.setString(1,"a"); p.setString(2,"FILM"); var r=p.executeQuery(); require(r.next() && r.getString("name").equals("Mes films") && r.getInt("rank")==17,"Group customization/order query failed"); }
      var paging=queries.stream().filter(s->s.contains("CASE WHEN") && s.contains("FROM Content")).findFirst().orElseThrow();
      try(var p=c.prepareStatement(paging)) { String[] values={"a","FILM","","","","","alpha","alpha","alpha"}; for(int i=0;i<values.length;i++) p.setString(i+1,values[i]); var r=p.executeQuery(); require(r.next() && r.getString("id").equals("10"),"Paging missing visible item"); require(!r.next(),"Paging included hidden group"); }
      c.createStatement().execute("DELETE FROM content_search");
      require(!c.createStatement().executeQuery("SELECT rowid FROM search_fts WHERE title MATCH 'Film*'").next(),"FTS delete trigger failed");
      System.out.println("PASS: generated Room DDL, FTS triggers/search, hidden-group exclusion, customization/order and catalogue query.");
    }
  }
}
