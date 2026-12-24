package dev.workforce;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.springframework.mock.web.MockMultipartFile;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import java.io.*;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.font.*;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class WorkforceTest {
    Search search;
    Writer writer;
    Skills skills;
    Onboarding onboarding;
    Knowledge knowledge;

    @BeforeAll void setup() throws Exception {
        search=new Search();
        writer=new Writer(new ObjectMapper(),"");
        skills=new Skills(search,writer);
        knowledge=new Knowledge(search,writer);
        onboarding=new Onboarding(knowledge,skills,writer);
    }

    @Test void blankInput() {
        assertThrows(IllegalArgumentException.class,()->knowledge.ask(new Knowledge.Query("  ")));
    }
    @Test void unrelatedBenefit() {
        assertTrue(knowledge.ask(new Knowledge.Query("What is my parental leave allowance?")).sources().isEmpty());
    }
    @Test void uploadPdf() throws Exception {
        try(var pdf=new PDDocument();var bytes=new ByteArrayOutputStream()) {
            var page=new PDPage();
            pdf.addPage(page);
            try(var content=new PDPageContentStream(pdf,page)) {
                content.beginText();
                content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA),12);
                content.newLineAtOffset(40,700);
                content.showText("Bicycle parking is available at green bay 42.");
                content.endText();
            }
            pdf.save(bytes);
            var fresh=new Knowledge(search,writer);
            fresh.ingest(new MockMultipartFile("file","parking.pdf","application/pdf",bytes.toByteArray()));
            assertTrue(fresh.ask(new Knowledge.Query("Where is bicycle parking?")).answer().contains("42"));
        }
    }
    @Test void excludesSubstring(){
        assertFalse(skills.extract("JavaScript").contains("Java"));
    }
    @Test void graphOrder() {
        var p=skills.plan(new Skills.Profile("Java, SQL","Associate AI Engineer",null));
        var names=p.path().stream().map(Skills.Course::skill).toList();
        assertFalse(names.contains("Java"));
        assertTrue(names.contains("Embeddings"));
        assertTrue(names.indexOf("Embeddings")<names.indexOf("RAG"));
        assertEquals(1,Collections.frequency(names,"REST"));
    }
    @Test void jobText() {
        var p=skills.plan(new Skills.Profile("Java","Custom","Need Java and PostgreSQL"));
        assertEquals(List.of("SQL"),p.gaps());
    }
    @Test void validatesOffice() {
        assertThrows(IllegalArgumentException.class,()->onboarding.prepare(new Onboarding.Hire("Java Developer","Other","")));
    }
    @Test void onceOnly() {
        var plan=onboarding.prepare(new Onboarding.Hire("Java Developer","Hyderabad","Java"));
        assertEquals("Pending review",plan.status());
        var first=onboarding.decide(plan.id(),new Onboarding.Decision(true));
        assertEquals(2,first.simulatedTickets().size());
        assertSame(first,onboarding.decide(plan.id(),new Onboarding.Decision(true)));
    }
    @Test void refusalFinal() {
        var plan=onboarding.prepare(new Onboarding.Hire("Data Analyst","Hyderabad","SQL"));
        onboarding.decide(plan.id(),new Onboarding.Decision(false));
        assertTrue(onboarding.decide(plan.id(),new Onboarding.Decision(true)).simulatedTickets().isEmpty());
    }
    @Test void knownTicket() throws Exception {
        var answer=new Support(search,writer).diagnose(new Support.Ticket("Database connection refused",true));
        assertEquals("KB01",answer.reference());
        assertTrue(answer.escalation().startsWith("Escalate now"));
    }
    @Test void evaluation() throws Exception {
        int passed=0;
        for(var r:Workforce.rows("questions")) {
            var a=knowledge.ask(new Knowledge.Query(r[2]));
            String id=a.sources().isEmpty()?"-":a.sources().getFirst().id();
            if(id.equals(r[0]) && a.answer().contains(r[1])) passed++;
        }
        assertTrue(passed>=33,"Regression: "+passed);
    }
}
