# REST examples

Start at http://127.0.0.1:8080. Each POST accepts application/json except the file upload. All examples below use a POSIX shell. Windows users can paste the request bodies into Postman or use the included browser UI.

```sh
base=http://127.0.0.1:8080/api
curl "$base/roles"
curl "$base/ask" -H 'Content-Type: application/json' -d '{"question":"When are salaries paid?"}'
printf 'Bicycle parking is in green bay 42.' > parking.txt
curl "$base/documents" -F 'file=@parking.txt'
curl "$base/ask" -H 'Content-Type: application/json' -d '{"question":"Where is bicycle parking?"}'
curl "$base/skills" -H 'Content-Type: application/json' -d '{"skills":"Java, Python, SQL","role":"Associate AI Engineer"}'
curl "$base/skills" -H 'Content-Type: application/json' -d '{"skills":"Java","role":"Custom","description":"Java and SQL with unit testing"}'
curl "$base/onboard" -H 'Content-Type: application/json' -d '{"role":"Java Developer","office":"Hyderabad","skills":"Java, SQL"}'
curl "$base/support" -H 'Content-Type: application/json' -d '{"issue":"SSO login stuck in a redirect loop","unresolved":true}'
```

To review access, copy the UUID from the onboarding response into PLAN_ID. Approvals are simulated. Use a fresh plan for a second decision.

```sh
PLAN_ID=replace-with-returned-uuid
curl "$base/onboard/$PLAN_ID" -H 'Content-Type: application/json' -d '{"approve":true}'
```

| Endpoint | Check in response |
| --- | --- |
| GET /api/roles | Four role names |
| POST /api/ask | answer, mode, sources and bestScore. Salary example should cite HR09. |
| POST /api/documents | document and chunks. Imported material lasts until restart. |
| POST /api/skills | matched, gaps, ordered path, hours, graph, suggestions and explanation |
| POST /api/onboard | id, status, days, policies, requests, trace and briefing |
| POST /api/onboard/{id} | status and simulatedTickets. Set approve to false to decline. |
| POST /api/support | category, summary, causes, steps, escalation, reference and score |

Invalid required fields and unknown plan IDs return 400. Unsupported questions are valid requests with an empty sources list and HTTP 200.
