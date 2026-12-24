package dev.workforce;

import org.springframework.web.bind.annotation.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

@RestController
class Onboarding {
    record Hire(String role,String office,String skills) {}
    record Week(UUID id,String status,List<String> days,List<Search.Hit> policies,List<String> requests,
                List<String> trace,Writer.Draft briefing) {}
    record Decision(boolean approve) {}
    record Receipt(UUID id,String status,List<String> simulatedTickets) {}
    private final Map<UUID,Receipt> decisions=new ConcurrentHashMap<>();
    private final Map<UUID,List<String>> pending=new ConcurrentHashMap<>();
    private final Knowledge knowledge;
    private final Skills skills;
    private final Writer writer;

    Onboarding(Knowledge knowledge,Skills skills,Writer writer) {
        this.knowledge=knowledge;
        this.skills=skills;
        this.writer=writer;
    }

    // Each specialist has a single read-only tool. The coordinator owns all state transitions.
    private <T> T delegate(String name,Supplier<T> tool,List<String> trace) {
        T result=tool.get();
        trace.add(name);
        return result;
    }
    @PostMapping("/api/onboard")
    Week prepare(@RequestBody Hire hire) {
        var role=skills.roles.get(Workforce.required(hire.role()));
        if(role==null || !"Hyderabad".equalsIgnoreCase(Workforce.required(hire.office())))
            throw new IllegalArgumentException("Choose a listed role and Hyderabad. Other offices have no verified policy.");
        List<String> trace=new ArrayList<>();
        var policies=delegate("HR · first day and security",()->List.of(
            knowledge.ask(new Knowledge.Query("New hires first day badge laptop reception")).sources(),
            knowledge.ask(new Knowledge.Query("Information security awareness training and authentication")).sources())
            .stream().flatMap(Collection::stream).filter(h->Set.of("HR06","HR07").contains(h.id())).distinct().toList(),trace);
        var plan=delegate("Learning · role prerequisites",()->skills.plan(
            new Skills.Profile(hire.skills(),role.title(),null)),trace);
        var access=delegate("IT · role access list",role::access,trace);
        if(policies.size()!=2 || access.isEmpty()) throw new IllegalArgumentException("Missing evidence. Contact HR.");
        trace.add("Validation · two policies and access list verified");
        String practice=plan.path().isEmpty()?"Review a sample project with your buddy.":plan.path().getFirst().exercise();
        List<Search.Hit> references=new ArrayList<>(policies);
        writer.policyTool(role.title()).ifPresent(topic -> {
            var matches=knowledge.ask(new Knowledge.Query(topic)).sources();
            matches.stream().filter(m->m.title().equals(topic)).findFirst().ifPresent(m->{
                references.add(m);
                trace.add("LLM · lookup_policy · "+topic);
            });
        });
        var days=List.of("Meet reception at 9:30 AM with photo ID. Collect equipment and meet your buddy.",
            "Finish security training and set up MFA within 48 hours of joining.",
            "Review the "+role.title()+" workspace with your buddy. Check pending access.",
            practice,"Share your first deliverable and agree on the next learning goal.");
        var briefing=writer.write("Write a welcome briefing based on these days. Access is pending review.",
            days,"Prepare for week one in Hyderabad. All access requests require review.");
        var id=UUID.randomUUID();
        pending.put(id,access);
        return new Week(id,"Pending review",days,references,access,trace,briefing);
    }

    @PostMapping("/api/onboard/{id}")
    synchronized Receipt decide(@PathVariable("id") UUID id,@RequestBody Decision input) {
        if(decisions.containsKey(id)) return decisions.get(id);
        var access=pending.remove(id);
        if(access==null) throw new IllegalArgumentException("Unknown or expired plan.");
        var tickets=input.approve()?access.stream().map(a->"SIM-"+id.toString().substring(0,8)+" · "+a).toList():List.<String>of();
        var result=new Receipt(id,input.approve()?"Approved in simulation":"Declined",tickets);
        decisions.put(id,result);
        return result;
    }
}
