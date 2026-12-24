package io.github.queqian1961.relaxer;

/** Stable, independent surface IDs. New installs and .61 upgrades enable all. */
final class FrostAreas {
    static final String KEY="frostAreas";
    static final String BOTTOM="bottomFrost",BOTTOM_AREAS="bottomFrostAreas";
    static final int SETTINGS=1, HOME=1<<1, DISCOVER=1<<2, MY=1<<3,
            DOCK=1<<4, SEARCH=1<<5, PLAYLISTS=1<<6, LIBRARY=1<<7, DOWNLOADS=1<<8;
    static final int ALL=(1<<9)-1;
    private FrostAreas(){}
    static boolean enabled(MainActivity a,int bit){return (a.sound().getInt(KEY,ALL)&bit)!=0;}
}
