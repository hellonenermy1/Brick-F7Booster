package com.brick.f7booster;

import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Restricted decoder for Perfetto TracingServiceState and Trace. No file, generic command or raw export. */
final class GpuTrace {
    static final int LIMIT=196608;
    private static final class Proto {
        final ByteBuffer b;
        int field,wire;
        long number;
        ByteBuffer payload;
        Proto(ByteBuffer bytes){b=bytes.order(ByteOrder.LITTLE_ENDIAN);}
        Proto(byte[] bytes){
            this(ByteBuffer.wrap(bytes));
            if(bytes.length==0||bytes.length>LIMIT)throw new IllegalArgumentException();
        }
        long integer(){
            long n=0;
            for(int i=0;i<64;i+=7){
                int x=b.get()&255;
                if(i==63&&x>1)throw new IllegalArgumentException();
                n|=(long)(x&127)<<i;
                if(x<128)return n;
            }
            throw new IllegalArgumentException();
        }
        boolean next(){
            if(!b.hasRemaining())return false;
            long tag=integer();
            if(tag<8||tag>0xffffffffL)throw new IllegalArgumentException();
            field=(int)(tag>>>3);wire=(int)(tag&7);
            payload=null;
            switch(wire){
                case 0->number=integer();
                case 1->number=b.getLong();
                case 2->{
                    long n=integer();
                    if(n<0||n>b.remaining())throw new IllegalArgumentException();
                    payload=b.slice();payload.limit((int)n);b.position(b.position()+(int)n);
                }
                case 5->number=b.getInt();
                default->throw new IllegalArgumentException();
            }
            return true;
        }
        Proto child(){if(payload==null)throw new IllegalArgumentException();return new Proto(payload.duplicate());}
        String text(){return StandardCharsets.UTF_8.decode(child().b).toString();}
        long value(){if(wire!=0)throw new IllegalArgumentException();return number;}
    }
    record Spec(long id,int unit){
        boolean load(){return unit==37;}
        long hz(double v){
            double n=v*switch(unit){case 13->1;case 14->1000;case 15->1000000;case 16->1000000000;default->0;};
            return n>=1000000&&n<=3000000000L?Math.round(n):-1;
        }
    }
    private static Spec spec(Proto p){
        long id=-1;String name="";int unit=-1;
        while(p.next())switch(p.field){
            case 1->id=p.value();
            case 2->name=p.text().toLowerCase(Locale.ROOT).trim();
            case 7->{
                if(unit!=-1)return null;
                if(p.wire==2){
                    var list=p.child();unit=Math.toIntExact(list.integer());if(list.b.hasRemaining())return null;
                }else unit=Math.toIntExact(p.value());
            }
            case 8->{return null;}
            default->{}
        }
        if(id<0||id>Integer.MAX_VALUE)return null;
        if(unit==37&&name.matches("(gpu |% gpu |gpu % )?(utilization|utilisation|busy|usage|load|busy time)( \\(%\\)| %)?"))return new Spec(id,unit);
        if(unit>=13&&unit<=16&&name.matches("gpu (clock|clock frequency|frequency|freq|clock speed)( \\([kmg]?hz\\))?"))return new Spec(id,unit);
        return null;
    }
    String producer="";
    Spec clock,load;
    boolean ftrace,occupied;
    static GpuTrace discover(byte[] data){
        var out=new GpuTrace();
        var root=new Proto(data);
        while(root.next()){
            if(root.field==4)out.occupied=root.value()>0;
            if(root.field!=2)continue;
            var src=root.child();
            while(src.next())if(src.field==1){
                var desc=src.child();String name="";Proto specs=null;
                while(desc.next()){
                    if(desc.field==1)name=desc.text();
                    if(desc.field==5)specs=desc.child();
                }
                if(name.equals("linux.ftrace"))out.ftrace=true;
                if(specs==null||!name.matches("gpu\\.counters(\\.[a-zA-Z0-9_-]{1,40})?"))continue;
                Spec f=null,u=null;
                while(specs.next())if(specs.field==1){
                    var s=spec(specs.child());
                    if(s!=null){if(s.load())u=s;else f=s;}
                }
                if((u!=null&&out.load==null)||(out.load==null&&out.clock==null&&f!=null)){
                    out.producer=name;out.clock=f;out.load=u;
                }
            }
        }
        return out;
    }
    String config(boolean freq,boolean busy){
        if(occupied)return "";
        StringBuilder cfg=new StringBuilder();
        if(freq&&ftrace)cfg.append("data_sources { config { name: \"linux.ftrace\" ftrace_config { ftrace_events: \"power/gpu_frequency\" ftrace_events: \"kgsl/kgsl_gpu_frequency\" } } } ");
        if((freq&&clock!=null)||(busy&&load!=null)){
            cfg.append("data_sources { config { name: \"").append(producer).append("\" gpu_counter_config { counter_period_ns: 50000000 ");
            if(freq&&clock!=null)cfg.append("counter_ids: ").append(clock.id).append(' ');
            if(busy&&load!=null)cfg.append("counter_ids: ").append(load.id).append(' ');
            cfg.append("} } }");
        }
        return cfg.length()==0?"":"buffers { size_kb: 64 fill_policy: RING_BUFFER } duration_ms: 350 "+cfg;
    }
    long hz=-1,latest=-1;
    double percent=-1;
    String method="";
    private void event(Proto event){
        long time=-1;
        while(event.next()){
            if(event.field==1)time=event.value();
            if(event.field!=332&&event.field!=509)continue;
            boolean kgsl=event.field==509;
            var gpu=event.child();long id=0,raw=-1;
            while(gpu.next()){
                if(gpu.field==(kgsl?1:2))raw=gpu.value();
                if(gpu.field==(kgsl?2:1))id=gpu.value();
            }
            if(id!=0||time<=0||time<latest||raw<0)continue;
            latest=time;
            // Power reports kHz. Accept KGSL only in non-overlapping mobile Hz/kHz ranges.
            long value=raw>=10000&&raw<=3000000?raw*1000:kgsl&&raw>=10000000&&raw<=3000000000L?raw:-1;
            hz=value;method=kgsl?"KGSL event":"power event";
        }
    }
    private void counters(Proto gpu){
        long freq=-1;double busy=-1;
        while(gpu.next()){
            if(gpu.field==3&&gpu.value()!=0)return;
            if(gpu.field!=2)continue;
            var c=gpu.child();long id=-1;double value=Double.NaN;
            while(c.next()){
                if(c.field==1)id=c.value();
                if(c.field==2)value=c.value();
                if(c.field==3&&c.wire==1)value=Double.longBitsToDouble(c.number);
            }
            if(clock!=null&&clock.id==id)freq=clock.hz(value);
            if(load!=null&&load.id==id&&value>=0&&value<=100)busy=value;
        }
        if(freq>0){hz=freq;method="counter";}
        if(busy>=0)percent=busy;
    }
    void parse(byte[] bytes){
        var trace=new Proto(bytes);
        while(trace.next())if(trace.field==1){
            var packet=trace.child();
            while(packet.next()){
                if(packet.field==52)counters(packet.child());
                if(packet.field==1){
                    var bundle=packet.child();
                    while(bundle.next())if(bundle.field==2)event(bundle.child());
                }
            }
        }
    }
}
