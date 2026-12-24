package io.github.queqian1961.relaxer;

import android.app.*;
import android.content.*;
import android.graphics.Bitmap;
import android.media.*;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.net.Uri;
import android.os.*;
import android.widget.Toast;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.*;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/** Single owner of the player and queue. Only the main looper changes transport state. */
public final class PlayerService extends Service {
    static final String[] MODES = {"顺序播放", "列表循环", "单曲循环", "随机播放"};
    private static final int NOTIFICATION = 7;
    private static final String CHANNEL = "playback";
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final ExecutorService details = Executors.newFixedThreadPool(2);
    private final ExecutorService playbackNet = Executors.newFixedThreadPool(2);
    private final PlaybackRecovery recovery = new PlaybackRecovery();
    private Runnable streamDeadline;
    private final ExecutorService synth = Executors.newSingleThreadExecutor();
    private Future<?> artRequest, lyricsRequest, streamRequest;
    private int direction=1;
    private MidiRenderer rendering;
    private final ToneControl tone = new ToneControl();
    private java.util.function.Consumer<String> tips;
    private long sleepUntil;
    private boolean stopAfterSong;
    private final AlarmManager.OnAlarmListener deadline=this::checkDeadline;
    private final Runnable sleep = () -> {
        cancelDeadline();
        sleepUntil=0;
        stopAfterSong=false;
        pause(false);
        message("已按定时设置暂停播放");
    };
    long libraryVersion;
    private final Map<Long, Track> tracks = new LinkedHashMap<>();
    private List<Playlist> lists=Collections.emptyList();
    private final Map<Long, Track> online = new HashMap<>();
    private final Map<Long, Quality.Source> streams = new HashMap<>();
    private PlaybackCache.Stream audioStream;
    private File playingCache;
    private int streamLevel=-1;
    private boolean nativeRetry;
    private long resolvedAt;
    private boolean durableMix, transientQueue, initialSeek;
    private long confirmedOnlineId;
    private final PlayQueue queue = new PlayQueue();
    private MusicLibrary db;
    private SharedPreferences prefs;
    private AudioManager audio;
    private AudioFocusRequest focus;
    private MediaSession session;
    private MediaPlayer player;
    private AppleSession apple;
    private boolean ready, destroyed, prepared, wantsPlay, playing, resumeOnGain, foreground;
    private int pendingMs;
    private Runnable listener;
    private Bitmap cover;
    private Lyrics lyrics = Lyrics.parse(new byte[0]);
    private final LocalBinder binder = new LocalBinder();
    final class LocalBinder extends Binder {
        PlayerService service() { return PlayerService.this; }
    }

    @Override public IBinder onBind(Intent intent) { return binder; }
    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ready) {
            String action = intent.getAction();
            if ("toggle".equals(action)) toggle();
            if ("next".equals(action)) advance(true);
            if ("previous".equals(action)) previous();
            if ("stop".equals(action)) stopPlayback();
        }
        return START_NOT_STICKY;
    }

    private final BroadcastReceiver noisy = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (AudioManager.ACTION_AUDIO_BECOMING_NOISY.equals(intent.getAction())) pause(false);
        }
    };
    private final AudioAttributes attrs = new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build();

    @Override public void onCreate() {
        super.onCreate();
        AppleMusic.init(this);
        if(AppleMusic.catalog==null)AppleMusic.catalog=new AppleCatalog(this);
        downloads=new DownloadLedger(this);
        MusicAccount.init(this);
        PlaybackCache.trim(this);
        db = new MusicLibrary(this);
        prefs = getSharedPreferences("transport", MODE_PRIVATE);
        // Earlier builds kept a separate seek point for every BV. Keep only the active transport.
        if(!getSharedPreferences("video_progress",MODE_PRIVATE).getAll().isEmpty())deleteSharedPreferences("video_progress");
        if(!sound().getBoolean("remember",true))clearPosition();
        else if(prefs.contains("online_resume"))prefs.edit().remove("position").remove("mix_position").apply();
        else prefs.edit().remove(prefs.getBoolean("resume_mixed",false)?"position":"mix_position").apply();
        audio = getSystemService(AudioManager.class);
        focus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(attrs).setWillPauseWhenDucked(true)
                .setOnAudioFocusChangeListener(change -> {
                    if (change == AudioManager.AUDIOFOCUS_GAIN) {
                        if (resumeOnGain) resume();
                    } else if (change == AudioManager.AUDIOFOCUS_LOSS) pause(false);
                    else if (wantsPlay || playing) pause(true);
                }, main).build();
        IntentFilter filter = new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(noisy, filter, RECEIVER_NOT_EXPORTED);
        else registerReceiver(noisy, filter);
        getSystemService(NotificationManager.class).createNotificationChannel(
                new NotificationChannel(CHANNEL, "音乐播放", NotificationManager.IMPORTANCE_LOW));
        session = new MediaSession(this, "Relaxer");
        session.setSessionActivity(openApp());
        session.setCallback(new MediaSession.Callback() {
            @Override public void onPlay() { resume(); }
            @Override public void onPause() { userPause(); }
            @Override public void onSkipToNext() { advance(true); }
            @Override public void onSkipToPrevious() { previous(); }
            @Override public void onSeekTo(long ms) { seek((int) Math.min(ms, Integer.MAX_VALUE)); }
            @Override public void onStop() { stopPlayback(); }
        });
        refresh(() -> {
            if (!restoreOnline() && !restoreMixed()) restoreLocal(savedIds("queue"));
            ready = true;
            readDetails();
        });
    }
    private void restoreLocal(List<Long> ids) {
        durableMix = transientQueue = false;
        restoreQueue(ids, "");
    }
    private boolean restoreOnline() {
        if (!sound().getBoolean("remember",true)) return false;
        String snapshot = prefs.getString("online_resume", "");
        if (snapshot.isEmpty()) return false;
        try {
            JSONObject info = new JSONObject(snapshot);
            MusicPlatform platform = MusicPlatform.valueOf(info.getString("platform"));
            long song = info.getLong("song");
            if (song <= 0) throw new JSONException("Invalid track identifier");
            Track item = new Track(platform, song, info.getString("title"), info.optString("artist"),
                    info.optString("album"), Math.max(0,info.optLong("duration")), "",
                    info.optString("mid"), info.optString("media"), info.optInt("kind"));
            item.previewStartMs=Math.max(0,info.optLong("previewStart"));
            item=savedCloud.getOrDefault(item.id,item);
            if(info.has("origin"))origins.put(item.id,ListenList.read(info.getJSONObject("origin")));
            online.put(item.id, item);
            queue.setMode(info.optInt("mode", PlayQueue.LIST_LOOP));
            queue.set(Collections.singletonList(item.id), item.id);
            durableMix = false;
            transientQueue = true;
            confirmedOnlineId = item.id;
            pendingMs = Math.max(0, info.optInt("position"));
            return true;
        } catch (JSONException | IllegalArgumentException invalid) {
            prefs.edit().remove("online_resume").apply();
            return false;
        }
    }
    private boolean restoreMixed() {
        if (!prefs.getBoolean("resume_mixed", false)) return false;
        List<Long> ids = savedIds("mix_queue", true);
        if (ids.isEmpty()) {
            prefs.edit().remove("resume_mixed").apply();
            return false;
        }
        durableMix = true;
        transientQueue = false;
        for (long id : ids) {
            Track track = savedCloud.get(id);
            if (track != null) online.put(id, track);
        }
        restoreQueue(ids, "mix_");
        return true;
    }
    private void restoreQueue(List<Long> ids, String prefix) {
        long id = prefs.getLong(prefix+"current", 0);
        queue.setMode(prefs.getInt(prefix+"mode", PlayQueue.LIST_LOOP));
        ListenList.restore(origins,prefs.getString(prefix+"origins","[]"));
        queue.set(ids, id);
        queue.restorePriority(savedIds(prefix+"priority", durableMix));
        pendingMs = id != 0 && queue.current() == id && sound().getBoolean("remember", true)
                ? Math.max(0, prefs.getInt(prefix+"position", 0)) : 0;
    }
    boolean canReturnLocal(){return !online.isEmpty() && !savedIds("queue").isEmpty();}
    void signedOut(MusicPlatform platform){
        PlaybackCache.clear(this,platform);
        try {
            String snapshot = prefs.getString("online_resume", "");
            if(!snapshot.isEmpty() && platform.name().equals(new JSONObject(snapshot).optString("platform")))
                prefs.edit().remove("online_resume").apply();
        } catch (JSONException invalid) {prefs.edit().remove("online_resume").apply();}
        Track track=current();
        streams.clear();
        if(track==null || track.platform!=platform)return;
        confirmedOnlineId = 0;
        stopPlayback();releasePlayer();
        online.clear();streams.clear();
        restoreLocal(savedIds("queue"));
        pendingMs=0;
        persistQueued();
        recovery.begin(false);
        save(true);
        readDetails();publish();
    }
    void returnLocal(){
        if(online.isEmpty())return;
        List<Long> ids=savedIds("queue");
        if(ids.isEmpty()){message("原来的本地歌曲已移除");return;}
        save(true);
        releasePlayer();
        online.clear();streams.clear();
        restoreLocal(ids);
        pendingMs=0;
        persistQueued();
        recovery.begin(false);
        save(true);
        direction=-1;
        readDetails();
        resume();
    }
    private final Set<Long> saving=new HashSet<>();
    private final ExecutorService transfers=Executors.newSingleThreadExecutor();
    private DownloadLedger downloads;
    private int downloadVersion;
    private void downloadChanged(){if(!destroyed){downloadVersion++;changed();}}
    int downloadVersion(){return downloadVersion;}
    DownloadLedger.Entry downloadEntry(Track track){return track==null?null:downloads.find(track.id);}
    List<DownloadLedger.Entry> downloads(){return downloads.all();}
    DownloadLedger.State downloadState(Track track){
        DownloadLedger.Entry e=downloads.find(track.id);
        return e==null?null:e.state;
    }
    void cancelDownload(DownloadLedger.Entry e){
        if(downloads.cancel(e))downloadChanged();
        else message("文件正在保存或任务已结束");
    }
    void download(Track track){
        if(track==null||track.cloudId<=0||track.platform==MusicPlatform.QISHUI||track.platform==MusicPlatform.APPLE)return;
        DownloadLedger.Entry e=downloads.queue(track);
        if(e==null){
            DownloadLedger.Entry prior=downloads.find(track.id);
            if(prior!=null&&prior.state==DownloadLedger.State.COMPLETE){
                transfers.execute(()->{
                    boolean exists=DownloadLedger.exists(this,prior.uri);
                    main.post(()->{
                        if(destroyed)return;
                        if(exists)message("已下载，可在下载记录查看");
                        else{downloads.missing(prior);download(track);}
                    });
                });
            }else message("已在下载队列中");
            return;
        }
        downloadChanged();
        startDownload(e,false);
    }
    void downloadBatch(List<Track> songs){
        List<DownloadLedger.Entry> added=downloads.queueBatch(songs);
        if(!added.isEmpty())downloadChanged();
        for(DownloadLedger.Entry e:added)startDownload(e,true);
        int skipped=songs.size()-added.size();
        message("加入下载队列 "+added.size()+" 首"+(skipped>0?"，跳过 "+skipped+" 首":""));
    }
    private void startDownload(DownloadLedger.Entry e,boolean batch){
        Track track=e.track;
        transfers.execute(()->{
            if(!downloads.start(e))return;
            main.post(this::downloadChanged);
            MusicFiles.Published file=null;
            String failure=null;
            try(MusicLibrary writer=new MusicLibrary(this)){
                final long[] lastUi={-1000};
                file=MusicFiles.publish(this,track,false,writer,()->{
                    downloads.commit(e);
                    main.post(this::downloadChanged);
                },(received,total,verifying)->{
                    if(e.state!=DownloadLedger.State.RUNNING)return;
                    DownloadLedger.Entry.Progress old=e.progress;
                    e.progress=new DownloadLedger.Entry.Progress(received,total,verifying);
                    long now=android.os.SystemClock.elapsedRealtime();
                    if(old.verifying!=verifying||old.total!=total||now-lastUi[0]>=100){
                        lastUi[0]=now;main.post(this::downloadChanged);
                    }
                });
            }catch(CloudMusic.StreamError refused){failure=refused.getMessage();}
            catch(Exception error){failure="未完成，请检查歌曲权限、网络和存储空间";}
            downloads.finish(e,file==null?null:file.uri,failure);
            MusicFiles.Published result=file;
            main.post(()->{
                downloadChanged();
                if(destroyed||e.state==DownloadLedger.State.CANCELED)return;
                if(batch){
                    if(result!=null && result.imported)refresh(null);
                }else if(result==null)message(e.detail);
                else if(result.imported)refresh(()->message("下载完成，已加入本地音乐"));
                else message("下载完成，未自动导入");
            });
        });
    }
    void convert(Track track,boolean wav){saveMusic(track,wav);}
    private void saveMusic(Track track,boolean wav){
        if(!saving.add(track.id)){message("该歌曲已在处理中");return;}
        boolean online=track.cloudId>0;
        message(online?"正在下载…":"正在转换，原文件会保留…");
        transfers.submit(()->{
            String failure=null;
            boolean registered=false;
            try(MusicLibrary writer=new MusicLibrary(this)){
                registered=MusicFiles.save(this,track,wav,writer);
            }catch(CloudMusic.StreamError error){failure=error.getMessage();}
            catch(Exception error){failure=online?"下载未完成，请检查歌曲权限、网络和存储空间":"转换未完成，请检查音频格式和可用空间";}
            boolean added=registered;
            String result=failure;
            main.post(()->{
                saving.remove(track.id);
                if(destroyed)return;
                if(result!=null)message(result);
                else if(!added)message("已保存到下载目录，未自动导入");
                else refresh(()->message(online?"下载完成，已加入本地音乐":"转换完成，已加入本地音乐"));
            });
        });
    }
    boolean running(){return playing;}
    private boolean buffering;
    private long audioStarted,bufferSince,videoAfter;
    boolean yieldVideo(){
        return buffering && SystemClock.elapsedRealtime()-bufferSince>=600;
    }
    private void audioBuffering(boolean active){
        if(buffering==active)return;
        long now=SystemClock.elapsedRealtime();
        if(active)bufferSince=now;
        else if(now-bufferSince>=600)videoAfter=now+1200;
        buffering=active;
    }
    // The optional picture can read the transport, never start or stall it.
    boolean pictureReady(){
        long now=SystemClock.elapsedRealtime();
        return prepared && !initialSeek && counted && !buffering && now>=videoAfter &&
                (!playing || now-audioStarted>=180);
    }
    void qualityChanged(){streams.clear();resolvedAt=0;}
    private void clearPosition(){
        prefs.edit().remove("position").remove("mix_position").remove("online_resume").apply();
    }
    void updateRemember(){
        if(!sound().getBoolean("remember",true))clearPosition();
        else save(false);
    }
    int trackDirection(){return direction;}

    void listen(Runnable callback) { listener = callback; }
    void feedback(java.util.function.Consumer<String> listener){tips=listener;}
    private SharedPreferences sound(){return getSharedPreferences("sound",0);}
    void applyTone(){tone.apply(player!=null && prepared?player.getAudioSessionId():0,sound());}
    String toneStatus(){return tone.status;}
    private void cancelDeadline(){
        main.removeCallbacks(sleep);
        if(sleepUntil!=0)getSystemService(AlarmManager.class).cancel(deadline);
    }
    private boolean checkDeadline(){
        if(destroyed || sleepUntil==0 || SystemClock.elapsedRealtime()<sleepUntil)return false;
        sleep.run();
        return true;
    }
    void setTimer(int minutes){
        cancelDeadline();
        stopAfterSong=minutes<0;
        sleepUntil=minutes>0?SystemClock.elapsedRealtime()+minutes*60000L:0;
        if(minutes>0){
            // Handler time excludes deep sleep. Also check elapsed time when the device wakes.
            main.postDelayed(sleep,minutes*60000L);
            getSystemService(AlarmManager.class).set(AlarmManager.ELAPSED_REALTIME,sleepUntil,
                    "Relaxer sleep",deadline,main);
        }
        changed();
    }
    String timerText(){
        if(stopAfterSong)return "本曲结束后暂停";
        if(sleepUntil==0)return "未开启";
        long seconds=Math.max(0,(sleepUntil-SystemClock.elapsedRealtime()+999)/1000);
        return String.format(Locale.ROOT,"%d:%02d 后暂停",seconds/60,seconds%60);
    }
    boolean ready() { return ready; }
    Collection<Track> library() { return Collections.unmodifiableCollection(tracks.values()); }
    private boolean counted,finishedTrack;
    private Quality.Source playingSource;
    private boolean preview;
    private int clipBase,clipLength,lyricOffset;
    // Checkpoints always refer to the original song. The next authorization can
    // return a different clip, a full stream, or a downloaded copy.
    private int originalPosition(int relative){
        return (int)Math.min(Integer.MAX_VALUE,(long)Math.max(0,relative)+lyricOffset);
    }
    boolean preview(){return preview;}
    String currentQuality(){
        if(apple!=null && prepared)return "Apple Music · MusicKit";
        Track t=current();
        if(t==null || t.platform==null || playingSource==null)return "";
        int level=playingSource.reportedLevel,rate=playingSource.kbps;
        AudioProfile profile=Quality.profile(t.platform);
        String text=preview?UiText.t("试听"):level<0 || level>=profile.titles.length?"":
                rate>0?UiText.t(profile.titles[level]):Quality.label(t.platform,level);
        if(rate>0)text+=(text.isEmpty()?"":" · ")+rate+" kbps";
        return text.isEmpty()?"":t.platform.title+" · "+text;
    }
    int lyricOffset(){return lyricOffset;}
    private final Runnable clipEnd=new Runnable(){
        @Override public void run(){
            if(!preview || !playing || !prepared || !wantsPlay || initialSeek)return;
            int left=clipLength-(player.getCurrentPosition()-clipBase);
            if(left>0){main.postDelayed(this,Math.min(left,300));return;}
            player.pause();
            completed(player);
        }
    };
    private void scheduleClipEnd(){
        main.removeCallbacks(clipEnd);
        if(preview && playing && clipLength>0 && clipBase+clipLength<player.getDuration())
            main.postDelayed(clipEnd,Math.max(1,Math.min(300,clipLength-position())));
    }
    private void completed(MediaPlayer mp){
        if(player!=mp || !wantsPlay || finishedTrack)return;
        main.removeCallbacks(clipEnd);
        sample(true);
        finishedTrack=true;playing=false;
        save(false);
        if(stopAfterSong){sleep.run();seek(0);}
        else advance(false);
    }
    private final ListeningSession listening=new ListeningSession();
    private List<Track> resolvedParts=Collections.emptyList();
    List<Track> partsFor(Track video){
        return !resolvedParts.isEmpty() && resolvedParts.get(0).mid.equals(video.mid)
                ?resolvedParts:Collections.emptyList();
    }
    private Track playingTrack;
    private int partRequest;
    private boolean resolvingParts;
    private float volume=1;
    private Runnable fade;
    private final Map<String,List<Track>> byCredit=new HashMap<>();
    private static String creditKey(Track t){
        return (t.title.trim()+"\n"+t.artist.trim()).toLowerCase(Locale.ROOT);
    }
    Track match(Track song){
        if(song.cloudId==0)return song;
        Track known=savedCloud.get(song.id);
        if(known!=null && tracks.containsKey(known.sourceId))return tracks.get(known.sourceId);
        if(song.isBili() || song.duration<=0 || song.artist.isEmpty() || song.artist.equals("未知歌手"))return null;
        List<Track> candidates=byCredit.get(creditKey(song));
        Track found=null;
        if(candidates!=null)for(Track t:candidates){
            if(t.duration<=0 || Math.abs(t.duration-song.duration)>2000 || t.midi)continue;
            if(!song.album.isEmpty() && !t.album.isEmpty() && !song.album.equalsIgnoreCase(t.album))continue;
            if(found!=null)return null;
            found=t;
        }
        return found;
    }
    Track origin(Track t){return t.cloudId==0 && t.sourceId>0?savedCloud.get(t.sourceId):t;}
    void rememberArtwork(Track t,String url){
        background(()->{db.repairArtwork(t,url);downloads.repairArtwork(t.id,url);});
    }
    Track coverSource(Track item){
        Track source=origin(item);
        if(source==null)return item;
        if(source.cloudId>0 && source.artworkUrl.isEmpty()){
            Track available=online.get(source.id);
            if(available!=null&&!available.artworkUrl.isEmpty())return available;
            Track saved=savedCloud.get(source.id);
            if(saved!=null&&(!saved.artworkUrl.isEmpty() || !saved.cachedThumbnail.isEmpty()))return saved;
        }
        return source;
    }
    // Hiding a recent entry must not erase listening statistics or its saved cloud row.
    private String recentKey(Track t){return t.id+":"+t.lastPlayed;}
    void hideRecent(List<Track> songs){
        Set<String> hidden=new HashSet<>(sound().getStringSet("hiddenRecent",Collections.emptySet()));
        Set<String> existing=new HashSet<>();
        for(Track t:listeningHistory())existing.add(recentKey(t));
        hidden.retainAll(existing);
        for(Track t:songs)hidden.add(recentKey(t));
        sound().edit().putStringSet("hiddenRecent",hidden).apply();
        libraryVersion++;changed();
    }
    Collection<Track> history(){
        Collection<Track> result=listeningHistory();
        Set<String> hidden=sound().getStringSet("hiddenRecent",Collections.emptySet());
        if(!hidden.isEmpty())result.removeIf(t->hidden.contains(recentKey(t)));
        return result;
    }
    Collection<Track> listeningHistory(){
        List<Track> result=new ArrayList<>();
        for(Track t:tracks.values())if(t.lastPlayed>0)result.add(t);
        for(Track t:savedCloud.values())if(t.lastPlayed>0)result.add(t);
        result.sort((x,y)->Long.compare(y.lastPlayed,x.lastPlayed));
        return result;
    }
    boolean liked(Track t){Track item=local(t.id);return item!=null && item.favorite;}
    private Map<Long,Track> savedCloud=Collections.emptyMap();
    Track local(long id){return tracks.containsKey(id)?tracks.get(id):savedCloud.get(id);}
    void importPlaylistTransfer(PlaylistTransfer list){
        background(()->{
            try{
                String title=db.importPlaylistTransfer(list);
                List<Playlist> result=db.playlists();
                Map<Long,Track> cloud=db.savedCloud();
                main.post(()->{
                    if(destroyed)return;
                    lists=result;savedCloud=cloud;libraryVersion++;
                    changed();message("已导入《"+title+"》 · "+list.tracks.size()+" 首");
                });
            }catch(IllegalArgumentException invalid){main.post(()->message(invalid.getMessage()));}
            catch(android.database.sqlite.SQLiteException invalid){main.post(()->message("无法保存歌单，未完成导入"));}
        });
    }
    void appendSongs(long playlist,String name,List<Track> additions){
        List<Track> snapshot=new ArrayList<>(additions);
        updateLists(()->db.appendSongs(playlist,name,snapshot),playlist==Playlist.NONE?"已创建歌单":"已添加到歌单，重复歌曲会跳过");
    }
    List<Playlist> playlists(){return lists;}
    Playlist playlist(long id){
        if(id==Playlist.FAVORITES){
            List<Long> ids=new ArrayList<>();
            for(Track t:tracks.values())if(t.favorite)ids.add(t.id);
            for(Track t:savedCloud.values())if(t.favorite)ids.add(t.id);
            return new Playlist(id,Playlist.LIKED,ids);
        }
        for(Playlist list:lists)if(list.id==id)return list;
        return null;
    }
    void changeList(long id,String name,List<Long> songs,boolean replace,String success){
        List<Long> snapshot=songs==null?null:new ArrayList<>(songs);
        updateLists(()->{
            if(name==null && snapshot==null)db.deletePlaylist(id);
            else db.writePlaylist(id,name,snapshot,replace);
        },success);
    }
    void removeMember(long playlist,long track){
        updateLists(()->db.removeMember(playlist,track),"已从歌单移除，原曲保留");
    }
    private void updateLists(Runnable edit,String success){
        background(()->{
            try{
                edit.run();
                List<Playlist> result=db.playlists();
                Map<Long,Track> cloud=db.savedCloud();
                main.post(()->{
                    if(destroyed)return;
                    savedCloud=cloud;
                    lists=result;libraryVersion++;
                    changed();message(success);
                });
            }catch(IllegalArgumentException invalid){main.post(()->message(invalid.getMessage()));}
        });
    }
    private Track lookup(long id) { return online.containsKey(id) ? online.get(id) : tracks.get(id); }
    Track current() { return lookup(queue.current()); }
    Bitmap cover() { return cover; }
    Lyrics lyrics() { return lyrics; }
    boolean lyricRunning(){return playing && prepared && !initialSeek && wantsPlay;}
    int musicSession(){return playing && prepared && player!=null ? player.getAudioSessionId():0;}
    boolean active() { return wantsPlay; }
    // Restored queues start paused without receiving a pause command.
    boolean pausedForCover() { return !wantsPlay && !resumeOnGain && !buffering; }
    int mode() { return queue.mode(); }
    int position() {
        if(!prepared || initialSeek)return pendingMs;
        if(apple!=null)return apple.position();
        int ms=Math.max(0,player.getCurrentPosition()-clipBase);
        return clipLength>0?Math.min(ms,clipLength):ms;
    }
    int duration() {
        if(apple!=null && apple.duration()>0)return apple.duration();
        if (prepared) return clipLength>0?clipLength:Math.max(0, player.getDuration());
        return current() == null ? 0 : (int) Math.min(current().duration, Integer.MAX_VALUE);
    }
    void message(String text) {
        if (destroyed) return;
        if(tips!=null)tips.accept(text);
        else Toast.makeText(this,text,Toast.LENGTH_SHORT).show();
    }
    private void changed() { if (listener != null) listener.run(); }
    private void background(Runnable task) {
        io.execute(() -> {
            try { task.run(); }
            catch (RuntimeException ex) { main.post(() -> message("读写失败，请检查文件授权或存储空间")); }
        });
    }
    private boolean checkedPastDownloads;
    private void refresh(Runnable callback) {
        background(() -> {
            CoverStore.trim(this);
            List<Track> snapshot = db.all();
            List<Playlist> savedLists=db.playlists();
            Map<Long,Track> cloud=db.savedCloud();
            boolean verify=!checkedPastDownloads;
            checkedPastDownloads=true;
            transfers.execute(()->{
                if(verify)downloads.verify(this);
                boolean restored=false;
                for(Track local:snapshot)if(local.sourceId>0)restored|=downloads.restoreExisting(this,cloud.get(local.sourceId),local);
                if(verify){
                    try(MusicLibrary writer=new MusicLibrary(this)){
                        if(downloads.repairMissing(this,writer,snapshot))
                            main.post(()->{if(!destroyed)refresh(null);});
                    }catch(android.database.sqlite.SQLiteException unavailable){/* Retry on the next library start. */}
                }
                if(verify||restored)main.post(this::downloadChanged);
            });
            main.post(() -> {
                if (destroyed) return;
                savedCloud=cloud;
                tracks.clear();
                byCredit.clear();
                for (Track t : snapshot){
                    tracks.put(t.id,t);
                    byCredit.computeIfAbsent(creditKey(t),key->new ArrayList<>()).add(t);
                }
                lists=savedLists;
                libraryVersion++;
                if (callback != null) callback.run();
                changed();
            });
        });
    }
    void releaseFolder(Uri tree){background(()->db.releaseFolder(tree));}
    void add(List<Uri> uris,Uri folder) {
        background(() -> {
            String result=db.importMusic(uris,folder);
            main.post(() -> {
                if (destroyed) return;
                refresh(() -> message(result));
            });
        });
    }
    void setFavorite(Track track) {
        if(track.cloudId!=0){recordCloud(track,true,0);return;}
        background(() -> {
            db.toggleFavorite(track.id);
            main.post(()->{
                Track t=tracks.get(track.id);
                if(destroyed || t==null)return;
                Track updated=new Track(t.id,t.uri,t.title,t.artist,t.album,t.duration,!t.favorite,t.lastPlayed,t.midi);
                updated.sourceId=t.sourceId;updated.playCount=t.playCount;updated.video=t.video;
                tracks.put(t.id,updated);
                libraryVersion++;
                changed();
            });
        });
    }
    private void recordCloud(Track t,boolean favorite,int length){
        background(()->{
            db.onlineActivity(t,favorite,length,false);
            Map<Long,Track> cloud=db.savedCloud();
            main.post(()->{
                if(destroyed)return;
                savedCloud=cloud;libraryVersion++;changed();
            });
        });
    }
    void editSongs(List<Track> songs,MusicLibrary.Edit action,long playlist,String success){
        background(()->{
            db.editSongs(songs,action,playlist);
            refresh(()->message(success));
        });
    }
    void remove(long id){removeLocal(Collections.singleton(id));}
    void removeLocal(Set<Long> ids) {
        background(() -> {
            for(long id:ids)db.remove(id);
            List<Playlist> savedLists=db.playlists();
            main.post(() -> {
                if (destroyed) return;
                for(long id:ids){
                    Track removed=tracks.remove(id);
                    if(removed!=null){
                        List<Track> matches=byCredit.get(creditKey(removed));
                        if(matches!=null)matches.removeIf(item->item.id==id);
                    }
                    origins.remove(id);
                }
                lists=savedLists;
                libraryVersion++;
                List<Long> kept=new ArrayList<>(queue.items());
                if(kept.removeAll(ids)){
                    long old=queue.current();
                    if(ids.contains(old)){stopPlayback();releasePlayer();pendingMs=0;}
                    List<Long> priority=queue.pendingPriority();
                    queue.set(kept,old);
                    queue.restorePriority(priority);
                    if(ids.contains(old))readDetails();
                    save(true);
                }
                changed();
            });
        });
    }
    void importLyrics(long id, Uri uri) {
        background(() -> {
            try (InputStream input = getContentResolver().openInputStream(uri);
                 ByteArrayOutputStream data = new ByteArrayOutputStream()) {
                if (input == null) throw new IOException();
                byte[] buf = new byte[8192];
                int read;
                while ((read = input.read(buf)) > 0) {
                    if (data.size() + read > MusicLibrary.MAX_LYRICS_BYTES) throw new IOException();
                    data.write(buf, 0, read);
                }
                byte[] bytes = data.toByteArray();
                Lyrics parsed = Lyrics.parse(bytes);
                if (parsed.lines.isEmpty()) throw new IOException();
                for (String line : parsed.lines) if (line.indexOf(0) >= 0) throw new IOException();
                db.setLyrics(id, bytes);
                main.post(() -> {
                    if (destroyed) return;
                    if (queue.current() == id) lyrics = parsed;
                    message("歌词已关联");
                    changed();
                });
            } catch (IOException ex) {
                main.post(() -> message("请选用4MiB以内的LRC、TTML、明文逐字或文本歌词"));
            }
        });
    }
    private int artRevision;
    private boolean coverReady;
    boolean coverReady(){return coverReady;}
    private void readDetails() {
        if(artRequest!=null)artRequest.cancel(true);
        if(lyricsRequest!=null)lyricsRequest.cancel(true);
        Track t = current();
        lyrics = Lyrics.parse(new byte[0]);
        counted=false;finishedTrack=false;
        listening.reset(sound().getInt("threshold",80));
        int revision=++artRevision;
        coverReady=false;
        if(t==null){cover=null;return;}
        Track original=origin(t);
        Track art=original==null?t:original;
        cover=CoverStore.peek(art);
        List<Long> ahead=queue.upcoming(2);
        long previous=queue.neighbor(false);
        if(previous!=0 && !ahead.contains(previous))ahead.add(previous);
        List<Track> nearby=new ArrayList<>();
        for(long id:ahead){
            Track next=lookup(id);
            if(next!=null && next.id!=t.id && origin(next)!=null)nearby.add(origin(next));
        }
        boolean preview=cover==null;
        artRequest=details.submit(()->{
            Bitmap low=preview?CoverStore.load(this,art,256):null;
            if(low!=null)main.post(()->{
                if(!destroyed && revision==artRevision){cover=low;publish();}
            });
            Bitmap high=CoverStore.load(this,art,768);
            main.post(()->{
                if(destroyed || revision!=artRevision)return;
                if(high!=null)cover=high;
                coverReady=true;publish();
            });
            for(Track n:nearby)if(!Thread.currentThread().isInterrupted())CoverStore.load(this,n,256);
        });
        if(t.cloudId!=0 || original!=null && original.cloudId!=0){
            lyricsRequest=details.submit(()->{
                Lyrics parsed=CloudMusic.lyrics(art);
                main.post(()->{if(!destroyed && revision==artRevision && lyrics.lines.isEmpty()){lyrics=parsed;changed();}});
                if(sound().getBoolean("communityLyrics",false) && sound().getInt("wordMode",0)!=2){
                    Lyrics better=CloudMusic.community(art,parsed);
                    if(better!=parsed)main.post(()->{
                        if(!destroyed && revision==artRevision && lyrics==parsed && sound().getBoolean("communityLyrics",false)){
                            lyrics=better;changed();
                        }
                    });
                }
            });
            if(t.cloudId!=0)return;
        }
        background(() -> {
            Lyrics parsed = Lyrics.parse(db.lyrics(t.id));

            main.post(() -> {
                if (destroyed || queue.current() != t.id) return;
                if(!parsed.lines.isEmpty())lyrics=parsed;
                publish();
            });
        });
    }

    private final Map<Long,ListenList> origins=new HashMap<>();
    private ListenList playingList;
    void listHistory(java.util.function.Consumer<List<ListenList>> done){
        background(()->{
            List<ListenList> result=db.listHistory();
            main.post(()->{if(!destroyed)done.accept(result);});
        });
    }
    private void setOrigins(List<Long> ids,ListenList source){
        origins.clear();
        if(source!=null)for(long id:ids)origins.put(id,source);
    }
    void playCatalog(List<Track> songs,Track selected,boolean all){playCatalog(songs,selected,all,null);}
    void playCatalog(List<Track> songs,Track selected,boolean all,ListenList source){
        if(!ready || songs.isEmpty())return;
        save(true);online.clear();streams.clear();
        List<Long> ids=new ArrayList<>();
        for(Track t:songs){
            if(t.cloudId>0)online.put(t.id,t);
            ids.add(t.id);
        }
        if(all && (queue.mode()==PlayQueue.SHUFFLE || queue.mode()==PlayQueue.SINGLE_LOOP))queue.setMode(PlayQueue.LIST_LOOP);
        boolean sequence=selected.isBili() && songs.size()>1 && !selected.album.isEmpty();
        durableMix=online.size()!=ids.size() || sequence;
        transientQueue=!durableMix;confirmedOnlineId=0;
        setOrigins(ids,source);queue.set(ids,selected.id);
        if(durableMix)persistQueued();
        loadCurrent();
    }
    void playOnline(List<Track> songs, Map<Long,Quality.Source> urls, Track selected,List<Track> requested) {
        playOnline(songs,urls,selected,requested,null);
    }
    void playOnline(List<Track> songs,Map<Long,Quality.Source> urls,Track selected,List<Track> requested,ListenList source){
        if (!ready || (!urls.containsKey(selected.cloudId) && match(selected)==null) || !songs.contains(selected)) return;
        save(true);
        online.clear();
        streams.clear();
        durableMix = false;
        transientQueue = true;
        confirmedOnlineId = 0;
        List<Long> ids = new ArrayList<>();
        for (Track t : songs) {
            Quality.Source url = urls.get(t.cloudId);
            if (url == null && requested.contains(t) && match(t)==null) continue;
            online.put(t.id, t);
            if(url!=null)streams.put(t.id, url);
            ids.add(t.id);
        }
        resolvedAt = SystemClock.elapsedRealtime();
        setOrigins(ids,source);queue.set(ids, selected.id);
        loadCurrent();
    }
    void play(List<Long> ids,long id){play(ids,id,null);}
    void play(List<Long> ids,long id,Playlist source){
        if (local(id)==null) return;
        save(true);
        online.clear();
        streams.clear();
        List<Long> valid = new ArrayList<>();
        for(long key:ids){
            Track item=local(key);
            if(item==null)continue;
            valid.add(key);
            if(item.cloudId>0)online.put(key,item);
        }
        durableMix = !online.isEmpty();
        transientQueue = false;
        setOrigins(valid,ListenList.local(source));queue.set(valid, id);
        persistQueued();
        loadCurrent();
    }
    void playAll(List<Long> ids){playAll(ids,null);}
    void playAll(List<Long> ids,Playlist source){
        if (ids.isEmpty() || local(ids.get(0))==null) return;
        if (queue.mode() == PlayQueue.SHUFFLE || queue.mode() == PlayQueue.SINGLE_LOOP)
            queue.setMode(PlayQueue.LIST_LOOP);
        play(ids, ids.get(0),source);
    }
    void shuffleLibrary() {
        if (tracks.isEmpty()) return;
        List<Long> ids = new ArrayList<>(tracks.keySet());
        int exclude = ids.size() > 1 ? ids.indexOf(queue.current()) : -1;
        int start = new Random().nextInt(ids.size() - (exclude >= 0 ? 1 : 0));
        if (exclude >= 0 && start >= exclude) start++;
        queue.setMode(PlayQueue.SHUFFLE);
        play(ids, ids.get(start));
    }
    void enqueueSongs(List<Track> songs,boolean next){enqueueSongs(songs,next,null);}
    void enqueueSongs(List<Track> songs,boolean next,ListenList source){
        if(!ready || songs.isEmpty())return;
        boolean empty=current()==null;
        List<Long> ids=new ArrayList<>();
        for(Track t:songs)if(t.id!=queue.current() && (t.cloudId>0 || tracks.containsKey(t.id)))ids.add(t.id);
        if(ids.isEmpty()){message("当前正在播放这首歌");return;}
        save(true);
        if(!queue.enqueue(ids,next))return;
        for(long id:ids)if(source!=null)origins.put(id,source);else origins.remove(id);
        for(Track t:songs)if(t.cloudId>0)online.putIfAbsent(t.id,t);
        transientQueue=false;durableMix=!online.isEmpty();
        persistQueued();
        if(empty)readDetails();
        save(true);changed();
        message((next?"已安排下一首播放":"已加入队尾")+" · "+ids.size()+" 首");
    }
    private void persistQueued(){
        List<Track> snapshot=new ArrayList<>();
        if(durableMix)for(long key:queue.items())if(online.containsKey(key))snapshot.add(online.get(key));
        background(()->db.queueSnapshot(snapshot));
    }
    void enqueue(long id, boolean next) {
        Track song=lookup(id);
        if(song==null)song=savedCloud.get(id);
        if(song!=null)enqueueSongs(Collections.singletonList(song),next);
    }
    void cycleMode() {
        queue.setMode((queue.mode() + 1) % MODES.length);
        save(false);
        changed();
        message(MODES[queue.mode()]);
    }
    List<Track> catalogQueue(Track t){
        if(current()==null || !t.isBili() || current().id!=t.id)return Collections.emptyList();
        List<Track> result=new ArrayList<>();
        for(long id:queue.items()){
            Track entry=lookup(id);
            if(entry!=null)result.add(entry);
        }
        return result;
    }
    Track neighbor(boolean forward){
        long id=queue.neighbor(forward);
        return id==0 || id==queue.current()?null:lookup(id);
    }
    List<Long> queueItems() { return queue.items(); }
    List<Track> upcoming() {
        List<Track> list = new ArrayList<>();
        for (long id : queue.pendingIds()) if (lookup(id) != null) list.add(lookup(id));
        return list;
    }
    void removeUpcoming(Collection<Long> ids) {
        if (queue.removeUpcoming(ids)==0) return;
        for(long id:ids)if(!queue.items().contains(id)){online.remove(id);streams.remove(id);}
        if(durableMix){
            persistQueued();
            if(online.isEmpty())durableMix=false;
        }
        save(true);
        changed();
    }
    void jump(long id) {
        if (queue.jumpTo(id)) loadCurrent();
        else message("队列有变化，请重新选择");
    }
    void advance(boolean manual) {
        if (queue.next(manual) != 0) { recovery.begin(!manual); openCurrent(1); }
        else {
            pause(false);
            seek(0);
            if (manual) message("已到队尾");
        }
    }
    void previous() { if (queue.previous() != 0) loadCurrent(-1); }
    private void loadCurrent(){loadCurrent(1);}
    private void loadCurrent(int step) {
        recovery.begin(false);
        openCurrent(step);
    }
    private void openCurrent(int step) {
        direction=step;
        releasePlayer();
        // A queue navigation is a new play. Only restoreQueue/restoreOnline can resume on launch.
        pendingMs=0;
        confirmedOnlineId=0;
        // A transient request may take seconds or fail. Don't resurrect the skipped
        // track in the meantime. Keep the fallback queue but discard its playhead.
        if(transientQueue)clearPosition();
        readDetails();
        save(true);
        resume();
    }
    void toggle() { if (wantsPlay) userPause(); else resume(); }
    private void userPause(){
        if(!playing || !sound().getBoolean("playbackFade",false)){pause(false);return;}
        wantsPlay=false;publish();
        ramp(0,()->pause(false));
    }
    private void cancelFade(){
        if(fade!=null)main.removeCallbacks(fade);
        fade=null;
    }
    private void level(float value){
        volume=value;
        if(apple!=null)apple.volume(value);else if(player!=null)player.setVolume(value,value);
    }
    private void ramp(float target,Runnable done){
        cancelFade();
        long start=SystemClock.elapsedRealtime();
        float from=volume;
        fade=new Runnable(){
            public void run(){
                if(fade!=this || player==null && apple==null || !playing)return;
                float fraction=Math.min(1f,(SystemClock.elapsedRealtime()-start)/240f);
                level(from+(target-from)*fraction);
                if(fraction<1)main.postDelayed(this,16);
                else{fade=null;if(done!=null)done.run();}
            }
        };
        main.post(fade);
    }
    private void resume() {
        Track t = current();
        if (t == null || wantsPlay || checkDeadline()) return;
        resumeOnGain = false;
        main.removeCallbacks(retire);
        wantsPlay = true;
        try {
            if (!foreground) {
                startService(new Intent(this, PlayerService.class));
                startForeground(NOTIFICATION, notification());
                foreground = true;
            }
            session.setActive(true);
            if (audio.requestAudioFocus(focus) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                pause(false);
                message("暂时无法取得音频焦点");
                return;
            }
            if (prepared) { if (!initialSeek) startPrepared(); return; }
            if(apple!=null)apple.resume();else if (player == null && !resolvingParts) prepare(t);
            publish();
        } catch (RuntimeException ex) { failed(); }
    }
    private void prepare(Track t) {
        streamLevel=-1;nativeRetry=false;
        if(t.platform==MusicPlatform.APPLE && AppleSession.enabled() && match(t)==null){
            playingTrack=t;playingList=origins.get(t.id);
            try{
                apple=new AppleSession(this,t,pendingMs,new AppleSession.Listener(){
                    public void started(){
                        prepared=true;preview=false;t.preview=false;
                        if(wantsPlay)startPrepared();else apple.pause();
                    }
                    public void ended(){completed(null);}
                    public void unavailable(){
                        apple.close();apple=null;
                        if(prepared){failed("Apple Music 播放中断，请检查授权和网络");return;}
                        message("Apple Music 未能播放完整曲目，尝试公开试听");
                        pendingMs=0;prepare(t,false);
                    }
                });
                return;
            }catch(RuntimeException unavailable){message("MusicKit 不可用，尝试公开试听");}
        }
        if(!t.isBili() || !t.mediaMid.isEmpty()){prepare(t,false);return;}
        int ticket=++partRequest;
        List<Track> remembered=new ArrayList<>();
        for(Track saved:savedCloud.values())if(saved.isBili() && saved.mid.equals(t.mid) && !saved.mediaMid.isEmpty())
            remembered.add(saved);
        remembered.sort(Comparator.comparingInt(part->part.songType));
        resolvingParts=true;
        streamRequest=playbackNet.submit(()->{
            try{
                List<Track> pages;
                try{pages=Bilibili.parts(t);}
                catch(Exception unavailable){
                    if(remembered.isEmpty() || Thread.currentThread().isInterrupted())throw unavailable;
                    Track saved=remembered.get(0);
                    if(saved.id!=t.id || !PlaybackCache.available(this,saved))throw unavailable;
                    pages=Collections.singletonList(saved);
                }
                List<Track> parts=pages;
                main.post(()->{
                    if(ticket!=partRequest || destroyed || current()!=t)return;
                    resolvingParts=false;
                    Track selected=parts.get(0);
                    if(parts.size()>1 || selected.album.isEmpty())resolvedParts=parts;
                    List<Long> sequence=new ArrayList<>();
                    List<Long> priority=queue.pendingPriority();
                    for(long id:queue.items()){
                        if(id==t.id)for(Track part:parts){online.put(part.id,part);sequence.add(part.id);if(origins.containsKey(t.id))origins.put(part.id,origins.get(t.id));}
                        else sequence.add(id);
                    }
                    if(parts.size()>1 || selected.id!=t.id){
                        if(parts.size()>1 && (queue.mode()==PlayQueue.SHUFFLE || queue.mode()==PlayQueue.SINGLE_LOOP))queue.setMode(PlayQueue.LIST_LOOP);
                        queue.set(sequence,selected.id);queue.restorePriority(priority);
                        durableMix=true;transientQueue=false;
                    }
                    if(durableMix)persistQueued();
                    if(selected.id!=t.id)pendingMs=0;
                    readDetails();save(true);publish();
                    if(wantsPlay)prepare(selected,false);
                });
            }catch(Exception error){
                main.post(()->{
                    if(ticket!=partRequest || destroyed || current()!=t)return;
                    resolvingParts=false;
                    if(!wantsPlay)return;
                    if(match(t)!=null)prepare(t,false);
                    else onlineFailed("无法加载视频分P，请检查网络或视频权限");
                });
            }
        });
    }
    private void prepare(Track t, boolean fresh) {
        MediaPlayer p = new MediaPlayer();
        player = p;playingTrack=t;playingList=origins.get(t.id);
        p.setWakeMode(this, PowerManager.PARTIAL_WAKE_LOCK);
        p.setAudioAttributes(attrs);
        p.setOnInfoListener((mp,what,extra)->{
            if(player==mp){
                if(what==MediaPlayer.MEDIA_INFO_BUFFERING_START)audioBuffering(true);
                if(what==MediaPlayer.MEDIA_INFO_BUFFERING_END)audioBuffering(false);
            }
            return false;
        });
        p.setOnPreparedListener(mp -> {
            if (player != mp) return;
            clearStreamDeadline();
            prepared = true;
            int fileMs=mp.getDuration();
            preview=playingSource!=null && playingSource.clipped(t.duration,fileMs);
            if(preview){
                clipBase=playingSource.mediaStart(fileMs);
                clipLength=playingSource.mediaLength(fileMs);
                lyricOffset=(int)Math.min(Integer.MAX_VALUE,playingSource.previewStartMs);
                if(clipLength<=0){onlineFailed("平台未提供有效的试听时长");return;}
                pendingMs=Quality.resumePosition(pendingMs,lyricOffset,clipLength);
            }
            if(t.cloudId>0 && t.preview!=preview){t.preview=preview;libraryVersion++;}
            if(audioStream!=null && !preview)audioStream.prepared(fileMs);
            applyTone();
            if (pendingMs > 0 || clipBase>0) {
                initialSeek = true;
                seek(pendingMs);
                publish();
            } else if (wantsPlay) startPrepared();
            else publish();
        });
        p.setOnCompletionListener(this::completed);
        p.setOnSeekCompleteListener(mp -> {
            if (mp == player && prepared) {
                pendingMs = Math.max(0,mp.getCurrentPosition()-clipBase);
                progressAt(pendingMs);
                boolean startAfterSeek = initialSeek && wantsPlay;
                initialSeek = false;
                save(false);
                if (startAfterSeek) startPrepared(); else {scheduleClipEnd();publish();}
            }
        });
        p.setOnErrorListener((mp, what, extra) -> {
            if (player == mp) {
                if (t.cloudId != 0) {
                    recoverStream(t, "在线播放中断，请检查音源或网络后重试");
                } else {
                    failed();
                }
            }
            return true;
        });
        if (t.cloudId != 0) {
            Track localFile=fresh?null:match(t);
            Quality.Source cached=!fresh && SystemClock.elapsedRealtime()-resolvedAt<300_000?streams.get(t.id):null;
            int target=Quality.target(this,t);
            int ceiling=fresh && streamLevel>=0?Math.min(streamLevel,target):target;
            boolean allowCache=!nativeRetry && ceiling==target;
            armStreamDeadline(p, () -> onlineFailed("获取音源超时，请检查网络后重试"), 18000);
            streamRequest=playbackNet.submit(()->{
                try {
                    if(localFile!=null){
                        try{
                            android.content.res.AssetFileDescriptor fd=getContentResolver().openAssetFileDescriptor(localFile.uri,"r");
                            if(fd!=null){
                                main.post(()->{
                                    try{
                                        if(player!=p || destroyed)return;
                                        p.setDataSource(fd);p.prepareAsync();
                                    }catch(IOException | RuntimeException error){recoverStream(t,"本地文件不可用");}
                                    finally{try{fd.close();}catch(IOException ignored){}}
                                });
                                return;
                            }
                        }catch(IOException | RuntimeException missing){ /* Resolve its online source below. */ }
                    }
                    File hit=allowCache?PlaybackCache.find(this,t,target):null;
                    if(hit!=null){
                        main.post(()->{
                            if(player!=p || destroyed)return;
                            playingCache=hit;
                            try{
                                p.setDataSource(hit.getAbsolutePath());p.prepareAsync();
                            }catch(IOException | RuntimeException unreadable){recoverStream(t,"播放缓存不可用");}
                        });
                        return;
                    }
                    Quality.Source source=CloudMusic.playable(this,t,cached,ceiling);
                    if(Thread.currentThread().isInterrupted())return;
                    PlaybackCache.Stream data=source==null || !allowCache?null:PlaybackCache.open(this,t,source);
                    main.post(()->{
                        if(player!=p || destroyed){if(data!=null)data.close();return;}
                        streamLevel=source==null?-1:source.level;
                        playingSource=source;
                        audioStream=data;
                        stream(p,t,source==null?null:source.url);
                    });
                } catch (CloudMusic.StreamError error) {
                    main.post(()->{if(player==p && !destroyed)onlineFailed(error.getMessage());});
                } catch (Exception unavailable) {
                    main.post(()->{if(player==p && !destroyed)onlineFailed("无法连接在线音源，请检查网络后重试");});
                }
            });
            return;
        }
        if (t.midi) { prepareMidi(t,p); return; }
        // Document providers may need a disk seek or a download to open a file.
        background(() -> {
            try {
                final android.content.res.AssetFileDescriptor fd = getContentResolver().openAssetFileDescriptor(t.uri, "r");
                if (fd == null) throw new IOException();
                main.post(() -> {
                    try {
                        if (p != player || destroyed) return;
                        p.setDataSource(fd);
                        p.prepareAsync();
                    } catch (IOException | RuntimeException ex) { failed(); }
                    finally { try { fd.close(); } catch (IOException ignored) {} }
                });
                // Transfer ownership of the descriptor to the main-thread callback.
            } catch (IOException | RuntimeException ex) {
                main.post(() -> { if (player == p) failed(); });
            }
        });
    }
    private void prepareMidi(Track track,MediaPlayer target){
        final MidiRenderer task;
        try {task=new MidiRenderer();}
        catch(LinkageError unavailable){failed();return;}
        rendering=task;
        main.postDelayed(()->{if(rendering==task)message("正在合成MIDI…");},900);
        synth.execute(()->{
            ParcelFileDescriptor handle=null;
            try {
                if(task.cancelled)return;
                File wav=File.createTempFile("relaxer-midi-",".wav",getCacheDir());
                try{
                    handle=ParcelFileDescriptor.open(wav,ParcelFileDescriptor.MODE_READ_WRITE);
                }finally{
                    // Anonymous after opening, including if Android kills the process during render.
                    if(!wav.delete())throw new IOException();
                }
                int ms=task.synthesize(this,track.uri,handle);
                if(task.cancelled)return;
                if(ms<=0){
                    main.post(()->{
                        if(player!=target || destroyed)return;
                        releasePlayer();stopPlayback();
                        message(ms==-2?"音色库无法读取":ms==-3?"MIDI时长超过30分钟":ms==-4?"合成空间不足":"MIDI文件无法解析");
                    });
                    return;
                }
                ParcelFileDescriptor source=handle;
                main.post(()->{
                    try(ParcelFileDescriptor stream=source){
                        if(player!=target || destroyed)return;
                        rendering=null;
                        target.setDataSource(stream.getFileDescriptor(),0,stream.getStatSize());
                        target.prepareAsync();
                        if(track.duration!=ms)background(()->db.updateDuration(track.id,ms));
                    }catch(IOException|RuntimeException error){if(player==target)failed();}
                });
                handle=null;
            }catch(IOException|RuntimeException|LinkageError e){
                main.post(()->{if(!destroyed && player==target)failed();});
            }finally{if(handle!=null)try{handle.close();}catch(IOException ignored){}}
        });
    }
    void replayMidi(){
        if(current()!=null && current().midi) loadCurrent();
        else message("选一首MIDI歌曲，就能听到新的音色");
    }
    private void clearStreamDeadline() {
        if (streamDeadline != null) {
            main.removeCallbacks(streamDeadline);
            streamDeadline = null;
        }
    }
    private void armStreamDeadline(MediaPlayer target, Runnable action, long ms) {
        clearStreamDeadline();
        streamDeadline = () -> {
            streamDeadline = null;
            if (!destroyed && player == target) action.run();
        };
        main.postDelayed(streamDeadline, ms);
    }
    private void stream(MediaPlayer target, Track track, String url) {
        if (destroyed || player != target) return;
        streamRequest = null;
        if (url == null) { onlineFailed("平台未提供可播放音源，请检查登录状态或歌曲权限"); return; }
        armStreamDeadline(target, () -> recoverStream(track, "连接音源超时，请检查网络后重试"), 12000);
        try {
            if(audioStream!=null)target.setDataSource(audioStream);
            else target.setDataSource(this,Uri.parse(url),CloudMusic.headers(track));
            target.prepareAsync();
        } catch (IOException | RuntimeException error) {
            recoverStream(track, "无法打开在线播放地址，请稍后重试");
        }
    }
    private void recoverStream(Track track, String hint) {
        // Retry a broken cache reader with the native transport at the same quality.
        // Thereafter descend from the tier actually returned, never from a missing tier.
        boolean bypass=playingCache!=null || audioStream!=null;
        if(playingCache!=null){
            File bad=playingCache;
            background(()->{bad.delete();PlaybackCache.trim(this);});
        }
        if (wantsPlay && (bypass || streamLevel>0 || recovery.allowRefresh())) {
            if(bypass)nativeRetry=true;
            else if(streamLevel>0)streamLevel--;
            int resumeMs = pendingMs;
            if (prepared) {
                try { resumeMs = position(); } catch (IllegalStateException ignored) {}
            }
            resumeMs=originalPosition(resumeMs);
            streams.remove(track.id);
            releasePlayer();
            wantsPlay = true;
            pendingMs = resumeMs;
            try { prepare(track, true); publish(); }
            catch (RuntimeException error) { onlineFailed(hint); }
        } else {
            onlineFailed(hint);
        }
    }
    private void onlineFailed(String hint) {
        long id = queue.current();
        streams.remove(id);
        if (wantsPlay && recovery.nextAfterFailure(queue, id) != 0) {
            message("已跳过暂时无法播放的在线歌曲");
            openCurrent(1);
            return;
        }
        recovery.begin(false);
        failed(hint);
    }
    private void startPrepared() {
        try {
            cancelFade();
            boolean fadeIn=sound().getBoolean("playbackFade",false);
            level(fadeIn?(playing?volume:0):1);
            if(apple!=null)apple.resume();else player.start();
            audioStarted=SystemClock.elapsedRealtime();
            playing = true;
            if(finishedTrack){finishedTrack=false;counted=false;listening.reset(sound().getInt("threshold",80));}
            int startedAt=position();
            listening.start(startedAt);
            progressAt(startedAt);
            scheduleClipEnd();
            if(fadeIn)ramp(1,null);
            final long id = queue.current();
            if (transientQueue && current() != null && current().cloudId > 0)
                confirmedOnlineId = id;
            save(false);
            ListenList list=playingList;
            if(!counted && sound().getBoolean("saveOnPlay",false) && playingTrack!=null
                    && playingTrack.cloudId>0 && !preview && playingTrack.platform!=MusicPlatform.QISHUI
                    && playingTrack.platform!=MusicPlatform.APPLE && match(playingTrack)==null
                    && (playingSource==null || playingSource.downloadable) && downloads.find(id)==null){
                DownloadLedger.Entry entry=downloads.queue(playingTrack);
                if(entry!=null)startDownload(entry,true);
            }
            if(!counted && list!=null)background(()->db.listStarted(list));
            if(!counted && online.containsKey(id)){
                recordCloud(current(),false,preview?0:duration());
            }else if(!counted){
                final int length=duration();
                background(() -> {
                    long time=db.played(id);
                    main.post(()->{
                        Track t=tracks.get(id);
                        if(destroyed || t==null)return;
                        Track updated=new Track(id,t.uri,t.title,t.artist,t.album,t.midi?length:t.duration,t.favorite,time,t.midi);
                        updated.sourceId=t.sourceId;updated.playCount=t.playCount;updated.video=t.video;
                        tracks.put(id,updated);
                        libraryVersion++;
                        changed();
                    });
                });
            }
            counted=true;
            main.removeCallbacks(checkpoint);
            main.postDelayed(checkpoint, 1000);
            publish();
        } catch (IllegalStateException ex) { failed(); }
    }
    private void pause(boolean transientLoss) {
        resumeOnGain = transientLoss && wantsPlay;
        wantsPlay = false;
        cancelFade();
        if (playing) {sample(false);flushTime();if(apple==null)player.pause();}
        if(apple!=null)apple.pause();
        playing = false;
        if (!transientLoss) audio.abandonAudioFocusRequest(focus);
        main.removeCallbacks(checkpoint);
        main.removeCallbacks(retire);
        if (foreground) main.postDelayed(retire, 120000);
        // A manual pause may be followed immediately by switching queues or leaving
        // the app. Flush that checkpoint after audio has stopped, never during a video update.
        save(false,!transientLoss && !destroyed);
        publish();
    }
    void seek(int ms) {
        if (current() == null) return;
        if(!initialSeek){sample(false);listening.seek();}
        pendingMs = Math.max(0, Math.min(ms, Math.max(0, duration() - 1)));
        if(apple!=null){lastPosition=-1;apple.seek(pendingMs);}
        else if (prepared){lastPosition=-1;player.seekTo((long)clipBase+pendingMs, MediaPlayer.SEEK_CLOSEST);}
        if (sound().getBoolean("remember", true)) {
            if (transientQueue) saveOnline(pendingMs);
            else prefs.edit().putInt(durableMix ? "mix_position" : "position", originalPosition(pendingMs)).apply();
        }
        publish();
    }
    private void failed() {
        failed(online.containsKey(queue.current()) ? "音源暂时不可用，可在"+online.get(queue.current()).platform.title+"中打开"
                : "无法播放，请检查音频格式或重新导入文件");
    }
    private void failed(String hint) {
        if (prepared) {
            try { pendingMs = originalPosition(position()); } catch (IllegalStateException ignored) {}
        }
        streams.remove(queue.current());
        releasePlayer();
        stopPlayback();
        message(hint);
    }
    private int lastPosition=-1;
    private long lastClock,pendingHeard,heardDay;
    private void progressAt(int ms){
        lastPosition=ms;lastClock=SystemClock.elapsedRealtime();
    }
    private void flushTime(){
        if(pendingHeard==0 || playingTrack==null)return;
        long ms=pendingHeard,day=heardDay;pendingHeard=0;
        Track track=playingTrack;ListenList list=playingList;
        background(()->ListeningDays.add(db.getWritableDatabase(),day,track,list,ms));
    }
    void days(int offset,java.util.function.Consumer<ListeningDays> done){
        flushTime();
        long today=java.time.LocalDate.now().toEpochDay();
        background(()->{
            ListeningDays snapshot=new ListeningDays(db.getReadableDatabase(),today,offset);
            main.post(()->{if(!destroyed)done.accept(snapshot);});
        });
    }
    private void sample(boolean end){
        if(!playing || playingTrack==null || !prepared || initialSeek || finishedTrack)return;
        int ms,length;
        try{ms=position();length=duration();}catch(IllegalStateException invalid){return;}
        Track owner=playingTrack;
        if(lastPosition>=0){
            long now=SystemClock.elapsedRealtime();
            long delta=Math.max(0,Math.min((end && ms==0?length:ms)-lastPosition,now-lastClock+80));
            progressAt(ms);
            java.time.ZonedDateTime time=java.time.ZonedDateTime.now();
            long day=time.toLocalDate().toEpochDay();
            if(heardDay!=day)flushTime();
            long before=Math.max(0,delta-time.toLocalTime().toNanoOfDay()/1000000);
            if(before>0){heardDay=day-1;pendingHeard+=before;flushTime();}
            heardDay=day;pendingHeard+=delta-before;
            if(pendingHeard>=5000 || end)flushTime();
        }
        if(preview)return;
        if(listening.sample(ms,length,end)){
            ListenList source=playingList;
            background(()->{
                db.increment(owner.id,owner.cloudId!=0,source);
                main.post(()->{
                    if(destroyed)return;
                    Track saved=local(owner.id);
                    if(saved!=null)saved.playCount++;
                    libraryVersion++;changed();
                });
            });
        }
    }
    private void releasePlayer() {
        sample(false);flushTime();lastPosition=-1;
        playingTrack=null;playingList=null;playingSource=null;preview=false;
        clipBase=clipLength=lyricOffset=0;main.removeCallbacks(clipEnd);
        cancelFade();++partRequest;resolvingParts=false;
        clearStreamDeadline();
        if(streamRequest!=null){streamRequest.cancel(true);streamRequest=null;}
        if(rendering!=null){rendering.cancelled=true;rendering=null;}
        tone.release();
        if(apple!=null){apple.close();apple=null;}
        MediaPlayer old = player;
        player = null;
        playingCache=null;
        if(audioStream!=null){audioStream.close();audioStream=null;}
        buffering=false;videoAfter=0;
        prepared = playing = wantsPlay = initialSeek = false;
        main.removeCallbacks(checkpoint);
        if (old != null) old.release();
    }
    private void stopPlayback() {
        pause(false);
        main.removeCallbacks(retire);
        retire.run();
    }
    private final Runnable retire = () -> {
        if (!wantsPlay) {
            session.setActive(false);
            stopForeground(STOP_FOREGROUND_REMOVE);
            foreground = false;
            stopSelf();
        }
    };
    private final Runnable checkpoint = new Runnable() {
        int ticks;
        @Override public void run() {
            if (playing && !checkDeadline()) {
                sample(false);
                if(++ticks%5==0)save(false);
                main.postDelayed(this,1000);
            }
        }
    };
    private List<Long> savedIds(String key) { return savedIds(key, false); }
    private List<Long> savedIds(String key, boolean allowSavedOnline) {
        List<Long> ids = new ArrayList<>();
        for (String part : prefs.getString(key, "").split(",")) {
            if (part.isEmpty()) continue;
            try {
                long id = Long.parseLong(part);
                if (tracks.containsKey(id) || (allowSavedOnline && savedCloud.containsKey(id))) ids.add(id);
            } catch (NumberFormatException ignored) {}
        }
        return ids;
    }
    private static String serialize(List<Long> items) {
        StringBuilder ids = new StringBuilder();
        for (long id : items) ids.append(id).append(',');
        return ids.toString();
    }
    private void saveOnline(int ms) { saveOnline(ms, false); }
    private void saveOnline(int ms, boolean flush) {
        Track track = current();
        if (!sound().getBoolean("remember",true) || track == null || track.cloudId <= 0
                || track.id != confirmedOnlineId) return;
        try {
            // A single last-played track, no stream URLs, cookies, or temporary queue.
            JSONObject info = new JSONObject().put("platform", track.platform.name()).put("song", track.cloudId)
                    .put("title", track.title).put("artist", track.artist).put("album", track.album)
                    .put("duration", track.duration).put("mid", track.mid).put("media", track.mediaMid)
                    .put("kind", track.songType).put("mode", queue.mode()).put("position",originalPosition(ms));
            if(origins.containsKey(track.id))info.put("origin",origins.get(track.id).json());
            if(track.previewStartMs>0)info.put("previewStart",track.previewStartMs);
            writeCheckpoint(prefs.edit().remove("position").remove("mix_position").putString("online_resume", info.toString()), flush);
        } catch (JSONException ignored) { /* Keep the previous valid checkpoint. */ }
    }
    @Override public void onTaskRemoved(Intent rootIntent) {
        saveOnExit();
        super.onTaskRemoved(rootIntent);
    }
    void saveOnExit() { save(false, true); }
    void save(boolean structure) { save(structure, false); }
    private void save(boolean structure, boolean flush) {
        if (!ready) return;
        if (transientQueue) {
            if (current() != null && current().id == confirmedOnlineId) saveOnline(position(), flush);
            else if(flush)prefs.edit().commit(); // Flush pending writes without persisting an unresolved URL.
            return;
        }
        final String prefix = durableMix ? "mix_" : "";
        SharedPreferences.Editor editor = prefs.edit().remove("online_resume").remove(durableMix?"position":"mix_position")
                .putBoolean("resume_mixed", durableMix)
                .putLong(prefix+"current", queue.current()).putInt(prefix+"mode", queue.mode());
        if (sound().getBoolean("remember", true))
            editor.putInt(prefix+"position",originalPosition(position()));
        else editor.remove(prefix+"position");
        if (structure) {
            editor.putString(prefix+"queue", serialize(queue.items()));
            editor.putString(prefix+"origins",ListenList.save(origins,queue.items()));
            editor.putString(prefix+"priority", serialize(queue.pendingPriority()));
        }
        writeCheckpoint(editor, flush);
    }
    private static void writeCheckpoint(SharedPreferences.Editor editor, boolean flush) {
        if (flush) editor.commit();
        else editor.apply();
    }

    private PendingIntent openApp() {
        return PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
    }
    private Notification.Action action(int icon, String name, String command) {
        Intent intent = new Intent(this, PlayerService.class).setAction(command);
        return new Notification.Action.Builder(android.graphics.drawable.Icon.createWithResource(this, icon), name,
                PendingIntent.getService(this, 0, intent, PendingIntent.FLAG_IMMUTABLE)).build();
    }
    private Notification notification() {
        Track t = current();
        return new Notification.Builder(this, CHANNEL)
                .setContentIntent(openApp()).setOnlyAlertOnce(true).setOngoing(wantsPlay)
                .setContentTitle(t.title).setContentText((preview?"试听 · ":"")+t.artist).setSmallIcon(R.drawable.note)
                .setLargeIcon(cover).setVisibility(Notification.VISIBILITY_PUBLIC)
                .addAction(action(android.R.drawable.ic_media_previous, "上一首", "previous"))
                .addAction(action(wantsPlay ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play,
                        wantsPlay ? "暂停" : "播放", "toggle"))
                .addAction(action(android.R.drawable.ic_media_next, "下一首", "next"))
                .addAction(action(android.R.drawable.ic_menu_close_clear_cancel, "停止", "stop"))
                .setStyle(new Notification.MediaStyle().setMediaSession(session.getSessionToken())
                        .setShowActionsInCompactView(0, 1, 2)).build();
    }
    private void publish() {
        Track t = current();
        if (t != null && session.isActive()) {
            session.setMetadata(new MediaMetadata.Builder()
                    .putString(MediaMetadata.METADATA_KEY_TITLE, t.title)
                    .putString(MediaMetadata.METADATA_KEY_ARTIST, (preview?"试听 · ":"")+t.artist)
                    .putLong(MediaMetadata.METADATA_KEY_DURATION, duration())
                    .putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, cover).build());
            int state = playing ? PlaybackState.STATE_PLAYING :
                    wantsPlay ? PlaybackState.STATE_BUFFERING : PlaybackState.STATE_PAUSED;
            session.setPlaybackState(new PlaybackState.Builder()
                    .setActions(PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE | PlaybackState.ACTION_PLAY_PAUSE
                            | PlaybackState.ACTION_SEEK_TO | PlaybackState.ACTION_SKIP_TO_NEXT
                            | PlaybackState.ACTION_SKIP_TO_PREVIOUS | PlaybackState.ACTION_STOP)
                    .setState(state, position(), playing ? 1f : 0f).build());
            if (foreground) getSystemService(NotificationManager.class).notify(NOTIFICATION, notification());
        }
        changed();
    }
    @Override public void onDestroy() {
        destroyed = true;
        saveOnExit();
        listener = null;
        tips=null;
        cancelDeadline();
        transfers.shutdownNow();
        synth.shutdownNow();
        main.removeCallbacks(retire);
        unregisterReceiver(noisy);
        audio.abandonAudioFocusRequest(focus);
        session.release();
        details.shutdownNow();
        playbackNet.shutdownNow();
        releasePlayer();
        io.execute(db::close);
        io.shutdown();
        super.onDestroy();
    }
}
