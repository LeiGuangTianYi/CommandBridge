const cp=require("child_process");
function run(cmd){return cp.execFileSync(process.execPath,["work/tablet.cjs",cmd],{encoding:"utf8",maxBuffer:4*1024*1024}).trim();}
if(process.argv[2])console.log(run(process.argv[2]));
let top=run("dumpsys window | grep -m1 'mCurrentFocus=' 2>/dev/null");
console.log(top);
if(!/youqu.android.todesk|io.local.commandbridge|com.android.shell|lsposed|packageinstaller|com.oplus.safecenter|com.android.permissioncontroller|com.android.settings|com.oplus.appdetail|android\/org.lsposed/i.test(top))process.exit(0);
let s=run('uiautomator dump /dev/tty 2>/dev/null');
if(!s.includes('<node'))console.log(s.slice(0,180));
for (let m of s.matchAll(/<node [^>]+>/g)){
 let info={};for(let a of m[0].matchAll(/([\w-]+)="([^"]*)"/g))info[a[1]]=a[2];
 let t=(info.text||info['content-desc']||"").replace(/&#10;/g," ");
 let id=info['resource-id']?.split('/').pop()||"";
 if(!t&&!id&&info.checkable!=="true")continue;
 if(process.argv[3]&&!new RegExp(process.argv[3],"i").test(t+" "+id))continue;
 if(t||info.checkable=="true"||info.clickable=="true")console.log((info.checkable=="true"?info.checked+" ":"")+t.slice(0,85)+" "+id+" "+info.bounds);
}

