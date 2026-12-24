package io.github.queqian1961.relaxer;

import android.content.SharedPreferences;
import java.util.*;
import java.text.Normalizer;

final class FusionSearch {
    static List<MusicPlatform> order(SharedPreferences prefs){
        List<MusicPlatform> list=new ArrayList<>();
        for(String key:prefs.getString("fusionOrder","").split(",")){
            for(MusicPlatform p:MusicPlatform.values())if(p.name().equals(key)&&!list.contains(p))list.add(p);
        }
        for(MusicPlatform p:MusicPlatform.values())if(!list.contains(p))list.add(p);
        return list;
    }
    static List<MusicPlatform> enabled(SharedPreferences prefs){
        List<MusicPlatform> list=order(prefs);
        list.removeIf(p->!prefs.getBoolean("search."+p.name(),true));
        return list;
    }
    static boolean on(SharedPreferences prefs){return prefs.getBoolean("fusion",false)&&!enabled(prefs).isEmpty();}
    private static final java.util.regex.Pattern PUNCT=java.util.regex.Pattern.compile("[\\s\\p{Z}\\p{Punct}·，。！、：；【】《》‘’“”]+");
    private static final java.util.regex.Pattern CREDIT=java.util.regex.Pattern.compile("\\s*(?:feat\\.?|ft\\.|[、,，/&;])\\s*");
    static String clean(String text){
        return PUNCT.matcher(Normalizer.normalize(text,Normalizer.Form.NFKC).toLowerCase(Locale.ROOT)).replaceAll("");
    }
    static String artist(String raw){
        String[] names=CREDIT.split(raw.toLowerCase(Locale.ROOT));
        for(int i=0;i<names.length;i++)names[i]=clean(names[i]);
        Arrays.sort(names);return String.join("|",names);
    }
    static final class Bucket {
        final List<Track> tracks=new ArrayList<>();
        final List<CatalogItem> items=new ArrayList<>();
        private final Set<Long> ids=new HashSet<>();
        private final Map<Long,Integer> relevance=new HashMap<>();
        final List<Integer> ends=new ArrayList<>();
        boolean loading,done;
        Exception error;
        void append(Bucket page){
            loading=false;error=page.error;
            if(error!=null)return;
            relevance.putAll(page.relevance);
            int before=ids.size();
            for(Track track:page.tracks)if(ids.add(track.id))tracks.add(track);
            for(CatalogItem item:page.items)if(ids.add(item.id))items.add(item);
            done=ids.size()==before;
            ends.add(ids.size());
        }
        void rank(String text,int type){
            String term=clean(text);
            for(Track t:tracks){
                int score=match(term,t.title,t.artist);
                // An exact artist credit is as strong as an exact song title.
                relevance.put(t.id,score==1?0:score);
            }
            for(CatalogItem item:items)
                relevance.put(item.id,match(term,item.title,type==CatalogItem.ARTIST?"":item.subtitle));
        }
        static Bucket fetch(MusicPlatform p,int type,String text,int page){
            Bucket b=new Bucket();
            try{
                if(!SearchMedia.supports(p,type))return b;
                if(SearchMedia.tracks(type))b.tracks.addAll(SearchMedia.searchTracks(p,type,text,page));
                else{
                    b.items.addAll(SearchMedia.searchItems(p,type,text,page));
                    for(CatalogItem item:b.items)item.owner=p;
                }
                b.rank(text,type);
            }catch(Exception unavailable){b.error=unavailable;}
            return b;
        }
    }
    static int match(String term,String title,String credit){
        if(term.isEmpty())return 0;
        String name=clean(title),by=clean(credit);
        if(name.equals(term))return 0;
        if(by.equals(term))return 1;
        if(name.startsWith(term))return 2;
        if(name.contains(term))return 3;
        if(by.contains(term))return 4;
        return 5;
    }
    private static final class Ranked<T>{
        final T value;
        final int page,match,rank,priority;
        final MusicPlatform provider;
        int artistTier=1;
        Ranked(T value,int page,int match,int rank,int priority,MusicPlatform provider){
            this.value=value;this.page=page;this.match=match;this.rank=rank;this.priority=priority;
            this.provider=provider;
        }
    }
    // Only count explicit artist result fields exposed by a provider. Missing
    // counts (e.g. an Apple genre or a provider label) mean unknown, not zero.
    private static final java.util.regex.Pattern ARTIST_COUNTS=java.util.regex.Pattern.compile(
            "^(?:(\\d{1,7})\\s*\u9996\\s*\u00b7\\s*)?(\\d{1,7})\\s*\u5f20\u4e13\u8f91$");
    private static int artistCatalog(CatalogItem item){
        java.util.regex.Matcher m=ARTIST_COUNTS.matcher(Normalizer.normalize(item.subtitle.trim(),Normalizer.Form.NFKC));
        if(!m.matches())return 0;
        int songs=m.group(1)==null?-1:Integer.parseInt(m.group(1));
        int albums=Integer.parseInt(m.group(2));
        if(albums>=4 || songs>=16)return 1;
        return albums<=1 && songs<=4?-1:0;
    }
    private static <T> void artistTiers(List<Ranked<T>> ranked){
        Map<String,Set<MusicPlatform>> sameName=new HashMap<>();
        Set<String> strong=new HashSet<>();
        for(Ranked<T> row:ranked){
            if(row.page!=0||row.match!=0||!(row.value instanceof CatalogItem))continue;
            CatalogItem item=(CatalogItem)row.value;
            if(item.type!=CatalogItem.ARTIST)continue;
            String name=clean(item.title);
            if(name.isEmpty())continue;
            sameName.computeIfAbsent(name,k->EnumSet.noneOf(MusicPlatform.class)).add(row.provider);
            if(row.rank<5&&artistCatalog(item)>0)strong.add(name);
        }
        for(Ranked<T> row:ranked){
            if(row.page!=0||row.match!=0||!(row.value instanceof CatalogItem))continue;
            CatalogItem item=(CatalogItem)row.value;
            if(item.type!=CatalogItem.ARTIST)continue;
            String name=clean(item.title);
            if(!strong.contains(name)||sameName.get(name).size()<2)continue;
            int signal=artistCatalog(item);
            if(signal>0&&row.rank<5)row.artistTier=0;
            else if(signal<0)row.artistTier=2;
        }
        // The tier is a bounded discovery hint, not an assertion that two
        // provider profiles are the same person. Each remains its own entry.
    }
    // Interleave equally relevant hits using their source's own recommendation order.
    // A long list of namesakes from one service must not bury the best hit on another.
    <T> List<T> rows(List<MusicPlatform> order,MusicPlatform filter,java.util.function.Function<Bucket,List<T>> select){
        List<T> out=new ArrayList<>();
        List<Ranked<T>> ranked=new ArrayList<>();
        for(int priority=0;priority<order.size();priority++){
            MusicPlatform p=order.get(priority);
            if(filter!=null && p!=filter)continue;
            Bucket b=raw.get(p);if(b==null)continue;
            List<T> values=select.apply(b);
            if(filter!=null || order.size()==1){out.addAll(values);continue;}
            int[] ranks=new int[6];
            int page=0,index=0;
            for(T value:values){
                // A later page must not insert stronger hits above the reader's scroll position.
                if(page<b.ends.size() && index>=b.ends.get(page)){page++;Arrays.fill(ranks,0);}
                index++;
                long id=value instanceof Track?((Track)value).id:((CatalogItem)value).id;
                int match=b.relevance.getOrDefault(id,0);
                ranked.add(new Ranked<>(value,page,match,ranks[match]++,priority,p));
            }
        }
        artistTiers(ranked);
        ranked.sort(Comparator.comparingInt((Ranked<T> r)->r.page).thenComparingInt(r->r.match)
                .thenComparingInt(r->r.artistTier).thenComparingInt(r->r.rank).thenComparingInt(r->r.priority));
        for(Ranked<T> row:ranked)out.add(row.value);
        return out;
    }
    final Map<MusicPlatform,Bucket> raw=new EnumMap<>(MusicPlatform.class);
    final Map<Long,List<Track>> versions=new HashMap<>();
    private final Map<Track,String> keys=new IdentityHashMap<>();
    List<Track> merge(List<MusicPlatform> order,MusicPlatform filter,boolean combine){
        List<Track> output=new ArrayList<>();
        Map<String,List<Track>> index=new HashMap<>();
        versions.clear();
        Set<Long> seen=new HashSet<>();
        for(Track t:rows(order,filter,b->b.tracks)){
            MusicPlatform p=t.platform;
            if(!seen.add(t.id))continue;
            String who=artist(t.artist),title=clean(t.title);
            String key=title+"\n"+who;
            List<Track> candidates=index.computeIfAbsent(key,k->new ArrayList<>());
            Track match=null;
            if(combine && !key.startsWith("\n") && !key.endsWith("\n") && !t.isBili() && t.duration>0){
                for(Track row:candidates)if(row.duration>0 && Math.abs(row.duration-t.duration)<=(row.platform==p?1000:3000)){
                    match=row;break;
                }
            }
            if(match!=null)versions.get(match.id).add(t);
            else{
                output.add(t);if(!t.isBili())candidates.add(t);
                versions.put(t.id,new ArrayList<>(Collections.singletonList(t)));
            }
        }
        return output;
    }
}
