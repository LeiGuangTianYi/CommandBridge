package io.local.commandbridge;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.os.*;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;

public final class MainActivity extends Panel {
    LinkedHashMap<String,Rules> apps;
    TextView status;
    private final Handler handler=new Handler(Looper.getMainLooper());
    protected void onCreate(Bundle s){
        super.onCreate(s);
        apps=Rules.parse(ConfigProvider.read(this));
        render();
    }
    protected void onResume(){
        super.onResume();
        BootRefresh.sync(this);ConfigProvider.refresh(this);
        handler.post(poll);
    }
    protected void onPause(){super.onPause();handler.removeCallbacks(poll);}
    private final Runnable poll=new Runnable(){
        public void run(){
            SharedPreferences pref=ConfigProvider.prefs(MainActivity.this);
            boolean ready=pref.getInt("boot",-2)==ConfigProvider.boot(MainActivity.this)&&ConfigProvider.read(MainActivity.this).equals(pref.getString("ack","?"));
            if(ready){
                status.setText("系统框架已读取配置　·　"+pref.getInt("apps",0)+" 个应用");status.setTextColor(GREEN);
            }else{
                status.setText("等待系统框架读取配置。首次使用请在 LSPosed 勾选系统框架并重启。");status.setTextColor(0xff8a5100);
            }
            handler.postDelayed(this,1400);
        }
    };
    void save(){
        ConfigProvider.prefs(this).edit().putString("rules",Rules.encode(apps)).apply();
        BootRefresh.sync(this);ConfigProvider.refresh(this);render();
    }
    String title(String pkg){
        try{PackageManager p=getPackageManager();return p.getApplicationLabel(p.getApplicationInfo(pkg,0)).toString();}
        catch(Exception e){return pkg+"（未安装）";}
    }
    String effect(int a,int b){
        if(b==Rules.PC_LEFT)return "左 Win · 电脑中转";if(b==Rules.PC_RIGHT)return "右 Win · 电脑中转";if(b==Rules.BLOCK)return "屏蔽";
        if(a==b){if(a==117)return "左 Win · 直通";if(a==118)return "右 Win · 直通";return "原键直通";}
        return b==117?"左 Win":b==118?"右 Win":key(b);
    }
    void render(){
        startPage("Command 直通","按当前输入窗口匹配应用。仅处理外接实体键盘，未列出的应用沿用系统快捷键。");
        LinearLayout tools=box(true);
        status=label("正在检查配置…",14,GREEN,true);fill(tools,status);
        tools.addView(button("按键测试",false,v->startActivity(new Intent(this,TestActivity.class))));
        root.addView(tools);space(root,20);
        for(Map.Entry<String,Rules> entry:apps.entrySet()){
            String pkg=entry.getKey();Rules r=entry.getValue();
            LinearLayout c=card(),head=box(true);
            fill(head,label(title(pkg),22,INK,true));
            head.addView(button("移除应用",false,v->new AlertDialog.Builder(this).setTitle("移除 "+title(pkg)+"？").setMessage("该应用中的所有按键将恢复系统行为。")
            .setPositiveButton("移除",(d,x)->{apps.remove(pkg);save();}).setNegativeButton("取消",null).show()));
            c.addView(head);c.addView(label(pkg,13,MUTED,false));space(c,10);
            for(Map.Entry<Integer,Integer> pair:r.keys.entrySet()){
                int a=pair.getKey(),b=pair.getValue();
                View line=new View(this);line.setBackgroundColor(0xffe9edef);c.addView(line,-1,dp(1));
                LinearLayout row=box(true);row.setPadding(0,dp(14),0,dp(14));
                fill(row,label(key(a),17,INK,true));row.addView(label(effect(a,b)+"   ›",16,GREEN,true));
                row.setClickable(true);row.setFocusable(true);row.setOnClickListener(v->chooseEffect(r,a));c.addView(row);
            }
            space(c,6);c.addView(button("＋ 添加按键",false,v->chooseKey(r)));
            if(r.keys.containsValue(1001)||r.keys.containsValue(1002))c.addView(label("电脑中转需要在 Windows 运行 CommandBridge。连接后直接使用 Command，无需按 Fn。",14,GREEN,false));
        }
        root.addView(button("＋ 选择应用",true,v->chooseApp()));space(root,18);
        root.addView(label("使用说明",17,INK,true));
        root.addView(label("点击按键可更改映射或恢复系统处理。直通会把该键及它参与的组合键交给应用，远端如何响应取决于远控软件。",14,MUTED,false));
        root.addView(label("在 LSPosed 只勾选「系统框架」，不要勾选 ToDesk。修改后自动保存。测试页仅测试平板直通，不测试电脑中转。",14,MUTED,false));
    }
    List<Integer> keys(){
        ArrayList<Integer> list=new ArrayList<>();
        for(int a:Rules.MOD)list.add(a);
        for(int a:Rules.OTHERS)list.add(a);
        for(int i=131;i<=142;i++)list.add(i);
        for(int i=29;i<=54;i++)list.add(i);
        for(int i=7;i<=16;i++)list.add(i);
        return list;
    }
    void chooseKey(Rules r){
        List<Integer> ids=keys();ids.removeAll(r.keys.keySet());String[] labels=new String[ids.size()];
        for(int i=0;i<ids.size();i++)labels[i]=key(ids.get(i));
        new AlertDialog.Builder(this).setTitle("选择外接键盘上的按键").setItems(labels,(d,n)->chooseEffect(r,ids.get(n))).show();
    }
    void chooseEffect(Rules r,int a){
        List<Integer> ids=new ArrayList<>();List<String> text=new ArrayList<>();
        if(Rules.idx(a)>=0){ids.add(1001);text.add("左 Win · 电脑中转");ids.add(1002);text.add("右 Win · 电脑中转");}ids.add(a);text.add(effect(a,a));
        ids.add(0);text.add("恢复系统处理 · 删除本条");
        ids.add(-1);text.add("屏蔽此键");
        for(int k:keys())if(a!=k&&Rules.valid(a,k)){ids.add(k);text.add("改为 "+effect(a,k));}
        new AlertDialog.Builder(this).setTitle(key(a)+" 的处理方式").setItems(text.toArray(new String[0]),(d,n)->{
            int b=ids.get(n);
            if(b==0)r.keys.remove(a);else r.keys.put(a,b);
            save();
        }).show();
    }
    void chooseApp(){
        LinearLayout l=box(false);int pad=dp(18);l.setPadding(pad,0,pad,0);
        EditText q=new EditText(this);q.setHint("搜索应用名或包名");q.setSingleLine(true);l.addView(q);
        ListView lv=new ListView(this);l.addView(lv,-1,dp(330));
        Map<String,String> options=new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        PackageManager pm=getPackageManager();
        Intent intent=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        for(ResolveInfo ri:pm.queryIntentActivities(intent,0)){
            String pkg=ri.activityInfo.packageName;
            if(pkg.equals(Rules.SELF)||apps.containsKey(pkg)||ri.activityInfo.applicationInfo.uid<10000)continue;
            options.put(ri.loadLabel(pm)+"\n"+pkg,pkg);
        }
        ArrayAdapter<String> ad=new ArrayAdapter<>(this,android.R.layout.simple_list_item_1,new ArrayList<>(options.keySet()));
        lv.setAdapter(ad);
        q.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int a,int b,int c){}
            public void onTextChanged(CharSequence s,int a,int b,int c){}
            public void afterTextChanged(Editable s){
                String term=s.toString().toLowerCase(Locale.ROOT);ad.clear();
                for(String label:options.keySet())if(label.toLowerCase(Locale.ROOT).contains(term))ad.add(label);
            }
        });
        AlertDialog dia=new AlertDialog.Builder(this).setTitle("添加应用 · 默认启用左右 Command").setView(l).setNegativeButton("取消",null).create();
        lv.setOnItemClickListener((v,row,n,id)->{String pkg=options.get(ad.getItem(n));apps.put(pkg,pkg.equals("youqu.android.todesk")?Rules.parse(Rules.DEFAULT).get(pkg):Rules.standard());dia.dismiss();save();});
        dia.show();
    }
}


