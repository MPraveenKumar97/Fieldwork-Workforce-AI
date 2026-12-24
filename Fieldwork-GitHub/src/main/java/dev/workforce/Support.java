package dev.workforce;

import org.springframework.web.bind.annotation.*;
import java.util.*;
import java.io.IOException;

@RestController
class Support {
    private final Map<String,String[]> cases=new HashMap<>();
    private final List<Search.Doc> docs=new ArrayList<>();
    private final Search search;
    private final Writer writer;
    Support(Search search,Writer writer) throws IOException {
        this.search=search;
        this.writer=writer;
        for(var r:Workforce.rows("support")) {
            cases.put(r[0],r);
            docs.add(search.index(r[0],r[1],r[2]));
        }
    }
    record Ticket(String issue,boolean unresolved) {}
    record Diagnosis(String category,Writer.Draft summary,String causes,String steps,String escalation,
                     String reference,double score) {}
    @PostMapping("/api/support")
    Diagnosis diagnose(@RequestBody Ticket input) {
        var hit=search.rank(input.issue(),docs).getFirst();
        if(hit.score()<.38) return new Diagnosis("Needs review",new Writer.Draft("No reliable match.","Abstained"),
            "Unknown","Collect the exact error and time. Remove secrets.","Route to service desk","",hit.score());
        var r=cases.get(hit.id());
        var draft=writer.write("Summarize the reported symptoms for a support handoff. Never infer a confirmed cause.",
            Map.of("report",input.issue(),"article",r[1]),input.issue());
        return new Diagnosis(r[1],draft,r[3],r[4],(input.unresolved()?"Escalate now to ":"If unresolved, contact ")+r[5],
            r[0],hit.score());
    }
}
