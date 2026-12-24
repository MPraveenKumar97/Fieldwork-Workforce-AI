package dev.workforce;

import dev.langchain4j.model.embedding.onnx.allminilml6v2q.AllMiniLmL6V2QuantizedEmbeddingModel;
import org.springframework.stereotype.Component;
import java.util.*;
import static java.util.Comparator.comparingDouble;

@Component
class Search {
    private final AllMiniLmL6V2QuantizedEmbeddingModel encoder = new AllMiniLmL6V2QuantizedEmbeddingModel();
    record Doc(String id, String title, String text, float[] vector) {}
    record Hit(String id, String title, String text, double score) {}

    Doc index(String id, String title, String text) {
        return new Doc(id,title,text,vector(title+" "+text));
    }
    private float[] vector(String text) {
        return encoder.embed(text).content().vector();
    }
    private double cosine(float[] a,float[] b) {
        double xy=0,xx=0,yy=0;
        for (int i=0;i<a.length;i++) {
            xy+=a[i]*b[i];
            xx+=a[i]*a[i];
            yy+=b[i]*b[i];
        }
        return xy/Math.sqrt(Math.max(1e-12,xx*yy));
    }
    List<Hit> rank(String query,List<Doc> docs) {
        var q=vector(Workforce.required(query));
        return docs.stream().map(d -> new Hit(d.id,d.title,d.text,
                Math.round(cosine(q,d.vector)*1000)/1000.0))
                .sorted(comparingDouble(Hit::score).reversed()).toList();
    }
}
