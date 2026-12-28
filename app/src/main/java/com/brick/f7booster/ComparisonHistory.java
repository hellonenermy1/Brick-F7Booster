package com.brick.f7booster;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.*;
import java.util.Date;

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
        return new JSONArray(raw);
    }
    static String describe(Context c){
        try{
            JSONArray items=read(c);
            if(items.length()==0)return "No saved comparisons yet.";
            var text=new StringBuilder("Saved comparisons · newest first · historical only\n");
            for(int i=0;i<Math.min(items.length(),5);i++){
                var item=items.getJSONObject(i);
                text.append("\n").append(new Date(item.getLong("savedMs")).toString()).append("\n")
                    .append(item.getJSONObject("appComparison").toString(2)).append("\n");
            }
            return text.toString();
        }catch(JSONException|RuntimeException invalid){return "Unreadable comparison history. Clear saved comparisons to reset.";}
    }
}
