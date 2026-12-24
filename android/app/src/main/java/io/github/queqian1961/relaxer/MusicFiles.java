package io.github.queqian1961.relaxer;

import android.content.*;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import java.io.*;
import java.net.URL;
import java.util.*;
import javax.net.ssl.HttpsURLConnection;
import org.json.*;

/** Publish a complete, validated file. Keep partial transfers out of both music libraries. */
final class MusicFiles {
    private static final long LIMIT=1024L*1024*1024;
    private static Quality.Source address(Context c,Track t,int ceiling)throws IOException,JSONException{
        if(t.platform==MusicPlatform.APPLE)throw new CloudMusic.StreamError("Apple Music仅提供试听");
        if(t.platform.additional())return CloudMusic.additional(t,ceiling,true);
        if(t.platform==MusicPlatform.NETEASE){
            MusicAccount user=MusicAccount.current(t.platform);
            if(user==null)throw new CloudMusic.StreamError("请先登录网易云音乐再下载");
            NeteaseApi api=new NeteaseApi(c);
            for(int n=ceiling;n>=0;n--){
                JSONObject root=api.download(t.cloudId,user,Quality.LEVEL[n]);
                JSONObject data=root.optJSONObject("data");
                if(root.optInt("code")!=200 || data==null || data.optInt("code",200)!=200 || !data.isNull("freeTrialInfo"))continue;
                String location=t.platform.media(data.optString("url"),true);
                int actual=AudioProfile.netLevel(data.optString("level"),AudioProfile.kbps(data.optLong("br")));
                if(!location.isEmpty() && actual<=n)return new Quality.Source(location,actual<0?n:actual);
            }
            return null;
        }
        return CloudMusic.streams(c,Collections.singletonList(t),ceiling).get(t.cloudId);
    }
    private static long copy(InputStream input,OutputStream output,long limit)throws IOException{
        return copyMeasured(input,output,limit,-1,null);
    }
    interface Progress { void update(long bytes,long length,boolean verifying); }
    static long copyMeasured(InputStream input,OutputStream output,long limit,long length,Progress progress)throws IOException{
        byte[] data=new byte[65536];int n;long total=0,last=0;
        if(progress!=null)progress.update(0,length,false);
        while((n=input.read(data))!=-1){
            if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
            if((total+=n)>limit)throw new IOException();
            output.write(data,0,n);
            long now=SystemClock.elapsedRealtime();
            if(progress!=null&&(last==0||now-last>=100)){progress.update(total,length,false);last=now;}
        }
        if(progress!=null)progress.update(total,length,false);
        return total;
    }
    private static void transfer(Context c,Track t,File file,boolean video,Progress progress)throws Exception{
        int ceiling=video?Quality.video(c):Quality.target(c,t);
        Set<String> tried=new HashSet<>();
        IOException last=null;
        while(video?ceiling>0:ceiling>=0){
            if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
            Quality.Source source=video?Bilibili.resolve(c,t,true,ceiling):address(c,t,ceiling);
            if(source==null)break;
            ceiling=video?Quality.lowerVideo(source.level):source.level-1;
            if(source.preview || !source.downloadable){
                last=new CloudMusic.StreamError(source.preview?"平台仅提供试听片段，无法下载完整歌曲":
                        t.platform.title+"仅允许在线播放，请在官方应用中查看下载权限");
                continue;
            }
            if(!tried.add(source.url) || !CloudMusic.validSource(t,source.url))continue;
            try{
                transferOne(t,file,source.url,progress);
                if(progress!=null)progress.update(0,-1,true);
                if(!video && source.clipped(t.duration,new Info(file).ms))
                    throw new CloudMusic.StreamError("平台返回了片段，未保存为完整歌曲");
                return;
            }catch(IOException failed){last=failed;if(progress!=null)progress.update(0,-1,false);}
        }
        if(last!=null)throw last;
        throw new CloudMusic.StreamError("平台未提供可下载的完整音源");
    }
    private static void transferOne(Track t,File file,String url,Progress progress)throws IOException{
        HttpsURLConnection conn=(HttpsURLConnection)new URL(url).openConnection();
        try{
            conn.setUseCaches(false);conn.setInstanceFollowRedirects(false);
            conn.setConnectTimeout(10000);conn.setReadTimeout(20000);
            Map<String,String> headers=CloudMusic.headers(t);
            for(Map.Entry<String,String> h:headers.entrySet())conn.setRequestProperty(h.getKey(),h.getValue());
            if(conn.getResponseCode()!=200)throw new IOException();
            long length=conn.getContentLengthLong();
            if(length>LIMIT || length>file.getParentFile().getUsableSpace()/2)throw new IOException();
            try(InputStream input=conn.getInputStream();FileOutputStream out=new FileOutputStream(file)){
                long actual=copyMeasured(input,out,LIMIT,length>0?length:-1,progress);
                if(actual<=0 || length>0 && length!=actual)throw new EOFException();
            }
        }finally{conn.disconnect();}
    }
    private static final class Info {
        final long ms;
        final String ext;
        Info(File file)throws IOException{
            MediaMetadataRetriever meta=new MediaMetadataRetriever();
            try{
                meta.setDataSource(file.getAbsolutePath());
                if(!"yes".equals(meta.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO)))throw new IOException();
                ms=Long.parseLong(meta.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION));
                if(ms<=0)throw new IOException();
                String mime=meta.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE);
                boolean picture="yes".equals(meta.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO));
                ext=picture && "video/mp4".equals(mime)?"mp4":
                        "audio/mpeg".equals(mime)?"mp3":"audio/flac".equals(mime)?"flac":
                        "audio/mp4".equals(mime)?"m4a":"audio/x-wav".equals(mime) || "audio/wav".equals(mime)?"wav":
                        "audio/ogg".equals(mime) || "application/ogg".equals(mime)?"ogg":
                        "audio/aac".equals(mime) || "audio/aac-adts".equals(mime)?"aac":
                        "audio/opus".equals(mime)?"opus":"audio/webm".equals(mime)?"webm":"";
            }finally{meta.release();}
        }
    }
    interface Publish { void allowed()throws IOException; }
    static final class Published {
        final Uri uri;
        final boolean imported;
        Published(Uri uri,boolean imported){this.uri=uri;this.imported=imported;}
    }
    static boolean save(Context c,Track item,boolean wav,MusicLibrary db)throws Exception{
        return publish(c,item,wav,db,()->{}).imported;
    }
    static String downloadName(Track item){
        String name=(item.artist+" - "+item.title).replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]","_").trim();
        if(name.length()>60)name=name.substring(0,60);
        return name;
    }
    static Published publish(Context c,Track item,boolean wav,MusicLibrary db,Publish finish)throws Exception{
        return publish(c,item,wav,db,finish,null);
    }
    static Published publish(Context c,Track item,boolean wav,MusicLibrary db,Publish finish,Progress progress)throws Exception{
        SharedPreferences prefs=c.getSharedPreferences("sound",0);
        boolean download=item.cloudId>0;
        boolean video=item.isBili() && prefs.getInt("videoDownload",0)==1;
        int choice=Quality.index(c,"downloadFormat",5,prefs.getBoolean("autoConvert",true)?4:0);
        String target=new String[]{"","mp3","flac","m4a",""}[choice];
        boolean add=!download || prefs.getBoolean("autoImport",true);
        String folder=prefs.getString(download?"downloadTree":"musicTree","");
        File temp=File.createTempFile("audio-",".part",c.getCacheDir());
        File converted=null,picture=null,movie=null;
        try{
            if(item.isBili() && item.mediaMid.isEmpty())item=Bilibili.parts(item).get(0);
            if(download)transfer(c,item,temp,false,progress);
            Info info=download?new Info(temp):null;
            if(!download)target=wav?"wav":"m4a";
            else if(video || choice==4 && !Arrays.asList("mp3","m4a","flac","wav").contains(info.ext))target="m4a";
            if(!target.isEmpty() && (info==null || !target.equals(info.ext))){
                converted=File.createTempFile("export-","."+target,c.getCacheDir());
                AudioConverter.convert(c,download?Uri.fromFile(temp):item.uri,converted,target);
                info=new Info(converted);
                if(!target.equals(info.ext))throw new IOException("Unexpected encoded audio format");
            }
            File source=converted==null?temp:converted;
            if(video){
                picture=File.createTempFile("video-",".part",c.getCacheDir());
                movie=File.createTempFile("movie-",".mp4",c.getCacheDir());
                transfer(c,item,picture,true,progress);
                VideoExport.combine(source,picture,movie);
                source=movie;info=new Info(movie);
                if(!info.ext.equals("mp4"))throw new IOException("Missing video");
            }
            if(info.ext.isEmpty() || item.duration>0 && Math.abs(item.duration-info.ms)>Math.max(4000,item.duration/20))
                throw new CloudMusic.StreamError("时长或格式不符，未保存文件");
            String name=downloadName(item)+"."+info.ext;
            String mime=video?"video/mp4":info.ext.equals("mp3")?"audio/mpeg":info.ext.equals("m4a")?"audio/mp4":"audio/"+info.ext;
            ContentResolver resolver=c.getContentResolver();
            Uri uri;
            boolean media=folder.isEmpty() && Build.VERSION.SDK_INT>=29;
            if(!folder.isEmpty()){
                Uri tree=Uri.parse(folder);
                Uri parent=android.provider.DocumentsContract.buildDocumentUriUsingTree(tree,
                        android.provider.DocumentsContract.getTreeDocumentId(tree));
                uri=android.provider.DocumentsContract.createDocument(resolver,parent,mime,name);
                if(uri==null)throw new IOException("No write access");
            }else if(media){
                ContentValues values=new ContentValues();
                values.put(MediaStore.Audio.Media.DISPLAY_NAME,name);
                values.put(MediaStore.Audio.Media.MIME_TYPE,mime);
                values.put(MediaStore.Audio.Media.RELATIVE_PATH,(video?Environment.DIRECTORY_MOVIES:Environment.DIRECTORY_MUSIC)+"/Relaxer");
                values.put(MediaStore.Audio.Media.IS_PENDING,1);
                uri=resolver.insert(video?MediaStore.Video.Media.EXTERNAL_CONTENT_URI:MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,values);
                if(uri==null)throw new IOException();
            }else{
                File dir=c.getExternalFilesDir(video?Environment.DIRECTORY_MOVIES:Environment.DIRECTORY_MUSIC);
                if(dir==null)throw new IOException();
                uri=Uri.fromFile(File.createTempFile("Relaxer-","-"+name,dir));
            }
            boolean saved=false;
            try{
                try(InputStream in=new FileInputStream(source);OutputStream out=resolver.openOutputStream(uri)){
                    if(out==null || copy(in,out,source.length())!=source.length())throw new IOException();
                }
                finish.allowed();
                if(media){
                    ContentValues complete=new ContentValues();complete.put(MediaStore.Audio.Media.IS_PENDING,0);
                    if(resolver.update(uri,complete,null,null)!=1)throw new IOException();
                }
                if(add)db.register(item,uri,info.ms,video);
                saved=true;
                return new Published(uri,add);
            }finally{
                if(!saved){
                    if(!folder.isEmpty())android.provider.DocumentsContract.deleteDocument(resolver,uri);
                    else if(media)resolver.delete(uri,null,null);
                    else new File(uri.getPath()).delete();
                }
            }
        }finally{
            temp.delete();
            if(converted!=null)converted.delete();
            if(picture!=null)picture.delete();
            if(movie!=null)movie.delete();
        }
    }
}
