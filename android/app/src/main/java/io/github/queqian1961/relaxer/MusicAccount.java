package io.github.queqian1961.relaxer;

import android.content.*;
import android.security.keystore.*;
import android.util.Base64;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import org.json.*;

/** Only a verified music session is persisted. The QR challenge and intermediate grants stay in memory. */
final class MusicAccount {
    private static final String ALIAS="relaxer.music.sessions.v1";
    private static final EnumMap<MusicPlatform,MusicAccount> accounts=new EnumMap<>(MusicPlatform.class);
    private static SharedPreferences vault;
    final MusicPlatform platform;
    final String token,uid,name,avatar;
    final int type;
    MusicAccount(MusicPlatform p,String token,String uid,String name,int type) throws IOException {
        this(p,token,uid,name,type,"");
    }
    MusicAccount(MusicPlatform p,String token,String uid,String name,int type,String avatar)throws IOException{
        if(p==MusicPlatform.APPLE)throw new IOException("Apple Music uses the public catalog only");
        this.avatar=avatar;
        if(token==null || token.isEmpty() || token.length()>8192 || token.matches("(?s).*[;\\s\\p{Cntrl}].*")
                || !uid.matches("[0-9]{1,22}"))throw new IOException("Invalid session");
        this.platform=p;this.token=token;this.uid=uid;this.name=name;this.type=type;
    }
    static synchronized void init(Context context){
        if(vault==null){
            vault=context.getApplicationContext().getSharedPreferences("music_sessions",0);
            KugouApi.init(context);
        }
    }
    private static SecretKey key() throws GeneralSecurityException,IOException {
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
        if(ks.containsAlias(ALIAS))return (SecretKey)ks.getKey(ALIAS,null);
        KeyGenerator maker=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
        maker.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
        return maker.generateKey();
    }
    static synchronized boolean saved(MusicPlatform p){
        return p!=MusicPlatform.APPLE && (p!=MusicPlatform.QISHUI || QishuiTransport.accountEnabled())
                && (p!=MusicPlatform.KUGOU || KugouApi.enabled()) && vault.contains(p.name());
    }
    static synchronized MusicAccount current(MusicPlatform p){
        if(p==MusicPlatform.APPLE)return null;
        // An older desktop QR session is not a mobile-app grant. Leave the vault intact.
        if(p==MusicPlatform.QISHUI && !QishuiTransport.accountEnabled())return null;
        if(p==MusicPlatform.KUGOU && !KugouApi.enabled())return null;
        if(accounts.containsKey(p))return accounts.get(p);
        String sealed=vault.getString(p.name(),null);
        if(sealed==null)return null;
        try{
            byte[] data=Base64.decode(sealed,Base64.NO_WRAP);
            Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,data,0,12));
            cipher.updateAAD(binding(p));
            JSONObject json=new JSONObject(new String(cipher.doFinal(data,12,data.length-12),StandardCharsets.UTF_8));
            MusicAccount account=new MusicAccount(p,json.getString("token"),json.getString("uid"),
                    json.optString("name"),json.optInt("type",2),json.optString("avatar"));
            accounts.put(p,account);return account;
        }catch(GeneralSecurityException | JSONException | IOException | RuntimeException invalid){return null;}
    }
    static synchronized void forget(MusicPlatform p){
        accounts.remove(p);
        vault.edit().remove(p.name()).apply();
    }
    private static byte[] binding(MusicPlatform p){
        return (p==MusicPlatform.KUGOU?p.name()+":"+KugouApi.binding():p.name()).getBytes(StandardCharsets.UTF_8);
    }
    synchronized String seal() throws GeneralSecurityException,IOException,JSONException {
        byte[] plain=new JSONObject().put("token",token).put("uid",uid).put("name",name).put("type",type).put("avatar",avatar)
                .toString().getBytes(StandardCharsets.UTF_8);
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE,key());
        cipher.updateAAD(binding(platform));
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        bytes.write(cipher.getIV());bytes.write(cipher.doFinal(plain));
        return Base64.encodeToString(bytes.toByteArray(),Base64.NO_WRAP);
    }
    static void updateKugouProfile(MusicAccount current,MusicAccount fresh)throws IOException,JSONException{
        if(current.type==fresh.type && current.name.equals(fresh.name) && current.avatar.equals(fresh.avatar))return;
        String sealed;
        try{sealed=fresh.seal();}catch(GeneralSecurityException unavailable){return;}
        synchronized(MusicAccount.class){
            // Preserve identity checks on catalogue requests already in flight.
            if(accounts.get(MusicPlatform.KUGOU)==current)
                vault.edit().putString(MusicPlatform.KUGOU.name(),sealed).apply();
        }
    }
    static synchronized void accept(MusicAccount account,String sealed){
        if(account.platform==MusicPlatform.QISHUI && !QishuiTransport.accountEnabled())return;
        accounts.put(account.platform,account);
        vault.edit().putString(account.platform.name(),sealed).apply();
    }
    String cookies(){
        if(platform.additional())throw new IllegalStateException("Provider does not use shared login cookies");
        if(platform==MusicPlatform.BILIBILI)return "SESSDATA="+token;
        return platform==MusicPlatform.NETEASE?"MUSIC_U="+token:
                "uin="+uid+"; qqmusic_uin="+uid+"; qm_keyst="+token+"; qqmusic_key="+token+"; tmeLoginType="+type;
    }
    MusicAccount verified() throws IOException,JSONException {
        if(platform==MusicPlatform.KUGOU){
            try{
                if(KugouApi.desktop()){
                    return KugouDesktop.profile(this);
                }
                CatalogItem profile=KugouApi.profile(this);
                return new MusicAccount(platform,token,uid,profile.title,type);
            }catch(KugouApi.Expired expired){return null;}
        }
        if(platform==MusicPlatform.QISHUI)return QishuiClient.profile(this);
        if(platform==MusicPlatform.BILIBILI){
            JSONObject data=Bilibili.nav(this);
            String id=data.optString("mid");
            if(!data.optBoolean("isLogin") || data.optLong("mid")<=0 || !uid.equals("0") && !uid.equals(id))return null;
            return new MusicAccount(platform,token,id,data.optString("uname"),0);
        }
        if(platform==MusicPlatform.NETEASE){
            JSONObject reply=MusicHttp.fetch(MusicHttp.NET+"/api/w/nuser/account/get","",cookies(),MusicHttp.MAX_JSON).json();
            return verifiedNetease(reply);
        }
        JSONObject response=QQMusic.call("music.UserInfo.userInfoServer","GetLoginUserInfo",new JSONObject(),this);
        int code=response.optInt("code",-1);
        if(code==1000 || code==1001 || code==2000 || code==2001)return null;
        if(code!=0)throw new IOException();
        JSONObject info=response.getJSONObject("data").optJSONObject("info");
        if(info==null || info.length()==0)return null;
        return new MusicAccount(platform,token,uid,info.optString("nick",info.optString("nickname",name)),type);
    }
    MusicAccount verifiedNetease(JSONObject reply) throws IOException,JSONException {
        int code=reply.optInt("code",-1);
        if(code==301)return null;
        if(code!=200)throw new ScanLogin.Failure("网易云账号验证失败（"+code+"），请稍后重试");
        JSONObject profile=reply.optJSONObject("profile");
        if(profile==null || profile.optLong("userId")<=0)return null;
        String id=profile.getString("userId");
        if(!uid.equals("0") && !uid.equals(id))return null;
        return new MusicAccount(MusicPlatform.NETEASE,token,id,profile.optString("nickname"),type);
    }
}
