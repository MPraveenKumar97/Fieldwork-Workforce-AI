package dev.workforce;

import org.springframework.web.bind.annotation.*;
import java.io.IOException;
import java.util.*;
import java.util.regex.Pattern;

@RestController
class Skills {
    record Course(String skill,List<String> aliases,int hours,List<String> prerequisites,String exercise) {}
    record Role(String title,List<String> requirements,List<String> access) {}
    record Profile(String skills,String role,String description) {}
    record Edge(String from,String relation,String to) {}
    record Plan(List<String> matched,List<String> gaps,List<Course> path,int hours,List<Edge> graph,
                List<String> suggestions,Writer.Draft explanation) {}
    final Map<String,Role> roles=new LinkedHashMap<>();
    private final Map<String,Course> courses=new LinkedHashMap<>();
    private final List<Search.Doc> vectors=new ArrayList<>();
    private final Search search;
    private final Writer writer;

    Skills(Search search,Writer writer) throws IOException {
        this.search=search;
        this.writer=writer;
        for(var r:Workforce.rows("courses")) {
            var course=new Course(r[0],List.of(r[1].split(",")),Integer.parseInt(r[2]),
                r[3].isBlank()?List.of():List.of(r[3].split(",")),r[4]);
            courses.put(r[0],course);
            vectors.add(search.index(r[0],r[0],r[1]+" "+r[4]));
        }
        for(var r:Workforce.rows("roles"))
            roles.put(r[0],new Role(r[0],List.of(r[1].split(",")),List.of(r[2].split(","))));
    }
    @GetMapping("/api/roles")
    Set<String> names() {return roles.keySet();}

    // Word boundaries keep JavaScript distinct from Java.
    Set<String> extract(String text) {
        Set<String> result=new LinkedHashSet<>();
        for(var c:courses.values()) {
            var terms=new ArrayList<>(c.aliases());
            terms.add(c.skill());
            for(String term:terms)
                if(Pattern.compile("(?i)\\b"+Pattern.quote(term)+"\\b").matcher(text).find()) {
                    result.add(c.skill());
                    break;
                }
        }
        return result;
    }

    private void visit(String skill,Set<String> known,Set<String> visiting,
                       Map<String,Course> ordered,List<Edge> graph) {
        if(known.contains(skill)||ordered.containsKey(skill)) return;
        if(!visiting.add(skill)) throw new IllegalStateException("Circular prerequisite: "+skill);
        Course c=courses.get(skill);
        for(String before:c.prerequisites()) {
            graph.add(new Edge(skill,"needs",before));
            visit(before,known,visiting,ordered,graph);
        }
        visiting.remove(skill);
        ordered.put(skill,c);
        graph.add(new Edge(skill,"practise",c.exercise()));
    }

    @PostMapping("/api/skills")
    Plan plan(@RequestBody Profile p) {
        String input=Objects.toString(p.skills(),"").strip();
        if(input.length()>2000) throw new IllegalArgumentException("Profile too long.");
        var known=extract(input);
        String target=Workforce.required(p.role());
        List<String> needs;
        if(p.description()!=null && !p.description().isBlank()) {
            target="Custom job";
            needs=List.copyOf(extract(Workforce.required(p.description())));
            if(needs.isEmpty()) throw new IllegalArgumentException("No catalogue skills found in job description.");
        } else {
            if(!roles.containsKey(target)) throw new IllegalArgumentException("Choose a listed role.");
            needs=roles.get(target).requirements();
        }
        var matched=needs.stream().filter(known::contains).toList();
        var missing=needs.stream().filter(s->!known.contains(s)).toList();
        List<Edge> graph=new ArrayList<>();
        graph.add(new Edge("Learner","targets",target));
        for(String skill:known) graph.add(new Edge("Learner","reports",skill));
        var ordered=new LinkedHashMap<String,Course>();
        for(String skill:needs) {
            graph.add(new Edge(target,"requires",skill));
            visit(skill,known,new HashSet<>(),ordered,graph);
        }
        // Similarity is a suggestion for review, never automatic proof of proficiency.
        var suggestions=new LinkedHashSet<String>();
        for(String term:input.split("[,;\\n]",13)) {
            if(term.isBlank()||!extract(term).isEmpty()) continue;
            var best=search.rank(term,vectors).getFirst();
            if(best.score()>.37 && !known.contains(best.id()))
                suggestions.add(term+" → "+best.id()+" ("+best.score()+")");
        }
        var path=List.copyOf(ordered.values());
        int hours=path.stream().mapToInt(Course::hours).sum();
        var reason=writer.write("Explain why the first exercise helps close a target gap. Preserve order.",
            Map.of("gaps",missing,"path",path),path.isEmpty()?"All listed requirements covered by self-report.":
            "Start with "+path.getFirst().skill()+". Prerequisites come before dependent skills. Shared exercises count once.");
        return new Plan(matched,missing,path,hours,graph,List.copyOf(suggestions),reason);
    }
}
