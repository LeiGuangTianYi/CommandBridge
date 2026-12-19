using System;
using System.Diagnostics;
using System.Drawing;
using System.Threading;
using System.Windows.Forms;
using System.Runtime.InteropServices;

// Only the F10, F11 and F12 keys enter the translation logic. No file or network I/O.
internal sealed class CommandBridge : Form {
    private const int Mark=0x79,LeftKey=0x7A,RightKey=0x7B;
    private const int LWin=0x5b,RWin=0x5c;
    private const int WindowMs=240;
    private const uint Self=0x43425231u;
    private delegate IntPtr KeyProc(int code,IntPtr wp,IntPtr lp);
    [DllImport("user32.dll",SetLastError=true)] private static extern IntPtr SetWindowsHookEx(int type, KeyProc fn, IntPtr mod, uint threadId);
    [DllImport("kernel32.dll",CharSet=CharSet.Unicode)] private static extern IntPtr GetModuleHandle(string name);
    [DllImport("user32.dll")] private static extern bool UnhookWindowsHookEx(IntPtr h);
    [DllImport("user32.dll")] private static extern IntPtr CallNextHookEx(IntPtr h,int code,IntPtr wp,IntPtr lp);
    [DllImport("user32.dll")] private static extern void keybd_event(byte key, byte scan, uint flags, UIntPtr extra);
    [StructLayout(LayoutKind.Sequential)] private struct K {public int key,scan,flags,time;public UIntPtr extra;}
    private readonly KeyProc handler;
    private IntPtr hook;
    private bool paused=false,hasDesk=false,closing=false,armed=false,consumed=false,restored=false;
    private int start,deskCheck;
    private int[] held={0,0},counts={0,0};
    private readonly Label status=new Label(),counter=new Label();
    private readonly NotifyIcon tray=new NotifyIcon();
    private readonly Button toggle=new Button();
    private readonly System.Windows.Forms.Timer timer=new System.Windows.Forms.Timer();
    private static readonly IntPtr Block=new IntPtr(1);
    private static int Age(int t){return unchecked(Environment.TickCount-t);}
    static string trace=""; static void Emit(int key,bool down){trace+=key+(down?"+":"-");}
    private void Finish(int side){
        if(held[side]!=0)Emit(side==0?LWin:RWin,false);
        held[side]=0;
    }
    private void ResetKeys(){
        Finish(0);Finish(1);
        if(restored)Emit(Mark,false);
        armed=consumed=restored=false;
    }
    private void RestoreMarker(){
        if(armed){armed=false;restored=true;Emit(Mark,true);}
    }
    private IntPtr Translate(int code,IntPtr wp,IntPtr lp){
        if(code<0 || paused || !hasDesk)return IntPtr.Zero;
        try{
            int vk=Marshal.ReadInt32(lp);
            if(vk<Mark || vk>RightKey)return IntPtr.Zero;
            K data=(K)Marshal.PtrToStructure(lp,typeof(K));
            if(data.extra.ToUInt64()==Self)return IntPtr.Zero;
            bool up=(data.flags&128)!=0;
            if(vk==Mark){
                if(!up){
                    if(restored)return IntPtr.Zero;
                    if(!armed&&!consumed){start=Environment.TickCount;armed=true;}
                    return Block;
                }
                if(consumed){consumed=false;return Block;}
                if(armed){armed=false;Emit(Mark,true);Emit(Mark,false);return Block;}
                if(restored){restored=false;Emit(Mark,false);return Block;}
            }else{
                int side=vk-LeftKey;
                if(held[side]!=0){if(up)Finish(side);return Block;}
                if(!up && armed && Age(start)<=WindowMs){
                    armed=false;consumed=true;
                    held[side]=Environment.TickCount|1;
                    counts[side]++;
                    Emit(side==0?LWin:RWin,true);
                    return Block;
                }
            }
        }catch{ResetKeys();}
        return IntPtr.Zero;
    }
    CommandBridge(){}
    bool Key(int vk, bool up){
        K info=new K{key=vk,flags=up?128:0};
        IntPtr data=Marshal.AllocHGlobal(Marshal.SizeOf(info));
        try {Marshal.StructureToPtr(info,data,false);return Translate(0,IntPtr.Zero,data)==Block;}
        finally {Marshal.FreeHGlobal(data);}
    }
    void Verify(bool cond){if(!cond)throw new Exception("check failed "+trace);}
    static void Main(){
        var t=(CommandBridge)System.Runtime.Serialization.FormatterServices.GetUninitializedObject(typeof(CommandBridge));
        t.held=new int[2];t.counts=new int[2];t.hasDesk=true;
        foreach(int side in new int[]{0,1}){
            trace="";int f=LeftKey+side;
            t.Verify(!t.Key(f,false)&&!t.Key(f,true));
            t.Verify(t.Key(Mark,false)&&t.Key(f,false)&&t.Key(Mark,true));
            t.Verify(t.Key(f,false)); t.Verify(!t.Key(0x45,false));t.Verify(!t.Key(0x45,true));t.Verify(t.Key(f,true));
            t.Verify(trace==(side==0?"91+91-":"92+92-"));
            t.Verify(t.counts[side]==1);
        }
        trace="";t.Key(Mark,false);t.Key(Mark,true);t.Verify(trace=="121+121-");
        trace="";t.Key(Mark,false);t.Key(LeftKey,false);t.Key(Mark,true);t.ResetKeys();t.Verify(trace=="91+91-");
        t.hasDesk=false;t.Verify(!t.Key(Mark,false));
        Console.WriteLine("Win relay state simulation passed. No OS input emitted.");
    }
}
