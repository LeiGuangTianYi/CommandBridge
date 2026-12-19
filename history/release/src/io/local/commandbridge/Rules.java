package io.local.commandbridge;

import java.util.*;

// Android KeyEvent numbers. The rule engine is also tested on a desktop JVM.
final class Rules {
    static final String SELF="io.local.commandbridge", DEFAULT="youqu.android.todesk=117:1001,118:1002";
    static final int LEFT=117, RIGHT=118, BLOCK=-1, PC_LEFT=1001, PC_RIGHT=1002;
    static final int[] MOD={117,118,113,114,57,58,59,60};
    static final int[] SIDE={0x20000,0x40000,0x2000,0x4000,16,32,64,128};
    static final int[] BASE={0x10000,0x10000,0x1000,0x1000,2,2,1,1};
    static final int[] SCAN={125,126,29,97,56,100,42,54};
    static final int[] OTHERS={61,111,62,66,67,112,122,123,92,93,19,20,21,22,124,68,69,70,71,72,73,74,75,76,55,56,115,116,120,121};
    static final int[] LETTER_SCANS={30,48,46,32,18,33,34,35,23,36,37,38,50,49,24,25,16,19,31,20,22,47,17,45,21,44};
    static final int[] OTHER_SCANS={15,1,57,28,14,111,102,107,104,109,103,108,105,106,110,41,12,13,26,27,43,39,40,53,51,52,58,70,99,119};
    final LinkedHashMap<Integer,Integer> keys=new LinkedHashMap<>();
    static int idx(int k){for(int i=0;i<MOD.length;i++) if(MOD[i]==k)return i;return -1;}
    static int scan(int k){
        int i=idx(k);if(i>=0)return SCAN[i];
        if(k>=29&&k<=54)return LETTER_SCANS[k-29];
        if(k>=7&&k<=16)return k==7?11:k-6;
        if(k>=131&&k<=142)return k<141?k-72:k-54;
        for(i=0;i<OTHERS.length;i++)if(OTHERS[i]==k)return OTHER_SCANS[i];
        return 0;
    }
    static boolean valid(int a,int b){return scan(a)>0&&(b==BLOCK||(idx(a)>=0 && (b==PC_LEFT||b==PC_RIGHT))||(scan(b)>0 && (idx(a)>=0)==(idx(b)>=0)));}
    static Rules standard(){Rules r=new Rules();r.keys.put(LEFT,LEFT);r.keys.put(RIGHT,RIGHT);return r;}
    static LinkedHashMap<String,Rules> parse(String str){
        LinkedHashMap<String,Rules> out=new LinkedHashMap<>();
        if(str==null || str.length()>32768)return out;
        for(String line:str.split(";")){
            String[] p=line.split("=",-1);
            if(p.length!=2||p[0].length()>200||!p[0].matches("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+")||SELF.equals(p[0]))continue;
            Rules r=new Rules();
            for(String entry:p[1].split(",")){
                String[] parts=entry.split(":");
                if(parts.length==2)try{
                    int a=Integer.parseInt(parts[0]),b=Integer.parseInt(parts[1]);
                    if(valid(a,b))r.keys.put(a,b);
                }catch(NumberFormatException ignored){}
            }
            out.put(p[0],r);
        }
        return out;
    }
    static String encode(Map<String,Rules> map){
        StringJoiner lines=new StringJoiner(";");
        for(Map.Entry<String,Rules> app:map.entrySet()){
            StringJoiner pairs=new StringJoiner(",");
            for(Map.Entry<Integer,Integer> e:app.getValue().keys.entrySet())pairs.add(e.getKey()+":"+e.getValue());
            lines.add(app.getKey()+"="+pairs);
        }
        return lines.toString();
    }
    // 0 = use system policy, -1 = consume, positive = forward
    int action(int code,int state){
        if(scan(code)==0)return 0;
        Integer direct=keys.get(code);
        if(direct!=null)return direct;
        for(int i=0;i<MOD.length;i+=2){
            if((state&SIDE[i])!=0 && keys.containsKey(MOD[i]))return code;
            if((state&SIDE[i+1])!=0 && keys.containsKey(MOD[i+1]))return code;
            if((state&(SIDE[i]|SIDE[i+1]))==0&&(state&BASE[i])!=0&&keys.containsKey(MOD[i])&&keys.containsKey(MOD[i+1]))return code;
        }
        return 0;
    }
    int rewriteMeta(int state){
        int next=state;
        for(int i=0;i<MOD.length;i++){
            if((state&SIDE[i])!=0) next&=~(SIDE[i]|BASE[i]);
        }
        for(int i=0;i<MOD.length;i++){
            if((state&SIDE[i])==0)continue;
            Integer to=keys.get(MOD[i]);
            int j=to==null?i:idx(to);
            if(j>=0) next|=SIDE[j]|BASE[j];
        }
        return next;
    }
    boolean remaps(){for(Map.Entry<Integer,Integer> e:keys.entrySet())if(!e.getKey().equals(e.getValue()))return true;return false;}
}

