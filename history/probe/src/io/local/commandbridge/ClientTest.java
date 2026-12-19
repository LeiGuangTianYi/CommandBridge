package io.local.commandbridge;
import android.app.*;
import android.view.*;
import android.os.*;
import java.lang.reflect.*;
import java.util.*;
import de.robv.android.xposed.*;

final class ClientTest {
    static int n=0;
    static boolean active=false,ready=false;
    static void note(String s){XposedBridge.log("[CB-Check] "+s);}
    static void in(KeyEvent e){
        if(!active||n>=16)return;
        int k=e.getKeyCode();if(k!=117&&k!=118&&k!=57&&k!=58)return;
        n++;
        note("receiver "+k+" action="+e.getAction()+" external="+Hook.physical(e));
    }
    static void start(Application a){
        note("client connected");
        a.registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks(){
            public void onActivityCreated(Activity ac, Bundle state){}
            public void onActivityStarted(Activity ac){}
            public void onActivityStopped(Activity ac){}
            public void onActivitySaveInstanceState(Activity ac,Bundle b){}
            public void onActivityDestroyed(Activity ac){}
            public void onActivityPaused(Activity ac){active=false;}
            public void onActivityResumed(Activity ac){
                active=ac.getClass().getName().equals("com.zuler.desktop.host_module.activity.RemoteActivity");
                if(!active||ready)return;
                ready=true;
                try{
                    Class<?> type=ac.getClass();
                    note("remote keyboard window ready");
                    for(Method m:type.getMethods()){
                        if(m.getDeclaringClass().getName().startsWith("android."))continue;
                        if(m.getName().toLowerCase(Locale.ROOT).contains("key") || Arrays.asList(m.getParameterTypes()).contains(KeyEvent.class))
                            note("keyboard method "+m.toString());
                    }
                    Method dispatch=type.getMethod("dispatchKeyEvent",KeyEvent.class);
                    XposedBridge.hookMethod(dispatch,new XC_MethodHook(){
                        protected void afterHookedMethod(MethodHookParam p){
                            if(!active||n>15)return;
                            int k=((KeyEvent)p.args[0]).getKeyCode();
                            if(k==117||k==118||k==57||k==58)note("dispatch "+k+" handled="+p.getResult());
                        }
                    });
                    if(ac.getWindow().getCurrentFocus()!=null)note("focus view "+ac.getWindow().getCurrentFocus().getClass().getName());
                }catch(Throwable e){note(e.getClass().getName());}
            }
        });
    }
}
