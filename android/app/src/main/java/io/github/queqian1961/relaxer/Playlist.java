package io.github.queqian1961.relaxer;

import java.util.*;

/** A local playlist contains ordered library IDs, never a second copy of the audio. */
final class Playlist {
    static final long FAVORITES=0, NONE=-1;
    static final String LIKED="我喜欢";
    final long id;
    final String name;
    final List<Long> ids;
    Playlist(long id,String name,List<Long> ids){
        this.id=id;this.name=name;this.ids=Collections.unmodifiableList(ids);
    }
    static String clean(String value){
        String name=value.replaceAll("[\\p{Z}\\s]+"," ").trim();
        if(name.isEmpty() || name.equals(LIKED) || name.length()>40)
            throw new IllegalArgumentException("请输入1至40个字符的歌单名，避开“我喜欢”");
        return name;
    }
}
