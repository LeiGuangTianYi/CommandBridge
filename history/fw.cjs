const fs=require("fs"),cp=require("child_process"),rl=require('readline');
const filt=/\/(?:ViewRootImpl\$WindowInputEventReceiver|KeyInterceptionInfo|KeyEvent|SubPhoneWindowManager|OplusModifierShortcutManager|PhoneWindowManagerExtImpl|PhoneWindowManager|StrategyPadKeyBoardShortcut|WindowManagerService|WindowManagerService\$LocalService|InputManagerService|InputManagerCallback|WindowManagerInternal|InputManagerServiceExtImpl|OplusInputManagerService|WindowState|KeyGestureController|KeyCombinationManager|ModifierShortcutManager|InputKeyCallback);/;
(async()=>{
for(let file of process.argv.slice(2)){
 let prev='',selected=false,size=0;
 const p=cp.spawn(process.env.ANDROID_HOME+'\\build-tools\\34.0.0\\dexdump.exe',['-d','work/'+file+'.dex'],{stdio:['ignore','pipe','inherit']});
 const out=fs.createWriteStream('work/'+file+'.txt');
 for await (const line of rl.createInterface({input:p.stdout,crlfDelay:Infinity})){
 if(line.includes('Class descriptor  :')){
   selected=filt.test(line); if(selected)console.log(line);
 }
 if (selected) {out.write(line+'\n');size++;}
 }
 out.end();console.log(file,size);
}
})();


