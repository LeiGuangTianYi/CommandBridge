const https=require('https'),fs=require('fs');
function read(url,timeout=13000){return new Promise((resolve,reject)=>{
 let req=https.get(url,{headers:{'User-Agent':'Android-Keyboard-Review'}},res=>{
 let acc=[];res.on("data",chunk=>acc.push(chunk));res.on('end',()=>{ if(res.statusCode==200)resolve(Buffer.concat(acc));else reject(new Error('status '+res.statusCode))})
 });req.setTimeout(timeout,()=>req.destroy(new Error("timeout")));req.on("error",reject);
});}
async function fetchrepo(repo){
 let name=repo.split('/')[1];let tree=JSON.parse((await read('https://api.github.com/repos/'+repo+'/git/trees/main?recursive=1')).toString());
 let paths=tree.tree.map(o=>o.path).filter(p=>/\.(kt|java)$|LICENSE$|AndroidManifest.xml$|module.prop$/.test(p));
 console.log(name,tree.sha,paths.join('\n'));
 fs.writeFileSync("work/"+name+"-tree.json",JSON.stringify(tree));
 await Promise.all(paths.filter(s=>name.includes('oplus')||/Hook|Keyboard|^LICENSE/i.test(s)).map(async path=>{
 if(!/^[a-zA-Z0-9./_-]+$/.test(path)||path.includes('..'))return;
 let data=await read('https://raw.githubusercontent.com/'+repo+'/'+tree.sha+'/'+path);
 fs.writeFileSync('work/'+name+'-'+path.split('/').pop(),data);
 }));
}
for(let s of ['himlijnn/oplus_keyboard_free','LazuliKao/RemoteMate'])fetchrepo(s).catch(e=>console.error(s,e.message));
