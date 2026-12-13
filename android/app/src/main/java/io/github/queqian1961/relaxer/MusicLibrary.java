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

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Local SAF document references. All calls, including cover extraction, run off the UI thread. */
public final class MusicLibrary extends SQLiteOpenHelper {
    public static final int MAX_LYRICS_BYTES = 4 * 1024 * 1024;
    private static final int READ = Intent.FLAG_GRANT_READ_URI_PERMISSION;
    // A recreated activity may briefly overlap the previous one's worker.
    private static final Object GRANTS = new Object();
    private final Context context;
    private final ContentResolver resolver;

    public MusicLibrary(Context context) {
        super(context.getApplicationContext(), "relaxer.db", null, 3);
        this.context = context.getApplicationContext();
        this.resolver = this.context.getContentResolver();
    }

    @Override public void onConfigure(SQLiteDatabase db){db.setForeignKeyConstraintsEnabled(true);}
    @Override public void onCreate(SQLiteDatabase db) {
        // Never reuse IDs retained by the player after the last song was removed.
        db.execSQL("CREATE TABLE tracks (id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "uri TEXT NOT NULL UNIQUE, title TEXT NOT NULL, artist TEXT NOT NULL,"
                + "album TEXT NOT NULL, duration INTEGER NOT NULL, favorite INTEGER NOT NULL DEFAULT 0,"
                + "last_played INTEGER NOT NULL DEFAULT 0, lyrics BLOB, midi INTEGER NOT NULL DEFAULT 0)");
        createPlaylists(db);
    }

    @Override public void onUpgrade(SQLiteDatabase db, int from, int to) {
        if (from < 2) db.execSQL("ALTER TABLE tracks ADD COLUMN midi INTEGER NOT NULL DEFAULT 0");
        if (from < 3) createPlaylists(db);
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
        try(Cursor c=getReadableDatabase().rawQuery("SELECT p.id,p.name,m.track FROM playlists p "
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
                        "INSERT OR IGNORE INTO members(playlist,track) SELECT ?,id FROM tracks WHERE id=?")){
                    add.bindLong(1,id);
                    for(long track:songs){add.bindLong(2,track);add.executeInsert();}
                }
            }
            db.setTransactionSuccessful();
            return id;
        }finally{db.endTransaction();}
    }
    void deletePlaylist(long id){
        if(id>0)getWritableDatabase().delete("playlists","id=?",new String[]{Long.toString(id)});
    }

    public List<Track> all() {
        List<Track> tracks = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT id,uri,title,artist,album,duration,favorite,last_played,midi FROM tracks ORDER BY id", null)) {
            while (c.moveToNext()) {
                tracks.add(new Track(c.getLong(0), Uri.parse(c.getString(1)), c.getString(2),
                        c.getString(3), c.getString(4), c.getLong(5), c.getInt(6) != 0, c.getLong(7), c.getInt(8) != 0));
            }
        }
        return tracks;
    }

    public long add(Uri uri) {
        if (uri == null || !ContentResolver.SCHEME_CONTENT.equals(uri.getScheme()))
            throw new IllegalArgumentException("请选择可持续访问的音频文档");
        synchronized (GRANTS) {
            SQLiteDatabase db = getWritableDatabase();
            String key = uri.toString();
            try (Cursor c = db.rawQuery("SELECT id FROM tracks WHERE uri=?", new String[]{key})) {
                if (c.moveToFirst()) {
                    // Re-selecting a document can renew a revoked grant without losing favorites.
                    resolver.takePersistableUriPermission(uri, READ);
                    return c.getLong(0);
                }
            }
            // Read with the picker's temporary grant before requesting long-term access.
            ContentValues track = metadata(uri);
            track.put("uri", key);
            resolver.takePersistableUriPermission(uri, READ);
            try {
                return db.insertOrThrow("tracks", null, track);
            } catch (RuntimeException failure) {
                releaseRead(uri);
                throw failure;
            }
        }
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

    public void remove(long id) {
        synchronized (GRANTS) {
            SQLiteDatabase db = getWritableDatabase();
            String[] args = {Long.toString(id)};
            Uri uri;
            try (Cursor c = db.rawQuery("SELECT uri FROM tracks WHERE id=?", args)) {
                if (!c.moveToFirst()) return;
                uri = Uri.parse(c.getString(0));
            }
            if (db.delete("tracks", "id=?", args) == 1) releaseRead(uri);
        }
    }

    public void toggleFavorite(long id) {
        getWritableDatabase().execSQL("UPDATE tracks SET favorite=1-favorite WHERE id=?", new Object[]{id});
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
