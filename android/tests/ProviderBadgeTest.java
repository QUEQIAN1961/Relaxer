package io.github.queqian1961.relaxer;

public final class ProviderBadgeTest {
    private static int checks;
    private static void check(boolean ok){if(!ok)throw new AssertionError("badge check "+checks);checks++;}
    public static void main(String[] args){
        int[] areas={1,2,4,8,16};
        for(MusicPlatform provider:MusicPlatform.values())for(int area:areas)for(int kept:areas)for(int mode=0;mode<4;mode++){
            ProviderBadge current=ProviderBadge.select(mode,kept,area,provider,false);
            check(current==(area==kept?ProviderBadge.values()[mode]:ProviderBadge.NONE));
            check(current.prefix(provider).equals(current==ProviderBadge.NAME?provider.title:""));
            check(current.description(provider,true).equals(current==ProviderBadge.LOGO?provider.title:
                    current==ProviderBadge.CLOUD?"云端歌单":""));
            check(current.description(provider,false).equals(current==ProviderBadge.LOGO?provider.title:
                    current==ProviderBadge.CLOUD?"云端歌曲":""));
        }
        for(int n=0;n<=4;n++){
            check(ProviderBadge.select(n,31,1,null,false)==ProviderBadge.NONE);
            check(ProviderBadge.select(n,31,1,null,true)==(n==1?ProviderBadge.CLOUD:ProviderBadge.NONE));
        }
        check(ProviderBadge.catalogDetail("网易云音乐 · 17 首歌曲",MusicPlatform.NETEASE).equals("17 首歌曲"));
        check(ProviderBadge.catalogDetail("17 首歌曲 · 网易云音乐",MusicPlatform.NETEASE).equals("17 首歌曲"));
        check(ProviderBadge.catalogDetail("网易云音乐",MusicPlatform.NETEASE).isEmpty());
        check(ProviderBadge.catalogDetail("网易云音乐艺人",MusicPlatform.NETEASE).equals("网易云音乐艺人"));
        check(ProviderBadge.join("","").isEmpty());
        check(ProviderBadge.join("","17 首").equals("17 首"));
        check(ProviderBadge.join("网易云音乐","").equals("网易云音乐"));
        System.out.println("PASS ProviderBadgeTest: "+checks+" checks");
    }
}
