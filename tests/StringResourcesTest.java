import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.*;

/** Keeps the English (default) and Japanese string resources complete, consistent and in step with the code that uses them. */
public class StringResourcesTest {
    static int n;static void check(boolean ok,String message){n++;if(!ok)throw new AssertionError(message);}
    static final Pattern SPEC=Pattern.compile("%(\\d+\\$)?[-#+ 0,(]*\\d*(?:\\.\\d+)?([a-zA-Z%])");
    record Res(Map<String,String> strings,Map<String,Map<String,String>> plurals,Set<String> unformatted){}
    static Res load(String path)throws Exception{
        Document doc=DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new File(path));
        Map<String,String> strings=new TreeMap<>();Map<String,Map<String,String>> plurals=new TreeMap<>();Set<String> unformatted=new HashSet<>();
        NodeList nodes=doc.getDocumentElement().getChildNodes();
        for(int i=0;i<nodes.getLength();i++){
            if(!(nodes.item(i) instanceof Element e))continue;
            if(e.getTagName().equals("string")){strings.put(e.getAttribute("name"),e.getTextContent());if("false".equals(e.getAttribute("formatted")))unformatted.add(e.getAttribute("name"));}
            if(e.getTagName().equals("plurals")){Map<String,String> items=new TreeMap<>();NodeList kids=e.getElementsByTagName("item");for(int k=0;k<kids.getLength();k++){Element item=(Element)kids.item(k);items.put(item.getAttribute("quantity"),item.getTextContent());}plurals.put(e.getAttribute("name"),items);}
        }
        return new Res(strings,plurals,unformatted);
    }
    static List<String> specs(String text){List<String> out=new ArrayList<>();Matcher m=SPEC.matcher(text);while(m.find())out.add((m.group(1)==null?"":m.group(1))+m.group(2));Collections.sort(out);return out;}
    public static void main(String[] args)throws Exception{
        Res en=load("app/src/main/res/values/strings.xml"),ja=load("app/src/main/res/values-ja/strings.xml");
        Set<String> english=new TreeSet<>(en.strings.keySet());english.remove("app_name");
        check(english.equals(ja.strings.keySet()),"English and Japanese define the same strings: "+diff(english,ja.strings.keySet()));
        check(en.plurals.keySet().equals(ja.plurals.keySet()),"English and Japanese define the same plurals");
        for(String key:english){
            if(!en.unformatted.contains(key))check(specs(en.strings.get(key)).equals(specs(ja.strings.get(key))),"Same format arguments in both languages: "+key);
            check(!en.strings.get(key).isBlank()&&!ja.strings.get(key).isBlank(),"Not blank: "+key);
            for(String text:new String[]{en.strings.get(key),ja.strings.get(key)})check(text.indexOf('\uFEFF')<0&&text.indexOf('\r')<0,"No byte-order mark or carriage return in a resource (lint ByteOrderMark; write them in code): "+key);
            check(en.unformatted.equals(ja.unformatted),"Same unformatted strings");
            check(!containsJapanese(en.strings.get(key))||key.equals("habit_history_csv_004")==false&&allowJapanese(key),"English text is not Japanese: "+key);
        }
        for(Map.Entry<String,Map<String,String>> plural:en.plurals.entrySet()){
            Map<String,String> japanese=ja.plurals.get(plural.getKey());
            check(plural.getValue().containsKey("one")&&plural.getValue().containsKey("other"),"English plural has one and other: "+plural.getKey());
            check(japanese.containsKey("other"),"Japanese plural has other: "+plural.getKey());
            for(String text:plural.getValue().values())check(specs(text).equals(specs(japanese.get("other"))),"Same plural arguments: "+plural.getKey());
            for(String text:plural.getValue().values())check(!containsJapanese(text),"English plural is not Japanese: "+plural.getKey());
        }
        // Every resource the code names exists, and domain fallbacks (shown without Android) match the Japanese resource.
        Pattern ref=Pattern.compile("R\\.string\\.([a-z0-9_]+)"),plural=Pattern.compile("R\\.plurals\\.([a-z0-9_]+)"),msg=Pattern.compile("Msg\\.[tf]\\(\"([a-z0-9_]+)\",\\s*\"((?:[^\"\\\\]|\\\\.)*)\"");
        Set<String> usedStrings=new TreeSet<>(),usedPlurals=new TreeSet<>();
        try(var files=Files.list(Paths.get("app/src/main/java/app/routia"))){
            for(Path file:(Iterable<Path>)files.filter(p->p.toString().endsWith(".java"))::iterator){
                String source=Files.readString(file,StandardCharsets.UTF_8);
                Matcher m=ref.matcher(source);while(m.find())usedStrings.add(m.group(1));
                m=plural.matcher(source);while(m.find())usedPlurals.add(m.group(1));
                m=msg.matcher(source);
                while(m.find()){
                    String key=m.group(1);usedStrings.add(key);
                    if(file.getFileName().toString().equals("Msg.java"))continue;
                    check(ja.strings.containsKey(key),"Msg key has a Japanese resource: "+key);
                    String fallback=m.group(2).replace("\\n","\n").replace("\\\"","\"");
                    check(fallback.equals(ja.strings.get(key)),"Msg fallback matches the Japanese resource: "+key+" in "+file.getFileName());
                }
            }
        }
        for(String key:usedStrings)check(en.strings.containsKey(key)||key.equals("app_name"),"String resource exists: "+key);
        for(String key:usedPlurals)check(en.plurals.containsKey(key),"Plural resource exists: "+key);
        System.out.println("PASS "+n+" string resource assertions");
    }
    static String diff(Set<String> a,Set<String> b){Set<String> x=new TreeSet<>(a);x.removeAll(b);Set<String> y=new TreeSet<>(b);y.removeAll(a);return "only English "+x+" only Japanese "+y;}
    static boolean containsJapanese(String text){return text.codePoints().anyMatch(c->Character.UnicodeScript.of(c)==Character.UnicodeScript.HIRAGANA||Character.UnicodeScript.of(c)==Character.UnicodeScript.KATAKANA||Character.UnicodeScript.of(c)==Character.UnicodeScript.HAN);}
    /** Only the stored Japanese unit markers may appear inside English text. */
    static boolean allowJapanese(String key){return false;}
}
