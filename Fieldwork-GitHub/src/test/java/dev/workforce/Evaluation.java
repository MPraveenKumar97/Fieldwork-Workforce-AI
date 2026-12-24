package dev.workforce;

import java.util.*;
import com.fasterxml.jackson.databind.ObjectMapper;

public class Evaluation {
    public static void main(String[] args) throws Exception {
        var search=new Search();
        var writer=new Writer(new ObjectMapper(),"");
        var kb=new Knowledge(search,writer);
        int correct=0,top=0,abstain=0,unsupported=0,answered=0;
        var times=new ArrayList<Long>();
        for(var r:Workforce.rows("questions")) {
            long start=System.nanoTime();
            var a=kb.ask(new Knowledge.Query(r[2]));
            long ms=(System.nanoTime()-start)/1000000;
            times.add(ms);
            String id=a.sources().isEmpty()?"-":a.sources().getFirst().id();
            boolean ok=id.equals(r[0]) && a.answer().contains(r[1]);
            if(ok) correct++;
            if(!id.equals("-")) answered++;
            if(r[0].equals("-")) {
                if(ok) abstain++;
                else unsupported++;
            } else if(id.equals(r[0])) top++;
            System.out.printf("%s %s %s %.3f %dms %s%n",ok?"PASS":"MISS",r[0],id,a.bestScore(),ms,r[2]);
        }
        Collections.sort(times);
        System.out.printf("Expected ID + phrase or correct refusal %d/%d. Top source %d/25. First citation %d/%d returned. Correct refusals %d/10. Unsupported answers %d/10. Median %dms, p95 %dms.%n",
            correct,times.size(),top,top,answered,abstain,unsupported,times.get(times.size()/2),times.get((int)Math.ceil(times.size()*.95)-1));
        var support=new Support(search,writer);
        for(var r:Workforce.rows("tickets")) {
            var result=support.diagnose(new Support.Ticket(r[1],false));
            System.out.println((r[0].equals(result.reference())?"PASS ":"MISS ")+r[0]+" "+result.reference()+" "+result.score()+" "+r[1]);
        }
    }
}
