package io.local.commandbridge;

import android.os.*;
import android.view.KeyEvent;
import android.widget.*;

public final class TestActivity extends Panel {
    TextView left,right,combo;
    int l,r,combos;
    protected void onCreate(Bundle s){
        super.onCreate(s);
        startPage("按键测试","此页仅检查平板能否把左右 Command 和组合键交给应用，不会连接电脑。");
        LinearLayout c=card();
        c.addView(label("依次单按左右 Command，再按 Command + E",18,INK,true));space(c,10);
        left=label("左 Command　等待按键",17,MUTED,false);
        right=label("右 Command　等待按键",17,MUTED,false);
        combo=label("Command + E　等待按键",17,MUTED,false);
        c.addView(left);c.addView(right);c.addView(combo);
        space(c,12);c.addView(label("如果这里显示已收到，进入 ToDesk 控制桌面，再确认电脑能否打开开始菜单和文件资源管理器。",14,MUTED,false));
        root.addView(button("返回设置",true,v->finish()));
    }
    public boolean dispatchKeyEvent(KeyEvent e){
        int k=e.getKeyCode();boolean down=e.getAction()==0;
        if(k==117||k==118){
            TextView v=k==117?left:right;
            if(!down){if(k==117)l++;else r++;}
            v.setText(key(k)+"　"+(down?"按下":"已松开")+"  ·  "+(k==117?l:r)+" 次");
            v.setTextColor(GREEN);return true;
        }
        if(k==33&&e.isMetaPressed()){
            if(down&&e.getRepeatCount()==0)combos++;
            combo.setText("Command + E　已收到  ·  "+combos+" 次");combo.setTextColor(GREEN);return true;
        }
        return super.dispatchKeyEvent(e);
    }
}
