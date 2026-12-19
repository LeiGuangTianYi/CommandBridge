const cp=require("child_process");
const txt=cp.execFileSync(process.execPath,["work/tablet.cjs","uiautomator dump /dev/tty 2>/dev/null"],{encoding:'utf8',maxBuffer:6000000});
for(let m of txt.matchAll(/<node [^>]+>/g)){
 let i={};for(let a of m[0].matchAll(/([\w-]+)="([^"]*)"/g))i[a[1]]=a[2];
 if(i.package!=="youqu.android.todesk")continue;
 let id=i['resource-id'].split('/').pop(), t=i.text||i['content-desc']||"";
 if(/keyboard|key_|_key|shortcut|keyboard|input|float|fold|expand|panel|toolbar/i.test(id)||/^(Win|F1|键盘|电脑键盘|快捷键|手机键盘|游戏键盘|办公键盘|组合键|Ctrl|Alt|虚拟键盘|切换键盘|收起)$/.test(t))console.log(id,/^[A-Za-z0-9]{1,7}$|键盘|快捷键|组合键/.test(t)?t.slice(0,10):"",i.bounds);
}
