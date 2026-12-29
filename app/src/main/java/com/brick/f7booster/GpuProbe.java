package com.brick.f7booster;

import android.content.*;
import android.os.*;
import java.util.*;

/** Only fixed shell reads and one bounded in-memory tracing session on explicit inspection. */
final class GpuProbe {
    interface Reader {String read(String command)throws Exception;}
    private static final String KGSL="/sys/class/kgsl/kgsl-3d0/";
    enum Node {
        DRIVER("devfreq/cur_freq",true), REQUEST("gpuclk",true), MHZ("clock_mhz",true),
        CLASS("/sys/class/devfreq/kgsl-3d0/cur_freq",true),
        BUSY("gpubusy",false), PERCENT("gpu_busy_percentage",false),
        LOAD("devfreq/gpu_load",false), DEVICE_LOAD("gpu_load",false),
        CLASS_LOAD("/sys/class/devfreq/kgsl-3d0/gpu_load",false);
        final String path;
        final boolean freq;
        Node(String name,boolean freq){this.path=name.startsWith("/")?name:KGSL+name;this.freq=freq;}
        double parse(String s){
            if(freq){
                if(this==MHZ)return s.matches("[1-9][0-9]{0,3}")&&Integer.parseInt(s)<=3000?Integer.parseInt(s)*1000000L:-1;
                return DeviceTiles.clock(s);
            }
            if(this==BUSY){
                if(!s.matches("[0-9]{1,15}\\s+[0-9]{1,15}"))return -1;
                String[] v=s.split("\\s+");
                long a=Long.parseLong(v[0]),b=Long.parseLong(v[1]);
                return b>0&&a<=b?100.0*a/b:-1;
            }
            if(!s.matches("[0-9]{1,3}(\\.[0-9]{1,4})?\\s*%?"))return -1;
            double n=Double.parseDouble(s.replace("%","").trim());
            return n<=100?n:-1;
        }
    }
    private final SharedPreferences prefs;
    private final Reader reader;
    private final long deadline;
    private final StringBuilder log=new StringBuilder();
    private long hz=-1;
    private double percent=-1;
    private String frequency="",usage="";
    private boolean denied,missing;
    private GpuClock.Source source=GpuClock.Source.UNKNOWN;
    GpuProbe(Context c,Reader reader,long deadline){
        prefs=c.getSharedPreferences("gpu-methods",Context.MODE_PRIVATE);
        if(!Build.FINGERPRINT.equals(prefs.getString("build","")))
            prefs.edit().clear().putString("build",Build.FINGERPRINT).apply();
        this.reader=reader;this.deadline=deadline;
    }
    static String reason(String raw){
        String s=raw.toLowerCase(Locale.ROOT);
        if(s.contains("denied")||s.contains("not permitted"))return "access denied";
        if(s.contains("no such file")||s.contains("not found"))return "missing";
        if(s.equals("0")||s.matches("0+\\s+0+"))return "idle or no interval";
        return s.isEmpty()?"empty":"invalid units or range";
    }
    private void note(String name,String why){log.append(name).append(" · ").append(why).append('\n');}
    private void cooldown(String name,String why,long ms){
        note(name,why);
        prefs.edit().putString(name+"Why",why).putLong(name+"At",System.currentTimeMillis()).putLong(name+"Wait",ms).apply();
    }
    private boolean skip(String name){
        long age=System.currentTimeMillis()-prefs.getLong(name+"At",0);
        long left=prefs.getLong(name+"Wait",0)-age;
        if(age<0||left<=0)return false;
        String why=prefs.getString(name+"Why","");
        if(!name.equals("Perfetto")&&Node.valueOf(name).freq){denied|=why.equals("access denied");missing|=why.equals("missing");}
        note(name,why+" · retry in "+((left+999)/1000)+"s");return true;
    }
    private void nodes(boolean freq,boolean game)throws Exception{
        String key=freq?"freq":"busy";
        String preferred=prefs.getString(key,"");
        var order=new ArrayList<>(Arrays.asList(Node.values()));
        order.sort(Comparator.comparingInt(n->n.name().equals(preferred)?0:1));
        for(Node node:order){
            if(node.freq!=freq||skip(node.name()))continue;
            if(SystemClock.elapsedRealtime()+250>=deadline){note(key,"time budget reached");break;}
            String raw=reader.read("cat "+node.path).trim();
            double v=node.parse(raw);
            if(v>=0){
                if(freq){hz=(long)v;frequency=node.name();source=node==Node.REQUEST?GpuClock.Source.REQUEST:GpuClock.Source.DEVFREQ;}
                else{percent=v;usage=node.name();}
                note(node.name(),"valid");
                prefs.edit().putString(key,node.name()).remove(node.name()+"Wait").apply();
                return;
            }
            String why=reason(raw);
            if(freq){denied|=why.equals("access denied");missing|=why.equals("missing");}
            cooldown(node.name(),why,why.equals("access denied")||why.equals("missing")?21600000L:15000L);
            if(game)break;
        }
    }
    private String phase="Perfetto query";
    private byte[] binary(String command)throws Exception{
        String raw=reader.read(command+" 2>/dev/null | head -c 196609 | base64");
        if(raw.isEmpty()){note(phase,"no output, unsupported or timed out");throw new IllegalArgumentException();}
        byte[] data=Base64.getDecoder().decode(raw.replace("\n","").replace("\r",""));
        if(data.length>GpuTrace.LIMIT){note(phase,"exceeded 192 KiB limit");throw new IllegalArgumentException();}
        return data;
    }
    private void trace()throws Exception{
        if(skip("Perfetto"))return;
        if(SystemClock.elapsedRealtime()+1800>=deadline){note("Perfetto","insufficient time left");return;}
        try{
            if(!reader.read("command -v perfetto").endsWith("/perfetto")){
                cooldown("Perfetto","missing command",21600000L);return;
            }
            var info=GpuTrace.discover(binary("timeout 1 perfetto --query-raw"));
            if(info.occupied){cooldown("Perfetto","another trace active",60000);return;}
            if(percent<0&&info.load==null)note("GPU counters","no recognised percent counter advertised");
            if(hz<0&&!info.ftrace&&info.clock==null)note("GPU frequency","no producer advertised");
            String config=info.config(hz<0,percent<0);
            if(config.isEmpty()){cooldown("Perfetto","no matching source",1800000);return;}
            if(SystemClock.elapsedRealtime()+1250>=deadline){note("Perfetto","trace time budget reached");return;}
            phase="Perfetto capture";
            byte[] data=binary("echo '"+config+"' | timeout 1.2 perfetto --txt -c - -o -");
            info.parse(data);
            boolean used=false;
            if(hz<0){
                if(info.hz>0){
                    hz=info.hz;source=GpuClock.Source.TRACE;frequency="Perfetto "+info.method;used=true;
                    prefs.edit().putString("freq","Perfetto").apply();
                }else note("GPU frequency","no valid GPU 0 transition or counter during trace");
            }
            if(percent<0&&info.load!=null){
                if(info.percent>=0){
                    percent=info.percent;usage="Perfetto "+info.producer;used=true;
                    prefs.edit().putString("busy","Perfetto").apply();
                }else note("GPU counters","no valid percent sample");
            }
            cooldown("Perfetto",used?"sampled":"no usable sample",used?15000:120000);
        }catch(RuntimeException malformed){cooldown("Perfetto","unavailable, malformed or oversized response",600000);}
    }
    GpuClock inspect()throws Exception{
        boolean tf="Perfetto".equals(prefs.getString("freq",""));
        boolean tu="Perfetto".equals(prefs.getString("busy",""));
        if(!tf)nodes(true,false);
        if(!tu)nodes(false,false);
        if(hz<0||percent<0)trace();
        if(tf&&hz<0)nodes(true,false);
        if(tu&&percent<0)nodes(false,false);
        if(hz<0)source=denied?GpuClock.Source.DENIED:missing?GpuClock.Source.MISSING:GpuClock.Source.INVALID;
        return new GpuClock(hz,source,percent,frequency,usage,log.toString());
    }
    String game()throws Exception{
        nodes(false,true);
        return GpuClock.busyLabel(percent,usage);
    }
}
