package com.kcserver.core.diagnostics;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/** Fixed, aggregate request timings only. Never stores tokens, SQL, URLs or business data. */
public final class RequestTiming {
    private static final ThreadLocal<Map<String,double[]>> CURRENT=new ThreadLocal<>();
    private RequestTiming() {}
    public static void begin(){CURRENT.set(new LinkedHashMap<>());}
    public static void clear(){CURRENT.remove();}
    public static boolean active(){return CURRENT.get()!=null;}
    public static void record(String name,long nanos){
        var values=CURRENT.get();if(values==null)return;
        if(!values.containsKey(name)&&values.size()>=16)return;
        double[] row=values.computeIfAbsent(name,k->new double[3]);double ms=nanos/1_000_000.0;
        row[0]++;row[1]+=ms;row[2]=Math.max(row[2],ms);
    }
    public static Map<String,double[]> snapshot(){return CURRENT.get()==null?Map.of():new LinkedHashMap<>(CURRENT.get());}
    public static <T> T measure(String name,Supplier<T> action){
        if(!active())return action.get();long start=System.nanoTime();
        try{return action.get();}finally{record(name,System.nanoTime()-start);}
    }
}
