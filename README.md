# Fieldwork

**How should an employee assistant respond when the closest policy doesn’t actually answer the question?**

Fieldwork is a Java application for looking up workplace policies, planning training, onboarding new hires and routing support tickets. It uses local text embeddings and a skill graph. You can explore the examples below without an account, API key or installation.

[Explore the workflows](#explore-the-workflows) · [See the results](#what-improved) · [Run locally](#run-locally) · [REST examples](Fieldwork-GitHub/docs/API.md) · [Source code](Fieldwork-GitHub/src/main/java/dev/workforce)

![Fieldwork answering a leave question with a citation to policy HR01](Fieldwork-GitHub/docs/knowledge.png)

## Explore the workflows

Select a question to reveal the result and the code behind it. For an interactive skill planner, download [the standalone preview](Fieldwork-GitHub/docs/Fieldwork-Preview.html) and open the HTML file in a browser. It uses the sample course catalogue and runs offline.

<details>
<summary><strong>01 · What happens when someone asks about a policy that’s missing?</strong></summary>

The fictional handbook covers annual leave, but it says nothing about parental leave. A similarity search alone returned the annual leave policy. A second check now looks for specific terms such as “parental” in the retrieved evidence before the app offers an answer.

The example below shows the same refusal behaviour for an unrelated question.

![The app declines a question about the CEO](Fieldwork-GitHub/docs/refusal.png)

[Read the policy checks](Fieldwork-GitHub/src/main/java/dev/workforce/Knowledge.java) · [Inspect the handbook](Fieldwork-GitHub/src/main/resources/policies.txt)

</details>

<details>
<summary><strong>02 · What would a solutions consultant need to learn for an AI engineering role?</strong></summary>

The sample learner reports Java, Python, SQL and troubleshooting. The planner suggests **30 hours** of exercises for the Associate AI Engineer role. It puts embeddings before retrieval-augmented generation (RAG) and counts shared prerequisites once.

![Initial learning path](Fieldwork-GitHub/docs/skills.png)

Adding REST, Spring Boot and LLMs to the example profile reduces the plan to **17 hours**. The difference reflects fictional exercise estimates. No training time was measured.

![Revised learning path](Fieldwork-GitHub/docs/revised.png)

[Explore the graph traversal](Fieldwork-GitHub/src/main/java/dev/workforce/Skills.java) · [Review the course catalogue](Fieldwork-GitHub/src/main/resources/courses.txt)

</details>

<details>
<summary><strong>03 · Can a new hire get software access without review?</strong></summary>

The onboarding coordinator retrieves first-day and security policies, selects a practice task and prepares access requests for a Hyderabad hire. Approval creates simulated tickets. Declining creates none. Repeating a decision returns the original outcome.

![First week plan for a new Java developer](Fieldwork-GitHub/docs/onboarding.png)

[See the approval result](Fieldwork-GitHub/docs/approval.png) · [Inspect the coordinator](Fieldwork-GitHub/src/main/java/dev/workforce/Onboarding.java)

</details>

<details>
<summary><strong>04 · How does a database incident reach the right support team?</strong></summary>

A connection failure after a configuration change matches playbook KB01. The app lists possible causes, suggests checks and routes unresolved issues to database operations. Reports with a weak match go to the service desk.

![Database connectivity triage with steps and escalation guidance](Fieldwork-GitHub/docs/support.png)

[Review the classifier](Fieldwork-GitHub/src/main/java/dev/workforce/Support.java) · [Read the playbooks](Fieldwork-GitHub/src/main/resources/support.txt)

</details>

## What improved

The main retrieval challenge was deciding when to decline a question. A policy can be relevant to a topic yet omit the requested benefit. Adding a check for missing qualifiers prevented two incorrect answers about parental leave and referral bonuses.

| Policy evaluation | [First version](Fieldwork-GitHub/docs/baseline.txt) | [Revised version](Fieldwork-GitHub/docs/evaluation.txt) |
| --- | ---: | ---: |
| Answerable questions with expected first source and phrase | 24/25 | 24/25 |
| Unsupported questions correctly declined | 8/10 | 10/10 |
| Total correct outcomes | 32/35 | **34/35** |

**One miss remains.** “Do I need approval before buying a certification?” scored 0.394, just below the 0.40 cutoff. The app declined even though HR04 contains the answer. A useful next experiment would compare several cutoffs on a fresh set of questions.

These are synthetic development examples reused during tuning. They measure extractive retrieval and refusal behaviour. They do not establish production accuracy or live LLM quality.

- [15 JUnit tests passed](Fieldwork-GitHub/docs/junit.txt), including four mock model integration tests.
- [Nine browser checks passed](Fieldwork-GitHub/docs/browser.txt), including document upload and simulated approval.
- [Eight support examples](Fieldwork-GitHub/src/test/resources/tickets.txt) covered six known issues and two unfamiliar reports. All eight routed as expected.

## Run locally

Use JDK 21 and Maven 3.9. Download and extract the repository, then open a terminal in the `Fieldwork-GitHub` folder containing `pom.xml`. The first build needs internet access for dependencies and the bundled embedding model.

```sh
mvn clean package
java -jar target/workforce.jar
```

Open [Fieldwork on localhost](http://127.0.0.1:8080). Select **Skills**, change the profile and click **Build learning path**. Stop the server with Ctrl+C. Restarting clears uploaded documents and pending requests.

<details>
<summary><strong>Try the API from Windows PowerShell</strong></summary>

With the server running, open a second PowerShell window.

```powershell
$body = @{ question = "When are salaries paid?" } | ConvertTo-Json
Invoke-RestMethod -Method Post -Uri "http://127.0.0.1:8080/api/ask" -ContentType "application/json" -Body $body
```

The response should cite HR09. [See the other endpoints](Fieldwork-GitHub/docs/API.md).

</details>

<details>
<summary><strong>Inspect the architecture and optional local generation</strong></summary>

```mermaid
flowchart TD
  UI[Browser] --> API[Spring Boot REST API]
  API --> Policy[Policy search]
  API --> Skills[Learning planner]
  API --> Hire[Onboarding coordinator]
  API --> Support[Ticket triage]
  Hire --> Policy
  Hire --> Skills
  Hire --> Decision{Human approval}
  Decision -->|Yes| Ticket[Simulated tickets]
  Decision -->|No| Declined[No tickets]
  Policy --> Search[MiniLM and cosine search]
  Support --> Search
  Skills --> Graph[In-memory prerequisite graph]
```

[Search.java](Fieldwork-GitHub/src/main/java/dev/workforce/Search.java) uses LangChain4j and ONNX Runtime to encode text with quantized MiniLM. The small collection allows direct cosine comparisons. PDFBox extracts selectable text from PDFs. Skill aliases support explicit matches, while semantic suggestions require confirmation.

The default experience uses source excerpts and rule-based planning. For optional generated drafts, start Ollama and choose an installed model with tool support. Example commands are below.

```sh
ollama pull qwen2.5:3b
java -jar target/workforce.jar --workforce.model=qwen2.5:3b
```

[Writer.java](Fieldwork-GitHub/src/main/java/dev/workforce/Writer.java) sends evidence to a local endpoint. The model can request an extra read-only policy lookup. Java controls the approval step. Only a mock server was used for adapter tests. Live generation remains unverified.

</details>

<details>
<summary><strong>Reproduce the evaluation and review limitations</strong></summary>

Run `mvn test` for the automated suite. To print per-question results, run [Evaluation.java](Fieldwork-GitHub/src/test/java/dev/workforce/Evaluation.java) as a Java main class in your IDE with the test classpath. Compare the output with the [saved results](Fieldwork-GitHub/docs/evaluation.txt).

The [sample data](Fieldwork-GitHub/src/main/resources) contains 12 policies, 12 exercises, four roles and six support playbooks. All data is fictional. No employer records or Kaggle datasets were used.

This AI-assisted portfolio prototype is for local, single-user use. It has no authentication or persistent storage. Use trusted synthetic documents only. The skill graph relies on self-reported knowledge, and access approvals never change real permissions.

</details>
