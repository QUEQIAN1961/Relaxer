package io.github.queqian1961.relaxer;

import java.util.*;

/** Merge only explicit download links. Local and platform rows retain independent playback metadata. */
final class ListenSong {
    final Track latest,local,cloud;
    final long count,last;
    private ListenSong(Track t,Track linked){
        local=t.cloudId==0?t:linked;
        cloud=t.cloudId==0?linked:t;
        latest=linked!=null && linked.lastPlayed>t.lastPlayed?linked:t;
        count=(long)t.playCount+(linked==null?0:linked.playCount);
        last=latest.lastPlayed;
    }
    Track track(int scope){return scope==1?local:scope==2?cloud:latest;}
    static List<ListenSong> merge(Collection<Track> history,java.util.function.LongFunction<Track> lookup){
        Set<Long> seen=new HashSet<>();
        List<ListenSong> items=new ArrayList<>();
        for(Track song:history){
            if(!seen.add(song.id))continue;
            Track other=song.sourceId>0?lookup.apply(song.sourceId):null;
            if(other!=null&&(other.sourceId!=song.id || (other.cloudId==0)==(song.cloudId==0) || !seen.add(other.id)))other=null;
            items.add(new ListenSong(song,other));
        }
        items.sort((x,y)->Long.compare(y.last,x.last));
        return items;
    }
}
