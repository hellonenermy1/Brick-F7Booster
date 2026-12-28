package com.brick.f7booster;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.*;


/** Historical aggregate reports only. Never returned to the capability or session paths. */
final class ComparisonHistory {
    private ComparisonHistory(){}
    private static SharedPreferences prefs(Context c){
        return c.getSharedPreferences("comparison-log",Context.MODE_PRIVATE);
    }
    static boolean enabled(Context c){return prefs(c).getBoolean("enabled",true);}
    static void enable(Context c,boolean value){
        prefs(c).edit().putBoolean("enabled",value).apply();
    }
    static void clear(Context c){prefs(c).edit().remove("entries").apply();}
    static JSONArray append(JSONArray old,JSONObject entry)throws JSONException{
        var rows=new JSONArray().put(entry);
        for(int i=0;i<Math.min(4,old.length());i++)rows.put(old.getJSONObject(i));
        return rows;
    }
    static boolean save(Context c,AppComparison result){
        if(!enabled(c))return false;
        try{
            var old=read(c);
            var entry=new JSONObject().put("savedMs",System.currentTimeMillis()).put("appComparison",result.json());
            String value=append(old,entry).toString();
            if(value.length()>24000)return false;
            prefs(c).edit().putString("entries",value).apply();
            return true;
        }catch(JSONException|RuntimeException invalid){return false;}
    }
    static JSONArray read(Context c)throws JSONException{
        String raw=prefs(c).getString("entries","[]");
        if(raw==null||raw.length()>24000)throw new JSONException("Invalid history");
        var entries=new JSONArray(raw);
        check(entries.length()<=5);
        for(int i=0;i<entries.length();i++){
            var entry=entries.getJSONObject(i);
            check(entry.length()==2&&entry.get("savedMs") instanceof Number);
            var comparison=entry.getJSONObject("appComparison");
            check(comparison.length()==3&&comparison.get("closeCount") instanceof Number
                &&comparison.getDouble("closeCount")==0);
            f7.core.Pressure.State.valueOf(comparison.getString("systemCpuPressure"));
            var rows=comparison.getJSONArray("ranked");
            check(rows.length()>0&&rows.length()<=3);
            for(int j=0;j<rows.length();j++)validateRow(rows.getJSONObject(j));
        }
        return entries;
    }
    private static void check(boolean valid)throws JSONException{
        if(!valid)throw new JSONException("Invalid history");
    }
    private static void validateRow(JSONObject row)throws JSONException{
        AppProbe.State.valueOf(row.getString("first"));
        AppProbe.State.valueOf(row.getString("middle"));
        AppProbe.State.valueOf(row.getString("last"));
        ProbeQuality.valueOf(row.getString("quality"));
        boolean paired=row.has("systemFirstPercent");
        check(paired==row.has("systemSecondPercent"));
        var pair=paired?new CleanupAssessment.Pair(row.getDouble("systemFirstPercent"),row.getDouble("systemSecondPercent")):CleanupAssessment.UNKNOWN;
        check(!paired||pair.known());
        boolean measured="OBSERVED".equals(row.getString("cpuStatus"));
        check(measured==row.has("earlyPercent")&&measured==row.has("latePercent"));
        check(pair.pattern(row.optDouble("earlyPercent",-1),row.optDouble("latePercent",-1)).name().equals(row.getString("cpuPattern")));
        check(Boolean.FALSE.equals(row.get("wouldClose"))&&row.get("retried") instanceof Boolean
            &&row.get("focusObserved") instanceof Boolean);
        check(java.util.Set.of("PROTECTED","INSUFFICIENT_EVIDENCE").contains(row.getString("decision")));
        check(java.util.Set.of("UNKNOWN","OBSERVED").contains(row.getString("cpuStatus")));
        var keys=row.keys();
        while(keys.hasNext()){
            String key=keys.next();
            switch(key){
                case "cpuPattern","first","middle","last","quality","wouldClose","retried","focusObserved","decision","cpuStatus" -> {}
                case "ticksInBoth" -> check(row.get(key) instanceof Boolean);
                case "systemFirstPercent","systemSecondPercent","partialPercent","partialMs","rssKiB","oneCorePercent","windowMs","stableProcesses",
                     "earlyPercent","latePercent","firstMs","secondMs" -> check(row.get(key) instanceof Number);
                default -> throw new JSONException("Unexpected field");
            }
        }
    }
    static String describe(Context c){
        try{
            JSONArray items=read(c);
            if(items.length()==0)return "No saved comparisons yet.";
            // Preserve the entry wrapper so selecting all yields parseable JSON.
            return items.toString(2);
        }catch(JSONException|RuntimeException invalid){return "Unreadable comparison history. Clear saved comparisons to reset.";}
    }
}
