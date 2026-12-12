package com.huntersandgates.test.client;

import java.util.Map;

/** Diagnostic JSON only. Preserve an unavailable original value explicitly;
 * never substitute a finite time or change global gameplay serialization. */
final class NativeDiagnosticNumbers {
    private NativeDiagnosticNumbers(){}
    static void recordFloat(Map<String,Object> row,String field,float actual){
        boolean finite=Float.isFinite(actual);row.put(field+"_finite",finite);
        if(finite)row.put(field,actual);
        else row.put(field+"_nonfinite",Float.toString(actual));
    }
}
