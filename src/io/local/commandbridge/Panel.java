package io.local.commandbridge;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;

abstract class Panel extends Activity {
    static final int INK=0xff162c37, MUTED=0xff526876, GREEN=0xff006958, SOFT=0xffe2f4ed, WHITE=0xffffffff;
    LinearLayout root;
    int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    GradientDrawable bg(int color,int radius){GradientDrawable d=new GradientDrawable(); d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    LinearLayout box(boolean row){
        LinearLayout l=new LinearLayout(this);l.setOrientation(row?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
        if(row)l.setGravity(Gravity.CENTER_VERTICAL);return l;
    }
    TextView label(String txt,int size,int color,boolean bold){
        TextView v=new TextView(this);v.setText(txt);v.setTextColor(color);v.setTextSize(size);
        if(bold)v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        v.setLineSpacing(dp(2),1);v.setPadding(0,dp(3),0,dp(3));return v;
    }
    void space(LinearLayout l,int n){l.addView(new Space(this),1,dp(n));}
    void fill(LinearLayout l,View v){l.addView(v,new LinearLayout.LayoutParams(0,-2,1));}
    Button button(String t,boolean strong,View.OnClickListener click){
        Button b=new Button(this);b.setAllCaps(false);b.setText(t);b.setTextSize(15);
        b.setTextColor(strong?WHITE:GREEN);b.setBackground(bg(strong?GREEN:SOFT,12));
        b.setPadding(dp(15),dp(9),dp(15),dp(9));b.setMinHeight(dp(46));b.setMinimumHeight(dp(46));
        b.setMinWidth(0);b.setMinimumWidth(0);b.setOnClickListener(click);return b;
    }
    void startPage(String title,String desc){
        ScrollView sc=new ScrollView(this);sc.setFillViewport(true);
        FrameLayout frame=new FrameLayout(this);sc.addView(frame,new ScrollView.LayoutParams(-1,-2));
        root=box(false);int pad=dp(22);root.setPadding(pad,dp(26),pad,dp(42));
        frame.addView(root,new FrameLayout.LayoutParams(Math.min(dp(790),getResources().getDisplayMetrics().widthPixels),-2,Gravity.TOP|Gravity.CENTER_HORIZONTAL));
        root.addView(label(title,29,INK,true));root.addView(label(desc,15,MUTED,false));space(root,16);setContentView(sc);
    }
    LinearLayout card(){
        LinearLayout l=box(false);l.setBackground(bg(WHITE,18));int pad=dp(18);l.setPadding(pad,pad,pad,pad);root.addView(l);space(root,14);return l;
    }
    static String key(int k){
        switch(k){
            case 117:return "左 Command";
            case 118:return "右 Command";
            case 113:return "左 Ctrl";case 114:return "右 Ctrl";
            case 57:return "左 Alt";case 58:return "右 Alt";
            case 59:return "左 Shift";case 60:return "右 Shift";
            case 61:return "Tab";case 111:return "Esc";case 66:return "Enter";
            case 67:return "Backspace";case 112:return "Delete";case 62:return "空格";
            default:return KeyEvent.keyCodeToString(k).replace("KEYCODE_","").replace('_',' ');
        }
    }
}
