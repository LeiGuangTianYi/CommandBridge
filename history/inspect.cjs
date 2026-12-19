const fs=require('fs'),filter=new RegExp(process.argv[2]),lines=new RegExp(process.argv[3]||'.');
for(let file of ['oplus-services/classes','services/classes2','services/classes3']){
 let show=false;
 for(let l of fs.readFileSync('work/'+file+'.txt','utf8').split('\n')){
 if(l.includes('|['))show=filter.test(l);
 if(l.includes('      catches'))show=false;
 if(show&&l.includes('|')&&(l.includes('|[')||lines.test(l))) console.log(l.slice(l.indexOf('|')+1).replace(/ \/\/.*/,''));
 }
}
