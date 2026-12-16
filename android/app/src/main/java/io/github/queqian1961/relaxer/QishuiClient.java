package io.github.queqian1961.relaxer;

import java.io.*;
import java.util.*;
import org.json.*;
import static io.github.queqian1961.relaxer.MusicPlatform.QISHUI;

/** Public access and private account capabilities are independent. Never request a PC login. */
final class QishuiClient {
    private QishuiClient(){}
    static final String OFFICIAL_APP="com.luna.music";
    static final String OFFICIAL_SITE="https://qishui.douyin.com/";
    static final String NOTICE="请在汽水音乐 App 内登录。Relaxer 可搜索、试听和查看公开歌单，暂不支持同步私人歌单或会员权益。";
    static ScanLogin.Failure unsupported(int code){
        String prefix=code==2156?"桌面扫码未完成授权（2156），无需再次扫码。":"";
        return new ScanLogin.Failure(prefix+"请在汽水音乐 App 内登录，Relaxer 暂不支持账号同步。");
    }
    static JSONObject call(MusicAccount user,String operation,String... args)throws IOException,JSONException{
        if(!QishuiTransport.accountEnabled())throw unsupported(0);
        if(user==null || user.platform!=QISHUI)throw new IOException();
        JSONObject root=QishuiTransport.request(user,operation,args);
        int code=root.optInt("error_code",root.optInt("status_code",root.optInt("err_no")));
        if(code==2156)throw unsupported(code);
        if(code!=0)throw new CloudMusic.StreamError("汽水音乐请求失败（"+code+"）");
        return root;
    }
    static MusicAccount profile(MusicAccount user)throws IOException,JSONException{
        JSONObject data=call(user,"profile").optJSONObject("my_info");
        String id=Qishui.text(data,"id");
        if(!id.matches("[1-9][0-9]{0,21}") || !user.uid.equals("0") && !user.uid.equals(id))return null;
        String name=Qishui.text(data,"nickname");
        if(name.isEmpty())name=Qishui.text(data,"public_name");
        String avatar=Qishui.cover(data.optJSONObject("larger_avatar_url"));
        if(avatar.isEmpty())avatar=Qishui.cover(data.optJSONObject("avatar_url"));
        boolean vip=data.optBoolean("is_vip") || data.optInt("is_vip")==1;
        return new MusicAccount(QISHUI,user.token,id,name.isEmpty()?"汽水账号 "+id:name,vip?1:0,avatar);
    }
    static void current(MusicAccount user)throws InterruptedIOException{
        if(Thread.currentThread().isInterrupted() || user!=MusicAccount.current(QISHUI))throw new InterruptedIOException();
    }
    static List<CloudMusic.Playlist> playlists(MusicAccount user)throws IOException,JSONException{
        Map<Long,CloudMusic.Playlist> lists=new LinkedHashMap<>();
        for(boolean collected:new boolean[]{false,true}){
            String cursor="0";
            Set<String> seen=new HashSet<>();
            while(!cursor.isEmpty() && seen.size()<100 && seen.add(cursor)){
                current(user);
                JSONObject block=call(user,collected?"saved":"created",
                        "cursor",cursor,"count","100");
                current(user);
                JSONArray entries=block.optJSONArray(collected?"mixed_collections":"playlists");
                if(entries==null && !collected)entries=block.optJSONArray("playlist_list");
                if(entries==null){
                    if(block.optInt("total_num",-1)==0)break;
                    throw new CloudMusic.StreamError("汽水歌单暂时无法读取");
                }
                for(int i=0;i<entries.length();i++){
                    JSONObject row=entries.optJSONObject(i);
                    if(row==null)continue;
                    if(row.optJSONObject("playlist")!=null)row=row.getJSONObject("playlist");
                    else if(collected)continue;
                    CloudMusic.Playlist list=Qishui.list(row);
                    if(list!=null){list.subscribed=collected;lists.putIfAbsent(list.id,list);}
                }
                if(!block.optBoolean("has_more") || entries.length()==0)break;
                cursor=Qishui.text(block,"next_cursor");
                if(cursor.isEmpty() || seen.contains(cursor) || seen.size()>=100)
                    throw new CloudMusic.StreamError("汽水歌单分页异常，请重试");
            }
        }
        return new ArrayList<>(lists.values());
    }
}
