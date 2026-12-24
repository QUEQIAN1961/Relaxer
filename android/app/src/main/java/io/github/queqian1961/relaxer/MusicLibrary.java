package io.github.queqian1961.relaxer;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.provider.DocumentsContract;
import android.provider.DocumentsContract.Document;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** Local SAF document references. All calls, including cover extraction, run off the UI thread. */
public final class MusicLibrary extends SQLiteOpenHelper {
    public static final int MAX_LYRICS_BYTES = 4 * 1024 * 1024;
    private static final int READ = Intent.FLAG_GRANT_READ_URI_PERMISSION;
    // A recreated activity may briefly overlap the previous one's worker.
    private static final Object GRANTS = new Object();
    private final Context context;
    private final ContentResolver resolver;

    public MusicLibrary(Context context) {
        super(context.getApplicationContext(), "relaxer.db", null, 8);
        this.context = context.getApplicationContext();
        this.resolver = this.context.getContentResolver();
    }

    @Override public void onConfigure(SQLiteDatabase db){db.setForeignKeyConstraintsEnabled(true);}
    @Override public void onOpen(SQLiteDatabase db){
        super.onOpen(db);
        if(!db.isReadOnly())ListeningDays.create(db);
    }
    @Override public void onCreate(SQLiteDatabase db) {
        // Never reuse IDs retained by the player after the last song was removed.
        db.execSQL("CREATE TABLE tracks (id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "uri TEXT NOT NULL UNIQUE, title TEXT NOT NULL, artist TEXT NOT NULL,"
                + "album TEXT NOT NULL, duration INTEGER NOT NULL, favorite INTEGER NOT NULL DEFAULT 0,"
                + "last_played INTEGER NOT NULL DEFAULT 0, lyrics BLOB, midi INTEGER NOT NULL DEFAULT 0)");
        createPlaylists(db);
        mixedMembers(db);
        listening(db);mediaFlags(db);previewOffsets(db);listenLists(db);
    }

    @Override public void onUpgrade(SQLiteDatabase db, int from, int to) {
        if (from < 2) db.execSQL("ALTER TABLE tracks ADD COLUMN midi INTEGER NOT NULL DEFAULT 0");
        if (from < 3) createPlaylists(db);
        if (from < 4) mixedMembers(db);
        if (from < 5) listening(db);
        if (from < 6) mediaFlags(db);
        if (from < 7) previewOffsets(db);
        if (from < 8) listenLists(db);
    }
    private static void listenLists(SQLiteDatabase db){
        db.execSQL("CREATE TABLE listened_lists(source TEXT NOT NULL, list_id INTEGER NOT NULL, name TEXT, cover TEXT, "
                +"plays INTEGER NOT NULL DEFAULT 0, last INTEGER NOT NULL, PRIMARY KEY(source,list_id))");
    }
    void listStarted(ListenList ref){
        SQLiteDatabase db=getWritableDatabase();
        db.execSQL("INSERT OR IGNORE INTO listened_lists(source,list_id,last) VALUES(?,?,0)",new Object[]{ref.source,ref.id});
        db.execSQL("UPDATE listened_lists SET name=?,cover=?,last=? WHERE source=? AND list_id=?",
                new Object[]{ref.name,ref.cover,System.currentTimeMillis(),ref.source,ref.id});
    }
    List<ListenList> listHistory(){
        List<ListenList> out=new ArrayList<>();
        try(Cursor c=getReadableDatabase().rawQuery("SELECT h.source,h.list_id,COALESCE(p.name,h.name),h.cover,h.plays,h.last "
                +"FROM listened_lists h LEFT JOIN playlists p ON h.source='' AND p.id=h.list_id WHERE h.last>0 ORDER BY h.last DESC",null)){
            while(c.moveToNext()){
                ListenList item=new ListenList(c.getString(0),c.getLong(1),c.getString(2),c.getString(3));
                item.plays=c.getLong(4);item.last=c.getLong(5);out.add(item);
            }
        }
        return out;
    }
    private static void previewOffsets(SQLiteDatabase db){
        db.execSQL("ALTER TABLE cloud_tracks ADD COLUMN preview_start INTEGER NOT NULL DEFAULT 0");
    }
    private static void mediaFlags(SQLiteDatabase db){
        db.execSQL("ALTER TABLE tracks ADD COLUMN video INTEGER NOT NULL DEFAULT 0");
        db.execSQL("ALTER TABLE cloud_tracks ADD COLUMN vip INTEGER NOT NULL DEFAULT 0");
    }
    private static void listening(SQLiteDatabase db){
        db.execSQL("ALTER TABLE tracks ADD COLUMN plays INTEGER NOT NULL DEFAULT 0");
        db.execSQL("ALTER TABLE cloud_tracks ADD COLUMN last_played INTEGER NOT NULL DEFAULT 0");
        db.execSQL("ALTER TABLE cloud_tracks ADD COLUMN plays INTEGER NOT NULL DEFAULT 0");
        db.execSQL("ALTER TABLE cloud_tracks ADD COLUMN favorite INTEGER NOT NULL DEFAULT 0");
        db.execSQL("ALTER TABLE cloud_tracks ADD COLUMN local_id INTEGER REFERENCES tracks(id) ON DELETE SET NULL");
        db.execSQL("ALTER TABLE cloud_tracks ADD COLUMN queued INTEGER NOT NULL DEFAULT 0");
        db.execSQL("CREATE INDEX downloaded ON cloud_tracks(local_id)");
    }

    private static void mixedMembers(SQLiteDatabase db){
        db.execSQL("CREATE TABLE cloud_tracks (id INTEGER PRIMARY KEY, platform TEXT NOT NULL, song INTEGER NOT NULL,"
                +"title TEXT,artist TEXT,album TEXT,duration INTEGER,art TEXT,mid TEXT,media TEXT,kind INTEGER)");
        db.execSQL("ALTER TABLE members RENAME TO local_members");
        db.execSQL("CREATE TABLE members (seq INTEGER PRIMARY KEY AUTOINCREMENT,"
                +"playlist INTEGER NOT NULL REFERENCES playlists(id) ON DELETE CASCADE,"
                +"track INTEGER REFERENCES tracks(id) ON DELETE CASCADE,"
                +"cloud INTEGER REFERENCES cloud_tracks(id) ON DELETE CASCADE,"
                +"CHECK((track IS NULL) != (cloud IS NULL)),UNIQUE(playlist,track),UNIQUE(playlist,cloud))");
        db.execSQL("INSERT INTO members(seq,playlist,track) SELECT seq,playlist,track FROM local_members");
        db.execSQL("DROP TABLE local_members");
        db.execSQL("CREATE INDEX member_track ON members(track)");
        db.execSQL("CREATE INDEX member_cloud ON members(cloud)");
    }
    Map<Long,Track> savedCloud(){
        Map<Long,Track> result=new HashMap<>();
        SQLiteDatabase db=getWritableDatabase();
        db.execSQL("DELETE FROM cloud_tracks WHERE last_played=0 AND favorite=0 AND local_id IS NULL AND queued=0 AND NOT EXISTS (SELECT 1 FROM members WHERE cloud=cloud_tracks.id)");
        try(Cursor c=db.rawQuery("SELECT platform,song,title,artist,album,duration,art,mid,media,kind,favorite,last_played,plays,local_id,vip,preview_start FROM cloud_tracks",null)){
            while(c.moveToNext()){
                String art=c.getString(6);
                boolean cached=art!=null&&art.startsWith("thumb:");
                Track t=new Track(MusicPlatform.read(c.getString(0)),c.getLong(1),c.getString(2),c.getString(3),
                        c.getString(4),c.getLong(5),cached?"":art,c.getString(7),c.getString(8),c.getInt(9),c.getInt(10)!=0,c.getLong(11));
                if(cached)t.cachedThumbnail=art.substring(6);
                t.playCount=c.getInt(12);t.sourceId=c.getLong(13);t.vip=c.getInt(14)!=0;t.previewStartMs=c.getLong(15);
                result.put(t.id,t);
            }
        }
        return result;
    }
    void repairArtwork(Track t,String url){
        if(t.platform.media(url,false).isEmpty())return;
        getWritableDatabase().execSQL("UPDATE cloud_tracks SET art=? WHERE id=? AND (art IS NULL OR art='' OR art=? OR art LIKE 'thumb:%')",
                new Object[]{url,t.id,t.artworkUrl});
    }
    private static void remember(SQLiteDatabase db,Track t){
        // A restored pin can have a disk-only thumbnail and no reusable URL.
        String art=t.artworkUrl.isEmpty()&&!t.cachedThumbnail.isEmpty()?"thumb:"+t.cachedThumbnail:t.artworkUrl;
        db.execSQL("INSERT OR IGNORE INTO cloud_tracks(id,platform,song,title,artist,album,duration,art,mid,media,kind) VALUES(?,?,?,?,?,?,?,?,?,?,?)",
                new Object[]{t.id,t.platform.name(),t.cloudId,t.title,t.artist,t.album,t.duration,art,t.mid,t.mediaMid,t.songType});
        if(t.vip)db.execSQL("UPDATE cloud_tracks SET vip=1 WHERE id=?",new Object[]{t.id});
        if(t.previewStartMs>0)db.execSQL("UPDATE cloud_tracks SET preview_start=? WHERE id=?",
                new Object[]{t.previewStartMs,t.id});
        if(t.platform==MusicPlatform.KUGOU){
            try(Cursor row=db.rawQuery("SELECT media FROM cloud_tracks WHERE id=? AND mid=?",
                    new String[]{Long.toString(t.id),t.mid})){
                if(row.moveToFirst()){
                    String old=row.isNull(0)?"":row.getString(0),merged=Kugou.mergeMedia(old,t.mediaMid);
                    if(!merged.equals(old))db.execSQL("UPDATE cloud_tracks SET media=? WHERE id=?",new Object[]{merged,t.id});
                }
            }
        }
        if(t.isBili() && !t.mediaMid.isEmpty())db.execSQL(
                "UPDATE cloud_tracks SET media=?,kind=?,title=?,album=?,duration=? WHERE id=? AND (media IS NULL OR media='')",
                new Object[]{t.mediaMid,t.songType,t.title,t.album,t.duration,t.id});
        if(!t.artworkUrl.isEmpty())db.execSQL("UPDATE cloud_tracks SET art=? WHERE id=? AND art IS NOT ?",new Object[]{art,t.id,art});
        else if(!art.isEmpty())db.execSQL("UPDATE cloud_tracks SET art=? WHERE id=? AND (art IS NULL OR art='' OR art LIKE 'thumb:%')",new Object[]{art,t.id});
    }
    void queueSnapshot(List<Track> songs){
        SQLiteDatabase db=getWritableDatabase();
        db.beginTransaction();
        try{
            db.execSQL("UPDATE cloud_tracks SET queued=0 WHERE queued=1");
            for(Track t:songs){
                remember(db,t);
                db.execSQL("UPDATE cloud_tracks SET queued=1 WHERE id=?",new Object[]{t.id});
            }
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    void onlineActivity(Track t,boolean like,int duration){onlineActivity(t,like,duration,true);}
    void onlineActivity(Track t,boolean like,int duration,boolean count){
        SQLiteDatabase db=getWritableDatabase();
        db.beginTransaction();
        try{
            remember(db,t);
            if(like)db.execSQL("UPDATE cloud_tracks SET favorite=1-favorite WHERE id=?",new Object[]{t.id});
            else db.execSQL("UPDATE cloud_tracks SET plays=plays+?,last_played=?,duration=CASE WHEN ?>0 THEN ? ELSE duration END WHERE id=?",
                    new Object[]{count?1:0,System.currentTimeMillis(),duration,duration,t.id});
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    boolean relinkDownload(Track local,Uri target){
        ContentValues change=new ContentValues();change.put("uri",target.toString());
        return getWritableDatabase().updateWithOnConflict("tracks",change,
                "id=? AND uri=? AND EXISTS(SELECT 1 FROM cloud_tracks WHERE id=? AND local_id=tracks.id)",
                new String[]{String.valueOf(local.id),local.uri.toString(),String.valueOf(local.sourceId)},
                SQLiteDatabase.CONFLICT_IGNORE)==1;
    }
    void register(Track t,Uri uri,long ms){register(t,uri,ms,false);}
    void register(Track t,Uri uri,long ms,boolean video){
        SQLiteDatabase db=getWritableDatabase();
        db.beginTransaction();
        try{
            if(t.cloudId>0)remember(db,t);
            ContentValues values=new ContentValues();
            values.put("uri",uri.toString());values.put("title",t.title);values.put("artist",t.artist);
            values.put("album",t.album);values.put("duration",ms);values.put("video",video?1:0);
            db.insertWithOnConflict("tracks",null,values,SQLiteDatabase.CONFLICT_IGNORE);
            if(t.cloudId>0)db.execSQL("UPDATE cloud_tracks SET local_id=(SELECT id FROM tracks WHERE uri=?) WHERE id=?",
                    new Object[]{uri.toString(),t.id});
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    String importPlaylistTransfer(PlaylistTransfer list){
        SQLiteDatabase db=getWritableDatabase();
        db.beginTransaction();
        try{
            for(Track t:list.tracks){
                try(Cursor row=db.rawQuery("SELECT platform,mid FROM cloud_tracks WHERE id=?",
                        new String[]{Long.toString(t.id)})){
                    if(row.moveToFirst()&&(!"QISHUI".equals(row.getString(0))||!t.mid.equals(row.getString(1))))
                        throw new IllegalArgumentException("歌曲编号与现有曲库冲突，未导入");
                }
            }
            // Choose a new name on the same database transaction as insertion, not from a stale UI list.
            String title=list.name;
            int next=2;
            while(true){
                try(Cursor row=db.rawQuery("SELECT 1 FROM playlists WHERE name=? COLLATE NOCASE",new String[]{title})){
                    if(!row.moveToFirst())break;
                }
                String suffix=" ("+(next++)+")";
                int max=Math.min(list.name.length(),40-suffix.length());
                if(max>0&&Character.isHighSurrogate(list.name.charAt(max-1)))max--;
                title=list.name.substring(0,max).trim()+suffix;
            }
            appendSongs(Playlist.NONE,title,list.tracks);
            db.setTransactionSuccessful();
            return title;
        }finally{db.endTransaction();}
    }

    void appendSongs(long id,String name,List<Track> songs){
        SQLiteDatabase db=getWritableDatabase();
        db.beginTransaction();
        try{
            List<Long> ids=new ArrayList<>();
            for(Track t:songs){
                ids.add(t.id);
                if(t.cloudId>0)remember(db,t);
            }
            writePlaylist(id,name,ids,false);
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }

    private static void createPlaylists(SQLiteDatabase db){
        db.execSQL("CREATE TABLE playlists (id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL UNIQUE COLLATE NOCASE)");
        db.execSQL("CREATE TABLE members (seq INTEGER PRIMARY KEY AUTOINCREMENT,"
                +" playlist INTEGER NOT NULL REFERENCES playlists(id) ON DELETE CASCADE,"
                +" track INTEGER NOT NULL REFERENCES tracks(id) ON DELETE CASCADE, UNIQUE(playlist,track))");
        db.execSQL("CREATE INDEX member_track ON members(track)");
    }
    List<Playlist> playlists(){
        List<Playlist> result=new ArrayList<>();
        try(Cursor c=getReadableDatabase().rawQuery("SELECT p.id,p.name,coalesce(m.track,m.cloud) FROM playlists p "
                +"LEFT JOIN members m ON p.id=m.playlist ORDER BY p.id DESC,m.seq",null)){
            List<Long> ids=null;
            long current=0;
            while(c.moveToNext()){
                if(current!=c.getLong(0)){
                    current=c.getLong(0);
                    ids=new ArrayList<>();
                    result.add(new Playlist(current,c.getString(1),ids));
                }
                if(!c.isNull(2))ids.add(c.getLong(2));
            }
        }
        return result;
    }
    long writePlaylist(long id,String name,List<Long> songs,boolean replace){
        SQLiteDatabase db=getWritableDatabase();
        db.beginTransaction();
        try{
            if(name!=null){
                ContentValues fields=new ContentValues();
                fields.put("name",Playlist.clean(name));
                try{
                    if(id==Playlist.NONE)id=db.insertOrThrow("playlists",null,fields);
                    else db.update("playlists",fields,"id=?",new String[]{Long.toString(id)});
                }catch(android.database.sqlite.SQLiteConstraintException duplicate){
                    throw new IllegalArgumentException("已有同名歌单，请换个名字");
                }
            }
            if(id<=0)throw new IllegalArgumentException("请选择自建歌单");
            if(replace)db.delete("members","playlist=?",new String[]{Long.toString(id)});
            if(songs!=null){
                try(android.database.sqlite.SQLiteStatement add=db.compileStatement(
                        "INSERT OR IGNORE INTO members(playlist,track,cloud) SELECT ?1,id,NULL FROM tracks WHERE id=?2 "
                                +"UNION ALL SELECT ?1,NULL,id FROM cloud_tracks WHERE id=?2")){
                    add.bindLong(1,id);
                    for(long track:songs){add.bindLong(2,track);add.executeInsert();}
                }
            }
            db.setTransactionSuccessful();
            return id;
        }finally{db.endTransaction();}
    }
    enum Edit { REMOVE_MEMBER, UNLIKE, LIKE }
    void editSongs(List<Track> songs,Edit action,long playlist){
        SQLiteDatabase db=getWritableDatabase();
        db.beginTransaction();
        try{
            for(Track t:songs){
                if(action==Edit.REMOVE_MEMBER){
                    removeMember(playlist,t.id);
                    continue;
                }
                if(action==Edit.LIKE && t.cloudId>0)remember(db,t);
                db.execSQL("UPDATE "+(t.cloudId>0?"cloud_tracks":"tracks")+" SET favorite=? WHERE id=?",
                        new Object[]{action==Edit.LIKE?1:0,t.id});
            }
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    void removeMember(long playlist,long track){
        getWritableDatabase().delete("members","playlist=? AND (track=? OR cloud=?)",
                new String[]{Long.toString(playlist),Long.toString(track),Long.toString(track)});
    }
    void deletePlaylist(long id){
        if(id>0)getWritableDatabase().delete("playlists","id=?",new String[]{Long.toString(id)});
    }

    public List<Track> all() {
        List<Track> tracks = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT id,uri,title,artist,album,duration,favorite,last_played,midi,plays,(SELECT id FROM cloud_tracks WHERE local_id=tracks.id LIMIT 1),video FROM tracks ORDER BY id", null)) {
            while (c.moveToNext()) {
                tracks.add(new Track(c.getLong(0), Uri.parse(c.getString(1)), c.getString(2),
                        c.getString(3), c.getString(4), c.getLong(5), c.getInt(6) != 0, c.getLong(7), c.getInt(8) != 0));
                Track local=tracks.get(tracks.size()-1);local.playCount=c.getInt(9);local.sourceId=c.getLong(10);local.video=c.getInt(11)!=0;
            }
        }
        return tracks;
    }

    private static final Pattern AUDIO_NAME=Pattern.compile(
            ".+\\.(mp3|flac|m4a|m4b|aac|ogg|oga|opus|wav|wma|amr|aiff?|alac|ape|mid|midi|mka|ac3|dts|dsf|dff|mp4|mkv|mov|webm|avi|3gp|m4v)$",
            Pattern.CASE_INSENSITIVE);
    private static final String[] CHILDREN={Document.COLUMN_DOCUMENT_ID,Document.COLUMN_MIME_TYPE,
            Document.COLUMN_DISPLAY_NAME};

    private static final class ImportResult {
        int added,duplicates,failed;
        String summary(){
            if(added+duplicates+failed==0)return "所选文件夹中没有找到音频";
            if(added+duplicates==0)return "无法读取音乐，请检查文件格式和访问权限";
            return "新增 "+added+" 首"+(duplicates>0?" · 已在曲库 "+duplicates+" 首":"")
                    +(failed>0?" · "+failed+" 项无法读取":"");
        }
    }
    // Document IDs are stable within one provider. A tree URI and a single-file URI
    // can name the same document even though their grant scopes differ.
    private static Uri identity(Uri uri){
        if(!DocumentsContract.isTreeUri(uri))return uri;
        return DocumentsContract.buildDocumentUri(uri.getAuthority(),DocumentsContract.getDocumentId(uri));
    }
    private static Uri grant(Uri uri){
        if(!DocumentsContract.isTreeUri(uri))return uri;
        return DocumentsContract.buildTreeDocumentUri(uri.getAuthority(),DocumentsContract.getTreeDocumentId(uri));
    }
    private List<Uri> scan(Uri tree,ImportResult result){
        ArrayList<Uri> files=new ArrayList<>();
        ArrayDeque<String> folders=new ArrayDeque<>();
        Set<String> visited=new HashSet<>();
        String root=DocumentsContract.getTreeDocumentId(tree);
        folders.add(root);visited.add(root);
        while(!folders.isEmpty()){
            Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(tree,folders.removeFirst());
            try(Cursor c=resolver.query(children,CHILDREN,null,null,null)){
                if(c==null){result.failed++;continue;}
                while(c.moveToNext()){
                    String id=c.getString(0),type=c.getString(1),name=c.getString(2);
                    if(id==null || !visited.add(id))continue;
                    if(Document.MIME_TYPE_DIR.equals(type))folders.addLast(id);
                    else if((type!=null && (type.toLowerCase(Locale.ROOT).startsWith("audio/") || type.toLowerCase(Locale.ROOT).startsWith("video/")))
                            || (name!=null && AUDIO_NAME.matcher(name).matches()))
                        files.add(DocumentsContract.buildDocumentUriUsingTree(tree,id));
                }
            }catch(RuntimeException inaccessible){result.failed++;}
        }
        return files;
    }
    String importMusic(List<Uri> selected,Uri tree){
        ImportResult result=new ImportResult();
        synchronized(GRANTS){
            SQLiteDatabase db=getWritableDatabase();
            if(tree!=null){
                if(!ContentResolver.SCHEME_CONTENT.equals(tree.getScheme()) || !DocumentsContract.isTreeUri(tree))
                    return "请选择可访问的文件夹";
                boolean granted=false;
                for(android.content.UriPermission p:resolver.getPersistedUriPermissions())
                    if(p.isReadPermission() && tree.equals(p.getUri())){granted=true;break;}
                if(!granted)try{resolver.takePersistableUriPermission(tree,READ);}
                catch(SecurityException denied){return "未获得文件夹读取权限，请重新选择";}
            }
            try{
                List<Uri> files=tree==null?selected:scan(tree,result);
                Map<Uri,Uri> known=new HashMap<>();
                try(Cursor c=db.rawQuery("SELECT uri FROM tracks",null)){
                    while(c.moveToNext()){
                        Uri uri=Uri.parse(c.getString(0));
                        known.put(identity(uri),uri);
                    }
                }
                Set<Uri> readable=new HashSet<>();
                for(android.content.UriPermission p:resolver.getPersistedUriPermissions())
                    if(p.isReadPermission())readable.add(p.getUri());
                for(Uri uri:files){
                    try{
                        if(!ContentResolver.SCHEME_CONTENT.equals(uri.getScheme())){result.failed++;continue;}
                        Uri key=identity(uri),prior=known.get(key);
                        if(prior!=null){
                            // Re-link a revoked document without losing likes, playlists, history or lyrics.
                            if(!readable.contains(grant(prior))){
                                if(tree==null)resolver.takePersistableUriPermission(uri,READ);
                                db.execSQL("UPDATE tracks SET uri=? WHERE uri=?",new Object[]{uri.toString(),prior.toString()});
                                known.put(key,uri);readable.add(grant(uri));
                            }
                            result.duplicates++;continue;
                        }
                        ContentValues track=metadata(uri);
                        track.put("uri",uri.toString());
                        if(tree==null)resolver.takePersistableUriPermission(uri,READ);
                        try{db.insertOrThrow("tracks",null,track);}
                        catch(RuntimeException failure){
                            if(tree==null)releaseRead(uri);
                            throw failure;
                        }
                        known.put(key,uri);readable.add(grant(uri));result.added++;
                    }catch(RuntimeException unreadable){result.failed++;}
                }
            }finally{
                if(tree!=null)releaseUnusedTree(db,tree);
            }
        }
        return result.summary();
    }

    private ContentValues metadata(Uri uri) {
        if (isMidi(uri)) {
            ContentValues values = new ContentValues();
            values.put("title",displayName(uri));
            values.put("artist","MIDI");
            values.put("album","MIDI");
            values.put("duration",0);
            values.put("midi",1);
            return values;
        }
        MediaMetadataRetriever reader = new MediaMetadataRetriever();
        try {
            reader.setDataSource(context, uri);
            String mime = tag(reader, MediaMetadataRetriever.METADATA_KEY_MIMETYPE);
            if (!mime.startsWith("audio/") && !"yes".equals(tag(reader, MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO)))
                throw new IllegalArgumentException("文档不含可识别的音频");
            String title = tag(reader, MediaMetadataRetriever.METADATA_KEY_TITLE);
            String duration = tag(reader, MediaMetadataRetriever.METADATA_KEY_DURATION);
            long ms = 0;
            try {
                if (!duration.isEmpty()) ms = Math.max(0L, Long.parseLong(duration));
            } catch (NumberFormatException ignored) {
                // Some audio containers have no reliable duration until playback.
            }
            ContentValues values = new ContentValues();
            values.put("title", title.isEmpty() ? displayName(uri) : title);
            values.put("artist", tag(reader, MediaMetadataRetriever.METADATA_KEY_ARTIST));
            values.put("album", tag(reader, MediaMetadataRetriever.METADATA_KEY_ALBUM));
            values.put("duration", ms);
            values.put("video","yes".equals(tag(reader,MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO)) && mime.startsWith("video/")?1:0);
            return values;
        } finally {
            releaseReader(reader);
        }
    }

    private boolean isMidi(Uri uri) {
        try (java.io.InputStream in = resolver.openInputStream(uri)) {
            if (in == null) return false;
            java.io.DataInputStream data = new java.io.DataInputStream(in);
            return data.readInt()==0x4d546864 && data.readInt()==6 && data.readUnsignedShort()<=1
                    && data.readUnsignedShort()>0 && data.readUnsignedShort()!=0;
        } catch (IOException ignored) { return false; }
    }
    void updateDuration(long id,int duration) {
        getWritableDatabase().execSQL("UPDATE tracks SET duration=? WHERE id=? AND midi=1",new Object[]{duration,id});
    }

    private static String tag(MediaMetadataRetriever reader, int key) {
        String value = reader.extractMetadata(key);
        return value == null ? "" : value.trim();
    }

    private String displayName(Uri uri) {
        try (Cursor c = resolver.query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst() && !c.isNull(0)) {
                String name = c.getString(0).trim();
                int dot = name.lastIndexOf('.');
                if (!name.isEmpty()) return dot > 0 ? name.substring(0, dot) : name;
            }
        } catch (IllegalArgumentException ignored) {
            // DISPLAY_NAME may be unavailable on a third-party document provider.
        }
        String segment = uri.getLastPathSegment();
        return segment == null || segment.isEmpty() ? "未命名音频" : segment;
    }

    private void releaseRead(Uri uri) {
        try {
            resolver.releasePersistableUriPermission(uri, READ);
        } catch (SecurityException ignored) {
            // The provider or user already revoked this grant.
        }
    }
    void releaseFolder(Uri tree){
        synchronized(GRANTS){
            releaseUnusedTree(getWritableDatabase(),tree);
            android.content.SharedPreferences prefs=context.getSharedPreferences("sound",0);
            if(tree.toString().equals(prefs.getString("musicTree","")) || tree.toString().equals(prefs.getString("downloadTree","")))return;
            try{resolver.releasePersistableUriPermission(tree,Intent.FLAG_GRANT_WRITE_URI_PERMISSION);}
            catch(SecurityException ignored){}
        }
    }
    private void releaseUnusedTree(SQLiteDatabase db,Uri tree){
        android.content.SharedPreferences options=context.getSharedPreferences("sound",0);
        if(tree.toString().equals(options.getString("musicTree","")) || tree.toString().equals(options.getString("downloadTree","")))return;
        // All descendants share the one persisted read grant returned by the picker.
        try(Cursor c=db.rawQuery("SELECT 1 FROM tracks WHERE instr(uri,?)=1 LIMIT 1",
                new String[]{tree.toString()+"/document/"})){
            if(!c.moveToFirst())releaseRead(tree);
        }
    }

    public void remove(long id) {
        synchronized (GRANTS) {
            SQLiteDatabase db = getWritableDatabase();
            String[] args = {Long.toString(id)};
            Uri uri;
            try (Cursor c = db.rawQuery("SELECT uri FROM tracks WHERE id=?", args)) {
                if (!c.moveToFirst()) return;
                uri = Uri.parse(c.getString(0));
            }
            if(db.delete("tracks","id=?",args)==1){
                if("file".equals(uri.getScheme()))return;
                if(DocumentsContract.isTreeUri(uri))releaseUnusedTree(db,grant(uri));
                else releaseRead(uri);
            }
        }
    }

    public void toggleFavorite(long id) {
        getWritableDatabase().execSQL("UPDATE tracks SET favorite=1-favorite WHERE id=?", new Object[]{id});
    }

    void increment(long id,boolean online,ListenList list){
        SQLiteDatabase db=getWritableDatabase();
        db.beginTransaction();
        try{
            db.execSQL("UPDATE "+(online?"cloud_tracks":"tracks")+" SET plays=plays+1 WHERE id=?",new Object[]{id});
            if(list!=null)db.execSQL("UPDATE listened_lists SET plays=plays+1 WHERE source=? AND list_id=?",new Object[]{list.source,list.id});
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    public long played(long id) {
        long when=System.currentTimeMillis();
        getWritableDatabase().execSQL("UPDATE tracks SET last_played=? WHERE id=?", new Object[]{when, id});
        return when;
    }

    public void setLyrics(long id, byte[] data) {
        if (data != null && data.length > MAX_LYRICS_BYTES)
            throw new IllegalArgumentException("歌词文件不能超过4MiB");
        ContentValues value = new ContentValues();
        value.put("lyrics", data);
        if (getWritableDatabase().update("tracks", value, "id=?", new String[]{Long.toString(id)}) != 1)
            throw new IllegalArgumentException("歌曲已移除");
    }

    public byte[] lyrics(long id) {
        // A valid desktop LRC can exceed Android's CursorWindow. Read it in bounded slices.
        final int chunk = 512 * 1024;
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        SQLiteDatabase db = getReadableDatabase();
        while (out.size() < MAX_LYRICS_BYTES) {
            String[] args = {Integer.toString(out.size() + 1), Integer.toString(chunk), Long.toString(id)};
            try (Cursor c = db.rawQuery("SELECT substr(lyrics,?,?) FROM tracks WHERE id=?", args)) {
                if (!c.moveToFirst() || c.isNull(0)) break;
                byte[] bytes = c.getBlob(0);
                out.write(bytes, 0, bytes.length);
                if (bytes.length < chunk) break;
            }
        }
        return out.toByteArray();
    }

    private static void releaseReader(MediaMetadataRetriever reader) {
        // close() was introduced after API 26.
        try {
            reader.release();
        } catch (IOException ignored) {
            // There is no remaining use for the retriever.
        }
    }

    public static Bitmap cover(Context context, Uri uri, int size) {
        if (uri == null || size <= 0) return null;
        try {
            byte[] image;
            MediaMetadataRetriever reader = new MediaMetadataRetriever();
            try {
                reader.setDataSource(context, uri);
                image = reader.getEmbeddedPicture();
                if((image==null || image.length==0) && "yes".equals(tag(reader,MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO))){
                    int w=Integer.parseInt(tag(reader,MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH));
                    int h=Integer.parseInt(tag(reader,MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT));
                    if(w>0 && h>0){
                        double scale=Math.min(1,Math.min(size,1024)/(double)Math.max(w,h));
                        return reader.getScaledFrameAtTime(0,MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                                Math.max(1,(int)(w*scale)),Math.max(1,(int)(h*scale)));
                    }
                }
            } finally {
                releaseReader(reader);
            }
            if (image == null || image.length == 0) return null;
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(image, 0, image.length, bounds);
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;
            int longest = Math.max(bounds.outWidth, bounds.outHeight);
            int target = Math.min(size, 1024);
            bounds.inJustDecodeBounds = false;
            bounds.inSampleSize = 1;
            while (longest / bounds.inSampleSize >= 2 * target) bounds.inSampleSize *= 2;
            return BitmapFactory.decodeByteArray(image, 0, image.length, bounds);
        } catch (RuntimeException | OutOfMemoryError unreadable) {
            // Missing grants and invalid artwork both use the default cover.
            return null;
        }
    }
}
