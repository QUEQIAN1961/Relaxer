package io.github.queqian1961.relaxer;

public final class ToneCurveTest {
    private static int checks;
    private static void check(boolean result){
        if(!result)throw new AssertionError("ToneCurve check "+(checks+1));
        checks++;
    }
    public static void main(String[] args){
        short[] wide={-2400,2400}, limited={-600,600};
        check(ToneCurve.PRESETS.length==ToneCurve.NAMES.length);
        check(ToneCurve.BANDS.length==10);
        for(int[] gain:ToneCurve.PRESETS){
            check(gain.length==10);
            int trim=ToneCurve.headroom(gain);
            for(int i=0;i<10;i++){
                check(gain[i]>=-12 && gain[i]<=12);
                check(gain[i]<=trim);
                check(ToneCurve.legacyLevel(gain,0,31250<<i,wide)==gain[i]*100);
                check(ToneCurve.cutoff(i)>(31.25*(1<<i)) && ToneCurve.cutoff(i)<(62.5*(1<<i)));
            }
        }
        int[] g={12,0,-12,0,0,0,0,0,0,-8};
        check(ToneCurve.headroom(g)==12);
        check(ToneCurve.headroom(new int[]{-4,-2,-12})==0);
        check(ToneCurve.legacyLevel(g,0,44194,wide)==600);
        check(ToneCurve.legacyLevel(g,0,0,limited)==600);
        check(ToneCurve.legacyLevel(g,12,125000,limited)==-600);
        check(ToneCurve.legacyLevel(g,0,26000000,wide)==-800);
        System.out.println("ToneCurve: "+checks+" checks passed");
    }
}
