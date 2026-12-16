package io.github.queqian1961.relaxer;

import android.util.JsonReader;
import android.util.JsonToken;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.*;
import java.util.*;

/** Import local track metadata only. The document cannot select a URL or an account. */
final class PlaylistTransfer {
    private static final int MAX_BYTES=1024*1024, MAX_TRACKS=1000;
    final String name;
    final List<Track> tracks;
    final int duplicates;
    private PlaylistTransfer(String name,List<Track> tracks,int duplicates){
        this.name=name;this.tracks=Collections.unmodifiableList(tracks);this.duplicates=duplicates;
    }
    static final class Invalid extends IOException { Invalid(String message){super(message);} }
    private static Invalid format(){return new Invalid("请选择桌面 Relaxer 导出的汽水歌单 JSON 文件");}
    static PlaylistTransfer read(InputStream file)throws IOException{
        if(file==null)throw format();
        ByteArrayOutputStream raw=new ByteArrayOutputStream();
        byte[] buffer=new byte[4096];
        for(int n;(n=file.read(buffer))!=-1;){
            if(raw.size()+n>MAX_BYTES)throw new Invalid("歌单文件超过 1 MB");
            raw.write(buffer,0,n);
        }
        final String contents;
        try{contents=StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(raw.toByteArray())).toString();}
        catch(CharacterCodingException invalid){throw format();}
        try(JsonReader in=new JsonReader(new StringReader(contents))){
            return decode(in);
        }catch(Invalid explicit){throw explicit;}
        catch(IOException|IllegalStateException|IllegalArgumentException malformed){throw format();}
    }
    private static PlaylistTransfer decode(JsonReader in)throws IOException{
        Set<String> keys=new HashSet<>();
        LinkedHashMap<String,Track> unique=new LinkedHashMap<>();
        Set<Long> stable=new HashSet<>();
        String name=null;
        int seen=0;
        in.beginObject();
        while(in.hasNext()){
            String key=in.nextName();
            if(!keys.add(key))throw format();
            switch(key){
                case "format":if(!"relaxer-playlist".equals(text(in,32,false)))throw format();break;
                case "provider":if(!"qishui".equals(text(in,16,false)))throw format();break;
                case "version":
                    if(in.peek()!=JsonToken.NUMBER||!"1".equals(in.nextString()))throw new Invalid("此歌单文件的格式版本不受支持");
                    break;
                case "name":name=Playlist.clean(text(in,40,false));break;
                case "tracks":
                    in.beginArray();
                    while(in.hasNext()){
                        if(++seen>MAX_TRACKS)throw new Invalid("歌单文件超过 1000 首");
                        Track t=track(in);
                        if(unique.containsKey(t.mid))continue;
                        if(!stable.add(t.id))throw new Invalid("文件内歌曲编号冲突，未导入");
                        unique.put(t.mid,t);
                    }
                    in.endArray();
                    break;
                default:throw format();
            }
        }
        in.endObject();
        if(keys.size()!=5||name==null||unique.isEmpty()||in.peek()!=JsonToken.END_DOCUMENT)throw format();
        return new PlaylistTransfer(name,new ArrayList<>(unique.values()),seen-unique.size());
    }
    private static Track track(JsonReader in)throws IOException{
        Set<String> keys=new HashSet<>();
        String id="",title="",artist="",album="";
        in.beginObject();
        while(in.hasNext()){
            String key=in.nextName();
            if(!keys.add(key))throw format();
            switch(key){
                case "id":id=text(in,19,false);break;
                case "title":title=text(in,240,false).trim();break;
                case "artist":artist=text(in,240,true).trim();break;
                case "album":album=text(in,240,true).trim();break;
                default:throw format();
            }
        }
        in.endObject();
        if(keys.size()!=4||title.isEmpty()||!id.matches("[1-9][0-9]{14,18}"))throw format();
        return new Track(MusicPlatform.QISHUI,MusicPlatform.stableId(id),title,artist,album,0,"",id,"",0);
    }
    private static String text(JsonReader in,int max,boolean empty)throws IOException{
        if(in.peek()!=JsonToken.STRING)throw format();
        String s=in.nextString();
        if(s.length()>max||!empty&&s.trim().isEmpty())throw format();
        for(int i=0;i<s.length();i++){
            char c=s.charAt(i);
            if(Character.isHighSurrogate(c)){
                if(i+1==s.length()||!Character.isLowSurrogate(s.charAt(++i)))throw format();
            }else if(Character.isLowSurrogate(c)||Character.isISOControl(c)||
                    c>=0x2028&&c<=0x202e||c>=0x2066&&c<=0x2069)throw format();
        }
        return s;
    }
}
