package dev.workforce;

import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import java.util.*;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CopyOnWriteArrayList;

@RestController
class Knowledge {
    private final Search search;
    private final Writer writer;
    private final List<Search.Doc> policies=new CopyOnWriteArrayList<>();
    Knowledge(Search search,Writer writer) throws IOException {
        this.search=search;
        this.writer=writer;
        for(var r:Workforce.rows("policies")) policies.add(search.index(r[0],r[1],r[2]));
    }
    record Query(String question) {}
    record Answer(String answer,String mode,List<Search.Hit> sources,double bestScore) {}

    @PostMapping("/api/ask")
    Answer ask(@RequestBody Query input) {
        String question=Workforce.required(input.question());
        var hits=search.rank(question,policies);
        var best=hits.getFirst();
        if(best.score()<0.40 || missingTopic(question,best)) return new Answer("Insufficient evidence. Ask HR for clarification.",
            "Abstained",List.of(),best.score());
        var sources=hits.stream().limit(2).filter(h->h.score()>=Math.max(.42,best.score()-.07)
            || h==best).toList();
        var draft=writer.write("Answer the policy question. Cite IDs in brackets. If unsupported say insufficient evidence.",
            Map.of("question",question,"sources",sources),
            String.join("\n",sources.stream().map(s->s.text()+" ["+s.id()+"]").toList()));
        return new Answer(draft.text(),draft.mode(),sources,best.score());
    }

    // A relevant article can still omit the requested benefit or specific payment.
    private boolean missingTopic(String query,Search.Hit hit) {
        String evidence=(hit.title()+" "+hit.text()).toLowerCase(Locale.ROOT);
        for(String qualifier:List.of("parental","maternity","paternity","adoption","bonus","hike",
                "bereavement","unpaid","sabbatical","encashment","reimbursement rate","overtime","severance"))
            if(query.toLowerCase(Locale.ROOT).contains(qualifier) && !evidence.contains(qualifier)) return true;
        return false;
    }

    @PostMapping("/api/documents")
    synchronized Map<String,Object> ingest(@RequestParam("file") MultipartFile file) throws IOException {
        String name=Objects.toString(file.getOriginalFilename(),"").toLowerCase(Locale.ROOT);
        String raw;
        if(name.endsWith(".pdf")) {
            try(var pdf=Loader.loadPDF(file.getBytes())) {
                if(pdf.getNumberOfPages()>20) throw new IllegalArgumentException("Maximum 20 pages.");
                raw=new PDFTextStripper().getText(pdf);
            } catch(IOException e) {throw new IllegalArgumentException("Cannot read this PDF.");}
        } else if(name.endsWith(".txt")) raw=new String(file.getBytes(),StandardCharsets.UTF_8);
        else throw new IllegalArgumentException("Use a PDF or TXT file.");
        raw=raw.strip();
        if(raw.isBlank() || raw.length()>30000 || policies.size()>=250)
            throw new IllegalArgumentException("Use 1–30,000 text characters. Restart to clear uploads.");
        String id="DOC"+policies.size();
        List<Search.Doc> chunks=new ArrayList<>();
        for(String para:raw.split("\\R\\s*\\R")) {
            String[] words=para.split("\\s+");
            for(int i=0;i<words.length;i+=80) {
                int end=Math.min(words.length,i+100);
                chunks.add(search.index(id+"-"+(chunks.size()+1),name,
                    String.join(" ",Arrays.copyOfRange(words,i,end))));
                if(chunks.size()>80) throw new IllegalArgumentException("Too many sections.");
                if(end==words.length) break;
            }
        }
        policies.addAll(chunks);
        return Map.of("document",id,"chunks",chunks.size());
    }
}
