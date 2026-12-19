const https=require('https'),fs=require('fs');
const read=(url,target,level=0)=>{const req = https.get(url,{headers:{"User-Agent":"Android-Keyboard-Review"}},res=>{
  if(res.statusCode>=300&&res.statusCode<400&&level<3&&res.headers.location?.startsWith('https://')) return read(res.headers.location,target,level+1);
  console.log(target,res.statusCode);if(res.statusCode==200)res.pipe(fs.createWriteStream("work/"+target));
});req.setTimeout(19000,()=>req.destroy(new Error("timeout")));req.on("error",e=>console.log(target,e.message));};
read('https://codeload.github.com/himlijnn/oplus_keyboard_free/zip/refs/heads/main','opfree.zip');
read('https://codeload.github.com/LazuliKao/RemoteMate/zip/refs/heads/main','remote.zip');
read('https://data.jsdelivr.com/v1/package/gh/himlijnn/oplus_keyboard_free@main','jsd.json');
read('https://cdn.jsdelivr.net/gh/himlijnn/oplus_keyboard_free@main/app/build.gradle.kts','op_build.txt');
read('https://raw.githubusercontent.com/himlijnn/oplus_keyboard_free/main/app/build.gradle.kts','op_build_raw.txt');
