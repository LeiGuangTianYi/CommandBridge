package io.local.commandbridge;
import java.util.*;
public final class RulesTest {
    static int cases=0;
    static void test(boolean ok){if(!ok)throw new AssertionError("check "+(cases+1));cases++;}
    public static void main(String[] args){
        Map<String,Rules> m=Rules.parse(Rules.DEFAULT);
        Rules r=m.get("youqu.android.todesk");
        test(m.size()==1&&r!=null&&Rules.encode(m).equals(Rules.DEFAULT));
        test(r.action(117,0)==1001&&r.action(118,0)==1002);
        test(r.rewriteMeta(0x30000)==0&&r.rewriteMeta(0x50000)==0);
        test(r.rewriteMeta(0x30041)==0x41&&r.rewriteMeta(0x70000)==0);
        test(Rules.scan(140)==68&&Rules.scan(141)==87&&Rules.scan(142)==88);
        test(Rules.standard().action(117,0)==117&&Rules.standard().action(118,0)==118);
        test(r.action(33,0x30000)==33&&r.action(33,0x50000)==33);
        test(r.action(33,0)==0&&r.action(61,2)==0&&r.action(26,0x30000)==0);
        test(r.action(3,0x50000)==0&&r.action(24,0x50000)==0);
        test(r.action(61,0x10000)==61);
        r.keys.remove(118);test(r.action(33,0x50000)==0&&r.action(33,0x30000)==33);
        r.keys.put(117,113);
        test(r.rewriteMeta(0x30000)==0x3000);
        test(r.rewriteMeta(0x30041)==0x3041);
        test(r.rewriteMeta(0x70000)==0x53000);
        test(r.rewriteMeta(0)==0);
        test(Rules.scan(117)==125&&Rules.scan(118)==126&&Rules.scan(33)==18);
        test(Rules.parse("a.b=26:26,3:3,42:26,abc:no").get("a.b").keys.isEmpty());
        test(Rules.parse("").isEmpty()&&Rules.parse(Rules.SELF+"=117:117").isEmpty());
        for(int i=0;i<8;i++)for(int j=0;j<8;j++){
            Rules key=new Rules();key.keys.put(Rules.MOD[i],Rules.MOD[j]);
            test(key.rewriteMeta(Rules.SIDE[i]|Rules.BASE[i])==(Rules.SIDE[j]|Rules.BASE[j]));
        }
        System.out.println(cases+" checks passed");
    }
}

