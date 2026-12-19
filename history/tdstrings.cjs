const buf=require("fs").readFileSync('work/tdstrings.arsc');
for(const enc of ['utf8','utf16le']){
let matches=buf.toString(enc).split(/[\u0000-\u001f\ufffd]+/g).filter(x=>x.length<180&&/外接键盘|物理键盘|键盘映射|键位映射|修饰键|映射.*键盘|快捷键映射|外设键盘|键盘设置|蓝牙键盘|键盘模式|按键映射|快捷键设置|[Ww]in键|[Cc]ommand键|组合键|[Kk]eyboard [Mm]apping/.test(x));
console.log([...new Set(matches)].slice(0,55).join('\n'));
}
