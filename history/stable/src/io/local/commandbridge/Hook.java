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
    private static final AtomicBoolean installed=new AtomicBoolean(), warning=new AtomicBoolean(),leftSeen=new AtomicBoolean(),rightSeen=new AtomicBoolean();
    private static volatile Map<Integer,Rules> active=Collections.emptyMap();
    private static volatile int testUid=-1;

    private static final Rules TEST=Rules.standard();

    private static void warn(Throwable e){
        if(warning.compareAndSet(false,true))XposedBridge.log(TAG+"policy unchanged on error: "+e.getClass().getSimpleName()+" "+e.getMessage());
    }
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam p) {
        try{
            if("android".equals(p.packageName)||"system".equals(p.packageName)){
                if(!installed.compareAndSet(false,true))return;
                installSystem(p.classLoader);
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
                    watch(ctx);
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
                    if(action==0 || (!test && (e.getDeviceId()<0 || ((int)p.args[2]&0x01000000)!=0 || !physical(e))))return;
                    Object policy=XposedHelpers.getObjectField(service,"mPolicy");
                    if(!Boolean.FALSE.equals(XposedHelpers.callMethod(policy,"keyguardOn")))return;
                    if(test||!r.remaps()){p.setResult(0L);return;}
                    if(action==Rules.BLOCK){p.setResult(-1L);return;}
                    int adjusted=r.rewriteMeta(e.getMetaState());
                    if(action==e.getKeyCode()&&adjusted==e.getMetaState()){p.setResult(0L);return;}
                    Object ims=XposedHelpers.getObjectField(service,"mInputManager");
                    int kind=e.getAction();
                    if(action==Rules.PC_LEFT||action==Rules.PC_RIGHT){
                        p.setResult(-1L);
                        if(e.getRepeatCount()!=0 && kind==KeyEvent.ACTION_DOWN)return;
                        int fn=action==Rules.PC_LEFT?141:142;
                        if(kind==KeyEvent.ACTION_DOWN){
                            // Marker down, side key down, marker up. Keep side key held until actual Command up.
                            if(send(ims,uid,e,140,0,adjusted)){
                                if((fn==141?leftSeen:rightSeen).compareAndSet(false,true))XposedBridge.log(TAG+"first relay accepted: "+(fn==141?"left":"right"));
                                try{send(ims,uid,e,fn,0,adjusted);}
                                finally{send(ims,uid,e,140,1,adjusted);}
                            }
                        }else send(ims,uid,e,fn,1,adjusted);
                    }else{
                        if(send(ims,uid,e,action,kind,adjusted))p.setResult(-1L);
                    }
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
    private static void watch(Context c){
        HandlerThread thread=new HandlerThread("CommandConfig",android.os.Process.THREAD_PRIORITY_BACKGROUND);
        thread.start();
        Handler h=new Handler(thread.getLooper());
        Runnable load=new Runnable(){
            int retries=0;
            public void run(){
                try{
                    UserManager um=(UserManager)c.getSystemService(Context.USER_SERVICE);
                    if(!um.isUserUnlocked()){h.postDelayed(this,3000);return;}
                    String str=null;
                    boolean preset=false;
                    try{
                        Bundle b=c.getContentResolver().call(URI,"rules",null,null);
                        str=b==null?null:b.getString("rules");
                    }catch(RuntimeException unavailable){}
                    if(str==null){
                        ComponentName marker=new ComponentName(Rules.SELF,Rules.SELF+".BootRefresh$StockRules");
                        if(c.getPackageManager().getComponentEnabledSetting(marker)!=PackageManager.COMPONENT_ENABLED_STATE_ENABLED)
                            throw new IllegalStateException("configuration unavailable; retry pending");
                        str=Rules.DEFAULT;
                        preset=true;
                    }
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
                    if(preset){
                        if(retries++==0)XposedBridge.log(TAG+"confirmed ToDesk preset loaded; waiting for provider");
                        h.postDelayed(this,retries<=4?15000:300000);
                        return;
                    }
                    retries=0;
                    Bundle ack=new Bundle();ack.putInt("count",map.size());
                    try{c.getContentResolver().call(URI,"active",str,ack);}catch(RuntimeException ignored){}
                    XposedBridge.log(TAG+"configuration loaded, apps="+map.size());
                }catch(Throwable t){
                    if(++retries==4)XposedBridge.log(TAG+"waiting for app to load rules");
                    h.postDelayed(this,retries<5?7000:60000);
                }
            }
        };
        h.post(()->{
            try{
                c.getContentResolver().registerContentObserver(URI,false,new ContentObserver(h){
                    public void onChange(boolean selfChange){h.removeCallbacks(load);h.postDelayed(load,150);}
                });
                {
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
            h.postDelayed(load,5000);
        });
    }
    // Use Android asynchronous, UID-targeted input dispatch. Never fall back to an arbitrary focused app.
    private static boolean send(Object ims,int uid,KeyEvent src,int code,int action,int state){
        long time=SystemClock.uptimeMillis();
        KeyEvent event=new KeyEvent(Math.min(src.getDownTime(),time),time,action,code,
                action==0?src.getRepeatCount():0,state,KeyCharacterMap.VIRTUAL_KEYBOARD,
                Rules.scan(code),src.isCanceled()?KeyEvent.FLAG_CANCELED:0,InputDevice.SOURCE_KEYBOARD);
        Object result=XposedHelpers.callMethod(ims,"injectInputEventToTarget",new Class<?>[]{InputEvent.class,int.class,int.class},event,0,uid);
        if(!Boolean.TRUE.equals(result))warn(new IllegalStateException("key delivery declined"));
        return Boolean.TRUE.equals(result);
    }
}

