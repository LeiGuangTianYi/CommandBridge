const net=require('net');
const sock=net.createConnection({host:"127.0.0.1",port:15037});
sock.on("connect",()=>sock.write("000ehost:devices-l"));
sock.on("data",s=>{console.log(s.toString());});
sock.setTimeout(2500,()=>sock.destroy());
sock.on("error",()=>console.log("ADB offline"));
