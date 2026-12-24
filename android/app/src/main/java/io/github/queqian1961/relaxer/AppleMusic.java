package io.github.queqian1961.relaxer;

import android.net.Uri;
import java.io.*;
import java.util.*;
import org.json.*;

/** Apple Music catalog with public iTunes Search/Lookup fallback. Preview URLs stay in memory only. */
final class AppleMusic {
    private static final MusicPlatform APPLE=MusicPlatform.APPLE;
    private static final String API="https://itunes.apple.com/";
    private static final Map<String,String> previews=Collections.synchronizedMap(new LinkedHashMap<String,String>(){
        protected boolean removeEldestEntry(Map.Entry<String,String> e){return size()>300;}
    });
    static final String[] MARKETS={"us","cn","hk","tw","jp","gb","ca","au","de","fr","kr","sg"};
    static final String[] NAMES={"美国","中国大陆","中国香港","中国台湾","日本","英国","加拿大","澳大利亚","德国","法国","韩国","新加坡"};
    static volatile String region="us";
    static volatile boolean authorized;
    interface Catalog { JSONArray get(String market,String path,String type)throws IOException,JSONException; }
    static volatile Catalog catalog;
    private static android.content.SharedPreferences playlists;
    static void init(android.content.Context context){
        playlists=context.getSharedPreferences("applePlaylists",0);
        authorized=context.getSharedPreferences("sound",0).getBoolean("appleAuthorized",false);
        String stored=context.getSharedPreferences("sound",0).getString("appleRegion","us");
        region=Arrays.asList(MARKETS).contains(stored)?stored:"us";
    }
    static String regionName(){return NAMES[Arrays.asList(MARKETS).indexOf(region)];}
    static String market(Track t){return t.mid.matches("[a-z]{2}")?t.mid:region;}
    private static JSONArray fetch(String query,String market,int page)throws IOException,JSONException{
        // iTunes ignores offset in several storefronts. Request an expanding window,
        // then select only the page we need. Lookup has a separate album-sized limit.
        boolean search=query.startsWith("search?");
        if(search && page>=5)return new JSONArray();
        int limit=search?(page+1)*40:200;
        JSONArray rows=MusicHttp.fetch(API+query+"&country="+market+"&media=music&limit="+limit,null,null,MusicHttp.MAX_JSON).json().getJSONArray("results");
        if(!search || page==0)return rows;
        JSONArray tail=new JSONArray();
        for(int i=page*40;i<rows.length();i++)tail.put(rows.get(i));
        return tail;
    }
    private static String cover(JSONObject r){
        return APPLE.media(r.optString("artworkUrl100").replace("100x100bb","600x600bb"),false);
    }
    static List<Track> songs(int chart,long collection,String term)throws IOException,JSONException{
        return songs(chart,collection,term,0);
    }
    static List<Track> songs(int chart,long collection,String term,int pageIndex)throws IOException,JSONException{
        String q,market=region;
        MusicShare shared=MusicShare.parse(term);
        if(shared!=null && shared.provider==APPLE){
            market=Uri.parse(shared.link).getPathSegments().get(0);
            if(shared.playlist)return playlist(playlistId(shared.key,market));
            return tracks(fetch("lookup?id="+shared.key+"&entity=song",market,0),market);
        }
        if(collection>=PLAYLIST_BASE)return playlist(collection);
        if(!term.isEmpty() && (authorized || pageIndex>=5) && catalog!=null){
            try{
                JSONArray rows=searchCatalog("songs",term,market,pageIndex);
                return catalogTracks(rows,market);
            }catch(IOException|JSONException unavailable){
                if(Thread.currentThread().isInterrupted() || pageIndex>=5)throw unavailable;
            }
        }
        if(collection>0)q="lookup?id="+collection+"&entity=song";
        else if(!term.isEmpty())q="search?term="+Uri.encode(term)+"&entity=song";
        else{
            String[] regions={region,"gb","jp"};
            market=regions[Math.max(0,Math.min(chart,2))];
            JSONArray hits=MusicHttp.fetch("https://rss.marketingtools.apple.com/api/v2/"+market+"/music/most-played/25/songs.json",null,null,MusicHttp.MAX_JSON).json().getJSONObject("feed").getJSONArray("results");
            StringJoiner ids=new StringJoiner(",");
            for(int i=0;i<hits.length();i++)ids.add(""+hits.getJSONObject(i).getLong("id"));
            q="lookup?id="+ids;
        }
        return tracks(fetch(q,market,pageIndex),market);
    }
    private static List<Track> tracks(JSONArray rows,String market)throws JSONException{
        Map<Long,Track> out=new LinkedHashMap<>();
        for(int i=0;i<rows.length();i++){
            JSONObject r=rows.getJSONObject(i);long id=r.optLong("trackId");
            if(id<=0||!"song".equals(r.optString("kind")))continue;
            String url=APPLE.media(r.optString("previewUrl"),true);
            if(!url.isEmpty())previews.put(market+id,url);
            Track t=new Track(APPLE,id,r.optString("trackName"),r.optString("artistName"),r.optString("collectionName"),
                r.optLong("trackTimeMillis"),cover(r),market,"",0).preview(!authorized);
            t.credits(new CatalogItem(CatalogItem.ALBUM,r.optLong("collectionId"),market,t.album,t.artworkUrl,t.artist)
                    .tracks(r.optInt("trackCount",-1)).released(r.optString("releaseDate")),
                    Collections.singletonList(new CatalogItem(CatalogItem.ARTIST,r.optLong("artistId"),market,t.artist,"",APPLE.title)),r.optString("releaseDate"));
            out.put(id,t);
        }
        return new ArrayList<>(out.values());
    }
    static Quality.Source preview(Track t)throws IOException,JSONException{
        String market=market(t);String url=previews.remove(market+t.cloudId);
        if(url==null){tracks(fetch("lookup?id="+t.cloudId,market,0),market);url=previews.remove(market+t.cloudId);}
        if(url==null)throw new CloudMusic.StreamError("该地区暂无试听，请在Apple Music中打开");
        return new Quality.Source(url,0,true,false);
    }
    static List<CatalogItem> search(int type,String term,int pageIndex)throws IOException,JSONException{
        boolean artist=type==CatalogItem.ARTIST;
        List<CatalogItem> out=new ArrayList<>();
        String market=region;
        if(catalog!=null && (type==CatalogItem.LIST || artist || authorized || pageIndex>=5)){
            try{
                String resource=type==CatalogItem.LIST?"playlists":artist?"artists":"albums";
                MusicShare link=MusicShare.parse(term);
                boolean direct=link!=null && link.provider==APPLE && link.playlist && type==CatalogItem.LIST;
                if(direct)market=Uri.parse(link.link).getPathSegments().get(0);
                JSONArray rows=direct?catalog.get(market,"playlists/"+link.key,""):searchCatalog(resource,term,market,pageIndex);
                for(int i=0;i<rows.length();i++){
                    JSONObject row=rows.getJSONObject(i),attr=row.getJSONObject("attributes");
                    String key=row.getString("id");
                    long id=type==CatalogItem.LIST?playlistId(key,market):row.optLong("id");
                    if(id<=0)continue;
                    String sub=artist?attr.optJSONArray("genreNames")==null?"Apple Music":attr.getJSONArray("genreNames").optString(0,"Apple Music"):
                            attr.optString(type==CatalogItem.LIST?"curatorName":"artistName","Apple Music");
                    out.add(new CatalogItem(type,id,market,attr.getString("name"),artwork(attr),sub));
                }
                return out;
            }catch(IOException|JSONException unavailable){
                if(type==CatalogItem.LIST || pageIndex>=5 || Thread.currentThread().isInterrupted())throw unavailable;
                out.clear();
            }
        }
        if(type==CatalogItem.LIST)return out;
        JSONArray arr=fetch("search?term="+Uri.encode(term)+"&entity="+(artist?"musicArtist":"album"),market,pageIndex);
        String field=artist?"artist":"collection";
        for(int i=0;i<arr.length();i++){
            JSONObject row=arr.getJSONObject(i);long id=row.optLong(field+"Id");if(id<=0)continue;
            out.add(new CatalogItem(type,id,market,row.optString(field+"Name"),cover(row),artist?row.optString("primaryGenreName","Apple Music"):row.optString("artistName")));
        }
        return out;
    }
    static List<Track> artistSongs(CatalogItem artist,String text)throws IOException,JSONException{
        JSONArray rows=fetch("search?term="+Uri.encode(text)+"&entity=song",artist.mid,0);
        JSONArray matched=new JSONArray();
        for(int i=0;i<rows.length();i++){
            JSONObject row=rows.getJSONObject(i);
            if(row.optLong("artistId")==artist.id)matched.put(row);
        }
        return tracks(matched,artist.mid);
    }
    static List<Track> artistCatalog(CatalogItem artist)throws IOException,JSONException{
        return tracks(fetch("lookup?id="+artist.id+"&entity=song&sort=popular",artist.mid,0),artist.mid);
    }
    static List<CatalogItem> artistAlbums(CatalogItem artist)throws IOException,JSONException{
        JSONArray rows=fetch("lookup?id="+artist.id+"&entity=album",artist.mid,0);
        List<CatalogItem> result=new ArrayList<>();
        for(int i=0;i<rows.length();i++){
            JSONObject row=rows.getJSONObject(i);
            if(row.optLong("artistId")!=artist.id || row.optLong("collectionId")<=0)continue;
            result.add(new CatalogItem(CatalogItem.ALBUM,row.getLong("collectionId"),artist.mid,
                    row.getString("collectionName"),cover(row),artist.title).tracks(row.optInt("trackCount",-1)).released(row.optString("releaseDate")));
        }
        return result;
    }
    private static final long PLAYLIST_BASE=1_000_000_000_000L;
    private static long playlistId(String key,String market)throws IOException{
        if(!key.matches("pl[.][a-zA-Z0-9_-]{1,100}"))throw new IOException("Invalid Apple Music playlist");
        long id=PLAYLIST_BASE+MusicPlatform.stableId(market+"/"+key);
        playlists.edit().putString(""+id,market+"/"+key).apply();
        return id;
    }
    private static JSONArray searchCatalog(String type,String term,String market,int page)throws IOException,JSONException{
        int offset=page*25;
        if(!authorized && page>=5 && ("albums".equals(type) || "songs".equals(type)))offset=200+(page-5)*25;
        return catalog.get(market,"search?types="+type+"&term="+Uri.encode(term)+"&limit=25&offset="+offset,type);
    }
    private static String artwork(JSONObject attr){
        JSONObject art=attr.optJSONObject("artwork");
        return art==null?"":APPLE.media(art.optString("url").replace("{w}","600").replace("{h}","600").replace("{f}","jpg"),false);
    }
    private static List<Track> catalogTracks(JSONArray rows,String market)throws JSONException{
        List<Track> out=new ArrayList<>();
        for(int i=0;i<rows.length();i++){
            JSONObject row=rows.getJSONObject(i),attr=row.optJSONObject("attributes");
            long id=row.optLong("id");
            if(id<=0 || attr==null || !"songs".equals(row.optString("type")))continue;
            JSONArray samples=attr.optJSONArray("previews");
            if(samples!=null && samples.optJSONObject(0)!=null){
                String url=APPLE.media(samples.getJSONObject(0).optString("url"),true);
                if(!url.isEmpty())previews.put(market+id,url);
            }
            out.add(new Track(APPLE,id,attr.optString("name"),attr.optString("artistName"),attr.optString("albumName"),
                attr.optLong("durationInMillis"),artwork(attr),market,"",0).preview(!authorized)
                    .credits(null,Collections.emptyList(),attr.optString("releaseDate")));
        }
        return out;
    }
    private static List<Track> playlist(long id)throws IOException,JSONException{
        String key=playlists.getString(""+id,"");
        if(catalog==null || !key.matches("[a-z]{2}/pl[.][a-zA-Z0-9_-]{1,100}"))throw new IOException();
        String market=key.substring(0,2),path="playlists/"+key.substring(3)+"/tracks?limit=100&offset=";
        Map<Long,Track> tracks=new LinkedHashMap<>();
        for(int offset=0;offset<10000;offset+=100){
            JSONArray rows=catalog.get(market,path+offset,"");
            int before=tracks.size();
            for(Track t:catalogTracks(rows,market))tracks.put(t.id,t);
            if(rows.length()<100 || tracks.size()==before)break;
        }
        return new ArrayList<>(tracks.values());
    }
    static CatalogItem.Detail detail(CatalogItem item)throws IOException,JSONException{
        String market=item.mid.matches("[a-z]{2}")?item.mid:region;
        if(catalog!=null && (item.type==CatalogItem.ARTIST || authorized)){
            try{
                String path=item.type==CatalogItem.ARTIST?"artists/"+item.id+"/view/top-songs?limit=25":"albums/"+item.id+"/tracks?limit=100";
                JSONArray rows=catalog.get(market,path,"");
                List<Track> songs=catalogTracks(rows,market);
                if(!songs.isEmpty() && rows.length()<100)return new CatalogItem.Detail(songs,item.subtitle);
            }catch(IOException|JSONException ignored){
                if(Thread.currentThread().isInterrupted())throw ignored;
            }
        }
        JSONArray data=fetch("lookup?id="+item.id+"&entity=song"+(item.type==CatalogItem.ARTIST?"&sort=popular":""),market,0);
        return new CatalogItem.Detail(tracks(data,market),item.subtitle);
    }
    static List<CloudMusic.Playlist> featured()throws IOException,JSONException{
        JSONArray hits=MusicHttp.fetch("https://rss.marketingtools.apple.com/api/v2/"+region+"/music/most-played/10/albums.json",null,null,MusicHttp.MAX_JSON).json().getJSONObject("feed").getJSONArray("results");
        List<CloudMusic.Playlist> albums=new ArrayList<>();
        for(int i=0;i<hits.length();i++){
            JSONObject r=hits.getJSONObject(i);
            albums.add(new CloudMusic.Playlist(APPLE,r.getLong("id"),r.getString("name"),cover(r)));
        }
        return albums;
    }
}
