package io.local.commandbridge;

import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import java.util.*;

public final class ConfigProvider extends ContentProvider {
    static final Uri URI=Uri.parse("content://"+Rules.SELF+".rules/active");
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("settings",Context.MODE_PRIVATE);}
    static String read(Context c){return prefs(c).getString("rules",Rules.DEFAULT);}
    static int boot(Context c){return Settings.Global.getInt(c.getContentResolver(),"boot_count",-1);}
    static void refresh(Context c){c.getContentResolver().notifyChange(URI,null,0);}
    public boolean onCreate(){
        SharedPreferences p=prefs(getContext());
        if(!p.getBoolean("relay12",false)){
            SharedPreferences.Editor e=p.edit().putBoolean("relay12",true);
            if("youqu.android.todesk=117:117,118:118".equals(p.getString("rules","")))e.putString("rules",Rules.DEFAULT);
            e.apply();
        }
        return true;
    }
    @Override public Bundle call(String method,String arg,Bundle extras){
        Context c=getContext();
        int uid=Binder.getCallingUid();
        String own=getCallingPackage();
        boolean sys=uid==1000;
        Bundle ans=new Bundle();
        if(sys && "active".equals(method)){
            prefs(c).edit().putInt("boot",boot(c)).putString("ack",arg)
                .putInt("apps",extras==null?0:extras.getInt("count")).apply();
            return ans;
        }
        if(!"rules".equals(method))return ans;
        String str=read(c);
        if(!sys){
            if(own==null)return ans;
            Rules r=Rules.parse(str).get(own);
            if(r==null)return ans;
            str=Rules.encode(Collections.singletonMap(own,r));
        }
        ans.putString("rules",str);
        return ans;
    }
    @Override public Cursor query(Uri u,String[] p,String s,String[] a,String sort){return null;}
    @Override public String getType(Uri u){return null;}
    @Override public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}
    @Override public int delete(Uri u,String s,String[] a){throw new UnsupportedOperationException();}
    @Override public int update(Uri u,ContentValues v,String s,String[] a){throw new UnsupportedOperationException();}
}

