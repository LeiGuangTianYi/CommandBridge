using System;
using System.Windows.Forms;
using System.Drawing;
using System.IO;
using System.Text;
class CommandTest:Form {
    readonly Label result=new Label();
    readonly Label hint=new Label();
    int checks=0;
    public CommandTest(){
        Text="Command 直通 · ToDesk 按键测试";
        Size=new Size(690,390);StartPosition=FormStartPosition.CenterScreen;
        BackColor=Color.FromArgb(242,248,247);FormBorderStyle=FormBorderStyle.FixedSingle;MaximizeBox=false;
        Font=new Font("Microsoft YaHei UI",12);KeyPreview=true;
        var header=new Label{Text="ToDesk  /  Windows 按键测试",Dock=DockStyle.Top,Height=72,Font=new Font(Font.FontFamily,17,FontStyle.Bold),ForeColor=Color.FromArgb(15,56,56),TextAlign=ContentAlignment.MiddleCenter};
        hint.Text="请先点击窗口，依次按 F11 和 F12，测试 ToDesk 转发";hint.Height=54;hint.Dock=DockStyle.Top;hint.TextAlign=ContentAlignment.MiddleCenter;
        result.Text="等待按键…";result.Dock=DockStyle.Fill;result.TextAlign=ContentAlignment.MiddleCenter;result.Font=new Font(Font.FontFamily,22,FontStyle.Bold);result.ForeColor=Color.FromArgb(0,107,80);
        var note=new Label{Text="仅在此窗口有焦点时检查测试键　·　关闭窗口即可结束",Dock=DockStyle.Bottom,Height=70,ForeColor=Color.DimGray,TextAlign=ContentAlignment.MiddleCenter};
        Controls.Add(result);Controls.Add(note);Controls.Add(hint);Controls.Add(header);
        Shown+=(s,e)=>{Activate();BringToFront();};
        Activated+=(s,e)=>{ if(checks==0)result.Text="等待按键…";Write("focus"); };
        Deactivate+=(s,e)=>{result.Text="请点击窗口继续";Write("blur");};
        var timer=new Timer{Interval=600000};timer.Tick+=(s,e)=>Close();timer.Start();
    }
    static void Write(string x){File.AppendAllText(Path.Combine(AppDomain.CurrentDomain.BaseDirectory,"keys-check.txt"),DateTime.Now.ToString("HH:mm:ss.fff")+" "+x+Environment.NewLine,Encoding.UTF8);}
    protected override void WndProc(ref Message m){
        if((m.Msg==0x100||m.Msg==0x101||m.Msg==0x104||m.Msg==0x105) && ContainsFocus) {
            int vk=m.WParam.ToInt32(); long bits=m.LParam.ToInt64();
            if(vk==0x45||vk==0x5B||vk==0x5C||vk==0x10||vk==0x11||vk==0x12||vk==0x5D||vk==0x91||vk==0x13||(vk>=0x79&&vk<=0x7D)){
                bool dn=m.Msg==0x100||m.Msg==0x104;
                if(!dn||(bits&0x40000000)==0){
                    string key=((Keys)vk).ToString();
                    result.Text=key+(dn?"  按下":"  松开")+"   ·   "+(++checks);
                    Write(key+(dn?" down ":" up ")+((bits>>16)&0x1ff));
                }
            }
        }
        base.WndProc(ref m);
    }
    [STAThread] static void Main(){Application.EnableVisualStyles();Application.Run(new CommandTest());}
}

