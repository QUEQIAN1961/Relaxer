package io.github.queqian1961.relaxer;

import java.util.*;
import java.util.regex.*;

/** UTF-16 text ranges match Android Layout offsets. All times are absolute milliseconds. */
final class WordTiming {
    static final class Unit {
        final int from,to;
        final long start,end;
        Unit(int from,int to,long start,long end){
            this.from=from;this.to=to;this.start=start;this.end=end;
        }
    }
    final Unit[] units;
    final boolean estimated;
    private WordTiming(List<Unit> words,boolean estimated){
        units=words.toArray(new Unit[0]);this.estimated=estimated;
    }
    static WordTiming exact(List<Unit> words){
        if(words.isEmpty())return null;
        long last=-1;
        for(Unit u:words){
            if(u.start<last || u.end<=u.start || u.to<=u.from)return null;
            last=u.start;
        }
        return new WordTiming(words,false);
    }
    WordTiming letters(String text){
        List<Unit> result=new java.util.ArrayList<>();
        for(Unit u:units){
            int count=u.to-u.from;
            if(count<2 || u.to>text.length() || u.end-u.start<count || !text.substring(u.from,u.to).matches("[\\p{IsLatin}’'-]+")){
                result.add(u);continue;
            }
            for(int i=0;i<count;i++)result.add(new Unit(u.from+i,u.from+i+1,
                u.start+(u.end-u.start)*i/count,u.start+(u.end-u.start)*(i+1)/count));
        }
        return new WordTiming(result,estimated);
    }
    int at(long ms){
        int lo=0,hi=units.length;
        while(lo<hi){
            int mid=(lo+hi)>>>1;
            if(units[mid].start<=ms)lo=mid+1;else hi=mid;
        }
        return Math.max(0,lo-1);
    }
    private static final Pattern HEADER=Pattern.compile("^\\[(\\d{1,9}),(\\d{1,8})\\](.*)$");
    private static final Pattern WORD=Pattern.compile("\\((\\d{1,9}),(\\d{1,8}),-?\\d+\\)|<(\\d{1,9}),(\\d{1,8})(?:,-?\\d+)?>|\\((\\d{1,9}),(\\d{1,8})\\)");
    private static final Pattern ENHANCED=Pattern.compile("<(\\d{1,5}):(\\d{1,2})(?:[.:](\\d{1,3}))?>");
    private static final Pattern CREDIT=Pattern.compile("(?i)^\\s*(?:\\S{1,12}\\s*[:：]|作词|作曲|编曲|制作人|lyrics by|music by)");
    // YRC uses absolute prefixes, KRC relative prefixes, and QRC absolute suffixes.
    static Lyrics.Row nativeRow(String line,long offset){
        Matcher header=HEADER.matcher(line);
        if(!header.matches())return null;
        long start=Long.parseLong(header.group(1))+offset;
        String raw=header.group(3);
        Matcher m=WORD.matcher(raw);
        List<Unit> words=new ArrayList<>();
        StringBuilder text=new StringBuilder();
        int pos=0,from=0;
        long begin=-1,end=-1;
        while(m.find()){
            text.append(raw,pos,m.start());
            if(begin>=0 && text.length()>from)words.add(new Unit(from,text.length(),begin,end));
            int group=m.group(1)!=null?1:m.group(3)!=null?3:5;
            begin=Long.parseLong(m.group(group))+(group==3?start:offset);
            end=begin+Long.parseLong(m.group(group+1));
            if(group==5){
                if(from<text.length())words.add(new Unit(from,text.length(),begin,end));
                begin=-1;
            }
            from=text.length();pos=m.end();
        }
        text.append(raw,pos,raw.length());
        if(begin>=0 && from<text.length())words.add(new Unit(from,text.length(),begin,end));
        return new Lyrics.Row(Math.max(0,start),text.toString(),exact(words));
    }
    static Lyrics.Row lrc(long start,String raw,long offset){
        if(raw.indexOf('<')<0)return new Lyrics.Row(start,raw);
        Matcher m=ENHANCED.matcher(raw);
        List<Unit> words=new ArrayList<>();
        StringBuilder text=new StringBuilder();
        int pos=0;
        long begin=start;
        while(m.find()){
            int from=text.length();
            text.append(raw,pos,m.start());
            String f=m.group(3);
            long end=offset+Long.parseLong(m.group(1))*60000+Long.parseLong(m.group(2))*1000
                    +(f==null?0:Integer.parseInt((f+"00").substring(0,3)));
            if(from<text.length())words.add(new Unit(from,text.length(),begin,end));
            begin=end;pos=m.end();
        }
        if(pos==0)return new Lyrics.Row(start,raw);
        text.append(raw,pos,raw.length());
        // The last marker may be a start without an end. Resolve it against the next line.
        if(pos<raw.length())return new Lyrics.Row(start,text.toString(),null,words,begin);
        return new Lyrics.Row(start,text.toString(),exact(words));
    }
    private static boolean single(int cp){
        Character.UnicodeScript script=Character.UnicodeScript.of(cp);
        return script==Character.UnicodeScript.HAN || script==Character.UnicodeScript.HIRAGANA
                || script==Character.UnicodeScript.KATAKANA || script==Character.UnicodeScript.HANGUL;
    }
    static WordTiming estimate(String value,long start,long next){
        int nl=value.indexOf('\n');
        String text=nl<0?value:value.substring(0,nl);
        long length=next-start;
        if(next<=start || length<450 || length>16000 || text.length()>512 || CREDIT.matcher(text).find())return null;
        List<Unit> parts=new ArrayList<>();
        int weight=0;
        for(int i=0;i<text.length();){
            int from=i,cp=text.codePointAt(i);
            i+=Character.charCount(cp);
            if(!Character.isLetterOrDigit(cp)){
                if(",，、。.!！?？;；…".indexOf(cp)>=0)weight+=5;
                continue;
            }
            boolean cjk=single(cp);
            if(!cjk)while(i<text.length()){
                int c=text.codePointAt(i);
                if(single(c) || !(Character.isLetterOrDigit(c) || c=='\'' || c=='’'
                        || Character.getType(c)==Character.NON_SPACING_MARK))break;
                i+=Character.charCount(c);
            }
            int w=cjk?10:Math.min(29,8+2*(i-from));
            parts.add(new Unit(from,i,weight,weight+w));weight+=w;
        }
        if(parts.size()<2 || length<parts.size()*65L)return null;
        // Do not stretch a short phrase through an instrumental break.
        long span=Math.min(length-Math.min(140,length/12),weight*80L);
        for(int i=0;i<parts.size();i++){
            Unit u=parts.get(i);
            parts.set(i,new Unit(u.from,u.to,start+span*u.start/weight,start+span*u.end/weight));
        }
        return new WordTiming(parts,true);
    }
}
