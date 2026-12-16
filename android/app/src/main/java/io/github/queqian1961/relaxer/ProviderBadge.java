package io.github.queqian1961.relaxer;

/** Saved modes are stable: 0 none, 1 cloud, 2 logo, 3 name (new). */
enum ProviderBadge {
    NONE, CLOUD, LOGO, NAME;
    static ProviderBadge select(int saved,int areas,int area,MusicPlatform provider,boolean mixed){
        if((areas&area)==0 || (provider==null && !mixed))return NONE;
        switch(saved){
            case 1:return CLOUD;
            case 2:return mixed?NONE:LOGO;
            case 3:return mixed?NONE:NAME;
            default:return NONE;
        }
    }
    String prefix(MusicPlatform provider){
        return this==NAME&&provider!=null?provider.title:"";
    }
    String description(MusicPlatform provider,boolean playlist){
        if(this==LOGO&&provider!=null)return provider.title;
        return this==CLOUD?(playlist?"云端歌单":"云端歌曲"):"";
    }
    static String join(String first,String second){
        if(first.isEmpty())return second;
        return second.isEmpty()?first:first+" · "+second;
    }
    // Old cached catalogue metadata can contain a source prefix. Strip an exact
    // provider component only; never alter album, artist, titles or cover artwork.
    static String catalogDetail(String value,MusicPlatform provider){
        if(value==null)return "";
        if(provider==null)return value.trim();
        String[] parts=value.split("\\s+·\\s+");
        String result="";
        for(String part:parts){String entry=part.trim();if(!entry.equals(provider.title))result=join(result,entry);}
        return result;
    }
}
