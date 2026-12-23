package pl.dom.amtv;
public class SessionTest {
 public static void main(String[] args) {
    String suffix="; Path=/; Secure; HttpOnly; SameSite=Lax; Expires=Wed, 09 Jun 2027 10:18:14 GMT";
    String source="itre=dummy; Domain=.authorize.music.apple.com"+suffix;
    if (!("itre=dummy; Domain=music.apple.com"+suffix).equals(MusicSession.forPlayer(source))) throw new AssertionError();
    for(String invalid:new String[]{source.replace("Secure; ",""),source.replace("itre=","test="),source.replace("Path=/","Path=/x"),source.replace(".authorize.","bad."),source+"; Max-Age=450",source+"; Partitioned",source.replace("dummy",""),source+"\r\nX: test"})
       if(MusicSession.forPlayer(invalid)!=null) throw new AssertionError();
    System.out.println("Cookie scope, preserved attributes and rejection tests OK");
 }
}
