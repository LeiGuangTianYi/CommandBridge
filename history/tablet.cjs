const net = require("node:net");
const sock = net.createConnection({host:"127.0.0.1", port:15037});
let buf=Buffer.alloc(0), step=0;
function send(s) { sock.write(Buffer.byteLength(s).toString(16).padStart(4,'0')+s); }
let cmd=process.argv.slice(2).join(" ");
sock.on("connect",()=>send("host:transport:8c4b0085"));
sock.on("data", chunk => {
 if(step==2) return process.stdout.write(chunk);
 buf=Buffer.concat([buf,chunk]);
 if(buf.length<4) return;
 let status=buf.toString("ascii",0,4);
 if(status!=="OKAY"){
    if(buf.length<8||buf.length<8+parseInt(buf.toString("ascii",4,8),16))return;
    console.error(buf.toString("utf8",8)); process.exit(1);
 }
 buf=buf.subarray(4);
 step++;
 if(step==1) send("shell:"+cmd);
 else if(buf.length) process.stdout.write(buf);
});
sock.on("error",e=>{ console.error(e.message); process.exitCode=1; });
sock.setTimeout(145000,()=>sock.destroy(new Error("timeout")));

