package io.local.commandbridge;

import android.content.*;
import android.content.pm.PackageManager;

// The public package state contains only one bit: whether the current rules
// exactly match this version's built-in ToDesk preset. No key history is stored.
public final class BootRefresh extends BroadcastReceiver {
    public static final class StockRules extends BroadcastReceiver {
        @Override public void onReceive(Context context,Intent intent){}
    }
    static void sync(Context c){
        ComponentName id=new ComponentName(c,StockRules.class);
        int wanted=Rules.DEFAULT.equals(ConfigProvider.read(c))?PackageManager.COMPONENT_ENABLED_STATE_ENABLED:PackageManager.COMPONENT_ENABLED_STATE_DISABLED;
        PackageManager pm=c.getPackageManager();
        if(pm.getComponentEnabledSetting(id)!=wanted)pm.setComponentEnabledSetting(id,wanted,PackageManager.DONT_KILL_APP);
    }
    @Override public void onReceive(Context c,Intent it){
        if(Intent.ACTION_BOOT_COMPLETED.equals(it.getAction())||Intent.ACTION_MY_PACKAGE_REPLACED.equals(it.getAction())){
            sync(c);
            ConfigProvider.refresh(c);
        }
    }
}
