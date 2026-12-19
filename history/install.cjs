const fs=require("fs"),cp=require("child_process"),crypto=require("crypto");
const file=fs.readFileSync("work/build/CommandBridge.apk"),b64=file.toString("base64");
function run(cmd){return cp.execFileSync(process.execPath,["work/tablet.cjs",cmd],{encoding:"utf8"}).trim();}
const tmp=run("mktemp /data/local/tmp/cmdbridge-XXXXXX");
if(!/^\/data\/local\/tmp\/cmdbridge-[a-zA-Z0-9]+$/.test(tmp))throw Error("unexpected temp path "+tmp);
try{
 for(let i=0;i<b64.length;i+=6000){const r=run("echo "+b64.slice(i,i+6000)+" | base64 -d >> "+tmp);if(r)throw Error(r);}
 const digest=crypto.createHash("sha256").update(file).digest("hex");
 if(!run("sha256sum "+tmp).startsWith(digest))throw Error("transfer error");
 console.log("APK matched",digest);
 console.log(run("pm install -r --user 0 "+tmp));
}finally{run("rm -f "+tmp);}
