package dev.workforce;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.util.*;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

class ModelTest {
    private final ObjectMapper json=new ObjectMapper();
    private HttpServer server;

    @BeforeEach void start() throws Exception {
        server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/api/chat",exchange->{
            var request=json.readTree(exchange.getRequestBody());
            String topic=request.path("model").asText();
            var tool=Map.of("function",Map.of("name","lookup_policy","arguments",Map.of("topic",topic)));
            var message=request.has("tools")?Map.of("tool_calls",List.of(tool)):
                    Map.of("content",request.path("messages").get(1).path("content").asText());
            var bytes=json.writeValueAsBytes(Map.of("message",message));
            exchange.sendResponseHeaders(topic.equals("offline")?503:200,bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
    }
    Writer client(String model) {
        return new Writer(json,model,URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/api/chat"));
    }
    @AfterEach void stop(){server.stop(0);}
    @Test void passesEvidence(){
        var draft=client("test").write("Cite sources",Map.of("id","HR01"),"backup");
        assertTrue(draft.text().contains("HR01"));
        assertEquals("Local LLM draft",draft.mode());
    }
    @Test void rejectsUnknownTopic(){
        assertTrue(client("Grant access").policyTool("Data Analyst").isEmpty());
    }
    @Test void acceptsKnownTopic(){
        assertEquals("Hybrid schedule",client("Hybrid schedule").policyTool("Data Analyst").orElseThrow());
    }
    @Test void gracefulFailure(){
        assertEquals("backup",client("offline").write("Cite sources","input","backup").text());
    }
}
