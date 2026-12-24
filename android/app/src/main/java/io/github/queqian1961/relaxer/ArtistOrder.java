package io.github.queqian1961.relaxer;

import java.text.Collator;
import java.util.*;

/** Never mutate the provider's preview or use local play counts as public popularity. */
final class ArtistOrder {
    static final int HOT=0,YEAR=1,COUNT=2,NAME=3;
    private final Map<String,CatalogItem> byTitle=new HashMap<>();
    private final Map<Long,CatalogItem> byId=new HashMap<>();
    private final Map<Long,Integer> ranks=new HashMap<>(),albumRanks=new HashMap<>();
    private final int mode;
    private final boolean reverse;
    private final Collator collator;
    ArtistOrder(int mode,boolean reverse,List<Track> songs,List<CatalogItem> albums){
        this.mode=mode;this.reverse=reverse;
        collator=mode==NAME?Collator.getInstance(Locale.CHINA):null;
        if(collator!=null)collator.setStrength(Collator.PRIMARY);
        if(albums!=null)for(CatalogItem item:albums){
            byId.put(item.id,item);
            String key=FusionSearch.clean(item.title);
            if(!key.isEmpty())byTitle.put(key,byTitle.containsKey(key)?null:item);
        }
        for(int i=0;i<songs.size();i++){
            Track track=songs.get(i);
            ranks.put(track.id,i+1);
            CatalogItem album=album(track);
            if(album!=null)albumRanks.putIfAbsent(album.id,i+1);
        }
    }
    private CatalogItem album(Track song){
        CatalogItem record=song.release;
        if(record!=null && record.id>0)return byId.getOrDefault(record.id,record);
        return byTitle.get(FusionSearch.clean(song.album));
    }
    private int value(CatalogItem record){
        if(record==null)return 0;
        return mode==YEAR?record.year:mode==COUNT?record.count:albumRanks.getOrDefault(record.id,0);
    }
    int value(Track song){
        if(mode==HOT)return ranks.getOrDefault(song.id,0);
        if(mode==YEAR && song.year>0)return song.year;
        if(mode==COUNT && song.release!=null && song.release.count>0)return song.release.count;
        return value(album(song));
    }
    private int compare(int x,int y){
        if(x<=0 || y<=0)return Boolean.compare(x<=0,y<=0);
        return (mode==HOT ^ reverse)?Integer.compare(x,y):Integer.compare(y,x);
    }
    private int names(String x,String y){return reverse?collator.compare(y,x):collator.compare(x,y);}
    void albums(List<CatalogItem> rows){
        rows.sort((x,y)->mode==NAME?names(x.title,y.title):compare(value(x),value(y)));
    }
    void songs(List<Track> rows){
        if(mode==HOT && !reverse)return;
        Map<Long,Integer> keys=new HashMap<>();
        if(mode!=NAME)for(Track row:rows)keys.put(row.id,value(row));
        rows.sort((x,y)->mode==NAME?names(x.title,y.title):compare(keys.get(x.id),keys.get(y.id)));
    }
}
