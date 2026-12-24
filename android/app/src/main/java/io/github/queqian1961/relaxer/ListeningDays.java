package io.github.queqian1961.relaxer;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.time.LocalDate;
import java.util.*;

/** Audio progress, independent of the threshold for counting a complete play. */
final class ListeningDays {
    final long[] totals=new long[7];
    final List<Entry> songs=new ArrayList<>(),lists=new ArrayList<>();
    static class Entry {
        final String name;
        final long ms;
        Entry(String n,long m){name=n;ms=m;}
    }
    static void create(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS daily_listening(day INTEGER, song INTEGER, title TEXT, origin TEXT, playlist TEXT, ms INTEGER NOT NULL, PRIMARY KEY(day,song,origin))");
    }
    static void add(SQLiteDatabase db,long day,Track track,ListenList list,long delta){
        String key=list==null?"":list.source+":"+list.id;
        long song=track.cloudId==0 && track.sourceId>0?track.sourceId:track.id;
        db.execSQL("INSERT OR REPLACE INTO daily_listening VALUES(?,?,?,?,?,?+COALESCE((SELECT ms FROM daily_listening WHERE day=? AND song=? AND origin=?),0))",
            new Object[]{day,song,track.title+(track.artist.isEmpty()?"":" · "+track.artist),key,list==null?"其他来源":list.name,delta,day,song,key});
    }
    ListeningDays(SQLiteDatabase db,long today,int offset){
        try(Cursor c=db.rawQuery("SELECT day,SUM(ms) FROM daily_listening WHERE day BETWEEN ? AND ? GROUP BY day",
                new String[]{""+(today-6),""+today})){
            while(c.moveToNext())totals[(int)(today-c.getLong(0))]=c.getLong(1);
        }
        group(db,today-offset,"song","title",songs);
        group(db,today-offset,"origin","playlist",lists);
    }
    private void group(SQLiteDatabase db,long day,String key,String title,List<Entry> out){
        try(Cursor c=db.rawQuery("SELECT "+title+",SUM(ms) FROM daily_listening WHERE day=? GROUP BY "+key+" ORDER BY SUM(ms) DESC",new String[]{""+day})){
            while(c.moveToNext())out.add(new Entry(c.getString(0),c.getLong(1)));
        }
    }
    static String duration(long ms){
        long sec=ms/1000;
        if(sec>=3600)return sec/3600+" h "+sec/60%60+" min";
        if(sec>=60)return sec/60+" min "+sec%60+" s";
        return sec+" s";
    }
}
