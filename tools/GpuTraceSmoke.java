package com.brick.f7booster;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.concurrent.TimeUnit;

/** CI only. Do not use a personal phone as a test fixture. */
public final class GpuTraceSmoke {
    private GpuTraceSmoke(){}
    private static String shell(String cmd)throws Exception{
        Process proc=new ProcessBuilder("adb","shell",cmd).redirectError(ProcessBuilder.Redirect.DISCARD).start();
        try{
            byte[] output=proc.getInputStream().readNBytes(280001);
            if(output.length>280000||!proc.waitFor(8,TimeUnit.SECONDS)||proc.exitValue()!=0)throw new AssertionError("ADB failure");
            return new String(output,StandardCharsets.US_ASCII).trim();
        }finally{proc.destroyForcibly();}
    }
    private static byte[] read(String cmd)throws Exception{
        String raw=shell(cmd+" 2>/dev/null | head -c 196609 | base64");
        byte[] data=Base64.getDecoder().decode(raw.replace("\n","").replace("\r",""));
        if(data.length==0||data.length>GpuTrace.LIMIT)throw new AssertionError("Perfetto bytes "+data.length);
        return data;
    }
    public static void main(String[] args)throws Exception{
        if(!shell("getprop ro.kernel.qemu").equals("1")||!shell("id -u").equals("2000"))throw new AssertionError("Shell emulator required");
        var info=GpuTrace.discover(read("timeout 1 perfetto --query-raw"));
        if(!info.ftrace)throw new AssertionError("No linux.ftrace registration");
        if(info.occupied){System.out.println("PASS Perfetto query, existing trace left alone");return;}
        String config=info.config(true,true);
        if(!config.contains("power/gpu_frequency"))throw new AssertionError("Missing event");
        byte[] data=read("echo '"+config+"' | timeout 1.2 perfetto --txt -c - -o -");
        info.parse(data);
        System.out.println("PASS Perfetto query and trace decode, bytes "+data.length+" clock present "+(info.hz>0)+" load present "+(info.percent>=0));
    }
}
