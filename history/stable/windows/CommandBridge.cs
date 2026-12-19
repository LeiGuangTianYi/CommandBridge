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
    private static void Emit(int key,bool down){
        bool win=key==LWin||key==RWin;
        keybd_event((byte)key,win?(byte)key:(byte)0x44,(win?1u:0u)|(down?0u:2u),new UIntPtr(Self));
    }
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
        if(code<0 || paused || !hasDesk)return CallNextHookEx(hook,code,wp,lp);
        try{
            int vk=Marshal.ReadInt32(lp);
            if(vk<Mark || vk>RightKey)return CallNextHookEx(hook,code,wp,lp);
            K data=(K)Marshal.PtrToStructure(lp,typeof(K));
            if(data.extra.ToUInt64()==Self)return CallNextHookEx(hook,code,wp,lp);
            bool up=(data.flags&128)!=0;
            if(vk==Mark){
                if(!up){
                    if(restored)return CallNextHookEx(hook,code,wp,lp);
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
        return CallNextHookEx(hook,code,wp,lp);
    }
    private void UpdateDesk(){
        bool found=false;
        foreach(var p in Process.GetProcessesByName("ToDesk")){found=true;p.Dispose();}
        if(!found&&hasDesk)ResetKeys();
        hasDesk=found;deskCheck=Environment.TickCount;
    }
    private void Tick(){
        if(Age(deskCheck)>4000)UpdateDesk();
        if(armed&&Age(start)>WindowMs)RestoreMarker();
        if(consumed&&Age(start)>1800)consumed=false;
        if(restored&&Age(start)>12000){Emit(Mark,false);restored=false;}
        for(int i=0;i<2;i++)if(held[i]!=0&&Age(held[i])>12000)Finish(i);
        string txt=paused?"已暂停":!hasDesk?"等待 ToDesk 启动":"已启用   /   ToDesk";
        if(status.Text!=txt){status.Text=txt;tray.Text="Command 直通 · "+txt;}
        string n="左 Win  "+counts[0]+(held[0]!=0?"  按下":"  次")+"      右 Win  "+counts[1]+(held[1]!=0?"  按下":"  次");
        if(counter.Text!=n)counter.Text=n;
    }
    private void Toggle(){ResetKeys();paused=!paused;toggle.Text=paused?"继续":"暂停";Tick();}
    private void OpenPanel(){Show();WindowState=FormWindowState.Normal;Activate();}
    private void Quit(){closing=true;Close();}
    private Button Btn(string text,Action action){
        Button b=new Button{Text=text,Size=new Size(124,40),Margin=new Padding(5),BackColor=Color.White,FlatStyle=FlatStyle.Flat,ForeColor=Color.FromArgb(0,95,83)};
        b.FlatAppearance.BorderColor=Color.FromArgb(175,208,203);
        b.Click+=(s,e)=>action();return b;
    }
    public CommandBridge(bool trayMode){
        if(trayMode) Shown+=(s,e)=>BeginInvoke((Action)Hide);
        Text="Command 直通  ·  Windows";Font=new Font("Microsoft YaHei UI",11);
        ClientSize=new Size(584,298);FormBorderStyle=FormBorderStyle.FixedSingle;StartPosition=FormStartPosition.CenterScreen;
        MaximizeBox=false;BackColor=Color.FromArgb(242,248,247);Icon=SystemIcons.Application;
        var layout=new TableLayoutPanel{Dock=DockStyle.Fill,ColumnCount=1,RowCount=5,Padding=new Padding(18,9,18,12)};
        foreach(int size in new[]{25,18,21,15,21})layout.RowStyles.Add(new RowStyle(SizeType.Percent,size));
        status.Font=new Font(Font.FontFamily,19,FontStyle.Bold);status.ForeColor=Color.FromArgb(0,105,88);
        counter.Font=new Font(Font.FontFamily,14,FontStyle.Bold);
        var hints=new Label{Text="在平板的远控桌面上按 Command 或 Command + E。"};
        var tip=new Label{Text="保留 F10 + F11、F10 + F12 两组快捷键用于中转。",ForeColor=Color.DimGray,Font=new Font(Font.FontFamily,10)};
        foreach(Label l in new[]{status,hints,counter,tip}){l.Dock=DockStyle.Fill;l.TextAlign=ContentAlignment.MiddleCenter;layout.Controls.Add(l);}
        var buttons=new FlowLayoutPanel{AutoSize=true,Anchor=AnchorStyles.None,WrapContents=false};
        toggle=Btn("暂停",Toggle);buttons.Controls.Add(toggle);buttons.Controls.Add(Btn("隐藏到托盘",Hide));buttons.Controls.Add(Btn("退出",Quit));layout.Controls.Add(buttons);Controls.Add(layout);
        tray.Icon=SystemIcons.Application;var menu=new ContextMenuStrip();
        menu.Items.Add("显示状态",null,(s,e)=>OpenPanel());menu.Items.Add("暂停 / 继续",null,(s,e)=>Toggle());
        menu.Items.Add("松开 Win",null,(s,e)=>ResetKeys());menu.Items.Add("退出",null,(s,e)=>Quit());tray.ContextMenuStrip=menu;
        tray.DoubleClick+=(s,e)=>OpenPanel();
        handler=Translate;
        Load+=(s,e)=>{
            hook=SetWindowsHookEx(13,handler,GetModuleHandle(null),0);
            if(hook==IntPtr.Zero){MessageBox.Show("无法启用键盘中转，请退出后重试。");Quit();return;}
            UpdateDesk();Tick();tray.Visible=true;timer.Interval=30;timer.Tick+=(o,a)=>Tick();timer.Start();
        };
        Resize+=(s,e)=>{if(WindowState==FormWindowState.Minimized)Hide();};
        FormClosing+=(s,e)=>{
            if(e.CloseReason==CloseReason.UserClosing&&!closing){e.Cancel=true;Hide();return;}
            timer.Stop();ResetKeys();if(hook!=IntPtr.Zero)UnhookWindowsHookEx(hook);tray.Visible=false;tray.Dispose();
        };
    }
    [STAThread] static void Main(string[] args){
        bool first;
        using(var guard=new Mutex(true,"Local\\CommandBridge_ToDesk_User_12",out first)){
            if(!first){MessageBox.Show("中转已在运行。请双击系统托盘中的 Command 直通图标。");return;}
            Application.EnableVisualStyles();Application.Run(new CommandBridge(Array.IndexOf(args,"--tray")>=0));
        }
    }
}

