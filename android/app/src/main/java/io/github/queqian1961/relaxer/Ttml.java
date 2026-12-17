package io.github.queqian1961.relaxer;

import java.io.StringReader;
import java.util.*;
import javax.xml.parsers.SAXParserFactory;
import org.xml.sax.*;
import org.xml.sax.helpers.DefaultHandler;

/** Reads the vocal spans of TTML without flattening back vocals and romanization into the main line. */
final class Ttml extends DefaultHandler {
    private final List<Lyrics.Row> rows=new ArrayList<>();
    private final List<WordTiming.Unit> units=new ArrayList<>();
    private final StringBuilder line=new StringBuilder(),translation=new StringBuilder();
    private long start,wordStart,wordEnd;
    private int depth,skip,translate,word,from;
    private boolean paragraph,bilingual;
    static Lyrics parse(String xml){
        if(xml.contains("<!DOCTYPE") || xml.contains("<!ENTITY"))return Lyrics.parse(null);
        Ttml t=new Ttml();
        try{
            SAXParserFactory f=SAXParserFactory.newInstance();
            f.setNamespaceAware(true);
            f.newSAXParser().parse(new InputSource(new StringReader(xml)),t);
            return Lyrics.timedRows(t.rows,t.bilingual);
        }catch(Exception malformed){return Lyrics.parse(null);}
    }
    private static long time(String value){
        if(value==null)return -1;
        try{
            double seconds=0;
            if(value.endsWith("ms"))return Long.parseLong(value.substring(0,value.length()-2));
            if(value.endsWith("s"))value=value.substring(0,value.length()-1);
            for(String part:value.split(":"))seconds=seconds*60+Double.parseDouble(part);
            return seconds>=0 && seconds<86400?Math.round(seconds*1000):-1;
        }catch(NumberFormatException bad){return -1;}
    }
    @Override public void startElement(String uri,String tag,String q,Attributes a)throws SAXException{
        if(++depth>64)throw new SAXException("TTML nesting");
        if(skip>0 || translate>0)return;
        if("p".equals(tag)){
            paragraph=true;line.setLength(0);translation.setLength(0);units.clear();
            start=time(a.getValue("begin"));word=0;
        }else if(paragraph && "span".equals(tag)){
            String role=a.getValue("ttm:role");
            if(role==null)role=a.getValue("http://www.w3.org/ns/ttml#metadata","role");
            if("x-translation".equals(role)){translate=depth;return;}
            if("x-bg".equals(role)||"x-roman".equals(role)){skip=depth;return;}
            long begin=time(a.getValue("begin")),end=time(a.getValue("end"));
            if(begin>=0 && end<0 && a.getValue("dur")!=null)end=begin+time(a.getValue("dur"));
            if(begin>=0 && end>begin){
                if(start<0)start=begin;
                word=depth;wordStart=begin;wordEnd=end;from=line.length();
            }
        }
    }
    @Override public void characters(char[] chars,int pos,int count){
        if(!paragraph || skip>0)return;
        (translate>0?translation:line).append(chars,pos,count);
    }
    @Override public void endElement(String uri,String tag,String q){
        if(depth==skip)skip=0;
        else if(depth==translate)translate=0;
        else if(depth==word){
            if(line.length()>from)units.add(new WordTiming.Unit(from,line.length(),wordStart,wordEnd));
            word=0;
        }else if("p".equals(tag) && paragraph){
            paragraph=false;
            if(start>=0 && !line.toString().trim().isEmpty()){
                String tr=translation.toString().trim();
                if(!tr.isEmpty()){line.append('\n').append(tr);bilingual=true;}
                rows.add(new Lyrics.Row(start,line.toString(),WordTiming.exact(units)));
            }
        }
        depth--;
    }
}
