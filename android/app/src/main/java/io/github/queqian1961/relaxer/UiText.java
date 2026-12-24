package io.github.queqian1961.relaxer;

import android.content.Context;
import android.content.res.Configuration;
import org.json.JSONObject;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/** UI strings only. Catalog data, lyrics, search terms and storage keys keep their original text. */
final class UiText {
    static final String[] CODES={"","zh-Hans","zh-Hant","en","ja","ko","fr","de","es","ru","pt"};
    static final String[] NAMES={"跟随系统","简体中文","繁體中文","English","日本語","한국어","Français","Deutsch","Español","Русский","Português"};
    private static JSONObject dictionary=new JSONObject();
    static Locale locale=Locale.getDefault();
    static int index(Context c){return Quality.index(c,"appLanguage",CODES.length,0);}
    static void load(Context c,Configuration config){
        int selected=index(c);
        locale=selected==0?config.getLocales().get(0):Locale.forLanguageTag(CODES[selected]);
        String lang=locale.getLanguage();
        if("zh".equals(lang)){
            lang="Hant".equals(locale.getScript())||"TW HK MO".contains(locale.getCountry())&&!locale.getCountry().isEmpty()?"zh-Hant":"zh-Hans";
        }
        dictionary=new JSONObject();
        if(lang.equals("zh-Hans"))return;
        if(!java.util.Arrays.asList(CODES).contains(lang))lang="en";
        try(InputStream in=c.getAssets().open("i18n/"+lang+".json");ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] data=new byte[8192];int n;
            while((n=in.read(data))!=-1)out.write(data,0,n);
            dictionary=new JSONObject(new String(out.toByteArray(),StandardCharsets.UTF_8));
        }catch(IOException|org.json.JSONException failure){android.util.Log.w("Relaxer","Language resource unavailable: "+lang);}
    }
    static String t(String value){
        if(value==null || value.isEmpty() || dictionary.length()==0)return value;
        String key=value.trim();
        if(key.isEmpty())return value;
        String text=dictionary.optString(key,null);
        if(text!=null)return value.replace(key,text);
        return value;
    }
}
