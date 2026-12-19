package io.local.commandbridge;

import android.app.Application;
import android.content.*;
import android.content.pm.*;
import android.database.ContentObserver;
import android.net.Uri;
import android.os.*;
import android.view.*;
import de.robv.android.xposed.*;
import de.robv.android.xposed.callbacks.XC_LoadPackage;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

public final class Hook implements IXposedHookLoadPackage {
    static final Uri URI=Uri.parse("content://io.local.commandbridge.rules/active");
    static final String TAG="[CommandBridge] ";
    private static final AtomicBoolean installed=new AtomicBoolean(), warning=new AtomicBoolean();
    private static volatile Map<Integer,Rules> active=Collections.emptyMap();
    private static volatile int testUid=-1;
    private static volatile Rules local;
    private static final Rules TEST=Rules.standard();
    private static final String TEST_CLASS=Rules.SELF+".TestActivity";
    private static void warn(Throwable e){
        if(warning.compareAndSet(false,true))XposedBridge.log(TAG+"policy unchanged on error: "+e.getClass().getSimpleName()+" "+e.getMessage());
    }
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam p) {
        try{
            if("android".equals(p.packageName)||"system".equals(p.packageName)){
                if(!installed.compareAndSet(false,true))return;
                installSystem(p.classLoader);
            }else if(!Rules.SELF.equals(p.packageName)&&p.isFirstApplication && p.appInfo!=null && p.appInfo.uid>=10000){
                installClient(p.classLoader,p.packageName);
            }
        }catch(Throwable t){warn(t);}
    }
    private static void installSystem(ClassLoader loader){
        Class<?> wms=XposedHelpers.findClass("com.android.server.wm.WindowManagerService",loader);
        Class<?> callback=XposedHelpers.findClass("com.android.server.wm.InputManagerCallback",loader);
        XposedHelpers.findAndHookMethod(wms,"systemReady",new XC_MethodHook(){
            protected void afterHookedMethod(MethodHookParam p){
                try{
                    Context ctx=(Context)XposedHelpers.getObjectField(p.thisObject,"mContext");
                    watch(ctx,null);
                }catch(Throwable t){warn(t);}
            }
        });
        XposedHelpers.findAndHookMethod(callback,"interceptKeyBeforeDispatching",IBinder.class,KeyEvent.class,int.class,new XC_MethodHook(){
            protected void beforeHookedMethod(MethodHookParam p){
                try{
                    if(p.args[0]==null||testUid<0)return;
                    KeyEvent e=(KeyEvent)p.args[1];
                    if(e==null||!e.isFromSource(InputDevice.SOURCE_KEYBOARD)||Rules.scan(e.getKeyCode())==0)return;
                    if(e.getAction()!=KeyEvent.ACTION_DOWN&&e.getAction()!=KeyEvent.ACTION_UP)return;
                    Object service=XposedHelpers.getObjectField(p.thisObject,"mService");
                    // The platform's per-input-token snapshot accounts for split screen and dialogs.
                    Map<?,?> windows=(Map<?,?>)XposedHelpers.getObjectField(service,"mKeyInterceptionInfoForToken");
                    Object info=windows.get(p.args[0]);
                    if(info==null)return;
                    int uid=XposedHelpers.getIntField(info,"windowOwnerUid");
                    int type=XposedHelpers.getIntField(info,"layoutParamsType");
                    if(type<1||type>99)return;
                    boolean test=uid==testUid&&String.valueOf(XposedHelpers.getObjectField(info,"windowTitle")).endsWith("TestActivity");
                    Rules r=test?TEST:active.get(uid);
                    if(r==null)return;
                    int action=r.action(e.getKeyCode(),e.getMetaState());
                    if(action==0 || (!test&&!physical(e)))return;
                    Object policy=XposedHelpers.getObjectField(service,"mPolicy");
                    if(!Boolean.FALSE.equals(XposedHelpers.callMethod(policy,"keyguardOn")))return;
                    p.setResult(action==Rules.BLOCK?-1L:0L);
                }catch(Throwable t){warn(t);}
            }
        });
        XposedBridge.log(TAG+"window policy hook installed");
    }
    static boolean physical(KeyEvent e){
        InputDevice d=e.getDevice();
        return d!=null && !d.isVirtual() && d.isExternal() && d.supportsSource(InputDevice.SOURCE_KEYBOARD)
            && d.getKeyboardType()==InputDevice.KEYBOARD_TYPE_ALPHABETIC;
    }
    private static void watch(Context c,String client){
        HandlerThread thread=new HandlerThread("CommandConfig",android.os.Process.THREAD_PRIORITY_BACKGROUND);
        thread.start();
        Handler h=new Handler(thread.getLooper());
        Runnable load=new Runnable(){
            int retries=0;
            public void run(){
                try{
                    UserManager um=(UserManager)c.getSystemService(Context.USER_SERVICE);
                    if(!um.isUserUnlocked()){h.postDelayed(this,5000);return;}
                    Bundle b=c.getContentResolver().call(URI,"rules",null,null);
                    String str=b==null?null:b.getString("rules");
                    if(client!=null){local=Rules.parse(str).get(client);XposedBridge.log(TAG+"client settings loaded = "+(local!=null));return;}
                    if(str==null)throw new IllegalStateException("rules unavailable");
                    Map<Integer,Rules> map=new HashMap<>();
                    PackageManager pm=c.getPackageManager();
                    int self=pm.getApplicationInfo(Rules.SELF,0).uid;
                    for(Map.Entry<String,Rules> app:Rules.parse(str).entrySet()){
                        try{
                            int id=pm.getApplicationInfo(app.getKey(),0).uid;
                            String[] names=pm.getPackagesForUid(id);
                            if(id>=10000&&id<100000&&id!=self&&names!=null&&names.length==1&&app.getKey().equals(names[0]))map.put(id,app.getValue());
                        }catch(PackageManager.NameNotFoundException missing){}
                    }
                    active=map;
                    testUid=self;
                    retries=0;
                    Bundle ack=new Bundle();ack.putInt("count",map.size());
                    c.getContentResolver().call(URI,"active",str,ack);
                    XposedBridge.log(TAG+"configuration loaded, apps="+map.size());
                }catch(Throwable t){
                    if(client==null){active=Collections.emptyMap();testUid=-1;}else local=null;
                    if(++retries<=3)h.postDelayed(this,7000);
                    else warn(t);
                }
            }
        };
        h.post(()->{
            try{
                c.getContentResolver().registerContentObserver(URI,false,new ContentObserver(h){
                    public void onChange(boolean selfChange){h.removeCallbacks(load);h.postDelayed(load,150);}
                });
                if(client==null){
                    IntentFilter f=new IntentFilter();f.addAction(Intent.ACTION_PACKAGE_REMOVED);f.addAction(Intent.ACTION_PACKAGE_ADDED);f.addDataScheme("package");
                    c.registerReceiver(new BroadcastReceiver(){
                        public void onReceive(Context ctx,Intent it){
                            if(Intent.ACTION_PACKAGE_REMOVED.equals(it.getAction())){
                                int id=it.getIntExtra(Intent.EXTRA_UID,-1);
                                if(id==testUid){active=Collections.emptyMap();testUid=-1;return;}
                                if(active.containsKey(id)){Map<Integer,Rules> copy=new HashMap<>(active);copy.remove(id);active=copy;}
                            }
                            h.removeCallbacks(load);h.postDelayed(load,1200);
                        }
                    },f,null,h);
                }
            }catch(Throwable t){warn(t);}
            h.postDelayed(load,client==null?5000:0);
        });
    }
    // Only needed when one Android key is translated to a different key.
    // The unmodified Command keys require system framework scope alone.
    private static void installClient(ClassLoader loader,String pkg){
        if(!installed.compareAndSet(false,true))return;
        XposedHelpers.findAndHookMethod(Application.class,"attach",Context.class,new XC_MethodHook(){
            protected void afterHookedMethod(MethodHookParam p){
                try{Context ctx=(Context)p.args[0];if(pkg.equals(ctx.getPackageName())){watch(ctx,pkg);if("youqu.android.todesk".equals(pkg))ClientTest.start((Application)p.thisObject);}}catch(Throwable t){warn(t);}
            }
        });
        XposedHelpers.findAndHookMethod("android.view.ViewRootImpl$WindowInputEventReceiver",loader,"onInputEvent",InputEvent.class,new XC_MethodHook(){
            protected void beforeHookedMethod(MethodHookParam p){
                try{
                    if(p.args[0] instanceof KeyEvent && "youqu.android.todesk".equals(pkg)) ClientTest.in((KeyEvent)p.args[0]); Rules r=local;
                    if(r==null||!r.remaps()||!(p.args[0] instanceof KeyEvent))return;
                    KeyEvent e=(KeyEvent)p.args[0];
                    if(!e.isFromSource(InputDevice.SOURCE_KEYBOARD)||!physical(e))return;
                    int orig=e.getKeyCode(),state=e.getMetaState();
                    if(Rules.scan(orig)==0)return;
                    int to=r.action(orig,state);
                    if(to<=0)return;
                    if(to!=orig){
                        XposedHelpers.setIntField(e,"mKeyCode",to);
                        XposedHelpers.setIntField(e,"mScanCode",Rules.scan(to));
                    }
                    int updated=r.rewriteMeta(state);
                    if(updated!=state)XposedHelpers.setIntField(e,"mMetaState",updated);
                }catch(Throwable t){warn(t);}
            }
        });
    }
}

