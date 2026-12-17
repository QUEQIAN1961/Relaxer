package io.github.queqian1961.relaxer;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** LRC and plain-text lyrics following the desktop parser in src/lyrics.cpp. */
public final class Lyrics {
    private static final Pattern STAMP = Pattern.compile("\\[([0-9]+):([0-9]{1,2})(?:[.:]([0-9]{1,3}))?\\]");
    private static final Pattern META = Pattern.compile("(?i)^\\[(?:ar|al|ti|by|re|ve|length):");
    private static final Pattern OFFSET = Pattern.compile("(?i)\\[offset:([+-]?[0-9]+)\\]");
    private static final Pattern MARKER = Pattern.compile(
            "(?i)(?:纯音乐[，,]请欣赏|此歌曲为没有填词的(?:纯音乐|DJ舞曲)[，,]请您欣赏)[。.!！]?");

    public final List<String> lines;
    public final List<Long> times;
    public final boolean timed;
    public final boolean instrumental;
    public final boolean bilingual;

    final List<WordTiming> timings;
    final boolean hasWords;
    static final class Row implements Comparable<Row> {
        final long time;
        final String text;

        WordTiming timing;
        List<WordTiming.Unit> open;
        long tail;
        Row(long time,String text){this(time,text,null);}
        Row(long time,String text,WordTiming timing){this.time=time;this.text=text;this.timing=timing;}
        Row(long time,String text,WordTiming timing,List<WordTiming.Unit> open,long tail){
            this(time,text,timing);this.open=open;this.tail=tail;
        }

        @Override public int compareTo(Row other) { return Long.compare(time, other.time); }
    }

    private Lyrics(List<Row> rows, boolean timed, boolean bilingual) {
        List<String> text = new ArrayList<>(rows.size());
        List<Long> stamps = new ArrayList<>(rows.size());
        boolean marker = false, words = false;
        List<WordTiming> clocks=new ArrayList<>(rows.size());
        boolean nativeTiming=false;
        for(int i=0;i<rows.size();i++){
            Row row=rows.get(i);
            long next=i+1<rows.size()?rows.get(i+1).time:-1;
            if(row.open!=null && next>row.tail && next-row.tail<=8000){
                int from=row.open.isEmpty()?0:row.open.get(row.open.size()-1).to;
                row.open.add(new WordTiming.Unit(from,row.text.length(),row.tail,next));
                row.timing=WordTiming.exact(row.open);
            }
            if(row.timing!=null && !row.timing.estimated)nativeTiming=true;
            clocks.add(row.timing!=null || !timed?row.timing:WordTiming.estimate(row.text,row.time,next));
            text.add(row.text);
            stamps.add(row.time);
            String value = row.text.trim();
            if (!value.isEmpty()) {
                if (MARKER.matcher(value).matches()) marker = true;
                else words = true;
            }
        }
        instrumental = marker && !words;
        timings=Collections.unmodifiableList(clocks);
        hasWords=nativeTiming && !instrumental;
        this.timed = timed && !instrumental;
        this.bilingual = bilingual && !instrumental;
        lines = instrumental ? Collections.singletonList("纯音乐，请欣赏") : Collections.unmodifiableList(text);
        times = instrumental ? Collections.singletonList(-1L) : Collections.unmodifiableList(stamps);
    }

    private static String decode(byte[] bytes) {
        if (bytes == null || bytes.length == 0) return "";
        if (bytes.length >= 2 && ((bytes[0] == (byte) 0xff && bytes[1] == (byte) 0xfe)
                || (bytes[0] == (byte) 0xfe && bytes[1] == (byte) 0xff)))
            return new String(bytes, StandardCharsets.UTF_16);
        try {
            return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
        } catch (CharacterCodingException invalidUtf8) {
            // Chinese Windows lyric files can use GBK instead of the phone's UTF-8 default.
            Charset fallback = Charset.isSupported("GB18030")
                    ? Charset.forName("GB18030") : Charset.defaultCharset();
            return new String(bytes, fallback);
        }
    }

    public static Lyrics parse(byte[] data) {
        String source = decode(data);
        if (source.startsWith("\ufeff")) source = source.substring(1);
        if(source.trim().startsWith("<") && (source.contains("<tt ") || source.contains("<tt>") || source.contains("<tt\n") || source.contains("<tt\r")))
            return Ttml.parse(source);
        if(source.contains("LyricContent=\"")){
            int from=source.indexOf("LyricContent=\"")+14,end=source.indexOf('"',from);
            if(end>from)source=source.substring(from,end).replace("&#10;","\n").replace("&#13;","").replace("&amp;","&");
        }
        Matcher offsetTag = OFFSET.matcher(source);
        long offset = 0;
        if (offsetTag.find()) {
            try {
                offset = Long.parseLong(offsetTag.group(1));
            } catch (NumberFormatException outOfRange) {
                // An unusable offset does not invalidate the remaining lyrics.
            }
        }
        List<Row> plain = new ArrayList<>(), synced = new ArrayList<>();
        for (String raw : source.split("\n")) {
            String line = raw.trim();
            if (line.isEmpty() || META.matcher(line).find() || OFFSET.matcher(line).find()) continue;
            Row nativeLine=WordTiming.nativeRow(line,offset);
            if(nativeLine!=null){synced.add(nativeLine);continue;}
            Matcher stamp = STAMP.matcher(line);
            if (!stamp.find()) {
                if (synced.isEmpty()) plain.add(new Row(-1, line));
                continue;
            }
            String value = STAMP.matcher(line).replaceAll("");
            do {
                try {
                    long minutes = Long.parseLong(stamp.group(1));
                    long seconds = Long.parseLong(stamp.group(2));
                    String fraction = stamp.group(3);
                    int millis = fraction == null ? 0 : Integer.parseInt((fraction + "00").substring(0, 3));
                    long time = Math.addExact(Math.multiplyExact(minutes, 60000L), seconds * 1000 + millis);
                    synced.add(WordTiming.lrc(Math.max(0,Math.addExact(time,offset)),value,offset));
                } catch (NumberFormatException | ArithmeticException invalidStamp) {
                    // Skip this timestamp only. Other timestamps on the same line remain usable.
                }
            } while (stamp.find());
        }
        // The stable sort keeps original / translated lines together at identical timestamps.
        Collections.sort(synced);
        boolean timed = !synced.isEmpty();
        return new Lyrics(timed ? synced : plain, timed, source.contains("relaxer-bilingual"));
    }

    static Lyrics timedRows(List<Row> rows,boolean translated){
        Collections.sort(rows);
        return new Lyrics(rows,!rows.isEmpty(),translated);
    }

    Lyrics translationLines(){
        List<Row> result=new ArrayList<>();
        for(int i=0;i<lines.size();i++){
            String text=lines.get(i);int cut=text.indexOf('\n');
            if(cut>=0)result.add(new Row(times.get(i),text.substring(cut+1)));
        }
        return timedRows(result,false);
    }

    /** Attach a provider translation only to the closest original line, allowing rounding drift. */
    public Lyrics translated(Lyrics translation) {
        if(!timed || translation==null || !translation.timed)return this;
        List<Row> result=new ArrayList<>(lines.size());
        for(int i=0;i<lines.size();i++)result.add(new Row(times.get(i),lines.get(i),timings.get(i)));
        boolean added=false;
        for(int i=0;i<translation.lines.size();i++){
            String value=translation.lines.get(i).trim();
            if(value.isEmpty() || value.equals("//"))continue;
            long time=translation.times.get(i);
            int index=indexAt(time);
            if(index+1<times.size() && (index<0 || times.get(index+1)-time<time-times.get(index)))index++;
            Row original=result.get(index);
            if(Math.abs(original.time-time)>300 || original.text.trim().isEmpty()
                    || original.text.contains("\n") || original.text.trim().equals(value))continue;
            result.set(index,new Row(original.time,original.text+"\n"+value,original.timing));
            added=true;
        }
        return added?new Lyrics(result,true,true):this;
    }

    /** Last line whose timestamp is at or before ms, or -1 before the first timed line. */
    public int indexAt(long ms) {
        if (!timed) return -1;
        int low = 0, high = times.size();
        while (low < high) {
            int mid = (low + high) >>> 1;
            if (times.get(mid) <= ms) low = mid + 1;
            else high = mid;
        }
        return low - 1;
    }
}
